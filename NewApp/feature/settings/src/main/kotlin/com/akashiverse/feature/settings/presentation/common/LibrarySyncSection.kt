package com.akashiverse.feature.settings.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.LibrarySyncState
import com.akashiverse.core.ui.component.*

@Composable
internal fun LibrarySyncSection(state: LibrarySyncState, onCreate: () -> Unit, onJoin: (String) -> Unit,
    onSync: () -> Unit, onUnlink: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.pairingCode) { if (state.pairingCode != null) expanded = true }
    var code by rememberSaveable { mutableStateOf("") }
    val spacing = HavenTheme.spacing
    SettingsSection("Continuar en otro dispositivo") {
        HavenButton(if (expanded) "Ocultar opciones" else if (state.linked) "Perfil vinculado · Ver opciones" else "Configurar sincronización",
            { expanded = !expanded }, variant = HavenButtonVariant.Ghost)
        if (!expanded) return@SettingsSection
        Text("Vincula este perfil con otro dispositivo que use la misma Haven API. Se combinan Mi lista, progreso y episodios vistos de películas, series y anime. La biblioteca local sigue disponible sin conexión.",
            style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
        if (state.linked) {
            Text("Perfil vinculado", style = MaterialTheme.typography.titleMedium, color = HavenColors.AccentBright)
            state.lastSyncedAtMs?.let { millis ->
                val formatted = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"))
                Text("Última sincronización: $formatted", style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                HavenButton(if (state.syncing) "Sincronizando…" else "Sincronizar ahora", onSync, enabled = !state.syncing)
                HavenButton("Vincular otro dispositivo", onCreate, enabled = !state.syncing, variant = HavenButtonVariant.Secondary)
                HavenButton("Desvincular", onUnlink, enabled = !state.syncing, variant = HavenButtonVariant.Ghost)
            }
        } else {
            HavenButton("Generar código", onCreate, enabled = !state.syncing)
            Text("Si ya tienes un código, introdúcelo aquí:", style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
            HavenTextField(value = code, onValueChange = { code = it.filter(Char::isDigit).take(8) },
                placeholder = "8 dígitos", label = "Código de vinculación", modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            HavenButton("Vincular este perfil", { onJoin(code) }, enabled = !state.syncing && code.length == 8,
                variant = HavenButtonVariant.Secondary)
        }
        state.pairingCode?.let { value ->
            Text(value.chunked(4).joinToString(" "), style = MaterialTheme.typography.headlineMedium, color = HavenColors.TextPrimary)
            state.pairingExpiresAtMs?.let { millis ->
                val time = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                Text("Introduce este código en el otro dispositivo. Vence a las $time.",
                    style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
            }
        }
        state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary) }
    }
}
