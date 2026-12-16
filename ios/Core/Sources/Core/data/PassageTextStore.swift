/// Passage text this device has fetched, by translation and address, never synced. A cache: the
/// text of a person's own passage lives in the passage itself, except an ESV passage's, whose
/// text lives only here, within the ESV limit, or is fetched again. Disk work: run it on the task
/// executor, through `Storage`.
public final class PassageTextStore {
    /// Matches the row of one translation and address. A single verse stores no end, and the
    /// unique index counts that as 0, so the end is compared the same way.
    private static let sameAddress =
        "translation_id = ? AND book = ? AND start_chapter = ? AND start_verse = ? "
        + "AND IFNULL(end_chapter, 0) = ? AND IFNULL(end_verse, 0) = ?"

    private let db: SqlDatabase
    private let clock: @Sendable () -> Int64

    init(_ db: SqlDatabase, clock: @escaping @Sendable () -> Int64) {
        self.db = db
        self.clock = clock
    }

    /// The kept text of `address` in `translationId`, or nil when it was never fetched.
    public func get(_ translationId: String, _ address: Address) throws -> String? {
        try db.query("SELECT text FROM passage_texts WHERE \(Self.sameAddress)", Self.arguments(translationId, address))
            .first?.string("text")
    }

    /// The addresses whose text is kept in `translationId`, the earliest fetched first.
    public func kept(_ translationId: String) throws -> [Address] {
        try db.query(
            "SELECT book, start_chapter, start_verse, end_chapter, end_verse FROM passage_texts "
                + "WHERE translation_id = ? ORDER BY fetched_at, rowid",
            [.text(translationId)]
        ).map { row in
            do {
                return try Address(
                    book: try row.int("book"),
                    startChapter: try row.int("start_chapter"),
                    startVerse: try row.int("start_verse"),
                    endChapter: try row.intOrNil("end_chapter"),
                    endVerse: try row.intOrNil("end_verse")
                )
            } catch let error as InvalidValue {
                throw StoredDataError("kept text of no valid address: \(error)")
            }
        }
    }

    /// Drops the kept text of `address` in `translationId`, if any.
    public func drop(_ translationId: String, _ address: Address) throws {
        try db.execute("DELETE FROM passage_texts WHERE \(Self.sameAddress)", Self.arguments(translationId, address))
    }

    /// Keeps `text` as the text of `address` in `translationId`, over any text kept before.
    public func keep(_ translationId: String, _ address: Address, _ text: String) throws {
        try db.execute(
            "INSERT OR REPLACE INTO passage_texts "
                + "(translation_id, book, start_chapter, start_verse, end_chapter, end_verse, text, fetched_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            [
                .text(translationId), .of(address.book), .of(address.startChapter), .of(address.startVerse),
                .of(address.endChapter), .of(address.endVerse), .text(text), .integer(clock()),
            ]
        )
    }

    /// Bound as whole numbers, so they compare with the columns as numbers.
    private static func arguments(_ translationId: String, _ address: Address) -> [SqlValue] {
        [
            .text(translationId), .of(address.book), .of(address.startChapter), .of(address.startVerse),
            .of(address.endChapter ?? 0), .of(address.endVerse ?? 0),
        ]
    }
}
