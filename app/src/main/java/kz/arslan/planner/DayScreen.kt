package kz.arslan.planner

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayScreen(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    tasks: List<Task>,
    done: Set<String>,
    onToggle: (Task) -> Unit,
    onToggleSub: (Task, Int) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onMove: (List<Task>) -> Unit
) {
    val p = LocalPalette.current
    val dayTasks = tasks.filter { it.occursOn(date) }.sortedBy { it.time }
    val doneCount = dayTasks.count { doneKey(it.id, date) in done }
    val today = LocalDate.now()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(6.dp))

        // --- Шапка дня: главный градиентный акцент ---
        Row(
            Modifier.fillMaxWidth().auroraCard().padding(horizontal = 12.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(R.drawable.ic_left, "Предыдущий день", onAccent = true) {
                onDateChange(date.minusDays(1))
            }
            Spacer(Modifier.width(12.dp))
            AnimatedContent(
                targetState = date,
                transitionSpec = {
                    val dir = if (targetState.isAfter(initialState)) 1 else -1
                    (slideInHorizontally(tween(260)) { w -> dir * w / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(200)) { w -> -dir * w / 3 } + fadeOut(tween(200)))
                },
                modifier = Modifier.weight(1f),
                label = "dateHeader"
            ) { d ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        d.dayOfMonth.toString(), color = Color.White, fontFamily = Manrope,
                        fontWeight = FontWeight.ExtraBold, fontSize = 48.sp, lineHeight = 48.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(dayTitle(d).cap(), color = Color.White, fontFamily = Manrope,
                            fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${monthGenitive(d)} ${d.year}", color = Color.White.copy(alpha = 0.85f),
                            fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text("день ${d.dayOfYear} из ${d.lengthOfYear()} · неделя ${weekOf(d)}",
                            color = Color.White.copy(alpha = 0.65f), fontFamily = Manrope, fontSize = 11.sp)
                    }
                }
            }
            RoundIconButton(R.drawable.ic_right, "Следующий день", onAccent = true) {
                onDateChange(date.plusDays(1))
            }
        }

        if (date != today) {
            Text(
                "← К сегодняшнему дню", color = Aurora.blue, fontFamily = Manrope,
                fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp)
                    .softClick(shape = CircleShape) { onDateChange(today) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            )
        }
        Spacer(Modifier.height(12.dp))

        ProgressCard(doneCount, dayTasks.size)
        val unfinished = dayTasks.filter { doneKey(it.id, date) !in done }
        if (unfinished.isNotEmpty() && dayTasks.size > 1) {
            Text(
                "Перенести невыполненные · ${unfinished.size} →", color = Aurora.blue, fontFamily = Manrope,
                fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp)
                    .softClick(shape = CircleShape) { onMove(unfinished) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            )
        }
        Spacer(Modifier.height(14.dp))

        key(date) {
            if (dayTasks.isEmpty()) {
                Appear(0) { EmptyState() }
            } else {
                SectionLabel("Задачи · ${dayTasks.size}", Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 110.dp)
                ) {
                    itemsIndexed(dayTasks, key = { _, t -> t.id }) { i, t ->
                        Box(Modifier.animateItemPlacement(spring(dampingRatio = 0.8f, stiffness = 380f))) {
                            Appear(i) {
                                TaskRow(
                                    task = t,
                                    isDone = doneKey(t.id, date) in done,
                                    subDone = t.subtasks.filter { subDoneKey(t.id, it.id, date) in done }
                                        .map { it.id }.toSet(),
                                    onToggle = { onToggle(t) },
                                    onToggleSub = { subId -> onToggleSub(t, subId) },
                                    onEdit = { onEdit(t) },
                                    onDelete = { onDelete(t) },
                                    onMove = { onMove(listOf(t)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Прогресс дня: сегмент на каждую задачу (если задач больше 20 — сплошная полоса) */
@Composable
fun ProgressCard(done: Int, total: Int) {
    val p = LocalPalette.current
    val percent = animatedInt(if (total == 0) 0 else done * 100 / total)
    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardTitle("Прогресс дня")
            Spacer(Modifier.weight(1f))
            Text(
                if (total == 0) "нет задач" else "$done из $total · $percent%",
                color = if (total == 0) p.dim else p.fg, fontFamily = Manrope,
                fontWeight = FontWeight.Bold, fontSize = 13.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().height(10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (total == 0 || total > 20) {
                val f by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, tween(500), label = "bar")
                Box(Modifier.weight(1f).fillMaxHeight().clip(PillShape).background(p.track)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(PillShape).background(Aurora.soft))
                }
            } else {
                repeat(total) { i ->
                    val f by animateFloatAsState(
                        if (i < done) 1f else 0f, tween(320, delayMillis = i * 40), label = "seg"
                    )
                    Box(Modifier.weight(1f).fillMaxHeight().clip(PillShape).background(p.track)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(PillShape).background(Aurora.soft))
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState() {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().card().padding(vertical = 28.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BreathingDot(14.dp)
        Spacer(Modifier.height(14.dp))
        Text("На этот день задач нет", color = p.fg, fontFamily = Manrope,
            fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text("Нажми «Новая», чтобы добавить", color = p.dim, fontFamily = Manrope, fontSize = 14.sp)
    }
}

/** Карточка задачи с анимацией выполнения */
@Composable
fun TaskRow(
    task: Task,
    isDone: Boolean,
    subDone: Set<Int>,
    onToggle: () -> Unit,
    onToggleSub: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit
) {
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val progress by animateFloatAsState(if (isDone) 1f else 0f, tween(350), label = "done")

    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            .softClick(pressScale = 0.98f, onClick = onEdit)
            .card()
            .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 10.dp)
    ) {
        // цветная полоска категории
        Box(Modifier.width(4.dp).fillMaxHeight().clip(PillShape).background(task.category.color))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).alpha(1f - 0.4f * progress)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(task.time.toString(), color = p.fg, fontFamily = Manrope,
                    fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Spacer(Modifier.width(8.dp))
                Chip(task.category.label, task.category.color)
                if (task.repeat != Repeat.NONE) {
                    Spacer(Modifier.width(4.dp))
                    Chip(task.repeat.label)
                }
                if (task.remind) {
                    Spacer(Modifier.width(4.dp))
                    Chip("", Aurora.blue, icon = R.drawable.ic_bell)
                }
                if (task.subtasks.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Chip("${subDone.size}/${task.subtasks.size}",
                        if (subDone.size == task.subtasks.size) Aurora.teal else Aurora.violet)
                }
            }
            Spacer(Modifier.height(6.dp))
            // название, которое зачёркивается плавной линией
            Text(
                task.title, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Medium,
                fontSize = 16.sp, maxLines = 2,
                modifier = Modifier.drawWithContent {
                    drawContent()
                    if (progress > 0f) {
                        val y = size.height / 2
                        drawLine(p.dim, Offset(0f, y), Offset(size.width * progress, y),
                            2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            )
            // подзадачи с галочками
            if (task.subtasks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                task.subtasks.forEach { sub ->
                    SubtaskRow(sub.title, sub.id in subDone) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSub(sub.id)
                    }
                }
            }
            AnimatedVisibility(
                visible = isDone,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Text("Выполнено", color = Aurora.teal, fontFamily = Manrope,
                    fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
        }
        Column(
            Modifier.fillMaxHeight().padding(start = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DoneBox(isDone) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            }
            Spacer(Modifier.height(8.dp))
            Icon(
                painterResource(R.drawable.ic_move), contentDescription = "Перенести на другой день",
                tint = p.dim,
                modifier = Modifier.size(30.dp)
                    .softClick(pressScale = 0.8f, shape = CircleShape, onClick = onMove)
                    .padding(5.dp)
            )
            Icon(
                painterResource(R.drawable.ic_trash), contentDescription = "Удалить",
                tint = p.dim,
                modifier = Modifier.size(30.dp)
                    .softClick(pressScale = 0.8f, shape = CircleShape, onClick = onDelete)
                    .padding(5.dp)
            )
        }
    }
}

/** Строка подзадачи: маленький квадратный чекбокс + текст, который зачёркивается */
@Composable
fun SubtaskRow(title: String, checked: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val fill by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "subFill"
    )
    val box = RoundedCornerShape(6.dp)
    Row(
        Modifier.fillMaxWidth()
            .softClick(pressScale = 0.97f, shape = InnerShape, onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(20.dp).border(2.dp, p.track, box),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = fill; scaleY = fill; alpha = fill.coerceIn(0f, 1f) }
                    .clip(box)
                    .background(Aurora.horizontal),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null,
                    tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            title, color = if (checked) p.dim else p.fg, fontFamily = Manrope,
            fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 2,
            modifier = Modifier.drawWithContent {
                drawContent()
                if (fill > 0f) {
                    val y = size.height / 2
                    drawLine(p.dim, Offset(0f, y), Offset(size.width * fill.coerceIn(0f, 1f), y),
                        1.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        )
    }
}

/** Свой чекбокс: круг заливается градиентом «пружиной», а весь блок вздрагивает */
@Composable
fun DoneBox(checked: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val fill by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "fill"
    )
    val pulse = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(checked) {
        if (!first && checked) {
            pulse.snapTo(1.3f)
            pulse.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
        first = false
    }
    Box(
        Modifier.size(30.dp)
            .graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .softClick(pressScale = 0.85f, shape = CircleShape, onClick = onClick)
            .border(2.dp, p.track, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = fill; scaleY = fill; alpha = fill.coerceIn(0f, 1f) }
                .clip(CircleShape)
                .background(Aurora.horizontal),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = if (checked) "Выполнено" else "Отметить",
                tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}
