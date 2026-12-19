package com.calmted.biblebyheart.backup

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.ui.AppLanguage
import org.junit.Assert.assertEquals

/**
 * The records of the backups the two apps make for each other: `fixtures/backup-android.db`,
 * written here, and `fixtures/backup-ios.db`, written by the iPhone app's tests from its twin of
 * this sample. A backup of either restores on the other and holds exactly these records.
 */
object BackupSample {
    /** The backup this app writes for the iPhone app's tests. */
    const val ANDROID_FILE = "backup-android.db"

    /** The backup the iPhone app's tests write for this app. */
    const val IOS_FILE = "backup-ios.db"

    /** The clock of the stores the sample is written with: every record is stored at it. */
    const val NOW = 1_700_000_000_000L

    private val tag = Tag(id = "t1", updatedAt = NOW, name = "Віра")

    private val john = Passage(
        id = "p1",
        updatedAt = NOW,
        createdAt = NOW - 86_400_000L,
        translationId = "ukr-turk",
        address = Address(42, 3, 16),
        text = "Бо так Бог полюбив світ, що й Сина Свого Єдинородного віддав",
        tagIds = listOf("t1"),
        level = PassageLevel.TWO,
        maxLevel = PassageLevel.THREE,
        levelUpAvailable = true,
        levelReachedAt = mapOf(PassageLevel.ONE to NOW - 86_400_000L, PassageLevel.TWO to NOW - 3_600_000L),
        repeatEveryDays = 7,
        repeatReminderOn = true,
    )

    private val psalm = Passage(
        id = "p2",
        updatedAt = NOW,
        createdAt = NOW - 7_200_000L,
        translationId = null,
        address = Address(18, 23, 1, 23, 2),
        text = "Господь - мій Пастир, я ні в чому не матиму нестачі. Він на пасовиськах зелених мене оселив",
        collapsed = true,
    )

    private val removed = Passage(
        id = "p3",
        updatedAt = NOW,
        createdAt = NOW - 3_600_000L,
        translationId = "kjv",
        address = Address(44, 8, 28),
        text = "And we know that all things work together for good to them that love God",
    )

    private val mode = TrainMode(
        id = "m1",
        updatedAt = NOW,
        name = "Ранок",
        sessionLength = 5,
        translationId = "ukr-turk",
        includeTagIds = listOf("t1"),
        testAsLevel = PassageLevel.THREE,
        order = PassageOrder.LEVEL,
    )

    private val settings = Settings(
        language = AppLanguage.UKRAINIAN,
        haptics = false,
        autoLevelUp = false,
        levelTarget = LevelTarget.WORDS,
        swipeTagId = "t1",
        activeTrainModeId = "m1",
    )

    private val history = listOf(
        HistoryEntry(
            id = "h1",
            createdAt = NOW - 600_000L,
            sessionId = "s1",
            passageId = "p1",
            level = TestLevel.L30,
            tries = listOf(TestTry(NOW - 660_000L, NOW - 630_000L), TestTry(NOW - 630_000L, NOW - 600_000L)),
            question = TestQuestion(missingWords = listOf(1, 4), sentences = 0..0),
            errorCount = 1,
            errorKinds = listOf(TestErrorKind.WRONG_WORD),
            wrongWords = listOf(WrongWord(4, "світу")),
        ),
        HistoryEntry(
            id = "h2",
            createdAt = NOW - 500_000L,
            sessionId = "s1",
            passageId = "p2",
            level = TestLevel.L10,
            tries = listOf(TestTry(NOW - 520_000L, NOW - 500_000L)),
            question = TestQuestion(
                addressOptions = listOf(Address(18, 23, 1, 23, 2), Address(18, 1, 1)),
                showsAddress = false,
            ),
            errorCount = 1,
            errorKinds = listOf(TestErrorKind.WRONG_ADDRESS_FOR_TEXT),
            wrongAddresses = listOf(Address(18, 1, 1)),
        ),
        HistoryEntry(
            id = "h3",
            createdAt = NOW - 400_000L,
            sessionId = "s2",
            passageId = "p3",
            level = TestLevel.L50,
            tries = listOf(TestTry(NOW - 460_000L, NOW - 400_000L)),
            question = TestQuestion(),
            errorCount = 0,
        ),
    )

    /** Writes the sample into [parts], whose clock must stand at [NOW]. */
    fun write(parts: Storage.Parts) = parts.inTransaction {
        parts.tags.save(tag)
        listOf(john, psalm, removed).forEach { parts.passages.save(it) }
        parts.passages.delete(removed.id)
        parts.trainModes.save(mode)
        parts.settings.save(settings)
        history.forEach { parts.history.append(it) }
    }

    /** Asserts [parts] hold the sample's records, each as written. */
    fun assertHeldBy(parts: Storage.Parts) {
        assertEquals(listOf(tag), parts.tags.allWithDeleted())
        // A deletion stores the record again a millisecond after the clock's time.
        assertEquals(listOf(john, psalm, removed.copy(deleted = true, updatedAt = NOW + 1)), parts.passages.allWithDeleted())
        assertEquals(mode, parts.trainModes.get(mode.id))
        assertEquals(settings, parts.settings.read())
        assertEquals(history, parts.history.all())
    }
}
