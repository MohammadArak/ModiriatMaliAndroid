package com.personal.financemanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.financemanager.R

private val Teal = Color(0xFF006B68)
private val TealDark = Color(0xFF004E4C)
private val Aqua = Color(0xFFB9EFDF)
private val SurfaceLight = Color(0xFFF7FAFC)
private val Ink = Color(0xFF17252A)
private val Coral = Color(0xFFB84D4D)

internal val FinancePageBackground = Color(0xFFF7FAFC)
internal val FinanceCardBackground = Color.White
internal val FinanceTextPrimary = Color(0xFF17252A)
internal val FinanceTextSecondary = Color(0xFF53666C)
internal val FinanceIncome = Color(0xFF17835E)
internal val FinanceExpense = Color(0xFFB84D4D)
internal val FinanceAccentBlue = Color(0xFF4A72D8)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Aqua,
    onPrimaryContainer = TealDark,
    secondary = Color(0xFF496B72),
    background = SurfaceLight,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE8F0F2),
    onSurfaceVariant = Color(0xFF53666C),
    error = Coral
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF69D5C4),
    onPrimary = Color(0xFF003735),
    primaryContainer = TealDark,
    onPrimaryContainer = Aqua,
    background = Color(0xFF0E1714),
    onBackground = Color(0xFFE4F1EC),
    surface = Color(0xFF14201C),
    onSurface = Color(0xFFE4F1EC),
    surfaceVariant = Color(0xFF22302B),
    onSurfaceVariant = Color(0xFFB9C9C2)
)

private val Vazir = FontFamily(
    Font(R.font.vazir_regular, FontWeight.Normal),
    Font(R.font.vazir_medium, FontWeight.Medium),
    Font(R.font.vazir_bold, FontWeight.Bold)
)

private val FinanceTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold),
        displayMedium = base.displayMedium.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold),
        displaySmall = base.displaySmall.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold),
        bodySmall = base.bodySmall.copy(fontFamily = Vazir),
        bodyLarge = base.bodyLarge.copy(fontFamily = Vazir),
        bodyMedium = base.bodyMedium.copy(fontFamily = Vazir),
        labelLarge = base.labelLarge.copy(fontFamily = Vazir, fontWeight = FontWeight.Bold)
    )
}

private val FinanceShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun FinanceManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = FinanceTypography,
        shapes = FinanceShapes,
        content = content
    )
}
