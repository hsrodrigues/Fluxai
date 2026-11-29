package fluxai.app

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

// Última versão publicada no site do FluxAí (Firebase Hosting): versao.json + APK em /download
// minima: versões abaixo dela ficam bloqueadas até atualizar
// novidades: títulos das mudanças desde a versão anterior (gerados pelo publicar.ps1)
data class VersaoRemota(val versao: Long, val urlApk: String, val minima: Long = 0L, val novidades: List<String> = emptyList())

private const val URL_SITE = "https://fluxai-adbdf.web.app"

// Chamar fora da thread principal. Retorna null se não houver versão publicada ou der erro de rede.
fun buscarUltimaVersao(): VersaoRemota? = if (!BuildConfig.AUTO_ATUALIZACAO) null else try {
    val conn = java.net.URL("$URL_SITE/versao.json").openConnection() as java.net.HttpURLConnection
    conn.useCaches = false
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    if (conn.responseCode != 200) null else {
        val json = org.json.JSONObject(conn.inputStream.bufferedReader().readText())
        val versao = json.optLong("versao", 0L)
        val caminhoApk = json.optString("apk")
        val lista = json.optJSONArray("novidades")
        val novidades = (0 until (lista?.length() ?: 0)).mapNotNull { lista?.optString(it)?.takeIf { t -> t.isNotBlank() } }
        if (versao > 0 && caminhoApk.isNotBlank()) VersaoRemota(versao, "$URL_SITE/$caminhoApk", json.optLong("minima", 0L), novidades) else null
    }
} catch (e: Exception) {
    android.util.Log.e("FLUXAI_UPDATE", "Erro ao consultar atualização: ${e.message}")
    null
}

// Andamento do download da atualização, compartilhado pelo aviso de nova versão e pela tela obrigatória
object EstadoAtualizacao {
    var downloadId by mutableLongStateOf(-1L)
    var baixando by mutableStateOf(false)
    var progresso by mutableFloatStateOf(0f) // 0..1; fica 0 enquanto o servidor não informa o tamanho
    var erro by mutableStateOf<String?>(null)
}

private const val TIPO_APK = "application/vnd.android.package-archive"

// Baixa o APK pelo DownloadManager e, ao terminar com sucesso, abre o instalador do Android
fun baixarEInstalarApk(context: Context, urlApk: String, versaoNova: Long) {
    val app = context.applicationContext
    val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    try {
        // Novo toque com um download em andamento: cancela o anterior e recomeça
        if (EstadoAtualizacao.downloadId != -1L) dm.remove(EstadoAtualizacao.downloadId)

        val destino = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Fluxai_Update.apk")
        if (destino.exists()) destino.delete() // um APK antigo pela metade corromperia a instalação

        val request = DownloadManager.Request(urlApk.toUri())
            .setTitle("FluxAí v1.0.$versaoNova")
            .setDescription("Baixando a atualização do FluxAí")
            .setMimeType(TIPO_APK)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(destino))
        val id = dm.enqueue(request)
        EstadoAtualizacao.downloadId = id
        EstadoAtualizacao.progresso = 0f
        EstadoAtualizacao.erro = null
        EstadoAtualizacao.baixando = true

        val aoTerminar = object : BroadcastReceiver() {
            override fun onReceive(ctxt: Context, intent: Intent?) {
                if (intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return
                try { ctxt.unregisterReceiver(this) } catch (_: Exception) {}
                EstadoAtualizacao.baixando = false
                EstadoAtualizacao.downloadId = -1L
                val sucesso = dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                    c.moveToFirst() && c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
                } ?: false
                if (!sucesso || !destino.exists()) {
                    // Cancelado pelo usuário na notificação também cai aqui
                    EstadoAtualizacao.erro = "Não foi possível baixar a atualização. Confira a internet e tente de novo."
                    return
                }
                EstadoAtualizacao.progresso = 1f
                try {
                    val uri = FileProvider.getUriForFile(ctxt, "${ctxt.packageName}.fileprovider", destino)
                    ctxt.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, TIPO_APK)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (e: Exception) {
                    android.util.Log.e("FLUXAI_UPDATE", "Erro ao abrir o instalador: ${e.message}")
                    EstadoAtualizacao.erro = "Download concluído, mas o instalador não abriu. Abra o arquivo pela notificação."
                }
            }
        }
        // A notificação de fim de download vem do processo do DownloadManager, por isso EXPORTED
        ContextCompat.registerReceiver(app, aoTerminar, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED)
    } catch (e: Exception) {
        android.util.Log.e("FLUXAI_UPDATE", "Erro ao iniciar o download: ${e.message}")
        EstadoAtualizacao.baixando = false
        EstadoAtualizacao.erro = "Não foi possível iniciar o download da atualização."
        Toast.makeText(context, "Não foi possível iniciar o download da atualização.", Toast.LENGTH_LONG).show()
    }
}

