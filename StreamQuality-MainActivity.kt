package br.com.streamquality.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.net.HttpURLConnection
import java.io.IOException
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent {
  MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFAA80FF))) { Surface(Modifier.fillMaxSize()) { App() } }
 } }
}
@Composable fun App() {
 var url by remember { mutableStateOf("") }; var channels by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) }; var selected by remember { mutableStateOf<Pair<String,String>?>(null) }; var status by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(false) }
 LaunchedEffect(loading) { if (loading) { try { val result = withContext(Dispatchers.IO) { readPlaylist(url.trim()) }; channels = result; status = if (result.isEmpty()) "Lista carregada, mas nenhum endereço HTTP/HTTPS foi reconhecido." else "${result.size} itens encontrados" } catch(e: CancellationException) { throw e } catch(e: Exception) { channels = emptyList(); status = "Falha ao carregar: " + (e.message ?: "erro desconhecido") }; loading = false } }
 Column(Modifier.fillMaxSize().padding(16.dp)) { Text("STREAM QUALITY", style=MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(12.dp)); if(selected != null) { val context = androidx.compose.ui.platform.LocalContext.current; val player = remember(selected) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(selected!!.second)); prepare(); playWhenReady=true } }; DisposableEffect(player) { onDispose { player.release() } }; Button(onClick={selected=null}) { Text("Voltar à lista") }; AndroidView(factory={PlayerView(it).apply { this.player=player }}, modifier=Modifier.fillMaxWidth().weight(1f)) } else { OutlinedTextField(value=url,onValueChange={url=it},label={Text("Link M3U (HTTP ou HTTPS)")},modifier=Modifier.fillMaxWidth()); Button(onClick={loading=true},enabled=!loading) { Text(if(loading) "Carregando…" else "Carregar lista") }; Text(status); LazyColumn { items(channels) { item -> TextButton(onClick={selected=item}) { Text(item.first) } } } } }
}


private fun readPlaylist(address: String): List<Pair<String, String>> {
 val parsed = try { URL(address) } catch(e: Exception) { throw IOException("Endereço inválido") }
 if (parsed.protocol != "http" && parsed.protocol != "https") throw IOException("Use HTTP ou HTTPS")
 val connection = parsed.openConnection() as HttpURLConnection
 try {
  connection.connectTimeout = 20000
  connection.readTimeout = 30000
  connection.instanceFollowRedirects = true
  connection.setRequestProperty("Accept", "application/x-mpegURL, audio/mpegurl, text/plain, */*")
  connection.setRequestProperty("User-Agent", "StreamQuality/0.2")
  val code = connection.responseCode
  if (code !in 200..299) throw IOException("Servidor respondeu HTTP $code")
  val out = mutableListOf<Pair<String, String>>()
  var name = "Canal"
  connection.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
   lines.forEach { line ->
    val s = line.trim().removePrefix("\uFEFF")
    if (s.startsWith("#EXTINF:", ignoreCase = true)) name = s.substringAfterLast(',').trim().ifEmpty { "Canal" }
    else if (s.startsWith("http://", ignoreCase = true) || s.startsWith("https://", ignoreCase = true)) { out.add(name to s); name = "Canal" }
   }
  }
  return out
 } catch(e: java.net.SocketTimeoutException) { throw IOException("tempo limite de conexão esgotado") }
 catch(e: java.net.UnknownHostException) { throw IOException("servidor não encontrado") }
 catch(e: java.net.ConnectException) { throw IOException("conexão recusada") }
 catch(e: java.net.ProtocolException) { throw IOException("redirecionamento ou protocolo inválido") }
 finally { connection.disconnect() }
}
