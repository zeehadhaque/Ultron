package com.ultron.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UltronUpdate(
    val versionName: String,
    val apkUrl: String
)

object UpdateManager {
    private const val RELEASE_API =
        "https://api.github.com/repos/zeehadhaque/Ultron/releases/latest"

    suspend fun checkForUpdate(currentVersion: String): UltronUpdate? =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ULTRON-Android-App")
                }

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext null
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val release = JSONObject(body)
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) {
                    return@withContext null
                }

                val tag = release.optString("tag_name").removePrefix("v")
                val assets = release.optJSONArray("assets") ?: return@withContext null
                var apkUrl: String? = null

                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        if (!apkUrl.isNullOrBlank()) break
                    }
                }

                if (apkUrl.isNullOrBlank() || compareVersions(tag, currentVersion) <= 0) {
                    null
                } else {
                    UltronUpdate(tag, apkUrl)
                }
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }

    private fun compareVersions(remote: String, local: String): Int {
        fun parts(value: String) = value
            .substringBefore("-")
            .split(".")
            .map { it.toIntOrNull() ?: 0 }

        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    suspend fun downloadAndInstall(context: Context, update: UltronUpdate) =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                withContext(Dispatchers.Main) {
                    val permissionIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(permissionIntent)
                }
                return@withContext
            }

            val directory = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "updates"
            )
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("Cannot create update download folder")
            }

            val apkFile = File(directory, "ULTRON-${update.versionName}.apk")
            var connection: HttpURLConnection? = null

            try {
                connection = (URL(update.apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000
                    readTimeout = 60000
                    setRequestProperty("User-Agent", "ULTRON-Android-App")
                }

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("APK download failed: HTTP ${connection.responseCode}")
                }

                connection.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        input.copyTo(output)
                    }
                }

                if (!apkFile.exists() || apkFile.length() == 0L) {
                    throw IllegalStateException("Downloaded APK is empty")
                }

                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )

                withContext(Dispatchers.Main) {
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(
                            apkUri,
                            "application/vnd.android.package-archive"
                        )
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(installIntent)
                }
            } finally {
                connection?.disconnect()
            }
        }
}
