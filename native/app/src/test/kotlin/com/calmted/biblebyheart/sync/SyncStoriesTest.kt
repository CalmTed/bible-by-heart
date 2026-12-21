package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TagNames
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Random stories of two or three phones of one account: changes made apart, clocks that are off
 * by hours, answers lost on the way, a phone restored from its backup, the server put back from
 * its backup. However the story goes, once every phone has synced they all end alike and alike
 * with the account, no test is lost or counted twice, and nothing points to what is not there.
 */
class SyncStoriesTest {
    @Test
    fun everyStoryEndsAlikeOnEveryPhone() {
        repeat(500) { seed -> story(seed) }
    }

    private fun story(seed: Int) {
        val random = Random(seed)
        val server = FakeSyncServer(pageSize = 1 + random.nextInt(4))
        val clock = Clock()
        val phones = List(2 + random.nextInt(2)) { Phone(it, random.nextLong(-3_600_000L, 3_600_000L), clock, random) }
        var serverBackup: (() -> Unit)? = null
        repeat(60) {
            clock.now += random.nextLong(1, 600_000)
            val phone = phones[random.nextInt(phones.size)]
            when (random.nextInt(20)) {
                in 0..9 -> phone.change()
                in 10..14 -> phone.sync(server, loseAnAnswer = random.nextInt(4) == 0)
                15 -> phone.backup()
                16 -> phone.restore()
                17 -> serverBackup = server.backup()
                18 -> serverBackup?.invoke()
                else -> phones.forEach { it.sync(server, loseAnAnswer = false) }
            }
        }
        val tests = phones.flatMap { it.tests.keys } + server.records(SyncLog.HISTORY).keys.map { it.id }
        repeat(2) { phones.forEach { it.sync(server, loseAnAnswer = false) } }

        val account = server.records(SyncLog.RECORDS)
        phones.forEach { phone ->
            val what = "seed $seed, phone ${phone.number}"
            val mine = phone.records()
            val differ = (account.keys + mine.keys).filter { key ->
                val theirs = account[key]
                val own = mine[key]
                theirs == null || own == null || !theirs.sameContent(own)
            }
            assertTrue("$what: ${differ.map { "\n  account ${account[it]?.json}\n  phone   ${mine[it]?.json}" }}", differ.isEmpty())
            assertEquals(what, tests.toSet(), phone.tests.keys)
            assertNothingPointsAway(what, account, phone.tests.values)
            assertNoTwins(what, account)
        }
        assertEquals("seed $seed", tests.toSet(), server.records(SyncLog.HISTORY).keys.map { it.id }.toSet())
    }

    private fun assertNothingPointsAway(what: String, records: Map<SyncKey, SyncRecord>, tests: Collection<HistoryEntry>) {
        fun points(part: SyncPart, id: String) {
            val record = records[SyncKey(part, id)]
            assertTrue("$what: $part $id is not there", record != null && record.into == null)
        }
        records.values.filter { !it.gone }.forEach { record ->
            when (record.part) {
                SyncPart.PASSAGES -> record.ids("tagIds").orEmpty().forEach { points(SyncPart.TAGS, it) }
                SyncPart.TRAIN_MODES -> (record.ids("includeTagIds").orEmpty() + record.ids("excludeTagIds").orEmpty()).forEach { points(SyncPart.TAGS, it) }
                SyncPart.SETTINGS -> (record.json["value"] as? JsonString)?.value?.let { id ->
                    if (record.id == "swipe-tag-id") points(SyncPart.TAGS, id)
                    if (record.id == "active-train-mode-id") points(SyncPart.TRAIN_MODES, id)
                }
                else -> Unit
            }
        }
        tests.forEach { test -> points(SyncPart.PASSAGES, SyncTwins.home(SyncKey(SyncPart.PASSAGES, test.passageId), records)) }
    }

