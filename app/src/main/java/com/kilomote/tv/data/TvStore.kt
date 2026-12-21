package com.kilomote.tv.data

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object TvStore {

    data class Tv(
        val id: String,
        val name: String,
        val ip: String,
        val mac: String,
        val clientKey: String,
        val udn: String = ""
    )

    private const val LIST = "tvs"
    private const val ACTIVE = "active_tv"
    private const val SHORTCUTS = "app_shortcuts"

    fun shortcutsKey(prefs: SharedPreferences): String =
        prefs.getString(ACTIVE, null)?.let { "${SHORTCUTS}_$it" } ?: SHORTCUTS

    fun list(prefs: SharedPreferences): List<Tv> = read(prefs)

    fun activeId(prefs: SharedPreferences): String? = prefs.getString(ACTIVE, null)

    fun active(prefs: SharedPreferences): Tv? = list(prefs).firstOrNull { it.id == activeId(prefs) }

    fun activeName(prefs: SharedPreferences): String = active(prefs)?.name ?: "TV Remote"

    fun nextDefaultName(prefs: SharedPreferences): String {
        val n = list(prefs).size
        return if (n == 0) "LG TV" else "LG TV ${n + 1}"
    }

    fun syncFromLive(prefs: SharedPreferences) {
        val id = prefs.getString(ACTIVE, null) ?: return
        val ip = prefs.getString("tv_ip", "") ?: ""
        if (ip.isBlank()) return
        write(prefs, read(prefs).map {
            if (it.id == id) it.copy(
                ip = ip,
                mac = prefs.getString("tv_mac", "") ?: "",
                clientKey = prefs.getString("client_key", "") ?: ""
            ) else it
        })
    }

    fun addFromLive(prefs: SharedPreferences, name: String, udn: String = ""): Tv {
        val tv = Tv(
            UUID.randomUUID().toString(),
            name.ifBlank { nextDefaultName(prefs) },
            prefs.getString("tv_ip", "") ?: "",
            prefs.getString("tv_mac", "") ?: "",
            prefs.getString("client_key", "") ?: "",
            udn
        )
        write(prefs, read(prefs) + tv)
        prefs.edit().putString(ACTIVE, tv.id).apply()
        return tv
    }

    fun switchTo(prefs: SharedPreferences, id: String) {
        syncFromLive(prefs)
        val tv = read(prefs).firstOrNull { it.id == id } ?: return
        prefs.edit()
            .putString(ACTIVE, tv.id)
            .putString("tv_ip", tv.ip)
            .putString("tv_mac", tv.mac)
            .putString("client_key", tv.clientKey)
            .apply()
    }

    fun beginAdd(prefs: SharedPreferences) {
        syncFromLive(prefs)
        prefs.edit().remove("tv_ip").remove("tv_mac").remove("client_key").apply()
    }

    fun cancelAdd(prefs: SharedPreferences) {
        val id = prefs.getString(ACTIVE, null) ?: return
        val tv = read(prefs).firstOrNull { it.id == id } ?: return
        prefs.edit()
            .putString("tv_ip", tv.ip)
            .putString("tv_mac", tv.mac)
            .putString("client_key", tv.clientKey)
            .apply()
    }

    fun update(prefs: SharedPreferences, id: String, name: String, ip: String, mac: String) {
        write(prefs, read(prefs).map {
            if (it.id == id) it.copy(
                name = name.trim().ifBlank { it.name },
                ip = ip.ifBlank { it.ip },
                mac = mac
            ) else it
        })
        if (prefs.getString(ACTIVE, null) == id) {
            val e = prefs.edit().putString("tv_mac", mac)
            if (ip.isNotBlank()) e.putString("tv_ip", ip)
            e.apply()
        }
    }

    fun setKeyForIp(prefs: SharedPreferences, ip: String, key: String) {
        val current = read(prefs)
        if (current.none { it.ip == ip && it.clientKey != key }) return
        write(prefs, current.map { if (it.ip == ip) it.copy(clientKey = key) else it })
    }

    fun match(prefs: SharedPreferences, ip: String, udn: String?): Tv? = list(prefs).firstOrNull { tv ->
        if (!udn.isNullOrBlank() && tv.udn.isNotBlank()) tv.udn == udn else tv.ip == ip
    }

    fun remove(prefs: SharedPreferences, id: String) {
        syncFromLive(prefs)
        val rest = read(prefs).filter { it.id != id }
        write(prefs, rest)
        prefs.edit().remove("${SHORTCUTS}_$id").apply()
        if (prefs.getString(ACTIVE, null) == id) {
            val next = rest.firstOrNull()
            if (next != null) switchTo(prefs, next.id)
            else prefs.edit().remove(ACTIVE).remove("tv_ip").remove("tv_mac").remove("client_key").apply()
        }
    }

    private fun read(prefs: SharedPreferences): List<Tv> {
        val raw = prefs.getString(LIST, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Tv(
                    id = o.optString("id"),
                    name = o.optString("name", "LG TV"),
                    ip = o.optString("ip"),
                    mac = o.optString("mac"),
                    clientKey = o.optString("clientKey"),
                    udn = o.optString("udn")
                ).takeIf { it.id.isNotEmpty() && it.ip.isNotEmpty() }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(prefs: SharedPreferences, list: List<Tv>) {
        val arr = JSONArray()
        for (tv in list) {
            arr.put(
                JSONObject()
                    .put("id", tv.id)
                    .put("name", tv.name)
                    .put("ip", tv.ip)
                    .put("mac", tv.mac)
                    .put("clientKey", tv.clientKey)
                    .put("udn", tv.udn)
            )
        }
        prefs.edit().putString(LIST, arr.toString()).apply()
    }
}
