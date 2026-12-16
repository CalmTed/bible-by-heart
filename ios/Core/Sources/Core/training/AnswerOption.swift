/// One answer to choose in a test, as its button shows it: outlined to tap; filled with the
/// gradient and a check once picked right. After a wrong pick there is no red: the right one keeps
/// its outline with a check, the picked one is quiet and crossed out, the others are quiet. The
/// button draws the mark; this says which mark each answer has.
public enum AnswerOption {
    public enum Mark: Hashable, Sendable {
        case plain
        case pickedRight
        case shownRight
        case pickedWrong
        case quiet

        /// The mark of answer `option` once `picked` was picked, if anything was, with `right` the
        /// right one.
        public static func of(_ option: Int, picked: Int?, right: Int) -> Mark {
            guard let picked else { return .plain }
            if picked == right { return option == right ? .pickedRight : .plain }
            if option == right { return .shownRight }
            return option == picked ? .pickedWrong : .quiet
        }
    }
}
