package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageOrder

/** The orders a person picks a passage order from, in the order the choice lists them, with their names. */
object PassageOrders {
    val CHOICES: List<Pair<PassageOrder, Int>> = listOf(
        PassageOrder.ADDRESS to R.string.passage_list_sort_address,
        PassageOrder.LEVEL to R.string.passage_list_sort_level,
        PassageOrder.MAX_LEVEL to R.string.passage_list_sort_max_level,
        PassageOrder.RECENTLY_CREATED to R.string.passage_list_sort_newest,
        PassageOrder.OLDEST_TRAINED to R.string.passage_list_sort_untrained,
    )
}
