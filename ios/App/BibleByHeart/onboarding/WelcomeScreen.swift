import Core
import UIKit

/// One line of the welcome: its `text` and the `icon` drawn in the accent color.
@MainActor
struct WelcomePoint {
    let text: String
    let icon: (UInt32) -> Artwork
}

/// A group of the welcome's lines under its `heading`.
@MainActor
struct WelcomeSection {
    let heading: String
    let points: [WelcomePoint]
}

/// The welcome a person with no passages sees: the sword in color, on the screen's own
/// background, over at most `pictureShare` of the screen's height, then an optional `title` and
/// `intro`, the `sections`, each a heading with its lines, and the ways on at the bottom. The
/// first action is the likely one and gets the filled button.
///
/// With `opening`, the first time the screen shows, the sword starts in the middle of the screen,
/// where the launch screen's icon stood, and settles into its place while the words and then the
/// buttons arrive one after another (see `Motion` and `WelcomeOpening`).
@MainActor
final class WelcomeScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let title: String?
    private let intro: String?
    private let sections: [WelcomeSection]
    let actions: [Action]

    private var allParts: [UIView] = []

    /// Whether the opening has played, or is playing, so it plays once.
    private var opened: Bool

    /// The sword on its way from the middle of the screen to its place.
    private var settling: AnimatedValue?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        opening: Bool,
        title: String?,
        intro: String?,
        sections: [WelcomeSection],
        actions: [Action]
    ) {
        self.theme = theme
        self.clock = clock
        opened = !opening
        self.title = title
        self.intro = intro
        self.sections = sections
        self.actions = actions
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let p = theme.palette
        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        let edge = CGFloat(Metrics.screenEdge)
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: CGFloat(TopInset.gap), leading: edge, bottom: CGFloat(BottomInset.gap), trailing: edge
        )

        let pictureHeight = UIScreen.main.bounds.height * Self.pictureShare - CGFloat(TopInset.gap)
        let sword = ArtworkView(Sword.of(trainedToday: true, lineColor: p.accent), theme: theme, height: Float(pictureHeight))
        let picture = UIView()
        // The opening starts the sword in the middle of the screen, outside its own room.
        picture.clipsToBounds = false
        sword.translatesAutoresizingMaskIntoConstraints = false
        picture.addSubview(sword)
        NSLayoutConstraint.activate([
            sword.topAnchor.constraint(equalTo: picture.topAnchor),
            sword.bottomAnchor.constraint(equalTo: picture.bottomAnchor),
            sword.leadingAnchor.constraint(equalTo: picture.leadingAnchor),
            sword.trailingAnchor.constraint(equalTo: picture.trailingAnchor),
            picture.heightAnchor.constraint(equalToConstant: pictureHeight),
        ])
        column.addArrangedSubview(picture)

        var words: [UIView] = []
        func add(_ view: UIView, after space: Float) {
            if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(space), after: last) }
            column.addArrangedSubview(view)
            words.append(view)
        }
        if let title { add(Label(theme: theme, style: .title, text: title), after: Metrics.spaceXXL) }
        if let intro { add(Label(theme: theme, style: .body, text: intro, color: p.textSecond), after: Metrics.spaceS) }
        for (i, section) in sections.enumerated() {
            let heading = Label(theme: theme, style: .overline, text: section.heading, color: p.accent)
            heading.accessibilityTraits = .header
            add(heading, after: i == 0 && title == nil ? Metrics.spaceXXL : Metrics.spaceXL)
            for item in section.points { add(point(item, theme: theme), after: Metrics.spaceM) }
        }

        // The room the words leave goes above the buttons, so they stay low, near the thumb.
        let room = UIView()
        room.setContentHuggingPriority(.defaultLow, for: .vertical)
        column.addArrangedSubview(room)
        var buttons: [UIView] = []
        for (i, action) in actions.enumerated() {
            let button = Button(theme: theme, clock: clock, kind: i == 0 ? .primary : .secondary, title: action.label, onPress: action.run)
            column.setCustomSpacing(
                CGFloat(i == 0 ? Metrics.spaceXXL : Metrics.spaceM), after: column.arrangedSubviews[column.arrangedSubviews.count - 1])
            column.addArrangedSubview(button)
            buttons.append(button)
        }
        allParts = column.arrangedSubviews

        let scroll = UIScrollView()
        scroll.restorationIdentifier = "welcome"
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.alwaysBounceVertical = false
        column.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(column)
        let content = scroll.contentLayoutGuide
        let frame = scroll.frameLayoutGuide
        // The column fills the screen's height at least, so its room pushes the buttons down.
        let fill = column.heightAnchor.constraint(greaterThanOrEqualTo: frame.heightAnchor)
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: content.topAnchor),
            column.bottomAnchor.constraint(equalTo: content.bottomAnchor),
            column.leadingAnchor.constraint(equalTo: content.leadingAnchor),
            column.trailingAnchor.constraint(equalTo: content.trailingAnchor),
            column.widthAnchor.constraint(equalTo: frame.widthAnchor),
            fill,
        ])

        let root = OpeningView()
        root.backgroundColor = theme.color(p.background)
        scroll.translatesAutoresizingMaskIntoConstraints = false
        root.addSubview(scroll)
        // The buttons stay above the home indicator; the content scrolls out of sight at the
        // status bar, never under it.
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: root.safeAreaLayoutGuide.topAnchor),
            scroll.bottomAnchor.constraint(equalTo: root.safeAreaLayoutGuide.bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: root.trailingAnchor),
        ])
        if !opened {
            opened = true
            guard Entrance.moves else { return root }
            (words + buttons).forEach { $0.alpha = 0 }
            root.onFirstLayout = { [weak self] in
                self?.open(sword, words: words, buttons: buttons)
            }
        }
        return root
    }

    override func parts() -> [UIView] { allParts }

    /// Plays the opening: `sword` from the middle of the screen to its place, then `words` and
    /// then `buttons` arriving in turn.
    private func open(_ sword: UIView, words: [UIView], buttons: [UIView]) {
        let from = middleOffset(sword)
        let place = { [weak sword] (at: Float) in
            let scale = CGFloat(Motion.introStartScale + (1 - Motion.introStartScale) * at)
            sword?.transform = CGAffineTransform(translationX: 0, y: CGFloat(1 - at) * from).scaledBy(x: scale, y: scale)
        }
        place(0)
        let settling = AnimatedValue(clock: clock, initial: 0, threshold: 0.001, onChange: place)
        self.settling = settling
        Later.run(afterMs: Motion.introHoldMs) { [weak self] in
            self?.settling?.animateTo(1, spring: Motion.gentle) { self?.settling = nil }
        }
        Entrance.inTurn(words, clock: clock, delayMs: WelcomeOpening.wordsAfter())
        Entrance.inTurn(buttons, clock: clock, delayMs: WelcomeOpening.buttonsAfter(words.count))
    }

    /// How far `sword` is above the middle of the window, in points: where its opening starts.
    private func middleOffset(_ sword: UIView) -> CGFloat {
        guard let window = sword.window, let holder = sword.superview else { return 0 }
        let center = holder.convert(sword.center, to: window)
        return window.bounds.height / 2 - center.y
    }

    /// One point: its icon, then its text beside it.
    private func point(_ item: WelcomePoint, theme: Theme) -> UIView {
        let icon = ArtworkView(item.icon(theme.palette.accent), theme: theme, height: Self.iconSize)
        icon.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            icon.widthAnchor.constraint(equalToConstant: CGFloat(Self.iconSize)),
            icon.heightAnchor.constraint(equalToConstant: CGFloat(Self.iconSize)),
        ])
        let row = UIStackView(arrangedSubviews: [icon, Label(theme: theme, style: .body, text: item.text)])
        row.axis = .horizontal
        row.alignment = .center
        row.spacing = CGFloat(Metrics.spaceM)
        return row
    }

    private static let iconSize: Float = 24

    /// The share of the screen's height the picture takes at most, counted from the top.
    private static let pictureShare: CGFloat = 0.22
}

/// The welcome's root view: it tells once when it is first laid out in a window, where the
/// sword's place on the screen is known.
@MainActor
private final class OpeningView: UIView {
    var onFirstLayout: (() -> Void)?

    override func layoutSubviews() {
        super.layoutSubviews()
        guard window != nil, let first = onFirstLayout else { return }
        onFirstLayout = nil
        // The sword is placed inside the scroll view, laid out only after this view.
        subviews.forEach { $0.layoutIfNeeded() }
        first()
    }
}
