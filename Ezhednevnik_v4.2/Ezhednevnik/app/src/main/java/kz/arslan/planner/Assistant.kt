package kz.arslan.planner

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

/* ====== «Мозг» ИИ-ассистента: диалог, уточняющие вопросы, ответы на трёх языках ====== */

/** Язык ассистента: для распознавания речи, ответов и озвучки */
enum class AiLang(val label: String, val speech: String, val locale: Locale) {
    RU("РУС", "ru-RU", Locale("ru", "RU")),
    KK("ҚАЗ", "kk-KZ", Locale("kk", "KZ")),
    EN("ENG", "en-US", Locale.US)
}

/** Выбор фразы по языку: L(lang, "по-русски", "қазақша", "in English") */
fun L(lang: AiLang, ru: String, kk: String, en: String) = when (lang) {
    AiLang.RU -> ru
    AiLang.KK -> kk
    AiLang.EN -> en
}

data class ChatMsg(val mine: Boolean, val text: String, val id: Long = System.nanoTime())

/** О чём ассистент сейчас переспросил */
enum class Ask { NONE, TITLE, TIME }

/** Состояние разговора. Живёт в PlannerApp, поэтому не теряется при свайпе вкладок */
class AiChat {
    val messages = mutableStateListOf<ChatMsg>()
    var draft by mutableStateOf<Task?>(null)      // задача, которую ассистент собирает
    var ask by mutableStateOf(Ask.NONE)
    var busy by mutableStateOf(false)             // ждём ответа Claude
    private var dateGiven = false                 // дату назвали явно
    private var timeKnown = false                 // время уже известно

    fun say(text: String) {
        messages.add(ChatMsg(false, text))
    }

    /** Главный вход: фраза пользователя → ответ ассистента (его же и озвучиваем) */
    suspend fun handle(text: String, ctx: Context, lang: AiLang, tasks: List<Task>, done: Set<String>): String {
        val clean = text.trim()
        if (clean.isEmpty() || busy) return ""
        messages.add(ChatMsg(true, clean))
        val now = LocalDateTime.now()
        val reply = when {
            (ask != Ask.NONE || draft != null) && VoiceParser.isCancel(clean) -> {
                cancel()
                L(lang, "Хорошо, отменил.", "Жарайды, болдырмадым.", "Okay, cancelled.")
            }
            ask == Ask.TIME -> answerTime(clean, lang, now)
            ask == Ask.TITLE -> answerTitle(clean, lang, now)
            else -> fresh(clean, ctx, lang, tasks, done, now)
        }
        say(reply)
        return reply
    }

    fun cancel() {
        draft = null
        ask = Ask.NONE
    }

    /** Пользователь нажал «Создать»: возвращает готовую задачу с настоящим номером */
    fun confirm(ctx: Context, lang: AiLang): Pair<Task, String>? {
        val d = draft ?: return null
        val task = d.copy(id = TaskStore.nextId(ctx))
        cancel()
        val reply = L(lang,
            "Готово! ${summary(task, lang)}. Напомню вовремя.",
            "Дайын! ${summary(task, lang)}. Уақытында еске саламын.",
            "Done! ${summary(task, lang)}. I'll remind you on time.")
        say(reply)
        return task to reply
    }

    /* ---------- Новая фраза ---------- */

