package com.calmted.biblebyheart.account

/** A rule a field of an account form can break; the field shows the first one under it. */
enum class AccountRule {
    USER_NAME_LETTER_FIRST,
    USER_NAME_LETTERS_DIGITS,
    USER_NAME_LENGTH,
    EMAIL,
    IDENTIFIER,
    PASSWORD_CHARACTERS,
    PASSWORD_LENGTH,
    PASSWORD_LOWERCASE,
    PASSWORD_UPPERCASE,
    PASSWORD_DIGIT,
    PASSWORD_SYMBOL,
    PASSWORDS_SAME,
}
