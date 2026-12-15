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
internal data class AppSpec(val title: String, val repo: String, val pkg: String, val apk: String, val channel: String = "main", val privateRepo: Boolean = false) {
    val key get() = "$repo/$channel/$pkg"
    val experimental get() = channel != "main"
    val permanentTag get() = channel.replace('/', '-')
}
internal const val FOLIO_ARTEFACT_CHANNEL = "experiment/artefact-foundation"
internal val apps = listOf(
    AppSpec("Hub", "Hub-by-NOUS", "com.nous.hub", "Hub.apk", privateRepo = true),
    AppSpec("Lens", "Lens-by-NOUS", "com.nous.camera", "Lens.apk"),
    AppSpec("Orbit", "Orbit-by-NOUS", "com.nous.customtabs", "Orbit.apk"),
    AppSpec("Folio", "Folio-by-NOUS", "com.felipeserver.nous_readitlater", "Folio.apk"),
    AppSpec("Folio Artefact", "Folio-by-NOUS", "com.felipeserver.nous_readitlater", "Folio-experiment-artefact-foundation.apk", FOLIO_ARTEFACT_CHANNEL),
    AppSpec("Updates", "Updates-by-NOUS", "com.nous.updates", "Updates.apk"),
    AppSpec("Design System", "Design-System-NOUS", "com.felipeserver.nous.catalog", "Design-System.apk"),
    AppSpec("Lens Next", "Lens-by-NOUS", "com.nous.camera.next", "Lens-lens-next-raw-first.apk", "lens-next/raw-first"),
    AppSpec("Spatial Sample", "Design-System-NOUS", "com.felipeserver.nous.spatial.sample", "Design-System-experiment-organic-spatial.apk", "experiment/organic-spatial")
)
internal fun matchesRelease(spec: AppSpec, tag: String, target: String, asset: String): Boolean = if (tag == spec.permanentTag) asset == spec.apk else when (spec.channel) {
    FOLIO_ARTEFACT_CHANNEL -> spec.repo == "Folio-by-NOUS" &&
        target.matches(Regex("[0-9a-fA-F]{40}")) && folioArtefactCode(tag) != null &&
        asset == "Folio-debug-" + tag.removePrefix("artefact-ci-") + ".apk"
    "lens-next/raw-first" -> Regex("lens-next-ci-[0-9]+-[0-9]+").matches(tag) &&
        (asset == spec.apk || asset == "LensNext-Lab-" + tag.removePrefix("lens-next-ci-") + ".apk")
    "experiment/organic-spatial" -> Regex("spatial-sample-ci-[0-9]+-[0-9]+").matches(tag) &&
        (asset == spec.apk || asset == "NOUS-Spatial-Sample-" + tag.removePrefix("spatial-sample-ci-") + ".apk")
    else -> (asset == spec.apk || (spec.repo == "Design-System-NOUS" && asset == "NOUS-Catalog.apk") ||
        (spec.repo == "Hub-by-NOUS" && asset == "NOUS.apk")) &&
        (target.isBlank() || target == "main" || target == "master" || target.matches(Regex("[0-9a-fA-F]{40}"))) &&
        ciCode(tag) != null
}
internal data class Installed(val name: String, val code: Long, val signer: String?)
internal data class Release(val tag: String, val name: String, val code: Long?, val minSdk: Int?, val url: String, val digest: String, val size: Long, val notes: String, val certificate: String? = null, val page: String = "", val changelog: String? = null, val versionNameVerified: Boolean = false)
internal data class AppState(val spec: AppSpec, val installed: Installed? = null, val release: Release? = null, val error: String? = null) {
    val available get() = error == null && release != null && (release.minSdk == null || release.minSdk <= Build.VERSION.SDK_INT) && release.digest.matches(Regex("[0-9a-f]{64}")) &&
        (installed == null || (installed.signer == SIGNER && (release.certificate == null || installed.signer == release.certificate) && (release.code == null || release.code > installed.code)))
    val knownUpdate get() = available && isNewerVersion(installed?.code, release?.code)
}
internal fun isNewerVersion(installed: Long?, available: Long?): Boolean = installed != null && available != null && available > installed
internal data class VerifiedApk(val file: File, val pkg: String, val name: String, val code: Long, val certificate: String, val experimental: Boolean)
internal fun ciCode(tag: String): Long? {
    val m = Regex("ci-([0-9]+)-([0-9]+)").matchEntire(tag) ?: return null
    val n = m.groupValues[1].toLongOrNull() ?: return null
    val a = m.groupValues[2].toLongOrNull() ?: return null
    return if (n in 1L..2_099_999L && a in 1L..999L) n*1000+a else null
}
internal fun folioArtefactCode(tag: String): Long? =
    if (tag.startsWith("artefact-ci-")) ciCode(tag.removePrefix("artefact-")) else null
internal fun releaseOrder(tag: String): Long? = folioArtefactCode(tag)
    ?: ciCode(tag.removePrefix("lens-next-").removePrefix("spatial-sample-"))
internal fun matchesApkVersion(release: Release, code: Long, name: String?): Boolean =
    (release.code == null || code == release.code) && (!release.versionNameVerified || name == release.name)
