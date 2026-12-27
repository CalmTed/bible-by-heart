import Foundation

/// A saved passage as the passage list shows it and searches it.
public struct ListedPassage: Hashable, Sendable {
    public var id: String
    public var address: Address
    /// The address with the book named in the language of the passage's translation.
    public var title: String
    /// The address with the book named in the interface language, which a search also finds.
    public var interfaceTitle: String
    /// The passage's text; empty while none is on the device.
    public var text: String
    public var tagNames: [String]
    /// The ids of the tags the passage carries, the archive tag left out.
    public var tagIds: [String]
    /// The passage carries the archive tag.
    public var archived: Bool
    public var translationId: String?
    /// The card shows the whole text, not only its first line.
    public var wholeText: Bool
    public var level: PassageLevel
    public var maxLevel: PassageLevel
    public var createdAt: Int64
    /// When the passage was last trained; nil for never.
    public var trained: LastTrained?

    public init(
        id: String,
        address: Address,
        title: String,
        interfaceTitle: String,
        text: String,
        tagNames: [String],
        tagIds: [String],
        archived: Bool,
        translationId: String?,
        wholeText: Bool,
        level: PassageLevel,
        maxLevel: PassageLevel,
        createdAt: Int64,
        trained: LastTrained?
    ) {
        self.id = id
        self.address = address
        self.title = title
        self.interfaceTitle = interfaceTitle
        self.text = text
        self.tagNames = tagNames
        self.tagIds = tagIds
        self.archived = archived
        self.translationId = translationId
        self.wholeText = wholeText
        self.level = level
        self.maxLevel = maxLevel
        self.createdAt = createdAt
        self.trained = trained
    }
}

/// The saved passages, the order and the filter the person chose for the list, what the filter
/// offers, and the tag a swipe puts on a passage or takes off it; nil for the archive.
public struct SavedPassages: Equatable, Sendable {
    public let passages: [ListedPassage]
    public let order: PassageOrder
    public let filter: PassageFilter
    public let choices: FilterChoices
    public let swipeTag: Tag?

    public init(passages: [ListedPassage], order: PassageOrder, filter: PassageFilter, choices: FilterChoices, swipeTag: Tag? = nil) {
        self.passages = passages
        self.order = order
        self.filter = filter
        self.choices = choices
        self.swipeTag = swipeTag
    }
}

/// A change a swipe makes to a saved passage.
public enum PassageChange: Hashable, Sendable {
    /// Puts the tag `tagId` on the passage, or takes it off when not `on`.
    case tagged(tagId: String, on: Bool)
    /// Archives the passage, or takes it out of the archive when not `on`.
    case archived(on: Bool)
    /// Deletes the passage; its history stays.
    case removed
}

/// A tag or translation the filter offers to hide, by `id`, with its `name`.
public struct FilterChoice: Hashable, Sendable {
    public let id: String
    public let name: String

    public init(id: String, name: String) {
        self.id = id
        self.name = name
    }
}

/// What the filter offers to hide besides the levels.
public struct FilterChoices: Hashable, Sendable {
    /// Some passage is archived.
    public let archived: Bool
    public let tags: [FilterChoice]
    /// Some passages carry tags and some carry none, so hiding the untagged ones separates something.
    public let untagged: Bool
    public let translations: [FilterChoice]

    public init(archived: Bool, tags: [FilterChoice], untagged: Bool, translations: [FilterChoice]) {
        self.archived = archived
        self.tags = tags
        self.untagged = untagged
        self.translations = translations
    }
}

/// Why passages are not in the list, in the order the list names them.
public enum HideReason: Int, CaseIterable, Comparable, Sendable {
    case search, archived, untagged, tags, level, translation

    public static func < (lhs: HideReason, rhs: HideReason) -> Bool { lhs.rawValue < rhs.rawValue }
}

/// The passages the list shows, how many it hides and every reason that hides one.
public struct ShownPassages: Equatable, Sendable {
    public let shown: [ListedPassage]
    public let hidden: Int
    public let reasons: [HideReason]
}

