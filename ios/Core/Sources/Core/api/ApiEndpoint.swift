/// The API's paths, relative to its host. Mirrors the bbh-shared contract package, in its order.
public enum ApiEndpoint: String, CaseIterable, Sendable {
    case apiVersion = "api/version"
    case healthcheck = "api/healthcheck"
    case icon = "static/logo.png"
    case oauthLogin = "api/user/oauth"
    case requestEmailCode = "api/user/requestCode"
    case emailCodeLogin = "api/user/codeLogin"
    case refreshToken = "api/user/refreshToken"
    case logout = "api/user/logout"
    case getUserData = "api/user/get"
    case editUserData = "api/user/edit"
    case removeUser = "api/user/remove"
    case requestEmailConfirmation = "api/user/requestEmailConfirmation"
    case confirmEmail = "api/user/confirmEmail"
    case translationPassage = "api/translation/getPassage"
    case suggestionList = "api/suggestions/getList"
    case suggestionTexts = "api/suggestions/getTexts"
    case feedbackReport = "api/feedback/report"
    case homeMessages = "api/messages/getCurrent"
    case syncExchange = "api/sync/exchange"
    case statisticsAdd = "api/statistics/add"

    public var path: String { rawValue }
}
