package com.nocturne.music.core.playback

/**
 * Bounded, thread-safe record of queue entry ids the listener explicitly chose to start
 * (tap, Play/Shuffle, Next/Previous, queue pick, widget, or Add to Queue).
 *
 * Entries are consumed exactly once when that queue item becomes the active track. Automatic
 * transitions (queue auto-advance, radio tail, automix/crossfade continuation) are never marked,
 * so they resolve to `false` and are kept out of Home's manually-played Recently Played row.
 */
internal class ManualPlayTracker(private val capacity: Int = 64) {
    private val entryIds = LinkedHashSet<String>()

    @Synchronized
    fun mark(entryId: String?) {
        val id = entryId?.trim().orEmpty()
        if (id.isEmpty()) return
        while (entryIds.size >= capacity.coerceAtLeast(1)) {
            val oldest = entryIds.firstOrNull() ?: break
            entryIds.remove(oldest)
        }
        // Re-marking moves nothing; the id is simply kept pending until consumed.
        entryIds.add(id)
    }

    @Synchronized
    fun consume(entryId: String?): Boolean {
        val id = entryId?.trim().orEmpty()
        if (id.isEmpty()) return false
        return entryIds.remove(id)
    }

    @Synchronized
    fun clear() {
        entryIds.clear()
    }
}
