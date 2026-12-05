package com.nuvio.tv.core.server

import fi.iki.elonen.NanoHTTPD
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import kotlinx.coroutines.runBlocking

/**
 * A one-page web server the phone opens (from the QR on the TV) to finish a MyAnimeList sign-in.
 *
 * MyAnimeList sends the browser to http://localhost/callback, which a TV cannot receive. The page
 * links to the authorize address, then takes the address the browser ended up on and hands it back.
 * Every request must carry the random token from the QR, so other devices on the network cannot
 * reach the page.
 */
class MalSignInServer(
    private val authorizeUrl: () -> String?,
    private val onAddress: suspend (String) -> String?,
    port: Int
) : NanoHTTPD(port) {
    val token: String = newToken()

    override fun serve(session: IHTTPSession): Response {
        if (session.parameters["t"]?.firstOrNull() != token) {
            return newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Forbidden")
        }
        return when {
            session.method == Method.GET && session.uri == "/" -> page()
            session.method == Method.POST && session.uri == "/api/address" -> submit(session)
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }
    }

    private fun page(): Response {
        val url = authorizeUrl()
            ?: return newFixedLengthResponse(Response.Status.OK, HTML, MalSignInWebPage.expired())
        return newFixedLengthResponse(Response.Status.OK, HTML, MalSignInWebPage.html(url, token))
    }

    private fun submit(session: IHTTPSession): Response {
        val body = readUtf8Body(session)
        val address = Regex("\"address\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(body)
            ?.groupValues?.get(1)
            ?.replace("\\\"", "\"")?.replace("\\\\", "\\")?.replace("\\/", "/")
            ?: return json(Response.Status.BAD_REQUEST, "Missing address")
        val error = runBlocking { onAddress(address) }
        return if (error == null) {
            newFixedLengthResponse(Response.Status.OK, JSON, """{"status":"ok"}""")
        } else {
            json(Response.Status.BAD_REQUEST, error)
        }
    }

    private fun json(status: Response.IStatus, message: String): Response =
        newFixedLengthResponse(
            status,
            JSON,
            """{"error":"${message.replace("\\", "\\\\").replace("\"", "\\\"")}"}"""
        )

    private fun readUtf8Body(session: IHTTPSession): String {
        val length = session.headers["content-length"]?.toIntOrNull() ?: return ""
        if (length <= 0 || length > MAX_BODY_BYTES) return ""
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = session.inputStream.read(buffer, offset, length - offset)
            if (read <= 0) break
            offset += read
        }
        return String(buffer, 0, offset, StandardCharsets.UTF_8)
    }

    companion object {
        private const val HTML = "text/html; charset=utf-8"
        private const val JSON = "application/json; charset=utf-8"
        private const val MAX_BODY_BYTES = 8 * 1024

        private fun newToken(): String {
            val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
            val random = SecureRandom()
            return buildString { repeat(16) { append(alphabet[random.nextInt(alphabet.length)]) } }
        }

        fun startOnAvailablePort(
            authorizeUrl: () -> String?,
            onAddress: suspend (String) -> String?,
            startPort: Int = 8094,
            maxAttempts: Int = 10
        ): MalSignInServer? {
            for (port in startPort until startPort + maxAttempts) {
                try {
                    val server = MalSignInServer(authorizeUrl, onAddress, port)
                    server.start(SOCKET_READ_TIMEOUT, false)
                    return server
                } catch (_: Exception) {
                }
            }
            return null
        }
    }
}

internal object MalSignInWebPage {
    private fun shell(body: String) = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Nuvio - MyAnimeList</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#000;color:#fff;padding:24px;max-width:560px;margin:0 auto}
h1{font-size:20px;font-weight:600;margin:16px 0 8px}
p,li{font-size:14px;line-height:1.5;color:rgba(255,255,255,0.7);margin-bottom:10px}
ol{padding-left:20px;margin:12px 0 20px}
a.btn,button{display:block;width:100%;padding:14px;border-radius:12px;border:0;background:#fff;color:#000;font-size:16px;font-weight:600;text-align:center;text-decoration:none;margin:12px 0}
textarea{width:100%;min-height:96px;padding:12px;border-radius:12px;border:1px solid rgba(255,255,255,0.2);background:transparent;color:#fff;font-size:14px}
#msg{font-size:14px;margin-top:8px;min-height:20px}
</style>
</head>
<body>$body</body>
</html>
""".trimIndent()

    fun expired() = shell("<h1>MyAnimeList</h1><p>This sign-in expired. Start again on the TV.</p>")

    fun html(authorizeUrl: String, token: String): String = shell(
        """
<h1>Connect MyAnimeList</h1>
<ol>
<li>Open MyAnimeList below and choose Allow.</li>
<li>The next page will not load. That is expected. Copy the full address from the browser's address bar.</li>
<li>Come back to this page, paste the address, and press Send.</li>
</ol>
<a class="btn" href="${authorizeUrl.replace("&", "&amp;")}" target="_blank" rel="noopener">Open MyAnimeList</a>
<textarea id="address" placeholder="http://localhost/callback?code=..."></textarea>
<button id="send">Send</button>
<div id="msg"></div>
<script>
var msg=document.getElementById('msg');
document.getElementById('send').onclick=function(){
  var address=document.getElementById('address').value.trim();
  if(!address){msg.textContent='Paste the address first.';return;}
  msg.textContent='Sending...';
  fetch('/api/address?t=$token',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({address:address})})
    .then(function(r){return r.json();})
    .then(function(j){msg.textContent=j.error?j.error:'Connected. You can close this page.';})
    .catch(function(){msg.textContent='Could not reach the TV.';});
};
</script>
"""
    )
}
