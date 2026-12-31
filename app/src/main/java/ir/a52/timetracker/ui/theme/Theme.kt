package ir.a52.timetracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val SurfaceCard = Color(0xFF111318)
val SurfaceCardElevated = Color(0xFF1A1E27)
val AccentBlue = Color(0xFF38BDF8)
val AccentGreen = Color(0xFF34D399)
val AccentAmber = Color(0xFFFBBF24)
val AccentRed = Color(0xFFF87171)
val TextPrimary = Color(0xFFF3F4F6)
val TextSecondary = Color(0xFF9CA3AF)
val DividerDark = Color(0xFF232833)

/** رنگ‌های متمایز و خوانا برای نمودار دایره‌ای روی پس‌زمینه مشکی AMOLED */
val ChartPalette = listOf(
    Color(0xFF38BDF8), // آبی آسمانی
    Color(0xFF34D399), // سبز زمردی
    Color(0xFFFBBF24), // کهربایی
    Color(0xFFA78BFA), // بنفش روشن
    Color(0xFFF87171), // مرجانی
    Color(0xFFFB923C), // نارنجی
    Color(0xFF2DD4BF), // فیروزه‌ای
    Color(0xFFF472B6), // صورتی
    Color(0xFFA3E635), // لیمویی
    Color(0xFF818CF8)  // نیلی
)

private val AmoledColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = AmoledBlack,
    secondary = AccentGreen,
    onSecondary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardElevated,
    onSurfaceVariant = TextSecondary,
    error = AccentRed,
    outline = DividerDark
)

@Composable
fun TimeTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledColorScheme,
        content = content
    )
}
