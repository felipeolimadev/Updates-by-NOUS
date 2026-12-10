package com.nous.updates

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.felipeserver.nous.designsystem.foundation.NousTheme
import com.felipeserver.nous.designsystem.foundation.NousSpacing
import com.felipeserver.nous.designsystem.components.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = ReleaseRepository(applicationContext)
        setContent { NousTheme { UpdatesScreen(repo) } }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun UpdatesScreen(repo: ReleaseRepository) {
        val scope = rememberCoroutineScope()
        var rows by remember { mutableStateOf(apps.map { AppState(it, repo.installed(it)) }) }
        var refreshing by remember { mutableStateOf(false) }
        var downloading by remember { mutableStateOf<String?>(null) }
        var progress by remember { mutableFloatStateOf(0f) }
        var message by remember { mutableStateOf<String?>(null) }
        var notes by remember { mutableStateOf<Release?>(null) }
        var lastCheck by remember { mutableStateOf<String?>(null) }
        var filter by remember { mutableStateOf("Todos") }
        var pending by remember { mutableStateOf<VerifiedApk?>(null) }
        fun launchInstaller(apk: VerifiedApk) {
            val uri = FileProvider.getUriForFile(this@MainActivity, packageName+".files", apk.file)
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
        fun refresh() {
            if (refreshing || downloading != null) return
            refreshing = true
            scope.launch {
                try {
                    rows = apps.groupBy { it.repo }.values.map { async { repo.refresh(it) } }.awaitAll().flatten().sortedBy { row -> apps.indexOfFirst { it.key == row.spec.key } }
                    lastCheck = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
                }
                finally { refreshing = false }
            }
        }
        val lifecycle = LocalLifecycleOwner.current
        DisposableEffect(lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) rows = rows.map { it.copy(installed = repo.installed(it.spec)) }
            }
            lifecycle.lifecycle.addObserver(observer)
            onDispose { lifecycle.lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(Unit) { refresh() }
        fun install(row: AppState) {
            val release = row.release ?: return
            if (!row.available || downloading != null || refreshing) return
            if (!packageManager.canRequestPackageInstalls()) {
                message = "Permita que Updates instale apps desta origem e toque novamente em Atualizar."
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:"+packageName)))
                return
            }
            downloading = row.spec.key
            progress = 0f
            scope.launch {
                try {
                    val apk = repo.download(row.spec, release) { progress = it }
                    if (apk.experimental || release.code == null) pending = apk else launchInstaller(apk)
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Não foi possível instalar" }
                finally { downloading = null }
            }
        }
        Scaffold(topBar = {
            TopAppBar(title = { Text("Updates") }, actions = {
                NousButton(onClick = { refresh() }, enabled = !refreshing && downloading == null, style = NousButtonStyle.Text) { Text("Verificar") }
            })
        }) { padding ->
            PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refresh() }, modifier = Modifier.padding(padding).fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(NousSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(NousSpacing.md)) {
                    item {
                        Text(rows.filter { it.knownUpdate }.map { it.spec.pkg }.distinct().size.toString()+" atualizações", style = MaterialTheme.typography.headlineLarge)
                        Text("Puxe para verificar novas builds • Todos os canais", style = MaterialTheme.typography.bodyMedium)
                        lastCheck?.let { Text("Última consulta: "+it, style = MaterialTheme.typography.bodySmall) }
                        Row(horizontalArrangement = Arrangement.spacedBy(NousSpacing.sm)) {
                            listOf("Todos","Main","Experimentos").forEach { label ->
                                FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) })
                            }
                        }
                    }
                    items(rows.filter { filter == "Todos" || (filter == "Main" && !it.spec.experimental) || (filter == "Experimentos" && it.spec.experimental) }, key = { it.spec.key }) { row ->
                        NousCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(row.spec.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f, fill = false))
                                        if (row.knownUpdate) {
                                            Canvas(Modifier.size(18.dp).semantics { contentDescription = "Atualização disponível" }) {
                                                drawCircle(Color(0xFFD32F2F))
                                                val w = size.width
                                                val h = size.height
                                                drawLine(Color.White, Offset(w*.5f,h*.75f), Offset(w*.5f,h*.25f), strokeWidth = 1.8.dp.toPx())
                                                drawLine(Color.White, Offset(w*.5f,h*.25f), Offset(w*.28f,h*.47f), strokeWidth = 1.8.dp.toPx())
                                                drawLine(Color.White, Offset(w*.5f,h*.25f), Offset(w*.72f,h*.47f), strokeWidth = 1.8.dp.toPx())
                                            }
                                        }
                                    }
                                    Text(row.spec.channel, style = MaterialTheme.typography.labelMedium)
                                }
                                Text(if (row.spec.privateRepo) "Privado" else if (row.installed == null) "Não instalado" else if (row.knownUpdate) "Nova versão" else if (row.available) "Verificar APK" else if (row.release?.code?.let { it < row.installed.code } == true) "Versão instalada mais recente" else if (row.release != null && row.installed.code == row.release.code && (row.release.certificate == null || row.installed.signer == row.release.certificate)) "Atualizado" else "Instalado")
                            }
                            Text("Instalada: "+(row.installed?.let { it.name+" ("+it.code+")" } ?: "—"))
                            Text("Disponível: "+(row.release?.let { it.name + (it.code?.let { code -> " ("+code+")" } ?: "") } ?: "—"))
                            if (row.release != null && row.release.code == null) Text("Versão Android confirmada após baixar o APK.", style = MaterialTheme.typography.bodySmall)
                            if (row.spec.experimental) Text("Canal experimental • assinatura NOUS obrigatória", style = MaterialTheme.typography.bodySmall)
                            if (row.release == null && row.error == null && !refreshing) Text("Nenhuma release compatível publicada.")
                            row.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (row.release != null && row.release.minSdk != null && row.release.minSdk > android.os.Build.VERSION.SDK_INT) Text("Android incompatível")
                            if (row.installed != null && (row.installed.signer != SIGNER || row.release?.certificate?.let { it != row.installed.signer } == true)) Text("Assinatura instalada diferente; não será substituída.", color = MaterialTheme.colorScheme.error)
                            if (downloading == row.spec.key) {
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                Text("Baixando "+(progress*100).toInt()+"%")
                            } else Row(horizontalArrangement = Arrangement.spacedBy(NousSpacing.sm)) {
                                NousButton(onClick = { install(row) }, enabled = row.available && downloading == null && !refreshing) {
                                    Text(if (row.release?.code == null && row.release != null) "Verificar APK" else if (row.installed == null) "Instalar" else "Atualizar")
                                }
                                if (row.release != null) NousButton(onClick = { notes = row.release }, style = NousButtonStyle.Text) { Text("Changelog") }
                            }
                        }
                    }
                }
            }
        }
        message?.let { text -> NousDialog("Updates", text, "OK", "Fechar", { message = null }, { message = null }) }
        notes?.let { release ->
            Dialog(onDismissRequest = { notes = null }) {
                NousCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(NousSpacing.md)) {
                        Text("O que mudou", style = MaterialTheme.typography.titleLarge)
                        Text(release.name, style = MaterialTheme.typography.labelMedium)
                        Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                            Text(release.changelog ?: "Changelog específico ainda não publicado. Notas da release:\n\n"+release.notes.take(12000), style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(NousSpacing.sm)) {
                            NousButton(onClick = { notes = null }) { Text("Fechar") }
                            NousButton(onClick = {
                                if (release.page.startsWith("https://github.com/felipeolimadev/"))
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.page)))
                            }, style = NousButtonStyle.Text) { Text("GitHub") }
                        }
                    }
                }
            }
        }
        pending?.let { apk ->
            NousDialog("Confirmar APK", "Pacote: "+apk.pkg+"\nVersão: "+apk.name+" ("+apk.code+")\nCertificado SHA-256: "+apk.certificate+"\n"+(if (apk.experimental) "Build experimental. Confirme a origem antes de instalar." else "APK verificado."), "Instalar", "Cancelar", { pending = null; try { launchInstaller(apk) } catch (e: Exception) { message = e.message } }, { pending = null })
        }
    }
}
