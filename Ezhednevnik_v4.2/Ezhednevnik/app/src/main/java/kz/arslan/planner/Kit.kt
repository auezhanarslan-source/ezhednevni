package kz.arslan.planner

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ====== Набор элементов стиля «Аврора» ====== */

val CardShape = RoundedCornerShape(20.dp)
val InnerShape = RoundedCornerShape(14.dp)
val PillShape = RoundedCornerShape(50)

/**
 * Спокойная карточка: без рамки, глубина — за счёт тени.
 * В тёмной теме тень почти не видна, поэтому там работает более светлый цвет карточки.
 */
fun Modifier.card(
    shape: Shape = CardShape,
    elevation: Dp = 8.dp,
    color: Color? = null
): Modifier = composed {
    val p = LocalPalette.current
    val e = if (p.dark) elevation / 3 else elevation
    this
        .shadow(e, shape, clip = false, ambientColor = p.shadow.copy(alpha = 0.25f), spotColor = p.shadow.copy(alpha = 0.35f))
        .clip(shape)
        .background(color ?: p.card)
}

/** Акцентная карточка с градиентом и цветным свечением (в тёмной теме — как сияние) */
fun Modifier.auroraCard(
    shape: Shape = CardShape,
    elevation: Dp = 14.dp,
    brush: Brush = Aurora.diagonal
): Modifier = this
    .shadow(elevation, shape, clip = false, ambientColor = Aurora.blue, spotColor = Aurora.violet)
    .clip(shape)
    .background(brush)

/** Строка или поле внутри карточки — чуть темнее/светлее карточки */
fun Modifier.inner(shape: Shape = InnerShape): Modifier = composed {
    this.clip(shape).background(LocalPalette.current.inner)
}

/** Подпись раздела */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    val p = LocalPalette.current
    Text(
        text, modifier = modifier, color = color ?: p.dim,
        fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
    )
}

/** Заголовок карточки */
@Composable
fun CardTitle(text: String, color: Color? = null) {
    val p = LocalPalette.current
    Text(
        text, color = color ?: p.fg, fontFamily = Manrope,
        fontWeight = FontWeight.Bold, fontSize = 16.sp
    )
}

/** Мягкая «таблетка»-метка: цветной текст на прозрачном цветном фоне */
@Composable
fun Chip(text: String, color: Color? = null, filled: Boolean = false, icon: Int? = null) {
    val p = LocalPalette.current
    val c = color ?: p.dim
    Row(
        Modifier.clip(PillShape)
            .background(if (filled) c else c.copy(alpha = if (p.dark) 0.20f else 0.13f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null,
                tint = if (filled) Color.White else c, modifier = Modifier.size(12.dp))
            if (text.isNotEmpty()) Spacer(Modifier.width(4.dp))
        }
        if (text.isNotEmpty()) {
            Text(
                text, color = if (filled) Color.White else c, fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold, fontFamily = Manrope, maxLines = 1
            )
        }
    }
}

/** Круглая кнопка с иконкой. onAccent = true — для кнопок поверх градиента */
@Composable
fun RoundIconButton(
    icon: Int,
    description: String,
    onAccent: Boolean = false,
    size: Dp = 40.dp,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Box(
        Modifier.size(size)
            .softClick(pressScale = 0.86f, shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(if (onAccent) Color.White.copy(alpha = 0.18f) else p.inner),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(icon), contentDescription = description,
            tint = if (onAccent) Color.White else p.fg, modifier = Modifier.size(size / 2)
        )
    }
}

/** Главная кнопка с градиентом */
@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    enabled: Boolean = true,
    haptic: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .softClick(enabled = enabled, pressScale = 0.93f, haptic = haptic, shape = shape, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .auroraCard(shape, elevation = if (enabled) 10.dp else 0.dp, brush = Aurora.horizontal)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null,
                tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontFamily = Manrope,
            fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
    }
}

/** Второстепенная кнопка: спокойный фон, без градиента */
@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Text(
        text, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        maxLines = 1,
        modifier = modifier
            .softClick(enabled = enabled, pressScale = 0.93f, shape = shape, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .inner(shape)
            .padding(horizontal = 18.dp, vertical = 13.dp)
    )
}

/** «Дышащая» точка с градиентом: признак того, что всё живо */
@Composable
fun BreathingDot(size: Dp = 10.dp) {
    val motion = LocalMotion.current
    val t = rememberInfiniteTransition(label = "breath")
    val a by t.animateFloat(
        initialValue = 1f, targetValue = if (motion) 0.35f else 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "breathAlpha"
    )
    Box(
        Modifier.size(size)
            .graphicsLayer { alpha = a; scaleX = 0.8f + 0.2f * a; scaleY = 0.8f + 0.2f * a }
            .clip(CircleShape)
            .background(Aurora.horizontal)
    )
}

/** Диалоговое окно: скруглённое, выплывает снизу на пружине */
@Composable
fun AppDialog(
    title: String,
    confirmText: String,
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    val motion = LocalMotion.current
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 320f)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = p.card,
        tonalElevation = 0.dp,
        modifier = Modifier.graphicsLayer {
            translationY = (1f - enter.value) * 160f
            alpha = enter.value.coerceIn(0f, 1f)
        },
        title = {
            Text(title, color = p.fg, fontFamily = Manrope,
                fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), content = content)
        },
        confirmButton = {
            GradientButton(confirmText, enabled = confirmEnabled, haptic = true, onClick = onConfirm)
        },
        dismissButton = { SoftButton("Отмена", onClick = onDismiss) }
    )
}

fun pad2(n: Int) = n.toString().padStart(2, '0')
