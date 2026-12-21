import Core
import XCTest

/// Random stories of two or three phones of one account: changes made apart, clocks that are off
/// by hours, answers lost on the way, a phone restored from its backup, the server put back from
/// its backup. However the story goes, once every phone has synced they all end alike and alike
/// with the account, no test is lost or counted twice, and nothing points to what is not there.
final class SyncStoriesTest: XCTestCase {
    func testEveryStoryEndsAlikeOnEveryPhone() throws {
        for seed in 0..<150 { try story(Int32(seed)) }
    }

    private func story(_ seed: Int32) throws {
        let random = SeededRandom(seed: seed)
        let server = FakeSyncServer(pageSize: 1 + random.nextInt(until: 4))
        let clock = StoryClock()
        let phones = (0..<(2 + random.nextInt(until: 2))).map {
            StoryPhone(number: $0, clockOff: Int64(random.nextInt(from: -3_600_000, until: 3_600_000)), clock: clock, random: random)
        }
        var serverBackup: (() -> Void)?
        for _ in 0..<60 {
            clock.now += Int64(random.nextInt(from: 1, until: 600_000))
            let phone = phones[random.nextInt(until: phones.count)]
            switch random.nextInt(until: 20) {
            case 0...9: try phone.change()
            case 10...14: try phone.sync(server, loseAnAnswer: random.nextInt(until: 4) == 0)
            case 15: phone.backup()
            case 16: phone.restore()
            case 17: serverBackup = server.backup()
            case 18: serverBackup?()
            default: for each in phones { try each.sync(server, loseAnAnswer: false) }
            }
        }
        let tests = Set(phones.flatMap { $0.tests.keys } + server.records(.history).keys.map(\.id))
        for _ in 0..<2 {
            for phone in phones { try phone.sync(server, loseAnAnswer: false) }
        }

        let account = server.records(.records)
        for phone in phones {
            let what = "seed \(seed), phone \(phone.number)"
            let mine = phone.records()
            let differ = Set(account.keys).union(mine.keys).filter { key in
                guard let theirs = account[key], let own = mine[key] else { return true }
                return !theirs.sameContent(own)
            }
            XCTAssertTrue(
                differ.isEmpty,
                "\(what): \(differ.map { "\n  account \(String(describing: account[$0]?.json))\n  phone   \(String(describing: mine[$0]?.json))" })"
            )
            XCTAssertEqual(tests, Set(phone.tests.keys), what)
            try assertNothingPointsAway(what, account, Array(phone.tests.values))
            try assertNoTwins(what, account)
        }
        XCTAssertEqual(tests, Set(server.records(.history).keys.map(\.id)), "seed \(seed)")
    }

    private func assertNothingPointsAway(_ what: String, _ records: [SyncKey: SyncRecord], _ tests: [HistoryEntry]) throws {
        func points(_ part: SyncPart, _ id: String) {
            let record = records[SyncKey(part: part, id: id)]
            XCTAssertTrue(record != nil && record?.into == nil, "\(what): \(part) \(id) is not there")
        }
        for record in records.values where !record.gone {
            switch record.part {
            case .passages: for id in record.ids("tagIds") ?? [] { points(.tags, id) }
            case .trainModes: for id in (record.ids("includeTagIds") ?? []) + (record.ids("excludeTagIds") ?? []) { points(.tags, id) }
            case .settings:
                if case .string(let id) = record.json["value"] {
                    if record.id == "swipe-tag-id" { points(.tags, id) }
                    if record.id == "active-train-mode-id" { points(.trainModes, id) }
                }
            default: break
            }
        }
        for test in tests { points(.passages, SyncTwins.home(SyncKey(part: .passages, id: test.passageId), records)) }
    }

    private func assertNoTwins(_ what: String, _ records: [SyncKey: SyncRecord]) throws {
        let live = records.values.filter { !$0.gone }
        let tags = try live.filter { $0.part == .tags }.map { TagNames.matchKey(try SyncForm.tag($0).name) }
        XCTAssertEqual(Set(tags).count, tags.count, "\(what): tags of one name")
        let passages = try live.filter { $0.part == .passages }.map { try SyncForm.passage($0, mine: nil) }
            .map { "\($0.translationId ?? "")|\($0.address)|\($0.text)" }
        XCTAssertEqual(Set(passages).count, passages.count, "\(what): passages of one text")
        let builtIn = try live.filter { $0.part == .trainModes }.filter { try SyncForm.trainMode($0).builtIn }
        XCTAssertLessThanOrEqual(builtIn.count, 1, "\(what): built-in modes")
    }
}

