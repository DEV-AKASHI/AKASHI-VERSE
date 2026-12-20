package com.akashiverse.feature.settings.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.*
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenChoiceRow
import com.akashiverse.core.ui.component.HavenSubtitlePreview
import com.akashiverse.core.ui.component.HavenTextField
import com.akashiverse.core.ui.component.HavenToggleRow
import com.akashiverse.core.ui.component.havenGlass

internal val publicAudioLanguages = listOf("es-419" to "Español latino", "es-ES" to "Castellano",
    "es" to "Español", "en" to "Inglés", "ja" to "Japonés", "pt" to "Portugués", "fr" to "Francés", "ko" to "Coreano", "original" to "Original")

@Composable
internal fun PublicPlaybackSection(p: PlaybackPreferences, update: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit,
    reset: (PlaybackSettingsSection) -> Unit) {
    SettingsSection("Reproducción") {
        Hint("Preferencias de tu perfil. Cada título puede tener su propia configuración.")
        PreferenceChoice("Calidad máxima", p.preferredQuality,
            VideoQualityPreference.entries.map { it to if (it == VideoQualityPreference.AUTO) "Máxima disponible" else it.label }) { v -> update { it.copy(preferredQuality = v) } }
        Hint("El reproductor muestra las resoluciones reales de cada fuente. La conexión puede aplicar un límite adicional.")
        PreferenceChoice("Mejora de imagen (Nitidez GPU)", p.imageEnhancement,
            ImageEnhancementMode.entries.map { it to it.label }) { v -> update { it.copy(imageEnhancement = v) } }
        Hint("Realce adaptativo de bordes por GPU (estilo CAS/FSR) para 720p, 1080p y anime. Se pausa automáticamente en 4K nativo.")
        PreferenceChoice("Velocidad inicial", p.defaultPlaybackSpeed, listOf(0.75f, 1f, 1.25f, 1.5f, 2f).map { it to "${it}×" }) { v -> update { it.copy(defaultPlaybackSpeed = v) } }
        Toggle("Siguiente episodio automático", "El aviso aparece 60 segundos antes del final.", p.autoPlayNextEpisode) { v -> update { it.copy(autoPlayNextEpisode = v) } }
        if (p.autoPlayNextEpisode) PreferenceChoice("Cuenta regresiva", p.autoNextCountdownSeconds,
            listOf(5, 10, 15, 20, 30).map { it to "$it segundos" }) { v -> update { it.copy(autoNextCountdownSeconds = v) } }
        Toggle("Recomendaciones al finalizar", "Sugerencias para elegir qué ver después.", p.postPlaybackRecommendations) { v -> update { it.copy(postPlaybackRecommendations = v) } }
        Toggle("Mostrar Saltar intro", "Acceso manual al comienzo de series y anime.", p.skipIntroButtonEnabled) { v -> update { it.copy(skipIntroButtonEnabled = v) } }
        Toggle("Adelantar con doble toque", "Activa el gesto a izquierda o derecha del video.", p.doubleTapSeekEnabled) { v -> update { it.copy(doubleTapSeekEnabled = v) } }
        PreferenceChoice("Duración del salto", p.seekIncrementSeconds, listOf(5, 10, 15, 30).map { it to "$it segundos" }) { v -> update { it.copy(seekIncrementSeconds = v) } }
        PreferenceChoice("Ocultar controles después de", p.controlsTimeoutSeconds, listOf(3, 5, 8, 10, 0).map { it to if (it == 0) "Mantener visibles" else "$it segundos" }) { v -> update { it.copy(controlsTimeoutSeconds = v) } }
        ResetSection(PlaybackSettingsSection.PLAYBACK, reset)
    }
}

