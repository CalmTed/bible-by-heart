/// What the address picker's button hands on (the app's `AddressPickerView`).
public enum AddressPickerAdd {
    /// The address `pick` has come to in `translationId`, unless nothing is picked or it is too long to learn.
    public static func addable(_ pick: AddressPick, _ translationId: String, _ interfaceLanguage: BookNameLanguage) -> Address? {
        guard let address = pick.address, !pick.tooLong(OwnText.numbering(translationId, interfaceLanguage)) else { return nil }
        return address
    }
}