private final class StoryClock {
    var now: Int64 = 1_800_000_000_000
}

/// One phone: its own records, kept as the app keeps them, and what it knows of the account.
private final class StoryPhone {
    let number: Int
    private let clockOff: Int64
    private let clock: StoryClock
    private let random: SeededRandom
    var tags: [String: Tag] = [:]
    var passages: [String: Passage] = [:]
    var modes: [String: TrainMode] = [:]
    var settings: [String: (JsonValue, Int64)] = [:]
    var tests: [String: HistoryEntry] = [:]
    private var copies: [SyncLog: SyncCopies] = [.records: SyncCopies(log: .records), .history: SyncCopies(log: .history)]
    private var saved:
        (
            tags: [String: Tag], passages: [String: Passage], modes: [String: TrainMode], settings: [String: (JsonValue, Int64)],
            tests: [String: HistoryEntry]
        )?
    private var ids = 0

    private static let names = ["Church", "church", "Home", "Selected", "Обрані"]
    private static let texts = ["For God so loved the world", "The Lord is my shepherd"]

    init(number: Int, clockOff: Int64, clock: StoryClock, random: SeededRandom) {
        self.number = number
        self.clockOff = clockOff
        self.clock = clock
        self.random = random
        let builtIn = TrainMode(id: newId(), updatedAt: now(), name: "Default", builtIn: true)
        modes[builtIn.id] = builtIn
    }

    private func now() -> Int64 { clock.now + clockOff }

    private func newId() -> String {
        ids += 1
        return "p\(number)-\(ids)-\(random.nextInt(until: 1000))"
    }

    private func pick<T>(_ items: [T]) -> T? { items.isEmpty ? nil : items[random.nextInt(until: items.count)] }

    private func sortedLive<T>(_ map: [String: T], _ deleted: (T) -> Bool) -> [T] {
        map.keys.sorted().compactMap { map[$0] }.filter { !deleted($0) }
    }

    func change() throws {
        let passage = pick(sortedLive(passages) { $0.deleted })
        let liveTags = sortedLive(tags) { $0.deleted }
        let addresses = [
            try Address(book: 43, startChapter: 3, startVerse: 16), try Address(book: 43, startChapter: 3, startVerse: 17),
            try Address(book: 19, startChapter: 23, startVerse: 1, endChapter: 23, endVerse: 6),
        ]
        switch random.nextInt(until: 9) {
        case 0:
            let tag = Tag(id: newId(), updatedAt: now(), name: pick(Self.names) ?? "")
            tags[tag.id] = tag
        case 1:
            if var tag = pick(liveTags) {
                tag.name = pick(Self.names) ?? ""
                tag.updatedAt = now()
                tags[tag.id] = tag
            }
        case 2:
            let made = try Passage(
                id: newId(), updatedAt: now(), createdAt: now(), translationId: "kjv", address: pick(addresses) ?? addresses[0],
                text: pick(Self.texts) ?? "", tagIds: liveTags.filter { _ in random.nextBoolean() }.map(\.id)
            )
            passages[made.id] = made
        case 3:
            if let passage {
                passages[passage.id] = try Passage(
                    id: passage.id, updatedAt: now(), createdAt: passage.createdAt, translationId: passage.translationId,
                    address: passage.address, text: pick(Self.texts) ?? "", tagIds: passage.tagIds, level: passage.level,
                    maxLevel: passage.maxLevel, levelReachedAt: passage.levelReachedAt
                )
            }
        case 4:
            if var passage, let tag = pick(liveTags) {
                passage.tagIds = passage.tagIds.contains(tag.id) ? passage.tagIds.filter { $0 != tag.id } : passage.tagIds + [tag.id]
                passage.updatedAt = now()
                passages[passage.id] = passage
            }
        case 5, 6:
            if let passage { train(passage) }
        case 7:
            if var passage {
                passage.deleted = true
                passage.updatedAt = now()
                passages[passage.id] = passage
            }
        default:
            switch random.nextInt(until: 3) {
            case 0: settings["swipe-tag-id"] = (pick(liveTags).map { .string($0.id) } ?? .null, now())
            case 1: settings["appearance"] = (.string(pick(["light", "dark", "system"]) ?? ""), now())
            default:
                if var mode = pick(sortedLive(modes) { $0.deleted }) {
                    mode.includeTagIds = liveTags.filter { _ in random.nextInt(until: 3) == 0 }.map(\.id)
                    mode.updatedAt = now()
                    modes[mode.id] = mode
                    settings["active-train-mode-id"] = (.string(mode.id), now())
                }
            }
        }
    }

