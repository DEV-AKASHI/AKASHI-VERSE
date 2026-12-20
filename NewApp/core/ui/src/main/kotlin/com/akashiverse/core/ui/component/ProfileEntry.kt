package com.akashiverse.core.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors

data class ProfileEntryActions(val name: String, val avatarId: String, val openProfiles: () -> Unit, val openAccount: () -> Unit, val signedIn: Boolean = false)
val LocalProfileEntry = staticCompositionLocalOf<ProfileEntryActions?> { null }

@Composable
fun HavenProfileEntry(modifier: Modifier = Modifier, compact: Boolean = false) {
    val entry = LocalProfileEntry.current ?: return
    HavenFocusableCard(onClick = entry.openProfiles, modifier = modifier, focusPadding = 0.dp) {
        Row(Modifier.padding(if (compact) 6.dp else 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HavenProfileAvatar(entry.avatarId, Modifier.size(if (compact) 36.dp else 44.dp), "Cambiar perfil: ${entry.name}")
            if (!compact) Column(Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary, maxLines = 1)
                Text("Cambiar perfil", style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)
            }
        }
    }
}
