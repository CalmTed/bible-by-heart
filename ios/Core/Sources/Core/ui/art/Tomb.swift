/// The tomb in the rock for home: closed, the stone before the door, or open, the stone rolled
/// aside, light in the doorway and the linen left on the bench. On a day already trained it is
/// drawn in color with its shadow; on a day not trained yet only its outline is drawn, in the line
/// color given.
public enum Tomb {
    public static let width: Float = 284
    public static let height: Float = 200

    private typealias Shape = Artwork.Shape

    public static func of(open: Bool, trainedToday: Bool, lineColor: UInt32) -> Artwork {
        if trainedToday { return open ? coloredOpen : coloredClosed }
        return open ? outlineOpen(lineColor) : outlineClosed(lineColor)
    }

    /// The tomb stays still when it is tapped.
    public static func tapEffect(open: Bool, trainedToday: Bool, lineColor: UInt32) -> TapEffect {
        TapEffect(
            width: width, height: height, durationMs: 1, base: of(open: open, trainedToday: trainedToday, lineColor: lineColor), layers: [])
    }

    private static let coloredClosed = Artwork(
        width: width, height: height,
        shapes: [
            Shape(
                "M282 188C282 194.1 219.3 199 142 199C64.7 199 2 194.1 2 188C2 181.9 64.7 177 142 177C219.3 177 282 181.9 282 188Z",
                fill: .solid(0x1AA0_A0A0)),
            Shape(
                "M10 184L17 148L33 126L42 92L67 64L80 38L112 25L139 10L171 22L198 30L218 56L246 80L260 113L269 143L275 184Z",
                fill: .solid(0xFFA7_9A86)),
            Shape("M33 126L42 92L67 64L80 38L112 25L139 10L130 40L94 56L74 86L54 104Z", fill: .solid(0xFFBD_B19C)),
            Shape("M198 30L218 56L246 80L260 113L269 143L275 184L237 184L232 136L212 98L202 66Z", fill: .solid(0xFF8C_7F6C)),
            Shape("M48 100L59 107M130 40L148 46L154 60M180 52L188 74L198 79M30 156L44 150L52 160", stroke: 0xFF75_695A, strokeWidth: 2),
            Shape("M68 174V140C68 115.7 87.7 96 112 96C136.3 96 156 115.7 156 140V174Z", fill: .solid(0xFF75_695A)),
            Shape("M62 184L66 172H158L162 184Z", fill: .solid(0xFF8F_8371)),
            Shape(
                "M156 134C156 161.6 133.6 184 106 184C78.4 184 56 161.6 56 134C56 106.4 78.4 84 106 84C133.6 84 156 106.4 156 134Z",
                fill: .solid(0xFF6E_6252)),
            Shape(
                "M162 134C162 161.6 139.6 184 112 184C84.4 184 62 161.6 62 134C62 106.4 84.4 84 112 84C139.6 84 162 106.4 162 134Z",
                fill: .linear(x1: 80, y1: 96, x2: 146, y2: 174, colors: [0xFFCF_C4B0, 0xFFA9_9C87], offsets: [0, 1])),
            Shape(
                "M146.5 134C146.5 153.1 131.1 168.5 112 168.5C92.9 168.5 77.5 153.1 77.5 134C77.5 114.9 92.9 99.5 112 99.5C131.1 99.5 146.5 114.9 146.5 134Z",
                stroke: 0xFF8C_7F6C, strokeWidth: 2.5),
            Shape("M100 115L109 124L104 135M127 143L118 152", stroke: 0xFF8C_7F6C, strokeWidth: 2),
            Shape(
                "M22 186C21 179 18 175 14 172M22 186C22 178 24 173 28 169M22 186C24 181 28 178 32 177M262 187C261 181 258 177 254 175M262 187C263 179 266 175 270 172",
                stroke: 0xFF7E_9A4E, strokeWidth: 2.2),
        ]
    )

