/// The empty tomb for home in Easter week: the stone rolled aside, light in the doorway and the
/// linen left on the bench. On a day already trained it is drawn in color with its shadow; on a
/// day not trained yet only its outline is drawn, in the line color given.
public enum EmptyTomb {
    public static let width: Float = 320
    public static let height: Float = 200

    private typealias Shape = Artwork.Shape

    public static func of(trainedToday: Bool, lineColor: UInt32) -> Artwork {
        trainedToday ? colored : outline(lineColor)
    }

    /// The tomb stays still when it is tapped.
    public static func tapEffect(trainedToday: Bool, lineColor: UInt32) -> TapEffect {
        TapEffect(width: width, height: height, durationMs: 1, base: of(trainedToday: trainedToday, lineColor: lineColor), layers: [])
    }

    private static let colored = Artwork(
        width: width, height: height,
        shapes: [
            Shape(
                "M306 172C306 178.6 240.6 184 160 184C79.4 184 14 178.6 14 172C14 165.4 79.4 160 160 160C240.6 160 306 165.4 306 172Z",
                fill: .solid(0x1AA0_A0A0)),
            Shape(
                "M22 168L30 138L48 118L56 88L84 64L98 40L132 30L160 18L194 28L222 34L242 58L264 78L274 108L292 132L300 168Z",
                fill: .solid(0xFFA7_9A86)),
            Shape("M48 118L56 88L84 64L98 40L132 30L160 18L150 44L112 58L92 84L70 100Z", fill: .solid(0xFFBD_B19C)),
            Shape("M222 34L242 58L264 78L274 108L292 132L300 168L262 168L256 128L236 96L226 66Z", fill: .solid(0xFF8C_7F6C)),
            Shape(
                "M70 100L82 108M150 44L168 50L174 62M206 60L214 82L230 92M236 96L228 112M46 144L62 138L70 148", stroke: 0xFF75_695A,
                strokeWidth: 2),
            Shape(
                "M86 168V110C86 80 108 62 136 62C164 62 186 80 186 110V168H172V112C172 90 157 76 136 76C115 76 100 90 100 112V168Z",
                fill: .solid(0xFF75_695A)),
            Shape(
                "M100 168V112C100 90 115 76 136 76C157 76 172 90 172 112V168Z",
                fill: .linear(x1: 136, y1: 76, x2: 136, y2: 168, colors: [0xFFFF_E9A6, 0xFFFF_C95C, 0xFFE3_9A35], offsets: [0, 0.5, 1])),
            Shape("M100 168L112 152H160L172 168Z", fill: .solid(0xFFC9_8A36)),
            Shape("M112 152V138H160V152Z", fill: .solid(0xFF9A_7446)),
            Shape("M108 138L114 132H158L164 138Z", fill: .solid(0xFFB9_8F59)),
            Shape(
                "M122 134C121 129 126 127 131 128C136 125 144 126 147 129C151 129 153 132 151 134C152 139 150 144 147 147L143 144L140 148L136 142C131 139 125 138 122 134Z",
                fill: .solid(0xFFFF_FDF6)),
            Shape("M126 133C132 130 139 133 147 131M137 136C140 138 141 141 141 144", stroke: 0xFFD9_CDB8, strokeWidth: 1.5),
            Shape(
                "M259 130C259 152.6 241.1 171 219 171C196.9 171 179 152.6 179 130C179 107.4 196.9 89 219 89C241.1 89 259 107.4 259 130Z",
                fill: .solid(0xFF6E_6252)),
            Shape(
                "M266 130C266 152.6 248.1 171 226 171C203.9 171 186 152.6 186 130C186 107.4 203.9 89 226 89C248.1 89 266 107.4 266 130Z",
                fill: .linear(x1: 198, y1: 98, x2: 256, y2: 164, colors: [0xFFCF_C4B0, 0xFFA9_9C87], offsets: [0, 1])),
            Shape(
                "M253 130C253 145.5 240.9 158 226 158C211.1 158 199 145.5 199 130C199 114.5 211.1 102 226 102C240.9 102 253 114.5 253 130Z",
                stroke: 0xFF8C_7F6C, strokeWidth: 2.5),
            Shape("M214 112L222 120L218 130M240 138L232 146", stroke: 0xFF8C_7F6C, strokeWidth: 2),
            Shape(
                "M36 170C35 163 32 159 28 156M36 170C36 162 38 157 42 153M36 170C38 165 42 162 46 161M284 171C283 165 280 161 276 159M284 171C285 163 288 159 292 156",
                stroke: 0xFF7E_9A4E, strokeWidth: 2.2),
        ]
    )

    private static func outline(_ lineColor: UInt32) -> Artwork {
        Artwork(
            width: width, height: height,
            shapes: [
                Shape(
                    "M262.5 168H300L292 132L274 108L264 78L242 58L222 34L194 28L160 18L132 30L98 40L84 64L56 88L48 118L30 138L22 168H186",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M86 168V110C86 80 108 62 136 62C163 62 184 79 186 108M100 168V112C100 90 115 76 136 76C157 76 172 90 172 112V168",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M112 152V138H160V152M108 138L114 132H121M153 132H158L164 138H152M108 138H124M100 168L112 152H135M144 152H160L172 168",
                    stroke: lineColor, strokeWidth: 1.6),
                Shape(
                    "M122 134C121 129 126 127 131 128C136 125 144 126 147 129C151 129 153 132 151 134C152 139 150 144 147 147L143 144L140 148L136 142C131 139 125 138 122 134Z",
                    stroke: lineColor, strokeWidth: 1.8),
                Shape(
                    "M266 130C266 152.6 248.1 171 226 171C203.9 171 186 152.6 186 130C186 107.4 203.9 89 226 89C248.1 89 266 107.4 266 130Z",
                    stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M214.5 90.6C196.5 93 179 110.200 179 130C179 149.800 196.500 167 214.500 169.400", stroke: lineColor, strokeWidth: 2.2),
                Shape(
                    "M253 130C253 145.5 240.9 158 226 158C211.1 158 199 145.5 199 130C199 114.5 211.1 102 226 102C240.9 102 253 114.5 253 130Z",
                    stroke: lineColor, strokeWidth: 1.6),
                Shape("M214 112L222 120L218 130M240 138L232 146", stroke: lineColor, strokeWidth: 1.6),
                Shape("M70 100L82 108M150 44L168 50L174 62M206 60L214 82M46 144L62 138L70 148", stroke: lineColor, strokeWidth: 1.6),
                Shape(
                    "M36 170C35 163 32 159 28 156M36 170C36 162 38 157 42 153M36 170C38 165 42 162 46 161M284 171C283 165 280 161 276 159M284 171C285 163 288 159 292 156",
                    stroke: lineColor, strokeWidth: 1.8),
            ]
        )
    }
}
