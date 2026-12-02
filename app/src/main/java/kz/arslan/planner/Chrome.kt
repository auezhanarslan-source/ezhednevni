package kz.arslan.planner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val clockFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

private fun greeting(t: LocalTime) = when (t.hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Доброй ночи"
}

/** Верхняя панель: название, приветствие, живые часы, переключатель темы, бегущая строка */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopBar(dark: Boolean, onToggleTheme: () -> Unit) {
    val p = LocalPalette.current
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1000)
        }
    }

    Column(Modifier.fillMaxWidth().background(p.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Ежедневник", color = p.fg, fontFamily = Manrope,
                    fontWeight = FontWeight.ExtraBold, fontSize = 24.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BreathingDot(8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${greeting(now)} · ${now.format(clockFmt)}",
                        color = p.dim, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 13.sp
                    )
                }
            }
            RoundIconButton(
                R.drawable.ic_theme,
                if (dark) "Включить светлую тему" else "Включить тёмную тему",
                size = 42.dp, onClick = onToggleTheme
            )
        }
        Text(
            "Дисциплина важнее мотивации   ·   Одна задача за раз   ·   Не откладывай на завтра   ·   " +
                "Маленький шаг — тоже шаг   ·   Прогресс сохранён   ·   ",
            color = p.dim.copy(alpha = 0.75f), fontFamily = Manrope, fontSize = 12.sp, maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 2.dp, bottom = 8.dp)
                .basicMarquee(iterations = Int.MAX_VALUE)
        )
    }
}

/** Нижнее меню: плавающая панель, градиентная «таблетка» едет за пальцем при свайпе */
@Composable
fun BottomBar(position: Float, onTab: (Int) -> Unit) {
    val p = LocalPalette.current
    val items = listOf(
        "День" to R.drawable.ic_day,
        "Месяц" to R.drawable.ic_calendar,
        "ИИ" to R.drawable.ic_ai,
        "Статы" to R.drawable.ic_stats,
        "Настройки" to R.drawable.ic_settings
    )
    val barShape = RoundedCornerShape(26.dp)
    Box(
        Modifier.fillMaxWidth().background(p.bg).navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp).card(barShape, elevation = 12.dp)) {
            val tabWidth = maxWidth / items.size
            // «таблетка» под выбранной вкладкой
            Box(
                Modifier.offset(x = tabWidth * position).width(tabWidth).fillMaxHeight()
                    .padding(6.dp)
                    .auroraCard(RoundedCornerShape(20.dp), elevation = 6.dp, brush = Aurora.horizontal)
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, (label, icon) ->
                    // насколько «таблетка» близко к вкладке: 1 — прямо под ней, 0 — далеко
                    val near = (1f - abs(position - i)).coerceIn(0f, 1f)
                    val color = lerp(p.dim, Color.White, near)
                    val selected = near > 0.5f
                    val bounce by animateFloatAsState(
                        if (selected) 1.15f else 1f,
                        spring(dampingRatio = 0.4f, stiffness = 500f),
                        label = "tabBounce"
                    )
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .softClick(pressScale = 0.9f, haptic = true, shape = RoundedCornerShape(20.dp)) { onTab(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painterResource(icon), contentDescription = label, tint = color,
                            modifier = Modifier.size(20.dp).graphicsLayer { scaleX = bounce; scaleY = bounce }
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            label, color = color, fontFamily = Manrope, maxLines = 1,
                            fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/** Кнопка «Новая задача» */
@Composable
fun NewTaskButton(onClick: () -> Unit) {
    GradientButton("Новая", icon = R.drawable.ic_plus, haptic = true, onClick = onClick)
}
