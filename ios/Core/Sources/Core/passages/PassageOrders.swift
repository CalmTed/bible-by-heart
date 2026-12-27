/// The orders a person picks a passage order from, in the order the choice lists them, with the
/// keys of their names.
public enum PassageOrders {
    public static let choices: [(order: PassageOrder, name: String)] = [
        (.address, "passage_list_sort_address"),
        (.level, "passage_list_sort_level"),
        (.maxLevel, "passage_list_sort_max_level"),
        (.recentlyCreated, "passage_list_sort_newest"),
        (.oldestTrained, "passage_list_sort_untrained"),
    ]
}
