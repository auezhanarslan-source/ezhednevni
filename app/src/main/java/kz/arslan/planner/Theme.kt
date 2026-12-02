package kz.arslan.planner

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/* ====== Стиль «Аврора» ====== */

/**
 * Шрифт Manrope (свободная лицензия OFL).
 * В оригинале нет букв Ә Ғ Қ Ң Ұ — они дорисованы из шрифта Onest,
 * чтобы казахский текст не «прыгал» между шрифтами.
 */
val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold)
)

/** Градиент «северного сияния»: только для акцентов */
object Aurora {
    val violet = Color(0xFF7C6FD6)
    val blue = Color(0xFF5B8DEF)
    val teal = Color(0xFF4FB7B3)
    val coral = Color(0xFFE0766A)   // для предупреждений
    private val colors = listOf(violet, blue, teal)

    /** Диагональный — для крупных блоков (шапка дня, серия) */
    val diagonal: Brush = Brush.linearGradient(colors)

    /** Горизонтальный — для кнопок, полос, вкладки */
    val horizontal: Brush = Brush.horizontalGradient(colors)

    /** Приглушённый — для второстепенных акцентов (прогресс) */
    val soft: Brush = Brush.horizontalGradient(colors.map { it.copy(alpha = 0.8f) })
}

/** Палитра: фон и карточки спокойные, цвет — в акцентах */
data class Palette(
    val dark: Boolean,
    val bg: Color,      // фон экрана
    val card: Color,    // карточки
    val inner: Color,   // поля и строки внутри карточек
    val fg: Color,      // основной текст
    val dim: Color,     // второстепенный текст
    val track: Color,   // пустая часть полос и ячеек
    val shadow: Color   // цвет тени
)

/** Тёмная: сине-чёрная. Глубину дают светлеющие слои, а не тени */
val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF0E1220), card = Color(0xFF171C2E), inner = Color(0xFF20263D),
    fg = Color(0xFFE8EAF4), dim = Color(0xFF9AA3BF), track = Color(0xFF2A3150),
    shadow = Color(0xFF000000)
)

/** Светлая: молочная. Глубину дают мягкие тени с фиолетовым оттенком */
val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFFAF7F2), card = Color(0xFFFFFFFF), inner = Color(0xFFF4F0EA),
    fg = Color(0xFF1C1F2B), dim = Color(0xFF6B7185), track = Color(0xFFEAE5DC),
    shadow = Color(0xFF4A4370)
)

val LocalPalette = compositionLocalOf { DarkPalette }

private fun withFont(t: TextStyle) = t.copy(fontFamily = Manrope)
private val base = Typography()
private val AppTypography = Typography(
    displayLarge = withFont(base.displayLarge), displayMedium = withFont(base.displayMedium),
    displaySmall = withFont(base.displaySmall), headlineLarge = withFont(base.headlineLarge),
    headlineMedium = withFont(base.headlineMedium), headlineSmall = withFont(base.headlineSmall),
    titleLarge = withFont(base.titleLarge), titleMedium = withFont(base.titleMedium),
    titleSmall = withFont(base.titleSmall), bodyLarge = withFont(base.bodyLarge),
    bodyMedium = withFont(base.bodyMedium), bodySmall = withFont(base.bodySmall),
    labelLarge = withFont(base.labelLarge), labelMedium = withFont(base.labelMedium),
    labelSmall = withFont(base.labelSmall)
)

@Composable
fun PlannerTheme(dark: Boolean, content: @Composable () -> Unit) {
    val t = if (dark) DarkPalette else LightPalette
    // при смене темы цвета плавно перетекают
    val bg by animateColorAsState(t.bg, tween(450), label = "bg")
    val card by animateColorAsState(t.card, tween(450), label = "card")
    val inner by animateColorAsState(t.inner, tween(450), label = "inner")
    val fg by animateColorAsState(t.fg, tween(450), label = "fg")
    val dim by animateColorAsState(t.dim, tween(450), label = "dim")
    val track by animateColorAsState(t.track, tween(450), label = "track")
    val shadow by animateColorAsState(t.shadow, tween(450), label = "shadow")
    val p = Palette(dark, bg, card, inner, fg, dim, track, shadow)
    val scheme = if (dark) {
        darkColorScheme(
            primary = Aurora.blue, onPrimary = Color.White, background = p.bg, onBackground = p.fg,
            surface = p.card, onSurface = p.fg, surfaceVariant = p.inner,
            onSurfaceVariant = p.dim, outline = p.track
        )
    } else {
        lightColorScheme(
            primary = Aurora.blue, onPrimary = Color.White, background = p.bg, onBackground = p.fg,
            surface = p.card, onSurface = p.fg, surfaceVariant = p.inner,
            onSurfaceVariant = p.dim, outline = p.track
        )
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(28.dp)
            ),
            content = content
        )
    }
}
