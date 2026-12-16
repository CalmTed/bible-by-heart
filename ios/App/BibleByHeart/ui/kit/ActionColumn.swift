import Core
import UIKit

/// A screen's scrolling column with little content and no picture: the content stands in the
/// middle of the screen and the action buttons at the bottom, in thumb reach, also when the
/// content is short. A long content pushes the buttons down and scrolls. The column ends
/// `BottomInset.gap` above the home indicator, or above the keyboard while it is open, and scrolls
/// out of sight at the status bar. A button not for the typing gives its room up while the
/// keyboard is open. A backdrop picture can stand behind it all, stretched to the screen.
@MainActor
final class ActionColumn: UIView {
    /// Above the first action button.
    static let firstActionSpace = Metrics.spaceXL

    private let column = UIStackView()

    /// The room above the content, as large as the room below it, so the content stands in the middle.
    private let lead = UIView()
    private let gap = UIView()

    /// Holds the column's bottom above the home indicator, or the keyboard while it is open.
    private var bottom: NSLayoutConstraint?
    private var keyboardRoom: KeyboardRoom?
    private var keyboard: CGFloat = 0

    /// The buttons not for the typing, gone while the keyboard is open.
    private var underKeyboard: [UIView] = []
    private var backdrop: UIView?

    init(theme: Theme, restorationId: String) {
        super.init(frame: .zero)
        backgroundColor = theme.color(theme.palette.background)
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        let edge = CGFloat(Metrics.screenEdge)
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: CGFloat(TopInset.gap), leading: edge, bottom: CGFloat(BottomInset.gap), trailing: edge
        )
        for room in [lead, gap] {
            room.setContentHuggingPriority(.defaultLow, for: .vertical)
            column.addArrangedSubview(room)
        }
        lead.heightAnchor.constraint(equalTo: gap.heightAnchor).isActive = true

        let scroll = UIScrollView()
        scroll.restorationIdentifier = restorationId
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.alwaysBounceVertical = false
        column.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(column)
        let content = scroll.contentLayoutGuide
        let frame = scroll.frameLayoutGuide
        scroll.translatesAutoresizingMaskIntoConstraints = false
        addSubview(scroll)
        // No taller than the screen unless the content needs it.
        let fitted = column.heightAnchor.constraint(equalTo: frame.heightAnchor)
        fitted.priority = .defaultLow
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: content.topAnchor),
            column.bottomAnchor.constraint(equalTo: content.bottomAnchor),
            column.leadingAnchor.constraint(equalTo: content.leadingAnchor),
            column.trailingAnchor.constraint(equalTo: content.trailingAnchor),
            column.widthAnchor.constraint(equalTo: frame.widthAnchor),
            // The column fills the screen's height at least, so its rooms push the buttons down.
            column.heightAnchor.constraint(greaterThanOrEqualTo: frame.heightAnchor),
            fitted,
            scroll.topAnchor.constraint(equalTo: safeAreaLayoutGuide.topAnchor),
            scroll.leadingAnchor.constraint(equalTo: leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
        let bottom = scroll.bottomAnchor.constraint(equalTo: bottomAnchor)
        bottom.isActive = true
        self.bottom = bottom
        keyboardRoom = KeyboardRoom(self) { [weak self] room in
            guard let self else { return }
            keyboard = room
            for view in underKeyboard { view.isHidden = room > 0 }
            placeBottom()
            layoutIfNeeded()
        }
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        placeBottom()
    }

    private func placeBottom() {
        bottom?.constant = -max(keyboard, safeAreaInsets.bottom)
    }

    /// Paints `artwork` behind the whole column, over the background color, stretched to the
    /// screen. It does not scroll.
    func setBackdrop(_ artwork: Artwork, theme: Theme) {
        backdrop?.removeFromSuperview()
        let view = StretchedArtwork(ArtworkPainter(artwork, theme: theme), width: artwork.width, height: artwork.height)
        view.frame = bounds
        view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        insertSubview(view, at: 0)
        backdrop = view
    }

    required init?(coder: NSCoder) { nil }

    /// Adds `view` at the end of the content, `top` points below what is above it.
    func addContent(_ view: UIView, top: Float = 0) {
        insert(view, at: column.arrangedSubviews.firstIndex(of: gap) ?? column.arrangedSubviews.count, top: top)
    }

    /// Adds `view` under the buttons already there; the first one sits `top` points below what is above it.
    func addAction(_ view: UIView, top: Float) {
        insert(view, at: column.arrangedSubviews.count, top: top)
    }

    /// Adds `view` as `addAction` does, gone while the keyboard is open: it is not for the typing.
    func addActionUnderKeyboard(_ view: UIView, top: Float) {
        underKeyboard.append(view)
        view.isHidden = keyboard > 0
        addAction(view, top: top)
    }

    /// The column's content and buttons, top to bottom, for the screen's parts.
    func parts() -> [UIView] {
        column.arrangedSubviews.filter { $0 !== lead && $0 !== gap }
    }

    private func insert(_ view: UIView, at index: Int, top: Float) {
        column.insertArrangedSubview(view, at: index)
        if index > 0 { column.setCustomSpacing(CGFloat(top), after: column.arrangedSubviews[index - 1]) }
    }
}

/// An artwork stretched to fill its view in both directions.
@MainActor
private final class StretchedArtwork: UIView {
    private let painter: ArtworkPainter
    private let width: Float
    private let height: Float

    init(_ painter: ArtworkPainter, width: Float, height: Float) {
        self.painter = painter
        self.width = width
        self.height = height
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isUserInteractionEnabled = false
        isAccessibilityElement = false
    }

    required init?(coder: NSCoder) { nil }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        context.saveGState()
        context.scaleBy(x: bounds.width / CGFloat(width), y: bounds.height / CGFloat(height))
        painter.draw(in: context)
        context.restoreGState()
    }
}