/// What the passage list shows: the saved passages, their order, and which ones a search finds.
public enum PassageList {
    /// The saved passages as the list shows them, in the order of their addresses from the start
    /// of the Bible to its end. A passage's book is named in its translation's language, or in
    /// `interfaceLanguage` when it has no translation; a passage that keeps no text of its own
    /// shows the text `keptText` has for its address. Tags that are not among `tags` are left
    /// out. `trained` tells when a passage was last trained, by its id.
    public static func items(
        _ passages: [Passage],
        tags: [Tag],
        interfaceLanguage: BookNameLanguage,
        keptText: (_ translationId: String, _ address: Address) throws -> String?,
        trained: (_ id: String) -> LastTrained? = { _ in nil }
    ) rethrows -> [ListedPassage] {
        var tagNames: [String: String] = [:]
        for tag in tags { tagNames[tag.id] = tag.name }
        let archiveTagIds = Set(tags.filter { $0.name == Tag.archivedName }.map(\.id))
        return try sortedByAddress(passages, \.address).map { passage in
            let translationId = passage.translationId
            var kept: String?
            if passage.text.isEmpty, let translationId { kept = try keptText(translationId, passage.address) }
            return ListedPassage(
                id: passage.id,
                address: passage.address,
                title: TranslationNames.title(passage.address, translationId, interfaceLanguage),
                interfaceTitle: passage.address.format(interfaceLanguage),
                text: passage.text.isEmpty ? kept ?? "" : passage.text,
                tagNames: passage.tagIds.compactMap { tagNames[$0] },
                tagIds: passage.tagIds.filter { tagNames[$0] != nil && !archiveTagIds.contains($0) },
                archived: passage.tagIds.contains { archiveTagIds.contains($0) },
                translationId: translationId,
                wholeText: passage.collapsed,
                level: passage.level,
                maxLevel: passage.maxLevel,
                createdAt: passage.createdAt,
                trained: trained(passage.id)
            )
        }
    }

    /// `items` in `order`: by address from the start of the Bible to its end; by level or
    /// highest level, highest first; newest first; or the longest untrained first, those never
    /// trained before all others. Passages equal in `order` keep the order of their addresses.
    public static func sorted(_ items: [ListedPassage], _ order: PassageOrder) -> [ListedPassage] {
        let byAddress = sortedByAddress(items, \.address)
        switch order {
        case .address: return byAddress
        case .level: return stable(byAddress) { $0.level.number > $1.level.number }
        case .maxLevel: return stable(byAddress) { $0.maxLevel.number > $1.maxLevel.number }
        case .recentlyCreated: return stable(byAddress) { $0.createdAt > $1.createdAt }
        case .oldestTrained:
            return stable(byAddress) { first, second in
                switch (first.trained?.at, second.trained?.at) {
                case (nil, nil): false
                case (nil, _): true
                case (_, nil): false
                case (let a?, let b?): a < b
                }
            }
        }
    }

    /// The passages of `items` whose address, text or a tag holds `query`, in any case, in the
    /// order of `items`; all of them while the query is empty.
    public static func search(_ items: [ListedPassage], _ query: String) -> [ListedPassage] {
        guard !query.isEmpty else { return items }
        return items.filter { item in
            holds(item.title, query) || holds(item.interfaceTitle, query) || holds(item.text, query)
                || item.tagNames.contains { holds($0, query) }
        }
    }

    /// The passages of `items` that `query` finds (see `search`) and `filter` does not hide, in
    /// the order of `items`, with how many are left out and every reason that leaves one out.
    public static func show(_ items: [ListedPassage], _ filter: PassageFilter, _ query: String) -> ShownPassages {
        let found = Set(search(items, query).map(\.id))
        var reasons = Set<HideReason>()
        let shown = items.filter { item in
            let hiddenBy = Self.reasons(item, filter)
            let isFound = found.contains(item.id)
            if !isFound { reasons.insert(.search) }
            reasons.formUnion(hiddenBy)
            return isFound && hiddenBy.isEmpty
        }
        return ShownPassages(shown: shown, hidden: items.count - shown.count, reasons: reasons.sorted())
    }

    /// Every reason `filter` hides `item` for; none when it is shown.
    public static func reasons(_ item: ListedPassage, _ filter: PassageFilter) -> Set<HideReason> {
        var reasons = Set<HideReason>()
        if filter.hideArchived && item.archived { reasons.insert(.archived) }
        if filter.hideUntagged && !item.archived && item.tagIds.isEmpty { reasons.insert(.untagged) }
        if item.tagIds.contains(where: filter.hiddenTagIds.contains) { reasons.insert(.tags) }
        if !filter.levels.contains(item.level) { reasons.insert(.level) }
        if let translationId = item.translationId, filter.hiddenTranslationIds.contains(translationId) {
            reasons.insert(.translation)
        }
        return reasons
    }

