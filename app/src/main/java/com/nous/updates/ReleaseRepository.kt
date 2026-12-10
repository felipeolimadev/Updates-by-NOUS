package com.nous.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal const val SIGNER = "ef38920d1edc0ac610bc25a12f5acda280dcf36fcc94f7255268f8ab1283f587"
internal data class AppSpec(val title: String, val repo: String, val pkg: String, val apk: String, val channel: String = "main") {
    val key get() = "$repo/$channel/$apk"
    val experimental get() = channel != "main" && channel != "stable"
}
internal val apps = listOf(
    AppSpec("Lens", "Lens-by-NOUS", "com.nous.camera", "Lens.apk"),
    AppSpec("Orbit", "Orbit-by-NOUS", "com.nous.customtabs", "Orbit.apk"),
    AppSpec("Folio", "Folio-by-NOUS", "com.felipeserver.nous_readitlater", "Folio.apk"),
    AppSpec("Design System", "Design-System-NOUS", "com.felipeserver.nous.catalog", "NOUS-Catalog.apk"),
    AppSpec("Updates", "Updates-by-NOUS", "com.nous.updates", "Updates.apk"),
    AppSpec("Components", "NOUS-Components", "com.felipeserver.nous.sample", "NOUS-Components.apk")
)
internal data class Installed(val name: String, val code: Long, val signer: String?)
internal data class Release(val tag: String, val name: String, val code: Long?, val minSdk: Int?, val url: String, val digest: String, val size: Long, val notes: String, val certificate: String? = null, val page: String = "")
internal data class AppState(val spec: AppSpec, val installed: Installed? = null, val release: Release? = null, val error: String? = null) {
    val available get() = error == null && release != null && (release.minSdk == null || release.minSdk <= Build.VERSION.SDK_INT) && release.digest.matches(Regex("[0-9a-f]{64}")) &&
        (installed == null || ((spec.experimental || installed.signer == SIGNER) && (release.certificate == null || installed.signer == release.certificate) && (release.code == null || release.code > installed.code)))
    val knownUpdate get() = available && isNewerVersion(installed?.code, release?.code)
}
internal fun isNewerVersion(installed: Long?, available: Long?): Boolean = installed != null && available != null && available > installed
internal data class VerifiedApk(val file: File, val pkg: String, val name: String, val code: Long, val certificate: String, val experimental: Boolean)
internal fun channelFor(tag: String, target: String, asset: String, prerelease: Boolean): String {
    if (tag.startsWith("lens-next-") || asset.startsWith("LensNext-", true)) return "lens-next"
    if (tag.startsWith("spatial-sample-") || asset.startsWith("NOUS-Spatial-Sample-", true)) return "spatial-sample"
    if (tag.startsWith("preview-") && asset.equals("Updates-preview.apk", true)) return "preview"
    if (target.isNotBlank() && target != "main" && target != "master" && !target.matches(Regex("[0-9a-fA-F]{40}"))) return target
    if (ciCode(tag) != null) return "main"
    return Regex("^(.+?)-ci-[0-9]+-[0-9]+$").matchEntire(tag)?.groupValues?.get(1) ?: if (prerelease) "other-prereleases" else "stable"
}
internal fun specFor(base: AppSpec, channel: String, asset: String): AppSpec = when {
    base.repo == "Lens-by-NOUS" && channel == "lens-next" -> AppSpec("Lens Next", base.repo, "com.nous.camera.next", asset, channel)
    base.repo == "Design-System-NOUS" && channel == "spatial-sample" -> AppSpec("Spatial Sample", base.repo, "com.felipeserver.nous.spatial.sample", asset, channel)
    base.repo == "Updates-by-NOUS" && channel == "preview" -> AppSpec("Updates Preview", base.repo, "com.nous.updates.preview", asset, channel)
    else -> base.copy(pkg = if (asset == base.apk || channel == "stable") base.pkg else "", apk = asset, channel = channel)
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
    fun installed(spec: AppSpec): Installed? = if (spec.pkg.isBlank()) null else installedPackage(spec.pkg)
    private fun installedPackage(pkg: String): Installed? = try {
        @Suppress("DEPRECATION") val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        Installed(info.versionName ?: "?", info.longVersionCode, signer(info))
    } catch (_: PackageManager.NameNotFoundException) { null }
    suspend fun refresh(base: AppSpec): List<AppState> = withContext(Dispatchers.IO) {
        try {
            val result = latestChannels(base)
            if (result.isEmpty()) listOf(AppState(base, installed(base))) else result
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { listOf(AppState(base, installed(base), error = e.message ?: "Falha na consulta")) }
    }
    private data class Candidate(val spec: AppSpec, val tag: String, val published: String, val asset: JSONObject, val assets: List<JSONObject>, val notes: String, val page: String)
    private fun latestChannels(base: AppSpec): List<AppState> {
        val candidates = mutableListOf<Candidate>()
        for (page in 1..10) {
            val array = JSONArray(json("https://api.github.com/repos/felipeolimadev/"+base.repo+"/releases?per_page=30&page="+page))
            for (i in 0 until array.length()) {
                val release = array.getJSONObject(i)
                if (release.optBoolean("draft")) continue
                val tag = release.getString("tag_name")
                val assets = release.getJSONArray("assets").let { list -> (0 until list.length()).map { list.getJSONObject(it) } }
                for (asset in assets) {
                    val name = asset.optString("name")
                    if (!name.endsWith(".apk", true) || asset.optString("state") != "uploaded") continue
                    val channel = channelFor(tag, release.optString("target_commitish"), name, release.optBoolean("prerelease"))
                    val spec = specFor(base, channel, name)
                    candidates += Candidate(spec, tag, release.optString("published_at"), asset, assets, release.optString("body"), release.optString("html_url"))
                }
            }
            if (array.length() < 30) break
        }
        return candidates.groupBy {
            if (it.spec.channel in setOf("lens-next","spatial-sample","preview")) it.spec.channel
            else it.spec.channel + "/" + it.spec.apk.replace(Regex("[-_]\\d+(?:[-_.]\\d+)*(?=\\.apk$)", RegexOption.IGNORE_CASE), "")
        }.values.map { group ->
            val c = if (group.all { ciCode(it.tag) != null }) group.maxBy { ciCode(it.tag)!! }
                else group.maxWith(compareBy<Candidate> { it.published }.thenBy { it.tag })
            try { describe(c) } catch (e: Exception) { AppState(c.spec, installed(c.spec), error = e.message ?: "Metadados inválidos") }
        }.sortedWith(compareBy<AppState> { it.spec.experimental }.thenBy { it.spec.title }.thenBy { it.spec.channel })
    }
    private fun safeUrl(spec: AppSpec, url: String): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        return parsed.isHttps && parsed.host == "github.com" && parsed.username.isEmpty() && parsed.password.isEmpty() &&
            parsed.pathSegments.take(4) == listOf("felipeolimadev", spec.repo, "releases", "download")
    }
    private fun describe(c: Candidate): AppState {
        var spec = c.spec
        val url = c.asset.getString("browser_download_url")
        require(safeUrl(spec,url))
        var digest = c.asset.optString("digest").removePrefix("sha256:")
        val size = c.asset.getLong("size")
        require(size in 1L..2_000_000_000L)
        var name = c.tag
        var code: Long? = null
        var sdk: Int? = null
        var cert: String? = null
        val meta = c.assets.singleOrNull { it.optString("name") == "update.json" && it.optString("state") == "uploaded" }
        if (meta != null) {
            val metaUrl = meta.getString("browser_download_url")
            require(safeUrl(spec,metaUrl))
            val m = JSONObject(json(metaUrl))
            if (m.getString("apkName") == spec.apk) {
                require(m.getInt("schemaVersion") == 1)
                val pkg = m.getString("packageName")
                require(pkg.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")))
                require(spec.pkg.isBlank() || spec.pkg == pkg)
                spec = spec.copy(pkg = pkg)
                name = m.getString("versionName")
                code = m.getLong("versionCode").also { require(it in 1L..2_100_000_000L) }
                sdk = m.getInt("minSdk")
                cert = m.getString("signingSha256")
                require(cert.matches(Regex("[0-9a-f]{64}")))
                if (!spec.experimental) require(cert == SIGNER)
                val expected = m.getString("sha256")
                require(expected.matches(Regex("[0-9a-f]{64}")))
                require(digest.isBlank() || digest == expected)
                digest = expected
            }
        }
        if (!digest.matches(Regex("[0-9a-f]{64}"))) {
            val checksum = c.assets.singleOrNull { it.optString("name") == "SHA256SUMS.txt" }
            if (checksum != null) {
                val checksumUrl = checksum.getString("browser_download_url")
                require(safeUrl(spec,checksumUrl))
                digest = json(checksumUrl).lineSequence().mapNotNull {
                    val match = Regex("^([0-9a-fA-F]{64})\\s+\\*?(.+)$").matchEntire(it.trim())
                    if (match != null && match.groupValues[2] == spec.apk) match.groupValues[1].lowercase() else null
                }.singleOrNull() ?: ""
            }
        }
        val release = Release(c.tag,name,code,sdk,url,digest,size,c.notes,cert,c.page)
        return AppState(spec,installed(spec),release)
    }
    suspend fun download(spec: AppSpec, release: Release, progress: (Float) -> Unit): VerifiedApk = withContext(Dispatchers.IO) {
        require(release.minSdk == null || release.minSdk <= Build.VERSION.SDK_INT)
        require(safeUrl(spec, release.url) && release.digest.matches(Regex("[0-9a-f]{64}")))
        require(installed(spec)?.let { (release.code == null || it.code < release.code) && (release.certificate == null || it.signer == release.certificate) } != false)
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, release.digest+".apk")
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
            check(info != null) { "APK inválido" }
            val cert = signer(info) ?: error("Assinatura não identificada")
            check(spec.pkg.isBlank() || info.packageName == spec.pkg) { "Pacote inesperado" }
            check(release.code == null || (info.longVersionCode == release.code && info.versionName == release.name)) { "Versão divergente" }
            check(release.certificate == null || cert == release.certificate) { "Certificado divergente" }
            check(spec.experimental || cert == SIGNER) { "Assinatura NOUS incompatível" }
            check((info.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) <= Build.VERSION.SDK_INT) { "Android incompatível" }
            val local = installedPackage(info.packageName)
            check(local == null || local.signer == cert) { "Assinatura diferente da instalação. Nenhum app será removido." }
            check(local == null || info.longVersionCode > local.code) { "Versão igual ou anterior à instalada." }
            if (file.exists()) check(file.delete())
            check(tmp.renameTo(file))
            VerifiedApk(file,info.packageName,info.versionName ?: "?",info.longVersionCode,cert,spec.experimental)
        } finally { tmp.delete() }
    }
}
