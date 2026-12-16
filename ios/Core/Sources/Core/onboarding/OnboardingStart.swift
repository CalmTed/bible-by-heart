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
}
