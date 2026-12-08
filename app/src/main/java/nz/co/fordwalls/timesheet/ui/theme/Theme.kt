package nz.co.fordwalls.timesheet.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF80BAFF), onPrimary = Color(0xFF102B48),
    primaryContainer = Color(0xFF183655), onPrimaryContainer = Color(0xFFF3F5F8),
    secondary = Color(0xFFD3B67D), onSecondary = Color(0xFF30240D),
    secondaryContainer = Color(0xFF3A3222), onSecondaryContainer = Color(0xFFF4E2B9),
    tertiary = Color(0xFF77DAD9), onTertiary = Color(0xFF123536),
    background = Color(0xFF101923), onBackground = Color(0xFFF3F5F8),
    surface = Color(0xFF172431), onSurface = Color(0xFFF3F5F8),
    surfaceVariant = Color(0xFF243444), onSurfaceVariant = Color(0xFFA9B8C9),
    outline = Color(0xFF647A90), outlineVariant = Color(0xFF324253),
    error = Color(0xFFFFB4AB)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1557A6), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF), onPrimaryContainer = Color(0xFF122B49),
    secondary = Color(0xFF765922), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4E4C1), onSecondaryContainer = Color(0xFF372B15),
    tertiary = Color(0xFF176B70), onTertiary = Color.White,
    background = Color(0xFFF3F5F8), onBackground = Color(0xFF101923),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF172431),
    surfaceVariant = Color(0xFFE3EAF1), onSurfaceVariant = Color(0xFF45576A),
    outline = Color(0xFF65788C), outlineVariant = Color(0xFFCCD6E0)
)

private val FwShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TimeSheetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography, shapes = FwShapes, content = content)
}
