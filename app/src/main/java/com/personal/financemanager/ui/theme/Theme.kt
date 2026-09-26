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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.financemanager.R

/**
 * Visual language for the finance app: "navy and gold".
 *
 * Every tone below comes from Material Color Utilities tonal palettes (navy seed
 * #1F2A5C, gold #C9A227). Income/expense/warning hues are harmonized toward the
 * navy seed so they sit in the same family, and all text pairs meet 4.5:1.
 * Saturated color is reserved for money, alerts and primary actions; gold is a
 * sparing accent for highlights and goals.
 */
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
    val hero: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroTile: Color,
    val heroAccent: Color,
    val gold: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val incomeContainer: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val transferContainer: Color,
    val chartIncome: Color,
    val chartExpense: Color
)

private val LightSemanticColors = FinanceSemanticColors(
    income = Color(0xFF006C50),
    expense = Color(0xFFB7164F),
    transfer = Color(0xFF45464F),
    successContainer = Color(0xFFDDF5EA),
    onSuccessContainer = Color(0xFF00513B),
    warningContainer = Color(0xFFFFEEE1),
    onWarningContainer = Color(0xFF6B3B00),
    infoContainer = Color(0xFFF0EFFF),
    onInfoContainer = Color(0xFF222C5F),
    elevatedCard = Color(0xFFFFFFFF),
    softCard = Color(0xFFF5F2F7),
    hero = Color(0xFF162153),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xFFB9C3FF),
    heroTile = Color(0x1FFFFFFF),
    heroAccent = Color(0xFFECC246),
    gold = Color(0xFF927300),
    goldContainer = Color(0xFFFFE08E),
    onGoldContainer = Color(0xFF3D2E00),
    incomeContainer = Color(0xFFDDF5EA),
    expenseContainer = Color(0xFFFFECEE),
    onExpenseContainer = Color(0xFF900039),
    transferContainer = Color(0xFFF0EDF1),
    chartIncome = Color(0xFF006C50),
    chartExpense = Color(0xFFFF869F)
)

private val DarkSemanticColors = FinanceSemanticColors(
    income = Color(0xFF70DAB1),
    expense = Color(0xFFFFB2BF),
    transfer = Color(0xFFC6C5D0),
    successContainer = Color(0xFF0F3A2E),
    onSuccessContainer = Color(0xFF8CF7CD),
    warningContainer = Color(0xFF4A2A0C),
    onWarningContainer = Color(0xFFFFDCBF),
    infoContainer = Color(0xFF2A3462),
    onInfoContainer = Color(0xFFDDE1FF),
    elevatedCard = Color(0xFF1F1F23),
    softCard = Color(0xFF1B1B1F),
    hero = Color(0xFF222C5F),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xFFB9C3FF),
    heroTile = Color(0x1FFFFFFF),
    heroAccent = Color(0xFFECC246),
    gold = Color(0xFFCEA72C),
    goldContainer = Color(0xFF584400),
    onGoldContainer = Color(0xFFFFE08E),
    incomeContainer = Color(0xFF0F3A2E),
    expenseContainer = Color(0xFF4A1424),
    onExpenseContainer = Color(0xFFFFD9DE),
    transferContainer = Color(0xFF2A2A2D),
    chartIncome = Color(0xFF70DAB1),
    chartExpense = Color(0xFFFF869F)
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
    val progressHeight = 8.dp
}

private val LocalFinanceSemanticColors = staticCompositionLocalOf { LightSemanticColors }

internal object FinanceThemeTokens {
    val colors: FinanceSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFinanceSemanticColors.current
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF394377),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF222C5F),
    inversePrimary = Color(0xFFB9C3FF),
    secondary = Color(0xFF5A5D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFE1F9),
    onSecondaryContainer = Color(0xFF424659),
    tertiary = Color(0xFF755B00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE08E),
    onTertiaryContainer = Color(0xFF3D2E00),
    background = Color(0xFFFBF8FD),
    onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFFBF8FD),
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = Color(0xFF45464F),
    surfaceTint = Color(0xFF394377),
    inverseSurface = Color(0xFF303034),
    inverseOnSurface = Color(0xFFF3F0F4),
    outline = Color(0xFF767680),
    outlineVariant = Color(0xFFC6C5D0),
    surfaceBright = Color(0xFFFBF8FD),
    surfaceDim = Color(0xFFDBD9DD),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2F7),
    surfaceContainer = Color(0xFFF0EDF1),
    surfaceContainerHigh = Color(0xFFEAE7EC),
    surfaceContainerHighest = Color(0xFFE4E1E6),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    scrim = Color(0xFF000000)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF222C5F),
    primaryContainer = Color(0xFF394377),
    onPrimaryContainer = Color(0xFFDDE1FF),
    inversePrimary = Color(0xFF394377),
    secondary = Color(0xFFC3C5DD),
    onSecondary = Color(0xFF2C2F42),
    secondaryContainer = Color(0xFF424659),
    onSecondaryContainer = Color(0xFFDFE1F9),
    tertiary = Color(0xFFECC246),
    onTertiary = Color(0xFF3D2E00),
    tertiaryContainer = Color(0xFF584400),
    onTertiaryContainer = Color(0xFFFFE08E),
    background = Color(0xFF131316),
    onBackground = Color(0xFFE4E1E6),
    surface = Color(0xFF131316),
    onSurface = Color(0xFFE4E1E6),
    surfaceVariant = Color(0xFF45464F),
    onSurfaceVariant = Color(0xFFC6C5D0),
    surfaceTint = Color(0xFFB9C3FF),
    inverseSurface = Color(0xFFE4E1E6),
    inverseOnSurface = Color(0xFF303034),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF45464F),
    surfaceBright = Color(0xFF39393C),
    surfaceDim = Color(0xFF131316),
    surfaceContainerLowest = Color(0xFF0E0E11),
    surfaceContainerLow = Color(0xFF1B1B1F),
    surfaceContainer = Color(0xFF1F1F23),
    surfaceContainerHigh = Color(0xFF2A2A2D),
    surfaceContainerHighest = Color(0xFF353438),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000)
)

/** Vazirmatn (SIL OFL 1.1) — bundled so Persian text renders consistently on every device. */
private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold)
)

private fun textStyle(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Vazirmatn,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight
)

private val FinanceTypography = Typography(
    displayLarge = textStyle(44, 56, FontWeight.ExtraBold),
    displayMedium = textStyle(36, 46, FontWeight.ExtraBold),
    displaySmall = textStyle(32, 42, FontWeight.ExtraBold),
    headlineLarge = textStyle(28, 38, FontWeight.ExtraBold),
    headlineMedium = textStyle(24, 34, FontWeight.ExtraBold),
    headlineSmall = textStyle(22, 30, FontWeight.ExtraBold),
    titleLarge = textStyle(20, 28, FontWeight.Bold),
    titleMedium = textStyle(17, 26, FontWeight.Bold),
    titleSmall = textStyle(15, 22, FontWeight.SemiBold),
    bodyLarge = textStyle(16, 26),
    bodyMedium = textStyle(14, 23),
    bodySmall = textStyle(12, 19),
    labelLarge = textStyle(14, 20, FontWeight.Bold),
    labelMedium = textStyle(12, 18, FontWeight.SemiBold),
    labelSmall = textStyle(11, 16, FontWeight.Medium)
)

private val FinanceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
