package kz.arslan.planner

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/** Карточка «Неделя» в календаре: поделиться расписанием и шаблоны недели */
@Composable
fun WeekCard(
    selected: LocalDate,
    tasks: List<Task>,
    done: Set<String>,
    onAddTasks: (List<Task>) -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var start by remember(selected) { mutableStateOf(WeekTools.weekStart(selected)) }
    var templates by remember { mutableStateOf(WeekTools.loadTemplates(ctx)) }
    var saving by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf<WeekTemplate?>(null) }

    val weekCount = (0 until 7).sumOf { i -> tasks.count { it.occursOn(start.plusDays(i.toLong())) } }
    val oneTime = WeekTools.oneTimeInWeek(tasks, start)

    fun toast(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        // выбор недели
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(R.drawable.ic_left, "Предыдущая неделя") { start = start.minusWeeks(1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                CardTitle("Неделя ${weekOf(start)}")
                SectionLabel("${WeekTools.weekLabel(start)} · $weekCount ${plural(weekCount, "задача", "задачи", "задач")}")
            }
            RoundIconButton(R.drawable.ic_right, "Следующая неделя") { start = start.plusWeeks(1) }
        }

        Spacer(Modifier.height(14.dp))
        GradientButton("Поделиться картинкой", Modifier.fillMaxWidth(), icon = R.drawable.ic_share, haptic = true) {
            WeekTools.shareImage(ctx, WeekTools.renderImage(ctx, tasks, done, start))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Текстом", Modifier.weight(1f)) {
                WeekTools.shareText(ctx, tasks, done, start)
            }
            SoftButton("В галерею", Modifier.weight(1f)) {
                val ok = WeekTools.saveToGallery(ctx, WeekTools.renderImage(ctx, tasks, done, start), start)
                toast(if (ok) "Сохранено в Галерею → Ежедневник" else "Не получилось — нажми «Поделиться картинкой»")
            }
        }

        // шаблоны
        Spacer(Modifier.height(18.dp))
        CardTitle("Шаблоны недели")
        Spacer(Modifier.height(4.dp))
        Text(
            "Шаблон запоминает разовые задачи недели вместе с подзадачами и вставляет их в любую другую неделю. " +
                "Повторяющиеся задачи в шаблон не попадают — они и так повторяются.",
            color = p.dim, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 18.sp
        )
        Spacer(Modifier.height(10.dp))
        SoftButton(
            if (oneTime.isEmpty()) "На этой неделе нет разовых задач" else "Сохранить эту неделю как шаблон",
            Modifier.fillMaxWidth(),
            enabled = oneTime.isNotEmpty()
        ) { saving = true }

        templates.forEach { tpl ->
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().inner().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tpl.name, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Bold,
                        fontSize = 15.sp, maxLines = 1)
                    SectionLabel("${tpl.items.size} ${plural(tpl.items.size, "задача", "задачи", "задач")}")
                }
                Text(
                    "Вставить", color = Aurora.blue, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.softClick(pressScale = 0.9f, haptic = true, shape = PillShape) { applying = tpl }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Icon(
                    painterResource(R.drawable.ic_trash), contentDescription = "Удалить шаблон", tint = p.dim,
                    modifier = Modifier.size(36.dp)
                        .softClick(pressScale = 0.8f, shape = CircleShape) {
                            templates = templates.filter { it.id != tpl.id }
                            WeekTools.saveTemplates(ctx, templates)
                        }
                        .padding(9.dp)
                )
            }
        }
    }

    // окно «Новый шаблон»
    if (saving) {
        var name by remember { mutableStateOf("Моя неделя") }
        AppDialog(
            title = "Новый шаблон",
            confirmText = "Сохранить",
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                templates = templates + WeekTools.makeTemplate(name, tasks, start)
                WeekTools.saveTemplates(ctx, templates)
                saving = false
                toast("Шаблон «${name.trim()}» сохранён")
            },
            onDismiss = { saving = false }
        ) {
            SectionLabel("Неделя ${WeekTools.weekLabel(start)} · задач в шаблоне: ${oneTime.size}")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                shape = InnerShape,
                textStyle = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = p.fg),
                placeholder = { Text("например: Учебная неделя", fontFamily = Manrope, color = p.dim) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Aurora.blue, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = p.inner, unfocusedContainerColor = p.inner,
                    focusedTextColor = p.fg, unfocusedTextColor = p.fg, cursorColor = Aurora.blue
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // окно «Вставить шаблон»
    applying?.let { tpl ->
        AppDialog(
            title = "Вставить шаблон",
            confirmText = "Вставить",
            onConfirm = {
                onAddTasks(WeekTools.applyTemplate(ctx, tpl, start))
                applying = null
                toast("Добавлено задач: ${tpl.items.size}")
            },
            onDismiss = { applying = null }
        ) {
            Text("«${tpl.name}»", color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            SectionLabel("→ неделя ${weekOf(start)}: ${WeekTools.weekLabel(start)}")
            Spacer(Modifier.height(4.dp))
            SectionLabel("Добавится задач: ${tpl.items.size}. Неделю можно сменить стрелками в карточке.")
        }
    }
}
