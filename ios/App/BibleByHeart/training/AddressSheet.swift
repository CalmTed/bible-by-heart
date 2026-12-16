import Core
import UIKit

/// The address picker risen as a sheet to answer a test: the translation stays the one of
/// `place`, so there is no row of translations, and its button ("Check John 3:16") closes the
/// sheet and hands the address to `picked` at once. Back goes back through the picker's steps,
/// then closes the sheet.
@MainActor
final class AddressSheet: Sheet {
    private let picked: (Address) -> Void
    private var picker: AddressPickerView?

    init(
        theme: Theme, clock: FrameClock, strings: Strings, place: AskedTest.Place, interfaceLanguage: BookNameLanguage,
        picked: @escaping (Address) -> Void
    ) {
        self.picked = picked
        super.init(theme: theme, clock: clock)
        let picker = AddressPickerView(
            theme: theme, clock: clock, strings: strings, translations: [], interfaceLanguage: interfaceLanguage,
            translationId: place.translationId, pick: AddressPick(),
            buttonText: { address in strings.format("training_check", address) },
            heading: { title in title },
            picked: { [weak self] _, address in self?.check(address) },
            fallback: place.translationId
        )
        self.picker = picker
        fitPicker()
        card.addArrangedSubview(picker)
        picker.heightAnchor.constraint(equalToConstant: UIScreen.main.bounds.height * Self.heightShare).isActive = true
    }

    required init?(coder: NSCoder) { nil }

    override func stepBack() {
        if let picker, picker.canStepBack { picker.stepBack() } else { close() }
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        fitPicker()
    }

    /// The picker keeps its own edges and lifts its button off the bottom by itself.
    private func fitPicker() {
        card.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(Metrics.spaceXL), leading: 0, bottom: 0, trailing: 0)
    }

    private func check(_ address: Address) {
        guard !isClosing else { return }
        close()
        picked(address)
    }

    /// How much of the screen's height the sheet takes: the steps fit without scrolling, the test
    /// stays in sight above.
    private static let heightShare: CGFloat = 0.82
}
