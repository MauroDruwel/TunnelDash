package be.maurodruwel.tunneldash.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = BrandOrange,
    onPrimary = Color.White,
    primaryContainer = BrandOrangeDark,
    onPrimaryContainer = Color.White,
    secondary = BrandOrangeLight,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF6B3A00),
    onSecondaryContainer = BrandOrangeLight,
    tertiary = OnlineGreenContainer,
    onTertiary = Color(0xFF003917),
    tertiaryContainer = Color(0xFF004D23),
    onTertiaryContainer = Color(0xFFA5D6A7),
    background = DarkBackground,
    onBackground = Color(0xFFECECEC),
    surface = DarkSurface,
    onSurface = Color(0xFFECECEC),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC7C7CC),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF929094)
)

private val LightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = BrandOnOrange,
    primaryContainer = BrandOrangeContainer,
    onPrimaryContainer = BrandOnOrangeContainer,
    secondary = Color(0xFF8B4E00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBC2),
    onSecondaryContainer = Color(0xFF2B1600),
    tertiary = Color(0xFF2E7D32),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA5D6A7),
    onTertiaryContainer = Color(0xFF003917),
    background = LightBackground,
    onBackground = Color(0xFF1D1B16),
    surface = LightSurface,
    onSurface = Color(0xFF1D1B16),
    surfaceVariant = Color(0xFFF1ECE4),
    onSurfaceVariant = Color(0xFF50453A),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF83746A)
)

@Composable
fun TunnelDashTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
