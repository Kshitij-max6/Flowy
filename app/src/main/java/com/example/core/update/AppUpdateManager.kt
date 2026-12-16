package com.example.core.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.core.safety.DatabaseSafety
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class UpdateInfo(
    val versionName: String,
    val notes: String,
    val required: Boolean,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256: String?,
    val releasePageUrl: String,
    /** What the release workflow derives from the tag (major*10000 + minor*100 + patch); 0 when unknown. */
    val versionCode: Long = 0L,
    val apkName: String = ""
)

sealed class UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    object UpToDate : UpdateCheckResult()
    data class Failed(val reason: String) : UpdateCheckResult()
}

sealed class DownloadResult {
    data class Ready(val file: File) : DownloadResult()
    data class Failed(val reason: String) : DownloadResult()
}

/**
 * Checks GitHub Releases (no account, no token) for a newer Flowly build, downloads it,
 * verifies it, and hands it to the Android package installer.
 *
 * Release conventions (see RELEASING.md):
 *  - tag is `v<versionName>`, e.g. `v1.2.0`
 *  - assets are `Flowly-v<versionName>.apk` and `Flowly-v<versionName>.apk.sha256` (debug/unsigned APKs are never offered)
 *  - the APK's versionCode is major*10000 + minor*100 + patch of the tag, so a release is only offered when it is
 *    newer by name AND by versionCode (see versionCodeFor), and the downloaded APK must report the same versionName
 *  - the release notes contain `[required]` for an emergency update the user cannot skip
 */
object AppUpdateManager {

    private const val PREFS = "flowly_updates"
    private const val KEY_LAST_CHECK = "last_check_millis"
    private const val KEY_PROMPTED = "prompted_version"
    private const val KEY_SKIPPED = "skipped_version"
    private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000

    // ---------------------------------------------------------------- scheduling / prompt memory

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isDailyCheckDue(context: Context): Boolean =
        System.currentTimeMillis() - prefs(context).getLong(KEY_LAST_CHECK, 0L) >= CHECK_INTERVAL_MS

    fun markPrompted(context: Context, version: String) {
        prefs(context).edit().putString(KEY_PROMPTED, version).apply()
    }

    fun skipVersion(context: Context, version: String) {
        prefs(context).edit().putString(KEY_SKIPPED, version).putString(KEY_PROMPTED, version).apply()
    }

    /** Pop-up shows once per version, never for a skipped one, unless the update is required. */
    fun shouldPrompt(context: Context, info: UpdateInfo): Boolean {
        if (info.required) return true
        val p = prefs(context)
        return p.getString(KEY_PROMPTED, null) != info.versionName &&
            p.getString(KEY_SKIPPED, null) != info.versionName
    }

    // ---------------------------------------------------------------- check

    private const val GITHUB_API = "https://api.github.com"

    /**
     * Orders system-resolved addresses so IPv4 and native IPv6 are attempted before synthesized
     * RFC 6052 NAT64 (`64:ff9b::/96`) addresses, while preserving every address for fallback on
     * IPv6-only/DNS64 networks.
     */
    internal object PreferIpv4BeforeNat64Dns : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            orderAddresses(Dns.SYSTEM.lookup(hostname))

        internal fun isNat64Address(address: InetAddress): Boolean {
            if (address !is Inet6Address) return false
            val b = address.address
            return b.size == 16 &&
                b[0] == 0x00.toByte() &&
                b[1] == 0x64.toByte() &&
                b[2] == 0xff.toByte() &&
                b[3] == 0x9b.toByte() &&
                b[4] == 0x00.toByte() &&
                b[5] == 0x00.toByte() &&
                b[6] == 0x00.toByte() &&
                b[7] == 0x00.toByte() &&
                b[8] == 0x00.toByte() &&
                b[9] == 0x00.toByte() &&
                b[10] == 0x00.toByte() &&
                b[11] == 0x00.toByte()
        }

