import UIKit

/// The share sheet with the backup file.
@MainActor
enum BackupShare {
    /// Opens the share sheet with the backup `file` over `presenter`, pointing at `anchor` where
    /// the sheet is a popover.
    static func open(_ file: URL, from presenter: UIViewController, anchor: UIView) {
        let sheet = UIActivityViewController(activityItems: [file], applicationActivities: nil)
        sheet.popoverPresentationController?.sourceView = anchor
        presenter.present(sheet, animated: true)
    }
}
