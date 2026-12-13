package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/**
 * The built-in tag «Selected», made once on the device's first start, and the list's swipe tag
 * from then on, unless a swipe tag was already set (a person's own choice or a moved one).
 */
object SelectedTag {
    /**
     * Makes the tag named [name] unless this device already made it, and sets it as the swipe tag
     * where none is set; returns whether it was made now. Disk work: run it through [Storage].
     */
    fun ensure(parts: Storage.Parts, name: String, now: Long, newId: () -> String = RecordId::random): Boolean =
        parts.inTransaction {
            if (parts.device.selectedTagMadeAt() != null) return@inTransaction false
            val tag = parts.tags.save(Tag(newId(), 0, name = name))
            SettingsPage.change(parts) { if (it.swipeTagId == null) it.copy(swipeTagId = tag.id) else it }
            parts.device.setSelectedTagMadeAt(now)
            true
        }
}
