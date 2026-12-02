package kz.arslan.planner

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** Как часто повторяется задача */
enum class Repeat(val label: String, val short: String, val code: String) {
    NONE("один раз", "Один раз", "1X"),
    DAILY("каждый день", "Ежедневно", "DAY"),
    WEEKLY("каждую неделю", "Еженедельно", "WEEK")
}

/** Категория задачи: название, код и цвет (приглушённые тона, чтобы не спорить с градиентом) */
enum class Category(val label: String, val code: String, val color: Color) {
    STUDY("Учёба", "EDU", Color(0xFF5B7FE8)),
    SPORT("Спорт", "SPT", Color(0xFFE0766A)),
    HOME("Дом", "HOM", Color(0xFFD49343)),
    PERSONAL("Личное", "PSN", Color(0xFFB56FC0)),
    OTHER("Другое", "OTH", Color(0xFF7D879E))
}

/** Подзадача — пункт чек-листа внутри задачи */
data class Subtask(val id: Int, val title: String)

data class Task(
    val id: Int,
    val title: String,
    val date: LocalDate,
    val time: LocalTime,
    val repeat: Repeat,
    val remind: Boolean,
    val category: Category = Category.OTHER,
    val subtasks: List<Subtask> = emptyList(),
    /** Дни, которые пропускаются: так повторяющаяся задача «переезжает» с одного дня */
    val skips: Set<LocalDate> = emptySet()
) {
    fun occursOn(day: LocalDate): Boolean = day !in skips && when (repeat) {
        Repeat.NONE -> day == date
        Repeat.DAILY -> !day.isBefore(date)
        Repeat.WEEKLY -> !day.isBefore(date) && day.dayOfWeek == date.dayOfWeek
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("date", date.toString())
        .put("time", time.toString())
        .put("repeat", repeat.name)
        .put("remind", remind)
        .put("category", category.name)
        .put("subs", JSONArray().apply {
            subtasks.forEach { put(JSONObject().put("id", it.id).put("title", it.title)) }
        })
        .put("skips", JSONArray().apply { skips.forEach { put(it.toString()) } })

    companion object {
        fun fromJson(o: JSONObject) = Task(
            id = o.getInt("id"),
            title = o.getString("title"),
            date = LocalDate.parse(o.getString("date")),
            time = LocalTime.parse(o.getString("time")),
            repeat = Repeat.valueOf(o.getString("repeat")),
            remind = o.getBoolean("remind"),
            // старые задачи без категории получают «Другое»
            category = runCatching { Category.valueOf(o.optString("category", "OTHER")) }
                .getOrDefault(Category.OTHER),
            // старые задачи без подзадач получают пустой список
            subtasks = o.optJSONArray("subs")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val so = arr.getJSONObject(i)
                    Subtask(so.getInt("id"), so.getString("title"))
                }
            } ?: emptyList(),
            skips = o.optJSONArray("skips")?.let { arr ->
                (0 until arr.length()).map { LocalDate.parse(arr.getString(it)) }.toSet()
            } ?: emptySet()
        )
    }
}

fun doneKey(taskId: Int, day: LocalDate) = "$taskId|$day"

/** Отметка подзадачи в конкретный день: у повторяющихся задач галочки каждый день свои */
fun subDoneKey(taskId: Int, subId: Int, day: LocalDate) = "$taskId.$subId|$day"
