package kz.arslan.planner

import android.content.Context
import org.json.JSONArray

/** Хранит задачи прямо в памяти телефона (SharedPreferences) */
object TaskStore {
    private const val PREFS = "planner"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): List<Task> {
        val raw = prefs(ctx).getString("tasks", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { Task.fromJson(arr.getJSONObject(it)) }
    }

    fun save(ctx: Context, tasks: List<Task>) {
        val arr = JSONArray()
        tasks.forEach { arr.put(it.toJson()) }
        prefs(ctx).edit().putString("tasks", arr.toString()).apply()
    }

    fun loadDone(ctx: Context): Set<String> =
        prefs(ctx).getStringSet("done", emptySet())?.toSet() ?: emptySet()

    fun saveDone(ctx: Context, done: Set<String>) {
        prefs(ctx).edit().putStringSet("done", HashSet(done)).apply()
    }

    fun nextId(ctx: Context): Int {
        val p = prefs(ctx)
        val id = p.getInt("next_id", 1)
        p.edit().putInt("next_id", id + 1).apply()
        return id
    }

    fun isDark(ctx: Context): Boolean = prefs(ctx).getBoolean("dark", true)

    fun setDark(ctx: Context, dark: Boolean) {
        prefs(ctx).edit().putBoolean("dark", dark).apply()
    }

    fun isOnboarded(ctx: Context): Boolean = prefs(ctx).getBoolean("onboarded", false)

    fun setOnboarded(ctx: Context) {
        prefs(ctx).edit().putBoolean("onboarded", true).apply()
    }

    /* ---- ИИ-ассистент ---- */

    /** Ключ Claude API. Хранится только на этом телефоне */
    fun aiKey(ctx: Context): String = prefs(ctx).getString("ai_key", "") ?: ""

    fun setAiKey(ctx: Context, key: String) {
        prefs(ctx).edit().putString("ai_key", key.trim()).apply()
    }

    fun aiLang(ctx: Context): AiLang =
        runCatching { AiLang.valueOf(prefs(ctx).getString("ai_lang", "RU") ?: "RU") }.getOrDefault(AiLang.RU)

    fun setAiLang(ctx: Context, lang: AiLang) {
        prefs(ctx).edit().putString("ai_lang", lang.name).apply()
    }

    fun aiSpeak(ctx: Context): Boolean = prefs(ctx).getBoolean("ai_speak", true)

    fun setAiSpeak(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("ai_speak", on).apply()
    }

    /* ---- Шаблоны недели (хранятся как JSON-текст) ---- */

    fun templatesJson(ctx: Context): String = prefs(ctx).getString("templates", "[]") ?: "[]"

    fun setTemplatesJson(ctx: Context, json: String) {
        prefs(ctx).edit().putString("templates", json).apply()
    }
}
