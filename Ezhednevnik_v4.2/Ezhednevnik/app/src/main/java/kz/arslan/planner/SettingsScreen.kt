package kz.arslan.planner

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(dark: Boolean, onToggleTheme: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current

    // проверяем разрешения каждый раз, когда возвращаемся из системных настроек
    var refresh by remember { mutableStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val notifOk = remember(refresh) { Permissions.notificationsOk(ctx) }
    val batteryOk = remember(refresh) { Permissions.batteryOk(ctx) }
    val exactOk = remember(refresh) { Permissions.exactAlarmsOk(ctx) }

    var testSent by remember { mutableStateOf(false) }
    LaunchedEffect(testSent) {
        if (testSent) {
            delay(12_000)
            testSent = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Section("Внешний вид", 0) {
            SettingRow("Тема", if (dark) "Тёмная" else "Светлая", onClick = onToggleTheme)
        }

        Section("Уведомления · проверка", 1) {
            StatusRow("Уведомления", notifOk) { Permissions.openNotifications(ctx) }
            StatusRow("Работа в фоне", batteryOk) { Permissions.openBattery(ctx) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                StatusRow("Точное время", exactOk) { Permissions.openExactAlarms(ctx) }
            }
            if (Permissions.isXiaomi()) {
                StatusRow("Автозапуск", null) { Permissions.openAutostart(ctx) }
                Spacer(Modifier.height(4.dp))
                Hint("Xiaomi / POCO: включи автозапуск, иначе напоминания могут опаздывать")
            }
            Spacer(Modifier.height(12.dp))
            if (testSent) {
                SoftButton("Жди 10 секунд…", Modifier.fillMaxWidth(), enabled = false) {}
            } else {
                GradientButton("Тест: уведомление через 10 с", Modifier.fillMaxWidth(), haptic = true) {
                    ReminderScheduler.scheduleTest(ctx)
                    testSent = true
                }
            }
            Spacer(Modifier.height(6.dp))
            Hint("Нажми и сверни приложение — уведомление должно прийти")
        }

        Section("ИИ-ассистент", 2) {
            AiKeySettings()
        }

        Section("О приложении", 3) {
            Text("Ежедневник 4.2 · «Аврора» + ИИ", color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Hint("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Ключ Claude: ввод, проверка, удаление */
@Composable
private fun AiKeySettings() {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(TaskStore.aiKey(ctx)) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Режим", color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (key.isBlank()) Chip("Без интернета", Aurora.teal) else Chip("Claude Haiku", Aurora.violet, filled = true)
    }
    Spacer(Modifier.height(8.dp))
    Hint("Без ключа работает свой разборщик фраз — бесплатно и без интернета. " +
        "С ключом Claude Haiku лучше понимает сложные и смешанные фразы.")
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = key,
        onValueChange = {
            key = it.trim()
            TaskStore.setAiKey(ctx, key)
            status = null
        },
        singleLine = true,
        shape = InnerShape,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = TextStyle(fontFamily = Manrope, fontSize = 15.sp, color = p.fg),
        placeholder = { Text("Ключ Claude API: sk-ant-…", fontFamily = Manrope, color = p.dim) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Aurora.blue, unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = p.inner, unfocusedContainerColor = p.inner,
            focusedTextColor = p.fg, unfocusedTextColor = p.fg, cursorColor = Aurora.blue
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GradientButton(
            if (checking) "Проверяю…" else "Проверить ключ",
            Modifier.weight(1f),
            enabled = key.isNotBlank() && !checking,
            haptic = true
        ) {
            checking = true
            scope.launch {
                val err = ClaudeClient.check(key)
                statusOk = err == null
                status = if (err == null) "Ключ работает" else "Не работает: $err"
                checking = false
            }
        }
        if (key.isNotBlank()) {
            SoftButton("Удалить") {
                key = ""
                TaskStore.setAiKey(ctx, "")
                status = null
            }
        }
    }
    status?.let {
        Spacer(Modifier.height(8.dp))
        Text(it, color = if (statusOk) Aurora.teal else Aurora.coral, fontFamily = Manrope,
            fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
    Spacer(Modifier.height(8.dp))
    Hint("Ключ хранится только на этом телефоне. Получить его: console.anthropic.com → API Keys. " +
        "Язык и озвучка переключаются прямо на вкладке ИИ.")
}

@Composable
private fun Section(title: String, index: Int, content: @Composable () -> Unit) {
    Appear(index) {
        Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
            CardTitle(title)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun Hint(text: String) {
    val p = LocalPalette.current
    Text(text, color = p.dim, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
private fun SettingRow(label: String, value: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth()
            .softClick(pressScale = 0.97f, haptic = true, shape = InnerShape, onClick = onClick)
            .inner().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, modifier = Modifier.weight(1f))
        Chip(value, Aurora.blue)
    }
}

/** Строка проверки: «В порядке» — всё хорошо, «Исправить» — нужно включить, нажатие открывает настройки */
@Composable
private fun StatusRow(label: String, ok: Boolean?, onFix: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .softClick(pressScale = 0.97f, shape = InnerShape, onClick = onFix)
            .inner().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, modifier = Modifier.weight(1f))
        when (ok) {
            true -> Chip("В порядке", Aurora.teal)
            false -> Chip("Исправить", Aurora.coral, filled = true)
            null -> Chip("Открыть", Aurora.blue)
        }
    }
}
