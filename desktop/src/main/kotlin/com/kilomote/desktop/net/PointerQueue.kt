package com.kilomote.desktop.net

class PointerQueue {
    enum class Kind { KEY, CLICK, SCROLL }
    data class Entry(val frame: String, val kind: Kind, val name: String? = null, val dx: Int = 0, val dy: Int = 0)

    private val queue = ArrayList<Entry>()

    fun enqueue(entry: Entry): Boolean {
        if (queue.size >= MAX_QUEUED) return false
        queue.add(entry)
        return true
    }

    fun drain(): List<Entry> {
        if (queue.isEmpty()) return emptyList()
        val list = queue.toList()
        queue.clear()
        return list
    }

    fun clear() = queue.clear()
    val size: Int get() = queue.size

    companion object {
        const val MAX_QUEUED = 32
    }
}
