/// When the parts of the welcome's opening start, in milliseconds after the screen shows: the
/// picture rests, then the words and then the buttons arrive in turn (see `Motion`).
public enum WelcomeOpening {
    /// When the words start arriving.
    public static func wordsAfter() -> Int64 { Motion.introHoldMs + Motion.introWordsMs }

    /// When the buttons start arriving, after `words` parts of words.
    public static func buttonsAfter(_ words: Int) -> Int64 {
        wordsAfter() + Int64(words) * Motion.stepMs + Motion.introButtonsGapMs
    }
}
