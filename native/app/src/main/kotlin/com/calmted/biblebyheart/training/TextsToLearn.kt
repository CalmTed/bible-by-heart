package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.text.textToLearn

/**
 * A passage's text as every level asks it and every count of its words reads it: its own, or the
 * translation's stored for its address, as [textToLearn] leaves it. Disk work.
 */
internal fun textsToLearn(parts: Storage.Parts): (Passage) -> String = { passage ->
    textToLearn(passage.text.ifEmpty { passage.translationId?.let { parts.passageTexts.get(it, passage.address) }.orEmpty() })
}