    private suspend fun fresh(
        text: String, ctx: Context, lang: AiLang, tasks: List<Task>, done: Set<String>, now: LocalDateTime
    ): String {
        val key = TaskStore.aiKey(ctx)
        var note = ""
        val r: VoiceParser.Result = if (key.isNotBlank()) {
            busy = true
            try {
                ClaudeClient.parse(key, text, lang, now)
            } catch (e: Exception) {
                note = L(lang,
                    "Claude недоступен (${e.message}), разобрал сам. ",
                    "Claude қолжетімсіз (${e.message}), өзім талдадым. ",
                    "Claude is unavailable (${e.message}), I parsed it myself. ")
                VoiceParser.parse(text, now)
            } finally {
                busy = false
            }
        } else {
            VoiceParser.parse(text, now)
        }

        return note + when (r.intent) {
            "hello" -> L(lang,
                "Привет! Скажи, что запланировать, или спроси «что у меня завтра?».",
                "Сәлем! Не жоспарлау керек екенін айтыңыз немесе «ертеңге не бар?» деп сұраңыз.",
                "Hi! Tell me what to plan, or ask “what do I have tomorrow?”")
            "list" -> listFor(r.date ?: now.toLocalDate(), tasks, done, lang)
            "create" -> startDraft(r, lang, now)
            else -> r.reply?.takeIf { it.isNotBlank() } ?: L(lang,
                "Не понял. Попробуй так: «завтра в 7 вечера тренировка».",
                "Түсінбедім. Былай айтып көріңіз: «ертең сағат 7-де жаттығу».",
                "Sorry, I didn't get that. Try: “tomorrow at 7 pm football”.")
        }
    }

    private fun startDraft(r: VoiceParser.Result, lang: AiLang, now: LocalDateTime): String {
        val rep = runCatching { Repeat.valueOf(r.repeat) }.getOrDefault(Repeat.NONE)
        val cat = runCatching { Category.valueOf(r.category) }.getOrDefault(Category.OTHER)
        dateGiven = r.date != null
        timeKnown = r.time != null
        draft = Task(
            id = 0,
            title = (r.title ?: "").trim(),
            date = r.date ?: now.toLocalDate(),
            time = r.time ?: LocalTime.of(9, 0),
            repeat = rep,
            remind = true,
            category = cat
        )
        return nextStep(lang, now)
    }

    /* ---------- Ответы на уточняющие вопросы ---------- */

    private fun answerTime(text: String, lang: AiLang, now: LocalDateTime): String {
        val full = VoiceParser.parse(text, now)
        val t = VoiceParser.parseTimeOnly(text) ?: full.time
            ?: return L(lang,
                "Не понял время. Скажи, например: «в 7 вечера» или «19:30».",
                "Уақытты түсінбедім. Мысалы: «сағат 7-де» немесе «19:30».",
                "I didn't catch the time. Say, for example, “7 pm” or “19:30”.")
        var d = draft ?: return ""
        d = d.copy(time = t)
        if (full.date != null && !dateGiven) {
            d = d.copy(date = full.date)
            dateGiven = true
        }
        draft = d
        timeKnown = true
        return nextStep(lang, now)
    }

    private fun answerTitle(text: String, lang: AiLang, now: LocalDateTime): String {
        val r = VoiceParser.parse(text, now)
        val title = (r.title ?: "").ifBlank { text.cap() }
        var d = draft ?: return ""
        d = d.copy(title = title)
        if (d.category == Category.OTHER) {
            d = d.copy(category = runCatching { Category.valueOf(r.category) }.getOrDefault(Category.OTHER))
        }
        if (r.time != null && !timeKnown) {
            d = d.copy(time = r.time)
            timeKnown = true
        }
        draft = d
        return nextStep(lang, now)
    }

    /** Чего не хватает? Сначала название, потом время, потом — подтверждение */
    private fun nextStep(lang: AiLang, now: LocalDateTime): String {
        val d = draft ?: return ""
        if (d.title.isBlank()) {
            ask = Ask.TITLE
            return L(lang, "Что нужно сделать?", "Не істеу керек?", "What should I add?")
        }
        if (!timeKnown) {
            ask = Ask.TIME
            return L(lang, "Во сколько напомнить?", "Сағат нешеде еске салайын?", "What time should I remind you?")
        }
        // день не назвали, а время сегодня уже прошло — значит, завтра
        if (!dateGiven && d.repeat == Repeat.NONE && LocalDateTime.of(d.date, d.time).isBefore(now)) {
            draft = d.copy(date = d.date.plusDays(1))
        }
        ask = Ask.NONE
        val s = summary(draft!!, lang)
        return L(lang, "Проверь: $s. Создаю?", "Тексеріңіз: $s. Қосайын ба?", "Check: $s. Shall I add it?")
    }

