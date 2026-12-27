/// A way on from a screen: the button's label and what it does.
@MainActor
struct Action {
    let label: String
    let run: () -> Void
}
