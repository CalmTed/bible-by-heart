/// The home's sword, the app's mark. On a day already trained it is drawn in color: a steel blade,
/// a wooden grip, a golden guard and pommel; on a day not trained yet only its outline is drawn,
/// in the line color given.
public enum Sword {
    public static let width: Float = 213
    public static let height: Float = 134

    private typealias Shape = Artwork.Shape
    private typealias Layer = TapEffect.Layer
    private typealias Track = TapEffect.Track
    private typealias Key = TapEffect.Key

    private static let blade =
        "M117.809 29.8019C103.671 45.0413 92.3238 67.4363 85.3999 77.3248L100.523 87.9144C107.447 78.0259 124.733 59.7894 133.514 40.7988C139.367 28.1408 145.502 7.58367 145.502 7.58367C145.502 7.58367 127.827 19.9779 117.809 29.8019Z"
    private static let grip =
        "M93.8323 96.2322L79.8721 86.4572C76.3224 95.2408 63.5804 109.724 63.5804 109.724L77.5406 119.499C77.5406 119.499 86.7925 102.572 93.8323 96.2322Z"
    private static let pommel =
        "M78.9174 120.463L62.2037 108.76C60.394 107.493 57.8999 107.933 56.6327 109.742L55.5193 111.333C54.2522 113.142 54.6919 115.636 56.5016 116.903L73.2153 128.607C75.0249 129.874 77.5191 129.434 78.7862 127.624L79.8997 126.034C81.1668 124.224 80.727 121.73 78.9174 120.463Z"
    private static let guardPath =
        "M105.972 91.7294L79.9513 73.5097C78.1417 72.2426 75.6475 72.6823 74.3804 74.492L72.8597 76.6639C71.5925 78.4735 72.0323 80.9677 73.842 82.2348L99.8625 100.455C101.672 101.722 104.166 101.282 105.433 99.4722L106.954 97.3003C108.221 95.4907 107.781 92.9965 105.972 91.7294Z"

    private static let gold = Artwork.Fill.linear(
        x1: 53.4741, y1: 84.0615, x2: 101.969, y2: 116.969,
        colors: [0xFF9D_9125, 0xFFD0_BD0F, 0xFFFF_F279],
        offsets: [0, 0.46949, 1]
    )

    public static func of(trainedToday: Bool, lineColor: UInt32) -> Artwork {
        trainedToday ? colored : outline(lineColor)
    }

