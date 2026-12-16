/// Fetched passage text kept on the device: every translation's text is kept; ESV text only for
/// the address of a saved ESV passage and within `EsvAllowance`, making room by dropping the kept
/// ESV text of archived passages. Kept ESV text that no saved passage uses any more is dropped
/// whenever ESV text is kept. Disk work: run it on the task executor, through `Storage`.
public final class PassageTextCache {
    private let parts: Storage.Parts

    public init(_ parts: Storage.Parts) { self.parts = parts }

    public func get(_ translationId: String, _ address: Address) throws -> String? {
        try parts.passageTexts.get(translationId, address)
    }

    public func keep(_ translationId: String, _ address: Address, _ text: String) throws {
        guard translationId == TranslationText.esv else { return try parts.passageTexts.keep(translationId, address, text) }
        try parts.inTransaction {
            let passages = try esvPassageAddresses(exceptId: nil)
            let used = try tidyKept(passages)
            guard passages.saved.contains(address) else { return }
            let plan = EsvAllowance.plan(
                kept: used + passages.ownText,
                droppable: used.filter { passages.onlyArchived.contains($0) },
                address: address
            )
            if case .keep(let drop) = plan {
                for dropped in drop { try parts.passageTexts.drop(TranslationText.esv, dropped) }
                try parts.passageTexts.keep(TranslationText.esv, address, text)
            }
        }
    }

    /// Whether the person's own ESV verse at `address` fits the ESV limit, counting the other
    /// flagged verses (not `passageId`, which is being saved). When it fits, room is made as for
    /// fetched text, the fetched text at `address` is dropped, and true is returned: the caller
    /// stores the text on the passage and flags it. Otherwise nothing changes and false is returned.
    public func keepOwnText(_ passageId: String?, _ address: Address) throws -> Bool {
        try parts.inTransaction {
            let passages = try esvPassageAddresses(exceptId: passageId)
            let used = try tidyKept(passages)
            let plan = EsvAllowance.plan(
                kept: used + passages.ownText,
                droppable: used.filter { passages.onlyArchived.contains($0) },
                address: address
            )
            guard case .keep(let drop) = plan else { return false }
            for dropped in drop { try parts.passageTexts.drop(TranslationText.esv, dropped) }
            try parts.passageTexts.drop(TranslationText.esv, address)
            return true
        }
    }

    /// Drops the kept ESV text no saved passage uses, and returns the rest.
    private func tidyKept(_ passages: EsvPassageAddresses) throws -> [Address] {
        let kept = try parts.passageTexts.kept(TranslationText.esv)
        for unused in kept where !passages.saved.contains(unused) { try parts.passageTexts.drop(TranslationText.esv, unused) }
        return kept.filter { passages.saved.contains($0) }
    }

    /// The addresses of saved ESV passages (all but `exceptId`), those only archived passages use
    /// (no ESV passage still in use shares them), and those of passages whose text is the person's own.
    private func esvPassageAddresses(exceptId: String?) throws -> EsvPassageAddresses {
        let archiveTagIds = Set(try parts.tags.all().filter { $0.name == Tag.archivedName }.map(\.id))
        let esv = try parts.passages.all().filter { $0.translationId == TranslationText.esv && $0.id != exceptId }
        let archived = esv.filter { passage in passage.tagIds.contains { archiveTagIds.contains($0) } }
        let inUse = esv.filter { passage in !passage.tagIds.contains { archiveTagIds.contains($0) } }
        let inUseAddresses = Set(inUse.map(\.address))
        let archivedAddresses = Set(archived.map(\.address))
        return EsvPassageAddresses(
            saved: inUseAddresses.union(archivedAddresses),
            onlyArchived: archivedAddresses.subtracting(inUseAddresses),
            ownText: esv.filter(\.ownText).map(\.address)
        )
    }

    private struct EsvPassageAddresses {
        let saved: Set<Address>
        let onlyArchived: Set<Address>
        let ownText: [Address]
    }
}
