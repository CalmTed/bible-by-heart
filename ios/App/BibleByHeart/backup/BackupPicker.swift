import UIKit
import UniformTypeIdentifiers

/// The system file picker for a backup to restore. The picked file comes as a copy in the app's
/// temporary folder, so reading it needs no access grant.
@MainActor
final class BackupPicker: NSObject, UIDocumentPickerDelegate {
    private var onPicked: ((URL?) -> Void)?

    /// Opens the picker over `presenter`; `onPicked` gets the file's place, or nil when none was picked.
    func pick(from presenter: UIViewController, onPicked: @escaping (URL?) -> Void) {
        self.onPicked = onPicked
        let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.item], asCopy: true)
        picker.allowsMultipleSelection = false
        picker.delegate = self
        presenter.present(picker, animated: true)
    }

    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        finish(urls.first)
    }

    func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
        finish(nil)
    }

    private func finish(_ picked: URL?) {
        let done = onPicked
        onPicked = nil
        done?(picked)
    }
}