        internal fun orderAddresses(addresses: List<InetAddress>): List<InetAddress> {
            val ipv4 = ArrayList<InetAddress>(addresses.size)
            val nativeIpv6 = ArrayList<InetAddress>(addresses.size)
            val nat64Ipv6 = ArrayList<InetAddress>(addresses.size)
            for (addr in addresses) {
                when {
                    addr is Inet4Address -> ipv4.add(addr)
                    isNat64Address(addr) -> nat64Ipv6.add(addr)
                    else -> nativeIpv6.add(addr)
                }
            }
            return ipv4 + nativeIpv6 + nat64Ipv6
        }
    }

    internal fun buildHttpClient(
        connectTimeoutSeconds: Long = 8L,
        readTimeoutSeconds: Long = 15L,
        dns: Dns = PreferIpv4BeforeNat64Dns
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
        .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .dns(dns)
        .build()

    private val apiClient: OkHttpClient by lazy { buildHttpClient(connectTimeoutSeconds = 8L, readTimeoutSeconds = 15L) }
    private val downloadClient: OkHttpClient by lazy { buildHttpClient(connectTimeoutSeconds = 10L, readTimeoutSeconds = 30L) }
    private val REPO_PATTERN = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
    private val VERSION_PATTERN = Regex("\\d+(\\.\\d+)*")
    private val STRICT_VERSION = Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")
    private val SHA256_HEX = Regex("[0-9a-fA-F]{64}")

    internal const val MSG_BAD_REPO =
        "This build doesn't know which GitHub repository to check. Build it with the release workflow, or set flowly.updateRepo=owner/repo in gradle.properties"

    /** `owner/repo`, and not the unconfigured `OWNER/...` placeholder. */
    internal fun isValidRepo(repo: String): Boolean =
        REPO_PATTERN.matches(repo) && !repo.startsWith("OWNER/", ignoreCase = true)

    suspend fun checkForUpdate(context: Context, force: Boolean = false): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val repo = BuildConfig.UPDATE_REPO
            if (!isValidRepo(repo)) return@withContext UpdateCheckResult.Failed(MSG_BAD_REPO)
            if (!force && !isDailyCheckDue(context)) return@withContext UpdateCheckResult.UpToDate
            fetchLatest(
                repo, BuildConfig.VERSION_NAME, force,
                markChecked = { prefs(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply() },
                currentVersionCode = BuildConfig.VERSION_CODE.toLong()
            )
        }

    /**
     * Asks GitHub for [repo]'s latest release and decides whether it is newer than [currentVersion].
     * [markChecked] runs once GitHub has given a usable answer (so a failed attempt is retried sooner).
     * [apiBase] exists so tests can point this at a local server.
     */
    internal fun fetchLatest(
        repo: String,
        currentVersion: String,
        force: Boolean,
        apiBase: String = GITHUB_API,
        markChecked: () -> Unit = {},
        currentVersionCode: Long? = null,
        client: OkHttpClient = apiClient
    ): UpdateCheckResult {
        if (!isValidRepo(repo)) return UpdateCheckResult.Failed(MSG_BAD_REPO)
        return try {
            val request = Request.Builder()
                .url("$apiBase/repos/$repo/releases/latest")
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "Flowly-Android/$currentVersion")
                .build()
            client.newCall(request).execute().use { response ->
                val code = response.code
                when {
                    code == 404 -> {
                        markChecked()
                        // 404 = no published release yet, a wrong repo name, or a private repository.
                        if (force) UpdateCheckResult.Failed(
                            "No published release found in $repo. The repository must be public and have at least one release."
                        ) else UpdateCheckResult.UpToDate
                    }
                    code != 200 -> UpdateCheckResult.Failed(
                        httpFailureMessage(code, response.header("X-RateLimit-Remaining"), response.header("Retry-After"))
                    )
                    else -> {
                        val body = response.body?.string().orEmpty()
                        markChecked()
                        parseRelease(body, currentVersion, { fetchSha(it, client) }, currentVersionCode)
                    }
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Failed(describeFailure(e))
        }
    }

    /** Turns GitHub's `releases/latest` JSON into a result; anything unexpected is a failure, never an update. */
    internal fun parseRelease(
        body: String,
        currentVersion: String,
        fetchSha: (String) -> String?,
        currentVersionCode: Long? = null
    ): UpdateCheckResult {
        val json = try {
            JSONObject(body)
        } catch (_: JSONException) {
            return UpdateCheckResult.Failed("GitHub sent a reply the app couldn't understand. Please try again later.")
        }

        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return UpdateCheckResult.UpToDate

        val tag = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
        if (tag.isEmpty()) return UpdateCheckResult.Failed("GitHub sent a release without a version. Please try again later.")
        if (!isNewer(tag, currentVersion)) return UpdateCheckResult.UpToDate

        // Second gate: the release must also be newer by versionCode. A tag the release workflow could not have
        // produced (no clean X.Y.Z) is never offered, so a stray tag cannot trigger a false "update available".
        val tagCode = versionCodeFor(tag)
        if (currentVersionCode != null && (tagCode == null || tagCode <= currentVersionCode)) return UpdateCheckResult.UpToDate

        val assets = json.optJSONArray("assets")
        val files = ArrayList<JSONObject>()
        if (assets != null) for (i in 0 until assets.length()) assets.optJSONObject(i)?.let { files.add(it) }

        // Production APKs only: debug and unsigned builds are never offered.
        val apkCandidates = files.filter {
            val name = it.optString("name")
            name.endsWith(".apk", true) && !name.contains("debug", true) && !name.contains("unsigned", true)
        }
        val apkAsset = apkCandidates.firstOrNull { it.optString("name").equals("Flowly-v$tag.apk", true) }
            ?: apkCandidates.singleOrNull()
            ?: return UpdateCheckResult.Failed(
                if (apkCandidates.size > 1) "This release has more than one APK, so the app can't tell which one is the production build."
                else "Release has no production APK attached"
            )
        val apkUrl = apkAsset.optString("browser_download_url")
        if (apkUrl.isBlank()) return UpdateCheckResult.Failed("Release has no APK attached")
        val apkName = apkAsset.optString("name")

        // Only the checksum file that belongs to this APK counts.
        val shaAssetUrl = files.firstOrNull { it.optString("name").equals("$apkName.sha256", true) }
            ?.optString("browser_download_url")?.takeIf { it.isNotBlank() }

        var sha = apkAsset.optString("digest").removePrefix("sha256:").takeIf { SHA256_HEX.matches(it) }
        if (sha == null && shaAssetUrl != null) sha = fetchSha(shaAssetUrl)?.trim()?.takeIf { SHA256_HEX.matches(it) }
        if (sha == null) {
            // An update that can never be installed must not be announced.
            return UpdateCheckResult.Failed(
                if (shaAssetUrl != null) "The checksum file for version $tag couldn't be read or is invalid, so the update can't be verified. Please try again later."
                else "Version $tag has no checksum file attached, so the update can't be verified."
            )
        }

        val notes = json.optString("body")
        return UpdateCheckResult.Available(
            UpdateInfo(
                versionName = tag,
                notes = notes.replace("[required]", "", ignoreCase = true).trim(),
                required = notes.contains("[required]", ignoreCase = true),
                apkUrl = apkUrl,
                apkSizeBytes = apkAsset.optLong("size"),
                sha256 = sha.lowercase(),
                releasePageUrl = json.optString("html_url"),
                versionCode = tagCode ?: 0L,
                apkName = apkName
            )
        )
    }

    /** Wording for a non-200/404 answer. GitHub signals rate limits with 429, or 403 plus a spent quota / Retry-After. */
    internal fun httpFailureMessage(code: Int, rateLimitRemaining: String?, retryAfter: String?): String = when {
        code == 429 || (code == 403 && (rateLimitRemaining == "0" || retryAfter != null)) ->
            "GitHub's limit on update checks was reached. Please try again in a little while."
        code in 500..599 -> "GitHub is having trouble right now ($code). Please try again later."
        else -> "GitHub answered $code"
    }

    internal fun describeFailure(e: Exception): String = when (e) {
        is UnknownHostException, is ConnectException, is SocketTimeoutException, is SSLException, is IOException ->
            "Couldn't reach GitHub. Check your internet connection and try again."
        else -> e.localizedMessage ?: "Could not reach GitHub"
    }

    /** Reads a `.sha256` file ("<64 hex>  <name>"); anything that is not a 64-digit hex checksum is rejected. */
    private fun fetchSha(url: String, client: OkHttpClient = apiClient): String? = try {
        val request = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", "Flowly-Android/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code != 200) null
            else response.body?.string()?.trim()?.split(Regex("\\s+"))?.firstOrNull()
                ?.takeIf { SHA256_HEX.matches(it) }
        }
    } catch (_: Exception) { null }

    /**
     * The versionCode the release workflow gives a tag: major*10000 + minor*100 + patch. Null for anything that is not
     * a clean X.Y.Z within the workflow's limits (so it could not have been built by it).
     */
    internal fun versionCodeFor(version: String): Long? {
        val m = STRICT_VERSION.matchEntire(version.trim().removePrefix("v").removePrefix("V")) ?: return null
        val major = m.groupValues[1].toLongOrNull() ?: return null
        val minor = m.groupValues[2].toLongOrNull() ?: return null
        val patch = m.groupValues[3].toLongOrNull() ?: return null
        if (major > 999 || minor > 99 || patch > 99) return null
        return major * 10_000 + minor * 100 + patch
    }

    /**
     * Numeric semantic comparison, ignores suffixes like -beta. Anything that isn't a dotted number
     * (`nightly`, `release-2024`, an empty tag) is never "newer", so a stray tag can't trigger a false update.
     */
    internal fun isNewer(candidate: String, current: String): Boolean {
        val a = numericParts(candidate) ?: return false
        val b = numericParts(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun numericParts(version: String): List<Int>? {
        val core = version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        if (!VERSION_PATTERN.matches(core)) return null
        return core.split('.').map { it.toIntOrNull() ?: return null }
    }

    // ---------------------------------------------------------------- download + verify

    suspend fun downloadAndVerify(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): DownloadResult = withContext(Dispatchers.IO) {
        val expected = info.sha256?.takeIf { SHA256_HEX.matches(it) }?.lowercase()
            ?: return@withContext DownloadResult.Failed("This release has no valid checksum, so it can't be verified. Update was not installed.")
        if (!info.apkUrl.startsWith("https://")) {
            return@withContext DownloadResult.Failed("The download link is not secure (https), so the update was not downloaded.")
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "flowly-${info.versionName}.apk")
        try {
            val request = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "Flowly-Android/${BuildConfig.VERSION_NAME}")
                .build()
            downloadClient.newCall(request).execute().use { response ->
                if (response.code != 200) {
                    return@withContext DownloadResult.Failed(
                        if (response.code == 404) "The update file is no longer on GitHub (404). Check for updates again."
                        else "Download failed (${response.code}). Please try again."
                    )
                }
                val body = response.body ?: return@withContext DownloadResult.Failed("Download failed (empty response).")
                val total = body.contentLength().takeIf { it > 0 } ?: info.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var done = 0L
                body.byteStream().use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            done += n
                            if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (total > 0 && info.apkSizeBytes > 0 && done != total) {
                    out.delete()
                    return@withContext DownloadResult.Failed("The download was cut short. Please try again.")
                }
                if (actual != expected) {
                    out.delete()
                    return@withContext DownloadResult.Failed("The download is corrupted (checksum mismatch). Please try again.")
                }
                verifyPackage(context, out, info)?.let { problem ->
                    out.delete()
                    return@withContext DownloadResult.Failed(problem)
                }
                DownloadResult.Ready(out)
            }
        } catch (e: Exception) {
            out.delete()
            DownloadResult.Failed(describeFailure(e))
        }
    }

    /** Returns null when the APK is the same app, newer, and signed with the same key; otherwise a reason. */
    @Suppress("DEPRECATION")
    private fun verifyPackage(context: Context, apk: File, info: UpdateInfo): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val candidate = pm.getPackageArchiveInfo(apk.path, flags) ?: return "The downloaded file is not a valid app package."
        if (candidate.packageName != context.packageName) return "The downloaded file belongs to a different app."
        val installed = pm.getPackageInfo(context.packageName, flags)
        if (versionCodeOf(candidate) <= versionCodeOf(installed)) return "The downloaded build is not newer than the installed one."
        if (candidate.versionName?.trim() != info.versionName) {
            return "The downloaded file says it is version ${candidate.versionName ?: "unknown"}, not ${info.versionName} as the release claims. Update was not installed."
        }
        if (info.versionCode > 0 && versionCodeOf(candidate) != info.versionCode) {
            return "The downloaded file's version number doesn't match its release. Update was not installed."
        }
        if ((candidate.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            return "The downloaded file is a debug build, not a production release. Update was not installed."
        }
        val a = signerHashes(candidate)
        val b = signerHashes(installed)
        // Same signing key (or a rotated key whose history includes the installed one).
        if (a.isEmpty() || a.intersect(b).isEmpty()) {
            return "The update is signed with a different key than the installed app, so Android would refuse it. " +
                "Back up your data, uninstall once, then install the new version."
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(p: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun signerHashes(p: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = p.signingInfo ?: return emptySet()
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        } else p.signatures
        return sigs?.map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }?.toSet() ?: emptySet()
    }

    // ---------------------------------------------------------------- install

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Saves a safety copy of the data, then opens the system installer.
     * Returns null when the installer was opened, otherwise a plain-language reason (nothing is thrown at the user).
     */
    fun install(context: Context, apk: File): String? {
        try {
            DatabaseSafety.createPreUpdateBackup(context, checkpointFirst = true)
        } catch (e: Exception) {
            return "Couldn't save a safety copy of your data, so the update was not started. ${e.localizedMessage ?: ""}".trim()
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
            context.startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            null
        } catch (_: ActivityNotFoundException) {
            "This phone has no installer that can open the update. Download the APK from the release page instead."
        } catch (_: SecurityException) {
            "Android blocked the installer. Allow installs from Flowly in Settings, then try again."
        } catch (e: Exception) {
            "Couldn't start the installer: ${e.localizedMessage ?: "unknown error"}"
        }
    }
}
