package com.calmted.biblebyheart.api

/**
 * The API's paths, relative to its host. Mirrors the bbh-shared contract package.
 */
enum class ApiEndpoint(val path: String) {
    API_VERSION("api/version"),
    HEALTHCHECK("api/healthcheck"),
    ICON("static/logo.png"),
    OAUTH_LOGIN("api/user/oauth"),
    REQUEST_EMAIL_CODE("api/user/requestCode"),
    EMAIL_CODE_LOGIN("api/user/codeLogin"),
    REFRESH_TOKEN("api/user/refreshToken"),
    LOGOUT("api/user/logout"),
    GET_USER_DATA("api/user/get"),
    EDIT_USER_DATA("api/user/edit"),
    REMOVE_USER("api/user/remove"),
    REQUEST_EMAIL_CONFIRMATION("api/user/requestEmailConfirmation"),
    CONFIRM_EMAIL("api/user/confirmEmail"),
    TRANSLATION_PASSAGE("api/translation/getPassage"),
    SUGGESTION_LIST("api/suggestions/getList"),
    SUGGESTION_TEXTS("api/suggestions/getTexts"),
    FEEDBACK_REPORT("api/feedback/report"),
    HOME_MESSAGES("api/messages/getCurrent"),
    SYNC_EXCHANGE("api/sync/exchange"),
    STATISTICS_ADD("api/statistics/add"),
}
