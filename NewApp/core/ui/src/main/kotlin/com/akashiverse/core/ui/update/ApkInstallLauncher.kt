package com.akashiverse.core.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/** Resultado de intentar abrir el instalador nativo de Android para un APK descargado. */
sealed interface ApkInstallLaunchResult {
    data object Launched : ApkInstallLaunchResult
    data object NeedsUnknownSourcesPermission : ApkInstallLaunchResult
    data class Failed(val reason: String) : ApkInstallLaunchResult
}

/**
 * Lanza el instalador de paquetes del sistema usando `FileProvider` (`content://`),
 * compatible con móvil y Android TV desde API 26 hasta API 36.
 */
object ApkInstallLauncher {

    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }

    fun openUnknownSourcesSettings(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } else {
            false
        }
    }.getOrDefault(false)

    fun launchInstall(context: Context, apkFilePath: String): ApkInstallLaunchResult {
        val apkFile = File(apkFilePath)
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return ApkInstallLaunchResult.Failed("El archivo de actualización ya no existe. Vuelve a descargarlo.")
        }
        if (!canInstallPackages(context)) {
            openUnknownSourcesSettings(context)
            return ApkInstallLaunchResult.NeedsUnknownSourcesPermission
        }
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ApkInstallLaunchResult.Launched
        }.getOrElse { error ->
            ApkInstallLaunchResult.Failed(
                error.message ?: "No se pudo abrir el instalador del sistema.",
            )
        }
    }
}
