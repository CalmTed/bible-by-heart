import Core
import UIKit

/// Fedir's messages on home, one card each, above everything else (see `HomeMessages`): its kind
/// over its text, and a cross that closes it for good. It asks `load` each time it comes into a
/// window and each time the app comes back, and shows a message from its start and takes it away
/// at its end by the phone's clock, also while home stays open. A closed message goes at once;
/// `close` keeps that it was closed. With nothing to show it has no height. `onChange` tells home
/// to lay out again.
@MainActor
final class HomeMessagesView: UIView {
    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private let load: (_ onLoaded: @escaping (KeptMessages) -> Void) -> Void
    private let close: (_ id: String) -> Void
    var onChange: () -> Void = {}

    private var kept = KeptMessages.none
    private var shownMessages: [ShownMessage] = []
    private var cards: [MessageCard] = []

    init(
        theme: Theme, clock: FrameClock, strings: Strings,
        load: @escaping (_ onLoaded: @escaping (KeptMessages) -> Void) -> Void,
        close: @escaping (_ id: String) -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.load = load
        self.close = close
        super.init(frame: .zero)
        NotificationCenter.default.addObserver(
            self, selector: #selector(ask), name: UIApplication.willEnterForegroundNotification, object: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { nil }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil {
            NSObject.cancelPreviousPerformRequests(withTarget: self, selector: #selector(render), object: nil)
        } else {
            ask()
        }
    }

    @objc private func ask() {
        guard window != nil else { return }
        load { [weak self] loaded in
            self?.kept = loaded
            self?.render()
        }
    }

    /// Shows the messages of this moment, and looks again when the next one begins or ends.
    @objc private func render() {
        let now = Storage.systemClock()
        let shown = kept.shown(now: now, language: strings.language)
        NSObject.cancelPreviousPerformRequests(withTarget: self, selector: #selector(render), object: nil)
        if window != nil, let next = kept.nextChange(now: now) {
            perform(#selector(render), with: nil, afterDelay: Double(min(next - now, Self.maxWait)) / 1000)
        }
        guard shown != shownMessages else { return }
        shownMessages = shown
        for card in cards { card.removeFromSuperview() }
        cards = shown.map { message in
            MessageCard(theme: theme, clock: clock, strings: strings, message: message) { [weak self] in
                self?.closeMessage(message.id)
            }
        }
        for card in cards { addSubview(card) }
        onChange()
    }

    private func closeMessage(_ id: String) {
        kept = kept.closing(id)
        close(id)
        render()
    }

    /// The height the cards take at `width`; 0 with none.
    func height(forWidth width: CGFloat) -> CGFloat {
        guard !cards.isEmpty else { return 0 }
        let gaps = CGFloat(cards.count - 1) * CGFloat(Metrics.spaceS)
        return cards.reduce(gaps) { $0 + $1.height(forWidth: width) }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        var y: CGFloat = 0
        for card in cards {
            let height = card.height(forWidth: bounds.width)
            card.frame = CGRect(x: 0, y: y, width: bounds.width, height: height)
            y += height + CGFloat(Metrics.spaceS)
        }
    }

    /// The longest wait before looking again, in ms, so a far end is not one long timer.
    private static let maxWait: Int64 = 6 * 60 * 60 * 1000
}

/// One message: its kind in its color, its text, and the cross in the top corner.
@MainActor
private final class MessageCard: UIView {
    private let kindLabel: Label
    private let text: Label
    private let cross: IconButton

    init(theme: Theme, clock: FrameClock, strings: Strings, message: ShownMessage, onClose: @escaping () -> Void) {
        let p = theme.palette
        let (kindName, kindColor): (String, UInt32) =
            switch message.kind {
            case .news: ("home_message_news", p.accent)
            case .problem: ("home_message_problem", p.attention)
            case .maintenance: ("home_message_maintenance", p.textSecond)
            }
        kindLabel = Label(theme: theme, style: .caption, text: strings(kindName), color: kindColor)
        text = Label(theme: theme, style: .body, text: message.text)
        text.numberOfLines = 0
        cross = IconButton(
            clock: clock,
            icon: ArtworkView(CloseIcon.of(p.textSecond), theme: theme, height: IconButton.icon),
            description: strings("home_message_close"),
            onPress: onClose
        )
        super.init(frame: .zero)
        theme.rounded(layer, color: p.surface, radius: Metrics.corner)
        for part in [kindLabel, text, cross] { addSubview(part) }
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { nil }

    private static let edge = CGFloat(Metrics.spaceL)
    private static let crossSide = CGFloat(IconButton.size)

    private func textWidth(_ width: CGFloat) -> CGFloat { max(width - Self.edge - Self.crossSide, 0) }

    func height(forWidth width: CGFloat) -> CGFloat {
        let fit = CGSize(width: textWidth(width), height: .greatestFiniteMagnitude)
        return Self.edge + kindLabel.sizeThatFits(fit).height + CGFloat(Metrics.spaceXS) + text.sizeThatFits(fit).height + Self.edge
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let width = textWidth(bounds.width)
        let fit = CGSize(width: width, height: .greatestFiniteMagnitude)
        let kindHeight = kindLabel.sizeThatFits(fit).height
        kindLabel.frame = CGRect(x: Self.edge, y: Self.edge, width: width, height: kindHeight)
        let textTop = kindLabel.frame.maxY + CGFloat(Metrics.spaceXS)
        text.frame = CGRect(x: Self.edge, y: textTop, width: width, height: text.sizeThatFits(fit).height)
        cross.frame = CGRect(x: bounds.width - Self.crossSide, y: 0, width: Self.crossSide, height: Self.crossSide)
    }
}
