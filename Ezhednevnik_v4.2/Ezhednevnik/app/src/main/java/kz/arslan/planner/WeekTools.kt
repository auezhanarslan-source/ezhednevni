package kz.arslan.planner

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/** Пункт шаблона: в какой день недели, во сколько и что */
data class TemplateItem(
    val dow: Int,                 // 1 — понедельник … 7 — воскресенье
    val title: String,
    val time: LocalTime,
    val category: Category,
    val remind: Boolean,
    val subtasks: List<Subtask>
)

data class WeekTemplate(val id: Long, val name: String, val items: List<TemplateItem>)

/* ====== Неделя: шаблоны, «Поделиться», сохранение картинкой ====== */
object WeekTools {

    fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** «7–13 декабря» или «28 декабря – 3 января» */
    fun weekLabel(start: LocalDate): String {
        val end = start.plusDays(6)
        return if (start.month == end.month) "${start.dayOfMonth}–${end.dayOfMonth} ${monthGenitive(end)}"
        else "${start.dayOfMonth} ${monthGenitive(start)} – ${end.dayOfMonth} ${monthGenitive(end)}"
    }

    /** Разовые задачи недели — именно их запоминает шаблон (повторяющиеся и так повторяются) */
    fun oneTimeInWeek(tasks: List<Task>, start: LocalDate): List<Task> {
        val end = start.plusDays(6)
        return tasks.filter { it.repeat == Repeat.NONE && !it.date.isBefore(start) && !it.date.isAfter(end) }
            .sortedWith(compareBy({ it.date }, { it.time }))
    }

    /* ---------- Шаблоны ---------- */

    fun makeTemplate(name: String, tasks: List<Task>, start: LocalDate) = WeekTemplate(
        id = System.currentTimeMillis(),
        name = name.trim(),
        items = oneTimeInWeek(tasks, start).map {
            TemplateItem(it.date.dayOfWeek.value, it.title, it.time, it.category, it.remind, it.subtasks)
        }
    )

    /** Превратить шаблон в настоящие задачи на выбранную неделю */
    fun applyTemplate(ctx: Context, t: WeekTemplate, start: LocalDate): List<Task> = t.items.map {
        Task(
            id = TaskStore.nextId(ctx),
            title = it.title,
            date = start.plusDays((it.dow - 1).toLong()),
            time = it.time,
            repeat = Repeat.NONE,
            remind = it.remind,
            category = it.category,
            subtasks = it.subtasks
        )
    }

