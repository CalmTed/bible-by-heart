package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/**
 * Fetched passage text kept on the device: every translation's text is kept; ESV text only for
 * the address of a saved ESV passage and within [EsvAllowance], making room by dropping the kept
 * ESV text of archived passages. Kept ESV text that no saved passage uses any more is dropped
 * whenever ESV text is kept. Disk work: run it on the task executor, through [Storage].
 */
class PassageTextCache(private val parts: Storage.Parts) {
    fun get(translationId: String, address: Address): String? = parts.passageTexts.get(translationId, address)

    fun keep(translationId: String, address: Address, text: String) {
        if (translationId != TranslationText.ESV) return parts.passageTexts.keep(translationId, address, text)
        parts.inTransaction {
            val passages = esvPassageAddresses(exceptId = null)
            val used = tidyKept(passages)
            if (address !in passages.saved) return@inTransaction
            val plan = EsvAllowance.plan(used + passages.ownText, used.filter { it in passages.onlyArchived }, address)
            if (plan is EsvAllowance.Plan.Keep) {
                plan.drop.forEach { parts.passageTexts.drop(TranslationText.ESV, it) }
                parts.passageTexts.keep(TranslationText.ESV, address, text)
            }
        }
    }

    /**
     * Whether the person's own ESV verse at [address] fits the ESV limit, counting the other flagged
     * verses (not [passageId], which is being saved). When it fits, room is made as for fetched text,
     * the fetched text at [address] is dropped, and true is returned: the caller stores the text on
     * the passage and flags it. Otherwise nothing changes and false is returned.
     */
    fun keepOwnText(passageId: String?, address: Address): Boolean = parts.inTransaction {
        val passages = esvPassageAddresses(exceptId = passageId)
        val used = tidyKept(passages)
        val plan = EsvAllowance.plan(used + passages.ownText, used.filter { it in passages.onlyArchived }, address)
        if (plan !is EsvAllowance.Plan.Keep) return@inTransaction false
        plan.drop.forEach { parts.passageTexts.drop(TranslationText.ESV, it) }
        parts.passageTexts.drop(TranslationText.ESV, address)
        true
    }

    /** Drops the kept ESV text no saved passage uses, and returns the rest. */
    private fun tidyKept(passages: EsvPassageAddresses): List<Address> {
        val (used, unused) = parts.passageTexts.kept(TranslationText.ESV).partition { it in passages.saved }
        unused.forEach { parts.passageTexts.drop(TranslationText.ESV, it) }
        return used
    }

    /**
     * The addresses of saved ESV passages (all but [exceptId]), those only archived passages use (no
     * ESV passage still in use shares them), and those of passages whose text is the person's own.
     */
    private fun esvPassageAddresses(exceptId: String?): EsvPassageAddresses {
        val archiveTagIds = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.map { it.id }.toSet()
        val esv = parts.passages.all().filter { it.translationId == TranslationText.ESV && it.id != exceptId }
        val (archived, inUse) = esv.partition { passage -> passage.tagIds.any { it in archiveTagIds } }
        val inUseAddresses = inUse.map { it.address }.toSet()
        val archivedAddresses = archived.map { it.address }.toSet()
        return EsvPassageAddresses(
            saved = inUseAddresses + archivedAddresses,
            onlyArchived = archivedAddresses - inUseAddresses,
            ownText = esv.filter { it.ownText }.map { it.address }.toSet(),
        )
    }

    private class EsvPassageAddresses(val saved: Set<Address>, val onlyArchived: Set<Address>, val ownText: Set<Address>)
}
