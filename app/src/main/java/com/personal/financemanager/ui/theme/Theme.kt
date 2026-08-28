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
 * Material 3 visual language for ModiriatMali.
 *
 * The UI intentionally uses one strong brand color (indigo), one semantic
 * financial accent (teal) and quiet neutral surfaces. Income/expense colors
 * are never used as decoration; they only communicate meaning.
 */
private val Indigo = Color(0xFF5B5BD6)
private val IndigoDark = Color(0xFF4040A8)
private val IndigoSoft = Color(0xFFE8E7FF)
private val Teal = Color(0xFF008B78)
private val TealSoft = Color(0xFFD9F4ED)
private val Amber = Color(0xFF9A6700)
private val Rose = Color(0xFFC33C54)
private val Canvas = Color(0xFFF7F8FC)
private val Ink = Color(0xFF1A1B21)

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
    income = Color(0xFF007A5E),
    expense = Rose,
    transfer = Indigo,
    successContainer = TealSoft,
    onSuccessContainer = Color(0xFF005142),
    warningContainer = Color(0xFFFFEFCB),
    onWarningContainer = Color(0xFF684900),
    infoContainer = IndigoSoft,
    onInfoContainer = Color(0xFF35358E),
    elevatedCard = Color(0xFFFFFFFF),
    softCard = Color(0xFFF0F1F7),
    heroStart = Color(0xFF6464E8),
    heroMiddle = Color(0xFF5050C4),
    heroEnd = Color(0xFF363694),
    onHero = Color.White,
    onHeroMuted = Color(0xFFE3E3FF),
    incomeContainer = Color(0xFFE3F6EF),
    expenseContainer = Color(0xFFFFE9ED)
)

private val DarkSemanticColors = FinanceSemanticColors(
    income = Color(0xFF67D9B7),
    expense = Color(0xFFFFB1BE),
    transfer = Color(0xFFC1C2FF),
    successContainer = Color(0xFF123D35),
    onSuccessContainer = Color(0xFFB4F1DF),
    warningContainer = Color(0xFF483712),
    onWarningContainer = Color(0xFFFFDFA0),
    infoContainer = Color(0xFF30305F),
    onInfoContainer = Color(0xFFE2E1FF),
    elevatedCard = Color(0xFF1B1C23),
    softCard = Color(0xFF23242C),
    heroStart = Color(0xFF6868E7),
    heroMiddle = Color(0xFF4D4DB5),
    heroEnd = Color(0xFF33337B),
    onHero = Color.White,
    onHeroMuted = Color(0xFFE1E0FF),
    incomeContainer = Color(0xFF123A31),
    expenseContainer = Color(0xFF49242D)
)

/** Spacing scale shared by every screen. */
internal object FinanceSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 40.dp
    val pageHorizontal = 16.dp
    val sectionHorizontal = 20.dp
}

internal object FinanceSizes {
    val minTouchTarget = 48.dp
    val iconTile = 46.dp
    val iconButton = 48.dp
    val progressHeight = 8.dp
    val maxContentWidth = 980.dp
    val maxFormWidth = 720.dp
}

private val LocalFinanceSemanticColors = staticCompositionLocalOf { LightSemanticColors }

internal object FinanceThemeTokens {
    val colors: FinanceSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFinanceSemanticColors.current
}

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = IndigoSoft,
    onPrimaryContainer = Color(0xFF262670),
    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = TealSoft,
    onSecondaryContainer = Color(0xFF004D40),
    tertiary = Amber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8A3),
    onTertiaryContainer = Color(0xFF3F2D00),
    background = Canvas,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0F1F6),
    onSurfaceVariant = Color(0xFF666772),
    outline = Color(0xFF92939D),
    outlineVariant = Color(0xFFE1E2EA),
    error = Rose,
    onError = Color.White,
    errorContainer = Color(0xFFFFDDE4),
    onErrorContainer = Color(0xFF6F1528)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC3C2FF),
    onPrimary = Color(0xFF292967),
    primaryContainer = Color(0xFF3E3E8E),
    onPrimaryContainer = Color(0xFFE5E4FF),
    secondary = Color(0xFF74DCC3),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF075044),
    onSecondaryContainer = Color(0xFFB0F2DF),
    tertiary = Color(0xFFFFD273),
    onTertiary = Color(0xFF402E00),
    tertiaryContainer = Color(0xFF5B4400),
    onTertiaryContainer = Color(0xFFFFE5A3),
    background = Color(0xFF111218),
    onBackground = Color(0xFFE7E7EE),
    surface = Color(0xFF191A20),
    onSurface = Color(0xFFE7E7EE),
    surfaceVariant = Color(0xFF292A33),
    onSurfaceVariant = Color(0xFFC6C5CF),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF3D3E47),
    error = Color(0xFFFFB1BE),
    onError = Color(0xFF680018),
    errorContainer = Color(0xFF8A1731),
    onErrorContainer = Color(0xFFFFD9E0)
)

private val AppFont = FontFamily.SansSerif

private fun textStyle(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = AppFont,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = 0.sp
)

private val FinanceTypography = Typography(
    displayLarge = textStyle(45, 56, FontWeight.Bold),
    displayMedium = textStyle(36, 46, FontWeight.Bold),
    displaySmall = textStyle(31, 40, FontWeight.Bold),
    headlineLarge = textStyle(28, 37, FontWeight.Bold),
    headlineMedium = textStyle(24, 33, FontWeight.Bold),
    headlineSmall = textStyle(21, 29, FontWeight.Bold),
    titleLarge = textStyle(20, 29, FontWeight.Bold),
    titleMedium = textStyle(16, 24, FontWeight.SemiBold),
    titleSmall = textStyle(14, 21, FontWeight.SemiBold),
    bodyLarge = textStyle(16, 25),
    bodyMedium = textStyle(14, 22),
    bodySmall = textStyle(12, 19),
    labelLarge = textStyle(14, 20, FontWeight.SemiBold),
    labelMedium = textStyle(12, 18, FontWeight.SemiBold),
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
