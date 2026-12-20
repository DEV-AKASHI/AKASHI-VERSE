package com.akashiverse.core.data

import com.akashiverse.core.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class IdentityProfilesTest {
    private val ownerA = "11111111-1111-4111-8111-111111111111"
    private val ownerB = "22222222-2222-4222-8222-222222222222"
    private val profileA = ViewerProfile("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", "Ana", "fox")
    private val profileB = ViewerProfile("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb", "Beto", "owl")
    @Test fun oldTwoFieldProfileRecordsMigrateWithoutLosingNamesOrTheLegacyLibrary() = runTest {
        val storage = SettingsMemoryPreferences()
        storage.edit().putStringSet("viewer.profiles", setOf("principal|UHJpbmNpcGFs")).apply()
        val repo = SettingsRepositoryImpl(storage)
        assertEquals(ViewerProfile.Default, repo.activeProfile.first())
        repo.updateLocalProfile("principal", "Mi espacio", "cat")
        val restarted = SettingsRepositoryImpl(storage)
        assertEquals("principal", restarted.currentProfileId)
        assertEquals("cat", restarted.activeProfile.first().avatarId)
        assertEquals("Mi espacio", restarted.activeProfile.first().name)
    }
    @Test fun accountsAndGuestProfilesKeepIndependentListsAvatarsAndCurrentSelectionAcrossRestart() = runTest {
        val storage = SettingsMemoryPreferences(); var repo = SettingsRepositoryImpl(storage)
        repo.createProfile("Familia"); val guestId = repo.currentProfileId
        repo.updateLocalProfile(guestId, "Familia", "bear")
        repo.useAccountProfiles(ownerA, listOf(profileA))
        assertEquals(profileA, repo.activeProfile.first())
        repo = SettingsRepositoryImpl(storage)
        assertEquals(ownerA, repo.accountOwnerId); assertEquals(profileA, repo.activeProfile.first())
        repo.useAccountProfiles(ownerB, listOf(profileB))
        assertEquals(listOf(profileB), repo.viewerProfiles.first())
        repo.useAccountProfiles(null)
        assertNull(repo.accountOwnerId); assertEquals(guestId, repo.currentProfileId)
        assertEquals("bear", repo.activeProfile.first().avatarId)
        repo.useAccountProfiles(ownerA, listOf(profileA))
        assertEquals(profileA.id, repo.currentProfileId)
    }
    @Test fun profileOrderAndEditsPersistAndThePrincipalCannotBeDeleted() = runTest {
        val storage = SettingsMemoryPreferences(); val repo = SettingsRepositoryImpl(storage)
        repo.createProfile("Uno"); val first = repo.currentProfileId
        repo.createProfile("Dos"); val second = repo.currentProfileId
        assertEquals(listOf("principal", first, second), SettingsRepositoryImpl(storage).viewerProfiles.first().map { it.id })
        assertTrue(runCatching { repo.deleteLocalProfile("principal") }.isFailure)
        repo.deleteLocalProfile(second)
        assertEquals("principal", repo.currentProfileId)
        assertFalse(SettingsRepositoryImpl(storage).viewerProfiles.first().any { it.id == second })
    }
    @Test fun cloudProfilesCannotUseLegacyGuestIdsOrBypassAccountWrites() = runTest {
        val repo = SettingsRepositoryImpl(SettingsMemoryPreferences())
        assertTrue(runCatching { repo.useAccountProfiles(ownerA, listOf(ViewerProfile.Default)) }.isFailure)
        repo.useAccountProfiles(ownerA, listOf(profileA))
        assertTrue(runCatching { repo.createProfile("Local bypass") }.isFailure)
        assertTrue(runCatching { repo.updateLocalProfile(profileA.id, "Bypass", "fox") }.isFailure)
    }
}
