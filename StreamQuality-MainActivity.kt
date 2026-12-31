package br.com.streamquality.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*
import java.net.*
import java.io.IOException

private val Bg=Color(0xFF0B0B10)
private val Panel=Color(0xFF191620)
private val Purple=Color(0xFF8B5CF6)
private val Muted=Color(0xFFB5B0C0)

data class Entry(val name:String,val url:String,val group:String,val logo:String)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{
  MaterialTheme(colorScheme=darkColorScheme(primary=Purple,background=Bg,surface=Panel)){Surface(Modifier.fillMaxSize(),color=Bg){PremiumApp()}}
 }}
}

@Composable fun PremiumApp(){
 val context=LocalContext.current
 val prefs=remember{context.getSharedPreferences("sq_local",0)}
 var url by remember{mutableStateOf(prefs.getString("url","")?:"")}
 var entries by remember{mutableStateOf<List<Entry>>(emptyList())}
 var page by remember{mutableStateOf("Início")}
 var selected by remember{mutableStateOf<Entry?>(null)}
 var status by remember{mutableStateOf("")}
 var loading by remember{mutableStateOf(false)}
 var request by remember{mutableIntStateOf(0)}
 var query by remember{mutableStateOf("")}
 var category by remember{mutableStateOf("Todos")}
 var favorites by remember{mutableStateOf(prefs.getStringSet("favorites",emptySet())?.toSet()?:emptySet())}
 val groups=remember(entries){listOf("Todos")+entries.map{it.group}.filter{it.isNotBlank()}.distinct()}
 val visible=remember(entries,category,query,page,favorites){
  entries.filter{(category=="Todos"||it.group==category)&&(query.isBlank()||it.name.contains(query,true))&&(page!="Favoritos"||it.url in favorites)}
 }
 LaunchedEffect(request){
  if(request>0&&url.isNotBlank()){
   loading=true
   try{
    val result=withContext(Dispatchers.IO){readPremiumPlaylist(url.trim())}
    entries=result;category="Todos";query="";page="Início"
    status=if(result.isEmpty())"Nenhum conteúdo HTTP/HTTPS encontrado." else "${result.size} conteúdos disponíveis"
    if(result.isNotEmpty())prefs.edit().putString("url",url.trim()).apply()
   }catch(e:CancellationException){throw e}catch(e:Exception){status="Não foi possível carregar: ${e.message?: "erro desconhecido"}"}
   finally{loading=false}
  }
 }
 LaunchedEffect(Unit){if(url.isNotBlank())request++}
 BackHandler(enabled=selected!=null||page!="Início"){
  if(selected!=null)selected=null else {page="Início";query="";category="Todos"}
 }
 selected?.let{entry->
  Column(Modifier.fillMaxSize().padding(16.dp)){
   TextButton(onClick={selected=null}){Text("‹  Voltar",color=Purple)}
   Text(entry.name,color=Color.White,fontWeight=FontWeight.Bold,fontSize=20.sp,maxLines=2)
   Spacer(Modifier.height(12.dp))
   val player=remember(entry.url){ExoPlayer.Builder(context).build().apply{setMediaItem(MediaItem.fromUri(entry.url));prepare();playWhenReady=true}}
   DisposableEffect(player){onDispose{player.release()}}
   AndroidView(factory={PlayerView(it).apply{this.player=player}},modifier=Modifier.fillMaxWidth().weight(1f))
  }
 }?:run{
 Column(Modifier.fillMaxSize().systemBarsPadding()){
  Column(Modifier.weight(1f).padding(horizontal=16.dp)){
   Spacer(Modifier.height(12.dp))
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("STREAM",color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Black)
    Spacer(Modifier.width(6.dp))
    Text("QUALITY",color=Purple,fontSize=23.sp,fontWeight=FontWeight.Black)
    Spacer(Modifier.weight(1f))
    TextButton(onClick={page="Ajustes"}){Text("⚙",fontSize=22.sp,color=Muted)}
   }
   Spacer(Modifier.height(12.dp))
   if(entries.isEmpty()||page=="Ajustes"){
    Text(if(entries.isEmpty())"Seu entretenimento,\nem um só lugar." else "Configurações",color=Color.White,fontSize=30.sp,lineHeight=36.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text("Adicione uma lista M3U para explorar seus conteúdos.",color=Muted)
    Spacer(Modifier.height(18.dp))
    OutlinedTextField(value=url,onValueChange={url=it},label={Text("Endereço M3U (HTTP ou HTTPS)")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    Spacer(Modifier.height(12.dp))
    Button(onClick={request++},enabled=!loading&&url.isNotBlank(),modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Purple)){
     Text(if(loading)"Carregando…" else "Carregar minha lista")
    }
    if(loading){Spacer(Modifier.height(12.dp));LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=Purple)}
    if(status.isNotBlank()){Spacer(Modifier.height(10.dp));Text(status,color=Muted)}
   }else{
    Text(when(page){"Buscar"->"Pesquisar conteúdos";"Favoritos"->"Minha lista";else->"Explore seu catálogo"},fontSize=25.sp,fontWeight=FontWeight.Bold,color=Color.White)
    Spacer(Modifier.height(4.dp))
    Text(status,color=Muted,fontSize=13.sp)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("⌕  Filmes, séries e canais…")},shape=RoundedCornerShape(14.dp))
    Spacer(Modifier.height(10.dp))
    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     items(groups){g->FilterChip(selected=category==g,onClick={category=g},label={Text(g,maxLines=1)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Purple,selectedLabelColor=Color.White))}
    }
    Spacer(Modifier.height(8.dp))
    if(visible.isEmpty())Text("Nenhum conteúdo encontrado.",color=Muted,modifier=Modifier.padding(top=24.dp))
    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
     items(visible){entry->
      Row(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(14.dp)).clickable{selected=entry}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
       Box(Modifier.size(58.dp).background(Color(0xFF2A2040),RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Text(entry.name.take(1).uppercase(),fontSize=28.sp,color=Purple,fontWeight=FontWeight.Bold)}
       Spacer(Modifier.width(12.dp))
       Column(Modifier.weight(1f)){
        Text(entry.name,color=Color.White,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
        if(entry.group.isNotBlank())Text(entry.group,color=Muted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
       }
       TextButton(onClick={favorites=if(entry.url in favorites)favorites-entry.url else favorites+entry.url;prefs.edit().putStringSet("favorites",favorites).apply()}){
        Text(if(entry.url in favorites)"♥" else "♡",color=Purple,fontSize=23.sp)
       }
      }
     }
    }
   }
  }
  if(entries.isNotEmpty()){
   HorizontalDivider(color=Panel)
   Row(Modifier.fillMaxWidth().padding(vertical=5.dp),horizontalArrangement=Arrangement.SpaceEvenly){
    listOf("Início" to "⌂","Buscar" to "⌕","Favoritos" to "♡","Ajustes" to "⚙").forEach{(label,symbol)->
     Column(Modifier.weight(1f).clickable{page=label;query="";category="Todos"}.padding(7.dp),horizontalAlignment=Alignment.CenterHorizontally){
      val c=if(page==label)Purple else Muted
      Text(symbol,color=c,fontSize=22.sp);Text(label,color=c,fontSize=11.sp)
     }
    }
   }
  }
 }
 }
}

