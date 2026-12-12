package com.darkmatter.nodus.core.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.Desktop
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import kotlin.time.Duration.Companion.minutes

/**
 * OAuth-клієнт Google типу "Desktop app". Значення приходять з local.properties через desktopApp
 * (jvmArgs у build.gradle.kts) і передаються в shared через CompositionLocal.
 */
data class GoogleDesktopClient(val clientId: String, val clientSecret: String)

val LocalGoogleDesktopClient = staticCompositionLocalOf { GoogleDesktopClient(clientId = "", clientSecret = "") }

@Composable
actual fun rememberGoogleSignInProvider(): GoogleSignInProvider {
    val client = LocalGoogleDesktopClient.current
    return remember(client) { DesktopGoogleSignInProvider(client) }
}

/**
 * Вхід через Google на Desktop: системний браузер і локальна адреса 127.0.0.1 на випадковому порту,
 * куди Google повертає користувача з кодом (схема "loopback" для desktop-застосунків).
 */
class DesktopGoogleSignInProvider(private val client: GoogleDesktopClient) : GoogleSignInProvider {

    override val isSupported: Boolean = true

    override suspend fun getIdToken(): GoogleSignInResult {
        if (client.clientId.isBlank() || client.clientSecret.isBlank()) {
            return GoogleSignInResult.Error("Google sign-in is not configured: desktop client ID is missing")
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            return GoogleSignInResult.Error("Can't open a browser on this computer")
        }

        val pkce = GoogleOAuth.createPkce()
        val state = GoogleOAuth.newState()
        val callback = CompletableDeferred<Map<String, String>>()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getByName(LOOPBACK_HOST), 0), 0).apply {
            createContext("/") { exchange -> handleRedirect(exchange, callback) }
            start()
        }

        try {
            val redirectUri = "http://$LOOPBACK_HOST:${server.address.port}"
            val authUrl = GoogleOAuth.authorizationUrl(client.clientId, redirectUri, pkce.challenge, state)
            withContext(Dispatchers.IO) { Desktop.getDesktop().browse(URI(authUrl)) }

            // Користувач міг просто закрити вкладку: не чекаємо вічно
            val params = withTimeoutOrNull(5.minutes) { callback.await() }
                ?: return GoogleSignInResult.Error("Google sign-in timed out. Try again")

            return when (val result = GoogleOAuth.readCallback(params, state)) {
                is GoogleOAuth.CallbackResult.Done -> result.result
                is GoogleOAuth.CallbackResult.Code -> HttpClient().use { http ->
                    GoogleOAuth.exchangeCode(http, client.clientId, client.clientSecret, result.code, redirectUri, pkce.verifier)
                }
            }
        } finally {
            server.stop(0)
        }
    }

    private fun handleRedirect(exchange: HttpExchange, callback: CompletableDeferred<Map<String, String>>) {
        val params = parseQuery(exchange.requestURI.rawQuery)
        // Браузер може окремо запитати /favicon.ico: такі запити без code/error пропускаємо
        if ("code" in params || "error" in params) callback.complete(params)

        val page = redirectPage(success = "code" in params).toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        exchange.sendResponseHeaders(200, page.size.toLong())
        exchange.responseBody.use { it.write(page) }
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> =
        rawQuery.orEmpty()
            .split('&')
            .filter { it.isNotEmpty() }
            .associate { pair ->
                val key = pair.substringBefore('=')
                val value = pair.substringAfter('=', missingDelimiterValue = "")
                URLDecoder.decode(key, Charsets.UTF_8) to URLDecoder.decode(value, Charsets.UTF_8)
            }

    private companion object {
        const val LOOPBACK_HOST = "127.0.0.1"

        /**
         * Сторінка, яку браузер показує після повернення з Google: туманність і скляна картка, як у застосунку.
         * Усе вбудоване (стилі, SVG), бо сторінку віддає локальний сервер і нічого не завантажується ззовні.
         */
        fun redirectPage(success: Boolean): String {
            val title = if (success) "You&rsquo;re signed in" else "Sign-in was cancelled"
            val text = if (success) "Return to NodiSpace to continue. This tab can be closed." else "Return to NodiSpace to try again. This tab can be closed."
            // Зірка зі станом Completed з дерева; при скасуванні сіра, як заблокований вузол
            val (starFill, starBorder) = if (success) "#FECCFF" to "#EC89EE" else "#EEEEEE" to "#6A7481"
            val mark = if (success) """<path d="M39 55 l7 7 l14 -15" fill="none" stroke="#B600B9" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>""" else ""
            return """<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>NodiSpace</title>
<style>
  html,body{margin:0;height:100%}
  body{display:flex;align-items:center;justify-content:center;font-family:"Segoe UI",system-ui,-apple-system,sans-serif;
    background:radial-gradient(ellipse at center,#7A37C2 4%,#5828A4 28%,#33118B 57%,#1A0D6E 79%,#0D0B60 89%,#010952 100%) #010952}
  .card{max-width:420px;margin:24px;padding:40px 36px;text-align:center;border:1px solid rgba(248,248,248,.6);border-radius:16px;
    background:rgba(11,6,64,.45);backdrop-filter:blur(8px);box-shadow:0 8px 32px rgba(0,0,0,.35)}
  .brand{font-size:14px;letter-spacing:.35em;color:#AF9AE9;margin:0 0 20px}
  h1{font-size:26px;margin:16px 0 10px;color:#ECECEC;letter-spacing:.02em}
  p{font-size:15px;line-height:1.5;margin:0;color:#D0D9FF}
</style></head>
<body><main class="card">
  <p class="brand">NODISPACE</p>
  <svg width="96" height="96" viewBox="0 0 100 100" aria-hidden="true">
    <path d="M50 6 L62 36 L94 38 L69 58 L78 90 L50 72 L22 90 L31 58 L6 38 L38 36 Z" fill="$starFill" stroke="$starBorder" stroke-width="5" stroke-linejoin="round"/>
    $mark
  </svg>
  <h1>$title</h1>
  <p>$text</p>
</main></body></html>"""
        }
    }
}
