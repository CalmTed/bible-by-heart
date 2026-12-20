/// The picture at the top of home: the manger in December, the crown of thorns from Palm
/// Sunday to Good Friday, the closed tomb on the Saturday, the open one in Easter week, the sword on
/// other days.
public enum HomePicture {
    /// The room the picture is drawn in is this many times as wide as it is high; each picture fits inside it.
    public static let ratio: Float = Manger.width / Manger.height

    /// Which picture a day shows; also tells whether the one on screen has to be redrawn.
    public enum Kind: CaseIterable, Sendable {
        case manger, crown, closedTomb, openTomb, sword
    }

    public static func kind(_ today: LocalDate) -> Kind {
        if today.month == 12 { return .manger }
        if Easter.isBeforeTomb(today) { return .crown }
        if Easter.isInTomb(today) { return .closedTomb }
        return Easter.isEasterWeek(today) ? .openTomb : .sword
    }

    /// `kind` in color when `trainedToday`, else only its outline in `lineColor`.
    public static func of(_ kind: Kind, trainedToday: Bool, lineColor: UInt32) -> Artwork {
        switch kind {
        case .manger: Manger.of(trainedToday: trainedToday, lineColor: lineColor)
        case .crown: CrownOfThorns.of(trainedToday: trainedToday, lineColor: lineColor)
        case .closedTomb: Tomb.of(open: false, trainedToday: trainedToday, lineColor: lineColor)
        case .openTomb: Tomb.of(open: true, trainedToday: trainedToday, lineColor: lineColor)
        case .sword: Sword.of(trainedToday: trainedToday, lineColor: lineColor)
        }
    }

    /// What plays when `kind` is tapped; it ends on the picture `of` gives.
    public static func tapEffect(_ kind: Kind, trainedToday: Bool, lineColor: UInt32) -> TapEffect {
        switch kind {
        case .manger: Manger.tapEffect(trainedToday: trainedToday, lineColor: lineColor)
        case .crown: CrownOfThorns.tapEffect(trainedToday: trainedToday, lineColor: lineColor)
        case .closedTomb: Tomb.tapEffect(open: false, trainedToday: trainedToday, lineColor: lineColor)
        case .openTomb: Tomb.tapEffect(open: true, trainedToday: trainedToday, lineColor: lineColor)
        case .sword: Sword.tapEffect(trainedToday: trainedToday, lineColor: lineColor)
        }
    }
}
