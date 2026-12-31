package com.kilomote.desktop.net

import org.json.JSONObject

fun frameErrorText(frame: JSONObject): String? =
    frame.optJSONObject("payload")?.optString("errorText")?.takeIf { it.isNotEmpty() }
        ?: frame.optString("error").takeIf { it.isNotEmpty() }

fun isPermissionError(message: String) =
    message.trimStart().startsWith("401") || message.contains("insufficient permission", ignoreCase = true)

fun responseFailed(frame: JSONObject): Boolean {
    val payload = frame.optJSONObject("payload")
    if (payload?.has("returnValue") == true) return !payload.optBoolean("returnValue", true)
    return frame.optString("error").isNotEmpty()
}

enum class KeyboardFocus { UNKNOWN, FIELD, NO_FIELD }

fun keyboardFocusOf(frame: JSONObject): KeyboardFocus {
    if (frame.optString("type") == "error") return KeyboardFocus.UNKNOWN
    val payload = frame.optJSONObject("payload") ?: return KeyboardFocus.UNKNOWN
    if (!payload.optBoolean("returnValue", true)) return KeyboardFocus.UNKNOWN
    val widget = payload.optJSONObject("currentWidget") ?: return KeyboardFocus.UNKNOWN
    if (!widget.has("focus")) return KeyboardFocus.UNKNOWN
    return if (widget.optBoolean("focus")) KeyboardFocus.FIELD else KeyboardFocus.NO_FIELD
}

fun keyboardTextLengthOf(frame: JSONObject): Int? {
    if (frame.optString("type") == "error") return null
    val widget = frame.optJSONObject("payload")?.optJSONObject("currentWidget") ?: return null
    return if (widget.has("surroundingTextLength")) widget.optInt("surroundingTextLength") else null
}

internal fun selectableModes(payload: JSONObject?): List<Pair<String, String>> {
    val values = payload?.optJSONObject("values") ?: return emptyList()
    val entries = values.optJSONArray("arrayExt") ?: values.optJSONArray("array") ?: return emptyList()
    val choices = linkedMapOf<String, String>()
    for (i in 0 until entries.length()) {
        val entry = entries.opt(i)
        val detail = entry as? JSONObject
        if (detail != null && (!detail.optBoolean("active", true) || !detail.optBoolean("visible", true))) continue
        val id = (entry as? String ?: detail?.opt("value") as? String)?.takeIf { it.isNotBlank() } ?: continue
        choices[id] = (detail?.opt("displayName") as? String)?.takeIf { it.isNotBlank() } ?: id
    }
    return choices.toList()
}
