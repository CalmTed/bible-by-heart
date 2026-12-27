/// Tells every place that shows the account that it changed: a sign-in, a sign-out, a deletion, a
/// new name. Each then reads the account again.
public final class AccountNews: News, @unchecked Sendable {}