    private func train(_ passage: Passage) {
        let test = HistoryEntry(
            id: newId(), createdAt: now(), sessionId: "s", passageId: passage.id, level: .l10,
            tries: [TestTry(startedAt: now() - 1000, finishedAt: now())], question: TestQuestion(), errorCount: random.nextInt(until: 2)
        )
        tests[test.id] = test
        var trained = passage
        let level = PassageLevel.of(min(5, passage.level.rawValue + 1)) ?? passage.level
        trained.level = level
        trained.maxLevel = max(level, passage.maxLevel)
        trained.updatedAt = now()
        trained.levelReachedAt[level] = now()
        passages[passage.id] = trained
    }

    func backup() { saved = (tags, passages, modes, settings, tests) }

    /// The backup's records and tests come back; the copies of the account never do.
    func restore() {
        guard let saved else { return }
        (tags, passages, modes, settings, tests) = saved
        copies = [.records: SyncCopies(log: .records, start: .restoredBackup), .history: SyncCopies(log: .history, start: .restoredBackup)]
    }

    func records() -> [SyncKey: SyncRecord] {
        let copy = copies[.records]?.copies ?? [:]
        func kept(_ part: SyncPart, _ id: String) -> SyncRecord? { copy[SyncKey(part: part, id: id)]?.record }
        var all: [SyncRecord] = []
        all += tags.values.map { SyncForm.tag($0, copy: kept(.tags, $0.id)) }
        all += passages.values.map { SyncForm.passage($0, copy: kept(.passages, $0.id)) }
        all += modes.values.map { SyncForm.trainMode($0, copy: kept(.trainModes, $0.id)) }
        all += settings.compactMap { SyncForm.setting($0.key, value: $0.value.0, updatedAt: $0.value.1, copy: kept(.settings, $0.key)) }
        var keyed: [SyncKey: SyncRecord] = [:]
        for record in all { keyed[record.key] = record }
        return keyed
    }

    private func local(_ log: SyncLog) -> [SyncRecord] {
        log == .records ? Array(records().values) : tests.values.map(SyncForm.test)
    }

    private func write(_ records: [SyncRecord]) throws {
        for record in records {
            switch record.part {
            case .tags: tags[record.id] = try SyncForm.tag(record)
            case .passages: passages[record.id] = try SyncForm.passage(record, mine: passages[record.id])
            case .trainModes: modes[record.id] = try SyncForm.trainMode(record)
            case .settings: if let value = SyncForm.settingValue(record) { settings[record.id] = (value, record.updatedAt) }
            case .history: tests[record.id] = try SyncForm.test(record)
            }
        }
    }

    func sync(_ server: FakeSyncServer, loseAnAnswer: Bool) throws {
        for log in [SyncLog.records, .history] {
            if try !syncLog(server, log, loseAnAnswer) { return }
        }
    }

    /// One log until nothing is left to send; false when an answer was lost on the way.
    private func syncLog(_ server: FakeSyncServer, _ log: SyncLog, _ loseAnAnswer: Bool) throws -> Bool {
        var known = copies[log] ?? SyncCopies(log: log)
        for _ in 0..<50 {
            let changes = known.toSend(local(log)).prefix(4).map { SyncChange(mark: "m\(random.nextInt())", record: $0) }
            let answer = server.exchange(known.ask(Array(changes)))
            if loseAnAnswer && random.nextInt(until: 3) == 0 { return false }
            switch answer {
            case .taken(let upTo):
                known = known.taken(Array(changes), upTo: upTo)
                if known.toSend(local(log)).isEmpty {
                    copies[log] = known
                    return true
                }
            case .startOver:
                known = known.startOver()
            case .newer(let first):
                var pages = [first]
                while let last = pages.last, last.left > 0, case .newer(let next) = server.exchange(known.askPage(after: last.upTo)) {
                    pages.append(next)
                }
                if let joined = known.joined(pages, records: local(log), now: now()) {
                    try write(joined.written)
                    known = joined.copies
                } else {
                    known = known.startOver()
                }
            }
            copies[log] = known
        }
        XCTFail("phone \(number): the \(log) log never settled")
        return false
    }
}
