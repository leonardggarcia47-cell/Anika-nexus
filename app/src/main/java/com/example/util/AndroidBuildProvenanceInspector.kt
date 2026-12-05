package com.example.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import com.example.domain.BuildProvenanceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Collects zero-permission Android runtime build & APK provenance metadata
 * (BuildConfig, PackageInfo signing certificate SHA-256, and APK file size/digest).
 */
object AndroidBuildProvenanceInspector {

    @Suppress("DEPRECATION")
    suspend fun collectBuildProvenance(context: Context): BuildProvenanceSnapshot = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val pkgName = context.packageName

        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()

        val sigBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                ?: pkgInfo?.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
        } else {
            pkgInfo?.signatures?.firstOrNull()?.toByteArray()
        }

        val certSha256 = sigBytes?.let { bytes ->
            MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString(":") { "%02X".format(it) }
        } ?: "UNAVAILABLE"

        val versionCodeLong = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.longVersionCode ?: BuildConfig.VERSION_CODE.toLong()
        } else {
            (pkgInfo?.versionCode ?: BuildConfig.VERSION_CODE).toLong()
        }

        val apkPath = context.applicationInfo?.sourceDir
        val apkFile = apkPath?.let { File(it) }?.takeIf { it.exists() && it.isFile }
        val apkSize = apkFile?.length() ?: 0L
        val apkSha256 = apkFile?.let { file ->
            runCatching {
                val md = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { stream ->
                    val buf = ByteArray(8192)
                    var read = stream.read(buf)
                    while (read != -1) {
                        md.update(buf, 0, read)
                        read = stream.read(buf)
                    }
                }
                "0x" + md.digest().joinToString("") { "%02x".format(it) }
            }.getOrNull()
        } ?: "0x00"

        BuildProvenanceSnapshot(
            applicationId = BuildConfig.APPLICATION_ID,
            versionName = pkgInfo?.versionName ?: BuildConfig.VERSION_NAME,
            versionCode = versionCodeLong,
            compileSdk = BuildConfig.ANIKA_COMPILE_SDK,
            targetSdk = BuildConfig.ANIKA_TARGET_SDK,
            minSdk = BuildConfig.ANIKA_MIN_SDK,
            buildType = BuildConfig.BUILD_TYPE,
            isDebuggable = BuildConfig.DEBUG,
            targetDeviceProfile = BuildConfig.ANIKA_TARGET_DEVICE,
            signingCertSha256 = certSha256,
            apkSizeBytes = apkSize,
            apkSha256Hex = apkSha256
        )
    }
}