// Barra de progresso do download (consulta o DownloadManager enquanto baixa)
@Composable
fun ProgressoAtualizacao(corDestaque: Color, corTexto: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val id = EstadoAtualizacao.downloadId
    LaunchedEffect(id) {
        if (id == -1L) return@LaunchedEffect
        val dm = context.applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        while (EstadoAtualizacao.baixando && EstadoAtualizacao.downloadId == id) {
            withContext(Dispatchers.IO) {
                dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                    if (c.moveToFirst()) {
                        val baixado = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        if (total > 0) EstadoAtualizacao.progresso = (baixado.toFloat() / total).coerceIn(0f, 1f)
                    }
                }
            }
            delay(400)
        }
    }
    val erro = EstadoAtualizacao.erro
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            erro != null -> Text(erro, color = Color(0xFFEF5350), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp)
            EstadoAtualizacao.baixando -> {
                val p = EstadoAtualizacao.progresso
                if (p > 0f) LinearProgressIndicator(progress = { p }, color = corDestaque, trackColor = corDestaque.copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                else LinearProgressIndicator(color = corDestaque, trackColor = corDestaque.copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                Spacer(Modifier.height(8.dp))
                Text(if (p > 0f) "Baixando... ${(p * 100).toInt()}%" else "Baixando...", color = corTexto, fontSize = 13.sp)
            }
            EstadoAtualizacao.progresso >= 1f -> Text("Download concluído. Confirme a instalação na tela do Android.", color = corTexto, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

// =========================================================================
// ATUALIZAÇÃO OBRIGATÓRIA: versão abaixo da mínima publicada no site não abre o app.
// Confere ao abrir e sempre que o app volta para a tela; sem internet, deixa usar.
// =========================================================================
@Composable
fun rememberAtualizacaoObrigatoria(): State<VersaoRemota?> {
    val bloqueio = remember { mutableStateOf<VersaoRemota?>(null) }
    val ciclo = LocalLifecycleOwner.current
    var retomadas by remember { mutableIntStateOf(0) }
    DisposableEffect(ciclo) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) retomadas++
        }
        ciclo.lifecycle.addObserver(observador)
        onDispose { ciclo.lifecycle.removeObserver(observador) }
    }
    LaunchedEffect(retomadas) {
        val remota = withContext(Dispatchers.IO) { buscarUltimaVersao() } ?: return@LaunchedEffect
        bloqueio.value = remota.takeIf { BuildConfig.VERSION_CODE < it.minima }
    }
    return bloqueio
}

// Mesma identidade da splash e do aviso de nova versão: fundo da marca, logo e destaque roxo
@Composable
fun TelaAtualizacaoObrigatoria(remota: VersaoRemota) {
    val context = LocalContext.current
    val baixando = EstadoAtualizacao.baixando
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(FundoMarca, FundoMarcaRoxo))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(200.dp).background(Brush.radialGradient(listOf(RoxoMarca.copy(alpha = 0.35f), Color.Transparent)), CircleShape))
                Image(painterResource(R.drawable.logo_app), "Logo FluxAí", modifier = Modifier.size(180.dp), contentScale = ContentScale.Fit)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.background(RoxoMarca.copy(alpha = 0.18f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text("ATUALIZAÇÃO OBRIGATÓRIA", color = RoxoMarca, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(14.dp))
            Text("Atualize para continuar", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(
                "Esta versão do FluxAí (v${BuildConfig.VERSION_NAME}) não é mais aceita. Instale a v1.0.${remota.versao} para continuar. Seus dados continuam salvos.",
                color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp
            )
            Spacer(Modifier.height(28.dp))
            ProgressoAtualizacao(RoxoMarca, Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { baixarEInstalarApk(context, remota.urlApk, remota.versao) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoxoMarca),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(if (baixando) Icons.Default.Refresh else Icons.Default.Download, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (baixando) "Recomeçar download" else if (EstadoAtualizacao.erro != null) "Tentar de novo" else "Atualizar agora", fontWeight = FontWeight.Bold)
            }
        }
    }
}
