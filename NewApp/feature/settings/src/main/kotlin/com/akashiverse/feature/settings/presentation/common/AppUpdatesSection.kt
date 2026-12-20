package com.akashiverse.feature.settings.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.AppUpdateState
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.ui.update.ApkInstallLaunchResult
import com.akashiverse.core.ui.update.ApkInstallLauncher
import java.util.Locale

/**
 * Sección de actualizaciones internas vía GitHub Releases (móvil y Android TV).
 * Usa cristal estático sin animaciones decorativas y botones accesibles de 48 dp.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppUpdatesSection(
    state: SettingsUiState,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onClearDownloads: () -> Unit,
    onInstallFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val spacing = HavenTheme.spacing
    val updateState = state.appUpdateState

    val versionBadge = buildString {
        append("HAVEN v")
        append(state.appVersionName.ifBlank { "0.1.0" })
        if (state.appVersionCode > 0) append(" (${state.appVersionCode})")
    }

    SettingsSection("Actualizaciones") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = versionBadge,
                style = MaterialTheme.typography.labelLarge,
                color = HavenColors.TextPrimary,
                modifier = Modifier
                    .havenGlass(
                        shape = HavenGlassTokens.PillShape,
                        tint = HavenColors.SurfaceBase,
                        style = HavenGlassStyle.Control,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            if (state.githubUpdatesRepo.isNotBlank()) {
                Text(
                    text = "GitHub · ${state.githubUpdatesRepo}",
                    style = MaterialTheme.typography.labelLarge,
                    color = HavenColors.AccentBright,
                    modifier = Modifier
                        .havenGlass(
                            shape = HavenGlassTokens.PillShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Control,
                            selected = true,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Text(
            text = "Consulta nuevas versiones en GitHub Releases, valida integridad SHA-256 y conserva tus datos al actualizar.",
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
        )

        when (updateState) {
            AppUpdateState.Idle -> {
                HavenButton(
                    text = "Buscar actualizaciones",
                    onClick = onCheckUpdates,
                    variant = HavenButtonVariant.Secondary,
                )
            }

            AppUpdateState.Checking -> {
                Text(
                    text = "Consultando GitHub Releases…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.AccentBright,
                )
            }

            is AppUpdateState.UpToDate -> {
                Text(
                    text = updateState.note ?: "HAVEN v${updateState.currentVersion} está actualizado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.StatusSuccess,
                )
                HavenButton(
                    text = "Buscar actualizaciones",
                    onClick = onCheckUpdates,
                    variant = HavenButtonVariant.Secondary,
                )
            }

            is AppUpdateState.Available -> {
                val release = updateState.release
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .havenGlass(
                            shape = HavenGlassTokens.ControlShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Panel,
                            selected = true,
                        )
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = "Nueva versión disponible: v${release.versionName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = HavenColors.AccentBright,
                    )
                    val meta = buildList {
                        add(release.assetName)
                        if (release.assetSizeBytes > 0L) add(formatMegabytes(release.assetSizeBytes))
                        if (!release.expectedSha256.isNullOrBlank()) add("SHA-256 verificado")
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                    )
                    if (release.releaseNotes.isNotBlank()) {
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = HavenColors.TextPrimary.copy(alpha = 0.90f),
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = spacing.xs),
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HavenButton(
                        text = "Descargar actualización",
                        onClick = onDownloadUpdate,
                    )
                    HavenButton(
                        text = "Volver a comprobar",
                        onClick = onCheckUpdates,
                        variant = HavenButtonVariant.Ghost,
                    )
                }
            }

            is AppUpdateState.Downloading -> {
                val fraction = updateState.progressFraction
                val percentText = fraction?.let { "${(it * 100).toInt()} %" } ?: "Descargando…"
                val sizeText = if (updateState.totalBytes > 0L) {
                    "${formatMegabytes(updateState.bytesDownloaded)} / ${formatMegabytes(updateState.totalBytes)}"
                } else {
                    formatMegabytes(updateState.bytesDownloaded)
                }
                Text(
                    text = "Descargando v${updateState.release.versionName} · $sizeText ($percentText)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.AccentBright,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(HavenColors.SurfaceHigh),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction ?: 0.25f)
                            .height(6.dp)
                            .background(HavenColors.AccentBright, RoundedCornerShape(3.dp)),
                    )
                }
            }

            is AppUpdateState.Verifying -> {
                Text(
                    text = "Verificando integridad SHA-256 de v${updateState.release.versionName}…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.AccentBright,
                )
            }

            is AppUpdateState.ReadyToInstall -> {
                Text(
                    text = "HAVEN v${updateState.release.versionName} descargado y verificado. Listo para instalar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.StatusSuccess,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HavenButton(
                        text = "Instalar ahora",
                        onClick = {
                            when (val result = ApkInstallLauncher.launchInstall(context, updateState.apkFilePath)) {
                                ApkInstallLaunchResult.Launched -> Unit
                                ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                                    onInstallFeedback("Activa «Permitir desde esta fuente» para HAVEN y vuelve a pulsar «Instalar ahora».")
                                }
                                is ApkInstallLaunchResult.Failed -> {
                                    onInstallFeedback(result.reason)
                                }
                            }
                        },
                    )
                    HavenButton(
                        text = "Eliminar descarga",
                        onClick = onClearDownloads,
                        variant = HavenButtonVariant.Ghost,
                    )
                }
            }

            is AppUpdateState.Error -> {
                Text(
                    text = updateState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.StatusWarning,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    if (updateState.release != null) {
                        HavenButton(
                            text = "Reintentar descarga",
                            onClick = onDownloadUpdate,
                        )
                    }
                    HavenButton(
                        text = "Comprobar de nuevo",
                        onClick = onCheckUpdates,
                        variant = HavenButtonVariant.Secondary,
                    )
                }
            }
        }
    }
}

private fun formatMegabytes(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes.coerceAtLeast(0L) / (1024.0 * 1024.0))
