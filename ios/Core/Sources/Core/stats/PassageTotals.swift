/// The totals of one passage's training, for its screen.
///
/// `hardWords` and `mixedUpWith` come from the errors and are only for guidance (which words to
/// mark softly, which passage it is often mixed up with); how often is used for ranking and is
/// never shown as a count.
public struct PassageTotals: Hashable, Sendable {
    public static let mixedUpLimit = 10
    /// How many times a word slips, or an address is given in place of this one, before it counts as often.
    public static let often = 2
    /// The most words marked as slipping.
    public static let slippingMarked = 3

    public let timeMs: Int64
    public let tests: Int
    public let averageTestMs: Int64
    public let byLevel: [PassageLevel: LevelTotal]
    /// How often each word slipped, by its index in the passage; words that never slipped are left out.
    public let hardWords: [Int: Int]
    /// The addresses given in place of this one, most often first, at most `mixedUpLimit`.
    public let mixedUpWith: [Address]
    /// The address given most often in place of this one, once it was given at least `often`
    /// times; nil for none.
    public let oftenMixedUpWith: Address?

    /// The words that slip most, to mark softly: those that slipped at least `often` times, the
    /// `slippingMarked` that slipped most, a tie going to the word earlier in the passage.
    public func slipping() -> Set<Int> {
        let ranked = hardWords.filter { $0.value >= Self.often }
            .sorted { $0.value != $1.value ? $0.value > $1.value : $0.key < $1.key }
        return Set(ranked.prefix(Self.slippingMarked).map(\.key))
    }

    /// A test's time is all its tries (`HistoryEntry.timeMs`). A wrong address and a wrong passage
    /// picked in its place both count as a mix-up, the passage by its address; a deleted
    /// passage's address still counts, a passage no longer known adds nothing. Addresses that
    /// start on the same verse count as one, under the address given first.
    public static func of(_ passage: Passage, _ history: [HistoryEntry], _ passages: [Passage]) -> PassageTotals {
        let tests = history.filter { $0.passageId == passage.id }
        let timeMs = tests.reduce(Int64(0)) { $0 + $1.timeMs() }
        var addressOf: [String: Address] = [:]
        for known in passages { addressOf[known.id] = known.address }
        let given = tests.flatMap { test in test.wrongAddresses + test.wrongPassageIds.compactMap { addressOf[$0] } }
        let ranked = mostOften(given)
        var byLevel: [PassageLevel: LevelTotal] = [:]
        for level in PassageLevel.allCases {
            let atLevel = tests.filter { $0.level.passageLevel == level }
            byLevel[level] = LevelTotal(atLevel.count, atLevel.reduce(Int64(0)) { $0 + $1.timeMs() })
        }
        var hardWords: [Int: Int] = [:]
        for word in tests.flatMap(\.wrongWords) { hardWords[word.index, default: 0] += 1 }
        return PassageTotals(
            timeMs: timeMs,
            tests: tests.count,
            averageTestMs: tests.isEmpty ? 0 : timeMs / Int64(tests.count),
            byLevel: byLevel,
            hardWords: hardWords,
            mixedUpWith: ranked.prefix(mixedUpLimit).map { $0.address },
            oftenMixedUpWith: ranked.first.flatMap { $0.count >= often ? $0.address : nil }
        )
    }

    /// The addresses ranked by how often they were given, with how often, ties in the order first given.
    private static func mostOften(_ given: [Address]) -> [(address: Address, count: Int)] {
        var counted: [(address: Address, count: Int)] = []
        for address in given {
            if let at = counted.firstIndex(where: { $0.address.distance(to: address) == 0 }) {
                counted[at].count += 1
            } else {
                counted.append((address, 1))
            }
        }
        return PassageList.stable(counted) { $0.count > $1.count }
    }
}
