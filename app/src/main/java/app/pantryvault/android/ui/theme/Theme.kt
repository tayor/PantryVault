package app.pantryvault.android.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class FreshnessColors(
    val expiredBg: Color,
    val expiredFg: Color,
    val criticalBg: Color,
    val criticalFg: Color,
    val soonBg: Color,
    val soonFg: Color,
    val freshBg: Color,
    val freshFg: Color,
)

private val LightFreshnessColors = FreshnessColors(
    expiredBg = FreshnessExpiredBgLight,
    expiredFg = FreshnessExpiredFgLight,
    criticalBg = FreshnessCriticalBgLight,
    criticalFg = FreshnessCriticalFgLight,
    soonBg = FreshnessSoonBgLight,
    soonFg = FreshnessSoonFgLight,
    freshBg = FreshnessFreshBgLight,
    freshFg = FreshnessFreshFgLight,
)

private val DarkFreshnessColors = FreshnessColors(
    expiredBg = FreshnessExpiredBgDark,
    expiredFg = FreshnessExpiredFgDark,
    criticalBg = FreshnessCriticalBgDark,
    criticalFg = FreshnessCriticalFgDark,
    soonBg = FreshnessSoonBgDark,
    soonFg = FreshnessSoonFgDark,
    freshBg = FreshnessFreshBgDark,
    freshFg = FreshnessFreshFgDark,
)

val LocalFreshnessColors = staticCompositionLocalOf { LightFreshnessColors }

private val DarkColorScheme = darkColorScheme(
    primary = SagePrimaryDark,
    onPrimary = OnSagePrimaryDark,
    primaryContainer = SageContainerDark,
    onPrimaryContainer = OnSageContainerDark,
    secondary = TerracottaSecondaryDark,
    onSecondary = OnTerracottaSecondaryDark,
    secondaryContainer = TerracottaContainerDark,
    onSecondaryContainer = OnTerracottaContainerDark,
    tertiary = SlateTealTertiaryDark,
    onTertiary = OnSlateTealTertiaryDark,
    tertiaryContainer = SlateTealContainerDark,
    onTertiaryContainer = OnSlateTealContainerDark,
    error = ErrorRedDark,
    onError = OnErrorRedDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = DeepForestBackgroundDark,
    onBackground = WarmPaperDark,
    surface = DeepForestSurfaceDark,
    onSurface = WarmPaperDark,
    surfaceVariant = DeepForestSurfaceVariantDark,
    onSurfaceVariant = DeepForestOnSurfaceVariantDark,
    outline = DeepForestOutlineDark,
    outlineVariant = DeepForestOutlineVariantDark,
    surfaceContainerLowest = DeepForestSurfaceContainerLowestDark,
    surfaceContainerLow = DeepForestSurfaceContainerLowDark,
    surfaceContainer = DeepForestSurfaceContainerDark,
    surfaceContainerHigh = DeepForestSurfaceContainerHighDark,
    surfaceContainerHighest = DeepForestSurfaceContainerHighestDark,
)

private val LightColorScheme = lightColorScheme(
    primary = SagePrimaryLight,
    onPrimary = OnSagePrimaryLight,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = OnSageContainerLight,
    secondary = TerracottaSecondaryLight,
    onSecondary = OnTerracottaSecondaryLight,
    secondaryContainer = TerracottaContainerLight,
    onSecondaryContainer = OnTerracottaContainerLight,
    tertiary = SlateTealTertiaryLight,
    onTertiary = OnSlateTealTertiaryLight,
    tertiaryContainer = SlateTealContainerLight,
    onTertiaryContainer = OnSlateTealContainerLight,
    error = ErrorRedLight,
    onError = OnErrorRedLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = AlabasterBackgroundLight,
    onBackground = WarmInkLight,
    surface = WarmSurfaceLight,
    onSurface = WarmInkLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurfaceVariant = WarmOnSurfaceVariantLight,
    outline = WarmOutlineLight,
    outlineVariant = WarmOutlineVariantLight,
    surfaceContainerLowest = WarmSurfaceContainerLowestLight,
    surfaceContainerLow = WarmSurfaceContainerLowLight,
    surfaceContainer = WarmSurfaceContainerLight,
    surfaceContainerHigh = WarmSurfaceContainerHighLight,
    surfaceContainerHighest = WarmSurfaceContainerHighestLight,
)

val PantryVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PantryVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val freshnessColors = if (darkTheme) DarkFreshnessColors else LightFreshnessColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalFreshnessColors provides freshnessColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = PantryVaultShapes,
            content = content,
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) = PantryVaultTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
