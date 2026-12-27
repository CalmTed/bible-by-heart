package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/** The joins and twins of the sync design, as the tests here and the shared fixture both play them. */
internal object SyncCases {
    val johnPassage = Passage(
        id = "p-john", updatedAt = 100, createdAt = 50, translationId = "kjv", address = Address(43, 3, 16),
        text = "For God so loved the world", tagIds = listOf("t-church"), level = PassageLevel.TWO,
        maxLevel = PassageLevel.TWO, levelReachedAt = mapOf(PassageLevel.TWO to 90L),
    )
    val john = passage(johnPassage)

    fun passage(passage: Passage) = SyncForm.passage(passage, null)

    fun tag(id: String, name: String, updatedAt: Long = 100) = SyncForm.tag(Tag(id, updatedAt, name = name), null)

    fun mode(id: String, updatedAt: Long = 100, builtIn: Boolean = true) =
        SyncForm.trainMode(TrainMode(id, updatedAt, name = "Default", builtIn = builtIn), null)

    fun setting(code: String, value: JsonValue, updatedAt: Long = 100) = SyncForm.setting(code, value, updatedAt, null)
        ?: throw IllegalArgumentException("$code stays on the phone")

    data class Join(val name: String, val start: SyncStart, val base: SyncRecord?, val mine: SyncRecord, val theirs: SyncRecord) {
        val joined: SyncRecord get() = SyncJoin.join(base, mine, theirs, start)
    }

    data class Twins(val name: String, val records: List<SyncRecord>, val synced: Set<SyncKey>, val now: Long) {
        val changed: List<SyncRecord> get() = SyncTwins.join(records, synced, now)
    }

    private fun johnWith(updatedAt: Long, change: (Passage) -> Passage) = passage(change(johnPassage).copy(updatedAt = updatedAt))

    val joins = listOf(
        Join(
            "both trained: the later level stays", SyncStart.AGAIN, john,
            johnWith(200) { it.copy(level = PassageLevel.THREE, maxLevel = PassageLevel.THREE) },
            johnWith(300) { it.copy(level = PassageLevel.FOUR, maxLevel = PassageLevel.FOUR) },
        ),
        Join(
            "one mended the text, the other raised the level: both stay", SyncStart.AGAIN, john,
            johnWith(300) { it.copy(text = "For God so loved the world,") },
            johnWith(200) { it.copy(level = PassageLevel.THREE, maxLevel = PassageLevel.THREE) },
        ),
        Join(
            "both changed the text: the later one", SyncStart.AGAIN, john,
            johnWith(200) { it.copy(text = "mine") },
            johnWith(300) { it.copy(text = "theirs") },
        ),
        Join(
            "one deleted it, the other trained it: deleted, without its text", SyncStart.AGAIN, john,
            johnWith(200) { it.copy(level = PassageLevel.THREE, maxLevel = PassageLevel.THREE) },
            johnWith(300) { it.copy(deleted = true) },
        ),
        Join(
            "a tag put on by each side: both tags", SyncStart.AGAIN, john,
            johnWith(200) { it.copy(tagIds = it.tagIds + "t-home") },
            johnWith(300) { it.copy(tagIds = listOf("t-family")) },
        ),
        Join(
            "the same time on both: the account's", SyncStart.AGAIN, john,
            johnWith(200) { it.copy(text = "mine") },
            johnWith(200) { it.copy(text = "theirs") },
        ),
        Join(
            "a member a newer app added stays", SyncStart.AGAIN, john.with("note", JsonString("old")),
            john.with("note", JsonString("old")).with("words", johnWith(200) { it.copy(text = "mine") }.json["words"]).withUpdatedAt(200),
            john.with("note", JsonString("new")).withUpdatedAt(150),
        ),
        Join(
            "deleted on one, joined into its twin on the other: where it went stays", SyncStart.AGAIN, john,
            johnWith(300) { it.copy(deleted = true) },
            johnWith(200) { it.copy(deleted = true, joinedInto = "p-again") },
        ),
        Join(
            "a setting at the first sync: the account's", SyncStart.FIRST_SYNC, null,
            setting("appearance", JsonString("dark"), 300), setting("appearance", JsonString("light"), 200),
        ),
        Join(
            "a setting after a restored backup: the phone's", SyncStart.RESTORED_BACKUP, null,
            setting("appearance", JsonString("dark"), 200), setting("appearance", JsonString("light"), 300),
        ),
        Join(
            "a setting with no copy otherwise: the later", SyncStart.AGAIN, null,
            setting("appearance", JsonString("dark"), 300), setting("appearance", JsonString("light"), 200),
        ),
        Join(
            "a passage at the first sync: the later", SyncStart.FIRST_SYNC, null,
            johnWith(300) { it.copy(text = "mine") }, johnWith(200) { it.copy(text = "theirs") },
        ),
    )

    private val johnAgain = passage(
        johnPassage.copy(
            id = "p-again", updatedAt = 120, createdAt = 40, tagIds = listOf("t-home"), level = PassageLevel.FOUR,
            maxLevel = PassageLevel.FOUR, levelUpAvailable = false, levelReachedAt = mapOf(PassageLevel.TWO to 95L, PassageLevel.FOUR to 110L),
        ),
    )

    val twins = listOf(
        Twins(
            "both added John 3:16 with the same text: one passage, the tags of both, the higher level",
            listOf(john, johnAgain), setOf(john.key), 500,
        ),
        Twins("of two the account has, the smaller id stays", listOf(johnAgain, john), setOf(john.key, johnAgain.key), 500),
        Twins(
            "both made the tag Church: one tag, the passages and the swipe tag point to it",
            listOf(
                tag("t-b", "church"), tag("t-a", "Church"),
                passage(johnPassage.copy(tagIds = listOf("t-b"))),
                setting("swipe-tag-id", JsonString("t-b")),
                SyncForm.trainMode(TrainMode("m-1", 100, name = "Mine", includeTagIds = listOf("t-b", "t-a")), null),
            ),
            setOf(SyncKey(SyncPart.TAGS, "t-b")), 500,
        ),
        Twins(
            "the built-in tag in two languages is one tag",
            listOf(tag("t-uk", "Обрані"), tag("t-en", "Selected")), setOf(SyncKey(SyncPart.TAGS, "t-uk")), 500,
        ),
        Twins(
            "a new phone's built-in mode never overrides the account's, and the chosen mode follows",
            listOf(mode("m-phone"), mode("m-account"), mode("m-own", builtIn = false), setting("active-train-mode-id", JsonString("m-phone"))),
            setOf(SyncKey(SyncPart.TRAIN_MODES, "m-account")), 500,
        ),
        Twins(
            "a loop of joins: the smaller id comes back whole",
            listOf(
                john.with(SyncRecord.GONE, gone("p-again")),
                johnAgain.with(SyncRecord.GONE, gone("p-john")),
            ),
            setOf(john.key, johnAgain.key), 500,
        ),
        Twins(
            "an archived passage and the same one added again are no twins",
            listOf(tag("t-archive", Tag.ARCHIVED_NAME), passage(johnPassage.copy(tagIds = listOf("t-archive"))), johnAgain),
            setOf(john.key), 500,
        ),
        Twins(
            "deleted passages and other texts are no twins",
            listOf(john, johnAgain.with(SyncRecord.GONE, gone(null)), passage(johnPassage.copy(id = "p-other", text = "Other"))),
            setOf(john.key), 500,
        ),
    )

    private fun gone(into: String?): JsonValue = SyncForm.passage(
        johnPassage.copy(deleted = true, joinedInto = into), null,
    ).json[SyncRecord.GONE] ?: JsonNull
}
