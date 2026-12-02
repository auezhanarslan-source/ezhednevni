package kz.arslan.planner

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/* ====== Двигатель анимаций ====== */

/** false, если в настройках телефона анимации отключены — тогда всё без движения */
val LocalMotion = staticCompositionLocalOf { true }

/**
 * Мягкое нажатие: элемент пружинисто «вдавливается» и слегка подсвечивается.
 * Подсветка повторяет форму элемента (скругления), поэтому shape должна совпадать.
 * Ставить ПЕРВЫМ в цепочке модификаторов, чтобы сжималось всё целиком.
 */
fun Modifier.softClick(
    enabled: Boolean = true,
    pressScale: Float = 0.96f,
    haptic: Boolean = false,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: () -> Unit
): Modifier = composed {
    val motion = LocalMotion.current
    val p = LocalPalette.current
    val hapticFeedback = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && motion) pressScale else 1f,
        spring(dampingRatio = 0.5f, stiffness = 800f),
        label = "press"
    )
    val flash by animateFloatAsState(
        if (pressed) 1f else 0f,
        tween(if (pressed) 60 else 320),
        label = "flash"
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .drawWithContent {
            drawContent()
            if (flash > 0.01f) {
                drawOutline(
                    shape.createOutline(size, layoutDirection, this),
                    (if (p.dark) Color.White else p.shadow).copy(alpha = 0.08f * flash)
                )
            }
        }
        .clickable(interactionSource = source, indication = null, enabled = enabled) {
            if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Появление «лесенкой»: элемент выплывает снизу с задержкой по номеру */
@Composable
fun Appear(index: Int, stepMs: Long = 45L, content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    val anim = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (motion) {
            delay(index * stepMs)
            anim.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
    }
    Box(Modifier.graphicsLayer {
        alpha = anim.value
        translationY = (1f - anim.value) * 40f
        val s = 0.97f + 0.03f * anim.value
        scaleX = s
        scaleY = s
    }) { content() }
}

/** Число, которое плавно «набегает» от 0 до нужного значения */
@Composable
fun animatedInt(target: Int): Int {
    val motion = LocalMotion.current
    var started by remember { mutableStateOf(!motion) }
    LaunchedEffect(Unit) { started = true }
    val value by animateIntAsState(
        if (started) target else 0,
        tween(if (motion) 700 else 0, easing = FastOutSlowInEasing),
        label = "number"
    )
    return value
}

/** Текст, который «печатается» по буквам */
@Composable
fun TypewriterText(
    text: String,
    color: Color,
    startDelay: Long = 0L,
    fontSize: TextUnit = 14.sp,
    bold: Boolean = false
) {
    val motion = LocalMotion.current
    var shown by remember(text) { mutableStateOf(if (motion) 0 else text.length) }
    LaunchedEffect(text) {
        if (motion) {
            delay(startDelay)
            while (shown < text.length) {
                delay(18)
                shown++
            }
        }
    }
    Text(
        text.take(shown), color = color, fontFamily = Manrope, fontSize = fontSize,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, lineHeight = 21.sp
    )
}
