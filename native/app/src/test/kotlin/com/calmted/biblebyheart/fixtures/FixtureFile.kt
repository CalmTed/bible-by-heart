package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonValue
import java.io.File

/**
 * One file of shared cases, `<name>.json`: a JSON array with one case a line, so a changed case
 * shows as one changed line in a diff. Written as UTF-8 with `\n` line ends.
 */
class FixtureFile(folder: File, name: String) {
    private val file = File(folder, "$name.json")

    fun text(cases: List<JsonValue>): String =
        cases.joinToString(separator = ",\n", prefix = "[\n", postfix = "\n]\n") { Json.encode(it) }

    /** Writes [cases] when the file is missing or differs; true when it did. */
    fun writeIfChanged(cases: List<JsonValue>): Boolean {
        val wanted = text(cases)
        // git may check the file out with "\r\n" line ends on Windows; the cases are the same.
        if (file.isFile && file.readText().replace("\r\n", "\n") == wanted) return false
        file.parentFile?.mkdirs()
        file.writeText(wanted)
        return true
    }
}