    private static let coloredOpen = Artwork(
        width: width, height: height,
        shapes: [
            Shape(
                "M282 188C282 194.1 219.3 199 142 199C64.7 199 2 194.1 2 188C2 181.9 64.7 177 142 177C219.3 177 282 181.9 282 188Z",
                fill: .solid(0x1AA0_A0A0)),
            Shape(
                "M10 184L17 148L33 126L42 92L67 64L80 38L112 25L139 10L171 22L198 30L218 56L246 80L260 113L269 143L275 184Z",
                fill: .solid(0xFFA7_9A86)),
            Shape("M33 126L42 92L67 64L80 38L112 25L139 10L130 40L94 56L74 86L54 104Z", fill: .solid(0xFFBD_B19C)),
            Shape("M198 30L218 56L246 80L260 113L269 143L275 184L237 184L232 136L212 98L202 66Z", fill: .solid(0xFF8C_7F6C)),
            Shape("M48 100L59 107M130 40L148 46L154 60M180 52L188 74L198 79M30 156L44 150L52 160", stroke: 0xFF75_695A, strokeWidth: 2),
            Shape("M68 174V140C68 115.7 87.7 96 112 96C136.3 96 156 115.7 156 140V174Z", fill: .solid(0xFF75_695A)),
            Shape("M62 184L66 172H158L162 184Z", fill: .solid(0xFF8F_8371)),
            Shape(
                "M79 172V140C79 121.8 93.8 107 112 107C130.2 107 145 121.8 145 140V172Z",
                fill: .linear(x1: 112, y1: 107, x2: 112, y2: 172, colors: [0xFFFF_E9A6, 0xFFFF_C95C, 0xFFE3_9A35], offsets: [0, 0.5, 1])),
            Shape("M79 172L90 157H134L145 172Z", fill: .solid(0xFFC9_8A36)),
            Shape("M92 157V143H132V157Z", fill: .solid(0xFF9A_7446)),
            Shape("M88 143L94 137H130L136 143Z", fill: .solid(0xFFB9_8F59)),
            Shape(
                "M98 139C97 134 102 132 107 133C112 130 120 131 123 134C127 134 129 137 127 139C128 144 126 149 123 152L119 149L116 153L112 147C107 144 101 143 98 139Z",
                fill: .solid(0xFFFF_FDF6)),
            Shape("M102 138C108 135 115 138 123 136M113 141C116 143 117 146 117 149", stroke: 0xFFD9_CDB8, strokeWidth: 1.5),
            Shape(
                "M254 134C254 161.6 231.6 184 204 184C176.4 184 154 161.6 154 134C154 106.4 176.4 84 204 84C231.6 84 254 106.4 254 134Z",
                fill: .solid(0xFF6E_6252)),
            Shape(
                "M260 134C260 161.6 237.6 184 210 184C182.4 184 160 161.6 160 134C160 106.4 182.4 84 210 84C237.6 84 260 106.4 260 134Z",
                fill: .linear(x1: 178, y1: 96, x2: 244, y2: 174, colors: [0xFFCF_C4B0, 0xFFA9_9C87], offsets: [0, 1])),
            Shape(
                "M244.5 134C244.5 153.1 229.1 168.5 210 168.5C190.9 168.5 175.5 153.1 175.5 134C175.5 114.9 190.9 99.5 210 99.5C229.1 99.5 244.5 114.9 244.5 134Z",
                stroke: 0xFF8C_7F6C, strokeWidth: 2.5),
            Shape("M198 115L207 124L202 135M225 143L216 152", stroke: 0xFF8C_7F6C, strokeWidth: 2),
            Shape(
                "M22 186C21 179 18 175 14 172M22 186C22 178 24 173 28 169M22 186C24 181 28 178 32 177M262 187C261 181 258 177 254 175M262 187C263 179 266 175 270 172",
                stroke: 0xFF7E_9A4E, strokeWidth: 2.2),
        ]
    )