    /// What plays when the artwork is tapped.
    public static func tapEffect(trainedToday: Bool, lineColor: UInt32) -> TapEffect {
        let layers: [Layer] = [
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape(
                                "M100 80L97.5 81.3L95.2 83.2L93.3 85.5L92 88L90.7 85.5L88.8 83.2L86.5 81.3L84 80L86.5 78.7L88.8 76.8L90.7 74.5L92 72L93.3 74.5L95.2 76.8L97.5 78.7Z",
                                fill: .solid(0xCCFF_E34D)),
                            Shape("M96.4 80L93.8 81.8L92 84.4L90.2 81.8L87.6 80L90.2 78.2L92 75.6L93.8 78.2Z", fill: .solid(0xFFFF_FFFF)),
                        ]
                        : [
                            Shape(
                                "M100 80L97.5 78.7L95.2 76.8L93.3 74.5L92 72L90.7 74.5L88.8 76.8L86.5 78.7L84 80L86.5 81.3L88.8 83.2L90.7 85.5L92 88L93.3 85.5L95.2 83.2L97.5 81.3Z",
                                stroke: lineColor, strokeWidth: 1.5)
                        ]
                ),
                pivotX: 92, pivotY: 80,
                alpha: Track(Key(0, 0), Key(0.06, 1, .out), Key(0.36, 1), Key(0.42, 0, .in)),
                x: Track(Key(0, 0), Key(0.04, 0), Key(0.4, 46.46)),
                y: Track(Key(0, 0), Key(0.04, 0), Key(0.4, -59.8))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape(
                                "M155.5 15L153.6 15.8L151.4 17.1L147.8 20.3L144.6 23.9L143.3 26.1L142.5 28L141.7 26.1L140.4 23.9L137.2 20.3L133.6 17.1L131.4 15.8L129.5 15L131.4 14.2L133.6 12.9L137.2 9.7L140.4 6.1L141.7 3.9L142.5 2L143.3 3.9L144.6 6.1L147.8 9.7L151.4 12.9L153.6 14.2Z",
                                fill: .solid(0xCCFF_E34D)),
                            Shape(
                                "M149.7 15L147.4 16.2L145.4 17.9L143.7 19.9L142.5 22.1L141.3 19.9L139.6 17.9L137.6 16.2L135.3 15L137.6 13.8L139.6 12.1L141.3 10.1L142.5 7.8L143.7 10.1L145.4 12.1L147.4 13.8Z",
                                fill: .solid(0xFFFF_FFFF)),
                        ]
                        : [
                            Shape(
                                "M155.5 15L153.6 14.2L151.4 12.9L147.8 9.7L144.6 6.1L143.3 3.9L142.5 2L141.7 3.9L140.4 6.1L137.2 9.7L133.6 12.9L131.4 14.2L129.5 15L131.4 15.8L133.6 17.1L137.2 20.3L140.4 23.9L141.7 26.1L142.5 28L143.3 26.1L144.6 23.9L147.8 20.3L151.4 17.1L153.6 15.8Z",
                                stroke: lineColor, strokeWidth: 1.5)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.36, 0), Key(0.42, 1, .out), Key(0.8, 0, .in)),
                rotation: Track(Key(0, 0), Key(0.36, 0), Key(0.82, 90, .out)),
                scaleX: Track(Key(0, 0), Key(0.36, 0), Key(0.5, 1.25, .outBack), Key(0.82, 0.2, .in)),
                scaleY: Track(Key(0, 0), Key(0.36, 0), Key(0.5, 1.25, .outBack), Key(0.82, 0.2, .in))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape(
                                "M146.5 15L144.8 17.3L142.5 19L140.2 17.3L138.5 15L140.2 12.7L142.5 11L144.8 12.7Z",
                                fill: .solid(0xFFFF_FFFF))
                        ]
                        : [
                            Shape(
                                "M146.5 15L144.8 12.7L142.5 11L140.2 12.7L138.5 15L140.2 17.3L142.5 19L144.8 17.3Z", stroke: lineColor,
                                strokeWidth: 1.2)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.4, 0), Key(0.44, 1, .out), Key(0.82, 0, .in)),
                x: Track(Key(0, 0), Key(0.4, 0), Key(0.82, -3.8203, .out)),
                y: Track(Key(0, 0), Key(0.4, 0), Key(0.82, -21.6658, .out)),
                scaleX: Track(Key(0, 1), Key(0.4, 1), Key(0.82, 0.3, .in)),
                scaleY: Track(Key(0, 1), Key(0.4, 1), Key(0.82, 0.3, .in))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape(
                                "M147.5 15L145.4 17.9L142.5 20L139.6 17.9L137.5 15L139.6 12.1L142.5 10L145.4 12.1Z",
                                fill: .solid(0xFFFF_F279))
                        ]
                        : [
                            Shape(
                                "M147.5 15L145.4 12.1L142.5 10L139.6 12.1L137.5 15L139.6 17.9L142.5 20L145.4 17.9Z", stroke: lineColor,
                                strokeWidth: 1.2)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.42, 0), Key(0.46, 1, .out), Key(0.84, 0, .in)),
                x: Track(Key(0, 0), Key(0.42, 0), Key(0.84, 14, .out)),
                y: Track(Key(0, 0), Key(0.42, 0), Key(0.84, -24.2487, .out)),
                scaleX: Track(Key(0, 1), Key(0.42, 1), Key(0.84, 0.3, .in)),
                scaleY: Track(Key(0, 1), Key(0.42, 1), Key(0.84, 0.3, .in))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape(
                                "M146.5 15L144.8 17.3L142.5 19L140.2 17.3L138.5 15L140.2 12.7L142.5 11L144.8 12.7Z",
                                fill: .solid(0xFFFF_FFFF))
                        ]
                        : [
                            Shape(
                                "M146.5 15L144.8 12.7L142.5 11L140.2 12.7L138.5 15L140.2 17.3L142.5 19L144.8 17.3Z", stroke: lineColor,
                                strokeWidth: 1.2)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.44, 0), Key(0.48, 1, .out), Key(0.86, 0, .in)),
                x: Track(Key(0, 0), Key(0.44, 0), Key(0.86, 22.5526, .out)),
                y: Track(Key(0, 0), Key(0.44, 0), Key(0.86, -8.2085, .out)),
                scaleX: Track(Key(0, 1), Key(0.44, 1), Key(0.86, 0.3, .in)),
                scaleY: Track(Key(0, 1), Key(0.44, 1), Key(0.86, 0.3, .in))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape("M146 15L144.5 17L142.5 18.5L140.5 17L139 15L140.5 13L142.5 11.5L144.5 13Z", fill: .solid(0xFFFF_F279))
                        ]
                        : [
                            Shape(
                                "M146 15L144.5 13L142.5 11.5L140.5 13L139 15L140.5 17L142.5 18.5L144.5 17Z", stroke: lineColor,
                                strokeWidth: 1.2)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.46, 0), Key(0.5, 1, .out), Key(0.88, 0, .in)),
                x: Track(Key(0, 0), Key(0.46, 0), Key(0.88, 16.9145, .out)),
                y: Track(Key(0, 0), Key(0.46, 0), Key(0.88, 6.1564, .out)),
                scaleX: Track(Key(0, 1), Key(0.46, 1), Key(0.88, 0.3, .in)),
                scaleY: Track(Key(0, 1), Key(0.46, 1), Key(0.88, 0.3, .in))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape("M146 15L144.5 17L142.5 18.5L140.5 17L139 15L140.5 13L142.5 11.5L144.5 13Z", fill: .solid(0xFFFF_FFFF))
                        ]
                        : [
                            Shape(
                                "M146 15L144.5 13L142.5 11.5L140.5 13L139 15L140.5 17L142.5 18.5L144.5 17Z", stroke: lineColor,
                                strokeWidth: 1.2)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.48, 0), Key(0.52, 1, .out), Key(0.9, 0, .in)),
                x: Track(Key(0, 0), Key(0.48, 0), Key(0.9, -12.2567, .out)),
                y: Track(Key(0, 0), Key(0.48, 0), Key(0.9, -10.2846, .out)),
                scaleX: Track(Key(0, 1), Key(0.48, 1), Key(0.9, 0.3, .in)),
                scaleY: Track(Key(0, 1), Key(0.48, 1), Key(0.9, 0.3, .in))
            ),
            Layer(
                art(
                    trainedToday
                        ? [
                            Shape(
                                "M145.5 15L144.2 16.7L142.5 18L140.8 16.7L139.5 15L140.8 13.3L142.5 12L144.2 13.3Z",
                                fill: .solid(0xFFFF_F279))
                        ]
                        : [
                            Shape(
                                "M145.5 15L144.2 13.3L142.5 12L140.8 13.3L139.5 15L140.8 16.7L142.5 18L144.2 16.7Z", stroke: lineColor,
                                strokeWidth: 1.2)
                        ]
                ),
                pivotX: 142.5, pivotY: 15,
                alpha: Track(Key(0, 0), Key(0.5, 0), Key(0.54, 1, .out), Key(0.92, 0, .in)),
                x: Track(Key(0, 0), Key(0.5, 0), Key(0.92, 26.0455, .out)),
                y: Track(Key(0, 0), Key(0.5, 0), Key(0.92, -21.8548, .out)),
                scaleX: Track(Key(0, 1), Key(0.5, 1), Key(0.92, 0.3, .in)),
                scaleY: Track(Key(0, 1), Key(0.5, 1), Key(0.92, 0.3, .in))
            ),
        ]
        return TapEffect(
            width: width, height: height, durationMs: 1300,
            base: of(trainedToday: trainedToday, lineColor: lineColor),
            layers: layers
        )
    }

    private static func art(_ shapes: [Shape]) -> Artwork { Artwork(width: width, height: height, shapes: shapes) }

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
            Shape(pommel, fill: gold),
            Shape(guardPath, fill: gold),
        ]
    )

    private static func outline(_ lineColor: UInt32) -> Artwork {
        Artwork(
            width: width, height: height,
            shapes: [blade, grip, pommel, guardPath].map { Shape($0, stroke: lineColor, strokeWidth: 2) }
        )
    }
}
