package com.calmted.biblebyheart

import java.io.File

/** The interface's texts as the string files hold them, for checks over every string. */
object StringFiles {
    val FILES = listOf("values", "values-uk").map { File("src/main/res/$it/strings.xml") }

    /** Every text of both files, each with the name of its string, plural or array. */
    fun all(): List<Pair<String, String>> = FILES.flatMap { texts(it.readText()) }

    /** Each string's name and text, and each plural's and array's name with every one of its texts. */
    fun texts(xml: String): List<Pair<String, String>> {
        val strings = STRING.findAll(xml).map { it.groupValues[1] to it.groupValues[2] }
        val groups = GROUP.findAll(xml).flatMap { group ->
            ITEM.findAll(group.groupValues[2]).map { group.groupValues[1] to it.groupValues[1] }
        }
        return (strings + groups).toList()
    }

    private val STRING = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
    private val GROUP = Regex("""<(?:plurals|string-array) name="([^"]+)"[^>]*>(.*?)</(?:plurals|string-array)>""", RegexOption.DOT_MATCHES_ALL)
    private val ITEM = Regex("""<item(?: quantity="[^"]+")?>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)
}
