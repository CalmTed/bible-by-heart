/// The tests a training session asks. Each is asked at the mode's level, else at the passage's,
/// at most `highestAsked`.
public enum TrainingPlan {
    /// The highest level a session asks at.
    public static let highestAsked = PassageLevel.five

    /// The fewest tests a session of chosen passages asks: one passage is asked this many times.
    public static let fewestChosenTests = 3

    /// The mode a session takes when no train mode is turned on: every passage at its own level,
    /// oldest trained first.
    public static let everyPassage = TrainMode(id: "", updatedAt: 0, name: "")
}
