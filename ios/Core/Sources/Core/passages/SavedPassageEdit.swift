/// A saved passage as the passage editor opens it, and as the editor leaves it: `translationId` is
/// the editor's (`OwnText.id` for own text), `edited` holds the saved text as text of its own until
/// the translation's text comes and shows whether it is the same, `tags` the passage's tags,
/// `level` the level it is trained at, `repeatEveryDays` how many days it is repeated every (nil
/// for not repeated).
public struct SavedPassageEdit: Hashable, Sendable {
    public var translationId: String
    public var address: Address
    public var edited: EditedText
    public var tags: TagChoice
    public var level: PassageLevel
    public var repeatEveryDays: Int?

    public init(
        translationId: String, address: Address, edited: EditedText, tags: TagChoice, level: PassageLevel, repeatEveryDays: Int?
    ) {
        self.translationId = translationId
        self.address = address
        self.edited = edited
        self.tags = tags
        self.level = level
        self.repeatEveryDays = repeatEveryDays
    }

    /// Whether this differs from `saved`, so leaving without Save loses something. An ESV
    /// passage keeps no text of its own, so its text is never a change.
    public func differs(from saved: Passage) -> Bool {
        OwnText.storedId(translationId) != saved.translationId
            || address != saved.address
            || (translationId != TranslationText.esv && edited.text != saved.text)
            || !tags.newNames.isEmpty
            || tags.archive != nil
            || Set(tags.chosenIds) != Set(saved.tagIds)
            || level != saved.level
            || repeatEveryDays != RepeatEvery.days(saved)
    }

    public static func of(_ saved: Passage) -> SavedPassageEdit {
        SavedPassageEdit(
            translationId: saved.translationId ?? OwnText.id,
            address: saved.address,
            // An ESV passage keeps no text: its text comes like any translation's.
            edited: EditedText(own: saved.translationId == TranslationText.esv ? nil : saved.text),
            tags: TagChoice(chosenIds: saved.tagIds),
            level: saved.level,
            repeatEveryDays: RepeatEvery.days(saved)
        )
    }

    /// The levels `saved` can be trained at: those its history has earned.
    public static func pickable(_ saved: Passage) -> [PassageLevel] { PassageLevel.allCases.filter { $0 <= saved.maxLevel } }

    /// The level `saved` has earned and not yet taken, while `level` is below it; nil when there is none.
    public static func ready(_ saved: Passage, _ level: PassageLevel) -> PassageLevel? {
        saved.levelUpAvailable && level < saved.maxLevel ? saved.maxLevel : nil
    }

    /// `saved`, as it is stored now, with what the editor changed since it `opened` it (see `Edited`):
    /// the text at `address` in `translationId` (the editor's) when one of them changed, the tags put on
    /// or taken off of `tagIds`, the `level` picked, or its own level when that is nil or not earned,
    /// and a repeat every `repeatEveryDays` days (not repeated when nil); its highest level and its
    /// history stay, the level as `leveled` sets it. An ESV passage keeps no text.
    public static func changed(
        _ saved: Passage,
        opened: Passage,
        translationId: String,
        address: Address,
        text: String,
        tagIds: [String],
        level: PassageLevel?,
        repeatEveryDays: Int?,
        ownText: Bool = false
    ) throws(InvalidValue) -> Passage {
        let stored = OwnText.storedId(translationId)
        let esvOwn = stored == TranslationText.esv && ownText
        let edited = Words(
            translationId: stored, address: address, text: stored == TranslationText.esv ? (esvOwn ? text : "") : text, ownText: esvOwn)
        let words = Edited.value(Words(opened), edited, Words(saved))
        let atLevel = level != nil && level != opened.level ? leveled(saved, level) : saved
        let repeated = repeatEveryDays == RepeatEvery.days(opened) ? atLevel : RepeatEvery.set(atLevel, repeatEveryDays)
        return try Passage(
            id: repeated.id,
            updatedAt: repeated.updatedAt,
            deleted: repeated.deleted,
            createdAt: repeated.createdAt,
            translationId: words.translationId,
            address: words.address,
            text: words.text,
            tagIds: Edited.ids(opened.tagIds, tagIds, saved.tagIds),
            level: repeated.level,
            maxLevel: repeated.maxLevel,
            levelUpAvailable: repeated.levelUpAvailable,
            levelReachedAt: repeated.levelReachedAt,
            repeatEveryDays: repeated.repeatEveryDays,
            repeatReminderOn: repeated.repeatReminderOn,
            collapsed: repeated.collapsed,
            ownText: words.ownText
        )
    }

    /// What a passage says and where: changed together, as one.
    private struct Words: Equatable {
        let translationId: String?
        let address: Address
        let text: String
        let ownText: Bool

        init(translationId: String?, address: Address, text: String, ownText: Bool) {
            self.translationId = translationId
            self.address = address
            self.text = text
            self.ownText = ownText
        }

        init(_ passage: Passage) {
            self.init(translationId: passage.translationId, address: passage.address, text: passage.text, ownText: passage.ownText)
        }
    }

    /// `saved` trained at `level`, or at its own level when that is nil or not earned; nothing
    /// else changes. A level picked is the earned level taken or passed by, so it is no longer
    /// offered.
    public static func leveled(_ saved: Passage, _ level: PassageLevel?) -> Passage {
        let trained = level.flatMap { $0 <= saved.maxLevel ? $0 : nil } ?? saved.level
        var leveled = saved
        leveled.level = trained
        leveled.levelUpAvailable = saved.levelUpAvailable && trained == saved.level
        return leveled
    }
}
