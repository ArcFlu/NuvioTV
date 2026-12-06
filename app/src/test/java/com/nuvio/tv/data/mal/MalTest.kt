package com.nuvio.tv.data.mal

import com.nuvio.tv.core.tracking.TrackingExternalIds
import com.nuvio.tv.core.tracking.TrackingScrobbleAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MalAuthTest {
    @Test
    fun `authorize url uses plain PKCE with the verifier as challenge`() {
        val url = buildMalAuthorizeUrl("cid", "http://localhost/callback", "verifier-123", "st")
        assertTrue(url.startsWith("https://myanimelist.net/v1/oauth2/authorize?response_type=code"))
        assertTrue("code_challenge=verifier-123" in url)
        assertTrue("code_challenge_method=plain" in url)
        assertTrue("state=st" in url)
        assertTrue("redirect_uri=http%3A%2F%2Flocalhost%2Fcallback" in url)
    }

    @Test
    fun `callback with matching state yields the code`() {
        assertEquals(
            MalCallback.Code("abc"),
            parseMalCallback("http://localhost/callback?code=abc&state=st", "st")
        )
        assertEquals(
            MalCallback.Code("abc"),
            parseMalCallback("  localhost/callback?code=abc&state=st ", "st")
        )
    }

    @Test
    fun `callback with wrong state or error is rejected`() {
        assertTrue(parseMalCallback("http://localhost/callback?code=abc&state=other", "st") is MalCallback.Failure)
        assertTrue(parseMalCallback("http://localhost/callback?error=access_denied", "st") is MalCallback.Failure)
        assertTrue(parseMalCallback("http://localhost/callback?code=abc&state=st", null) is MalCallback.Failure)
        assertTrue(parseMalCallback("http://localhost/callback", "st") is MalCallback.Failure)
    }

    @Test
    fun `only 400 and 401 invalidate a refresh token`() {
        assertEquals(MalTokenResponseAction.ACCEPT, malTokenResponseAction(200))
        assertEquals(MalTokenResponseAction.INVALIDATE, malTokenResponseAction(400))
        assertEquals(MalTokenResponseAction.INVALIDATE, malTokenResponseAction(401))
        listOf(429, 500, 503).forEach {
            assertEquals(MalTokenResponseAction.TRANSIENT_FAILURE, malTokenResponseAction(it))
        }
    }
}

private class MemoryStorage : MalAuthStorage {
    val payloads = mutableMapOf<Int, String>()
    override fun load(profileId: Int) = payloads[profileId]
    override fun save(profileId: Int, payload: String) { payloads[profileId] = payload }
    override fun remove(profileId: Int) { payloads.remove(profileId) }
}

private class FakeHttp(private val answer: (String, String, String?) -> MalHttpResponse) : MalHttp {
    val calls = mutableListOf<Triple<String, String, String?>>()
    override suspend fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        formBody: String?
    ): MalHttpResponse {
        calls += Triple(method, url, formBody)
        return answer(method, url, formBody)
    }
}

class MalAuthRepositoryTest {
    private val config = MalConfig("client-id")

    private fun repository(http: MalHttp, storage: MalAuthStorage = MemoryStorage(), now: () -> Long = { 1_000L }) =
        MalAuthRepository(http, config, storage, MutableStateFlow(1), now)

    @Test
    fun `sign in exchanges the pasted address for tokens and stores them`() = runBlocking {
        val http = FakeHttp { _, url, _ ->
            when {
                url.endsWith("/oauth2/token") ->
                    MalHttpResponse(200, """{"access_token":"a","refresh_token":"r","expires_in":3600}""")
                url.endsWith("/users/@me") -> MalHttpResponse(200, """{"name":"someone"}""")
                else -> MalHttpResponse(404, "")
            }
        }
        val storage = MemoryStorage()
        val repo = repository(http, storage)
        val authorize = repo.startSignIn()!!
        val state = Regex("state=([^&]+)").find(authorize)!!.groupValues[1]

        val result = repo.completeSignIn("http://localhost/callback?code=the-code&state=$state")

        assertEquals(MalSignInResult.Success, result)
        assertTrue(repo.uiState.value.isAuthenticated)
        assertEquals("someone", repo.uiState.value.username)
        val tokenCall = http.calls.first { it.second.endsWith("/oauth2/token") }
        assertTrue("grant_type=authorization_code" in tokenCall.third!!)
        assertTrue("code=the-code" in tokenCall.third!!)
        assertTrue("redirect_uri=http%3A%2F%2Flocalhost%2Fcallback" in tokenCall.third!!)
        assertNotNull(storage.payloads[1])
        assertNull(repo.pendingAuthorizeUrl())
    }

