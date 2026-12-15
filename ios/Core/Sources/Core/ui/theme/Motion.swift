/// The springs every animation settles on, picked by the size of what moves, and the other
/// motion values. Equal to Android's; distances are in points where Android has dp.
public enum Motion {
    /// Small controls: fast, with a trace of overshoot.
    public static let quick = Spring(stiffness: 700, dampingRatio: 0.85)

    /// Cards and screens.
    public static let move = Spring(stiffness: 380, dampingRatio: 0.8)

    /// Large settles, with no overshoot.
    public static let gentle = Spring(stiffness: 200, dampingRatio: 1)

    /// How far a control sinks under a finger. Small on purpose: a press happens dozens of times
    /// a session, and any deeper reads as the control wobbling.
    public static let pressScale: Float = 0.96

    /// How far ahead a released drag looks along the finger's speed to pick where it settles, in seconds.
    public static let flingSeconds: Float = 0.25

    /// Past the last page or item a drag moves this many times less than the finger.
    public static let dragResistance: Float = 3

    /// How small an action behind a swiped row starts, growing to its size as it is uncovered.
    public static let revealScale: Float = 0.8

    /// How long the cells of a heatmap take to pop in, all together, in milliseconds. The cells start
    /// over the first `popInSpread` of it, and each takes the rest to grow past its size and settle.
    public static let popInMs: Float = 1100
    public static let popInSpread: Float = 0.65

    /// How much later each row of a heatmap starts popping in than the one above, in weeks.
    public static let popRowLag: Float = 0.35

    /// How far a popping cell grows past its size before it settles (a back-out curve's overshoot).
    public static let popOvershoot: Float = 1.7

    /// How fast a popping cell turns opaque: fully at 1 / `popFadeIn` of its pop.
    public static let popFadeIn: Float = 2.5

    /// Bars growing one after another: each grows over 1 / `growSpan` of the spring's way.
    public static let growSpan: Float = 1.6

    /// How far below its place a number's change starts as it rises in beside it, in points.
    public static let rise: Float = 18

    /// How long a screen's own motion waits for the screen to finish moving in, in milliseconds.
    public static let afterEnterMs: Int64 = 350

    /// How much later each part arriving in turn starts than the one before it, in milliseconds.
    public static let stepMs: Int64 = 90

    /// The welcome's opening: the picture rests in the middle of the screen, where the launch
    /// screen's icon stood, for `introHoldMs`, then settles into its place on the gentle spring,
    /// growing from `introStartScale` of its size; the words and then the buttons arrive in turn
    /// from `introWordsMs` after the hold, the buttons `introButtonsGapMs` after the last words.
    public static let introHoldMs: Int64 = 300
    public static let introStartScale: Float = 0.6
    public static let introWordsMs: Int64 = 150
    public static let introButtonsGapMs: Int64 = 150

    /// How much larger home's picture starts as home first shows, before it settles to its size.
    public static let pictureStartScale: Float = 1.12

    /// How long the first test's answers wait after the question shows, in milliseconds.
    public static let answersAfterMs: Int64 = 250

    /// How long a confetti piece flies, in seconds; it fades out over the last `confettiFade` of it.
    public static let confettiLife: Float = 2.2
    public static let confettiFade: Float = 0.35

    /// The fastest a confetti piece leaves, in points per second; each one leaves at a random share of it.
    public static let confettiSpeed: Float = 2200

    /// How fast confetti falls back, in points per second squared.
    public static let confettiGravity: Float = 1200

    /// How quickly the air slows confetti, per second: paper flutters down, it does not drop.
    public static let confettiDrag: Float = 2
}
