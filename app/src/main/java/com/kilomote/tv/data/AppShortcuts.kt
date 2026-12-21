package com.kilomote.tv.data

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object AppShortcuts {
    data class Shortcut(val id: String, val label: String)

    fun get(prefs: SharedPreferences): List<Shortcut> {
        val raw = prefs.getString(TvStore.shortcutsKey(prefs), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id")
                val label = o.optString("label")
                if (id.isNotEmpty() && label.isNotEmpty()) Shortcut(id, label) else null
            }
        }.getOrDefault(emptyList())
    }

    fun set(prefs: SharedPreferences, list: List<Shortcut>) {
        val arr = JSONArray()
        list.take(8).forEach { arr.put(JSONObject().put("id", it.id).put("label", it.label)) }
        prefs.edit().putString(TvStore.shortcutsKey(prefs), arr.toString()).apply()
    }
}
