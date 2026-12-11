package de.pr.camp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SmartThingsVivid {
    val Blue = Color(0xFF1572E8)
    val BlueBright = Color(0xFF3B8EFF)
    val Amber = Color(0xFFFFB800)
    val AmberLight = Color(0xFFB45309)
    val Cyan = Color(0xFF00B8D9)
    val Emerald = Color(0xFF10B981)
    val Violet = Color(0xFF8B5CF6)
    val Coral = Color(0xFFFF5A36)

    val DarkBg = Color(0xFF090C10)
    val DarkCard = Color(0xFF171C24)
    val DarkCardActive = Color(0xFF222C3A)
    val DarkText = Color(0xFFF8FAFC)
    val DarkSubtext = Color(0xFF9FB0C3)

    val LightTransparentBg = Color.Transparent
    val LightCard = Color.White.copy(alpha = 0.78f)
    val LightCardActive = Color(0xFFEAF2FF).copy(alpha = 0.90f)
    val LightText = Color(0xFF0F172A)
    val LightSubtext = Color(0xFF334155)

}

@Immutable
data class TileTokens(
    val cardOff: Color,
    val cardOn: Color,
    val borderOff: Color,
    val borderOn: Color,
    val powerBgOff: Color,
    val powerBgOn: Color,
    val powerIconOff: Color,
    val powerIconOn: Color,
    val warmAccent: Color
)

val LocalTileTokens = staticCompositionLocalOf {
    TileTokens(
        cardOff = SmartThingsVivid.DarkCard,
        cardOn = SmartThingsVivid.DarkCardActive,
        borderOff = Color(0xFF253041),
        borderOn = SmartThingsVivid.BlueBright.copy(alpha = 0.55f),
        powerBgOff = Color(0xFF232C39),
        powerBgOn = SmartThingsVivid.Blue,
        powerIconOff = SmartThingsVivid.DarkSubtext,
        powerIconOn = Color.White,
        warmAccent = SmartThingsVivid.Amber
    )
}

private val CampTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
)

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
            outline = Color(0xFFD5DFEB),
            error = SmartThingsVivid.Coral,
            onError = Color.White
        )
    }

    val tiles = if (dark) {
        TileTokens(
            cardOff = SmartThingsVivid.DarkCard,
            cardOn = SmartThingsVivid.DarkCardActive,
            borderOff = Color(0xFF253041),
            borderOn = SmartThingsVivid.BlueBright.copy(alpha = 0.55f),
            powerBgOff = Color(0xFF232C39),
            powerBgOn = SmartThingsVivid.Blue,
            powerIconOff = SmartThingsVivid.DarkSubtext,
            powerIconOn = Color.White,
            warmAccent = SmartThingsVivid.Amber
        )
    } else {
        TileTokens(
            cardOff = SmartThingsVivid.LightCard,
            cardOn = SmartThingsVivid.LightCardActive,
            borderOff = Color(0xFFDCE4EE),
            borderOn = SmartThingsVivid.Blue.copy(alpha = 0.45f),
            powerBgOff = Color(0xFFE9EFF6),
            powerBgOn = SmartThingsVivid.Blue,
            powerIconOff = SmartThingsVivid.LightSubtext,
            powerIconOn = Color.White,
            warmAccent = SmartThingsVivid.AmberLight
        )
    }

    CompositionLocalProvider(
        LocalAppLang provides lang,
        LocalTileTokens provides tiles
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = CampTypography,
            content = content
        )
    }
}
