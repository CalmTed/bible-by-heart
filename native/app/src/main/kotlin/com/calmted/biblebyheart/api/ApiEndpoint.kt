package com.calmted.biblebyheart.api

/**
 * The API's paths, relative to its host. Mirrors the bbh-shared contract package, including
 * the server's own spelling where it differs from English ("requestPaswordReset"): the path has
 * to match what the server serves.
 */
enum class ApiEndpoint(val path: String) {
    API_VERSION("api/version"),
    HEALTHCHECK("api/healthcheck"),
    ICON("static/logo.png"),
    CREATE_USER("api/user/create"),
    LOGIN("api/user/login"),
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
    REQUEST_PASSWORD_RESET("api/user/requestPaswordReset"),
    CONFIRM_PASSWORD_RESET("api/user/confirmPasswordReset"),
    TRANSLATION_PASSAGE("api/translation/getPassage"),
    SUGGESTION_LIST("api/suggestions/getList"),
    SUGGESTION_TEXTS("api/suggestions/getTexts"),
    FEEDBACK_REPORT("api/feedback/report"),
}
