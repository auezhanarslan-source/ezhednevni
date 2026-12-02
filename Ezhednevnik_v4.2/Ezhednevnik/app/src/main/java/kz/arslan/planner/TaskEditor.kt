package kz.arslan.planner

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun TaskEditor(
    initial: Task?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit
) {
    val context = LocalContext.current
    val p = LocalPalette.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: defaultDate) }
    var time by remember {
        mutableStateOf(initial?.time ?: LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0))
    }
    var rep by remember { mutableStateOf(initial?.repeat ?: Repeat.NONE) }
    var remind by remember { mutableStateOf(initial?.remind ?: true) }
    var category by remember { mutableStateOf(initial?.category ?: Category.OTHER) }
    var subs by remember { mutableStateOf(initial?.subtasks ?: emptyList()) }
    var newSub by remember { mutableStateOf("") }
    var dragIndex by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(0f) }

    fun addSub() {
        if (newSub.isBlank()) return
        val id = (subs.maxOfOrNull { it.id } ?: 0) + 1
        subs = subs + Subtask(id, newSub.trim())
        newSub = ""
    }

    // системные окна выбора даты/времени — в цвет темы
    val pickerTheme = if (p.dark) android.R.style.Theme_DeviceDefault_Dialog
    else android.R.style.Theme_DeviceDefault_Light_Dialog

    AppDialog(
        title = if (initial == null || initial.id == 0) "Новая задача" else "Редактировать",
        confirmText = "Сохранить",
        confirmEnabled = title.isNotBlank(),
        onConfirm = {
            onSave(
                Task(
                    // id = 0 — черновик от ИИ-ассистента: это новая задача
                    id = initial?.id?.takeIf { it > 0 } ?: TaskStore.nextId(context),
                    title = title.trim(),
                    date = date, time = time, repeat = rep,
                    remind = remind, category = category,
                    skips = initial?.skips ?: emptySet(),
                    // если пункт набран, но «+» не нажали — тоже сохраняем
                    subtasks = if (newSub.isBlank()) subs
                    else subs + Subtask((subs.maxOfOrNull { it.id } ?: 0) + 1, newSub.trim())
                )
            )
        },
        onDismiss = onDismiss
    ) {
        SectionLabel("Что нужно сделать")
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            singleLine = true,
            shape = InnerShape,
            textStyle = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = p.fg),
            placeholder = { Text("например: SAT, 2 теста", fontFamily = Manrope, color = p.dim) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Aurora.blue, unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = p.inner, unfocusedContainerColor = p.inner,
                focusedTextColor = p.fg, unfocusedTextColor = p.fg, cursorColor = Aurora.blue
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        SectionLabel(if (subs.isEmpty()) "Подзадачи" else "Подзадачи · ${subs.size}")
        Spacer(Modifier.height(6.dp))
        // перетаскивание: тянешь за «≡» — пункт едет вверх или вниз
        val stepPx = with(LocalDensity.current) { 50.dp.toPx() }   // высота строки 44 + отступ 6
        subs.forEachIndexed { index, sub ->
            key(sub.id) {
                val dragging = index == dragIndex
                Row(
                    Modifier.fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset else 0f
                            val sc = if (dragging) 1.03f else 1f
                            scaleX = sc
                            scaleY = sc
                        }
                        .padding(bottom = 6.dp)
                        .then(if (dragging) Modifier.card(InnerShape, elevation = 10.dp) else Modifier.inner())
                        .height(44.dp)
                        .padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(R.drawable.ic_drag), contentDescription = "Перетащить",
                        tint = if (dragging) Aurora.blue else p.dim,
                        modifier = Modifier.size(40.dp)
                            .pointerInput(sub.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragIndex = subs.indexOfFirst { it.id == sub.id }
                                        dragOffset = 0f
                                    },
                                    onDragEnd = { dragIndex = -1; dragOffset = 0f },
                                    onDragCancel = { dragIndex = -1; dragOffset = 0f }
                                ) { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    val i = dragIndex
                                    if (i >= 0) {
                                        if (dragOffset > stepPx / 2 && i < subs.lastIndex) {
                                            subs = subs.toMutableList().apply { add(i + 1, removeAt(i)) }
                                            dragIndex = i + 1
                                            dragOffset -= stepPx
                                        } else if (dragOffset < -stepPx / 2 && i > 0) {
                                            subs = subs.toMutableList().apply { add(i - 1, removeAt(i)) }
                                            dragIndex = i - 1
                                            dragOffset += stepPx
                                        }
                                    }
                                }
                            }
                            .padding(10.dp)
                    )
                    Text(sub.title, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Medium,
                        fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    Icon(
                        painterResource(R.drawable.ic_trash), contentDescription = "Удалить пункт", tint = p.dim,
                        modifier = Modifier.size(36.dp)
                            .softClick(pressScale = 0.8f, shape = CircleShape) { subs = subs.filter { it.id != sub.id } }
                            .padding(9.dp)
                    )
                }
            }
        }
        if (subs.size > 1) {
            Text("Тяни за ≡, чтобы поменять порядок", color = p.dim, fontFamily = Manrope, fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 6.dp, start = 4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newSub,
                onValueChange = { newSub = it },
                singleLine = true,
                shape = InnerShape,
                textStyle = TextStyle(fontFamily = Manrope, fontSize = 14.sp, color = p.fg),
                placeholder = { Text("Добавить пункт", fontFamily = Manrope, color = p.dim, fontSize = 14.sp) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addSub() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Aurora.blue, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = p.inner, unfocusedContainerColor = p.inner,
                    focusedTextColor = p.fg, unfocusedTextColor = p.fg, cursorColor = Aurora.blue
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(R.drawable.ic_plus, "Добавить пункт", size = 44.dp) { addSub() }
        }

        Spacer(Modifier.height(14.dp))
        SectionLabel("Когда")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoBox("Дата", formatNum(date), Modifier.weight(1f)) {
                DatePickerDialog(
                    context, pickerTheme,
                    { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                    date.year, date.monthValue - 1, date.dayOfMonth
                ).show()
            }
            InfoBox("Время", time.toString(), Modifier.weight(1f)) {
                TimePickerDialog(
                    context, pickerTheme,
                    { _, h, min -> time = LocalTime.of(h, min) },
                    time.hour, time.minute, true
                ).show()
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionLabel("Категория")
        Spacer(Modifier.height(6.dp))
        Category.values().toList().chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { cat ->
                    Segment(cat.label, cat == category, cat.color, Modifier.weight(1f)) { category = cat }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("Повтор")
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Repeat.values().forEach { r ->
                Segment(r.short, r == rep, null, Modifier.weight(1f)) { rep = r }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth()
                .softClick(pressScale = 0.97f, haptic = true, shape = InnerShape) { remind = !remind }
                .inner().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Напоминание", color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(if (remind) "уведомление придёт вовремя" else "без уведомления",
                    color = p.dim, fontFamily = Manrope, fontSize = 12.sp)
            }
            Switch(
                checked = remind,
                onCheckedChange = { remind = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White, checkedTrackColor = Aurora.blue,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = p.dim, uncheckedTrackColor = p.track,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

/** Поле-кнопка: подпись + крупное значение */
@Composable
private fun InfoBox(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier.softClick(pressScale = 0.94f, shape = InnerShape, onClick = onClick)
            .inner().padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, color = p.dim, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp)
        Text(value, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
    }
}

/**
 * Сегмент выбора. Выбранный: категория — заливка её цветом, повтор — градиент.
 * Переход плавный: заливка проявляется поверх спокойного фона.
 */
@Composable
private fun Segment(text: String, selected: Boolean, color: Color?, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = InnerShape
    val a by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "seg")
    val textColor = lerp(if (color != null) color else p.dim, Color.White, a)
    Box(
        modifier.softClick(pressScale = 0.9f, haptic = true, shape = shape, onClick = onClick)
            .clip(shape).background(p.inner),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.matchParentSize().alpha(a)
                .then(if (color != null) Modifier.background(color) else Modifier.background(Aurora.horizontal))
        )
        Text(text, color = textColor, fontFamily = Manrope, fontWeight = FontWeight.Bold,
            fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp))
    }
}
