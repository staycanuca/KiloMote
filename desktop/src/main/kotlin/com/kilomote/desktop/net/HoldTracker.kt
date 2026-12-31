package com.kilomote.desktop.net

class HoldTracker {
    @Volatile private var heldKey: String? = null

    fun begin(key: String) { heldKey = key }
    fun isHeld(key: String): Boolean = heldKey == key
    fun end(key: String) { if (heldKey == key) heldKey = null }
    fun clear() { heldKey = null }
}
