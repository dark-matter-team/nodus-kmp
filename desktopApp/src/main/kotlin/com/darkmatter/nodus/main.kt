package com.darkmatter.nodus

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.darkmatter.nodus.core.auth.GoogleDesktopClient
import com.darkmatter.nodus.core.auth.LocalGoogleDesktopClient
import com.darkmatter.nodus.core.config.ApiConfig
import javax.imageio.ImageIO

// Іконка вікна й панелі задач; іконки інсталяторів задані в build.gradle.kts (desktopApp/icons)
private val appIcon: Painter by lazy {
    val image = requireNotNull(object {}.javaClass.getResourceAsStream("/app_icon.png")) { "app_icon.png not found" }
        .use { ImageIO.read(it) }
    BitmapPainter(image.toComposeImageBitmap())
}

fun main() = application {
    // Адреса бекенда з local.properties (api.baseUrl) через jvmArgs у build.gradle.kts
    ApiConfig.setBaseUrl(System.getProperty("nodus.api.baseUrl").orEmpty())
    // Ключі OAuth-клієнта Google приходять з local.properties через jvmArgs у build.gradle.kts
    val googleClient = GoogleDesktopClient(
        clientId = System.getProperty("nodus.google.desktopClientId").orEmpty(),
        clientSecret = System.getProperty("nodus.google.desktopClientSecret").orEmpty(),
    )
    Window(
        onCloseRequest = ::exitApplication,
        title = "NodiSpace",
        icon = appIcon,
    ) {
        CompositionLocalProvider(LocalGoogleDesktopClient provides googleClient) {
            App()
        }
    }
}
