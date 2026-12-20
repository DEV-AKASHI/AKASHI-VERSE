package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.*
import kotlinx.coroutines.flow.StateFlow

interface AccountRepository {
    val state: StateFlow<HavenAccountState>
    suspend fun refresh()
    suspend fun googleChallenge(): GoogleSignInChallenge
    suspend fun signInGoogle(challengeId: String, idToken: String, deviceName: String)
    suspend fun registerAccount(email: String, username: String, password: String, deviceName: String)
    suspend fun loginWithPassword(identifier: String, password: String, deviceName: String)
    suspend fun saveProfile(id: String?, name: String, avatarId: String)
    suspend fun deleteProfile(id: String)
    suspend fun startDeviceLink(deviceName: String)
    suspend fun pollDeviceLink(): Boolean
    suspend fun cancelDeviceLink()
    suspend fun previewDevice(code: String)
    suspend fun approveDevice()
    suspend fun refreshDevices()
    suspend fun revokeDevice(id: String)
    suspend fun signOut()
    suspend fun syncLibrary()
}