    private static func outlineClosed(_ lineColor: UInt32) -> Artwork {
        Artwork(
            width: width, height: height,
            shapes: [
                Shape(
                    "M10 184L17 148L33 126L42 92L67 64L80 38L112 25L139 10L171 22L198 30L218 56L246 80L260 113L269 143L275 184L122 184M10 184L99 184M62 184L66 172L72 172M145 172L158 172L162 184",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape("M68 172L68 169M156 159L156 172", stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M162 134C162 161.6 139.6 184 112 184C84.4 184 62 161.6 62 134C62 106.4 84.4 84 112 84C139.6 84 162 106.4 162 134Z",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M105 184L102.4 183.9L99.8 183.7L97.2 183.4L94.6 182.9L92.1 182.3L89.5 181.6L87.1 180.7L84.7 179.7L82.3 178.6L80 177.3L77.8 175.9L75.6 174.5L73.5 172.9L71.5 171.2L69.6 169.4L67.8 167.5L66.1 165.5L64.5 163.4L63.1 161.2L61.7 159L60.4 156.7L59.3 154.3L58.3 151.9L57.4 149.5L56.7 146.9L56.1 144.4L55.6 141.8L55.3 139.2L55.1 136.6L55 134L55.1 131.4L55.3 128.8L55.6 126.2L56.1 123.6L56.7 121.1L57.4 118.5L58.3 116.1L59.3 113.7L60.4 111.3L61.7 109L63.1 106.8L64.5 104.6L66.1 102.5L67.8 100.5L69.6 98.6L71.5 96.8L73.5 95.1L75.6 93.5L77.8 92.1L80 90.7L82.3 89.4L84.7 88.3L87.1 87.3L89.5 86.4L92.1 85.7L94.6 85.1L97.2 84.6L99.8 84.3L102.4 84.1L105 84",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M146.5 134C146.5 153.1 131.1 168.5 112 168.5C92.9 168.5 77.5 153.1 77.5 134C77.5 114.9 92.9 99.5 112 99.5C131.1 99.5 146.5 114.9 146.5 134Z",
                    stroke: lineColor, strokeWidth: 1.6),
                Shape("M100 115L109 124L104 135M127 143L118 152", stroke: lineColor, strokeWidth: 1.6),
                Shape("M48 100L59 107M130 40L148 46L154 60M180 52L188 74L198 79M30 156L44 150L52 160", stroke: lineColor, strokeWidth: 1.6),
                Shape(
                    "M22 186C21 179 18 175 14 172M22 186C22 178 24 173 28 169M22 186C24 181 28 178 32 177M262 187C261 181 258 177 254 175M262 187C263 179 266 175 270 172",
                    stroke: lineColor, strokeWidth: 1.8),
            ]
        )
    }

    private static func outlineOpen(_ lineColor: UInt32) -> Artwork {
        Artwork(
            width: width, height: height,
            shapes: [
                Shape(
                    "M10 184L17 148L33 126L42 92L67 64L80 38L112 25L139 10L171 22L198 30L218 56L246 80L260 113L269 143L275 184L218 184M10 184L195 184M62 184L66 172L158 172L162 184",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M68 172L68 140L68.1 137L68.4 134L68.9 131.1L69.6 128.3L70.4 125.5L71.5 122.9L72.7 120.3L74 117.8L75.5 115.4L77.2 113.1L79 110.9L80.9 108.9L82.9 107L85.1 105.2L87.4 103.5L89.8 102L92.3 100.7L94.9 99.5L97.5 98.4L100.3 97.6L103.1 96.9L106 96.4L109 96.1L112 96L115 96.1L118 96.4L120.9 96.9L123.7 97.6L126.5 98.4L129.1 99.5L131.7 100.7L134.2 102L136.6 103.5L138.9 105.2L141.1 107L143.1 108.9L145 110.9L146.8 113.1L148.5 115.4L150 117.8L151.3 120.3M156 157L156 172M79 172L79 140L79.1 137.7L79.3 135.5L79.7 133.3L80.2 131.2L80.8 129.2L81.6 127.2L82.5 125.2L83.5 123.3L84.6 121.5L85.9 119.8L87.2 118.2L88.7 116.7L90.2 115.2L91.8 113.9L93.5 112.6L95.3 111.5L97.2 110.5L99.2 109.6L101.2 108.8L103.2 108.2L105.3 107.7L107.5 107.3L109.7 107.1L112 107L114.3 107.1L116.5 107.3L118.7 107.7L120.8 108.2L122.8 108.8L124.8 109.6L126.8 110.5L128.7 111.5L130.5 112.6L132.2 113.9L133.8 115.2L135.3 116.7L136.8 118.2L138.1 119.8L139.4 121.5L140.5 123.3L141.5 125.2L142.4 127.2L143.2 129.2L143.8 131.2L144.3 133.3L144.7 135.5L144.9 137.7L145 140L145 172",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M92 157V143H99M127 143H132V157M88 143L94 137H98M129 137H130L136 143H128M88 143H99M79 172L90 157H111M121 157H134L145 172",
                    stroke: lineColor, strokeWidth: 1.6),
                Shape(
                    "M98 139C97 134 102 132 107 133C112 130 120 131 123 134C127 134 129 137 127 139C128 144 126 149 123 152L119 149L116 153L112 147C107 144 101 143 98 139Z",
                    stroke: lineColor, strokeWidth: 1.8),
                Shape(
                    "M258 134C258 161.6 235.6 184 208 184C180.4 184 158 161.6 158 134C158 106.4 180.4 84 208 84C235.6 84 258 106.4 258 134Z",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M201 184L198.4 183.9L195.8 183.7L193.2 183.4L190.6 182.9L188.1 182.3L185.5 181.6L183.1 180.7L180.7 179.7L178.3 178.6L176 177.3L173.8 175.9L171.6 174.5L169.5 172.9L167.5 171.2L165.6 169.4L163.8 167.5L162.1 165.5L160.5 163.4L159.1 161.2L157.7 159L156.4 156.7L155.3 154.3L154.3 151.9L153.4 149.5L152.7 146.9L152.1 144.4L151.6 141.8L151.3 139.2L151.1 136.6L151 134L151.1 131.4L151.3 128.8L151.6 126.2L152.1 123.6L152.7 121.1L153.4 118.5L154.3 116.1L155.3 113.7L156.4 111.3L157.7 109L159.1 106.8L160.5 104.6L162.1 102.5L163.8 100.5L165.6 98.6L167.5 96.8L169.5 95.1L171.6 93.5L173.8 92.1L176 90.7L178.3 89.4L180.7 88.3L183.1 87.3L185.5 86.4L188.1 85.7L190.6 85.1L193.2 84.6L195.8 84.3L198.4 84.1L201 84",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M242.5 134C242.5 153.1 227.1 168.5 208 168.5C188.9 168.5 173.5 153.1 173.5 134C173.5 114.9 188.9 99.5 208 99.5C227.1 99.5 242.5 114.9 242.5 134Z",
                    stroke: lineColor, strokeWidth: 1.6),
                Shape("M196 115L205 124L200 135M223 143L214 152", stroke: lineColor, strokeWidth: 1.6),
                Shape("M48 100L59 107M130 40L148 46L154 60M180 52L188 74L198 79M30 156L44 150L52 160", stroke: lineColor, strokeWidth: 1.6),
                Shape(
                    "M22 186C21 179 18 175 14 172M22 186C22 178 24 173 28 169M22 186C24 181 28 178 32 177M262 187C261 181 258 177 254 175M262 187C263 179 266 175 270 172",
                    stroke: lineColor, strokeWidth: 1.8),
            ]
        )
    }
}
