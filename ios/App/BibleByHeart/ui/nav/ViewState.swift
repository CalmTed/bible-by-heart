import Core
import UIKit

/// The state of a screen's views that the person made and would miss after the app was ended:
/// the scroll position of a scroll view and the text of a text field or text view. Only views
/// with a `restorationIdentifier` take part, the way Android keeps the state of views with ids.
@MainActor
enum ViewState {
    static func save(_ root: UIView) -> JsonObject {
        var out = JsonObject()
        visit(root) { id, view in
            if let field = view as? UITextField {
                out[id] = .string(field.text ?? "")
            } else if let text = view as? UITextView {
                out[id] = .string(text.text ?? "")
            } else if let scroll = view as? UIScrollView {
                out[id] = .array([.decimal(Double(scroll.contentOffset.x)), .decimal(Double(scroll.contentOffset.y))])
            }
        }
        return out
    }

    /// Gives the views under `root` what `save` wrote; a scroll position past the content's end
    /// stops at the end.
    static func restore(_ saved: JsonObject, in root: UIView) {
        visit(root) { id, view in
            guard let value = saved[id] else { return }
            if let field = view as? UITextField, case .string(let text) = value {
                field.text = text
                // The screen hears restored text the way it hears typed text.
                field.sendActions(for: .editingChanged)
            } else if let textView = view as? UITextView, case .string(let text) = value {
                textView.text = text
                textView.delegate?.textViewDidChange?(textView)
            } else if let scroll = view as? UIScrollView, case .array(let xy) = value, xy.count == 2 {
                let x = number(xy[0])
                let y = number(xy[1])
                let inset = scroll.adjustedContentInset
                let maxX = max(scroll.contentSize.width + inset.right - scroll.bounds.width, -inset.left)
                let maxY = max(scroll.contentSize.height + inset.bottom - scroll.bounds.height, -inset.top)
                scroll.contentOffset = CGPoint(x: min(max(x, -inset.left), maxX), y: min(max(y, -inset.top), maxY))
            }
        }
    }

    private static func visit(_ view: UIView, _ action: (String, UIView) -> Void) {
        if let id = view.restorationIdentifier { action(id, view) }
        for child in view.subviews { visit(child, action) }
    }

    private static func number(_ value: JsonValue) -> CGFloat {
        switch value {
        case .decimal(let d): CGFloat(d)
        case .integer(let i): CGFloat(i)
        default: 0
        }
    }
}
