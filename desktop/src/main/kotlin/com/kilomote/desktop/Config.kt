package com.kilomote.desktop

import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.UUID

data class Shortcut(val id: String, val label: String)

data class TvDevice(
    val id: String,
    val name: String,
    val ip: String,
    val mac: String = "",
    val clientKey: String = "",
    val udn: String = ""
)

data class AppConfig(
    val tvs: List<TvDevice> = emptyList(),
    val activeId: String? = null,
    val lightTheme: Boolean = false,
    val touchpadDefault: Boolean = false,
    val alwaysOnTop: Boolean = false,
    val shortcutsByTv: Map<String, List<Shortcut>> = emptyMap(),
    val version: Int = 1
) {
    val activeTv: TvDevice? get() = tvs.firstOrNull { it.id == activeId }
    val shortcuts: List<Shortcut> get() = activeId?.let { shortcutsByTv[it] }.orEmpty()
}

/**
 * Thread-safe JSON settings store. On Windows the file lives in
 * `%APPDATA%\KiloMote\config.json`; elsewhere it falls back to `~/.kilomote/config.json`.
 */
class ConfigStore(val file: Path = defaultConfigFile()) {

    private val lock = Any()
    private var config: AppConfig = load()

    @Synchronized
    fun snapshot(): AppConfig = config

    @Synchronized
    fun update(transform: (AppConfig) -> AppConfig): AppConfig {
        config = transform(config)
        persist(config)
        return config
    }

    fun addTv(name: String, ip: String, clientKey: String, mac: String = "", udn: String = ""): TvDevice {
        var added: TvDevice? = null
        update { current ->
            val defaultName = if (current.tvs.isEmpty()) "LG TV" else "LG TV ${current.tvs.size + 1}"
            val tv = TvDevice(
                id = UUID.randomUUID().toString(),
                name = name.ifBlank { defaultName },
                ip = ip.trim(),
                mac = mac.trim(),
                clientKey = clientKey,
                udn = udn
            )
            added = tv
            current.copy(tvs = current.tvs + tv, activeId = tv.id)
        }
        return added!!
    }

    fun selectTv(id: String) {
        update { current ->
            if (current.tvs.none { it.id == id }) current else current.copy(activeId = id)
        }
    }

    fun removeTv(id: String) {
        update { current ->
            val rest = current.tvs.filterNot { it.id == id }
            val nextActive = if (current.activeId == id) rest.firstOrNull()?.id else current.activeId
            current.copy(
                tvs = rest,
                activeId = nextActive,
                shortcutsByTv = current.shortcutsByTv - id
            )
        }
    }

    fun updateTv(id: String, name: String, ip: String, mac: String, clientKey: String? = null) {
        update { current ->
            current.copy(tvs = current.tvs.map { tv ->
                if (tv.id != id) tv else tv.copy(
                    name = name.trim().ifBlank { tv.name },
                    ip = ip.trim().ifBlank { tv.ip },
                    mac = mac.trim(),
                    clientKey = clientKey ?: tv.clientKey
                )
            })
        }
    }

    fun setKeyForIp(ip: String, key: String): Boolean {
        var changed = false
        update { current ->
            val updated = current.tvs.map { tv ->
                if (tv.ip == ip && tv.clientKey != key) {
                    changed = true
                    tv.copy(clientKey = key)
                } else tv
            }
            if (changed) current.copy(tvs = updated) else current
        }
        return changed
    }

    fun setMacsForIp(ip: String, macs: List<String>): Boolean {
        if (macs.isEmpty()) return false
        var changed = false
        update { current ->
            val updated = current.tvs.map { tv ->
                if (tv.ip != ip) tv else {
                    val merged = (tv.mac.split(Regex("[,;\\s]+")) + macs)
                        .filter { it.isNotBlank() }
                        .distinctBy { it.uppercase() }
                    val mac = merged.joinToString(", ")
                    if (mac != tv.mac) {
                        changed = true
                        tv.copy(mac = mac)
                    } else tv
                }
            }
            if (changed) current.copy(tvs = updated) else current
        }
        return changed
    }

