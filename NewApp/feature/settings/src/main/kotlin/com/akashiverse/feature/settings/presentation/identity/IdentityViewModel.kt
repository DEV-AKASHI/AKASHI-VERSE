package com.akashiverse.feature.settings.presentation.identity

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.*
import com.akashiverse.core.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

enum class IdentityPage { PICKER, EDITOR, ACCOUNT, DEVICE, APPROVE, HIDDEN }

@HiltViewModel
class IdentityViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val accounts: AccountRepository,
    private val library: LibraryRepository,
) : ViewModel() {
    val profiles = settings.viewerProfiles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val active = settings.activeProfile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ViewerProfile.Default)
    val account = accounts.state
    val page = MutableStateFlow(IdentityPage.PICKER)
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val editing = MutableStateFlow<ViewerProfile?>(null)
    val canDismissPicker = MutableStateFlow(false)
    private var accountReturn = IdentityPage.PICKER
    private var poll: Job? = null

    private fun action(block: suspend () -> Unit) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true; message.value = null
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { message.value = error.message?.takeIf { it.length <= 240 } ?: "No se pudo completar la operación. Vuelve a intentarlo" }
            finally { busy.value = false }
        }
    }
    fun showProfiles() {
        if (page.value == IdentityPage.HIDDEN) canDismissPicker.value = true
        page.value = IdentityPage.PICKER; message.value = null
    }
    fun showAccount() {
        if (page.value == IdentityPage.HIDDEN || page.value == IdentityPage.PICKER) accountReturn = page.value
        page.value = IdentityPage.ACCOUNT
        action { accounts.refresh(); if (account.value.user != null) accounts.refreshDevices() }
    }
    fun back() {
        when (page.value) {
            IdentityPage.PICKER -> if (canDismissPicker.value) page.value = IdentityPage.HIDDEN
            IdentityPage.ACCOUNT -> page.value = accountReturn
            IdentityPage.DEVICE -> cancelLink()
            IdentityPage.APPROVE -> page.value = IdentityPage.ACCOUNT
            else -> showProfiles()
        }
    }
    fun select(profile: ViewerProfile) = action {
        settings.selectProfile(profile.id); page.value = IdentityPage.HIDDEN
        viewModelScope.launch { runCatching { accounts.syncLibrary() } }
    }
    fun edit(profile: ViewerProfile?) { editing.value = profile; message.value = null; page.value = IdentityPage.EDITOR }
    fun save(name: String, avatarId: String) = action {
        if (settings.accountOwnerId != null) accounts.saveProfile(editing.value?.id, name, avatarId)
        else {
            val id = editing.value?.id ?: run { settings.createProfile(name); settings.currentProfileId }
            settings.updateLocalProfile(id, name, avatarId)
        }
        page.value = IdentityPage.PICKER
    }
    fun delete() = action {
        val profile = requireNotNull(editing.value)
        if (settings.accountOwnerId != null) {
            accounts.deleteProfile(profile.id)
            library.deleteProfileLibrary(profile.id)
        } else {
            require(profile.id != ViewerProfile.DEFAULT_ID)
            library.deleteProfileLibrary(profile.id)
            settings.deleteLocalProfile(profile.id)
        }
        page.value = IdentityPage.PICKER
    }
    fun google(signIn: suspend (GoogleSignInChallenge) -> String) = action {
        val challenge = accounts.googleChallenge()
        val token = signIn(challenge)
        accounts.signInGoogle(challenge.id, token, "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
        page.value = IdentityPage.PICKER
    }
    fun register(email: String, username: String, password: String) = action {
        accounts.registerAccount(email, username, password, "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
        page.value = IdentityPage.PICKER
    }
    fun login(identifier: String, password: String) = action {
        accounts.loginWithPassword(identifier, password, "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
        page.value = IdentityPage.PICKER
    }
    fun startLink() = action {
        accounts.startDeviceLink("HAVEN · ${Build.MODEL}".take(60)); page.value = IdentityPage.DEVICE
        poll?.cancel()
        poll = viewModelScope.launch {
            var consecutiveErrors = 0
            while (page.value == IdentityPage.DEVICE && isActive) {
                delay(3000)
                try {
                    val approved = accounts.pollDeviceLink()
                    consecutiveErrors = 0
                    if (approved) { page.value = IdentityPage.PICKER; break }
                    if (account.value.link?.expiresAt?.let { it <= System.currentTimeMillis() } == true) break
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) {
                    val msg = error.message.orEmpty()
                    val expired = msg.contains("caduc", ignoreCase = true) || msg.contains("no válida", ignoreCase = true)
                    consecutiveErrors++
                    if (expired || consecutiveErrors >= 4) {
                        message.value = msg.ifBlank { "No se pudo consultar la vinculación" }
                        break
                    }
                }
            }
        }
    }
    fun cancelLink() {
        poll?.cancel(); page.value = IdentityPage.ACCOUNT
        viewModelScope.launch { runCatching { accounts.cancelDeviceLink() } }
    }
    fun preview(code: String) = action { accounts.previewDevice(code); page.value = IdentityPage.APPROVE }
    fun scan(scanner: suspend () -> String) = action { accounts.previewDevice(scanner()); page.value = IdentityPage.APPROVE }
    fun approve() = action { accounts.approveDevice(); page.value = IdentityPage.ACCOUNT; accounts.refreshDevices() }
    fun revoke(id: String) = action { accounts.revokeDevice(id) }
    fun signOut() = action { accounts.signOut(); page.value = IdentityPage.PICKER }
    fun sync() = action { accounts.syncLibrary(); message.value = "Biblioteca sincronizada" }
    suspend fun foregroundRefresh() {
        try {
            if (account.value.user != null) { accounts.refresh(); accounts.syncLibrary() }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Cached profiles and progress remain usable offline. */ }
    }
}
