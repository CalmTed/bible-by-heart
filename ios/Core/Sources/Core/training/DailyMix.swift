import Foundation

/// A passage's turn in a daily session: whether it is `due`, whether it was ever `trained`, how
/// much of its rest has `restPassed` since it was last trained, and its recent `slips`, used
/// inside only.
public struct Turn: Hashable, Sendable {
    public let due: Bool
    public let trained: Bool
    public let restPassed: Double
    public let slips: Int

    public init(due: Bool, trained: Bool, restPassed: Double, slips: Int) {
        self.due = due
        self.trained = trained
        self.restPassed = restPassed
        self.slips = slips
    }

    /// A passage never trained: due, after the trained ones that are.
    public static let never = Turn(due: true, trained: false, restPassed: 0, slips: 0)
}

/// The passages a daily session takes: the due ones, the weakest first, mixed with some not due
/// yet, those nearest their turn first, so a session is never a list of failures alone. A
/// passage is due when its rest is over (`SpacedGap`), or its own days are when it is repeated
/// every so many days (`RepeatEvery`).
public enum DailyMix {
    /// The share of a session kept for passages not due yet, when there are any.
    public static let notDueShare = 0.3

    /// How many of a passage's latest tests count its slips: how many of them had any error.
    public static let recentTests = 5

    /// The turn of each of `passages` at `now` in `zone`, from its tests `outcomes`, when it was
    /// `lastTrainedAt` and its recent `slips`, by passage id.
    public static func turns(
        _ passages: [Passage],
        outcomes: [String: [TestOutcome]],
        lastTrainedAt: [String: Int64],
        slips: [String: Int],
        now: Int64,
        zone: TimeZone
    ) -> [String: Turn] {
        let today = LocalDate.of(now, in: zone)
        var turns: [String: Turn] = [:]
        for passage in passages {
            turns[passage.id] = turn(
                passage, SpacedGap.of(outcomes[passage.id] ?? [], zone), lastTrainedAt[passage.id], slips[passage.id] ?? 0, now, today
            )
        }
        return turns
    }

    /// The turn of `passage`, its `standing` in the rests (nil for never trained), last trained at
    /// `lastTrainedAt`, with recent `slips`, at `now` on `today`.
    public static func turn(
        _ passage: Passage,
        _ standing: SpacedGap.Standing?,
        _ lastTrainedAt: Int64?,
        _ slips: Int,
        _ now: Int64,
        _ today: LocalDate
    ) -> Turn {
        let own = RepeatEvery.days(passage)
        if let own, standing != nil || lastTrainedAt != nil {
            let lastDay = standing?.lastDay ?? today
            return Turn(
                due: RepeatEvery.due(passage, lastTrainedAt, now), trained: true,
                restPassed: Double(today.epochDay - lastDay.epochDay) / Double(own), slips: slips
            )
        }
        guard own == nil, let standing else { return .never }
        return Turn(due: standing.dueOn(today), trained: true, restPassed: standing.sinceTrained(today), slips: slips)
    }

    /// The first `count` of `passages` for a session, by their `turns` (a passage missing there
    /// is `Turn.never`): the due ones trained before, most slips first, then most overdue; then
    /// those never trained, in the order given; about `notDueShare` of the session kept for those
    /// not due, the longest untrained for their rest first, and filled from either side when the
    /// other runs short.
    public static func order(_ passages: [Passage], _ count: Int, _ turns: [String: Turn]) -> [Passage] {
        let turnOf = { (passage: Passage) in turns[passage.id] ?? .never }
        let due = passages.filter { turnOf($0).due }
        let notDue = passages.filter { !turnOf($0).due }
        let dueFirst = PassageList.stable(due) { a, b in
            let first = turnOf(a)
            let second = turnOf(b)
            if first.trained != second.trained { return first.trained }
            if first.slips != second.slips { return first.slips > second.slips }
            return first.restPassed > second.restPassed
        }
        let nearestFirst = PassageList.stable(notDue) { turnOf($0).restPassed > turnOf($1).restPassed }
        let keptForNotDue = min(Int((Double(count) * notDueShare).rounded()), nearestFirst.count)
        let fromDue = min(dueFirst.count, count - keptForNotDue)
        let fromNotDue = min(nearestFirst.count, count - fromDue)
        return Array(dueFirst.prefix(fromDue)) + Array(nearestFirst.prefix(fromNotDue))
    }
}
