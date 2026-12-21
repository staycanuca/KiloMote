package com.kilomote.tv.data

import android.content.Context

/**
 * Single source of truth for webOS SSAP pairing keys, shared by the remote
 * (KiloMote's WebOsClient, prefs "webos") and the caster (LgWebOsSsapClient,
 * prefs "lg_ssap_keys"). Both clients register with the same permission list,
 * so a key granted to one is accepted for the other and the TV prompts only once.
 */
object SharedPairing {

    /** Union of the permissions both original apps requested. */
    val PERMISSIONS: List<String> = listOf(
        "APP_TO_APP", "CLOSE", "CONTROL_AUDIO", "CONTROL_DISPLAY",
        "CONTROL_INPUT_JOYSTICK", "CONTROL_INPUT_MEDIA_PLAYBACK",
        "CONTROL_INPUT_MEDIA_RECORDING", "CONTROL_INPUT_TEXT",
        "CONTROL_INPUT_TV", "CONTROL_MOUSE_AND_KEYBOARD",
        "CONTROL_POWER", "CONTROL_TV_SCREEN", "LAUNCH", "LAUNCH_WEBAPP",
        "READ_APP_STATUS", "READ_COUNTRY_INFO", "READ_CURRENT_CHANNEL",
        "READ_INPUT_DEVICE_LIST", "READ_INSTALLED_APPS", "READ_LGE_SDX",
        "READ_LGE_TV_INPUT_EVENTS", "READ_NETWORK_STATE", "READ_NOTIFICATIONS",
        "READ_POWER_STATE", "READ_RUNNING_APPS", "READ_SETTINGS",
        "READ_TV_CHANNEL_LIST", "READ_TV_CURRENT_TIME", "READ_UPDATE_INFO",
        "SEARCH", "TEST_OPEN", "TEST_PROTECTED",
        "WRITE_NOTIFICATION_TOAST", "WRITE_SETTINGS"
    )

    private fun castPrefs(c: Context) = c.applicationContext.getSharedPreferences("lg_ssap_keys", Context.MODE_PRIVATE)
    private fun remotePrefs(c: Context) = c.applicationContext.getSharedPreferences("webos", Context.MODE_PRIVATE)

    @Synchronized
    fun keyFor(context: Context, ip: String): String? {
        if (ip.isBlank()) return null
        castPrefs(context).getString("key_$ip", null)?.takeIf { it.isNotBlank() }?.let { return it }
        val rp = remotePrefs(context)
        if (rp.getString("tv_ip", "") == ip) {
            rp.getString("client_key", null)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return TvStore.list(rp).firstOrNull { it.ip == ip && it.clientKey.isNotBlank() }?.clientKey
    }

    @Synchronized
    fun saveKey(context: Context, ip: String, key: String) {
        if (ip.isBlank() || key.isBlank()) return
        castPrefs(context).edit().putString("key_$ip", key).apply()
        val rp = remotePrefs(context)
        if (rp.getString("tv_ip", "") == ip) rp.edit().putString("client_key", key).apply()
        TvStore.setKeyForIp(rp, ip, key)
    }

    /** Called when the TV rejected a key: drop it everywhere so the next connect re-prompts. */
    @Synchronized
    fun forget(context: Context, ip: String) {
        if (ip.isBlank()) return
        castPrefs(context).edit().remove("key_$ip").apply()
        val rp = remotePrefs(context)
        if (rp.getString("tv_ip", "") == ip) rp.edit().remove("client_key").apply()
        TvStore.setKeyForIp(rp, ip, "")
    }
}
