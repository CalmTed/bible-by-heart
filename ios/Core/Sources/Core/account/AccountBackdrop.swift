/// The picture behind the account forms: a short accent stripe at the top left and two soft
/// bands of the surface color, one across the top right and one along the bottom. It is drawn in
/// the palette's colors, so both appearances get it. Units are a 360 by 720 canvas, stretched to
/// the screen.
public enum AccountBackdrop {
    private static let width: Float = 360
    private static let height: Float = 720

    public static func of(_ palette: Palette) -> Artwork {
        Artwork(
            width: width, height: height,
            shapes: [
                Artwork.Shape(
                    topStripe,
                    fill: .linear(
                        x1: 0, y1: 0, x2: 0, y2: stripeHeight,
                        colors: [withAlpha(palette.gradientTop, stripeAlphaTop), withAlpha(palette.gradientBottom, stripeAlphaBottom)],
                        offsets: [0, 1])),
                Artwork.Shape(topBand, fill: .solid(palette.surface)),
                Artwork.Shape(bottomBand, fill: .solid(palette.surface)),
            ])
    }

    private static func withAlpha(_ color: UInt32, _ alpha: UInt32) -> UInt32 { (color & 0x00FF_FFFF) | (alpha << 24) }

    private static let stripeHeight: Float = 34
    private static let stripeAlphaTop: UInt32 = 0xB0
    private static let stripeAlphaBottom: UInt32 = 0x60

    private static let topStripe = "M66 0H110L100 34H76Z"
    private static let topBand = "M118 0H360V40C290 58 196 46 118 0Z"
    private static let bottomBand = "M0 640C110 622 240 636 360 668V720H0Z"
}
