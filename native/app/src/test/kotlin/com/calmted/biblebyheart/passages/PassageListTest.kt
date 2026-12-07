package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.LevelRange
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PassageListTest {
    private val john316 = Address(42, 3, 16)
    private val genesis11 = Address(0, 1, 1)
    private val psalm23 = Address(18, 23, 1, 23, 6)

    private fun passage(
        id: String,
        address: Address,
        translationId: String? = ShippedTranslations.KJV,
        text: String = "text of $id",
        tagIds: List<String> = emptyList(),
        collapsed: Boolean = false,
        level: PassageLevel = PassageLevel.ONE,
        maxLevel: PassageLevel = level,
        createdAt: Long = 1L,
    ) = Passage(
        id = id, updatedAt = 1L, createdAt = createdAt, translationId = translationId, address = address,
        text = text, tagIds = tagIds, collapsed = collapsed, level = level, maxLevel = maxLevel,
    )

    private val gospel = Tag("t1", 1L, name = "Gospel")
    private val comfort = Tag("t2", 1L, name = "Comfort")

    private fun items(
        passages: List<Passage>,
        tags: List<Tag> = listOf(gospel, comfort),
        named: List<NamedTranslation> = emptyList(),
        interfaceLanguage: BookNameLanguage = BookNameLanguage.ENGLISH,
        kept: Map<Pair<String, Address>, String> = emptyMap(),
        trained: Map<String, Long> = emptyMap(),
    ) = PassageList.items(passages, tags, named, interfaceLanguage, { id, address -> kept[id to address] }, trained::get)

    private val romans828 = Address(44, 8, 28)

    /** Four passages that differ in every order, listed in no particular one. */
    private val mixed by lazy {
        items(
            listOf(
                passage("r", romans828, level = PassageLevel.TWO, maxLevel = PassageLevel.FOUR, createdAt = 30),
                passage("g", genesis11, level = PassageLevel.FIVE, createdAt = 10),
                passage("j", john316, level = PassageLevel.THREE, createdAt = 40),
                passage("p", psalm23, level = PassageLevel.ONE, maxLevel = PassageLevel.TWO, createdAt = 20),
            ),
            trained = mapOf("r" to 300L, "g" to 100L, "j" to 200L),
        )
    }

    private fun sortedIds(order: PassageOrder, listed: List<ListedPassage> = mixed) =
        PassageList.sorted(listed.shuffled(java.util.Random(order.ordinal.toLong())), order).map { it.id }

    @Test
    fun passagesAreListedFromTheStartOfTheBibleToItsEnd() {
        val listed = items(listOf(passage("g", genesis11), passage("j", john316), passage("p", psalm23)))
        assertEquals(listOf("g", "p", "j"), listed.map { it.id })
    }

    @Test
    fun theAddressOrderRunsFromGenesisToRevelation() {
        assertEquals(listOf("g", "p", "j", "r"), sortedIds(PassageOrder.ADDRESS))
    }

    @Test
    fun theLevelOrdersPutTheHighestFirst() {
        assertEquals(listOf("g", "j", "r", "p"), sortedIds(PassageOrder.LEVEL))
        assertEquals(listOf("g", "r", "j", "p"), sortedIds(PassageOrder.MAX_LEVEL))
    }

    @Test
    fun theNewestOrderPutsTheLatestAddedFirst() {
        assertEquals(listOf("j", "r", "p", "g"), sortedIds(PassageOrder.RECENTLY_CREATED))
    }

    @Test
    fun theUntrainedOrderPutsNeverTrainedFirstThenTheLongestAgo() {
        assertEquals(listOf("p", "g", "j", "r"), sortedIds(PassageOrder.OLDEST_TRAINED))
    }

    @Test
    fun passagesEqualInTheOrderKeepTheOrderOfTheirAddresses() {
        val listed = items(listOf(passage("g", genesis11), passage("r", romans828), passage("j", john316)))
        PassageOrder.entries.forEach { order ->
            assertEquals(order.code, listOf("g", "j", "r"), sortedIds(order, listed))
        }
    }

    @Test
    fun theListCarriesTheLevelsTheCreationAndTheLastTraining() {
        val r = mixed.single { it.id == "r" }
        assertEquals(PassageLevel.TWO, r.level)
        assertEquals(PassageLevel.FOUR, r.maxLevel)
        assertEquals(30L, r.createdAt)
        assertEquals(300L, r.trainedAt)
        assertEquals(null, mixed.single { it.id == "p" }.trainedAt)
    }

    @Test
    fun theBookIsNamedInTheLanguageOfThePassagesTranslation() {
        val listed = items(
            listOf(
                passage("uk", john316, ShippedTranslations.TURKONIAK),
                passage("en", john316, ShippedTranslations.KJV),
                passage("own", john316, "named", text = "typed"),
                passage("none", john316, null, text = "typed"),
            ),
            named = listOf(NamedTranslation("named", 1L, name = "Mine", bookNames = BookNameLanguage.RUSSIAN)),
            interfaceLanguage = BookNameLanguage.UKRAINIAN,
        ).associate { it.id to it.title }
        assertEquals(john316.format(BookNameLanguage.UKRAINIAN), listOf(listed["uk"], listed["none"]).distinct().single())
        assertEquals(john316.format(BookNameLanguage.ENGLISH), listed["en"])
        assertEquals(john316.format(BookNameLanguage.RUSSIAN), listed["own"])
    }

    @Test
    fun aPassageWithoutTextOfItsOwnShowsTheTextKeptForItsAddress() {
        val listed = items(
            listOf(passage("esv", john316, TranslationText.ESV, text = ""), passage("bare", genesis11, text = "")),
            kept = mapOf((TranslationText.ESV to john316) to "For God so loved the world"),
        ).associate { it.id to it.text }
        assertEquals("For God so loved the world", listed["esv"])
        assertEquals("", listed["bare"])
    }

    @Test
    fun tagsAreNamedAndOnesNoLongerKnownAreLeftOut() {
        val listed = items(listOf(passage("j", john316, tagIds = listOf("t2", "gone", "t1")))).single()
        assertEquals(listOf("Comfort", "Gospel"), listed.tagNames)
    }

    @Test
    fun theWholeTextChoiceIsCarriedOver() {
        val listed = items(listOf(passage("a", john316, collapsed = true), passage("b", genesis11)))
        assertEquals(listOf(false, true), listed.map { it.wholeText })
    }

    @Test
    fun anEmptySearchFindsEveryPassageInOrder() {
        val listed = items(listOf(passage("g", genesis11), passage("j", john316)))
        assertEquals(listed, PassageList.search(listed, ""))
    }

    @Test
    fun aSearchFindsByAddressInEitherLanguageByTextAndByTagInAnyCase() {
        val listed = items(
            listOf(
                passage("j", john316, ShippedTranslations.TURKONIAK, text = "Бо так Бог полюбив світ"),
                passage("g", genesis11, text = "In the beginning", tagIds = listOf("t1")),
                passage("p", psalm23, text = "The Lord is my shepherd"),
            ),
            interfaceLanguage = BookNameLanguage.ENGLISH,
        )
        fun found(query: String) = PassageList.search(listed, query).map { it.id }
        assertEquals(listOf("j"), found("John 3"))
        assertEquals(listOf("j"), found(john316.format(BookNameLanguage.UKRAINIAN).uppercase()))
        assertEquals(listOf("j"), found("бог"))
        assertEquals(listOf("p"), found("SHEPHERD"))
        assertEquals(listOf("g"), found("gosp"))
        assertTrue(found("nowhere").isEmpty())
    }

    @Test
    fun aSearchDoesNotFindATagAcrossTwoTagNames() {
        val listed = items(listOf(passage("g", genesis11, text = "", tagIds = listOf("t1", "t2"))))
        assertTrue(PassageList.search(listed, "gospelcomfort").isEmpty())
    }

    private val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)

    /** One passage for each thing a filter hides by, and one it never hides. */
    private val filterable by lazy {
        items(
            listOf(
                passage("archived", genesis11, tagIds = listOf("a")),
                passage("gospel", john316, tagIds = listOf("t1")),
                passage("bare", psalm23),
                passage("five", romans828, level = PassageLevel.FIVE, tagIds = listOf("t2")),
                passage("esv", Address(39, 5, 3), TranslationText.ESV, text = "", maxLevel = PassageLevel.THREE, tagIds = listOf("t2")),
            ),
            tags = listOf(gospel, comfort, archive),
        )
    }

    private fun shownIds(filter: PassageFilter, query: String = "") =
        PassageList.show(filterable, filter, query).shown.map { it.id }

    @Test
    fun archivedPassagesAreHiddenUntilShown() {
        val shown = PassageList.show(filterable, PassageFilter(), "")
        assertEquals(listOf("bare", "esv", "gospel", "five"), shown.shown.map { it.id })
        assertEquals(1, shown.hidden)
        assertEquals(listOf(HideReason.ARCHIVED), shown.reasons)
        assertEquals(5, PassageList.show(filterable, PassageFilter(hideArchived = false), "").shown.size)
    }

    @Test
    fun theArchiveIsNotATagNorDoesItMakeAPassageUntagged() {
        val archived = filterable.single { it.id == "archived" }
        assertTrue(archived.archived)
        assertTrue(archived.tagIds.isEmpty())
        assertEquals(setOf(HideReason.ARCHIVED), PassageList.reasons(archived, PassageFilter(hideUntagged = true)))
    }

    @Test
    fun eachKindOfFilterHidesOnlyWhatItNames() {
        val open = PassageFilter(hideArchived = false)
        assertEquals(listOf("archived", "esv", "gospel", "five"), shownIds(open.copy(hideUntagged = true)))
        assertEquals(listOf("archived", "bare", "gospel"), shownIds(open.copy(hiddenTagIds = setOf("t2"))))
        assertEquals(listOf("archived", "bare", "esv", "gospel"), shownIds(open.copy(levels = LevelRange(PassageLevel.ONE, PassageLevel.FOUR))))
        assertEquals(listOf("five"), shownIds(open.copy(levels = LevelRange(PassageLevel.THREE, PassageLevel.FIVE))))
        assertEquals(listOf("archived", "bare", "gospel", "five"), shownIds(open.copy(hiddenTranslationIds = setOf(TranslationText.ESV))))
    }

    @Test
    fun theHiddenCountNamesEveryReasonThatHidOne() {
        val filter = PassageFilter(levels = LevelRange(PassageLevel.ONE, PassageLevel.FOUR), hiddenTranslationIds = setOf("unused"))
        val shown = PassageList.show(filterable, filter, "gosp")
        assertEquals(listOf("gospel"), shown.shown.map { it.id })
        assertEquals(4, shown.hidden)
        assertEquals(listOf(HideReason.SEARCH, HideReason.ARCHIVED, HideReason.LEVEL), shown.reasons)
    }

    @Test
    fun nothingHiddenNamesNoReason() {
        val shown = PassageList.show(filterable, PassageFilter(hideArchived = false), "")
        assertEquals(0, shown.hidden)
        assertTrue(shown.reasons.isEmpty())
    }

    @Test
    fun theFilterOffersWhatThePassagesHaveAndWhatItHides() {
        val named = NamedTranslation("mine", 1L, name = "Mine", bookNames = BookNameLanguage.ENGLISH)
        val listed = filterable + items(
            listOf(passage("syn", genesis11, ShippedTranslations.SYNODAL), passage("own", genesis11, "mine")),
            named = listOf(named),
        )
        val unused = Tag("t3", 1L, name = "Unused")
        val hiddenGone = Tag("t4", 1L, name = "Hidden")
        val choices = PassageList.choices(
            listed, PassageFilter(hiddenTagIds = setOf("t4")), listOf(gospel, comfort, archive, unused, hiddenGone), listOf(named),
        )
        assertTrue(choices.archived)
        assertEquals(listOf("Comfort", "Gospel", "Hidden"), choices.tags.map { it.name })
        assertTrue(choices.untagged)
        assertEquals(listOf("ESV", "KJV", "Mine", "Синодальний"), choices.translations.map { it.name })
    }

    @Test
    fun noTagsIsOfferedOnlyWhereItSeparatesSomething() {
        val untagged = items(listOf(passage("a", genesis11), passage("b", john316)))
        assertFalse(PassageList.choices(untagged, PassageFilter(), listOf(gospel), emptyList()).untagged)
        assertTrue(PassageList.choices(untagged, PassageFilter(hideUntagged = true), listOf(gospel), emptyList()).untagged)
        val allTagged = items(listOf(passage("a", genesis11, tagIds = listOf("t1"))))
        assertFalse(PassageList.choices(allTagged, PassageFilter(), listOf(gospel), emptyList()).untagged)
        assertFalse(PassageList.choices(allTagged, PassageFilter(), listOf(gospel), emptyList()).archived)
    }

    @Test
    fun theSwipeTagIsTheChosenLiveTagAndNeverAnArchiveTag() {
        val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)
        val gone = Tag("g", 1L, deleted = true, name = "Gone")
        val tags = listOf(gospel, archive, gone)
        assertEquals(gospel, PassageList.swipeTag(tags, "t1"))
        assertEquals(null, PassageList.swipeTag(tags, "a"))
        assertEquals(null, PassageList.swipeTag(tags, "g"))
        assertEquals(null, PassageList.swipeTag(tags, "missing"))
        assertEquals(null, PassageList.swipeTag(tags, null))
    }

    @Test
    fun aSwipeChangeShowsAtOnceWithTheTagAndItsNameOnOrOff() {
        val item = items(listOf(passage("j", john316, tagIds = listOf("t2")))).single()
        val tagged = PassageList.changed(item, PassageChange.Tagged("t1", on = true), gospel)
        assertEquals(listOf("t2", "t1"), tagged.tagIds)
        assertEquals(listOf("Comfort", "Gospel"), tagged.tagNames)
        assertEquals(tagged, PassageList.changed(tagged, PassageChange.Tagged("t1", on = true), gospel))

        val untagged = PassageList.changed(tagged, PassageChange.Tagged("t1", on = false), gospel)
        assertEquals(listOf("t2"), untagged.tagIds)
        assertEquals(listOf("Comfort"), untagged.tagNames)
    }

    @Test
    fun archivingShowsAtOnceAndASearchForTheArchiveFindsIt() {
        val item = items(listOf(passage("j", john316))).single()
        val archived = PassageList.changed(item, PassageChange.Archived(on = true), null)
        assertTrue(archived.archived)
        assertEquals(listOf("j"), PassageList.search(listOf(archived), Tag.ARCHIVED_NAME).map { it.id })
        assertEquals(1, PassageList.show(listOf(archived), PassageFilter(), "").hidden)

        val back = PassageList.changed(archived, PassageChange.Archived(on = false), null)
        assertFalse(back.archived)
        assertTrue(back.tagNames.isEmpty())
    }
}
