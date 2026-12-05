package com.calmted.biblebyheart.data

/**
 * What the passage list hides: a passage is hidden when any one of these matches it. Archived
 * passages are hidden until the person shows them.
 */
data class PassageFilter(
    val hiddenLevels: Set<PassageLevel> = emptySet(),
    val hiddenMaxLevels: Set<PassageLevel> = emptySet(),
    /** Passages carrying any of these tags are hidden. The archive tag is [hideArchived] instead, whatever its id. */
    val hiddenTagIds: Set<String> = emptySet(),
    val hideArchived: Boolean = true,
    /** Passages carrying no tag at all are hidden. */
    val hideUntagged: Boolean = false,
    val hiddenTranslationIds: Set<String> = emptySet(),
)
