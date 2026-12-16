/// The home's sword, the app's mark. On a day already trained it is drawn in color: a steel blade,
/// a wooden grip, a golden guard and pommel; on a day not trained yet only its outline is drawn,
/// in the line color given.
public enum Sword {
    public static let width: Float = 213
    public static let height: Float = 134

    private static let blade = "M117.809 29.8019C103.671 45.0413 92.3238 67.4363 85.3999 77.3248L100.523 87.9144C107.447 78.0259 124.733 59.7894 133.514 40.7988C139.367 28.1408 145.502 7.58367 145.502 7.58367C145.502 7.58367 127.827 19.9779 117.809 29.8019Z"
    private static let grip = "M93.8323 96.2322L79.8721 86.4572C76.3224 95.2408 63.5804 109.724 63.5804 109.724L77.5406 119.499C77.5406 119.499 86.7925 102.572 93.8323 96.2322Z"
    private static let pommel = "M78.9174 120.463L62.2037 108.76C60.394 107.493 57.8999 107.933 56.6327 109.742L55.5193 111.333C54.2522 113.142 54.6919 115.636 56.5016 116.903L73.2153 128.607C75.0249 129.874 77.5191 129.434 78.7862 127.624L79.8997 126.034C81.1668 124.224 80.727 121.73 78.9174 120.463Z"
    private static let guardPath = "M105.972 91.7294L79.9513 73.5097C78.1417 72.2426 75.6475 72.6823 74.3804 74.492L72.8597 76.6639C71.5925 78.4735 72.0323 80.9677 73.842 82.2348L99.8625 100.455C101.672 101.722 104.166 101.282 105.433 99.4722L106.954 97.3003C108.221 95.4907 107.781 92.9965 105.972 91.7294Z"

    private static let gold = Artwork.Fill.linear(
        x1: 53.4741, y1: 84.0615, x2: 101.969, y2: 116.969,
        colors: [0xFF9D_9125, 0xFFD0_BD0F, 0xFFFF_F279],
        offsets: [0, 0.46949, 1]
    )

    public static func of(trainedToday: Bool, lineColor: UInt32) -> Artwork {
        trainedToday ? colored : outline(lineColor)
    }

    private static let colored = Artwork(
        width: width, height: height,
        shapes: [
            Artwork.Shape(
                blade,
                fill: .linear(
                    x1: 98.5049, y1: 36.1441, x2: 134.299, y2: 60.9688,
                    colors: [0xFF4B_4B4B, 0xFF8E_8E8E, 0xFFBE_BBBB, 0xFFEF_EFEF],
                    offsets: [0.00500457, 0.508468, 0.518023, 1]
                )
            ),
            Artwork.Shape(
                grip,
                fill: .linear(
                    x1: 63.2885, y1: 92.7213, x2: 90.4224, y2: 111.773,
                    colors: [0xFF9D_7D4D, 0xFF94_7648, 0xFF48_371E],
                    offsets: [0, 0.541346, 1]
                )
            ),
            Artwork.Shape(pommel, fill: gold),
            Artwork.Shape(guardPath, fill: gold),
        ]
    )

    private static func outline(_ lineColor: UInt32) -> Artwork {
        Artwork(
            width: width, height: height,
            shapes: [blade, grip, pommel, guardPath].map { Artwork.Shape($0, stroke: lineColor, strokeWidth: 2) }
        )
    }
}