    fun loadTemplates(ctx: Context): List<WeekTemplate> = runCatching {
        val arr = JSONArray(TaskStore.templatesJson(ctx))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val items = o.getJSONArray("items")
            WeekTemplate(
                id = o.getLong("id"),
                name = o.getString("name"),
                items = (0 until items.length()).map { j ->
                    val io = items.getJSONObject(j)
                    val subs = io.optJSONArray("subs")
                    TemplateItem(
                        dow = io.getInt("dow"),
                        title = io.getString("title"),
                        time = LocalTime.parse(io.getString("time")),
                        category = runCatching { Category.valueOf(io.getString("category")) }.getOrDefault(Category.OTHER),
                        remind = io.optBoolean("remind", true),
                        subtasks = if (subs == null) emptyList() else (0 until subs.length()).map { k ->
                            val so = subs.getJSONObject(k)
                            Subtask(so.getInt("id"), so.getString("title"))
                        }
                    )
                }
            )
        }
    }.getOrDefault(emptyList())

    fun saveTemplates(ctx: Context, list: List<WeekTemplate>) {
        val arr = JSONArray()
        list.forEach { t ->
            val items = JSONArray()
            t.items.forEach { i ->
                val subs = JSONArray()
                i.subtasks.forEach { subs.put(JSONObject().put("id", it.id).put("title", it.title)) }
                items.put(
                    JSONObject().put("dow", i.dow).put("title", i.title).put("time", i.time.toString())
                        .put("category", i.category.name).put("remind", i.remind).put("subs", subs)
                )
            }
            arr.put(JSONObject().put("id", t.id).put("name", t.name).put("items", items))
        }
        TaskStore.setTemplatesJson(ctx, arr.toString())
    }

    /* ---------- Поделиться текстом ---------- */

    fun weekText(tasks: List<Task>, done: Set<String>, start: LocalDate): String {
        val sb = StringBuilder("Расписание на неделю: ${weekLabel(start)} ${start.plusDays(6).year}\n")
        for (i in 0 until 7) {
            val d = start.plusDays(i.toLong())
            val dayTasks = tasks.filter { it.occursOn(d) }.sortedBy { it.time }
            sb.append("\n").append(d.dayOfWeek.getDisplayName(TextStyle.FULL, RU).cap())
                .append(", ${d.dayOfMonth} ${monthGenitive(d)}\n")
            if (dayTasks.isEmpty()) sb.append("   свободно\n")
            dayTasks.forEach { t ->
                val mark = if (doneKey(t.id, d) in done) "✅" else "▫️"
                sb.append("$mark ${t.time} — ${t.title} (${t.category.label})\n")
                t.subtasks.forEach { s ->
                    sb.append(if (subDoneKey(t.id, s.id, d) in done) "      ✓ " else "      ○ ").append(s.title).append("\n")
                }
            }
        }
        return sb.toString()
    }

    fun shareText(ctx: Context, tasks: List<Task>, done: Set<String>, start: LocalDate) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, weekText(tasks, done, start))
        ctx.startActivity(Intent.createChooser(i, "Поделиться расписанием"))
    }

    /* ---------- Картинка ---------- */

    private sealed class Line(val h: Float) {
        class Day(val text: String) : Line(78f)
        class Item(val time: String, val title: String, val color: Int, val done: Boolean) : Line(66f)
        class Sub(val title: String, val done: Boolean) : Line(52f)
        object Free : Line(52f)
        object Gap : Line(22f)
    }

    /** Рисует неделю в стиле «Аврора» (светлая тема — удобно и для телефона, и для печати) */
    fun renderImage(ctx: Context, tasks: List<Task>, done: Set<String>, start: LocalDate): Bitmap {
        val w = 1080
        val pad = 60f
        val fontX = ResourcesCompat.getFont(ctx, R.font.manrope_extrabold) ?: Typeface.DEFAULT_BOLD
        val fontB = ResourcesCompat.getFont(ctx, R.font.manrope_bold) ?: Typeface.DEFAULT_BOLD
        val fontM = ResourcesCompat.getFont(ctx, R.font.manrope_medium) ?: Typeface.DEFAULT

        val bg = LightPalette.bg.toArgb()
        val fg = LightPalette.fg.toArgb()
        val dim = LightPalette.dim.toArgb()
        val track = LightPalette.track.toArgb()
        val teal = Aurora.teal.toArgb()

        // 1. собираем строки
        val lines = mutableListOf<Line>()
        for (i in 0 until 7) {
            val d = start.plusDays(i.toLong())
            lines += Line.Day(d.dayOfWeek.getDisplayName(TextStyle.FULL, RU).cap() + ", ${d.dayOfMonth} ${monthGenitive(d)}")
            val dayTasks = tasks.filter { it.occursOn(d) }.sortedBy { it.time }
            if (dayTasks.isEmpty()) lines += Line.Free
            dayTasks.forEach { t ->
                lines += Line.Item(t.time.toString(), t.title, t.category.color.toArgb(), doneKey(t.id, d) in done)
                t.subtasks.forEach { s -> lines += Line.Sub(s.title, subDoneKey(t.id, s.id, d) in done) }
            }
            lines += Line.Gap
        }
        val headerH = 210f
        val height = (pad + headerH + 40f + lines.sumOf { it.h.toDouble() }.toFloat() + 90f).toInt()

        val bmp = Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg)

        // 2. шапка с градиентом
        val header = RectF(pad, pad, w - pad, pad + headerH)
        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(header.left, header.top, header.right, header.bottom,
                intArrayOf(Aurora.violet.toArgb(), Aurora.blue.toArgb(), Aurora.teal.toArgb()), null, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(header, 48f, 48f, grad)
        val white = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        white.typeface = fontB; white.textSize = 36f; white.alpha = 210
        c.drawText("Неделя ${weekOf(start)} · расписание", pad + 44f, pad + 78f, white)
        white.typeface = fontX; white.textSize = 62f; white.alpha = 255
        c.drawText("${weekLabel(start)} ${start.plusDays(6).year}", pad + 44f, pad + 158f, white)

        // 3. дни и задачи
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        val shape = Paint(Paint.ANTI_ALIAS_FLAG)
        var y = pad + headerH + 40f
        for (line in lines) {
            val base = y + line.h * 0.66f
            when (line) {
                is Line.Day -> {
                    text.typeface = fontX; text.textSize = 40f; text.color = fg
                    c.drawText(line.text, pad + 8f, base, text)
                }
                is Line.Item -> {
                    shape.color = line.color; shape.style = Paint.Style.FILL
                    c.drawCircle(pad + 22f, base - 12f, 11f, shape)
                    text.typeface = fontX; text.textSize = 36f; text.color = if (line.done) dim else fg
                    c.drawText(line.time, pad + 50f, base, text)
                    val x = pad + 180f
                    val maxW = w - pad - x - 60f
                    text.typeface = fontM
                    val title = TextUtils.ellipsize(line.title, text, maxW, TextUtils.TruncateAt.END).toString()
                    c.drawText(title, x, base, text)
                    if (line.done) {
                        shape.color = dim; shape.strokeWidth = 3f
                        c.drawLine(x, base - 12f, x + text.measureText(title), base - 12f, shape)
                        text.color = teal; text.typeface = fontX
                        c.drawText("✓", w - pad - 40f, base, text)
                    }
                }
                is Line.Sub -> {
                    val x = pad + 180f
                    val box = RectF(x, base - 30f, x + 28f, base - 2f)
                    if (line.done) {
                        shape.style = Paint.Style.FILL; shape.color = teal
                        c.drawRoundRect(box, 7f, 7f, shape)
                    } else {
                        shape.style = Paint.Style.STROKE; shape.strokeWidth = 3f; shape.color = track
                        c.drawRoundRect(box, 7f, 7f, shape)
                    }
                    shape.style = Paint.Style.FILL
                    text.typeface = fontM; text.textSize = 30f; text.color = if (line.done) dim else fg
                    val tx = x + 46f
                    val title = TextUtils.ellipsize(line.title, text, w - pad - tx - 20f, TextUtils.TruncateAt.END).toString()
                    c.drawText(title, tx, base, text)
                    if (line.done) {
                        shape.color = dim; shape.strokeWidth = 2.5f
                        c.drawLine(tx, base - 10f, tx + text.measureText(title), base - 10f, shape)
                    }
                }
                Line.Free -> {
                    text.typeface = fontM; text.textSize = 30f; text.color = dim
                    c.drawText("свободно", pad + 50f, base, text)
                }
                Line.Gap -> {
                    shape.color = track; shape.strokeWidth = 2f; shape.style = Paint.Style.FILL
                    c.drawLine(pad + 8f, y + line.h / 2, w - pad - 8f, y + line.h / 2, shape)
                }
            }
            y += line.h
        }

        // 4. подпись
        text.typeface = fontB; text.textSize = 26f; text.color = dim
        val sign = "Ежедневник · «Аврора»"
        c.drawText(sign, (w - text.measureText(sign)) / 2, height - 40f, text)
        return bmp
    }

    /** Отправить картинку: Telegram, WhatsApp, «Сохранить» и т.д. */
    fun shareImage(ctx: Context, bmp: Bitmap) {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "week.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        val i = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("week", uri)
        ctx.startActivity(Intent.createChooser(i, "Поделиться расписанием"))
    }

    /** Сохранить картинку в галерею (папка «Pictures/Ежедневник»). Android 10+ */
    fun saveToGallery(ctx: Context, bmp: Bitmap, start: LocalDate): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Неделя_$start.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Ежедневник")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                ?: return false
            true
        }.getOrDefault(false)
    }
}
