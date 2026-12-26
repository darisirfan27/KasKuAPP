package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class KasKuSemanticColors(
    val income: Color,
    val incomeSoft: Color,
    val expense: Color,
    val expenseSoft: Color,
    val transfer: Color,
    val transferSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color
)

private val LightSemanticColors = KasKuSemanticColors(
    income = IncomeGreen,
    incomeSoft = IncomeGreenSoft,
    expense = ExpenseCoral,
    expenseSoft = ExpenseCoralSoft,
    transfer = TransferBlue,
    transferSoft = TransferBlueSoft,
    warning = WarningAmber,
    warningSoft = WarningAmberSoft,
    cardBorder = OutlineHairline,
    heroStart = EmeraldPrimary,
    heroEnd = EmeraldDeep
)

private val DarkSemanticColors = KasKuSemanticColors(
    income = IncomeGreenDark,
    incomeSoft = IncomeGreenDarkSoft,
    expense = ExpenseCoralDark,
    expenseSoft = ExpenseCoralDarkSoft,
    transfer = TransferBlueDark,
    transferSoft = TransferBlueDarkSoft,
    warning = DarkGoldAccent,
    warningSoft = DarkGoldContainer,
    cardBorder = DarkOutlineVariant,
    heroStart = Color(0xFF145646),
    heroEnd = Color(0xFF0A2E25)
)

val LocalKasKuColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = GoldAccent,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = SlateTeal,
    onTertiary = Color.White,
    tertiaryContainer = SlateTealContainer,
    onTertiaryContainer = OnSlateTealContainer,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = PureCard,
    onSurface = InkPrimary,
    surfaceVariant = SoftPaperVariant,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
    outlineVariant = OutlineHairline,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkOnEmerald,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkOnEmeraldContainer,
    secondary = DarkGoldAccent,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = DarkOnGoldContainer,
    tertiary = Color(0xFF83CBD4),
    onTertiary = Color(0xFF00363C),
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkCard,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkErrorRed,
    onError = Color(0xFF601410)
)

private val KasKuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KasKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalKasKuColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = KasKuShapes,
            content = content
        )
    }
}
