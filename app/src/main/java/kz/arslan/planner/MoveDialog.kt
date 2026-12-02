package kz.arslan.planner

import android.app.DatePickerDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val shortDate = DateTimeFormatter.ofPattern("d MMM", RU)

/**
 * Окно «Перенести»: одна задача или все невыполненные за день.
 * Быстрый выбор — 8 ближайших дней, или любая дата из календаря.
 */
@Composable
fun MoveDialog(
    tasks: List<Task>,
    from: LocalDate,
    onDismiss: () -> Unit,
    onMove: (LocalDate) -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val today = LocalDate.now()
    var target by remember { mutableStateOf<LocalDate?>(null) }
    // если день уже прошёл — предлагаем начиная с сегодня, иначе — со следующего дня
    val start = if (from.isBefore(today)) today else from.plusDays(1)
    val options = (0 until 8).map { start.plusDays(it.toLong()) }
    val pickerTheme = if (p.dark) android.R.style.Theme_DeviceDefault_Dialog
    else android.R.style.Theme_DeviceDefault_Light_Dialog

    AppDialog(
        title = "Перенести",
        confirmText = "Перенести",
        confirmEnabled = target != null && target != from,
        onConfirm = { target?.let(onMove) },
        onDismiss = onDismiss
    ) {
        if (tasks.size == 1) {
            val t = tasks.first()
            Text("«${t.title}»", color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (t.subtasks.isNotEmpty()) {
                SectionLabel("вместе с подзадачами (${t.subtasks.size}) и их галочками")
            }
        } else {
            Text("Невыполненных задач: ${tasks.size}", color = p.fg, fontFamily = Manrope,
                fontWeight = FontWeight.Bold, fontSize = 16.sp)
            SectionLabel("все переедут вместе с подзадачами")
        }
        if (tasks.any { it.repeat != Repeat.NONE }) {
            Spacer(Modifier.height(4.dp))
            SectionLabel("Повторяющиеся задачи перенесутся только с этого дня — остальные повторы останутся",
                color = Aurora.violet)
        }

        Spacer(Modifier.height(14.dp))
        SectionLabel("На какой день")
        Spacer(Modifier.height(6.dp))
        options.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { d ->
                    val top = when (d) {
                        today -> "Сегодня"
                        today.plusDays(1) -> "Завтра"
                        else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, RU).cap()
                    }
                    DayOption(top, d.format(shortDate), d == target, Modifier.weight(1f)) { target = d }
                }
            }
        }
        val custom = target?.takeIf { it !in options }
        DayOption(
            top = if (custom != null) "Выбрано" else "Другая дата…",
            bottom = custom?.let { "${it.dayOfMonth} ${monthGenitive(it)}" } ?: "из календаря",
            selected = custom != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            val base = target ?: start
            DatePickerDialog(
                ctx, pickerTheme,
                { _, y, m, d -> target = LocalDate.of(y, m + 1, d) },
                base.year, base.monthValue - 1, base.dayOfMonth
            ).show()
        }
    }
}

/** Плитка дня: выбранная заливается градиентом */
@Composable
private fun DayOption(top: String, bottom: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val a by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "dayOpt")
    Box(
        modifier.softClick(pressScale = 0.9f, haptic = true, shape = InnerShape, onClick = onClick)
            .clip(InnerShape).background(p.inner),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.matchParentSize().alpha(a).background(Aurora.horizontal))
        Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top, color = if (selected) Color.White else p.fg, fontFamily = Manrope,
                fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1)
            Text(bottom, color = if (selected) Color.White.copy(alpha = 0.85f) else p.dim, fontFamily = Manrope,
                fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}
