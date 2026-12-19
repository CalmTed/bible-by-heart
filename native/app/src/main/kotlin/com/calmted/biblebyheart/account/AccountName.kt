package com.calmted.biblebyheart.account

/** The name an account is shown by, which the person can change, and how much of its email shows. */
object AccountName {
    const val MIN = 3
    const val MAX = 50

    /** How many letters of an email's name show at most. */
    private const val EMAIL_SHOWN = 4

    /** The longest domain shown whole, and how much of each end of a longer one stays. */
    private const val DOMAIN_SHOWN = 24
    private const val DOMAIN_START = 11
    private const val DOMAIN_END = 12

    /** [typed] as a name the server takes: without the spaces around it, on one line; null when it is too short or too long. */
    fun clean(typed: String): String? =
        typed.trim().takeIf { it.length in MIN..MAX && it.none(Char::isISOControl) }

    /** The name shown of an account: its [title], which the person chose, else the [userName] the server made. */
    fun of(title: String, userName: String): String = title.trim().ifEmpty { userName }

    /**
     * [email] with half of its name hidden, as "asad*@example.com", so someone looking on does not
     * learn it. At most four letters show and a long domain loses its middle. Empty stays empty.
     */
    fun hiddenEmail(email: String): String {
        if (email.isEmpty()) return ""
        val at = email.lastIndexOf('@')
        val name = if (at < 0) email else email.substring(0, at)
        val shown = name.take(minOf(EMAIL_SHOWN, name.length / 2))
        return shown + "*" + if (at < 0) "" else "@" + shortDomain(email.substring(at + 1))
    }

    private fun shortDomain(domain: String): String =
        if (domain.length <= DOMAIN_SHOWN) domain else domain.take(DOMAIN_START) + "…" + domain.takeLast(DOMAIN_END)
}
