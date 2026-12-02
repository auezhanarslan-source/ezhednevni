package kz.arslan.planner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private fun countPeriod(tasks: List<Task>, done: Set<String>, from: LocalDate, to: LocalDate): Pair<Int, Int> {
    var total = 0
    var ok = 0
    var d = from
    while (!d.isAfter(to)) {
        tasks.forEach {
            if (it.occursOn(d)) {
                total++
                if (doneKey(it.id, d) in done) ok++
            }
        }
        d = d.plusDays(1)
    }
    return ok to total
}

private fun streak(tasks: List<Task>, done: Set<String>): Int {
    val today = LocalDate.now()
    var count = 0
    val todayTasks = tasks.filter { it.occursOn(today) }
    if (todayTasks.isNotEmpty() && todayTasks.all { doneKey(it.id, today) in done }) count++
    var d = today.minusDays(1)
    repeat(365) {
        val dt = tasks.filter { it.occursOn(d) }
        if (dt.isNotEmpty()) {
            if (dt.all { doneKey(it.id, d) in done }) count++ else return count
        }
        d = d.minusDays(1)
    }
    return count
}

@Composable
fun StatsScreen(tasks: List<Task>, done: Set<String>) {
    val p = LocalPalette.current
    val today = LocalDate.now()
    val s = streak(tasks, done)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- Серия: градиентный акцент ---
        Appear(0) {
            Column(Modifier.fillMaxWidth().auroraCard().padding(20.dp)) {
                Text("Серия без пропусков", color = Color.White.copy(alpha = 0.85f), fontFamily = Manrope,
                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    val shown = animatedInt(s)
                    Text(shown.toString(), color = Color.White, fontFamily = Manrope,
                        fontWeight = FontWeight.ExtraBold, fontSize = 64.sp, lineHeight = 64.sp)
                    Spacer(Modifier.width(10.dp))
                    Text("${plural(s, "день", "дня", "дней")}\nподряд", color = Color.White, fontFamily = Manrope,
                        fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(bottom = 10.dp))
                }
                Text(
                    if (s == 0) "Закрой все задачи сегодня — и серия начнётся"
                    else "Не прерывай: закрывай все задачи каждый день",
                    color = Color.White.copy(alpha = 0.75f), fontFamily = Manrope, fontSize = 13.sp
                )
            }
        }

        // --- Эффективность ---
        Panel("Эффективность", 1) {
            EfficiencyRow("Сегодня", countPeriod(tasks, done, today, today))
            EfficiencyRow("7 дней", countPeriod(tasks, done, today.minusDays(6), today))
            EfficiencyRow("30 дней", countPeriod(tasks, done, today.minusDays(29), today))
        }

        // --- Карта активности за 30 дней ---
        Panel("Активность · 30 дней", 2) {
            for (r in 0 until 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in 0 until 10) {
                        val d = today.minusDays((29 - (r * 10 + c)).toLong())
                        val (ok, total) = countPeriod(tasks, done, d, d)
                        val m = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(7.dp))
                        if (total == 0) {
                            Box(m.background(p.track.copy(alpha = 0.6f)))
                        } else {
                            val ratio = ok.toFloat() / total
                            // чем больше сделано, тем ярче и «бирюзовее»
                            val c0 = lerp(Aurora.violet, Aurora.teal, ratio)
                            Box(m.background(c0.copy(alpha = 0.2f + 0.8f * ratio)))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(2.dp))
            Row {
                SectionLabel(formatNum(today.minusDays(29)))
                Spacer(Modifier.weight(1f))
                SectionLabel("сегодня →")
            }
        }

        // --- По категориям ---
        Panel("Категории · 30 дней", 3) {
            Category.values().forEach { cat ->
                val (ok, total) = countPeriod(tasks.filter { it.category == cat }, done,
                    today.minusDays(29), today)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text(cat.label, color = cat.color, fontFamily = Manrope, fontWeight = FontWeight.Bold,
                        fontSize = 13.sp, modifier = Modifier.width(72.dp))
                    Bar(if (total == 0) 0f else ok.toFloat() / total, cat.color, Modifier.weight(1f))
                    Text("$ok/$total", color = p.dim, fontFamily = Manrope, fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }

        // --- Счётчики ---
        Appear(4) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Counter("Всего", tasks.size, Modifier.weight(1f))
                Counter("Повторяются", tasks.count { it.repeat != Repeat.NONE }, Modifier.weight(1f))
                Counter("Напоминаний", tasks.count { it.remind }, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Panel(title: String, index: Int, content: @Composable () -> Unit) {
    Appear(index) {
        Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
            CardTitle(title)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun EfficiencyRow(label: String, data: Pair<Int, Int>) {
    val p = LocalPalette.current
    val (ok, total) = data
    val part = if (total == 0) 0f else ok.toFloat() / total
    val shownPercent = animatedInt((part * 100).toInt())
    Column(Modifier.padding(vertical = 5.dp)) {
        Row {
            Text(label, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Text(if (total == 0) "—" else "$shownPercent% · $ok из $total",
                color = p.dim, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(p.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shownPercent / 100f).clip(PillShape).background(Aurora.soft))
        }
    }
}

@Composable
private fun Bar(part: Float, color: Color, modifier: Modifier) {
    val p = LocalPalette.current
    val f by animateFloatAsState(part, tween(600), label = "catBar")
    Box(modifier.height(8.dp).clip(PillShape).background(p.track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(PillShape).background(color))
    }
}

@Composable
private fun Counter(label: String, value: Int, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.card().padding(14.dp)) {
        Text(animatedInt(value).toString(), color = p.fg, fontFamily = Manrope,
            fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
        Text(label, color = p.dim, fontFamily = Manrope, fontWeight = FontWeight.Medium,
            fontSize = 12.sp, maxLines = 1)
    }
}
