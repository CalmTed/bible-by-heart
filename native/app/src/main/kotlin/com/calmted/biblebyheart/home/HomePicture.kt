package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.CrownOfThorns
import com.calmted.biblebyheart.ui.art.Manger
import com.calmted.biblebyheart.ui.art.Sword
import com.calmted.biblebyheart.ui.art.TapEffect
import com.calmted.biblebyheart.ui.art.Tomb
import com.calmted.biblebyheart.ui.theme.Easter
import java.time.LocalDate
import java.time.Month

/**
 * The picture at the top of home: the manger in December, the crown of thorns from Palm Sunday to
 * Good Friday, the closed tomb on the Saturday, the open one in Easter week, the sword on other days.
 */
object HomePicture {
    /** The room the picture is drawn in is this many times as wide as it is high; each picture fits inside it. */
    const val RATIO = Manger.WIDTH / Manger.HEIGHT

    /** Which picture [today] shows; also tells whether the one on screen has to be redrawn. */
    enum class Kind { MANGER, CROWN, CLOSED_TOMB, OPEN_TOMB, SWORD }

    fun kind(today: LocalDate): Kind = when {
        today.month == Month.DECEMBER -> Kind.MANGER
        Easter.isBeforeTomb(today) -> Kind.CROWN
        Easter.isInTomb(today) -> Kind.CLOSED_TOMB
        Easter.isEasterWeek(today) -> Kind.OPEN_TOMB
        else -> Kind.SWORD
    }

    /** [kind] in color when [trainedToday], else only its outline in [lineColor]. */
    fun of(kind: Kind, trainedToday: Boolean, lineColor: Int): Artwork = when (kind) {
        Kind.MANGER -> Manger.of(trainedToday, lineColor)
        Kind.CROWN -> CrownOfThorns.of(trainedToday, lineColor)
        Kind.CLOSED_TOMB -> Tomb.of(open = false, trainedToday, lineColor)
        Kind.OPEN_TOMB -> Tomb.of(open = true, trainedToday, lineColor)
        Kind.SWORD -> Sword.of(trainedToday, lineColor)
    }

    /** What plays when [kind] is tapped; it ends on the picture [of] gives. */
    fun tapEffect(kind: Kind, trainedToday: Boolean, lineColor: Int): TapEffect = when (kind) {
        Kind.MANGER -> Manger.tapEffect(trainedToday, lineColor)
        Kind.CROWN -> CrownOfThorns.tapEffect(trainedToday, lineColor)
        Kind.CLOSED_TOMB -> Tomb.tapEffect(open = false, trainedToday, lineColor)
        Kind.OPEN_TOMB -> Tomb.tapEffect(open = true, trainedToday, lineColor)
        Kind.SWORD -> Sword.tapEffect(trainedToday, lineColor)
    }
}
