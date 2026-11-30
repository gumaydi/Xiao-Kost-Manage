package id.xiaosystems.kostmanage.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.xiaosystems.kostmanage.R

val KostOpenSansFontFamily = FontFamily(
    Font(R.font.open_sans_regular, FontWeight.Normal),
    Font(R.font.open_sans_semibold, FontWeight.Medium),
    Font(R.font.open_sans_semibold, FontWeight.SemiBold),
    Font(R.font.open_sans_bold, FontWeight.Bold),
    Font(R.font.open_sans_bold, FontWeight.ExtraBold)
)

val KostMonoFontFamily = FontFamily(
    Font(R.font.share_tech_mono_regular, FontWeight.Normal)
)

object KostColors {
    val PrimaryBright = Color(0xFF108EE9)
    val Primary = Color(0xFF087EC1)
    val PrimaryDark = Color(0xFF075985)
    val PrimarySoft = Color(0xFFE3F2FD)
    val PrimarySoftBorder = Color(0xFF91C9ED)

    val Background = Color(0xFFF5F5F5)
    val Surface = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF1E293B)
    val TextSecondary = Color(0xFF526575)
    val Border = Color(0xFFE3E3E3)
    val Divider = Color(0xFFEEEEEE)

    val Success = Color(0xFF166534)
    val SuccessBg = Color(0xFFEDF8EE)
    val Warning = Color(0xFF92400E)
    val WarningBg = Color(0xFFFFF6DF)
    val Danger = Color(0xFFB42318)
    val DangerAccent = Color(0xFFFF5D55)
    val DangerBg = Color(0xFFFFF0ED)

    val AccentAmber = Color(0xFFB45309)
    val AccentAmberBg = Color(0xFFFEF3C7)
    val AccentTeal = Color(0xFF0F766E)
    val AccentTealBg = Color(0xFFCCFBF1)
    val AccentIndigo = Color(0xFF1D4ED8)
    val AccentIndigoBg = Color(0xFFDBEAFE)

    val HeaderGradient: Brush
        get() = Brush.verticalGradient(listOf(PrimaryBright, Primary))

    val DangerHeaderGradient: Brush
        get() = Brush.verticalGradient(listOf(Color(0xFFD92D20), Color(0xFF991B1B)))

    val ActionButtonGradient: Brush
        get() = Brush.verticalGradient(listOf(PrimaryBright, PrimaryDark))
}

object KostDimens {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val CardRadius = 16.dp
    val FieldRadius = 12.dp
    val ButtonRadius = 12.dp
    val MinTouchTarget = 48.dp
}

private val KostLightColorScheme = lightColorScheme(
    primary = KostColors.Primary,
    onPrimary = Color.White,
    primaryContainer = KostColors.PrimarySoft,
    onPrimaryContainer = KostColors.PrimaryDark,
    secondary = KostColors.PrimaryDark,
    onSecondary = Color.White,
    background = KostColors.Background,
    onBackground = KostColors.TextPrimary,
    surface = KostColors.Surface,
    onSurface = KostColors.TextPrimary,
    surfaceVariant = KostColors.Background,
    onSurfaceVariant = KostColors.TextSecondary,
    inverseSurface = KostColors.TextPrimary,
    inverseOnSurface = Color.White,
    inversePrimary = KostColors.PrimarySoft,
    outline = KostColors.Border,
    error = KostColors.Danger,
    onError = Color.White,
    errorContainer = KostColors.DangerBg,
    onErrorContainer = KostColors.Danger
)

private val KostTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = KostColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = KostColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = KostColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = KostColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = KostColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = KostColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = KostOpenSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
)

@Composable
fun KostBahagiaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KostLightColorScheme,
        typography = KostTypography,
        content = content
    )
}
