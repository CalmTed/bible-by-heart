import Core
import UIKit
import UniformTypeIdentifiers

/// The share sheet's way into the app: takes the text another app shares, opens the app with it
/// through `SharedLink` and closes. The app reads the passage out of the text, as Android's share
/// intent hands it over.
final class ShareViewController: UIViewController {
    private var started = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .clear
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard !started else { return }
        started = true
        let items = extensionContext?.inputItems.compactMap { $0 as? NSExtensionItem } ?? []
        Self.sharedText(items) { [weak self] text in
            Task { @MainActor in self?.finish(text) }
        }
    }

    /// Opens the app with `text`, then closes the share sheet.
    private func finish(_ text: String?) {
        if let url = text.flatMap(SharedLink.url) { openApp(url) }
        extensionContext?.completeRequest(returningItems: nil)
    }

    /// An extension may not open links: the application it runs in is found up the responder chain
    /// and asked by its Objective-C name, its `open(_:options:completionHandler:)`, so the app opens
    /// as Android's share intent opens it. Nothing happens where the application does not answer it.
    private func openApp(_ url: URL) {
        typealias Open = @convention(c) (AnyObject, Selector, NSURL, NSDictionary, AnyObject?) -> Void
        let selector = NSSelectorFromString("openURL:options:completionHandler:")
        var responder: UIResponder? = self
        while let current = responder {
            if let application = current as? UIApplication, application.responds(to: selector) {
                let open = unsafeBitCast(application.method(for: selector), to: Open.self)
                open(application, selector, url as NSURL, NSDictionary(), nil)
                return
            }
            responder = current.next
        }
    }

    /// The text shared: the first plain-text attachment, else the item's own text; nil when none.
    private static func sharedText(_ items: [NSExtensionItem], done: @escaping @Sendable (String?) -> Void) {
        let plainText = UTType.plainText.identifier
        let provider = items.lazy.flatMap { $0.attachments ?? [] }.first { $0.hasItemConformingToTypeIdentifier(plainText) }
        let ownText = items.lazy.compactMap { $0.attributedContentText?.string }.first { !$0.isEmpty }
        guard let provider else { return done(ownText) }
        provider.loadItem(forTypeIdentifier: plainText, options: nil) { item, _ in
            switch item {
            case let text as String: done(text)
            case let data as Data: done(String(data: data, encoding: .utf8) ?? ownText)
            case let file as URL where file.isFileURL: done((try? String(contentsOf: file, encoding: .utf8)) ?? ownText)
            default: done(ownText)
            }
        }
    }
}
