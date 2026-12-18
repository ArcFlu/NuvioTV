package com.nuvio.tv.ui.screens.player

import androidx.annotation.StringRes
import com.nuvio.tv.R

/** The player control row is rendered from this list: a control missing here is not drawn. */
enum class PlayerControlId {
    NEXT_EPISODE, SUBTITLES, AUDIO, CHAPTERS, SOURCES, DISC_TITLES, EPISODES, PARTY,
    SPEED, ASPECT, SWAP_ENGINE, EXTERNAL_PLAYER, INFO, REPORT
}

data class PlayerControlSpec(val id: PlayerControlId, @StringRes val labelRes: Int)

data class PlayerControlFlags(
    val nextEpisode: Boolean,
    val subtitles: Boolean,
    val audio: Boolean,
    val chapters: Boolean,
    val discTitles: Boolean,
    val episodes: Boolean,
    val party: Boolean,
    val externalPlayer: Boolean,
    val issueReports: Boolean
)

private val allControls = listOf(
    PlayerControlSpec(PlayerControlId.NEXT_EPISODE, R.string.player_label_next_episode),
    PlayerControlSpec(PlayerControlId.SUBTITLES, R.string.cd_subtitles),
    PlayerControlSpec(PlayerControlId.AUDIO, R.string.player_label_audio),
    PlayerControlSpec(PlayerControlId.CHAPTERS, R.string.player_chapters),
    PlayerControlSpec(PlayerControlId.SOURCES, R.string.cd_sources),
    PlayerControlSpec(PlayerControlId.DISC_TITLES, R.string.player_disc_titles),
    PlayerControlSpec(PlayerControlId.EPISODES, R.string.cd_episodes),
    PlayerControlSpec(PlayerControlId.PARTY, R.string.party_title),
    PlayerControlSpec(PlayerControlId.SPEED, R.string.player_label_speed),
    PlayerControlSpec(PlayerControlId.ASPECT, R.string.cd_aspect_ratio),
    PlayerControlSpec(PlayerControlId.SWAP_ENGINE, R.string.cd_switch_player_engine),
    PlayerControlSpec(PlayerControlId.EXTERNAL_PLAYER, R.string.cd_open_external_player),
    PlayerControlSpec(PlayerControlId.INFO, R.string.cd_stream_info),
    PlayerControlSpec(PlayerControlId.REPORT, R.string.player_report_issue)
)

/** Controls shown, in D-pad order, for the given state. Sources, speed, aspect, swap and info are always present. */
fun playerControlSpecs(flags: PlayerControlFlags): List<PlayerControlSpec> = allControls.filter {
    when (it.id) {
        PlayerControlId.NEXT_EPISODE -> flags.nextEpisode
        PlayerControlId.SUBTITLES -> flags.subtitles
        PlayerControlId.AUDIO -> flags.audio
        PlayerControlId.CHAPTERS -> flags.chapters
        PlayerControlId.DISC_TITLES -> flags.discTitles
        PlayerControlId.EPISODES -> flags.episodes
        PlayerControlId.PARTY -> flags.party
        PlayerControlId.EXTERNAL_PLAYER -> flags.externalPlayer
        PlayerControlId.REPORT -> flags.issueReports
        else -> true
    }
}
