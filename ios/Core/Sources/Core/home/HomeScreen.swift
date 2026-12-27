/// How big home's picture is: a share of the screen, so it is a picture on a small phone and not
/// a stamp on a wide screen, and the first to give up room on a short one. The screen draws it.
public enum HomeScreen {
    /// The picture's share of the screen's height.
    private static let logoShare: Float = 0.2

    /// The smallest the picture gets, in points, so on a short phone it is still a picture.
    private static let logoMin: Float = 96

    /// The widest the column around the picture gets, in points.
    private static let contentMax: Float = 560

    /// At least this much room beside the picture, in points.
    private static let logoSide: Float = 20

    /// Below this height, in points, the picture would be a stamp: it is left out instead.
    public static let logoGone: Float = 48

    /// How many times the picture is shrunk and the screen laid out again, at most.
    public static let shrinkTries = 4

    /// The picture's height on a screen of `width` by `height` pixels at `density` pixels per
    /// point: a fifth of the height, narrower than the column it stands in, never under `logoMin`.
    public static func logoHeight(_ width: Int, _ height: Int, density: Float) -> Int {
        let byWidth = (min(Float(width), contentMax * density) - logoSide * 2 * density) / HomePicture.ratio
        return Int(max(logoMin * density, min(Float(height) * logoShare, byWidth)))
    }

    /// The picture's height when the days trained got `chart` pixels and need `least`: the picture
    /// `logo` high gives up what they lack, and is left out (0) once under `gone`.
    public static func shrunkLogo(logo: Int, chart: Int, least: Int, gone: Int) -> Int {
        if chart >= least || logo == 0 { return logo }
        let shrunk = logo - (least - chart)
        return shrunk < gone ? 0 : shrunk
    }
}
