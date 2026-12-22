package com.v2ray.ang.ui.mobile.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * My代理 brand palette: warm orange accent on a warm neutral canvas, paired with the
 * black-on-white M launcher icon. Shadowed surface tiers give cards clear depth without
 * relying on heavy borders.
 */
private val LightColor = lightColorScheme(
    primary = Color(0xFFF97910), // Brand orange
    onPrimary = Color(0xFF1F1200), // Deep ink for high-contrast labels on orange
    primaryContainer = Color(0xFFFFE3CC), // Soft apricot
    onPrimaryContainer = Color(0xFF3A1A00), // Deep brown
    secondary = Color(0xFF24242A), // Ink black
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9E7E3), // Warm stone
    onSecondaryContainer = Color(0xFF1C1B1F),
    tertiary = Color(0xFF008F73), // Status teal-green
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD4F5EC),
    onTertiaryContainer = Color(0xFF00291A),
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFFE0DE),
    onError = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFAF8F5), // Warm off-white
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF0ECE6),
    onSurfaceVariant = Color(0xFF57534E),
    outline = Color(0xFF8C857D),
    outlineVariant = Color(0xFFDDD7CF),
    inverseSurface = Color(0xFF2B2927),
    inverseOnSurface = Color(0xFFF7F4F0),
    inversePrimary = Color(0xFFFFB36B),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFFF97910),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF9F6),
    surfaceContainer = Color(0xFFF5F2ED),
    surfaceContainerHigh = Color(0xFFEFEBE5),
    surfaceContainerHighest = Color(0xFFE8E3DC),
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFFFF9F4D), // Luminous brand orange
    onPrimary = Color(0xFF2B1400),
    primaryContainer = Color(0xFF7A3C00),
    onPrimaryContainer = Color(0xFFFFE3CC),
    secondary = Color(0xFFE4DFD9), // Warm pearl
    onSecondary = Color(0xFF24211E),
    secondaryContainer = Color(0xFF35322F),
    onSecondaryContainer = Color(0xFFE4DFD9),
    tertiary = Color(0xFF3CE0B0), // Neon teal for a tech accent
    onTertiary = Color(0xFF00261C),
    tertiaryContainer = Color(0xFF004C3C),
    onTertiaryContainer = Color(0xFFC9F6E4),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onError = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF101216), // Deep graphite blue-black
    onBackground = Color(0xFFE8ECF2),
    surface = Color(0xFF171A20),
    onSurface = Color(0xFFE8ECF2),
    surfaceVariant = Color(0xFF232832),
    onSurfaceVariant = Color(0xFFBCC5D2),
    outline = Color(0xFF8992A0),
    outlineVariant = Color(0xFF363D4A),
    inverseSurface = Color(0xFFE8ECF2),
    inverseOnSurface = Color(0xFF171A20),
    inversePrimary = Color(0xFFC25300),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFFFF9F4D),
    surfaceContainerLowest = Color(0xFF0B0D11),
    surfaceContainerLow = Color(0xFF13161B),
    surfaceContainer = Color(0xFF1C2027),
    surfaceContainerHigh = Color(0xFF252A33),
    surfaceContainerHighest = Color(0xFF303642),
)

/** Shared corner radii so cards, dialogs, fields and buttons feel like one system. */
object MyShapes {
    val ExtraSmall = RoundedCornerShape(8.dp)
    val Small = RoundedCornerShape(12.dp)
    val Medium = RoundedCornerShape(16.dp)
    val Large = RoundedCornerShape(22.dp)
    val ExtraLarge = RoundedCornerShape(28.dp)
}

val MyMaterialShapes = Shapes(
    extraSmall = MyShapes.ExtraSmall,
    small = MyShapes.Small,
    medium = MyShapes.Medium,
    large = MyShapes.Large,
    extraLarge = MyShapes.ExtraLarge,
)

private val baseTypography = Typography()
val MyTypography = baseTypography.copy(
    titleLarge = baseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = baseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = baseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = baseTypography.bodyLarge.copy(lineHeight = 24.sp),
)

val BrandOrange = Color(0xFFF97910)
val BrandOrangeDeep = Color(0xFFE85D04)
val BrandOrangeLight = Color(0xFFFFA54D)
val BrandCyan = Color(0xFF3CE0B0) // Tech accent paired with the brand orange
val BrandGlow = Color(0xFFFF8A2B) // Soft outer glow for active states
val BrandHighlight = Color(0xFFFFFFFF) // Specular edge highlight

private val BrandGradientLight = listOf(Color(0xFFFFA54D), BrandOrange, BrandOrangeDeep)
private val BrandGradientDark = listOf(Color(0xFFFFB870), Color(0xFFFF9F4D), BrandOrangeDeep)

/** Brand gradient used by the connection bar, drawer header and TV focus accents. */
val BrandGradient: List<Color>
    @Composable get() = if (LocalDarkTheme.current) BrandGradientDark else BrandGradientLight

val BrandGradientBrush: Brush
    @Composable get() = Brush.horizontalGradient(BrandGradient)

// Semantic Colors
val colorPing = Color(0xFF00A878) // Status green
val colorPingRed = Color(0xFFFF4D8D) // Vivid pink red
val colorConfigType = BrandOrange // Protocol tag
val colorFabActive = BrandOrange // Connect button
val colorFabInactiveLight = Color(0xFFD9D4CE) // Warm stone
val colorFabInactiveDark = Color(0xFF3A4250) // Slate gray
val dividerColorLight = Color(0xFFE5DFD8) // Warm light divider
val dividerColorDark = Color(0xFF2E3540) // Slate dark divider

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    // Brand palette is the default for a cohesive look; Material You remains opt-in in settings.
    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2" -> true
        else -> isSystemInDarkTheme()
    }
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    val dynamicColor by ThemeManager.dynamicColorEnabled.collectAsState()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColor
        else -> LightColor
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppNotification provides AppNotificationManager
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = MyMaterialShapes,
            typography = MyTypography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppNotificationBridge()
                content()
            }
        }
    }
}
