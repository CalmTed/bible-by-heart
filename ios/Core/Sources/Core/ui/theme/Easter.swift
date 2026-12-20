/// Easter by the Western date, and the days around it on which the app looks different.
public enum Easter {
    /// Easter Sunday of `year` in the Gregorian calendar, by the anonymous (Meeus) computation.
    public static func sunday(_ year: Int) -> LocalDate {
        let golden = year % 19
        let century = year / 100
        let ofCentury = year % 100
        let epact = (19 * golden + century - century / 4 - (century - (century + 8) / 25 + 1) / 3 + 15) % 30
        let toSunday = (32 + 2 * (century % 4) + 2 * (ofCentury / 4) - epact - ofCentury % 4) % 7
        let late = (golden + 11 * epact + 22 * toSunday) / 451
        let march = epact + toSunday - 7 * late + 114
        // The computation gives 22 March to 25 April, so the date always exists.
        return (try? LocalDate(year: year, month: march / 31, day: march % 31 + 1)) ?? .min
    }

    /// Whether `day` leads to the cross: Palm Sunday to Good Friday.
    public static func isBeforeTomb(_ day: LocalDate) -> Bool { (-7 ... -2).contains(fromSunday(day)) }

    /// Whether Jesus lies in the tomb on `day`: the Saturday before Easter.
    public static func isInTomb(_ day: LocalDate) -> Bool { fromSunday(day) == -1 }

    /// Whether red takes the amber's place on `day`: Good Friday and the Saturday after it.
    public static func isRed(_ day: LocalDate) -> Bool { (-2 ... -1).contains(fromSunday(day)) }

    /// Whether `day` is in Easter week: Easter Sunday to the Saturday after it.
    public static func isEasterWeek(_ day: LocalDate) -> Bool { (0...6).contains(fromSunday(day)) }

    /// How many days `day` is after Easter Sunday of its year; negative before it.
    private static func fromSunday(_ day: LocalDate) -> Int64 { day.epochDay - sunday(day.year).epochDay }
}
