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
        fun refresh() {
            if (refreshing || downloading != null) return
            refreshing = true
            scope.launch {
                try {
                    rows = apps.map { async { repo.refresh(it) } }.awaitAll()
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
            downloading = row.spec.pkg
            progress = 0f
            scope.launch {
                try {
                    val apk = repo.download(row.spec, release) { progress = it }
                    val uri = FileProvider.getUriForFile(this@MainActivity, packageName+".files", apk)
                    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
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
                        Text(rows.count { it.installed != null && it.available }.toString()+" atualizações", style = MaterialTheme.typography.headlineLarge)
                        Text("Puxe para verificar novas builds • Pré-releases", style = MaterialTheme.typography.bodyMedium)
                        lastCheck?.let { Text("Última consulta: "+it, style = MaterialTheme.typography.bodySmall) }
                    }
                    items(rows, key = { it.spec.pkg }) { row ->
                        NousCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.spec.title, style = MaterialTheme.typography.titleLarge)
                                Text(if (row.installed == null) "Não instalado" else if (row.available) "Nova versão" else if (row.release != null && row.installed.signer == SIGNER && row.installed.code == row.release.code) "Atualizado" else "Instalado")
                            }
                            Text("Instalada: "+(row.installed?.name ?: "—"))
                            Text("Disponível: "+(row.release?.name ?: "—"))
                            if (row.release == null && row.error == null && !refreshing) Text("Nenhuma release compatível publicada.")
                            row.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (row.release != null && row.release.minSdk > android.os.Build.VERSION.SDK_INT) Text("Android incompatível")
                            if (row.installed != null && row.installed.signer != SIGNER) Text("Assinatura instalada diferente; não será substituída.", color = MaterialTheme.colorScheme.error)
                            if (downloading == row.spec.pkg) {
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                Text("Baixando "+(progress*100).toInt()+"%")
                            } else Row(horizontalArrangement = Arrangement.spacedBy(NousSpacing.sm)) {
                                NousButton(onClick = { install(row) }, enabled = row.available && downloading == null && !refreshing) {
                                    Text(if (row.installed == null) "Instalar" else "Atualizar")
                                }
                                if (row.release != null) NousButton(onClick = { notes = row.release }, style = NousButtonStyle.Text) { Text("Detalhes") }
                            }
                        }
                    }
                }
            }
        }
        message?.let { text -> NousDialog("Updates", text, "OK", "Fechar", { message = null }, { message = null }) }
        notes?.let { release -> NousDialog(release.name, release.notes.take(1200), "OK", "Fechar", { notes = null }, { notes = null }) }
    }
}