    @Test
    fun `a wrong state is refused without calling the token endpoint`() = runBlocking {
        val http = FakeHttp { _, _, _ -> MalHttpResponse(500, "") }
        val repo = repository(http)
        repo.startSignIn()

        val result = repo.completeSignIn("http://localhost/callback?code=x&state=forged")

        assertTrue(result is MalSignInResult.Failure)
        assertFalse(repo.uiState.value.isAuthenticated)
        assertTrue(http.calls.isEmpty())
    }

    @Test
    fun `an expired token is refreshed before the next call`() = runBlocking {
        var now = 1_000L
        val http = FakeHttp { _, url, body ->
            when {
                url.endsWith("/oauth2/token") && body!!.contains("grant_type=authorization_code") ->
                    MalHttpResponse(200, """{"access_token":"a1","refresh_token":"r1","expires_in":10}""")
                url.endsWith("/oauth2/token") && body!!.contains("grant_type=refresh_token") ->
                    MalHttpResponse(200, """{"access_token":"a2","refresh_token":"r2","expires_in":3600}""")
                else -> MalHttpResponse(404, "")
            }
        }
        val repo = repository(http, now = { now })
        val state = Regex("state=([^&]+)").find(repo.startSignIn()!!)!!.groupValues[1]
        repo.completeSignIn("http://localhost/callback?code=c&state=$state")

        now += 5_000L
        val headers = repo.authorizedHeaders()

        assertEquals("Bearer a2", headers?.get("Authorization"))
        assertTrue(http.calls.any { it.third?.contains("refresh_token=r1") == true })
    }

    @Test
    fun `a rejected refresh token signs the account out`() = runBlocking {
        var now = 1_000L
        val http = FakeHttp { _, url, body ->
            when {
                url.endsWith("/oauth2/token") && body!!.contains("grant_type=authorization_code") ->
                    MalHttpResponse(200, """{"access_token":"a1","refresh_token":"r1","expires_in":10}""")
                else -> MalHttpResponse(400, "")
            }
        }
        val repo = repository(http, now = { now })
        val state = Regex("state=([^&]+)").find(repo.startSignIn()!!)!!.groupValues[1]
        repo.completeSignIn("http://localhost/callback?code=c&state=$state")

        now += 5_000L

        assertNull(repo.authorizedHeaders())
        assertFalse(repo.uiState.value.isAuthenticated)
    }

    @Test
    fun `an unconfigured build cannot start sign in`() {
        val repo = MalAuthRepository(FakeHttp { _, _, _ -> MalHttpResponse(500, "") }, MalConfig(""), MemoryStorage(), MutableStateFlow(1))
        assertNull(repo.startSignIn())
        assertFalse(repo.uiState.value.credentialsConfigured)
    }
}

class MalProgressTest {
    private val stop = TrackingScrobbleAction.STOP

    @Test
    fun `watching an episode sets progress and watching status`() {
        assertEquals(
            MalUpdate(MalStatus.WATCHING, 3),
            planMalUpdate(MalListStatus(MalStatus.WATCHING, 2), 12, 3, stop, 95.0)
        )
    }

    @Test
    fun `final episode completes the entry`() {
        assertEquals(
            MalUpdate(MalStatus.COMPLETED, 12),
            planMalUpdate(MalListStatus(MalStatus.WATCHING, 11), 12, 12, stop, 90.0)
        )
    }

    @Test
    fun `progress never moves backwards`() {
        assertNull(planMalUpdate(MalListStatus(MalStatus.WATCHING, 5), 12, 3, stop, 99.0))
        assertNull(planMalUpdate(MalListStatus(MalStatus.COMPLETED, 12), 12, 12, stop, 99.0))
    }

    @Test
    fun `stopping early writes nothing`() {
        assertNull(planMalUpdate(null, 12, 3, stop, 40.0))
    }

    @Test
    fun `starting an unlisted or planned anime marks it watching`() {
        val start = TrackingScrobbleAction.START
        assertEquals(MalUpdate(MalStatus.WATCHING, null), planMalUpdate(null, 12, 1, start, 0.0))
        assertEquals(
            MalUpdate(MalStatus.WATCHING, null),
            planMalUpdate(MalListStatus(MalStatus.PLAN_TO_WATCH, 0), 12, 1, start, 0.0)
        )
        assertNull(planMalUpdate(MalListStatus(MalStatus.COMPLETED, 12), 12, 1, start, 0.0))
    }

