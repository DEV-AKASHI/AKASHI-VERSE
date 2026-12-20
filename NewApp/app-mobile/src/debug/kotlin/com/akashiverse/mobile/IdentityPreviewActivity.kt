package com.akashiverse.mobile

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.akashiverse.core.designsystem.theme.*
import com.akashiverse.core.model.*
import com.akashiverse.feature.settings.presentation.identity.*

/** Visual fixtures exercise the production components; no account is created by this activity. */
class IdentityPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = intent.getBooleanExtra("tv", false)
        requestedOrientation = if (tv) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (tv) WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        setContent {
            var profiles by remember { mutableStateOf(listOf(ViewerProfile.Default,
                ViewerProfile("luna", "Luna", "fox"), ViewerProfile("mateo", "Mateo", "owl"), ViewerProfile("visitas", "Invitados", "robot"))) }
            var page by remember { mutableStateOf(when (intent.getStringExtra("scene")) {
                "editor" -> IdentityPage.EDITOR; "device" -> IdentityPage.DEVICE; "account" -> IdentityPage.ACCOUNT
                "approve" -> IdentityPage.APPROVE; else -> IdentityPage.PICKER
            }) }
            var edited by remember { mutableStateOf<ViewerProfile?>(profiles[1]) }
            var active by remember { mutableStateOf("principal") }
            var message by remember { mutableStateOf<String?>(null) }
            val account = HavenAccountState(initializing = false, configured = true,
                user = if (page == IdentityPage.ACCOUNT || page == IdentityPage.APPROVE) HavenAccountUser("qa", "demo@example.invalid") else null,
                link = AccountDeviceLink("ABCD2345", "HAVEN:LINK:ABCD2345", System.currentTimeMillis() + 300000),
                preview = DeviceLinkPreview("ABCD2345", "HAVEN · TV de sala", System.currentTimeMillis() + 300000))
            HavenTheme(spacing = if (tv) HavenSpacing.Tv else HavenSpacing(), typography = if (tv) HavenTvTypography else HavenTypography, reduceMotion = true) {
                IdentityScreen(page, profiles, active, account, edited, false, message, tv,
                    onSelect = { active = it.id; message = "Perfil ${it.name} seleccionado" },
                    onEdit = { edited = it; page = IdentityPage.EDITOR },
                    onSave = { name, avatar ->
                        val next = ViewerProfile(edited?.id ?: "qa-new", name, avatar)
                        profiles = if (edited == null) profiles + next else profiles.map { if (it.id == next.id) next else it }
                        page = IdentityPage.PICKER
                    },
                    onDelete = { profiles = profiles.filterNot { it.id == edited?.id }; page = IdentityPage.PICKER },
                    onBack = { page = IdentityPage.PICKER }, onAccount = { page = IdentityPage.ACCOUNT }, onGoogle = null,
                    onStartLink = { page = IdentityPage.DEVICE }, onCancelLink = { page = IdentityPage.ACCOUNT },
                    onPreviewCode = { page = IdentityPage.APPROVE }, onScanCode = null,
                    onApprove = { page = IdentityPage.ACCOUNT; message = "Dispositivo autorizado (escena de prueba)" },
                    onRevoke = {}, onSignOut = { page = IdentityPage.PICKER }, onSync = { message = "Escena visual de prueba" })
            }
        }
    }
}