@Composable
internal fun PublicAudioSection(p: PlaybackPreferences, update: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit,
    reset: (PlaybackSettingsSection) -> Unit) {
    SettingsSection("Audio y subtítulos") {
        Hint("Se busca el primer idioma disponible. Solo se cambian pistas o fuentes del mismo contenido; el minuto se conserva.")
        listOf(MediaType.MOVIE to "Películas", MediaType.SERIES to "Series", MediaType.ANIME to "Anime", MediaType.LIVE to "TV y deportes").forEach { (type, title) ->
            val order = p.audioPriorityFor(type).let { if ("original" in it) it else it + "original" }
            AudioPriorityEditor(title, order) { updated -> update { it.copy(audioLanguagePriorities = it.audioLanguagePriorities + (type to updated)) } }
        }
        Hint("Original conserva la pista predeterminada de la fuente, sin suponer un idioma. Un doblaje solo aparece si la fuente lo ofrece.")
        Toggle("Subtítulos si falta mi idioma", "Activa una pista disponible si el audio elegido no coincide con tu primera opción. Puedes apagarlos durante la reproducción.", p.subtitlesOnAudioFallback) { v -> update { it.copy(subtitlesOnAudioFallback = v) } }
        Toggle("Subtítulos automáticos", "Los subtítulos pegados a la imagen no se pueden ocultar ni sincronizar por separado.", p.subtitlesEnabled) { v -> update { it.copy(subtitlesEnabled = v) } }
        PreferenceChoice("Idioma de subtítulos", p.preferredSubtitleLanguage, listOf("es" to "Español", "en" to "Inglés", "pt" to "Portugués", null to "Automático")) { v -> update { it.copy(preferredSubtitleLanguage = v) } }
        PreferenceChoice("Tamaño de subtítulos", p.subtitleFontScale, listOf(0.85f to "Pequeño", 1f to "Normal", 1.25f to "Grande", 1.5f to "Muy grande")) { v -> update { it.copy(subtitleFontScale = v) } }
        PreferenceChoice("Fondo", p.subtitleBackground, SubtitleBackgroundStyle.entries.map { it to it.label }) { v -> update { it.copy(subtitleBackground = v) } }
        PreferenceChoice("Color", p.subtitleTextColor, SubtitleTextColor.entries.map { it to it.label }) { v -> update { it.copy(subtitleTextColor = v) } }
        PreferenceChoice("Posición", p.subtitlePosition, SubtitlePosition.entries.map { it to it.label }) { v -> update { it.copy(subtitlePosition = v) } }
        Hint("La sincronización se ajusta desde el reproductor y se puede guardar para ese título; así no afecta a los demás.")
        HavenSubtitlePreview(p.subtitleFontScale, p.subtitleBackground.alpha, textColor = captionColor(p.subtitleTextColor), bottomPadding = p.subtitlePosition.bottomPadding)
        ResetSection(PlaybackSettingsSection.AUDIO_SUBTITLES, reset)
    }
}

@Composable
private fun AudioPriorityEditor(title: String, order: List<String>, save: (List<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary)
        order.forEachIndexed { index, language ->
            HavenChoiceRow("${index + 1}. ${publicAudioLanguages.firstOrNull { it.first == language }?.second ?: language}",
                if (index == 0) "Primera opción" else "Si la anterior no está disponible",
                publicAudioLanguages.map { it.second }, publicAudioLanguages.indexOfFirst { it.first == language },
                onSelect = { selected ->
                    val code = publicAudioLanguages[selected].first
                    val next = order.toMutableList().apply { this[index] = code }.distinct()
                    save(if (code == "original" && index == 0) listOf("original") else next.filterNot { it == "original" } + "original")
                })
            if (language != "original") Row(horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
                if (index > 0) HavenButton("Subir", onClick = { save(order.toMutableList().apply { add(index - 1, removeAt(index)) }) }, variant = HavenButtonVariant.Ghost)
                if (index < order.lastIndex && order[index + 1] != "original") HavenButton("Bajar", onClick = { save(order.toMutableList().apply { add(index + 1, removeAt(index)) }) }, variant = HavenButtonVariant.Ghost)
                HavenButton("Quitar", onClick = { save(order.filterIndexed { i, _ -> i != index }.ifEmpty { listOf("original") }) }, variant = HavenButtonVariant.Ghost)
            }
        }
        if (order.size < 5) HavenButton("Añadir idioma", onClick = {
            val extra = publicAudioLanguages.firstOrNull { it.first != "original" && it.first !in order }?.first
            if (extra != null) save(order.filterNot { it == "original" } + extra + "original")
        }, variant = HavenButtonVariant.Secondary)
    }
}