private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 255) }
private fun signer(info: PackageInfo): String? = info.signingInfo?.apkContentsSigners?.singleOrNull()?.let {
    MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).hex()
}
internal class ReleaseRepository(private val context: Context) {
    private val pm = context.packageManager
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private fun request(url: String) = Request.Builder().url(url).header("User-Agent", "Updates-by-NOUS").build()
    private class MissingRelease : Exception("Release ainda não publicada")
    private fun json(url: String): String = client.newCall(request(url)).execute().use { r ->
        if (r.code == 404) throw MissingRelease()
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
    suspend fun refresh(specs: List<AppSpec>): List<AppState> = withContext(Dispatchers.IO) {
        if (specs.first().privateRepo) return@withContext specs.map { AppState(it, installed(it), error = "Repositório privado — consulta autenticada necessária") }
        val baseUrl = "https://api.github.com/repos/felipeolimadev/"+specs.first().repo+"/releases"
        var historical: List<JSONObject>? = null
        fun legacyReleases(): List<JSONObject> {
            historical?.let { return it }
            val result = mutableListOf<JSONObject>()
            for (page in 1..10) {
                val array = JSONArray(json("$baseUrl?per_page=30&page=$page"))
                for (i in 0 until array.length()) result += array.getJSONObject(i)
                if (array.length() < 30) break
            }
            return result.also { historical = it }
        }
        specs.map { spec ->
            try {
                val permanent = try { JSONObject(json("$baseUrl/tags/"+spec.permanentTag)) }
                    catch (_: MissingRelease) { null }
                if (permanent != null) {
                    require(permanent.getString("tag_name") == spec.permanentTag && !permanent.optBoolean("draft"))
                    val candidate = candidates(spec, permanent).singleOrNull()
                        ?: error("Publicação em andamento ou APK ausente; atualize novamente.")
                    describe(candidate)
                } else {
                    val group = legacyReleases().flatMap { candidates(spec, it) }
                    val c = group.filter { releaseOrder(it.tag) != null }.maxWithOrNull(
                        compareBy<Candidate> { releaseOrder(it.tag)!! }.thenBy { it.spec.apk == spec.apk })
                    if (c == null) AppState(spec, installed(spec)) else describe(c)
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { AppState(spec, installed(spec), error = e.message ?: "Falha na consulta") }
        }
    }
    private fun candidates(spec: AppSpec, release: JSONObject): List<Candidate> {
        if (release.optBoolean("draft")) return emptyList()
        val tag = release.getString("tag_name")
        val assets = release.getJSONArray("assets").let { list -> (0 until list.length()).map { list.getJSONObject(it) } }
        return assets.filter { it.optString("state") == "uploaded" && matchesRelease(spec, tag, release.optString("target_commitish"), it.optString("name")) }
            .map { Candidate(spec.copy(apk = it.getString("name")), tag, release.optString("published_at"), it, assets, release.optString("body"), release.optString("html_url")) }
    }
    private data class Candidate(val spec: AppSpec, val tag: String, val published: String, val asset: JSONObject, val assets: List<JSONObject>, val notes: String, val page: String)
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
        // The Folio CI contract embeds run*1000+attempt in versionCode.
        // Legacy artefact releases have no update.json; the manifest is checked
        // after download, before the installer is ever launched.
        val inferredCode = if (spec.channel == FOLIO_ARTEFACT_CHANNEL) folioArtefactCode(c.tag) else null
        var code: Long? = inferredCode
        if (inferredCode != null) name = "Build " + inferredCode / 1000 + "." + inferredCode % 1000
        var versionNameVerified = false
        var sdk: Int? = null
        var cert: String? = null
        var changelog: String? = null
        val meta = c.assets.singleOrNull { it.optString("name") == "update.json" && it.optString("state") == "uploaded" }
        if (c.tag == spec.permanentTag) require(meta != null) { "Publicação em andamento; atualize novamente." }
        if (meta != null) {
            val metaUrl = meta.getString("browser_download_url")
            require(safeUrl(spec,metaUrl))
            val m = JSONObject(json(metaUrl))
            if (c.tag == spec.permanentTag) {
                require(m.getString("apkName") == spec.apk && m.getString("channel") == spec.channel) { "Metadados de canal divergentes" }
            }
            if (m.getString("apkName") == spec.apk) {
                require(m.getInt("schemaVersion") == 1)
                val pkg = m.getString("packageName")
                require(pkg.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")))
                require(spec.pkg.isBlank() || spec.pkg == pkg)
                spec = spec.copy(pkg = pkg)
                name = m.getString("versionName")
                code = m.getLong("versionCode").also {
                    require(it in 1L..2_100_000_000L)
                    require(inferredCode == null || inferredCode == it) { "Versão divergente da tag CI" }
                }
                if (spec.channel == FOLIO_ARTEFACT_CHANNEL) require(m.getString("channel") == spec.channel)
                versionNameVerified = true
                sdk = m.getInt("minSdk")
                cert = m.getString("signingSha256")
                require(cert.matches(Regex("[0-9a-f]{64}")))
                require(cert == SIGNER) { "Assinatura NOUS incompatível" }
                val expected = m.getString("sha256")
                require(expected.matches(Regex("[0-9a-f]{64}")))
                require(digest.isBlank() || digest == expected)
                digest = expected
                val changes = m.optString("changelog")
                if (changes.isNotBlank() && changes.length <= 12000 && MessageDigest.getInstance("SHA-256").digest(changes.toByteArray(Charsets.UTF_8)).hex() == m.optString("changelogSha256")) changelog = changes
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
        if (c.tag == spec.permanentTag) require(code != null && cert == SIGNER && digest.matches(Regex("[0-9a-f]{64}"))) { "Publicação incompleta" }
        val release = Release(c.tag,name,code,sdk,url,digest,size,c.notes,cert,c.page,changelog,versionNameVerified)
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
            check(matchesApkVersion(release, info.longVersionCode, info.versionName)) { "Versão divergente" }
            check(release.certificate == null || cert == release.certificate) { "Certificado divergente" }
            check(cert == SIGNER) { "Assinatura NOUS incompatível" }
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
