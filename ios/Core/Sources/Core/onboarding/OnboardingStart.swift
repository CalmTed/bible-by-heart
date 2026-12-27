/// A passage chosen in onboarding: its `address` and the `text` the picker has for it, nil when none came.
public struct ChosenPassage: Equatable, Sendable {
    public let address: Address
    public let text: String?

    public init(_ address: Address, _ text: String?) {
        self.address = address
        self.text = text
    }
}

/// The passages a person chose in onboarding, saved as the passages they learn, in the order they
/// were chosen. A passage already saved in the same translation and address is not saved twice,
/// so a start tapped again after the app was closed mid-way adds nothing new.
public enum OnboardingStart {
    /// The passages to save for `chosen` in `translationId` (nil for own text), given those already
    /// `saved`. An ESV passage keeps no text of its own; any other keeps the text the picker had,
    /// which is the bundled one: the ESV is the only translation the picker offers passages in
    /// without it. Each carries the tags `tagIds`. Their creation times lie a millisecond apart,
    /// the last chosen at `now`, so the newest-first order lists them by when they were chosen.
    public static func passages(
        _ translationId: String?,
        _ chosen: [ChosenPassage],
        saved: [Passage],
        now: Int64,
        tagIds: [String] = [],
        newId: () -> String = RecordId.random
    ) throws -> [Passage] {
        // Own text at a saved address is another wording, never the same passage.
        var taken = Set(saved.filter { translationId != nil && $0.translationId == translationId }.map(\.address))
        let added = chosen.filter { translationId == nil || taken.insert($0.address).inserted }
        return try added.enumerated().map { index, passage in
            try Passage(
                id: newId(),
                updatedAt: now,
                createdAt: now - Int64(added.count - 1 - index),
                translationId: translationId,
                address: passage.address,
                text: translationId == TranslationText.esv ? "" : passage.text ?? "",
                tagIds: tagIds
            )
        }
    }

    /// Saves `chosen` in `translationId` with the tags `tagIds`, whole or not at all, and returns
    /// the passages it added. ESV text the picker had fetched is kept on the device as for any
    /// saved ESV passage, so the first training needs no network for it. Disk work: run it
    /// through `Storage`.
    @discardableResult
    public static func save(
        _ parts: Storage.Parts,
        _ translationId: String?,
        _ chosen: [ChosenPassage],
        now: Int64,
        tagIds: [String] = []
    ) throws -> [Passage] {
        try parts.inTransaction {
            let added = try passages(translationId, chosen, saved: try parts.passages.all(), now: now, tagIds: tagIds)
                .map { try parts.passages.save($0) }
            if translationId == TranslationText.esv {
                let cache = PassageTextCache(parts)
                for passage in chosen {
                    if let text = passage.text { try cache.keep(TranslationText.esv, passage.address, text) }
                }
            }
            return added
        }
    }
    /// Saves a passage made in the passage editor with its tags, its new tags made with it, whole
    /// or not at all. A passage already saved is not added again, and its new tags are not made
    /// either. Own text is saved with no translation, and at a saved address it is another
    /// wording, so it is always added. Typed tag names match as `TagNames` shows them, the
    /// built-in tag named `selectedName`. Disk work: run it through `Storage`.
    public static func saveAdded(_ parts: Storage.Parts, _ added: AddedPassage, now: Int64, selectedName: String) throws {
        let stored = OwnText.storedId(added.translationId)
        try parts.inTransaction {
            let saved =
                try stored != nil
                && parts.passages.all().contains { $0.translationId == stored && $0.address == added.passage.address }
            guard !saved else { return }
            let tagIds = try added.tags.save(parts, selectedName: selectedName)
            if stored == TranslationText.esv {
                try saveTypedEsv(parts, added.passage, now: now, tagIds: tagIds)
            } else {
                try save(parts, stored, [added.passage], now: now, tagIds: tagIds)
            }
        }
    }

    /// Saves an ESV passage the person typed: its text is the passage's own, flagged, when it fits
    /// the ESV limit; otherwise the passage keeps no text and its text is fetched as for any ESV
    /// passage.
    private static func saveTypedEsv(_ parts: Storage.Parts, _ typed: ChosenPassage, now: Int64, tagIds: [String]) throws {
        let text = typed.text ?? ""
        let ownText = try !text.isEmpty && PassageTextCache(parts).keepOwnText(nil, typed.address)
        try parts.passages.save(
            try Passage(
                id: RecordId.random(),
                updatedAt: now,
                createdAt: now,
                translationId: TranslationText.esv,
                address: typed.address,
                text: ownText ? text : "",
                tagIds: tagIds,
                ownText: ownText
            )
        )
    }

    /// Saves the passages `added` by hand and still chosen, then those chosen among the
    /// suggestions in `translationId`, all of them or none. A suggestion at the address of one
    /// added by hand is that passage already, so the text and tags given by hand are the ones
    /// kept; the built-in tag is named `selectedName`. Disk work: run it through `Storage`.
    public static func saveAll(
        _ parts: Storage.Parts,
        _ translationId: String,
        _ chosen: [ChosenPassage],
        _ added: [AddedPassage],
        now: Int64,
        selectedName: String
    ) throws {
        try parts.inTransaction {
            for passage in added where passage.chosen { try saveAdded(parts, passage, now: now, selectedName: selectedName) }
            try save(parts, translationId, chosen, now: now)
        }
    }
}