@Composable
internal fun PublicAppearanceSection(p: PlaybackPreferences, update: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit,
    reset: (PlaybackSettingsSection) -> Unit) {
    SettingsSection("Apariencia y accesibilidad") {
        PreferenceChoice("Tamaño del texto", p.interfaceTextScale, listOf(1f to "Normal", 1.15f to "Grande", 1.3f to "Muy grande")) { v -> update { it.copy(interfaceTextScale = v) } }
        Hint("Se combina con el tamaño de texto de Android. Los botones mantienen su área de interacción.")
        Text("Interfaz sin animaciones", style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary)
        Hint("El vidrio, las transiciones y el foco son estáticos para mantener una navegación ligera en móvil y TV.")
        ResetSection(PlaybackSettingsSection.APPEARANCE, reset)
    }
}

@Composable
internal fun PublicConnectionSection(
    state: SettingsUiState,
    update: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit,
    reset: (PlaybackSettingsSection) -> Unit,
    test: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSaveApiUrl: (String) -> Unit = {},
) {
    val p = state.playback
    val friendlyStatus = state.connectionStatus?.let { raw ->
        when {
            raw.startsWith("API disponible") || raw.startsWith("Conectado") || raw.startsWith("Servicio disponible") ->
                "Servicio disponible"
            raw.startsWith("Probando") || raw.startsWith("Comprobando") ->
                "Comprobando estado del servicio…"
            else ->
                "No pudimos verificar el servicio en este momento"
        }
    }
    val statusHealthy = friendlyStatus == "Servicio disponible"

    SettingsSection("Conexión y datos") {
        PreferenceChoice("Calidad en Wi-Fi", p.wifiQualityMode, StreamingQualityMode.entries.map { it to it.label }) { v -> update { it.copy(wifiQualityMode = v) } }
        PreferenceChoice("Calidad con datos móviles", p.mobileQualityMode, StreamingQualityMode.entries.map { it to it.label }) { v -> update { it.copy(mobileQualityMode = v) } }
        PreferenceChoice("Calidad en TV", p.tvQualityMode, StreamingQualityMode.entries.map { it to it.label }) { v -> update { it.copy(tvQualityMode = v) } }
        Hint("Equilibrada limita a 1080p en Wi-Fi y TV, o 720p en datos móviles. Ahorro de datos limita a 480p.")
        Toggle("Avisar al usar datos móviles", "Muestra un aviso al reproducir sin conexión Wi-Fi.", p.warnOnMobileData) { v -> update { it.copy(warnOnMobileData = v) } }
        HavenButton(
            text = if (state.isTestingConnection) "Comprobando servicio…" else "Comprobar estado del servicio",
            onClick = test,
            enabled = !state.isTestingConnection,
            variant = HavenButtonVariant.Secondary,
        )
        friendlyStatus?.let { status ->
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = if (statusHealthy) HavenColors.StatusSuccess else HavenColors.StatusWarning,
            )
        }
        state.connectionCheckedAtMs?.let {
            Hint("Última comprobación: " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)))
        }
        ResetSection(PlaybackSettingsSection.CONNECTION, reset)
    }
}

@Composable
internal fun captionColor(color: SubtitleTextColor) = when (color) {
    SubtitleTextColor.WHITE -> HavenColors.TextPrimary
    SubtitleTextColor.YELLOW -> HavenColors.SubtitleYellow
    SubtitleTextColor.CYAN -> HavenColors.AccentBright
}

@Composable
private fun Hint(text: String) { Text(text, style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary) }
@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, change: (Boolean) -> Unit) {
    HavenToggleRow(title = title, subtitle = subtitle, checked = checked, onCheckedChange = change, modifier = Modifier.fillMaxWidth())
}
@Composable
private fun ResetSection(section: PlaybackSettingsSection, reset: (PlaybackSettingsSection) -> Unit) {
    HavenButton("Restablecer este apartado", onClick = { reset(section) }, variant = HavenButtonVariant.Secondary)
}
