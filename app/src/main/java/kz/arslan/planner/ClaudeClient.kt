package kz.arslan.planner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Связь с Claude Haiku через интернет (Anthropic API).
 * Работает, только если в Настройках введён ключ. Без ключа ассистент пользуется VoiceParser.
 */
object ClaudeClient {
    /** Сначала новая модель, если её нет — предыдущая */
    private val MODELS = listOf("claude-haiku-5-5", "claude-haiku-4-5")

    class ApiError(message: String) : Exception(message)
    private class ModelMissing : Exception()

    /** Разобрать фразу. При любой ошибке бросает исключение — тогда разбираем сами */
    suspend fun parse(key: String, text: String, lang: AiLang, now: LocalDateTime): VoiceParser.Result =
        withContext(Dispatchers.IO) {
            toResult(ask(key, systemPrompt(lang, now), text))
        }

    /** Проверка ключа: null — всё хорошо, иначе текст ошибки */
    suspend fun check(key: String): String? = withContext(Dispatchers.IO) {
        try {
            ask(key, "Reply with the single word OK.", "ping")
            null
        } catch (e: Exception) {
            e.message ?: "нет связи"
        }
    }

    private fun ask(key: String, system: String, user: String): String {
        for (model in MODELS) {
            try {
                return call(key, model, system, user)
            } catch (e: ModelMissing) {
                // пробуем следующую модель
            }
        }
        throw ApiError("модель Claude недоступна")
    }

    private fun call(key: String, model: String, system: String, user: String): String {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 400)
            .put("system", system)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", user)))

        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 10_000
            c.readTimeout = 25_000
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json")
            c.setRequestProperty("x-api-key", key.trim())
            c.setRequestProperty("anthropic-version", "2023-06-01")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = try {
                c.responseCode
            } catch (e: Exception) {
                throw ApiError("нет интернета")
            }
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            if (code == 404 || (code == 400 && raw.contains("model"))) throw ModelMissing()
            if (code !in 200..299) {
                throw ApiError(
                    when {
                        code == 401 -> "неверный ключ"
                        code == 403 -> "у ключа нет доступа"
                        raw.contains("credit", ignoreCase = true) -> "на счёте API закончились деньги"
                        code == 429 -> "слишком много запросов, подожди минуту"
                        code >= 500 -> "сервер Claude перегружен"
                        else -> "ошибка $code"
                    }
                )
            }
            val content = JSONObject(raw).getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                val part = content.getJSONObject(i)
                if (part.optString("type") == "text") sb.append(part.optString("text"))
            }
            return sb.toString()
        } finally {
            c.disconnect()
        }
    }

    private fun systemPrompt(lang: AiLang, now: LocalDateTime): String {
        val weekday = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val language = when (lang) {
            AiLang.RU -> "Russian"
            AiLang.KK -> "Kazakh"
            AiLang.EN -> "English"
        }
        return """
            You turn one short phrase from a teenager's planner app into an action.
            Now: ${now.toLocalDate()} ($weekday), ${pad2(now.hour)}:${pad2(now.minute)}. Reply language: $language.
            Answer ONLY with one JSON object and nothing else:
            {"intent":"create|list|hello|unknown","title":"","date":"YYYY-MM-DD or null","time":"HH:MM or null","repeat":"NONE|DAILY|WEEKLY","category":"STUDY|SPORT|HOME|PERSONAL|OTHER","reply":""}
            Rules:
            - create: the user wants a task or a reminder. title = what to do, short, natural, in the language the user spoke, starting with a capital letter, without any date or time words (e.g. "Тренировка", "Позвонить маме", "Ағылшын сабағы").
            - list: the user asks what is planned. date = the day asked about (today if not said).
            - hello: just a greeting.
            - unknown: anything else; put a short helpful answer in reply.
            - date and time: null if the user did not say them. Resolve relative words (tomorrow, on Friday, in 2 hours) from the current date and time. "evening" without a time = 19:00, "morning" = 09:00, "afternoon" = 14:00, "night" = 22:00. A bare hour from 1 to 6 means PM.
            - repeat: DAILY for every day, WEEKLY for every week or every <weekday> (then date = the next such weekday). Otherwise NONE.
            - category: STUDY = school, lessons, homework, exams, reading; SPORT = training, sport; HOME = chores, shopping, cooking; PERSONAL = family, friends, calls, doctor, meetings, fun; OTHER = everything else.
            - reply: one short friendly sentence in $language, or empty.
            The user may speak Russian, Kazakh or English, sometimes mixed.
        """.trimIndent()
    }

    private fun JSONObject.str(name: String): String? =
        if (!has(name) || isNull(name)) null
        else optString(name).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun toResult(answer: String): VoiceParser.Result {
        val start = answer.indexOf('{')
        val end = answer.lastIndexOf('}')
        if (start < 0 || end <= start) throw ApiError("Claude ответил не по формату")
        val o = JSONObject(answer.substring(start, end + 1))
        val r = VoiceParser.Result()
        r.intent = o.str("intent") ?: "unknown"
        r.title = o.str("title") ?: ""
        r.date = o.str("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        r.time = o.str("time")?.let { t ->
            runCatching { LocalTime.parse(if (t.length == 4) "0$t" else t.take(5)) }.getOrNull()
        }
        r.repeat = o.str("repeat")?.uppercase()?.takeIf { it in setOf("NONE", "DAILY", "WEEKLY") } ?: "NONE"
        val cat = o.str("category")?.uppercase()
        r.category = if (cat != null && Category.values().any { it.name == cat }) cat
        else VoiceParser.guessCategory(r.title)
        r.reply = o.str("reply")
        return r
    }
}
