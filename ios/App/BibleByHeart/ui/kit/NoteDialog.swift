import Core
import UIKit

/// An explanation in a `Dialog`: `text` under the title, scrolling when it is long, then a button that closes it.
@MainActor
final class NoteDialog: Dialog {
    init(theme: Theme, clock: FrameClock, strings: Strings, title: String, text: String) {
        super.init(theme: theme, clock: clock, title: title)
        let note = Label(theme: theme, style: .body, text: text, color: theme.palette.textSecond)
        note.numberOfLines = 0
        card.addArrangedSubview(Self.edged(CappedScrollView(content: note)))
        let close = Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_close")) { [weak self] in self?.close() }
        card.addArrangedSubview(Self.edged(close, top: Metrics.spaceXL, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }
}
