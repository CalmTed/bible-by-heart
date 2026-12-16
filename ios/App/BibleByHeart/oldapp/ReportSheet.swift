import Core
import UIKit

/// A report about moving the old app's data, which the person reads before sending: a new mail
/// to `MoveReport.address`, or, with no mail app, the share sheet with the text.
@MainActor
enum ReportSheet {
    /// Opens it from the screen `anchor` is on, with `subject`, and a text of `intro`, `reason`
    /// and the app and iOS versions.
    static func open(from anchor: UIView, subject: String, intro: String, reason: String) {
        let text = MoveReport.text(
            intro: intro,
            reason: reason,
            appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "",
            iosVersion: UIDevice.current.systemVersion
        )
        var mail = URLComponents()
        mail.scheme = "mailto"
        mail.path = MoveReport.address
        mail.queryItems = [URLQueryItem(name: "subject", value: subject), URLQueryItem(name: "body", value: text)]
        guard let url = mail.url else { return share(text, subject: subject, from: anchor) }
        UIApplication.shared.open(url) { [weak anchor] opened in
            guard !opened, let anchor else { return }
            share(text, subject: subject, from: anchor)
        }
    }

    /// The share sheet with `text`, over the screen `anchor` is on.
    private static func share(_ text: String, subject: String, from anchor: UIView) {
        guard var presenter = anchor.window?.rootViewController else { return }
        while let shown = presenter.presentedViewController { presenter = shown }
        let sheet = UIActivityViewController(activityItems: [ReportText(text: text, subject: subject)], applicationActivities: nil)
        sheet.popoverPresentationController?.sourceView = anchor
        presenter.present(sheet, animated: true)
    }
}

/// The report's text with its subject, which a mail app takes for the subject line.
private final class ReportText: NSObject, UIActivityItemSource {
    private let text: String
    private let subject: String

    init(text: String, subject: String) {
        self.text = text
        self.subject = subject
    }

    func activityViewControllerPlaceholderItem(_ controller: UIActivityViewController) -> Any { text }

    func activityViewController(_ controller: UIActivityViewController, itemForActivityType type: UIActivity.ActivityType?) -> Any? {
        text
    }

    func activityViewController(_ controller: UIActivityViewController, subjectForActivityType type: UIActivity.ActivityType?) -> String {
        subject
    }
}