    @Test
    fun `anime movie completes on stop`() {
        assertEquals(MalUpdate(MalStatus.COMPLETED, 1), planMalUpdate(null, 1, null, stop, 95.0))
    }

    @Test
    fun `update form carries status and episodes`() {
        assertEquals("status=watching&num_watched_episodes=3", malUpdateForm(MalUpdate(MalStatus.WATCHING, 3)))
        assertEquals("status=watching", malUpdateForm(MalUpdate(MalStatus.WATCHING, null)))
    }
}

class MalRatingPromptTest {
    private fun info(status: String? = MalStatus.FINISHED_AIRING, total: Int = 12, score: Int = 0) =
        MalAnimeInfo(
            id = 1,
            title = "Show",
            status = status,
            numEpisodes = total,
            myListStatus = MalListStatus(MalStatus.WATCHING, 11, score)
        )

    @Test
    fun `last episode of a finished unrated anime is asked`() {
        assertTrue(shouldAskMalRating(info(), 12))
        assertTrue(shouldAskMalRating(info(total = 1), null))
    }

    @Test
    fun `earlier episodes are not asked`() {
        assertFalse(shouldAskMalRating(info(), 11))
    }

    @Test
    fun `airing or unreleased anime is not asked`() {
        assertFalse(shouldAskMalRating(info(status = "currently_airing"), 12))
        assertFalse(shouldAskMalRating(info(status = null), 12))
    }

    @Test
    fun `an already scored anime is not asked`() {
        assertFalse(shouldAskMalRating(info(score = 9), 12))
    }

    @Test
    fun `an unknown episode count is not asked`() {
        assertFalse(shouldAskMalRating(info(total = 0), 1))
    }

    @Test
    fun `finish rating completes the entry while a manual rating sends only the score`() {
        assertEquals("status=completed&score=8", malFinishRatingForm(8))
        assertEquals("status=completed&score=10", malFinishRatingForm(14))
        assertEquals("score=7", malScoreForm(7))
        assertEquals("score=0", malScoreForm(null))
        assertFalse("status" in malScoreForm(7))
    }

    @Test
    fun `score zero means unrated`() {
        assertNull(malScoreToRating(0))
        assertEquals(8.0, malScoreToRating(8))
        assertNull(malScoreToRating(11))
    }
}

class MalIdResolverTest {
    @Test
    fun `ani zip response yields the mal id`() {
        assertEquals(5114L, parseAniZipMalId("""{"titles":{},"mappings":{"mal_id":5114,"kitsu_id":3936}}"""))
        assertNull(parseAniZipMalId("""{"mappings":{"kitsu_id":1}}"""))
        assertNull(parseAniZipMalId("not json"))
    }

    @Test
    fun `query prefers kitsu and limits imdb to the first season`() {
        assertEquals("kitsu_id=7", aniZipQueryFor(TrackingExternalIds(kitsu = 7, imdb = "tt1"), 2))
        assertEquals("imdb_id=tt1", aniZipQueryFor(TrackingExternalIds(imdb = "tt1"), 1))
        assertEquals("imdb_id=tt1", aniZipQueryFor(TrackingExternalIds(imdb = "tt1"), null))
        assertNull(aniZipQueryFor(TrackingExternalIds(imdb = "tt1"), 2))
        assertNull(aniZipQueryFor(TrackingExternalIds(tmdb = 5), null))
    }

    @Test
    fun `a 404 from ani zip means not an anime and is remembered`() = runBlocking {
        val http = FakeHttp { _, _, _ -> MalHttpResponse(404, "") }
        val resolver = MalIdResolver(http)
        val ids = TrackingExternalIds(imdb = "tt0944947")

        assertNull(resolver.resolve(ids, 1))
        assertNull(resolver.resolve(ids, 1))
        assertEquals(1, http.calls.size)
    }

    private val ovaBody = """{"mappings":{"mal_id":8857,"type":"OVA","imdb_id":"tt2098308"}}"""
    private val tvBody = """{"mappings":{"mal_id":10165,"type":"TV","imdb_id":"tt2098308"}}"""

