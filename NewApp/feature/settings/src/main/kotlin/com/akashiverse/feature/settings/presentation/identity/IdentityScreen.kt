package com.akashiverse.feature.settings.presentation.identity

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.*
import com.akashiverse.core.model.*
import com.akashiverse.core.ui.component.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Production UI is parameterized so device previews use the same components and actions. */
@Composable
fun IdentityScreen(
    page: IdentityPage, profiles: List<ViewerProfile>, activeId: String, account: HavenAccountState,
    editing: ViewerProfile?, busy: Boolean, message: String?, television: Boolean,
    onSelect: (ViewerProfile) -> Unit, onEdit: (ViewerProfile?) -> Unit, onSave: (String, String) -> Unit,
    onDelete: () -> Unit, onBack: () -> Unit, onAccount: () -> Unit, onGoogle: (() -> Unit)?,
    onStartLink: () -> Unit, onCancelLink: () -> Unit, onPreviewCode: (String) -> Unit,
    onScanCode: (() -> Unit)?, onApprove: () -> Unit, onRevoke: (String) -> Unit, onSignOut: () -> Unit, onSync: () -> Unit,
    onRegister: ((String, String, String) -> Unit)? = null,
    onLogin: ((String, String) -> Unit)? = null,
) {
    HavenTheme(spacing = HavenTheme.spacing, typography = MaterialTheme.typography, reduceMotion = true) {
        val spacing = HavenTheme.spacing
        Column(Modifier.fillMaxSize().havenBackdrop().safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.md),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("HAVEN", style = MaterialTheme.typography.titleLarge, color = HavenColors.AccentBright, fontWeight = FontWeight.Bold)
                if (page == IdentityPage.PICKER) HavenButton(if (account.user == null) "Iniciar sesión" else "Mi cuenta", onAccount,
                    variant = HavenButtonVariant.Ghost, enabled = !busy)
                else HavenButton("Volver", if (page == IdentityPage.DEVICE) onCancelLink else onBack,
                    variant = HavenButtonVariant.Ghost, enabled = !busy)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val width = maxWidth
                LazyColumn(Modifier.fillMaxSize().widthIn(max = 1120.dp),
                    contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (message != null) item("message") { Notice(message) }
                    if (busy) item("busy") { Notice("Un momento…") }
                    when (page) {
                        IdentityPage.PICKER -> {
                            item("title") {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                    Title("¿Quién va a ver?")
                                    Text(if (account.user == null) "Perfiles guardados en este dispositivo" else "Tus perfiles, en todas tus pantallas",
                                        style = MaterialTheme.typography.bodyLarge, color = HavenColors.TextSecondary, textAlign = TextAlign.Center)
                                }
                            }
                            item("profiles") {
                                ProfileGrid(profiles, activeId, busy, television, onSelect, onEdit)
                            }
                        }
                        IdentityPage.EDITOR -> item("editor") {
                            ProfileEditor(editing, profiles, account.user != null, busy, television, onSave, onDelete, onBack)
                        }
                        IdentityPage.ACCOUNT -> {
                            item("account-title") { Title(if (account.user == null) "Tu cuenta HAVEN" else "Todo sigue contigo") }
                            if (account.user == null) {
                                item("sign-in") {
                                    Column(Modifier.widthIn(max = 600.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                                        Notice("Crea perfiles con avatares, Mi lista y progreso compartidos entre tus dispositivos.")
                                        Text("Tus perfiles locales se conservarán por separado. Puedes volver a ellos al cerrar sesión.",
                                            style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                                        if (account.configured != true) {
                                            Notice(account.message ?: "Comprobando el servicio de cuentas…")
                                            HavenButton("Volver a comprobar", onAccount, enabled = !busy, variant = HavenButtonVariant.Secondary)
                                        }
                                        if (television) {
                                            HavenButton("Entrar con código o QR desde tu móvil", onStartLink, Modifier.fillMaxWidth(),
                                                variant = HavenButtonVariant.Primary, enabled = !busy && account.configured == true)
                                            Text("Abre HAVEN en un móvil con tu cuenta → Mi cuenta → Vincular otra pantalla.",
                                                style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                                        }
                                        if (account.configured == true && account.passwordAuthEnabled && onRegister != null && onLogin != null) {
                                            PasswordAccountForm(
                                                busy = busy,
                                                onLogin = onLogin,
                                                onRegister = onRegister,
                                            )
                                        }
                                        if (onGoogle != null && (account.googleAuthEnabled || !account.passwordAuthEnabled)) {
                                            HavenButton("Continuar con Google", onGoogle, Modifier.fillMaxWidth(),
                                                variant = if (account.passwordAuthEnabled) HavenButtonVariant.Secondary else HavenButtonVariant.Primary,
                                                enabled = !busy && account.configured == true)
                                            Text("Si es tu primera vez, se creará tu cuenta al continuar.", style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                                        }
                                        if (!television) {
                                            HavenButton("Entrar con otro dispositivo", onStartLink, Modifier.fillMaxWidth(),
                                                variant = HavenButtonVariant.Secondary, enabled = !busy && account.configured == true)
                                            Text("Abre HAVEN en un móvil con tu cuenta para escanear el QR o escribir el código de esta pantalla.",
                                                style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                                        }
                                        HavenButton("Seguir con mis perfiles locales", onBack, variant = HavenButtonVariant.Ghost)
                                    }
                                }
                            } else {
                                item("signed-in") {
                                    Column(Modifier.widthIn(max = 700.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                                        account.user?.username?.takeIf { it.isNotBlank() }?.let { uname ->
                                            Text("@$uname", style = MaterialTheme.typography.titleLarge, color = HavenColors.AccentBright, fontWeight = FontWeight.Bold)
                                        }
                                        Text(account.user?.email.orEmpty(), style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary)
                                        if (account.needsSignIn) Notice("Vuelve a iniciar sesión para conectar con tu cuenta. Tus datos guardados siguen aquí.")
                                        if (account.needsSignIn && onGoogle != null) HavenButton("Volver a entrar con Google", onGoogle, enabled = !busy)
                                        if (account.needsSignIn && onGoogle == null) HavenButton("Volver a vincular esta pantalla", onStartLink, enabled = !busy && account.configured == true)
                                        account.lastSyncedAt?.let {
                                            val time = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
                                                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"))
                                            Text("Última sincronización: $time", style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                                        }
                                        HavenButton("Sincronizar ahora", onSync, enabled = !busy && !account.needsSignIn, variant = HavenButtonVariant.Secondary)
                                        Text("Vincular otra pantalla", style = MaterialTheme.typography.titleLarge, color = HavenColors.TextPrimary)
                                        LinkCodeEntry(busy || account.needsSignIn, onPreviewCode, onScanCode)
                                        account.message?.let { Notice(it) }
                                    }
                                }
                                if (account.devices.isNotEmpty()) item("devices-heading") { Title("Tus dispositivos") }
                                items(account.devices, key = { it.id }) { device ->
                                    Column(Modifier.widthIn(max = 700.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                        Text(device.name, style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary)
                                        if (device.current) Text("Este dispositivo", style = MaterialTheme.typography.bodyMedium, color = HavenColors.AccentBright)
                                        else HavenButton("Cerrar sesión en este dispositivo", { onRevoke(device.id) }, enabled = !busy, variant = HavenButtonVariant.Ghost)
                                    }
                                }
                                item("sign-out") {
                                    var confirm by remember { mutableStateOf(false) }
                                    HavenButton("Cerrar mi sesión aquí", { confirm = true }, enabled = !busy, variant = HavenButtonVariant.Ghost)
                                    if (confirm) ConfirmDialog("¿Cerrar sesión?", "Los perfiles de esta cuenta se conservarán. Volverás a tus perfiles locales.",
                                        { confirm = false; onSignOut() }, { confirm = false })
                                }
                            }
                        }
                        IdentityPage.DEVICE -> item("link-device") {
                            val link = account.link
                            var remainingSec by remember(link?.expiresAt) {
                                mutableStateOf(
                                    link?.let { ((it.expiresAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L) } ?: 0L,
                                )
                            }
                            LaunchedEffect(link?.expiresAt) {
                                val expiresAt = link?.expiresAt ?: return@LaunchedEffect
                                while (true) {
                                    val secs = ((expiresAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                                    remainingSec = secs
                                    if (secs <= 0L) break
                                    kotlinx.coroutines.delay(1000L)
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                                Title("Entra desde tu móvil")
                                Notice("En HAVEN, entra a Mi cuenta → Vincular otra pantalla. Escanea este QR o introduce el código.")
                                if (link != null) {
                                    if (width >= 700.dp) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                                        DeviceQr(link.qrPayload)
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                            DeviceCode(link.code)
                                            val mins = remainingSec / 60L
                                            val secs = remainingSec % 60L
                                            Text(
                                                text = if (remainingSec > 0L) {
                                                    "Esperando confirmación · %d:%02d".format(mins, secs)
                                                } else {
                                                    "El código caducó. Genera uno nuevo."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (remainingSec > 0L) HavenColors.AccentBright else HavenColors.StatusWarning,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    } else {
                                        DeviceQr(link.qrPayload)
                                        DeviceCode(link.code)
                                    }
                                    Text("Confirma el dispositivo desde tu móvil para iniciar sesión aquí automáticamente.",
                                        style = MaterialTheme.typography.bodyLarge, color = HavenColors.TextSecondary, textAlign = TextAlign.Center)
                                }
                                account.message?.let { Notice(it) }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                    HavenButton("Generar otro código", onStartLink, enabled = !busy, variant = HavenButtonVariant.Secondary)
                                    HavenButton("Cancelar", onCancelLink, variant = HavenButtonVariant.Ghost)
                                }
                            }
                        }
                        IdentityPage.APPROVE -> item("approve-device") {
                            val preview = account.preview
                            Column(Modifier.widthIn(max = 620.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                                Title("¿Vincular esta pantalla?")
                                if (preview != null) {
                                    Text(preview.name, style = MaterialTheme.typography.headlineSmall, color = HavenColors.TextPrimary)
                                    DeviceCode(preview.code)
                                    Notice("Confirma que el código coincide con el que aparece en tu otra pantalla. Tendrá acceso a los perfiles de tu cuenta.")
                                    HavenButton("Sí, vincular dispositivo", onApprove, enabled = !busy)
                                }
                                HavenButton("Cancelar", onAccount, enabled = !busy, variant = HavenButtonVariant.Ghost)
                            }
                        }
                        IdentityPage.HIDDEN -> Unit
                    }
                }
            }
        }
    }
}

@Composable private fun Title(value: String) {
    Text(value, style = MaterialTheme.typography.headlineLarge, color = HavenColors.TextPrimary, textAlign = TextAlign.Center)
}
@Composable private fun Notice(value: String) {
    Text(value, Modifier.widthIn(max = 700.dp), style = MaterialTheme.typography.bodyLarge, color = HavenColors.TextSecondary, textAlign = TextAlign.Center)
}

@Composable
private fun ProfileGrid(profiles: List<ViewerProfile>, activeId: String, busy: Boolean, tv: Boolean,
    onSelect: (ViewerProfile) -> Unit, onEdit: (ViewerProfile?) -> Unit) {
    var manage by rememberSaveable { mutableStateOf(false) }
    val spacing = HavenTheme.spacing
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + spacing.md) / (if (tv) 152.dp else 124.dp)).toInt().coerceIn(2, 5)
        val cards = profiles.map { it as ViewerProfile? } + if (profiles.size < 5) listOf(null) else emptyList()
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
            cards.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md), verticalAlignment = Alignment.Top) {
                    row.forEach { profile ->
                        Column(Modifier.width(if (tv) 132.dp else 108.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            HavenFocusableCard(onClick = { if (profile == null || manage) onEdit(profile) else onSelect(profile) },
                                modifier = Modifier.fillMaxWidth().semantics {
                                    contentDescription = if (profile == null) "Crear perfil" else if (manage) "Editar perfil ${profile.name}" else "Elegir perfil ${profile.name}"
                                    selected = profile?.id == activeId
                                }, enabled = !busy, selected = profile?.id == activeId,
                                glassStyle = HavenGlassStyle.Control) {
                                if (profile == null) Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                                    Text("+", style = MaterialTheme.typography.displaySmall, color = HavenColors.AccentBright)
                                } else HavenProfileAvatar(profile.avatarId, Modifier.fillMaxWidth().padding(6.dp))
                            }
                            Text(if (profile == null) "Crear perfil" else profile.name,
                                style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (manage && profile != null) Text("Editar", style = MaterialTheme.typography.bodyMedium, color = HavenColors.AccentBright)
                        }
                    }
                }
            }
            HavenButton(if (manage) "Terminar de administrar" else "Administrar perfiles", { manage = !manage },
                enabled = !busy, variant = HavenButtonVariant.Ghost)
        }
    }
}

@Composable
private fun ProfileEditor(profile: ViewerProfile?, profiles: List<ViewerProfile>, signedIn: Boolean, busy: Boolean, tv: Boolean,
    onSave: (String, String) -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    var name by rememberSaveable(profile?.id) { mutableStateOf(profile?.name.orEmpty()) }
    var avatar by rememberSaveable(profile?.id) { mutableStateOf(profile?.avatarId ?: ProfileAvatar.entries.firstOrNull { a -> profiles.none { it.avatarId == a.id } }?.id ?: "orbit") }
    var confirmDelete by remember { mutableStateOf(false) }
    val spacing = HavenTheme.spacing
    val form: @Composable () -> Unit = {
        HavenTextField(name, { name = it.take(24) }, "¿Cómo te llamas?", label = "Nombre del perfil", modifier = Modifier.fillMaxWidth(), enabled = !busy)
        Text("Elige tu avatar", style = MaterialTheme.typography.titleLarge, color = HavenColors.TextPrimary)
        ProfileAvatar.entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                row.forEach { choice ->
                    HavenFocusableCard(onClick = { avatar = choice.id }, enabled = !busy,
                        modifier = if (tv) Modifier.width(72.dp) else Modifier.weight(1f), selected = avatar == choice.id) {
                        HavenProfileAvatar(choice.id, Modifier.fillMaxWidth().padding(5.dp), choice.label)
                    }
                }
            }
        }
    }
    val buttons: @Composable () -> Unit = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            HavenButton("Guardar perfil", { onSave(name, avatar) }, enabled = !busy && name.isNotBlank())
            HavenButton("Cancelar", onBack, enabled = !busy, variant = HavenButtonVariant.Ghost)
            if (profile != null && profiles.size > 1 && (signedIn || profile.id != ViewerProfile.DEFAULT_ID))
                HavenButton("Eliminar perfil", { confirmDelete = true }, enabled = !busy, variant = HavenButtonVariant.Ghost)
        }
    }
    val avatarName = ProfileAvatar.entries.first { it.id == avatar }.label
    Column(Modifier.widthIn(max = if (tv) 900.dp else 700.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
        Title(if (profile == null) "Un nuevo espacio" else "Editar perfil")
        if (tv) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.width(144.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    HavenProfileAvatar(avatar, Modifier.size(128.dp))
                    Text(avatarName, style = MaterialTheme.typography.bodyLarge, color = HavenColors.AccentBright,
                        textAlign = TextAlign.Center)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.md)) { form(); buttons() }
            }
        } else {
            HavenProfileAvatar(avatar, Modifier.size(96.dp))
            form()
            Text(avatarName, style = MaterialTheme.typography.bodyLarge, color = HavenColors.AccentBright)
            buttons()
        }
        if (confirmDelete) ConfirmDialog("¿Eliminar ${profile?.name}?", "Se eliminará este perfil y su biblioteca. Esta acción no se puede deshacer.",
            { confirmDelete = false; onDelete() }, { confirmDelete = false })
    }
}