    private fun assertNoTwins(what: String, records: Map<SyncKey, SyncRecord>) {
        val live = records.values.filter { !it.gone }
        val tags = live.filter { it.part == SyncPart.TAGS }.map { TagNames.matchKey(SyncForm.tag(it).name) }
        assertEquals("$what: tags of one name", tags.distinct(), tags)
        val passages = live.filter { it.part == SyncPart.PASSAGES }.map { SyncForm.passage(it, null) }.map { Triple(it.translationId, it.address, it.text) }
        assertEquals("$what: passages of one text", passages.distinct(), passages)
        assertTrue("$what: built-in modes", live.count { it.part == SyncPart.TRAIN_MODES && SyncForm.trainMode(it).builtIn } <= 1)
    }

    private class Clock(var now: Long = 1_800_000_000_000L)

    /** One phone: its own records, kept as the app keeps them, and what it knows of the account. */
    private class Phone(val number: Int, private val clockOff: Long, private val clock: Clock, private val random: Random) {
        val tags = LinkedHashMap<String, Tag>()
        val passages = LinkedHashMap<String, Passage>()
        val modes = LinkedHashMap<String, TrainMode>()
        val settings = LinkedHashMap<String, Pair<JsonValue, Long>>()
        val tests = LinkedHashMap<String, HistoryEntry>()
        private var copies = SyncLog.entries.associateWith { SyncCopies(it) }
        private var backup: Phone? = null
        private var ids = 0

        init {
            val builtIn = TrainMode(newId(), now(), name = "Default", builtIn = true)
            modes[builtIn.id] = builtIn
        }

        private fun now() = clock.now + clockOff

        private fun newId() = "p$number-${ids++}-${random.nextInt(1000)}"

        private fun live(map: Map<String, Passage>) = map.values.filter { !it.deleted }

        fun change() {
            val passage = live(passages).randomOrNull(random)
            val liveTags = tags.values.filter { !it.deleted }
            when (random.nextInt(9)) {
                0 -> Tag(newId(), now(), name = NAMES.random(random)).let { tags[it.id] = it }
                1 -> liveTags.randomOrNull(random)?.let { tags[it.id] = it.copy(name = NAMES.random(random), updatedAt = now()) }
                2 -> Passage(
                    id = newId(), updatedAt = now(), createdAt = now(), translationId = "kjv",
                    address = ADDRESSES.random(random), text = TEXTS.random(random),
                    tagIds = liveTags.filter { random.nextBoolean() }.map { it.id },
                ).let { passages[it.id] = it }
                3 -> passage?.let { passages[it.id] = it.copy(text = TEXTS.random(random), updatedAt = now()) }
                4 -> passage?.let { p ->
                    val tag = liveTags.randomOrNull(random) ?: return@let
                    val tagIds = if (tag.id in p.tagIds) p.tagIds - tag.id else p.tagIds + tag.id
                    passages[p.id] = p.copy(tagIds = tagIds, updatedAt = now())
                }
                5, 6 -> passage?.let { train(it) }
                7 -> passage?.let { passages[it.id] = it.copy(deleted = true, updatedAt = now()) }
                else -> when (random.nextInt(3)) {
                    0 -> setting("swipe-tag-id", liveTags.randomOrNull(random)?.id?.let(::JsonString) ?: JsonNull)
                    1 -> setting("appearance", JsonString(listOf("light", "dark", "system").random(random)))
                    else -> modes.values.filter { !it.deleted }.randomOrNull(random)?.let { mode ->
                        modes[mode.id] = mode.copy(includeTagIds = liveTags.filter { random.nextInt(3) == 0 }.map { it.id }, updatedAt = now())
                        setting("active-train-mode-id", JsonString(mode.id))
                    }
                }
            }
        }

        private fun train(passage: Passage) {
            val test = HistoryEntry(
                id = newId(), createdAt = now(), sessionId = "s", passageId = passage.id, level = TestLevel.L10,
                tries = listOf(TestTry(now() - 1000, now())), question = TestQuestion(), errorCount = random.nextInt(2),
            )
            tests[test.id] = test
            val level = PassageLevel.of(minOf(5, passage.level.number + 1)) ?: passage.level
            passages[passage.id] = passage.copy(
                level = level, maxLevel = maxOf(level, passage.maxLevel), updatedAt = now(),
                levelReachedAt = passage.levelReachedAt + (level to now()),
            )
        }

        private fun setting(code: String, value: JsonValue) {
            settings[code] = value to now()
        }