    /// What `filter` offers to hide among `items`: the archive, when a passage is archived; the
    /// `tags` some passage carries or `filter` hides, by name; the untagged passages, when some
    /// carry tags and some do not, or `filter` hides them; and the translations some passage is
    /// in or `filter` hides, in the order of `ShippedTranslations.all` with the Russian one
    /// always last.
    public static func choices(_ items: [ListedPassage], _ filter: PassageFilter, tags: [Tag]) -> FilterChoices {
        let carried = Set(items.flatMap(\.tagIds)).union(filter.hiddenTagIds)
        let tagChoices = tags.filter { !$0.deleted && $0.name != Tag.archivedName && carried.contains($0.id) }
            .map { FilterChoice(id: $0.id, name: $0.name) }
        let byName = stable(tagChoices) { $0.name.lowercased() < $1.name.lowercased() }
        let used = Set(items.compactMap(\.translationId)).union(filter.hiddenTranslationIds)
        let shipped = ShippedTranslations.all.filter { used.contains($0.id) }
        let others = shipped.filter { $0.language != .russian }.map { FilterChoice(id: $0.id, name: $0.name) }
        let russian = shipped.filter { $0.language == .russian }.map { FilterChoice(id: $0.id, name: $0.name) }
        let someUntagged = items.contains { !$0.archived && $0.tagIds.isEmpty }
        let someTagged = items.contains { $0.archived || !$0.tagIds.isEmpty }
        return FilterChoices(
            archived: items.contains(where: \.archived),
            tags: byName,
            untagged: filter.hideUntagged || someUntagged && someTagged,
            translations: others + russian
        )
    }

    /// The tag a swipe puts on a passage: the live tag `swipeTagId` names among `tags`, unless
    /// it is an archive tag; nil, for the archive, when there is none.
    public static func swipeTag(_ tags: [Tag], _ swipeTagId: String?) -> Tag? {
        tags.first { $0.id == swipeTagId && !$0.deleted && $0.name != Tag.archivedName }
    }

    /// `item` as the list shows it after `change`: with the tag `tag` on or off, archived or not.
    /// A removed passage is not shown at all, so `.removed` leaves `item` as it is.
    public static func changed(_ item: ListedPassage, _ change: PassageChange, _ tag: Tag?) -> ListedPassage {
        var changed = item
        switch change {
        case .archived(let on):
            changed.archived = on
            if !on {
                changed.tagNames = item.tagNames.filter { $0 != Tag.archivedName }
            } else if !item.tagNames.contains(Tag.archivedName) {
                changed.tagNames = item.tagNames + [Tag.archivedName]
            }
        case .tagged(let tagId, let on):
            let name = tag.flatMap { $0.id == tagId ? $0.name : nil }
            if on {
                if !item.tagIds.contains(tagId) { changed.tagIds = item.tagIds + [tagId] }
                if let name, !item.tagNames.contains(name) { changed.tagNames = item.tagNames + [name] }
            } else {
                changed.tagIds = removingFirst(tagId, from: item.tagIds)
                if let name { changed.tagNames = removingFirst(name, from: item.tagNames) }
            }
        case .removed:
            break
        }
        return changed
    }

    /// The passages the list shows after a fresh read `fresh`, as stored: the `pending` changes
    /// not stored yet are made again on top, in order, and a whole-text choice still being
    /// stored (in `storingWholeText`) keeps the one `shown` now.
    public static func refreshed(
        _ fresh: [ListedPassage],
        shown: [ListedPassage],
        pending: [(id: String, change: PassageChange)],
        storingWholeText: Set<String>,
        tag: Tag?
    ) -> [ListedPassage] {
        var wholeNow: [String: Bool] = [:]
        for item in shown { wholeNow[item.id] = item.wholeText }
        let stored = fresh.map { item in
            guard storingWholeText.contains(item.id) else { return item }
            var kept = item
            kept.wholeText = wholeNow[item.id] ?? item.wholeText
            return kept
        }
        return pending.reduce(stored) { passages, step in
            if step.change == .removed { return passages.filter { $0.id != step.id } }
            return passages.map { $0.id == step.id ? changed($0, step.change, tag) : $0 }
        }
    }