@Composable private fun LinkCodeEntry(disabled: Boolean, onPreview: (String) -> Unit, onScan: (() -> Unit)?) {
    var code by rememberSaveable { mutableStateOf("") }
    val parsedCode = remember(code) { HavenDeviceCode.parse(code) }
    val hasConfusableChars = remember(code) {
        code.any { it in setOf('0', '1', 'I', 'L', 'O', 'U') }
    }
    Column(verticalArrangement = Arrangement.spacedBy(HavenTheme.spacing.md)) {
        if (onScan != null) HavenButton("Escanear QR", onScan, enabled = !disabled)
        HavenTextField(
            value = code,
            onValueChange = { raw ->
                val stripped = raw.trim().uppercase().removePrefix("HAVEN:LINK:")
                code = stripped.filter(Char::isLetterOrDigit).take(8)
            },
            placeholder = "ABCD 2345",
            label = "Código de la otra pantalla (8 caracteres)",
            modifier = Modifier.fillMaxWidth(),
            enabled = !disabled,
        )
        if (hasConfusableChars) {
            Text(
                text = "Los códigos de HAVEN no usan 0, 1, I, L, O ni U. Revisa las letras en tu TV.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.StatusWarning,
            )
        }
        HavenButton(
            text = "Revisar dispositivo",
            onClick = { onPreview(parsedCode ?: code) },
            enabled = !disabled && code.length == 8,
            variant = HavenButtonVariant.Secondary,
        )
    }
}
@Composable private fun DeviceCode(code: String) {
    Text(code.chunked(4).joinToString(" "), style = MaterialTheme.typography.headlineLarge,
        color = HavenColors.AccentBright, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
}
@Composable private fun DeviceQr(payload: String) {
    val matrix = remember(payload) { QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 1, 1, mapOf(EncodeHintType.MARGIN to 4)) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(HavenColors.QrPaper)
            .padding(8.dp),
    ) {
        Canvas(
            Modifier
                .size(228.dp)
                .semantics { contentDescription = "QR de vinculación; también puedes escribir el código de ocho caracteres" },
        ) {
            val cell = size.width / matrix.width
            val bleed = 0.6f
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix[x, y]) {
                        drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + bleed, cell + bleed))
                    }
                }
            }
        }
    }
}
@Composable private fun ConfirmDialog(title: String, description: String, confirm: () -> Unit, dismiss: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, containerColor = HavenColors.SurfaceAlt,
        title = { Text(title, color = HavenColors.TextPrimary) }, text = { Text(description, color = HavenColors.TextSecondary) },
        confirmButton = { HavenButton("Confirmar", confirm) }, dismissButton = { HavenButton("Cancelar", dismiss, variant = HavenButtonVariant.Ghost) })
}

