package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/**
 * Fetched passage text kept on the device: every translation's text is kept, ESV text only
 * within [EsvAllowance], making room by dropping the kept ESV text of archived passages. Disk
 * work: run it on the task executor, through [Storage].
 */
class PassageTextCache(private val parts: Storage.Parts) {
    fun get(translationId: String, address: Address): String? = parts.passageTexts.get(translationId, address)

    fun keep(translationId: String, address: Address, text: String) {
        if (translationId != TranslationText.ESV) return parts.passageTexts.keep(translationId, address, text)
        parts.inTransaction {
            val kept = parts.passageTexts.kept(TranslationText.ESV)
            val archived = archivedEsvAddresses()
            val plan = EsvAllowance.plan(kept, kept.filter { it in archived }, address)
            if (plan is EsvAllowance.Plan.Keep) {
                plan.drop.forEach { parts.passageTexts.drop(TranslationText.ESV, it) }
                parts.passageTexts.keep(TranslationText.ESV, address, text)
            }
        }
    }

    /** Addresses of archived ESV passages that no other ESV passage still in use shares. */
    private fun archivedEsvAddresses(): Set<Address> {
        val archiveTagIds = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.map { it.id }.toSet()
        val (archived, inUse) = parts.passages.all()
            .filter { it.translationId == TranslationText.ESV }
            .partition { passage -> passage.tagIds.any { it in archiveTagIds } }
        return archived.map { it.address }.toSet() - inUse.map { it.address }.toSet()
    }
}
