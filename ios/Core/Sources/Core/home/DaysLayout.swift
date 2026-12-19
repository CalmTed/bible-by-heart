/// Where `day` stands in the chart, in the chart's own points.
public struct DayBox: Hashable, Sendable {
    public let day: DayTotal
    public var left: Float
    public var top: Float
    public var right: Float
    public var bottom: Float

    public var width: Float { right - left }
    public var height: Float { bottom - top }
    public var midX: Float { (left + right) / 2 }
    public var midY: Float { (top + bottom) / 2 }
}

/// Where each of `shown`'s days stands in a chart `width` by `height` points, with names of days
/// `nameHeight` and numbers `numberHeight` high. Everything stands on the bottom, so on a tall
/// screen the room left is above it.
///
/// A week is a bar a day, as tall as its share of the biggest day, a day with nothing a low one.
/// A month is a heatmap with a row a week, this week the lowest, over the names of the days.
/// Several months are a heatmap with a column a week, as `Heatmap` draws it. A heatmap ends with
/// today; the bars name the whole week.
public struct DaysLayout: Sendable {
    private let form: DaysForm

    /// An empty day's bar: its number and the room around it.
    private let lowest: Float

    /// From one column to the next, a gap included.
    public let step: Float

    /// From one row of a heatmap to the next, a gap included.
    private let rowStep: Float

    /// Where the first column begins; a heatmap stands in the middle with its labels.
    public let left: Float

    /// Where the first row of a heatmap begins.
    public let top: Float

    /// Every day drawn, the oldest first; none while there is no room.
    public let boxes: [DayBox]

    /// The least height, in points, that still shows the form well.
    public let leastHeight: Float

    public init(_ shown: HomeDays, width: Float, height: Float, nameHeight: Float, numberHeight: Float) {
        let weeks = Float(shown.form.weeks)
        // Under the days of a week or a month: their names and the room above them.
        let nameRoom = nameHeight + Float(Metrics.spaceXS)
        form = shown.form
        lowest = numberHeight + 2 * Self.numberPad
        switch shown.form {
        case .week:
            step = width / Self.days
            rowStep = step
            left = 0
            top = 0
            leastHeight = nameRoom + lowest + Self.barSpread
        case .month:
            // Never narrower on a low screen, so the names under the columns stay apart.
            step = min(width / Self.days, Self.monthStep)
            rowStep = min(step, (height - nameRoom) / weeks)
            left = (width - Self.days * step) / 2
            top = height - nameRoom - weeks * rowStep
            leastHeight = nameRoom + weeks * Self.monthStepLeast
        case .months:
            step = min((width - Heatmap.labelWidth) / weeks, (height - Heatmap.monthsHeight) / Self.days, Self.monthsStep)
            rowStep = step
            left = (width + Heatmap.labelWidth - weeks * step) / 2
            top = height - Self.days * step
            leastHeight = Heatmap.monthsHeight + Self.days * Self.monthsStepLeast
        }
        if step <= 0 || rowStep <= 0 {
            boxes = []
        } else if shown.form == .week {
            boxes = Self.bars(shown, step: step, bottom: height - nameRoom, lowest: lowest)
        } else {
            boxes = Self.cells(shown, step: step, rowStep: rowStep, left: left, top: top)
        }
    }

    private static func bars(_ shown: HomeDays, step: Float, bottom: Float, lowest: Float) -> [DayBox] {
        let barWidth = min(step - Float(Metrics.spaceS), Self.barWidth)
        let tallest = min(bottom, barMax)
        if tallest <= 0 { return [] }
        let low = min(tallest, lowest)
        let most = shown.days.map(\.total).max() ?? 0
        return shown.days.enumerated().map { i, day in
            let share = most > 0 ? Float(day.total) / Float(most) : 0
            let x = step * Float(i) + (step - barWidth) / 2
            return DayBox(day: day, left: x, top: bottom - low - (tallest - low) * share, right: x + barWidth, bottom: bottom)
        }
    }

    private static func cells(_ shown: HomeDays, step: Float, rowStep: Float, left: Float, top: Float) -> [DayBox] {
        let gapX = step * (1 - Heatmap.cellShare) / 2
        let gapY = rowStep * (1 - Heatmap.cellShare) / 2
        return shown.days.filter { $0.date <= shown.today }.enumerated().map { i, day in
            let week = Float(i / Int(days))
            let weekday = Float(i % Int(days))
            let x = left + step * (shown.form == .month ? weekday : week)
            let y = top + rowStep * (shown.form == .month ? week : weekday)
            return DayBox(day: day, left: x + gapX, top: y + gapY, right: x + step - gapX, bottom: y + rowStep - gapY)
        }
    }

    /// Box `index` while the days grow in one after another, the whole growth `shown` of the way
    /// (see `Entrance.grown`): a bar rises from an empty day's height, a cell grows around its middle.
    public func grown(_ index: Int, _ shown: Float) -> DayBox {
        var box = boxes[index]
        let share = Entrance.grown(shown, index: index, count: boxes.count)
        if form != .week { return share < 1 ? Self.scaled(box, share) : box }
        let low = min(lowest, box.height)
        box.top = box.bottom - low - (box.height - low) * share
        return box
    }

    /// The trained day a touch at `x`, `y` means; nil for a day with nothing trained or no day.
    public func dayAt(_ x: Float, _ y: Float) -> DayTotal? {
        if x.isNaN || y.isNaN || boxes.isEmpty || x < left || y < top { return nil }
        let days = Int(Self.days)
        let column = Int((x - left) / step)
        let row = Int((y - top) / rowStep)
        let index: Int
        switch form {
        case .week: index = column
        case .month:
            if column >= days { return nil }
            index = row * days + column
        case .months:
            if row >= days { return nil }
            index = column * days + row
        }
        guard boxes.indices.contains(index), boxes[index].day.trained else { return nil }
        return boxes[index].day
    }

    /// `box` at `scale` of its size around its middle.
    public static func scaled(_ box: DayBox, _ scale: Float) -> DayBox {
        let halfWidth = box.width / 2 * scale
        let halfHeight = box.height / 2 * scale
        return DayBox(
            day: box.day, left: box.midX - halfWidth, top: box.midY - halfHeight, right: box.midX + halfWidth, bottom: box.midY + halfHeight
        )
    }

    /// The place `t` of the way from `from` to `to`, for the day of `to`.
    public static func between(_ from: DayBox, _ to: DayBox, _ t: Float) -> DayBox {
        func mix(_ a: Float, _ b: Float) -> Float { a + (b - a) * t }
        return DayBox(
            day: to.day, left: mix(from.left, to.left), top: mix(from.top, to.top), right: mix(from.right, to.right),
            bottom: mix(from.bottom, to.bottom))
    }

    /// A day's number as its bar shows it: thousands rounded to a "k", so it fits the bar.
    public static func number(_ total: Int) -> String {
        total < 1000 ? String(total) : "\(Int((Float(total) / 1000).rounded()))k"
    }

    private static let days: Float = 7

    /// The tallest a bar gets.
    private static let barMax: Float = 136

    /// The widest a bar gets; on a narrow screen it is narrower.
    private static let barWidth: Float = 32

    /// The least a full bar stands above an empty one, so a small screen still shows which days were bigger.
    private static let barSpread: Float = 40

    /// Room around the number inside its bar.
    public static let numberPad: Float = 4

    /// The most from one day of a month to the next, and the least from one week to the next.
    private static let monthStep: Float = 40
    private static let monthStepLeast: Float = 20

    /// The most and the least from one day of several months to the next.
    private static let monthsStep: Float = 28
    private static let monthsStepLeast: Float = 14
}
