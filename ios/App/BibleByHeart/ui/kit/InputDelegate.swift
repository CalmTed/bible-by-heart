import UIKit

/// The delegate of one `Input`: the return key runs `onReturn`, and the field takes at most
/// `maxUnits` UTF-16 units. The field holds its delegate only weakly: its owner keeps this one.
@MainActor
final class InputDelegate: NSObject, UITextFieldDelegate {
    private let maxUnits: Int
    private let onReturn: () -> Void

    init(maxUnits: Int = .max, onReturn: @escaping () -> Void) {
        self.maxUnits = maxUnits
        self.onReturn = onReturn
    }

    func textFieldShouldReturn(_ textField: UITextField) -> Bool {
        onReturn()
        return false
    }

    func textField(_ textField: UITextField, shouldChangeCharactersIn range: NSRange, replacementString string: String) -> Bool {
        (textField.text ?? "").utf16.count - range.length + string.utf16.count <= maxUnits
    }
}
