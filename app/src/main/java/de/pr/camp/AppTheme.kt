package de.pr.camp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

object SmartThingsVivid {
    val Blue = Color(0xFF1572E8)
    val BlueBright = Color(0xFF3B8EFF)
    val Amber = Color(0xFFFFB800)
    val Cyan = Color(0xFF00B8D9)
    val Emerald = Color(0xFF10B981)
    val Violet = Color(0xFF8B5CF6)
    val Coral = Color(0xFFFF5A36)

    val DarkBg = Color(0xFF090C10)
    val DarkCard = Color(0xFF171C24)
    val DarkCardActive = Color(0xFF1E293B)
    val DarkText = Color(0xFFF8FAFC)
    val DarkSubtext = Color(0xFF9FB0C3)

    val LightTransparentBg = Color.Transparent
    val LightCard = Color.White.copy(alpha = 0.72f)
    val LightCardActive = Color(0xFFEBF3FF).copy(alpha = 0.85f)
    val LightText = Color(0xFF0F172A)
    val LightSubtext = Color(0xFF475569)
}

@Composable
fun CampTheme(themeMode: String, lang: String, content: @Composable () -> Unit) {
    val dark = when (themeMode.lowercase()) {
        "dark", "dunkel" -> true
        "light", "hell" -> false
        else -> isSystemInDarkTheme()
    }

    val colors = if (dark) {
        darkColorScheme(
            primary = SmartThingsVivid.Blue,
            onPrimary = Color.White,
            secondary = SmartThingsVivid.Amber,
            onSecondary = Color.Black,
            tertiary = SmartThingsVivid.Cyan,
            background = SmartThingsVivid.DarkBg,
            onBackground = SmartThingsVivid.DarkText,
            surface = SmartThingsVivid.DarkCard,
            onSurface = SmartThingsVivid.DarkText,
            surfaceVariant = SmartThingsVivid.DarkCardActive,
            onSurfaceVariant = SmartThingsVivid.DarkSubtext,
            outline = Color(0xFF2B3648),
            error = SmartThingsVivid.Coral,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = SmartThingsVivid.Blue,
            onPrimary = Color.White,
            secondary = SmartThingsVivid.Emerald,
            onSecondary = Color.White,
            tertiary = SmartThingsVivid.Cyan,
            background = SmartThingsVivid.LightTransparentBg,
            onBackground = SmartThingsVivid.LightText,
            surface = SmartThingsVivid.LightCard,
            onSurface = SmartThingsVivid.LightText,
            surfaceVariant = SmartThingsVivid.LightCardActive,
            onSurfaceVariant = SmartThingsVivid.LightSubtext,
            outline = Color(0xFFCBD5E1).copy(alpha = 0.7f),
            error = SmartThingsVivid.Coral,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalAppLang provides lang) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
