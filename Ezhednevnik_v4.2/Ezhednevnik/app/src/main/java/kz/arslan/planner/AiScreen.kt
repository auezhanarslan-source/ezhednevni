package kz.arslan.planner

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Вкладка ИИ-ассистента: голос или текст → задача.
 * Голос распознаёт сервис Google на телефоне, смысл разбирает VoiceParser (или Claude Haiku, если есть ключ).
 */
@Composable
fun AiScreen(
    chat: AiChat,
    tasks: List<Task>,
    done: Set<String>,
    onCreate: (Task) -> Unit,
    onEdit: (Task) -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var lang by remember { mutableStateOf(TaskStore.aiLang(ctx)) }
    var speakOn by remember { mutableStateOf(TaskStore.aiSpeak(ctx)) }
    var input by remember { mutableStateOf("") }
    val hasKey = TaskStore.aiKey(ctx).isNotBlank()

    // озвучка: создаём один раз, выключаем при уходе с экрана
    val speaker = remember { Speaker(ctx) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    fun send(text: String) {
        if (text.isBlank()) return
        speaker.stop()
        scope.launch {
            val reply = chat.handle(text, ctx, lang, tasks, done)
            if (speakOn) speaker.say(reply, lang)
        }
    }

    // голосовой ввод: системное окно Google «Говорите…»
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val heard = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (res.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) send(heard)
    }
    fun listen() {
        speaker.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.speech)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.speech)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, L(lang, "Говори…", "Сөйлеңіз…", "Speak…"))
        try {
            voice.launch(intent)
        } catch (e: ActivityNotFoundException) {
            chat.say("На телефоне нет голосового ввода Google. Установи приложение «Google» из Play Маркета или пиши текстом.")
        }
    }

    val scroll = rememberScrollState()
    LaunchedEffect(chat.messages.size, chat.busy, chat.draft, chat.ask) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 6.dp)) {
        // Шапка
        Row(
            Modifier.fillMaxWidth().auroraCard().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.ic_ai), contentDescription = null,
                    tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("ИИ-ассистент", color = Color.White, fontFamily = Manrope,
                    fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text(if (hasKey) "Claude Haiku · онлайн" else "Свой разборщик · без интернета",
                    color = Color.White.copy(alpha = 0.85f), fontFamily = Manrope,
                    fontWeight = FontWeight.Medium, fontSize = 12.sp)
            }
            RoundIconButton(
                icon = if (speakOn) R.drawable.ic_speaker else R.drawable.ic_speaker_off,
                description = "Озвучка",
                onAccent = true
            ) {
                speakOn = !speakOn
                TaskStore.setAiSpeak(ctx, speakOn)
                if (!speakOn) speaker.stop()
            }
        }

        Spacer(Modifier.height(10.dp))

        // Язык
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AiLang.values().forEach { l ->
                LangTab(l.label, l == lang, Modifier.weight(1f)) {
                    lang = l
                    TaskStore.setAiLang(ctx, l)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Разговор
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (chat.messages.isEmpty()) {
                Examples(lang) { send(it) }
            }
            chat.messages.forEach { m -> Bubble(m) }

            if (chat.busy) {
                Row(
                    Modifier.card().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BreathingDot()
                    Spacer(Modifier.width(8.dp))
                    Text("Claude думает…", color = p.dim, fontFamily = Manrope, fontSize = 14.sp)
                }
            }

            // быстрые ответы на «Во сколько?»
            if (chat.ask == Ask.TIME && !chat.busy) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("09:00", "14:00", "19:00", "21:00").forEach { t ->
                        QuickChip(t) { send(t) }
                    }
                }
            }

            // карточка-подтверждение
            val draft = chat.draft
            AnimatedVisibility(
                visible = draft != null && chat.ask == Ask.NONE,
                enter = scaleIn(initialScale = 0.9f) + fadeIn(),
                exit = scaleOut(targetScale = 0.9f) + fadeOut()
            ) {
                if (draft != null) {
                    DraftCard(
                        draft = draft,
                        onCreate = {
                            chat.confirm(ctx, lang)?.let { (task, reply) ->
                                onCreate(task)
                                if (speakOn) speaker.say(reply, lang)
                            }
                        },
                        onEdit = {
                            onEdit(draft)
                            chat.cancel()
                        },
                        onCancel = {
                            chat.cancel()
                            chat.say(L(lang, "Хорошо, отменил.", "Жарайды, болдырмадым.", "Okay, cancelled."))
                        }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(8.dp))

        // Ввод: текст или микрофон
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                textStyle = TextStyle(fontFamily = Manrope, fontSize = 15.sp, color = p.fg),
                placeholder = {
                    Text(
                        when (chat.ask) {
                            Ask.TIME -> L(lang, "Например: в 7 вечера", "Мысалы: сағат 7-де", "For example: 7 pm")
                            Ask.TITLE -> L(lang, "Что сделать?", "Не істеу керек?", "What to do?")
                            Ask.NONE -> L(lang, "Напиши или нажми микрофон", "Жазыңыз немесе микрофонды басыңыз", "Type or tap the mic")
                        },
                        fontFamily = Manrope, color = p.dim, fontSize = 14.sp, maxLines = 1
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(input); input = "" }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Aurora.blue, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = p.card, unfocusedContainerColor = p.card,
                    focusedTextColor = p.fg, unfocusedTextColor = p.fg, cursorColor = Aurora.blue
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            if (input.isNotBlank()) {
                RoundIconButton(R.drawable.ic_send, "Отправить", size = 52.dp) {
                    send(input)
                    input = ""
                }
            } else {
                MicButton(enabled = !chat.busy) { listen() }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** Большая круглая кнопка микрофона с градиентом */
@Composable
private fun MicButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp)
            .softClick(enabled = enabled, pressScale = 0.86f, haptic = true, shape = CircleShape, onClick = onClick)
            .auroraCard(CircleShape, elevation = 10.dp, brush = Aurora.diagonal),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.ic_mic), contentDescription = "Сказать голосом",
            tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

/** Пузырь сообщения: мои — градиентом справа, ассистента — карточкой слева */
@Composable
private fun Bubble(m: ChatMsg) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Appear(0) {
            val shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (m.mine) 18.dp else 6.dp,
                bottomEnd = if (m.mine) 6.dp else 18.dp
            )
            Text(
                m.text,
                color = if (m.mine) Color.White else p.fg,
                fontFamily = Manrope, fontSize = 15.sp, lineHeight = 21.sp,
                fontWeight = if (m.mine) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.widthIn(max = 290.dp)
                    .then(
                        if (m.mine) Modifier.auroraCard(shape, elevation = 4.dp, brush = Aurora.soft)
                        else Modifier.card(shape, elevation = 4.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

/** Карточка «Проверь задачу» с кнопками */
@Composable
private fun DraftCard(draft: Task, onCreate: () -> Unit, onEdit: () -> Unit, onCancel: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        SectionLabel("Новая задача", color = Aurora.blue)
        Spacer(Modifier.height(6.dp))
        Text(draft.title, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(draft.category.label, draft.category.color)
            val day = dayTitle(draft.date)
            Chip(if (day == "Сегодня" || day == "Завтра") day else "${draft.date.dayOfMonth} ${monthGenitive(draft.date)}")
            Chip(draft.time.toString(), Aurora.blue, icon = R.drawable.ic_bell)
            if (draft.repeat != Repeat.NONE) Chip(draft.repeat.short, Aurora.teal)
        }
        Spacer(Modifier.height(14.dp))
        GradientButton("Создать", Modifier.fillMaxWidth(), icon = R.drawable.ic_check, haptic = true, onClick = onCreate)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Изменить", Modifier.weight(1f), onClick = onEdit)
            SoftButton("Отмена", Modifier.weight(1f), onClick = onCancel)
        }
    }
}

/** Примеры фраз — нажми, и ассистент их выполнит */
@Composable
private fun Examples(lang: AiLang, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    val examples = when (lang) {
        AiLang.RU -> listOf("Завтра в 7 вечера тренировка", "Каждый день в 21:00 английский", "Что у меня завтра?")
        AiLang.KK -> listOf("Ертең сағат 8-де ағылшын сабағы", "Күн сайын кешке кітап оқу", "Ертеңге не бар?")
        AiLang.EN -> listOf("Tomorrow at 6 pm football", "Every day at 9 pm SAT practice", "What do I have tomorrow?")
    }
    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        CardTitle("Скажи или напиши")
        Spacer(Modifier.height(4.dp))
        Text("Я пойму дату, время, повтор и сам выберу категорию. Если чего-то не хватит — переспрошу.",
            color = p.dim, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        examples.forEach { e ->
            Text(
                "«$e»", color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .softClick(pressScale = 0.97f, shape = InnerShape) { onPick(e) }
                    .inner().padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun QuickChip(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(
        text, color = p.fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp,
        modifier = Modifier.softClick(pressScale = 0.9f, haptic = true, shape = PillShape, onClick = onClick)
            .card(PillShape, elevation = 3.dp).padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** Вкладка выбора языка: выбранная — градиент */
@Composable
private fun LangTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier.softClick(pressScale = 0.92f, haptic = true, shape = PillShape, onClick = onClick)
            .then(if (selected) Modifier.auroraCard(PillShape, elevation = 4.dp, brush = Aurora.horizontal)
                  else Modifier.card(PillShape, elevation = 2.dp))
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) Color.White else p.dim, fontFamily = Manrope,
            fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