private fun attribute(line:String,key:String):String{
 return Regex("""(?:^|\s)"""+Regex.escape(key)+"""="([^"]*)"""",RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?:""
}
private fun readPremiumPlaylist(address:String):List<Entry>{
 val parsed=try{URL(address)}catch(e:Exception){throw IOException("Endereço inválido")}
 if(parsed.protocol!="http"&&parsed.protocol!="https")throw IOException("Use HTTP ou HTTPS")
 val connection=parsed.openConnection() as HttpURLConnection
 try{
  connection.connectTimeout=20000;connection.readTimeout=30000;connection.instanceFollowRedirects=true
  connection.setRequestProperty("Accept","application/x-mpegURL, audio/mpegurl, text/plain, */*")
  connection.setRequestProperty("User-Agent","StreamQuality/0.2")
  val code=connection.responseCode
  if(code !in 200..299)throw IOException("Servidor respondeu HTTP $code")
  val out=mutableListOf<Entry>()
  var name="Canal";var group="";var logo=""
  connection.inputStream.bufferedReader(Charsets.UTF_8).useLines{lines->
   lines.forEach{line->
    val s=line.trim().removePrefix("\uFEFF")
    if(s.startsWith("#EXTINF:",true)){
     name=s.substringAfterLast(',').trim().ifEmpty{attribute(s,"tvg-name").ifEmpty{"Canal"}}
     group=attribute(s,"group-title");logo=attribute(s,"tvg-logo")
    }else if(s.startsWith("http://",true)||s.startsWith("https://",true)){
     out.add(Entry(name,s,group,logo));name="Canal";group="";logo=""
    }
   }
  }
  return out
 }catch(e:java.net.SocketTimeoutException){throw IOException("tempo limite de conexão esgotado")}
 catch(e:java.net.UnknownHostException){throw IOException("servidor não encontrado")}
 catch(e:java.net.ConnectException){throw IOException("conexão recusada")}
 catch(e:java.net.ProtocolException){throw IOException("redirecionamento ou protocolo inválido")}
 finally{connection.disconnect()}
}