    /// Reads the saved passages from `parts` as `items` lists them, with the list order from the
    /// settings and the built-in tag named `selectedName`, days in `zone`. Disk work: run it through
    /// `Storage`.
    public static func load(
        _ parts: Storage.Parts, interfaceLanguage: BookNameLanguage, selectedName: String, zone: TimeZone
    ) throws -> SavedPassages {
        let trained = try parts.history.lastTrained(zone)
        let tags = TagNames.shown(try parts.tags.all(), selectedName: selectedName)
        let passages = try items(
            try parts.passages.all(), tags: tags, interfaceLanguage: interfaceLanguage,
            keptText: { try parts.passageTexts.get($0, $1) }, trained: { trained[$0] }
        )
        let settings = try parts.settings.read()
        let filter = settings.passageListFilter
        return SavedPassages(
            passages: passages, order: settings.passageListOrder, filter: filter,
            choices: choices(passages, filter, tags: tags), swipeTag: swipeTag(tags, settings.swipeTagId)
        )
    }

    /// Stores `order` as the list order. Disk work: run it through `Storage`.
    public static func chooseOrder(_ parts: Storage.Parts, _ order: PassageOrder) throws {
        try parts.inTransaction {
            var settings = try parts.settings.read()
            settings.passageListOrder = order
            try parts.settings.save(settings)
        }
    }

    /// Stores `filter` as what the list hides. Disk work: run it through `Storage`.
    public static func chooseFilter(_ parts: Storage.Parts, _ filter: PassageFilter) throws {
        try parts.inTransaction {
            var settings = try parts.settings.read()
            settings.passageListFilter = filter
            try parts.settings.save(settings)
        }
    }

    /// Stores whether the card of the passage `id` shows its whole text; a passage that is gone
    /// is left gone. Disk work: run it through `Storage`.
    public static func showWholeText(_ parts: Storage.Parts, _ id: String, _ whole: Bool) throws {
        try parts.inTransaction {
            guard var passage = try parts.passages.get(id), passage.collapsed != whole else { return }
            passage.collapsed = whole
            try parts.passages.save(passage)
        }
    }

    /// Makes `change` to the passage `id`, archiving as `TagChoice.archived` does. A tag that is
    /// gone is not put on, and a passage that is gone is left gone. Disk work: run it through
    /// `Storage`.
    public static func change(_ parts: Storage.Parts, _ id: String, _ change: PassageChange) throws {
        try parts.inTransaction {
            guard var passage = try parts.passages.get(id) else { return }
            let tagIds: [String]
            switch change {
            case .removed:
                try parts.passages.delete(id)
                return
            case .tagged(let tagId, let on):
                if !on {
                    tagIds = removingFirst(tagId, from: passage.tagIds)
                } else if try passage.tagIds.contains(tagId) || parts.tags.get(tagId) == nil {
                    tagIds = passage.tagIds
                } else {
                    tagIds = passage.tagIds + [tagId]
                }
            case .archived(let on):
                tagIds = try TagChoice.archived(parts, passage.tagIds, on: on)
            }
            guard tagIds != passage.tagIds else { return }
            passage.tagIds = tagIds
            try parts.passages.save(passage)
        }
    }

    /// Whether `text` holds `query` in any case.
    private static func holds(_ text: String, _ query: String) -> Bool {
        text.range(of: query, options: .caseInsensitive) != nil
    }

    /// `list` without the first `value` in it, as Kotlin's list minus one element.
    private static func removingFirst(_ value: String, from list: [String]) -> [String] {
        guard let at = list.firstIndex(of: value) else { return list }
        var left = list
        left.remove(at: at)
        return left
    }

    /// `items` ordered by `address`, equal ones keeping their order.
    private static func sortedByAddress<T>(_ items: [T], _ address: (T) -> Address) -> [T] {
        stable(items) { address($0) < address($1) }
    }

    /// `items` ordered by `before`, equal ones keeping their order, as Kotlin's sorts do.
    static func stable<T>(_ items: [T], by before: (T, T) -> Bool) -> [T] {
        items.enumerated().sorted { first, second in
            if before(first.element, second.element) { return true }
            if before(second.element, first.element) { return false }
            return first.offset < second.offset
        }.map(\.element)
    }
}
