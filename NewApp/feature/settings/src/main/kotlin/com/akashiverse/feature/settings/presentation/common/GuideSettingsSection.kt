package com.akashiverse.feature.settings.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.ProgramGuideState
import com.akashiverse.core.ui.component.*

@Composable
internal fun GuideSettingsSection(guide: ProgramGuideState, onSave: (String) -> Unit, onRefresh: () -> Unit) {
    var draft by rememberSaveable(guide.url) { mutableStateOf(guide.url) }
    SettingsSection("Programación de canales") {
        Text("Añade una guía XMLTV por HTTPS para ver Ahora y Después. El identificador del canal debe coincidir con el de tu lista. Usa una guía regional; si no hay datos, se conserva la vista normal del canal.",
            style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
        HavenTextField(value = draft, onValueChange = { draft = it }, placeholder = "https://…/guia.xml",
            label = "URL de la guía", modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
            HavenButton(if (guide.refreshing) "Actualizando guía…" else "Guardar y actualizar",
                onClick = { onSave(draft) }, enabled = !guide.refreshing && draft.isNotBlank())
            if (guide.url.isNotBlank()) {
                HavenButton("Actualizar", onClick = onRefresh, enabled = !guide.refreshing, variant = HavenButtonVariant.Ghost)
                HavenButton("Quitar guía", onClick = { onSave("") }, enabled = !guide.refreshing, variant = HavenButtonVariant.Ghost)
            }
        }
        Text(guide.error ?: if (guide.updatedAtMs != null) "${guide.programCount} programas cargados" else "Guía opcional sin configurar",
            style = MaterialTheme.typography.bodyMedium,
            color = if (guide.error != null) HavenColors.StatusWarning else HavenColors.TextSecondary)
    }
}
