package com.akashiverse.feature.settings.presentation.identity

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.akashiverse.core.model.GoogleSignInChallenge
import com.akashiverse.core.ui.component.LocalProfileEntry
import com.akashiverse.core.ui.component.ProfileEntryActions
import kotlinx.coroutines.delay

@Composable
fun HavenIdentityHost(
    television: Boolean = false,
    googleSignIn: (suspend (GoogleSignInChallenge) -> String)? = null,
    scanCode: (suspend () -> String)? = null,
    viewModel: IdentityViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val page by viewModel.page.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val active by viewModel.active.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val editing by viewModel.editing.collectAsStateWithLifecycle()
    val canDismissPicker by viewModel.canDismissPicker.collectAsStateWithLifecycle()
    val contentState = rememberSaveableStateHolder()
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { delay(30000); viewModel.foregroundRefresh() }
        }
    }
    BackHandler(enabled = page != IdentityPage.HIDDEN && (page != IdentityPage.PICKER || canDismissPicker)) {
        viewModel.back()
    }
    CompositionLocalProvider(LocalProfileEntry provides ProfileEntryActions(active.name, active.avatarId,
        viewModel::showProfiles, viewModel::showAccount, account.user != null)) {
        if (page == IdentityPage.HIDDEN) contentState.SaveableStateProvider(active.id) { content() }
        else IdentityScreen(
            page = page, profiles = profiles, activeId = active.id, account = account, editing = editing,
            busy = busy || account.initializing, message = message, television = television,
            onSelect = viewModel::select, onEdit = viewModel::edit, onSave = viewModel::save,
            onDelete = viewModel::delete, onBack = viewModel::back, onAccount = viewModel::showAccount,
            onGoogle = googleSignIn?.let { { viewModel.google(it) } },
            onRegister = viewModel::register,
            onLogin = viewModel::login,
            onStartLink = viewModel::startLink,
            onCancelLink = viewModel::cancelLink, onPreviewCode = viewModel::preview,
            onScanCode = scanCode?.let { { viewModel.scan(it) } }, onApprove = viewModel::approve,
            onRevoke = viewModel::revoke, onSignOut = viewModel::signOut, onSync = viewModel::sync,
        )
    }
}