    fun setShortcuts(tvId: String, shortcuts: List<Shortcut>) {
        update { current ->
            current.copy(shortcutsByTv = current.shortcutsByTv + (tvId to shortcuts.take(8)))
        }
    }

    fun setLightTheme(light: Boolean) {
        update { it.copy(lightTheme = light) }
    }

    fun setTouchpadDefault(enabled: Boolean) {
        update { it.copy(touchpadDefault = enabled) }
    }

    fun setAlwaysOnTop(enabled: Boolean) {
        update { it.copy(alwaysOnTop = enabled) }
    }

    private fun load(): AppConfig = runCatching {
        if (!Files.isRegularFile(file)) return AppConfig()
        val root = JSONObject(Files.readString(file))
        val tvArray = root.optJSONArray("tvs") ?: JSONArray()
        val tvs = (0 until tvArray.length()).mapNotNull { i ->
            val o = tvArray.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id")
            val ip = o.optString("ip")
            if (id.isEmpty() || ip.isEmpty()) null else TvDevice(
                id = id,
                name = o.optString("name", "LG TV"),
                ip = ip,
                mac = o.optString("mac"),
                clientKey = o.optString("clientKey"),
                udn = o.optString("udn")
            )
        }
        val shortcuts = mutableMapOf<String, List<Shortcut>>()
        root.optJSONObject("shortcutsByTv")?.let { map ->
            map.keys().forEach { tvId ->
                val arr = map.optJSONArray(tvId) ?: return@forEach
                shortcuts[tvId] = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id")
                    val label = o.optString("label")
                    if (id.isNotEmpty() && label.isNotEmpty()) Shortcut(id, label) else null
                }.take(8)
            }
        }
        AppConfig(
            tvs = tvs,
            activeId = root.optString("activeId").takeIf { id -> tvs.any { it.id == id } },
            lightTheme = root.optBoolean("lightTheme", false),
            touchpadDefault = root.optBoolean("touchpadDefault", false),
            alwaysOnTop = root.optBoolean("alwaysOnTop", false),
            shortcutsByTv = shortcuts
        )
    }.getOrElse { AppConfig() }

    private fun persist(value: AppConfig) {
        runCatching {
            file.toAbsolutePath().parent?.let { Files.createDirectories(it) }
            val root = JSONObject()
                .put("version", value.version)
                .put("lightTheme", value.lightTheme)
                .put("touchpadDefault", value.touchpadDefault)
                .put("alwaysOnTop", value.alwaysOnTop)
            value.activeId?.let { root.put("activeId", it) }
            root.put("tvs", JSONArray().apply {
                value.tvs.forEach { tv ->
                    put(JSONObject()
                        .put("id", tv.id)
                        .put("name", tv.name)
                        .put("ip", tv.ip)
                        .put("mac", tv.mac)
                        .put("clientKey", tv.clientKey)
                        .put("udn", tv.udn))
                }
            })
            root.put("shortcutsByTv", JSONObject().apply {
                value.shortcutsByTv.forEach { (tvId, list) ->
                    put(tvId, JSONArray().apply {
                        list.take(8).forEach { s -> put(JSONObject().put("id", s.id).put("label", s.label)) }
                    })
                }
            })
            val tmp = file.resolveSibling(file.fileName.toString() + ".tmp")
            Files.writeString(tmp, root.toString(2))
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    companion object {
        fun defaultConfigFile(): Path {
            val appData = System.getenv("APPDATA")
            return if (!appData.isNullOrBlank()) {
                Paths.get(appData, "KiloMote", "config.json")
            } else {
                Paths.get(System.getProperty("user.home"), ".kilomote", "config.json")
            }
        }

        fun configDirectory(): Path = defaultConfigFile().toAbsolutePath().parent
    }
}
