package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiHost
import com.calmted.biblebyheart.data.DeviceStore
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * Keeps the signed-in session on this device, sealed by [TokenVault]. Disk work: run it on the
 * [com.calmted.biblebyheart.data.TaskExecutor], through [com.calmted.biblebyheart.data.Storage].
 */
class SessionStore(private val device: DeviceStore) {
    /**
     * The saved session, or null when signed out. A stored session that cannot be opened counts
     * as signed out: the person signs in again, and the unreadable text is left for [save] to
     * replace. A session another server issued counts as signed out too, so its tokens are never
     * sent to the server this build talks to.
     */
    fun load(): Session? {
        val sealed = device.accountSession() ?: return null
        return try {
            opened(Json.decode(TokenVault.open(sealed)), ApiHost.SERVER)
        } catch (unreadable: Exception) {
            null
        }
    }

    /** Keeps [session]; a new sign-in, with none before it, is asked about sync again. */
    fun save(session: Session) {
        if (load() == null) device.forgetSync()
        device.setAccountSession(TokenVault.seal(Json.encode(sealedJson(session, ApiHost.SERVER))))
    }

    /** Signs out: the choice about sync goes with the sign-in. */
    fun clear() {
        device.setAccountSession(null)
        device.forgetSync()
    }

    /**
     * Keeps [fresh] in place of [old], or signs out when it is null, unless the phone holds another
     * session by now: a late answer never undoes a sign-out or a newer sign-in.
     */
    fun replace(old: Session, fresh: Session?) {
        if (load()?.accessToken != old.accessToken) return
        if (fresh == null) clear() else save(fresh)
    }

    companion object {
        private const val SERVER = "server"

        /** What [save] seals: [session] and the [server] that issued it. */
        fun sealedJson(session: Session, server: ApiHost.Server): JsonObject =
            JsonObject(session.toJson().members + (SERVER to JsonString(server.label)))

        /**
         * The session in [json] when [server] issued it, else null. A session sealed without a
         * server is production's, the only server every build talked to then.
         */
        fun opened(json: JsonValue, server: ApiHost.Server): Session? {
            val issuer = ((json as? JsonObject)?.members?.get(SERVER) as? JsonString)?.value
                ?: ApiHost.Server.PRODUCTION.label
            return if (issuer == server.label) Session.from(json) else null
        }
    }
}
