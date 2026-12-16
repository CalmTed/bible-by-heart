/// Each of `passages`' text as every level asks it and every count of its words reads it: its
/// own, or the translation's stored for its address, as `textToLearn` leaves it. The stored texts
/// are read here, at once; the answer only looks them up, and gives a passage not among
/// `passages` its own text. Disk work.
func textsToLearn(_ parts: Storage.Parts, _ passages: [Passage]) throws -> (Passage) -> String {
    var stored: [String: String] = [:]
    for passage in passages where passage.text.isEmpty {
        if let translationId = passage.translationId, let text = try parts.passageTexts.get(translationId, passage.address) {
            stored[passage.id] = text
        }
    }
    return { passage in textToLearn(passage.text.isEmpty ? stored[passage.id] ?? "" : passage.text) }
}
