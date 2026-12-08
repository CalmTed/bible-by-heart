package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.data.DeviceStore
import com.calmted.biblebyheart.json.Json

/**
 * Keeps the signed-in session on this device, sealed by [TokenVault]. Disk work: run it on the
 * [com.calmted.biblebyheart.data.TaskExecutor], through [com.calmted.biblebyheart.data.Storage].
 */
class SessionStore(private val device: DeviceStore) {
    /**
     * The saved session, or null when signed out. A stored session that cannot be opened counts
     * as signed out: the person signs in again, and the unreadable text is left for [save] to
     * replace.
     */
    fun load(): Session? {
        val sealed = device.accountSession() ?: return null
        return try {
            Session.from(Json.decode(TokenVault.open(sealed)))
        } catch (unreadable: Exception) {
            null
        }
    }

    fun save(session: Session) = device.setAccountSession(TokenVault.seal(Json.encode(session.toJson())))

    fun clear() = device.setAccountSession(null)
}