        fun backup() {
            backup = Phone(number, clockOff, clock, random).also { saved ->
                saved.modes.clear()
                saved.restoreFrom(this)
            }
        }

        /** The backup's records and tests come back; the copies of the account never do. */
        fun restore() {
            val saved = backup ?: return
            restoreFrom(saved)
            copies = SyncLog.entries.associateWith { SyncCopies(it, start = SyncStart.RESTORED_BACKUP) }
        }

        private fun restoreFrom(other: Phone) {
            tags.clear(); tags.putAll(other.tags)
            passages.clear(); passages.putAll(other.passages)
            modes.clear(); modes.putAll(other.modes)
            settings.clear(); settings.putAll(other.settings)
            tests.clear(); tests.putAll(other.tests)
        }

        fun records(): Map<SyncKey, SyncRecord> {
            val copy = copies.getValue(SyncLog.RECORDS).copies
            fun kept(part: SyncPart, id: String) = copy[SyncKey(part, id)]?.record
            return (
                tags.values.map { SyncForm.tag(it, kept(SyncPart.TAGS, it.id)) } +
                    passages.values.map { SyncForm.passage(it, kept(SyncPart.PASSAGES, it.id)) } +
                    modes.values.map { SyncForm.trainMode(it, kept(SyncPart.TRAIN_MODES, it.id)) } +
                    settings.mapNotNull { (code, value) -> SyncForm.setting(code, value.first, value.second, kept(SyncPart.SETTINGS, code)) }
                ).associateBy { it.key }
        }

        private fun local(log: SyncLog): Collection<SyncRecord> =
            if (log == SyncLog.RECORDS) records().values else tests.values.map(SyncForm::test)

        private fun write(records: List<SyncRecord>) = records.forEach { record ->
            when (record.part) {
                SyncPart.TAGS -> tags[record.id] = SyncForm.tag(record)
                SyncPart.PASSAGES -> passages[record.id] = SyncForm.passage(record, passages[record.id])
                SyncPart.TRAIN_MODES -> modes[record.id] = SyncForm.trainMode(record)
                SyncPart.SETTINGS -> SyncForm.settingValue(record)?.let { settings[record.id] = it to record.updatedAt }
                SyncPart.HISTORY -> tests[record.id] = SyncForm.test(record)
            }
        }

        fun sync(server: FakeSyncServer, loseAnAnswer: Boolean) {
            for (log in SyncLog.entries) if (!syncLog(server, log, loseAnAnswer)) return
        }

        /** One log until nothing is left to send; false when an answer was lost on the way. */
        private fun syncLog(server: FakeSyncServer, log: SyncLog, loseAnAnswer: Boolean): Boolean {
            var known = copies.getValue(log)
            repeat(50) {
                val changes = known.toSend(local(log)).take(4).map { SyncChange("m${random.nextLong()}", it) }
                val answer = server.exchange(known.ask(changes))
                if (loseAnAnswer && random.nextInt(3) == 0) return false
                when (answer) {
                    is SyncAnswer.Taken -> {
                        known = known.taken(changes, answer.upTo)
                        if (known.toSend(local(log)).isEmpty()) {
                            copies = copies + (log to known)
                            return true
                        }
                    }
                    SyncAnswer.StartOver -> known = known.startOver()
                    is SyncAnswer.Newer -> {
                        val pages = mutableListOf(answer)
                        while (pages.last().left > 0) {
                            when (val next = server.exchange(known.askPage(pages.last().upTo))) {
                                is SyncAnswer.Newer -> pages += next
                                else -> break
                            }
                        }
                        val joined = known.joined(pages, local(log), now())
                        if (joined == null) {
                            known = known.startOver()
                        } else {
                            write(joined.written)
                            known = joined.copies
                        }
                    }
                }
                copies = copies + (log to known)
            }
            throw AssertionError("phone $number: the $log log never settled")
        }
    }

    private companion object {
        val NAMES = listOf("Church", "church", "Home", "Selected", "Обрані")
        val ADDRESSES = listOf(Address(43, 3, 16), Address(43, 3, 17), Address(19, 23, 1, 23, 6))
        val TEXTS = listOf("For God so loved the world", "The Lord is my shepherd")
    }
}
