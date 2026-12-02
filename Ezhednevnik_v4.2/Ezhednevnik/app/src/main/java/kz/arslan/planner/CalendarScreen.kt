package kz.arslan.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

private val CellShape = RoundedCornerShape(12.dp)

@Composable
fun CalendarScreen(
    selected: LocalDate,
    tasks: List<Task>,
    done: Set<String>,
    onPick: (LocalDate) -> Unit,
    onAddTasks: (List<Task>) -> Unit
) {
    val p = LocalPalette.current
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val today = LocalDate.now()
    val offset = month.atDay(1).dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = (offset + days + 6) / 7
    val monthTaskCount = (1..days).sumOf { d -> tasks.count { it.occursOn(month.atDay(d)) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(R.drawable.ic_left, "Предыдущий месяц") { month = month.minusMonths(1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatMonth(month).cap(), color = p.fg, fontFamily = Manrope,
                    fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                SectionLabel(
                    "$days ${plural(days, "день", "дня", "дней")} · " +
                        "$monthTaskCount ${plural(monthTaskCount, "задача", "задачи", "задач")}"
                )
            }
            RoundIconButton(R.drawable.ic_right, "Следующий месяц") { month = month.plusMonths(1) }
        }
        Spacer(Modifier.height(14.dp))

        key(month) {
            Column(Modifier.fillMaxWidth().card().padding(10.dp)) {
                // заголовок: номер недели + дни недели
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text("нед", Modifier.width(26.dp), color = p.dim.copy(alpha = 0.6f), fontFamily = Manrope,
                        fontSize = 10.sp, textAlign = TextAlign.Center)
                    listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEachIndexed { i, d ->
                        Text(d, Modifier.weight(1f),
                            color = if (i >= 5) Aurora.violet else p.dim, fontFamily = Manrope,
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                }
                for (r in 0 until rows) {
                    val rowStart = month.atDay(1).minusDays(offset.toLong()).plusDays(r * 7L)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(weekOf(rowStart).toString(), Modifier.width(26.dp), color = p.dim.copy(alpha = 0.6f),
                            fontFamily = Manrope, fontSize = 10.sp, textAlign = TextAlign.Center)
                        for (c in 0 until 7) {
                            val dayNum = r * 7 + c - offset + 1
                            Box(Modifier.weight(1f).aspectRatio(0.82f).padding(2.dp)) {
                                if (dayNum in 1..days) {
                                    val d = month.atDay(dayNum)
                                    Appear(r * 7 + c, stepMs = 12L) {
                                        DayCell(
                                            d = d,
                                            dayTasks = tasks.filter { it.occursOn(d) },
                                            done = done,
                                            isSelected = d == selected,
                                            isToday = d == today,
                                            onClick = { onPick(d) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        WeekCard(selected = selected, tasks = tasks, done = done, onAddTasks = onAddTasks)

        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
            CardTitle("Обозначения")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).background(Aurora.diagonal))
                SectionLabel("выбран", color = p.fg)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).background(Aurora.teal.copy(alpha = 0.22f)))
                SectionLabel("всё готово", color = p.fg)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(16.dp).border(1.5.dp, Aurora.blue, RoundedCornerShape(5.dp)))
                SectionLabel("сегодня", color = p.fg)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Category.values().forEach { Chip(it.label, it.color) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DayCell(
    d: LocalDate,
    dayTasks: List<Task>,
    done: Set<String>,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    val allDone = dayTasks.isNotEmpty() && dayTasks.all { doneKey(it.id, d) in done }
    val textColor = if (isSelected) Color.White else p.fg
    Column(
        Modifier.fillMaxSize()
            .softClick(pressScale = 0.85f, haptic = true, shape = CellShape, onClick = onClick)
            .clip(CellShape)
            .then(
                when {
                    isSelected -> Modifier.background(Aurora.diagonal)
                    allDone -> Modifier.background(Aurora.teal.copy(alpha = 0.22f))
                    else -> Modifier.background(p.inner.copy(alpha = 0.55f))
                }
            )
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, Aurora.blue, CellShape) else Modifier)
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(d.dayOfMonth.toString(), color = textColor, fontFamily = Manrope,
            fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        if (dayTasks.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                dayTasks.map { it.category }.distinct().take(3).forEach {
                    Box(
                        Modifier.size(5.dp).clip(CircleShape)
                            .background(if (isSelected) Color.White else it.color)
                    )
                }
            }
            Text(dayTasks.size.toString(), color = if (isSelected) Color.White.copy(alpha = 0.85f) else p.dim,
                fontFamily = Manrope, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
