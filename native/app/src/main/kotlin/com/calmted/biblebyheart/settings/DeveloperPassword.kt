package com.calmted.biblebyheart.settings

import kotlin.random.Random

/**
 * The number puzzle that turns developer mode on: the screen shows a number, and only someone
 * who works out its answer gets the developer rows.
 */
object DeveloperPassword {
    /** The number a puzzle shows is drawn from 0 to this, both ends included. */
    const val LARGEST_NUMBER = 10000

    /** The answer to [number]: 17 times it, modulo 9999. */
    fun answerFor(number: Int): Int = (number * 17) % 9999

    /** A number for the next puzzle. */
    fun newNumber(random: Random): Int = random.nextInt(LARGEST_NUMBER + 1)

    /** Whether [typed] is the answer to [number]; the text is compared as typed, without spaces around it. */
    fun isAnswer(number: Int, typed: String): Boolean = typed.trim() == answerFor(number).toString()
}
