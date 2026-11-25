package dev.juniorz.buscore.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * BusCore palette, shared with the web app (web/src/app/styles/globals.css): fresh teal on paper
 * in light, deep sea-glass in dark. Never violet. No dynamic colour: the brand stays the same on
 * every phone.
 */

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF0A7C80),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD5F0ED),
        onPrimaryContainer = Color(0xFF065A60),
        secondary = Color(0xFF1C74B8),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCEDFA),
        onSecondaryContainer = Color(0xFF0E3D63),
        tertiary = Color(0xFF12805A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD9F4E8),
        onTertiaryContainer = Color(0xFF0B4A34),
        error = Color(0xFFC23B33),
        onError = Color.White,
        errorContainer = Color(0xFFFDE3DF),
        onErrorContainer = Color(0xFF7A1E18),
        background = Color(0xFFF4F8F7),
        onBackground = Color(0xFF0B2A2E),
        surface = Color(0xFFF4F8F7),
        onSurface = Color(0xFF0B2A2E),
        surfaceVariant = Color(0xFFEBF2F0),
        onSurfaceVariant = Color(0xFF52707A),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFEFF5F3),
        surfaceContainerHigh = Color(0xFFEBF2F0),
        surfaceContainerHighest = Color(0xFFDFE9E6),
        outline = Color(0xFFB5C8C4),
        outlineVariant = Color(0xFFD6E2DF),
        inverseSurface = Color(0xFF0D1B1E),
        inverseOnSurface = Color(0xFFE4F2F0),
        inversePrimary = Color(0xFF3DD1C5),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF3DD1C5),
        onPrimary = Color(0xFF042220),
        primaryContainer = Color(0xFF0F3735),
        onPrimaryContainer = Color(0xFF79E6DC),
        secondary = Color(0xFF6CC0FF),
        onSecondary = Color(0xFF04223A),
        secondaryContainer = Color(0xFF0E2D44),
        onSecondaryContainer = Color(0xFFBFE2FF),
        tertiary = Color(0xFF4CD69B),
        onTertiary = Color(0xFF032418),
        tertiaryContainer = Color(0xFF0D3226),
        onTertiaryContainer = Color(0xFFA8F0CF),
        error = Color(0xFFFF7D70),
        onError = Color(0xFF3D0905),
        errorContainer = Color(0xFF3D1815),
        onErrorContainer = Color(0xFFFFC9C2),
        background = Color(0xFF071214),
        onBackground = Color(0xFFE4F2F0),
        surface = Color(0xFF071214),
        onSurface = Color(0xFFE4F2F0),
        surfaceVariant = Color(0xFF132629),
        onSurfaceVariant = Color(0xFF8EADB1),
        surfaceContainerLowest = Color(0xFF050D0F),
        surfaceContainerLow = Color(0xFF0D1B1E),
        surfaceContainer = Color(0xFF10211F),
        surfaceContainerHigh = Color(0xFF132629),
        surfaceContainerHighest = Color(0xFF1A3236),
        outline = Color(0xFF2C4B50),
        outlineVariant = Color(0xFF1D3539),
        inverseSurface = Color(0xFFE4F2F0),
        inverseOnSurface = Color(0xFF0D1B1E),
        inversePrimary = Color(0xFF0A7C80),
    )

/** Status colours Material 3 has no slot for (warn, info, fresh accent), per theme. */
@Immutable
data class BcStatusColors(
    val fresh: Color,
    val success: Color,
    val successSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val mark: Color,
)

private val LightStatus =
    BcStatusColors(
        fresh = Color(0xFF12B886),
        success = Color(0xFF12805A),
        successSoft = Color(0xFFD9F4E8),
        warn = Color(0xFFA8620A),
        warnSoft = Color(0xFFFCEFD6),
        info = Color(0xFF1C74B8),
        infoSoft = Color(0xFFDCEDFA),
        danger = Color(0xFFC23B33),
        dangerSoft = Color(0xFFFDE3DF),
        mark = Color(0xFFFFE58F),
    )

private val DarkStatus =
    BcStatusColors(
        fresh = Color(0xFF4FE3A8),
        success = Color(0xFF4CD69B),
        successSoft = Color(0xFF0D3226),
        warn = Color(0xFFF2B55C),
        warnSoft = Color(0xFF3A2B11),
        info = Color(0xFF6CC0FF),
        infoSoft = Color(0xFF0E2D44),
        danger = Color(0xFFFF7D70),
        dangerSoft = Color(0xFF3D1815),
        mark = Color(0xFF5C4A0C),
    )

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val Base = Typography()

private fun TextStyle.tight(
    weight: FontWeight,
    tracking: Double = -0.02,
) = copy(fontWeight = weight, letterSpacing = tracking.em)

private val BcTypography =
    Typography(
        displaySmall = Base.displaySmall.tight(FontWeight.SemiBold),
        headlineLarge = Base.headlineLarge.tight(FontWeight.SemiBold),
        headlineMedium = Base.headlineMedium.tight(FontWeight.SemiBold),
        headlineSmall = Base.headlineSmall.tight(FontWeight.SemiBold),
        titleLarge = Base.titleLarge.tight(FontWeight.SemiBold, -0.01),
        titleMedium = Base.titleMedium.tight(FontWeight.SemiBold, -0.005),
        titleSmall = Base.titleSmall.tight(FontWeight.SemiBold, 0.0),
        bodyLarge = Base.bodyLarge.copy(lineHeight = 26.sp),
        bodyMedium = Base.bodyMedium.copy(lineHeight = 22.sp),
        bodySmall = Base.bodySmall,
        labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.Medium),
        labelSmall = Base.labelSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.06.em),
    )

/** Monospace for timestamps, part numbers and hashes. */
val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 0.sp)

private val BcShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

@Composable
fun BusCoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = BcTypography,
            shapes = BcShapes,
            content = content,
        )
    }
}

/** Shortcut: `BusCore.status.warn`. */
object BusCore {
    val status: BcStatusColors
        @Composable get() = LocalStatusColors.current
}