    @Test
    fun `ani zip type tells main entries from side stories`() {
        assertEquals("OVA", parseAniZipType(ovaBody))
        assertEquals("TV", parseAniZipType(tvBody))
        assertNull(parseAniZipType("""{"mappings":{"mal_id":1}}"""))
        assertEquals(true, isMainAniZipType("TV"))
        assertEquals(true, isMainAniZipType("MOVIE"))
        assertEquals(true, isMainAniZipType(null))
        assertEquals(false, isMainAniZipType("OVA"))
        assertEquals(false, isMainAniZipType("SPECIAL"))
        assertEquals(false, isMainAniZipType("MUSIC"))
    }

    @Test
    fun `main series candidates prefer the parent story then prequel then sequel`() {
        val body = """{"related_anime":[
            {"node":{"id":3,"title":"A"},"relation_type":"sequel"},
            {"node":{"id":2,"title":"B"},"relation_type":"prequel"},
            {"node":{"id":9,"title":"C"},"relation_type":"side_story"},
            {"node":{"id":1,"title":"D"},"relation_type":"parent_story"}]}"""
        assertEquals(listOf(1L, 2L, 3L), parseMalMainSeriesCandidates(body))
        // MAL lists the Nichijou "Episode 0" OVA with the series as its sequel.
        assertEquals(
            listOf(10165L),
            parseMalMainSeriesCandidates("""{"related_anime":[{"node":{"id":10165},"relation_type":"sequel"}]}""")
        )
        assertEquals(emptyList<Long>(), parseMalMainSeriesCandidates("""{"related_anime":[{"node":{"id":9},"relation_type":"other"}]}"""))
        assertEquals(emptyList<Long>(), parseMalMainSeriesCandidates("not json"))
    }

    @Test
    fun `only tv and movie media types count as the main series`() {
        assertEquals(true, isMainMalMediaType("tv"))
        assertEquals(true, isMainMalMediaType("movie"))
        assertEquals(false, isMainMalMediaType("ova"))
        assertEquals(false, isMainMalMediaType("special"))
        assertEquals(false, isMainMalMediaType(null))
    }

    @Test
    fun `an imdb id that maps to an ova resolves to its parent story`() = runBlocking {
        val http = FakeHttp { _, _, _ -> MalHttpResponse(200, ovaBody) }
        val asked = mutableListOf<Long>()
        val resolver = MalIdResolver(http) { id -> asked += id; 10165L }
        val ids = TrackingExternalIds(imdb = "tt2098308")

        assertEquals(10165L, resolver.resolve(ids, null))
        assertEquals(10165L, resolver.resolve(ids, 1))
        assertEquals(listOf(8857L), asked) // remembered after the first lookup
    }

    @Test
    fun `an ova without a parent story is kept`() = runBlocking {
        val http = FakeHttp { _, _, _ -> MalHttpResponse(200, ovaBody) }
        val resolver = MalIdResolver(http) { null }
        assertEquals(8857L, resolver.resolve(TrackingExternalIds(imdb = "tt2098308"), null))
    }

    @Test
    fun `a main tv entry and kitsu lookups never ask for a parent`() = runBlocking {
        var parentAsked = false
        val tv = MalIdResolver(FakeHttp { _, _, _ -> MalHttpResponse(200, tvBody) }) { parentAsked = true; 1L }
        assertEquals(10165L, tv.resolve(TrackingExternalIds(imdb = "tt2098308"), null))
        val kitsu = MalIdResolver(FakeHttp { _, _, _ -> MalHttpResponse(200, ovaBody) }) { parentAsked = true; 1L }
        assertEquals(8857L, kitsu.resolve(TrackingExternalIds(kitsu = 5512), null))
        assertEquals(false, parentAsked)
    }

    @Test
    fun `a failed parent lookup uses the entry now and is not remembered`() = runBlocking {
        var attempts = 0
        val http = FakeHttp { _, _, _ -> MalHttpResponse(200, ovaBody) }
        val resolver = MalIdResolver(http) { attempts++; if (attempts == 1) error("offline") else 10165L }
        val ids = TrackingExternalIds(imdb = "tt2098308")

        assertEquals(8857L, resolver.resolve(ids, null))
        assertEquals(10165L, resolver.resolve(ids, null))
    }

    @Test
    fun `a mal id already known skips the lookup`() = runBlocking {
        val http = FakeHttp { _, _, _ -> MalHttpResponse(500, "") }
        assertEquals(5114L, MalIdResolver(http).resolve(TrackingExternalIds(mal = 5114), 3))
        assertTrue(http.calls.isEmpty())
    }
}
