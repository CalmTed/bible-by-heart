/// Where the days of one month stand in the calendar: seven to a row from Monday. The screen
/// draws them.
public enum MonthDays {
    public static let week = 7

    /// The most rows a month takes.
    public static let mostRows = 6

    /// A day's pill height, in points.
    public static let dayHeight: Float = 48

    /// How many days of the first row come before `month`'s first day, Monday first.
    public static func offset(_ month: YearMonth) -> Int { month.atDay(1).dayOfWeek - 1 }

    /// How many rows `month` takes.
    public static func rows(_ month: YearMonth) -> Int { (offset(month) + month.length + week - 1) / week }

    /// The row and column of `month`'s day `number`, from 1.
    public static func cell(_ month: YearMonth, _ number: Int) -> (row: Int, column: Int) {
        let cell = offset(month) + number - 1
        return (cell / week, cell % week)
    }

    /// The days of `month` with a test in `time`.
    public static func trainedDays(_ month: YearMonth, _ time: TrainedTime) -> [LocalDate] { month.days.filter(time.trained) }
}
