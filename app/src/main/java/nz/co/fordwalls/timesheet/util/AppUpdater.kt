package nz.co.fordwalls.timesheet.util

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class AppUpdater(private val context: Context) {
    data class Release(val version: String, val code: Long, val url: String, val digest: String)
    private val repo = "sargteapot/Timesheet"
    @Suppress("DEPRECATION")
    private fun code(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    @Suppress("DEPRECATION")
    private fun signatures(info: PackageInfo): Set<String> =
        (if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures)
            ?.map { it.toCharsString() }?.toSet() ?: emptySet()
    private val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    private fun connection(url: String): HttpURLConnection {
        val parsed = URL(url)
        require(parsed.protocol == "https")
        return (parsed.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "FW-Timesheets")
        }
    }
    @Suppress("DEPRECATION")
    fun latest(): Release? {
        val current = code(context.packageManager.getPackageInfo(context.packageName, 0))
        val conn = connection("https://api.github.com/repos/$repo/releases?per_page=30")
        try {
            check(conn.responseCode == 200) { "GitHub returned ${conn.responseCode}" }
            val releases = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            var best: Release? = null
            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
                val assets = release.getJSONArray("assets")
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    val match = Regex("^FW-Timesheets-([0-9]+)\\.apk$").matchEntire(asset.getString("name")) ?: continue
                    val next = match.groupValues[1].toLongOrNull() ?: continue
                    val url = asset.getString("browser_download_url")
                    val digest = asset.optString("digest", "")
                    if (!url.startsWith("https://github.com/$repo/releases/download/")) continue
                    if (!Regex("^sha256:[a-fA-F0-9]{64}$").matches(digest)) continue
                    if (next > current && next > (best?.code ?: 0)) best = Release(release.getString("tag_name"), next, url, digest)
                }
            }
            return best
        } finally { conn.disconnect() }
    }
    @Suppress("DEPRECATION")
    fun download(release: Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "FW-Timesheets-${release.code}.apk")
        val conn = connection(release.url)
        val hash = MessageDigest.getInstance("SHA-256")
        try {
            check(conn.responseCode == 200) { "Download failed: ${conn.responseCode}" }
            var total = 0L
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        check(total <= 200L * 1024 * 1024) { "Update exceeds size limit" }
                        hash.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                    }
                }
            }
            val actual = "sha256:" + hash.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            check(actual.equals(release.digest, ignoreCase = true)) { "Download checksum mismatch" }
            val pm = context.packageManager
            val installed = pm.getPackageInfo(context.packageName, flags)
            val candidate = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: error("Invalid APK")
            check(candidate.packageName == context.packageName) { "Wrong application" }
            check(code(candidate) == release.code && code(candidate) > code(installed)) { "Invalid update version" }
            val trusted = signatures(installed)
            check(trusted.isNotEmpty() && trusted == signatures(candidate)) { "Update signing certificate does not match" }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally { conn.disconnect() }
    }
}
