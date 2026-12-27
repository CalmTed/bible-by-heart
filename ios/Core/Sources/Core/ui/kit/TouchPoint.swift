/// Where the finger last touched a control, so what its press starts can start there. A press
/// with no finger (VoiceOver, a keyboard) starts in the control's middle.
public final class TouchPoint {
    private var x = Float.nan
    private var y = Float.nan

    public init() {}

    /// Takes in one touch's phase and position, in the points of a control of `width` by
    /// `height`. A finger lifted outside the control presses nothing, so its touch is forgotten.
    public func record(_ phase: PressTouch, x: Float, y: Float, width: Float, height: Float) {
        let inside = (0...width).contains(x) && (0...height).contains(y)
        switch phase {
        case .cancelled: forget()
        case .ended where !inside: forget()
        case .began, .moved, .ended:
            self.x = x
            self.y = y
        }
    }

    /// The point to start from on a control of `width` by `height`; once taken, the touch is forgotten.
    public func take(width: Float, height: Float) -> (x: Float, y: Float) {
        let point = x.isNaN ? (x: width / 2, y: height / 2) : (x: x, y: y)
        forget()
        return point
    }

    private func forget() {
        x = .nan
        y = .nan
    }
}
