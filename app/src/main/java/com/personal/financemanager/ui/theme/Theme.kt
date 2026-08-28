package com.personal.financemanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Visual language for the finance app.
 * The palette deliberately keeps the canvas quiet and reserves saturated colors
 * for money, alerts and actions so dense financial screens remain easy to scan.
 */
private val Emerald = Color(0xFF079B78)
private val EmeraldDeep = Color(0xFF006B59)
private val Mint = Color(0xFFDDF7F0)
private val Blue = Color(0xFF3D78EA)
private val Amber = Color(0xFFE6A129)
private val CanvasLight = Color(0xFFF5F8F7)
private val Ink = Color(0xFF152321)
private val Coral = Color(0xFFD65C63)

internal data class FinanceSemanticColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val elevatedCard: Color,
    val softCard: Color,
    val heroStart: Color,
    val heroMiddle: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val incomeContainer: Color,
    val expenseContainer: Color
)

private val LightSemanticColors = FinanceSemanticColors(
    income = Color(0xFF0A9A68),
    expense = Color(0xFFD6535C),
    transfer = Blue,
    successContainer = Color(0xFFE2F7EE),
    onSuccessContainer = Color(0xFF0C5B42),
    warningContainer = Color(0xFFFFF2D8),
    onWarningContainer = Color(0xFF735013),
    infoContainer = Color(0xFFEAF1FE),
    onInfoContainer = Color(0xFF30568E),
    elevatedCard = Color(0xFFFFFFFF),
    softCard = Color(0xFFF0F5F3),
    heroStart = Color(0xFF13B68D),
    heroMiddle = Color(0xFF078A78),
    heroEnd = Color(0xFF00645B),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xFFD4F4EA),
    incomeContainer = Color(0xFFE8F8F1),
    expenseContainer = Color(0xFFFFECEE)
)

private val DarkSemanticColors = FinanceSemanticColors(
    income = Color(0xFF68D8A7),
    expense = Color(0xFFFFB2B6),
    transfer = Color(0xFF9DBBFF),
    successContainer = Color(0xFF153E32),
    onSuccessContainer = Color(0xFFB8F0D8),
    warningContainer = Color(0xFF483718),
    onWarningContainer = Color(0xFFFFDEA3),
    infoContainer = Color(0xFF203551),
    onInfoContainer = Color(0xFFC8DCFF),
    elevatedCard = Color(0xFF15211F),
    softCard = Color(0xFF1B2926),
    heroStart = Color(0xFF159B7D),
    heroMiddle = Color(0xFF0B7164),
    heroEnd = Color(0xFF064C47),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xFFC2E9DD),
    incomeContainer = Color(0xFF153A30),
    expenseContainer = Color(0xFF48272B)
)

/** Shared layout tokens. Keeping these values in one place prevents subtle
 * spacing drift as the same visual language expands to more screens. */
internal object FinanceSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val pageHorizontal = 16.dp
    val sectionHorizontal = 20.dp
}

internal object FinanceSizes {
    val minTouchTarget = 48.dp
    val iconTile = 44.dp
    val iconButton = 48.dp
    val progressHeight = 7.dp
}

private val LocalFinanceSemanticColors = staticCompositionLocalOf { LightSemanticColors }

internal object FinanceThemeTokens {
    val colors: FinanceSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFinanceSemanticColors.current
}

private val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = EmeraldDeep,
    secondary = Blue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EEFF),
    onSecondaryContainer = Color(0xFF234A8A),
    tertiary = Amber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF0CF),
    onTertiaryContainer = Color(0xFF654500),
    background = CanvasLight,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF3F1),
    onSurfaceVariant = Color(0xFF667572),
    outline = Color(0xFFA5B2AF),
    outlineVariant = Color(0xFFDCE5E2),
    error = Coral,
    onError = Color.White,
    errorContainer = Color(0xFFFFE7E8),
    onErrorContainer = Color(0xFF7D252C)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF54D5B2),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF0E5043),
    onPrimaryContainer = Color(0xFFB9F1DF),
    secondary = Color(0xFFB7C9FF),
    onSecondary = Color(0xFF173467),
    secondaryContainer = Color(0xFF253B6A),
    onSecondaryContainer = Color(0xFFD9E2FF),
    tertiary = Color(0xFFFFCC73),
    onTertiary = Color(0xFF402D00),
    tertiaryContainer = Color(0xFF594000),
    onTertiaryContainer = Color(0xFFFFE0A3),
    background = Color(0xFF0D1513),
    onBackground = Color(0xFFE5EFEC),
    surface = Color(0xFF131E1C),
    onSurface = Color(0xFFE5EFEC),
    surfaceVariant = Color(0xFF202E2A),
    onSurfaceVariant = Color(0xFFB9C6C2),
    outline = Color(0xFF7F908B),
    outlineVariant = Color(0xFF34443F),
    error = Color(0xFFFFB2B6),
    onError = Color(0xFF69000D),
    errorContainer = Color(0xFF5C252A),
    onErrorContainer = Color(0xFFFFDADB)
)

private val AppFont = FontFamily.SansSerif

private fun textStyle(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = AppFont,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight
)

private val FinanceTypography = Typography(
    displayLarge = textStyle(44, 54, FontWeight.Bold),
    displayMedium = textStyle(36, 46, FontWeight.Bold),
    displaySmall = textStyle(30, 39, FontWeight.Bold),
    headlineLarge = textStyle(27, 35, FontWeight.Bold),
    headlineMedium = textStyle(23, 31, FontWeight.Bold),
    headlineSmall = textStyle(21, 29, FontWeight.Bold),
    titleLarge = textStyle(20, 28, FontWeight.Bold),
    titleMedium = textStyle(16, 24, FontWeight.Bold),
    titleSmall = textStyle(14, 21, FontWeight.Medium),
    bodyLarge = textStyle(16, 25),
    bodyMedium = textStyle(14, 22),
    bodySmall = textStyle(12, 19),
    labelLarge = textStyle(14, 20, FontWeight.Bold),
    labelMedium = textStyle(12, 18, FontWeight.Medium),
    labelSmall = textStyle(11, 16, FontWeight.Medium)
)

private val FinanceShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun FinanceManagerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(
        LocalFinanceSemanticColors provides if (dark) DarkSemanticColors else LightSemanticColors
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = FinanceTypography,
            shapes = FinanceShapes,
            content = content
        )
    }
}
