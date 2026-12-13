package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.DeviceStore
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** The Keystore seals the session on the phone: the stored text is not the tokens, and it reads back. */
class SessionStoreDeviceTest {
    @Test
    fun aSavedSessionReadsBackSealedAndIsForgottenOnClear() {
        Database.open(newFile("session-store"), AppSchema.schema).use { db ->
            val device = DeviceStore(db)
            val store = SessionStore(device)
            assertNull(store.load())

            store.save(Session("access-token-value", "refresh-token-value"))

            assertEquals(Session("access-token-value", "refresh-token-value"), store.load())
            val stored = requireNotNull(device.accountSession())
            assertFalse(stored.contains("access-token-value"))
            assertFalse(stored.contains("refresh-token-value"))

            store.clear()
            assertNull(store.load())
        }
    }

    @Test
    fun aSessionSealedWithAnotherTextDoesNotOpen() {
        Database.open(newFile("session-store-damaged"), AppSchema.schema).use { db ->
            val device = DeviceStore(db)
            device.setAccountSession("not-a-sealed-session")

            assertNull(SessionStore(device).load())
        }
    }
}