@Composable
private fun PasswordAccountForm(
    busy: Boolean,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var identifier by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val spacing = HavenTheme.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .havenGlass(
                shape = HavenGlassTokens.PanelShape,
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Panel,
            )
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            HavenButton(
                text = "Iniciar sesión",
                onClick = { creating = false },
                modifier = Modifier.weight(1f),
                variant = if (!creating) HavenButtonVariant.Primary else HavenButtonVariant.Secondary,
                enabled = !busy,
            )
            HavenButton(
                text = "Crear cuenta",
                onClick = { creating = true },
                modifier = Modifier.weight(1f),
                variant = if (creating) HavenButtonVariant.Primary else HavenButtonVariant.Secondary,
                enabled = !busy,
            )
        }

        if (!creating) {
            HavenTextField(
                value = identifier,
                onValueChange = { identifier = it.take(120) },
                placeholder = "tu@correo.com o tu_usuario",
                label = "Correo o nombre de usuario",
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        } else {
            HavenTextField(
                value = email,
                onValueChange = { email = it.take(120) },
                placeholder = "tu@correo.com",
                label = "Correo electrónico",
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            HavenTextField(
                value = username,
                onValueChange = { username = it.filter { c -> c.isLetterOrDigit() || c in "._-" }.take(24) },
                placeholder = "mi_usuario",
                label = "Nombre de usuario (3–24 caracteres)",
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
            )
        }

        HavenTextField(
            value = password,
            onValueChange = { password = it.take(72) },
            placeholder = if (creating) "Mínimo 8 caracteres" else "Tu contraseña",
            label = "Contraseña",
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            trailing = {
                HavenButton(
                    text = if (showPassword) "Ocultar" else "Ver",
                    onClick = { showPassword = !showPassword },
                    variant = HavenButtonVariant.Ghost,
                    enabled = !busy,
                )
            },
        )

        if (!creating) {
            HavenButton(
                text = "Entrar con contraseña",
                onClick = { onLogin(identifier, password) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && identifier.isNotBlank() && password.isNotEmpty(),
            )
        } else {
            HavenButton(
                text = "Crear cuenta en HAVEN",
                onClick = { onRegister(email, username, password) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && email.contains('@') && username.length >= 3 && password.length >= 8,
            )
        }
    }
}
