package com.calmted.biblebyheart.sync

/**
 * What a phone knows of one log of the account: up to which number it has seen it ([after]), and
 * every record as last synced with its mark. Only what differs from these copies is sent, and the
 * sum of these copies is what the server's is compared with.
 */
data class SyncCopies(
    val log: SyncLog,
    val after: Long = 0,
    val copies: Map<SyncKey, SyncCopy> = emptyMap(),
    val start: SyncStart = SyncStart.FIRST_SYNC,
) {
    val sum: String get() = sumOf(copies)

    /**
     * What there is to send of the phone's [records]: those whose contents differ from their copy,
     * never by time alone; a test once. Never one whose copy this app cannot read: that copy is newer
     * than the phone's record and waits for an update of the app. Tags go before passages, passages
     * before modes and settings, so the account never holds a record that points to one it has not got.
     */
    fun toSend(records: Collection<SyncRecord>): List<SyncRecord> = records
        .filter { record ->
            val copy = copies[record.key]?.record
            copy == null || (log == SyncLog.RECORDS && !copy.sameContent(record) && SyncForm.readable(copy))
        }
        .sortedWith(compareBy({ log.parts.indexOf(it.part) }, { it.id }))

    /** The ask that sends [changes]. */
    fun ask(changes: List<SyncChange>): SyncAsk = SyncAsk(log, after, sum, changes)

    /** The ask for the page after [after] while the newer changes come. */
    fun askPage(after: Long): SyncAsk = SyncAsk(log, after, null, emptyList())

    /** The account took [sent], numbered up to [upTo]: they are the copies now. */
    fun taken(sent: List<SyncChange>, upTo: Long): SyncCopies = copy(
        after = upTo,
        copies = copies + sent.map { it.record.key to SyncCopy(it.record, it.mark) },
        start = SyncStart.AGAIN,
    )

    /** The phone forgets its number and its copies, keeps its records, and asks from 0. */
    fun startOver(): SyncCopies = copy(after = 0, copies = emptyMap())

    /**
     * Joins the [pages] of newer changes, the last one included, with the phone's own [records]:
     * the copies they make, and the records the phone writes. Null when the copies' sum is not the
     * server's: then the phone starts over, having written nothing. Tests are only added, so the
     * history's pages may come one at a time: one before the last is joined without the sum, which
     * the last one checks.
     */
    fun joined(pages: List<SyncAnswer.Newer>, records: Collection<SyncRecord>, now: Long): Joined? {
        val last = pages.lastOrNull() ?: return Joined(this, emptyList())
        val incoming = LinkedHashMap<SyncKey, SyncCopy>()
        pages.flatMap { it.changes }.sortedBy { it.number }.forEach { incoming[it.change.record.key] = SyncCopy(it.change.record, it.change.mark) }
        val joinedCopies = copies + incoming
        val mine = records.associateBy { it.key }
        if (log == SyncLog.HISTORY) {
            val tests = incoming.values.map { it.record }.filter { it.key !in mine }
            if (last.left != 0L) return Joined(copy(after = last.upTo, copies = joinedCopies), tests)
            if (last.sum != sumOf(joinedCopies)) return null
            return Joined(copy(after = last.upTo, copies = joinedCopies, start = SyncStart.AGAIN), tests)
        }
        if (last.left != 0L || last.sum != sumOf(joinedCopies)) return null
        val after = copy(after = last.upTo, copies = joinedCopies, start = SyncStart.AGAIN)
        val joined = LinkedHashMap(mine)
        incoming.values.forEach { (theirs) ->
            val own = mine[theirs.key]
            val base = copies[theirs.key]?.record
            joined[theirs.key] = if (own == null) theirs else SyncJoin.join(base, waitedOver(own, base), theirs, start)
        }
        SyncTwins.join(joined.values, joinedCopies.keys, now).forEach { joined[it.key] = it }
        val written = joined.values.filter { record ->
            val own = mine[record.key]
            own == null || own != record
        }
        return Joined(after, written)
    }

    /**
     * The phone's record [own], or its copy [base] when [own] is older and differs: then the phone
     * could not write the copy (see [SyncForm.readable]) and changed nothing since, as every change
     * on the phone is later than the record it changes, so none of its members is a change to keep.
     */
    private fun waitedOver(own: SyncRecord, base: SyncRecord?): SyncRecord =
        if (base != null && own.updatedAt < base.updatedAt && !own.sameContent(base)) base else own

    /** The copies after a join, and the records the phone writes. */
    data class Joined(val copies: SyncCopies, val written: List<SyncRecord>)

    private fun sumOf(copies: Map<SyncKey, SyncCopy>): String =
        SyncSum.of(log, copies.values.map { SyncSumLine(it.record.part, it.record.id, it.mark) })
}
