package com.calmted.biblebyheart.data

import java.util.UUID

/**
 * Ids of the app's records. An id is random, made on the device that creates the record and
 * never changed, so records made on two phones never collide when they are synced.
 */
object RecordId {
    fun random(): String = UUID.randomUUID().toString()
}
