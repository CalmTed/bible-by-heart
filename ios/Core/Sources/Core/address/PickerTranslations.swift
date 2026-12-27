/// Which translations an address picker offers, and which ones a picker can be at.
public enum PickerTranslations {
    /// The translations the picker lists before own text, as id and name: the shipped ones in their order.
    public static func offered(_ shipped: [ShippedTranslation]) -> [(id: String, name: String)] {
        shipped.map { (id: $0.id, name: $0.name) }
    }

    /// Whether a picker can be at `id`: own text or a shipped translation.
    public static func offers(_ id: String, _ shipped: [ShippedTranslation]) -> Bool {
        id == OwnText.id || shipped.contains { $0.id == id }
    }
}
