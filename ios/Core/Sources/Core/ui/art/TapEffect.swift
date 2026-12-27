/// A short animation played when a home artwork is tapped, described as plain data so the same
/// description can be played on any platform.
///
/// While it plays, `base` is drawn in place of the still artwork, with `layers` drawn around it:
/// those marked `behind` under the base, the rest over it, in list order. Every layer is a whole
/// `Artwork` on the same canvas (`width` x `height`) that is moved, turned, scaled and faded as a
/// block. Time runs from 0 to 1 over `durationMs`; at 1 the picture must match the still artwork
/// again, so the player can switch back without a jump.
public struct TapEffect: Sendable {
    public let width: Float
    public let height: Float
    public let durationMs: Int
    public let base: Artwork
    public let layers: [Layer]

    public init(width: Float, height: Float, durationMs: Int, base: Artwork, layers: [Layer]) {
        self.width = width
        self.height = height
        self.durationMs = durationMs
        self.base = base
        self.layers = layers
    }

    /// One moving piece. Rotation (degrees, clockwise) and scale are applied about (`pivotX`,
    /// `pivotY`), then the piece is moved by (`x`, `y`); all in artwork units.
    public struct Layer: Sendable {
        public let art: Artwork
        public let pivotX: Float
        public let pivotY: Float
        public let behind: Bool
        public let alpha: Track
        public let x: Track
        public let y: Track
        public let rotation: Track
        public let scaleX: Track
        public let scaleY: Track

        public init(
            _ art: Artwork,
            pivotX: Float,
            pivotY: Float,
            behind: Bool = false,
            alpha: Track = .one,
            x: Track = .zero,
            y: Track = .zero,
            rotation: Track = .zero,
            scaleX: Track = .one,
            scaleY: Track = .one
        ) {
            self.art = art
            self.pivotX = pivotX
            self.pivotY = pivotY
            self.behind = behind
            self.alpha = alpha
            self.x = x
            self.y = y
            self.rotation = rotation
            self.scaleX = scaleX
            self.scaleY = scaleY
        }
    }

    /// A value over time. Before the first key it holds the first value, after the last the last.
    public struct Track: Sendable {
        private let keys: [Key]

        public init(_ keys: Key...) {
            self.keys = keys
        }

        public func at(_ t: Float) -> Float {
            guard let first = keys.first, let last = keys.last else { return 0 }
            if t <= first.t { return first.v }
            for i in 1..<keys.count {
                let b = keys[i]
                if t <= b.t {
                    let a = keys[i - 1]
                    let span = b.t - a.t
                    if span <= 0 { return b.v }
                    return a.v + (b.v - a.v) * b.ease.of((t - a.t) / span)
                }
            }
            return last.v
        }

        public static let zero = Track(Key(0, 0))
        public static let one = Track(Key(0, 1))
    }

    /// The value `v` reached at time `t`; `ease` shapes the way there from the previous key.
    public struct Key: Sendable {
        public let t: Float
        public let v: Float
        public let ease: Ease

        public init(_ t: Float, _ v: Float, _ ease: Ease = .inOut) {
            self.t = t
            self.v = v
            self.ease = ease
        }
    }

    /// Easing curves; the formulas are the contract for every platform that plays these effects.
    public enum Ease: CaseIterable, Sendable {
        case linear, `in`, out, inOut, outBack

        public func of(_ p: Float) -> Float {
            switch self {
            case .linear:
                return p
            case .in:
                return p * p * p
            case .out:
                let q = 1 - p
                return 1 - q * q * q
            case .inOut:
                if p < 0.5 { return 4 * p * p * p }
                let q = -2 * p + 2
                return 1 - q * q * q / 2
            case .outBack:
                let c1: Float = 1.70158
                let q = p - 1
                return 1 + (c1 + 1) * q * q * q + c1 * q * q
            }
        }
    }
}