    /* ---------- Тексты ---------- */

    private fun listFor(day: LocalDate, tasks: List<Task>, done: Set<String>, lang: AiLang): String {
        val list = tasks.filter { it.occursOn(day) }.sortedBy { it.time }
        val dayName = dayName(day, lang)
        if (list.isEmpty()) {
            return L(lang,
                "${dayName.cap()} задач нет — свободный день.",
                "${dayName.cap()} тапсырма жоқ — бос күн.",
                "Nothing planned for $dayName.")
        }
        val head = L(lang,
            "${dayName.cap()}: ${list.size} ${plural(list.size, "задача", "задачи", "задач")}.",
            "${dayName.cap()}: ${list.size} тапсырма.",
            "${dayName.cap()}: ${list.size} ${if (list.size == 1) "task" else "tasks"}.")
        val lines = list.joinToString("\n") { t ->
            val mark = if (doneKey(t.id, day) in done) L(lang, " — готово", " — орындалды", " — done") else ""
            "${t.time} — ${t.title}$mark"
        }
        return "$head\n$lines"
    }

    companion object {
        private val KK_MONTHS = listOf("қаңтар", "ақпан", "наурыз", "сәуір", "мамыр", "маусым",
            "шілде", "тамыз", "қыркүйек", "қазан", "қараша", "желтоқсан")
        private val KK_DAYS = listOf("дүйсенбі", "сейсенбі", "сәрсенбі", "бейсенбі", "жұма", "сенбі", "жексенбі")

        /** «завтра», «4 декабря, пятница» / «ертең», «4 желтоқсан, жұма» / «tomorrow», «Friday, December 4» */
        fun dayName(d: LocalDate, lang: AiLang): String {
            val today = LocalDate.now()
            return when (lang) {
                AiLang.RU -> when (d) {
                    today -> "сегодня"
                    today.plusDays(1) -> "завтра"
                    today.plusDays(2) -> "послезавтра"
                    else -> "${d.dayOfMonth} ${monthGenitive(d)}, " +
                        d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, RU)
                }
                AiLang.KK -> when (d) {
                    today -> "бүгін"
                    today.plusDays(1) -> "ертең"
                    today.plusDays(2) -> "бүрсігүні"
                    else -> "${d.dayOfMonth} ${KK_MONTHS[d.monthValue - 1]}, ${KK_DAYS[d.dayOfWeek.value - 1]}"
                }
                AiLang.EN -> when (d) {
                    today -> "today"
                    today.plusDays(1) -> "tomorrow"
                    else -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + ", " +
                        d.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + d.dayOfMonth
                }
            }
        }

        /** «Тренировка» — завтра, 19:00, каждый день */
        fun summary(t: Task, lang: AiLang): String {
            val rep = when (t.repeat) {
                Repeat.NONE -> ""
                Repeat.DAILY -> ", " + L(lang, "каждый день", "күн сайын", "every day")
                Repeat.WEEKLY -> ", " + L(lang, "каждую неделю", "апта сайын", "every week")
            }
            return "«${t.title}» — ${dayName(t.date, lang)}, ${t.time}$rep"
        }
    }
}

/** Озвучка ответов. Если казахского голоса на телефоне нет — читает русским */
class Speaker(ctx: Context) : TextToSpeech.OnInitListener {
    private var ready = false
    private val tts = TextToSpeech(ctx.applicationContext, this)

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
    }

    fun say(text: String, lang: AiLang) {
        if (!ready || text.isBlank()) return
        val locale = if (tts.isLanguageAvailable(lang.locale) >= TextToSpeech.LANG_AVAILABLE) lang.locale
        else Locale("ru", "RU")
        tts.language = locale
        // «—» и кавычки голос читает странно — убираем
        val clean = text.replace("—", ",").replace("«", "").replace("»", "").replace("“", "").replace("”", "")
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ai")
    }

    fun stop() {
        if (ready) tts.stop()
    }

    fun shutdown() {
        tts.shutdown()
    }
}
