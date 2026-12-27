package com.basetool.bpextractor.ui

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** DAS KARTELL Design 3.0 colors for the desktop UI. */
object Krt {
    val Orange = Color(0xFFE77E23)
    val OrangeHover = Color(0xFFEEB64B)
    val OrangeDark = Color(0xFFC45C00)
    val White = Color(0xFFFFFFFF)
    val Black = Color(0xFF000000)

    val Canvas = Color(0xFF0D0F12)
    val Bar = Color(0xFF14171C)
    val Panel = Color(0xFF1A1E24)
    val Tile = Color(0xFF20252C)
    val TileHover = Color(0xFF272D35)
    val Hairline = Color(0xFF2A3038)
    val Control = Color(0xFF2F3640)
    val ControlHover = Color(0xFF454E5A)
    val TableStripe = Color(0xFF1E2329)
    val ControlBorder = Color(0xFF8F9399)
    val ControlSelected = Orange.copy(alpha = 0.26f)
    val CountBadge = Color(0xFF3A424D)

    val Gray1 = Color(0xFFD7DADE)
    val Title = Color(0xFFC9CED5)
    val TextMuted = Color(0xFF9AA1AB)
    val Strong = Color(0xFFECEEF0)
    val Link = Color(0xFFA8AEB7)

    val Danger = Color(0xFFA3000A)
    val DangerHover = Color(0xFFD41A25)
    val DangerText = Color(0xFFEA8C8C)
    val Success = Color(0xFF239E33)
    val SuccessHover = Color(0xFF2EBC3D)
    val SuccessText = Color(0xFF63B981)
    val Warning = Color(0xFFFFD23F)
    val WarningText = Color(0xFFD6B23C)
    val Info = Color(0xFF355DDC)
    val InfoText = Color(0xFF7BACE7)
}

val Lato = FontFamily(
    Font("fonts/Lato-Light.ttf", FontWeight.Light),
    Font("fonts/Lato-Regular.ttf", FontWeight.Normal),
    Font("fonts/Lato-Bold.ttf", FontWeight.Bold),
)

val BoxRadius = 10.dp
val ControlRadius = 6.dp
val BoxShape = RoundedCornerShape(BoxRadius)
val TileShape = RoundedCornerShape(8.dp)
val ControlShape = RoundedCornerShape(ControlRadius)
val InnerShape = RoundedCornerShape(4.dp)

private val KrtColorScheme = darkColorScheme(
    primary = Krt.Orange,
    onPrimary = Krt.Black,
    primaryContainer = Krt.OrangeDark,
    onPrimaryContainer = Krt.White,
    secondary = Krt.OrangeDark,
    onSecondary = Krt.White,
    secondaryContainer = Krt.Control,
    onSecondaryContainer = Krt.Gray1,
    tertiary = Krt.Warning,
    onTertiary = Krt.Black,
    background = Krt.Canvas,
    onBackground = Krt.Gray1,
    surface = Krt.Panel,
    onSurface = Krt.Gray1,
    surfaceVariant = Krt.Bar,
    onSurfaceVariant = Krt.Gray1,
    outline = Krt.ControlBorder,
    outlineVariant = Krt.Hairline,
    error = Krt.Danger,
    onError = Krt.White,
    errorContainer = Krt.Danger,
    onErrorContainer = Krt.White,
    scrim = Krt.Black,
)

private val KrtTypography = Typography(
    headlineLarge = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    headlineMedium = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 19.sp),
    headlineSmall = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    titleMedium = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    labelLarge = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.03.em),
    titleSmall = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.08.em),
    labelMedium = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.06.em),
    bodyLarge = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Light, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Light, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Lato, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp),
)

/** Monospace-feel readout style: Lato with tabular figures so counts/IDs align. */
val KrtDataStyle = TextStyle(
    fontFamily = Lato,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 20.sp,
    fontFeatureSettings = "tnum",
)

@Composable
fun KrtTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KrtColorScheme,
        typography = KrtTypography,
        shapes = Shapes(extraSmall = InnerShape, small = ControlShape, medium = TileShape, large = BoxShape, extraLarge = BoxShape),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalScrollbarStyle provides KrtScrollbarStyle,
            content = content,
        )
    }
}
