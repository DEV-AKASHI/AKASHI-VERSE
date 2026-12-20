package com.akashiverse.core.model

import org.junit.Assert.*
import org.junit.Test

class AccountModelsTest {
    @Test fun qrAndManualCodeAreEquivalentAndNeverAcceptUrlsOrSecrets() {
        assertEquals("ABCD2345", HavenDeviceCode.parse("HAVEN:LINK:ABCD2345"))
        assertEquals("ABCD2345", HavenDeviceCode.parse("haven:link:abcd-2345"))
        assertEquals("ABCD2345", HavenDeviceCode.parse("abcd-2345"))
        listOf("https://example.com/?code=ABCD2345", "HAVEN:LINK:token", "12345678", "O0IL1234", "").forEach {
            assertNull(it, HavenDeviceCode.parse(it))
        }
    }
    @Test fun oldProfileConstructorsKeepAStableAvatarAndPrivateNamespacesRemainSeparate() {
        assertEquals("orbit", ViewerProfile("principal", "Principal").avatarId)
        assertEquals("orbit", ProfileAvatar.safeId("unknown"))
        assertEquals(8, ProfileAvatar.entries.map { it.id }.distinct().size)
        assertNull(ProfileLibraryKey.decode("account-b", ProfileLibraryKey.encode("account-a", "movie:test")))
    }
}
