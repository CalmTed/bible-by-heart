package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.Manger
import com.calmted.biblebyheart.ui.art.Sword
import com.calmted.biblebyheart.ui.art.TapEffect
import java.time.LocalDate
import java.time.Month

/** The picture at the top of home: the manger in December, the sword the other months. */
object HomePicture {
    /** The room the picture is drawn in is this many times as wide as it is high; each picture fits inside it. */
    const val RATIO = Manger.WIDTH / Manger.HEIGHT

    /** Which picture [today] shows; also tells whether the one on screen has to be redrawn. */
    enum class Kind { MANGER, SWORD }

    fun kind(today: LocalDate): Kind = if (today.month == Month.DECEMBER) Kind.MANGER else Kind.SWORD

    /** [kind] in color when [trainedToday], else only its outline in [lineColor]. */
    fun of(kind: Kind, trainedToday: Boolean, lineColor: Int): Artwork = when (kind) {
        Kind.MANGER -> Manger.of(trainedToday, lineColor)
        Kind.SWORD -> Sword.of(trainedToday, lineColor)
    }

    /** What plays when [kind] is tapped; it ends on the picture [of] gives. */
    fun tapEffect(kind: Kind, trainedToday: Boolean, lineColor: Int): TapEffect = when (kind) {
        Kind.MANGER -> Manger.tapEffect(trainedToday, lineColor)
        Kind.SWORD -> Sword.tapEffect(trainedToday, lineColor)
    }
}
