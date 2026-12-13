package com.calmted.biblebyheart.ui.art

/**
 * Reads the path notation of SVG `d` attributes, in the absolute commands our artwork uses:
 * M (move), L (line), H and V (horizontal and vertical line), C (cubic curve) and Z (close).
 * Several coordinate groups after one command repeat it, an extra pair after M is a line,
 * as in SVG. Anything else is refused, so artwork never draws differently than it was drawn.
 */
object PathData {
    /** What the commands are drawn into: an Android `Path`, or a recorder in tests. */
    interface Sink {
        fun moveTo(x: Float, y: Float)
        fun lineTo(x: Float, y: Float)
        fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float)
        fun close()
    }

    fun draw(d: String, sink: Sink) {
        val tokens = tokens(d)
        var i = 0
        var command = ' '
        var x = 0f
        var y = 0f
        fun number(): Float {
            val token = tokens.getOrNull(i++) ?: throw IllegalArgumentException("path ends inside $command: $d")
            return token.toFloatOrNull() ?: throw IllegalArgumentException("not a number after $command: $token")
        }
        while (i < tokens.size) {
            val token = tokens[i]
            if (token.length == 1 && token[0].isLetter()) {
                command = token[0]
                i++
                if (command == 'Z') {
                    sink.close()
                    continue
                }
            } else if (command == 'M') {
                command = 'L'
            } else if (command == ' ' || command == 'Z') {
                throw IllegalArgumentException("a number without a command: $token")
            }
            when (command) {
                'M' -> { x = number(); y = number(); sink.moveTo(x, y) }
                'L' -> { x = number(); y = number(); sink.lineTo(x, y) }
                'H' -> { x = number(); sink.lineTo(x, y) }
                'V' -> { y = number(); sink.lineTo(x, y) }
                'C' -> {
                    val x1 = number(); val y1 = number(); val x2 = number(); val y2 = number()
                    x = number(); y = number()
                    sink.cubicTo(x1, y1, x2, y2, x, y)
                }
                else -> throw IllegalArgumentException("unsupported path command $command")
            }
        }
    }

    /** Commands and numbers; a number may follow another with no space when it starts with a sign. */
    private fun tokens(d: String): List<String> =
        Regex("""[A-Za-z]|-?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?""").findAll(d).map { it.value }.toList()
}
