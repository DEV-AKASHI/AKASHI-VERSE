package com.akashiverse.feature.settings.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.ApiUrlPolicy
import com.akashiverse.core.model.CatalogRegionPreference
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StartDestinationPreference
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.PlaybackSettingsSection
import com.akashiverse.core.ui.component.HavenChoiceRow
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenSubtitlePreview
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenListRow
import com.akashiverse.core.ui.component.HavenTextField
import com.akashiverse.core.ui.component.HavenToggleRow
import com.akashiverse.core.ui.component.HavenTopBar
import com.akashiverse.core.ui.component.havenGlass

/**
 * Ajustes compartidos: URL de `peliapi`, «Explorar» con PIN opcional y listas M3U.
 *
 * Todo se guarda en `SettingsRepository`; la URL se aplica en caliente y el proveedor
 * se vuelve a registrar sin recompilar. El diálogo de PIN usa `Dialog` de Compose para
 * que Atrás lo cierre y el foco quede atrapado, también en TV.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SettingsContent(
    state: SettingsUiState,
    onExploreChange: (Boolean) -> Unit,
    onSubmitPin: (String) -> Unit,
    onCancelPin: () -> Unit,
    onConfigurePin: (String?) -> Unit,
    onSelectQuality: (VideoQualityPreference) -> Unit,
    onSelectAudioLanguage: (String?) -> Unit,
    onSelectMovieAudioLanguage: (String?) -> Unit = {},
    onSelectSeriesAudioLanguage: (String?) -> Unit = {},
    onSelectAnimeAudioLanguage: (String?) -> Unit = {},
    onSubtitlesEnabledChange: (Boolean) -> Unit,
    onSelectSubtitleLanguage: (String?) -> Unit = {},
    onSubtitleFontScaleChange: (Float) -> Unit = {},
    onSubtitleBackgroundChange: (SubtitleBackgroundStyle) -> Unit = {},
    onAutoPlayNextChange: (Boolean) -> Unit,
    onPostPlaybackRecommendationsChange: (Boolean) -> Unit,
    onStartDestinationChange: (StartDestinationPreference) -> Unit = {},
    onCatalogRegionChange: (CatalogRegionPreference) -> Unit = {},
    onDefaultPlaybackSpeedChange: (Float) -> Unit = {},
    onSeekIncrementSecondsChange: (Int) -> Unit = {},
    onRememberPlaybackPositionChange: (Boolean) -> Unit = {},
    onSkipIntroButtonEnabledChange: (Boolean) -> Unit = {},
    onAutoNextCountdownChange: (Int) -> Unit = {},
    onWifiOnlyHighQualityChange: (Boolean) -> Unit = {},
    onWarnOnMobileDataChange: (Boolean) -> Unit = {},
    onSetPeliapiUrl: (String) -> Unit,
    onTestConnection: () -> Unit = {},
    onClearImageCache: () -> Unit = {},
    onClearWatchHistory: () -> Unit = {},
    onAddSource: (name: String, url: String) -> Unit,
    onAddRecommendedSource: (String) -> Unit,
    onRefreshSource: (String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onConsumeMessage: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    onSelectProfile: (String) -> Unit = {},
    onCreateProfile: (String) -> Unit = {},
    onRenameProfile: (String) -> Unit = {},
    onResetPlaybackPreferences: () -> Unit = {},
    onUpdatePreferences: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit = {},
    onResetSection: (PlaybackSettingsSection) -> Unit = {},
    onCheckAppUpdates: () -> Unit = {},
    onDownloadAppUpdate: () -> Unit = {},
    onClearAppUpdateDownloads: () -> Unit = {},
    onAppUpdateFeedback: (String) -> Unit = {},
    onCreateLibraryPairing: () -> Unit = {},
    onJoinLibrary: (String) -> Unit = {},
    onSyncLibrary: () -> Unit = {},
    onUnlinkLibrary: () -> Unit = {},
    onSaveProgramGuide: (String) -> Unit = {},
    onRefreshProgramGuide: () -> Unit = {},
    onVerifyRealDebridToken: (String) -> Unit = {},
    onDisconnectRealDebrid: () -> Unit = {},
    onHybridLiveTvChange: (Boolean) -> Unit = {},
) {
    val spacing = HavenTheme.spacing
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selectedTopic by rememberSaveable { mutableStateOf(0) }
    val topics = listOf("General", "Reproducción", "Audio y subtítulos", "Apariencia", "Conexión y datos", "Almacenamiento", "Contenido", "Fuentes", "Actualizaciones")

    Box(modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (showHeader) HavenTopBar(title = "Ajustes", subtitle = "Preferencias de ${state.activeProfile.name}")
            HavenChoiceRow(
                title = "Apartado", value = topics[selectedTopic], options = topics, selectedIndex = selectedTopic,
                onSelect = { selectedTopic = it; scope.launch { listState.scrollToItem(0) } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.sm),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = spacing.md, bottom = spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(spacing.xl),
            ) {
            if (state.message != null) {
                item(key = "message") {
                    MessageRow(message = state.message, onDismiss = onConsumeMessage)
                }
            }

            if (selectedTopic == 0) item(key = "general") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xl)) {
                ProfilesSection(state, onSelectProfile, onCreateProfile, onRenameProfile)
                if (com.akashiverse.core.ui.component.LocalProfileEntry.current?.signedIn != true)
                    LibrarySyncSection(state.librarySync, onCreateLibraryPairing, onJoinLibrary, onSyncLibrary, onUnlinkLibrary)
                GeneralSection(
                    playback = state.playback,
                    onStartDestinationChange = onStartDestinationChange,
                    onCatalogRegionChange = onCatalogRegionChange,
                    onRememberPlaybackPositionChange = onRememberPlaybackPositionChange,
                )
                }
            }

            if (selectedTopic == 1) item(key = "playback") {
                PublicPlaybackSection(state.playback, onUpdatePreferences, onResetSection)
            }
            if (selectedTopic == 2) item(key = "audio") {
                PublicAudioSection(state.playback, onUpdatePreferences, onResetSection)
            }
            if (selectedTopic == 3) item(key = "appearance") {
                PublicAppearanceSection(state.playback, onUpdatePreferences, onResetSection)
            }
            if (selectedTopic == 4) item(key = "connection") {
                PublicConnectionSection(
                    state = state,
                    update = onUpdatePreferences,
                    reset = onResetSection,
                    test = onTestConnection,
                    onSaveApiUrl = onSetPeliapiUrl,
                )
            }
            if (selectedTopic == 5) item(key = "storage") {
                StorageSection(
                    cacheSizeLabel = state.cacheSizeLabel,
                    onClearImageCache = onClearImageCache,
                    onClearWatchHistory = onClearWatchHistory,
                )
            }

            if (selectedTopic == 6) item(key = "content") {
                ContentSection(
                    state = state,
                    onExploreChange = onExploreChange,
                    onConfigurePin = onConfigurePin,
                )
            }

            if (selectedTopic == 7) item(key = "sources") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                RealDebridSection(
                    state = state,
                    onVerifyAndSave = onVerifyRealDebridToken,
                    onDisconnect = onDisconnectRealDebrid,
                )
                HybridLiveTvSection(
                    enabled = state.hybridLiveTvEnabled,
                    onToggle = onHybridLiveTvChange,
                )
                SourcesSection(
                    state = state,
                    onAddSource = onAddSource,
                    onAddRecommendedSource = onAddRecommendedSource,
                    onRefreshSource = onRefreshSource,
                    onRemoveSource = onRemoveSource,
                )
                GuideSettingsSection(state.programGuide, onSaveProgramGuide, onRefreshProgramGuide)
                }
            }

            if (selectedTopic == 8) item(key = "updates") {
                AppUpdatesSection(
                    state = state,
                    onCheckUpdates = onCheckAppUpdates,
                    onDownloadUpdate = onDownloadAppUpdate,
                    onClearDownloads = onClearAppUpdateDownloads,
                    onInstallFeedback = onAppUpdateFeedback,
                )
            }
            }
        }

        if (state.pinPromptVisible) {
            PinDialog(
                error = state.pinError,
                onCancel = onCancelPin,
                onSubmit = onSubmitPin,
            )
        }
    }
}

private data class SettingsBentoCardSpec(
    val sectionIndex: Int,
    val title: String,
    val value: String,
    val iconRes: Int,
    val accent: Boolean = false,
)

@Composable
private fun SettingsBentoOverview(state: SettingsUiState, open: (Int) -> Unit) {
    val spacing = HavenTheme.spacing
    val columns = if (spacing.gutter >= 40.dp) 3 else 2
    val choices = listOf(
        SettingsBentoCardSpec(0, "Tu perfil", state.activeProfile.name, DesignR.drawable.ic_nav_settings, accent = true),
        SettingsBentoCardSpec(1, "Reproducción", if (state.playback.preferredQuality == VideoQualityPreference.AUTO) "Máxima disponible" else state.playback.preferredQuality.label, DesignR.drawable.ic_haven_play),
        SettingsBentoCardSpec(2, "Audio y subtítulos", "Idiomas y lectura", DesignR.drawable.ic_haven_audio),
        SettingsBentoCardSpec(3, "Apariencia", "Texto y cristal estático", DesignR.drawable.ic_haven_aspect),
        SettingsBentoCardSpec(4, "Conexión y datos", state.playback.wifiQualityMode.label, DesignR.drawable.ic_haven_sliders),
        SettingsBentoCardSpec(5, "Biblioteca y caché", state.cacheSizeLabel, DesignR.drawable.ic_nav_bookmark),
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        choices.chunked(columns).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                row.forEach { card ->
                    HavenFocusableCard(
                        onClick = { open(card.sectionIndex) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = HavenGlassTokens.PanelShape,
                        containerColor = if (card.accent) HavenColors.SurfaceHigh else HavenColors.SurfaceBase,
                        glassStyle = HavenGlassStyle.Panel,
                        selected = card.accent,
                        focusPadding = 2.dp,
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .heightIn(min = if (columns == 3) 96.dp else 104.dp)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .havenGlass(
                                            shape = RoundedCornerShape(10.dp),
                                            tint = HavenColors.SurfaceHigh,
                                            style = HavenGlassStyle.Control,
                                            selected = card.accent,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(card.iconRes),
                                        contentDescription = null,
                                        tint = if (card.accent) HavenColors.AccentBright else HavenColors.AccentPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Icon(
                                    painter = painterResource(DesignR.drawable.ic_haven_chevron_right),
                                    contentDescription = null,
                                    tint = HavenColors.TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    card.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = HavenColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Text(
                                    card.value,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (card.accent) HavenColors.AccentBright else HavenColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = HavenTheme.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter)
            .padding(vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = HavenColors.TextPrimary,
        )
        content()
    }
}

@Composable
private fun GeneralSection(
    playback: PlaybackPreferences,
    onStartDestinationChange: (StartDestinationPreference) -> Unit,
    onCatalogRegionChange: (CatalogRegionPreference) -> Unit,
    onRememberPlaybackPositionChange: (Boolean) -> Unit,
) {
    val spacing = HavenTheme.spacing
    SettingsSection(title = "General") {
        PreferenceChoice("Pantalla al abrir HAVEN", playback.startDestination,
            StartDestinationPreference.entries.map { it to it.label }, onStartDestinationChange)
        PreferenceChoice("Región del catálogo", playback.catalogRegion,
            CatalogRegionPreference.entries.map { it to it.label }, onCatalogRegionChange)

        HavenToggleRow(
            title = "Recordar progreso al salir",
            subtitle = "Reanuda películas y episodios desde el último minuto visto.",
            checked = playback.rememberPlaybackPosition,
            onCheckedChange = onRememberPlaybackPositionChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MessageRow(message: String, onDismiss: () -> Unit) {
    val spacing = HavenTheme.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(20.dp)
                .background(HavenColors.StatusSuccess),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        HavenButton(
            text = "Cerrar",
            onClick = onDismiss,
            variant = HavenButtonVariant.Ghost,
        )
    }
}

@Composable
private fun ProfilesSection(state: SettingsUiState, onSelect: (String) -> Unit, onCreate: (String) -> Unit, onRename: (String) -> Unit) {
    val entry = com.akashiverse.core.ui.component.LocalProfileEntry.current
    if (entry != null) {
        SettingsSection(title = "Perfiles y cuenta") {
            com.akashiverse.core.ui.component.HavenProfileEntry(Modifier.fillMaxWidth())
            Text("Cada perfil conserva su propio progreso y Mi lista.", style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm), verticalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
                HavenButton("Administrar perfiles", entry.openProfiles, variant = HavenButtonVariant.Secondary)
                HavenButton(if (entry.signedIn) "Mi cuenta y dispositivos" else "Iniciar sesión", entry.openAccount, variant = HavenButtonVariant.Ghost)
            }
        }
        return
    }
    var editing by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    SettingsSection(title = "Perfiles") {
        HavenChoiceRow("Perfil activo", state.activeProfile.name, state.profiles.map { it.name },
            state.profiles.indexOfFirst { it.id == state.activeProfile.id },
            onSelect = { index -> state.profiles.getOrNull(index)?.let { onSelect(it.id) } })
        Text("Cada perfil tiene su propio progreso, episodios vistos y Mi lista. El perfil principal conserva tu biblioteca anterior.",
            style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
            if (state.profiles.size < com.akashiverse.core.model.ViewerProfile.MAX_PROFILES) HavenButton("Nuevo perfil", onClick = {
                editing = true; renaming = false; name = ""
            }, variant = HavenButtonVariant.Secondary)
            HavenButton("Cambiar nombre", onClick = { editing = true; renaming = true; name = state.activeProfile.name }, variant = HavenButtonVariant.Ghost)
        }
        if (editing) {
            HavenTextField(name, { name = it.take(24) }, "Nombre del perfil", label = if (renaming) "Cambiar nombre" else "Nuevo perfil", modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
                HavenButton("Guardar perfil", onClick = { if (renaming) onRename(name) else onCreate(name); editing = false }, enabled = name.isNotBlank())
                HavenButton("Cancelar", onClick = { editing = false }, variant = HavenButtonVariant.Ghost)
            }
        }
    }
}

@Composable
internal fun <T> PreferenceChoice(title: String, selected: T, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    val selectedIndex = options.indexOfFirst { it.first == selected }
    com.akashiverse.core.ui.component.HavenChoiceRow(
        title = title, value = options.getOrNull(selectedIndex)?.second ?: selected?.toString().orEmpty(),
        options = options.map { it.second }, selectedIndex = selectedIndex,
        onSelect = { index -> options.getOrNull(index)?.let { onSelect(it.first) } },
    )
}

@Composable
private fun StorageSection(
    cacheSizeLabel: String,
    onClearImageCache: () -> Unit,
    onClearWatchHistory: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    SettingsSection(title = "Almacenamiento y privacidad") {
        Text(
            text = "Caché actual de imágenes y catálogo: $cacheSizeLabel",
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            HavenButton(
                text = "Limpiar caché",
                onClick = onClearImageCache,
                variant = HavenButtonVariant.Secondary,
            )
            HavenButton(
                text = "Borrar historial",
                onClick = onClearWatchHistory,
                variant = HavenButtonVariant.Ghost,
            )
        }
    }
}

@Composable
private fun AdvancedServerSection(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    baseUrl: String,
    connectionStatus: String?,
    isTestingConnection: Boolean,
    onTestConnection: () -> Unit,
    onSave: (String) -> Unit,
) {
    var url by rememberSaveable(baseUrl) { mutableStateOf(baseUrl) }
    val spacing = HavenTheme.spacing

    SettingsSection(title = "Opciones avanzadas") {
        HavenListRow(
            title = "Servidor de catálogo (Haven API)",
            subtitle = if (baseUrl.isBlank()) "Sin URL configurada" else baseUrl,
            onClick = onToggleExpanded,
            trailing = {
                Text(
                    text = if (expanded) "Ocultar" else "Configurar",
                    style = MaterialTheme.typography.labelSmall,
                    color = HavenColors.AccentPrimary,
                )
            },
        )
        if (expanded) {
            Text(
                text = "Se aplica en caliente sin recompilar la app.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            HavenTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = "https://tu-tunel.trycloudflare.com",
                label = "URL pública HTTPS de Haven API",
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSave(url) }),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                HavenButton(
                    text = "Guardar URL",
                    onClick = { onSave(url) },
                )
                HavenButton(
                    text = if (isTestingConnection) "Probando..." else "Probar conexión",
                    onClick = onTestConnection,
                    enabled = !isTestingConnection,
                    variant = HavenButtonVariant.Secondary,
                )
                HavenButton(
                    text = "Restaurar",
                    onClick = {
                        url = ""
                        onSave("")
                    },
                    variant = HavenButtonVariant.Ghost,
                )
            }
            if (connectionStatus != null) {
                Text(
                    text = "Estado: $connectionStatus",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connectionStatus.startsWith("API disponible") || connectionStatus.startsWith("Conectado")) {
                        HavenColors.StatusSuccess
                    } else {
                        HavenColors.StatusWarning
                    },
                )
            }
        }
    }
}

@Composable
private fun ContentSection(
    state: SettingsUiState,
    onExploreChange: (Boolean) -> Unit,
    onConfigurePin: (String?) -> Unit,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    val spacing = HavenTheme.spacing

    SettingsSection(title = "Contenido") {
        HavenToggleRow(
            title = "Explorar",
            subtitle = "Sección para adultos. Desactivada y oculta por defecto.",
            checked = state.exploreEnabled,
            onCheckedChange = onExploreChange,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = "Control parental",
            style = MaterialTheme.typography.labelLarge,
            color = HavenColors.TextPrimary,
            modifier = Modifier.padding(top = spacing.xs),
        )
        Text(
            text = if (state.pinConfigured) {
                "PIN configurado: activar Explorar pedirá el código."
            } else {
                "Sin PIN: activar Explorar no pedirá código."
            },
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
        )
        HavenTextField(
            value = pin,
            onValueChange = { pin = it },
            placeholder = "4 a 6 dígitos",
            label = if (state.pinConfigured) "Cambiar PIN" else "Configurar PIN",
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            HavenButton(
                text = "Guardar PIN",
                onClick = { onConfigurePin(pin) },
                variant = HavenButtonVariant.Secondary,
            )
            if (state.pinConfigured) {
                HavenButton(
                    text = "Quitar PIN",
                    onClick = {
                        pin = ""
                        onConfigurePin(null)
                    },
                    variant = HavenButtonVariant.Ghost,
                )
            }
        }
        val pinError = state.pinError
        if (pinError != null && !state.pinPromptVisible) {
            Text(
                text = pinError,
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.StatusWarning,
            )
        }
    }
}

@Composable
private fun RealDebridSection(
    state: SettingsUiState,
    onVerifyAndSave: (String) -> Unit,
    onDisconnect: () -> Unit,
) {
    var tokenInput by rememberSaveable { mutableStateOf("") }
    val spacing = HavenTheme.spacing

    SettingsSection(title = "Real-Debrid (4K HDR opcional)") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .havenGlass(
                    shape = HavenGlassTokens.PanelShape,
                    tint = HavenColors.SurfaceBase,
                    selected = state.realDebridConfigured,
                    style = HavenGlassStyle.Panel,
                )
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = "Conecta tu token personal de Real-Debrid para desbloquear enlaces 4K HDR y 1080p en caché instantánea (estilo Stremio) y ampliar la sección 4K UHD con estrenos recientes.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            Text(
                text = "Tu token se cifra localmente en este dispositivo (Android Keystore) y nunca se guarda en servidores externos.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            if (state.realDebridConfigured) {
                Text(
                    text = "Estado: ${state.realDebridStatusLabel ?: "Conectado"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = HavenColors.StatusSuccess,
                )
                HavenButton(
                    text = "Desconectar Real-Debrid",
                    onClick = {
                        tokenInput = ""
                        onDisconnect()
                    },
                    variant = HavenButtonVariant.Ghost,
                )
            } else {
                HavenTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    placeholder = "Pega tu token API desde real-debrid.com/apitoken",
                    label = "Token API de Real-Debrid",
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!state.isVerifyingRealDebrid) onVerifyAndSave(tokenInput)
                        },
                    ),
                )
                HavenButton(
                    text = if (state.isVerifyingRealDebrid) "Verificando cuenta…" else "Verificar y conectar",
                    onClick = { onVerifyAndSave(tokenInput) },
                    enabled = !state.isVerifyingRealDebrid && tokenInput.isNotBlank(),
                )
            }
        }
    }
}

@Composable
private fun HybridLiveTvSection(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    SettingsSection(title = "TV en vivo híbrida") {
        HavenToggleRow(
            title = "Incluir canales híbridos (ESPN, DAZN y deportes)",
            subtitle = "Combina los canales nativos con señales deportivas en reproductor integrado sin ventanas emergentes. Películas, series, anime y 4K siempre se reproducen de forma 100 % nativa.",
            checked = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SourcesSection(
    state: SettingsUiState,
    onAddSource: (String, String) -> Unit,
    onAddRecommendedSource: (String) -> Unit,
    onRefreshSource: (String) -> Unit,
    onRemoveSource: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    val spacing = HavenTheme.spacing

    val privateSources = remember(state.sources, state.recommendedSources) {
        val publicIds = state.recommendedSources.map { it.id }.toSet()
        state.sources.filterNot { source ->
            source.id in publicIds ||
                source.id.startsWith("iptv-org:") ||
                source.id.startsWith("freecasthub:") ||
                source.id.startsWith("legalfree:") ||
                source.id.startsWith("nexonic:") ||
                source.id.startsWith("legalstream:") ||
                source.id.startsWith("peliapi:")
        }
    }

    SettingsSection(title = "Lista M3U privada") {
        Text(
            text = "Agrega tu propia lista M3U/M3U8 privada. Las credenciales no se guardan en el repositorio.",
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
        )

        Text(
            text = "Agregar lista propia",
            style = MaterialTheme.typography.titleSmall,
            color = HavenColors.TextPrimary,
            modifier = Modifier.padding(top = spacing.xs),
        )
        HavenTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = "Lista principal",
            label = "Nombre",
            modifier = Modifier.fillMaxWidth(),
        )
        HavenTextField(
            value = url,
            onValueChange = { url = it },
            placeholder = "http://servidor/lista.m3u8",
            label = "URL de la lista",
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onAddSource(name, url) }),
        )
        HavenButton(
            text = "Agregar lista",
            onClick = { onAddSource(name, url) },
        )

        privateSources.forEach { source ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                HavenListRow(
                    title = source.name,
                    subtitle = source.url ?: source.filePath ?: "Contenido incrustado",
                    onClick = { onRefreshSource(source.id) },
                    modifier = Modifier.weight(1f),
                    trailing = {
                        Text(
                            text = "Actualizar",
                            style = MaterialTheme.typography.labelSmall,
                            color = HavenColors.TextSecondary,
                        )
                    },
                )
                HavenButton(
                    text = "Quitar",
                    onClick = { onRemoveSource(source.id) },
                    variant = HavenButtonVariant.Ghost,
                )
            }
        }
    }
}

@Composable
private fun PinDialog(
    error: String?,
    onCancel: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val spacing = HavenTheme.spacing
    val shape = MaterialTheme.shapes.medium

    LaunchedEffect(Unit) { focus.requestFocus() }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .background(HavenColors.SurfaceAlt, shape)
                .border(1.dp, HavenColors.Border, shape)
                .padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "Control parental",
                style = MaterialTheme.typography.titleMedium,
                color = HavenColors.TextPrimary,
            )
            Text(
                text = "Introduce el PIN para activar Explorar.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            HavenTextField(
                value = pin,
                onValueChange = { pin = it },
                placeholder = "4 a 6 dígitos",
                label = "PIN",
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit(pin) }),
            )
            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.StatusWarning,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                HavenButton(
                    text = "Cancelar",
                    onClick = onCancel,
                    variant = HavenButtonVariant.Ghost,
                )
                HavenButton(
                    text = "Aceptar",
                    onClick = { onSubmit(pin) },
                )
            }
        }
    }
}
