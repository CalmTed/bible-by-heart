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
            val passages = esvPassageAddresses()
            val (used, unused) = parts.passageTexts.kept(TranslationText.ESV).partition { it in passages.saved }
            unused.forEach { parts.passageTexts.drop(TranslationText.ESV, it) }
            if (address !in passages.saved) return@inTransaction
            val plan = EsvAllowance.plan(used, used.filter { it in passages.onlyArchived }, address)
            if (plan is EsvAllowance.Plan.Keep) {
                plan.drop.forEach { parts.passageTexts.drop(TranslationText.ESV, it) }
                parts.passageTexts.keep(TranslationText.ESV, address, text)
            }
        }
    }

    /**
     * The addresses of saved ESV passages, and among them those only archived passages use: no
     * ESV passage still in use shares them.
     */
    private fun esvPassageAddresses(): EsvPassageAddresses {
        val archiveTagIds = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.map { it.id }.toSet()
        val (archived, inUse) = parts.passages.all()
            .filter { it.translationId == TranslationText.ESV }
            .partition { passage -> passage.tagIds.any { it in archiveTagIds } }
        val inUseAddresses = inUse.map { it.address }.toSet()
        val archivedAddresses = archived.map { it.address }.toSet()
        return EsvPassageAddresses(saved = inUseAddresses + archivedAddresses, onlyArchived = archivedAddresses - inUseAddresses)
    }

    private class EsvPassageAddresses(val saved: Set<Address>, val onlyArchived: Set<Address>)
}
