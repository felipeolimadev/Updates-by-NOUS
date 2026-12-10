package com.nous.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal const val SIGNER = "ef38920d1edc0ac610bc25a12f5acda280dcf36fcc94f7255268f8ab1283f587"
internal data class AppSpec(val title: String, val repo: String, val pkg: String, val apk: String)
internal val apps = listOf(
    AppSpec("Lens", "Lens-by-NOUS", "com.nous.camera", "Lens.apk"),
    AppSpec("Orbit", "Orbit-by-NOUS", "com.nous.customtabs", "Orbit.apk"),
    AppSpec("Folio", "Folio-by-NOUS", "com.felipeserver.nous_readitlater", "Folio.apk"),
    AppSpec("Design System", "Design-System-NOUS", "com.felipeserver.nous.catalog", "NOUS-Catalog.apk"),
    AppSpec("Updates", "Updates-by-NOUS", "com.nous.updates", "Updates.apk")
)
internal data class Installed(val name: String, val code: Long, val signer: String?)
internal data class Release(val tag: String, val name: String, val code: Long, val minSdk: Int, val url: String, val digest: String, val size: Long, val notes: String)
internal data class AppState(val spec: AppSpec, val installed: Installed? = null, val release: Release? = null, val error: String? = null) {
    val available get() = error == null && release != null && release.minSdk <= Build.VERSION.SDK_INT &&
        (installed == null || (installed.signer == SIGNER && release.code > installed.code))
}
internal fun ciCode(tag: String): Long? {
    val m = Regex("ci-([0-9]+)-([0-9]+)").matchEntire(tag) ?: return null
    val n = m.groupValues[1].toLongOrNull() ?: return null
    val a = m.groupValues[2].toLongOrNull() ?: return null
    return if (n in 1L..2_099_999L && a in 1L..999L) n*1000+a else null
}
private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 255) }
private fun signer(info: PackageInfo): String? = info.signingInfo?.apkContentsSigners?.singleOrNull()?.let {
    MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).hex()
}
internal class ReleaseRepository(private val context: Context) {
    private val pm = context.packageManager
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private fun request(url: String) = Request.Builder().url(url).header("User-Agent", "Updates-by-NOUS").build()
    private fun json(url: String): String = client.newCall(request(url)).execute().use { r ->
        check(r.isSuccessful) { if (r.code == 403 || r.code == 429) "Limite de consultas do GitHub" else "GitHub: HTTP "+r.code }
        val body = requireNotNull(r.body)
        check(body.contentLength() <= 2_000_000)
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        body.byteStream().use { stream ->
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                check(output.size() + n <= 2_000_000) { "Resposta muito grande" }
                output.write(buffer, 0, n)
            }
        }
        output.toString("UTF-8")
    }
    fun installed(spec: AppSpec): Installed? = try {
        @Suppress("DEPRECATION") val info = pm.getPackageInfo(spec.pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        Installed(info.versionName ?: "?", info.longVersionCode, signer(info))
    } catch (_: PackageManager.NameNotFoundException) { null }
    suspend fun refresh(spec: AppSpec): AppState = withContext(Dispatchers.IO) {
        val local = installed(spec)
        try { AppState(spec, local, latest(spec)) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { AppState(spec, local, error = e.message ?: "Falha na consulta") }
    }
    private fun latest(spec: AppSpec): Release? {
        val base = "https://github.com/felipeolimadev/"+spec.repo+"/releases/download/"
        val array = JSONArray(json("https://api.github.com/repos/felipeolimadev/"+spec.repo+"/releases?per_page=100"))
        val candidates = (0 until array.length()).map { array.getJSONObject(it) }
            .filter { !it.optBoolean("draft") && ciCode(it.optString("tag_name")) != null }
            .sortedByDescending { ciCode(it.getString("tag_name")) }
        for (r in candidates) {
            val tag = r.getString("tag_name")
            val assets = r.getJSONArray("assets")
            val list = (0 until assets.length()).map { assets.getJSONObject(it) }
            val apk = list.singleOrNull { it.optString("name") == spec.apk && it.optString("state") == "uploaded" } ?: continue
            val meta = list.singleOrNull { it.optString("name") == "update.json" && it.optString("state") == "uploaded" }
                ?: throw IllegalStateException("Release "+tag+" ainda não tem metadados de atualização")
            val url = base+tag+"/"+spec.apk
            require(apk.getString("browser_download_url") == url)
            require(meta.getString("browser_download_url") == base+tag+"/update.json")
            val m = JSONObject(json(meta.getString("browser_download_url")))
            require(m.getInt("schemaVersion") == 1 && m.getString("channel") == "ci")
            require(m.getString("packageName") == spec.pkg && m.getString("apkName") == spec.apk)
            require(m.getLong("versionCode") == ciCode(tag))
            require(m.getString("signingSha256") == SIGNER)
            val digest = m.getString("sha256")
            require(digest.matches(Regex("[0-9a-f]{64}")))
            require(apk.optString("digest") == "sha256:"+digest)
            val size = apk.getLong("size")
            require(size in 1L..2_000_000_000L)
            return Release(tag, m.getString("versionName"), m.getLong("versionCode"), m.getInt("minSdk"), url, digest, size, r.optString("body"))
        }
        return null
    }
    suspend fun download(spec: AppSpec, release: Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        require(release.minSdk <= Build.VERSION.SDK_INT)
        require(installed(spec)?.let { it.code < release.code && it.signer == SIGNER } != false)
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, spec.pkg+"-"+release.code+".apk")
        val tmp = File(dir, file.name+".part.apk")
        try {
            client.newCall(request(release.url)).execute().use { r ->
                check(r.isSuccessful) { "Download: HTTP "+r.code }
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                var lastPercent = -1
                requireNotNull(r.body).byteStream().use { input -> tmp.outputStream().use { output ->
                    val buffer = ByteArray(64*1024)
                    while (true) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= release.size) { "Tamanho inesperado" }
                        digest.update(buffer,0,n); output.write(buffer,0,n)
                        val percent = (total*100/release.size).toInt()
                        if (percent != lastPercent) {
                            lastPercent = percent
                            withContext(Dispatchers.Main) { progress(percent/100f) }
                        }
                    }
                } }
                check(total == release.size && digest.digest().hex() == release.digest) { "APK corrompido" }
            }
            @Suppress("DEPRECATION") val info = pm.getPackageArchiveInfo(tmp.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            check(info != null && info.packageName == spec.pkg && info.longVersionCode == release.code &&
                info.versionName == release.name && signer(info) == SIGNER) { "APK ou assinatura incompatível" }
            check(installed(spec)?.let { it.code < release.code && it.signer == SIGNER } != false)
            if (file.exists()) check(file.delete())
            check(tmp.renameTo(file))
            file
        } finally { tmp.delete() }
    }
}
