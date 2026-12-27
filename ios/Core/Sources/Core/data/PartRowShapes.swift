/// The rows of passages, tags and train modes, column by column as `AppSchema` makes them.
enum PartRowShapes {
    static let passages = PartRows<Passage>(
        id: { $0.id },
        live: { passage, updatedAt in
            var live = passage
            live.updatedAt = updatedAt
            live.deleted = false
            live.joinedInto = nil
            return live
        },
        write: { passage in
            var columns =
                record(passage.id, passage.updatedAt, passage.deleted, passage.joinedInto) + [
                    ("created_at", .of(passage.createdAt)),
                    ("translation_id", .of(passage.translationId)),
                    ("book", .of(passage.address.book)),
                    ("start_chapter", .of(passage.address.startChapter)),
                    ("start_verse", .of(passage.address.startVerse)),
                    ("end_chapter", .of(passage.address.endChapter)),
                    ("end_verse", .of(passage.address.endVerse)),
                    ("text", .of(passage.text)),
                    ("tag_ids", .of(try IdList.join(passage.tagIds))),
                    ("level", .of(passage.level.number)),
                    ("max_level", .of(passage.maxLevel.number)),
                    ("level_up_available", .of(passage.levelUpAvailable)),
                ]
            for level in PassageLevel.allCases { columns.append((reachedAtColumn(level), .of(passage.levelReachedAt[level]))) }
            columns += [
                ("repeat_every_days", .of(passage.repeatEveryDays)),
                ("repeat_reminder_on", .of(passage.repeatReminderOn)),
                ("collapsed", .of(passage.collapsed)),
                ("own_text", .of(passage.ownText)),
            ]
            return columns
        },
        read: { row in
            let id = try row.string("id")
            let address: Address
            do {
                address = try Address(
                    book: try row.int("book"),
                    startChapter: try row.int("start_chapter"),
                    startVerse: try row.int("start_verse"),
                    endChapter: try row.intOrNil("end_chapter"),
                    endVerse: try row.intOrNil("end_verse")
                )
            } catch let error as InvalidValue {
                throw StoredDataError("passage \(id) has no valid address: \(error)")
            }
            var reachedAt: [PassageLevel: Int64] = [:]
            for level in PassageLevel.allCases {
                if let at = try row.int64OrNil(reachedAtColumn(level)) { reachedAt[level] = at }
            }
            let passage: Passage
            do {
                passage = try Passage(
                    id: id,
                    updatedAt: try row.int64("updated_at"),
                    deleted: try row.boolean("deleted"),
                    joinedInto: try row.stringOrNil("joined_into"),
                    createdAt: try row.int64("created_at"),
                    translationId: try row.stringOrNil("translation_id"),
                    address: address,
                    text: try row.string("text"),
                    tagIds: IdList.split(try row.string("tag_ids")),
                    level: try level(try row.int("level"), "level of passage \(id)"),
                    maxLevel: try level(try row.int("max_level"), "highest level of passage \(id)"),
                    levelUpAvailable: try row.boolean("level_up_available"),
                    levelReachedAt: reachedAt,
                    repeatEveryDays: try row.intOrNil("repeat_every_days"),
                    repeatReminderOn: try row.boolean("repeat_reminder_on"),
                    collapsed: try row.boolean("collapsed"),
                    ownText: try row.boolean("own_text")
                )
            } catch let error as InvalidValue {
                throw StoredDataError("passage \(id) is not one the app writes: \(error)")
            }
            return passage
        }
    )

    static let tags = PartRows<Tag>(
        id: { $0.id },
        live: { tag, updatedAt in
            var live = tag
            live.updatedAt = updatedAt
            live.deleted = false
            live.joinedInto = nil
            return live
        },
        write: { tag in record(tag.id, tag.updatedAt, tag.deleted, tag.joinedInto) + [("name", .of(tag.name))] },
        read: { row in
            Tag(
                id: try row.string("id"),
                updatedAt: try row.int64("updated_at"),
                deleted: try row.boolean("deleted"),
                joinedInto: try row.stringOrNil("joined_into"),
                name: try row.string("name")
            )
        }
    )

    static let trainModes = PartRows<TrainMode>(
        id: { $0.id },
        live: { mode, updatedAt in
            var live = mode
            live.updatedAt = updatedAt
            live.deleted = false
            live.joinedInto = nil
            return live
        },
        write: { mode in
            record(mode.id, mode.updatedAt, mode.deleted, mode.joinedInto) + [
                ("name", .of(mode.name)),
                ("built_in", .of(mode.builtIn)),
                ("enabled", .of(mode.enabled)),
                ("session_length", .of(mode.sessionLength)),
                ("translation_id", .of(mode.translationId)),
                ("include_tag_ids", .of(try IdList.join(mode.includeTagIds))),
                ("exclude_tag_ids", .of(try IdList.join(mode.excludeTagIds))),
                ("test_as_level", .of(mode.testAsLevel?.number)),
                ("passage_order", .of(mode.order.code)),
            ]
        },
        read: { row in
            let id = try row.string("id")
            return TrainMode(
                id: id,
                updatedAt: try row.int64("updated_at"),
                deleted: try row.boolean("deleted"),
                joinedInto: try row.stringOrNil("joined_into"),
                name: try row.string("name"),
                builtIn: try row.boolean("built_in"),
                enabled: try row.boolean("enabled"),
                sessionLength: try row.intOrNil("session_length"),
                translationId: try row.stringOrNil("translation_id"),
                includeTagIds: IdList.split(try row.string("include_tag_ids")),
                excludeTagIds: IdList.split(try row.string("exclude_tag_ids")),
                testAsLevel: try row.intOrNil("test_as_level").map { number throws in try level(number, "test level of train mode \(id)") },
                order: try stored(PassageOrder.of(try row.string("passage_order")), "order of train mode \(id)")
            )
        }
    )

    private static func reachedAtColumn(_ level: PassageLevel) -> String { "level_\(level.number)_reached_at" }

    private static func level(_ number: Int, _ what: String) throws(StoredDataError) -> PassageLevel {
        try stored(PassageLevel.of(number), what)
    }

    private static func record(_ id: String, _ updatedAt: Int64, _ deleted: Bool, _ joinedInto: String?) -> [(String, SqlValue)] {
        [("id", .of(id)), ("updated_at", .of(updatedAt)), ("deleted", .of(deleted)), ("joined_into", .of(joinedInto))]
    }
}

/// How a part's record is written to and read from its row.
struct PartRows<T: Sendable>: Sendable {
    let id: @Sendable (T) -> String
    /// `T` as a live record with its `updatedAt` set.
    let live: @Sendable (T, Int64) -> T
    /// Every column of the row, in the table's order.
    let write: @Sendable (T) throws -> [(String, SqlValue)]
    let read: @Sendable (SqlRow) throws -> T
}
