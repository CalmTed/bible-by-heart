package com.calmted.biblebyheart.data

/**
 * A saved way to train: which passages a session takes, how many, in what order and at what
 * level. A deleted mode stays as a tombstone so the deletion reaches the other devices.
 */
data class TrainMode(
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
    /** The record this one was joined into, when a sync found the two were one; its tests count there. */
    val joinedInto: String? = null,
    val name: String,
    /** The mode the app ships with, which can be changed but not deleted. */
    val builtIn: Boolean = false,
    val enabled: Boolean = true,
    /** Tests in a session; null for every passage the mode takes. */
    val sessionLength: Int? = DEFAULT_SESSION_LENGTH,
    /** Only passages in this translation; null for any translation. */
    val translationId: String? = null,
    /** A passage is taken only with every one of these tags. */
    val includeTagIds: List<String> = emptyList(),
    /** A passage with any of these tags is left out. */
    val excludeTagIds: List<String> = emptyList(),
    /** Every passage is tested at this level; null for each passage's own level. */
    val testAsLevel: PassageLevel? = null,
    val order: PassageOrder = PassageOrder.OLDEST_TRAINED,
) {
    companion object {
        const val DEFAULT_SESSION_LENGTH = 10
    }
}

/** How passages are ordered in the list and in a session. [code] is what is stored. */
enum class PassageOrder(val code: String) {
    ADDRESS("address"),
    RECENTLY_CREATED("recently-created"),
    OLDEST_TRAINED("oldest-trained"),
    LEVEL("level"),
    MAX_LEVEL("max-level");

    companion object {
        fun of(code: String): PassageOrder? = entries.firstOrNull { it.code == code }
    }
}
