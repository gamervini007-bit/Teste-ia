package com.alfred.os
import android.app.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.provider.CalendarContract
import com.google.android.gms.wearable.*
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager.Authenticators.*
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import kotlin.math.*
import androidx.compose.ui.unit.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import android.view.WindowManager
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import javax.crypto.KeyGenerator
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore
import android.util.Base64

class MainActivity : FragmentActivity() {
 private val prefs by lazy { getSharedPreferences("alfred", MODE_PRIVATE) }
 private val workoutStore by lazy { WorkoutStore(this) }
 private var command by mutableStateOf("")
 private var unlocked by mutableStateOf(false)
 private var message by mutableStateOf("")
 private fun checkUpdate(manual:Boolean=false){ Thread { try { val c=java.net.URL("https://github.com/gamervini007-bit/Teste-ia/releases/latest/download/version.txt").openConnection().apply{connectTimeout=10000;readTimeout=10000}; val version=c.getInputStream().bufferedReader().use{it.readText().trim().toLong()}; val current=packageManager.getPackageInfo(packageName,0).longVersionCode; runOnUiThread { if(version>current){ AlertDialog.Builder(this).setTitle("Atualização disponível").setMessage("Uma nova versão assinada do ALFRED está disponível.").setPositiveButton("Baixar"){_,_->startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/gamervini007-bit/Teste-ia/releases/latest/download/Alfred-Mobile.apk")))}.setNegativeButton("Depois",null).show() }else if(manual)message="ALFRED está atualizado." } }catch(e:Exception){if(manual)runOnUiThread{message="Não foi possível verificar atualizações."}} }.start() }
 private val speech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result -> command = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: "" }
 private fun key(): SecretKey { val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}; return (ks.getKey("alfred-vault",null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder("alfred-vault",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())}.generateKey() }
 private fun load(name:String): JSONArray { val raw=prefs.getString(name,null) ?: return JSONArray(); if(name!="money") return JSONArray(raw); val parts=raw.split(":"); val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP))); return JSONArray(String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),Charsets.UTF_8)) }
 private fun save(name:String, a:JSONArray) { var raw=a.toString(); if(name=="money"){val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());raw=Base64.encodeToString(c.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(raw.toByteArray()),Base64.NO_WRAP)};prefs.edit().putString(name,raw).apply() }
 private fun auth(){ BiometricPrompt(this,ContextCompat.getMainExecutor(this),object:BiometricPrompt.AuthenticationCallback(){override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){unlocked=true};override fun onAuthenticationError(code:Int,err:CharSequence){message=err.toString()}}).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Cofre ALFRED").setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL).build()) }
 override fun onStop(){super.onStop();unlocked=false}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);removeLegacyAiCredentials();checkUpdate();getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("brief","Alfred",NotificationManager.IMPORTANCE_DEFAULT));setContent{MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xffc5c7ca),background=Color(0xff08090a),surface=Color(0xff181a1c),onBackground=Color.White,onSurface=Color.White,onPrimary=Color.Black)){Surface(color=Color(0xff08090a),contentColor=Color.White){Screen()}}}}
 private fun notifyTest(){if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),7);return};getSystemService(NotificationManager::class.java).notify(1,Notification.Builder(this,"brief").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("ALFRED").setContentText("Seu centro de comando está ativo.").setVisibility(Notification.VISIBILITY_PRIVATE).build())}


 private data class CalendarEntry(val title:String,val begin:Long,val end:Long,val allDay:Boolean)
 private var calendarAllowed by mutableStateOf(false)
 private var calendarBusy by mutableStateOf(false)
 private var calendarError by mutableStateOf(false)
 private var calendarEvents by mutableStateOf<List<CalendarEntry>>(emptyList())
 private var shareCalendar by mutableStateOf(false)
 private var wearStatus by mutableStateOf("Procurando Galaxy Watch")
 private var wearReachable by mutableStateOf(false)
 private var wearRevision by mutableIntStateOf(0)
 private var calendarGeneration=0
 private var observerRegistered=false
 private var active by mutableStateOf(false)
 private val observer=object:ContentObserver(Handler(Looper.getMainLooper())){
    override fun onChange(selfChange:Boolean){ if(active)refreshCalendar() }
 }
 private val calendarPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){ granted ->
    if(!granted&&shareCalendar){shareCalendar=false;prefs.edit().putBoolean("share_calendar_wear",false).apply()}
    refreshCalendar()
 }
 private val wearListener=DataClient.OnDataChangedListener { events ->
    for(event in events) if(event.type==DataEvent.TYPE_CHANGED) importWorkout(event.dataItem)
 }
 private val capabilityListener=CapabilityClient.OnCapabilityChangedListener {
    showWearNodes(it.nodes)
    if(it.nodes.isNotEmpty() && shareCalendar) refreshCalendar()
 }
 private fun connectCalendar(){
    if(checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED)refreshCalendar()
    else calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)
 }
 private fun openCalendar(title:String){
    try{
        startActivity(Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE,title.trim()))
    }catch(e:Exception){message="Nenhum aplicativo de agenda disponível."}
 }
 private fun formatEvent(e:CalendarEntry):String {
    val locale=Locale("pt","BR")
    val f=java.text.SimpleDateFormat(if(e.allDay)"EEE, dd MMM" else "EEE, dd MMM · HH:mm",locale)
    if(e.allDay)f.timeZone=java.util.TimeZone.getTimeZone("UTC")
    return f.format(java.util.Date(e.begin))+(if(e.allDay)" · Dia inteiro" else "")
 }
 private fun refreshCalendar(){
    calendarAllowed=checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED
    val generation=++calendarGeneration
    if(!calendarAllowed){
        calendarEvents=emptyList();calendarBusy=false
        if(observerRegistered){contentResolver.unregisterContentObserver(observer);observerRegistered=false}
        publishCalendar();return
    }
    if(active&&!observerRegistered){
        try{contentResolver.registerContentObserver(CalendarContract.Events.CONTENT_URI,true,observer);observerRegistered=true}catch(_:Exception){}
    }
    calendarBusy=true;calendarError=false
    Thread{
        val events=mutableListOf<CalendarEntry>()
        var failed=false
        try{
            val now=System.currentTimeMillis()
            val uri=CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(uri,now)
            ContentUris.appendId(uri,now+14L*24*60*60*1000)
            val projection=arrayOf(CalendarContract.Instances.TITLE,CalendarContract.Instances.BEGIN,CalendarContract.Instances.END,CalendarContract.Instances.ALL_DAY)
            contentResolver.query(uri.build(),projection,CalendarContract.Calendars.VISIBLE+" = 1",null,CalendarContract.Instances.BEGIN+" ASC")?.use{c->
                while(c.moveToNext()&&events.size<30){
                    events.add(CalendarEntry((c.getString(0)?:"Compromisso").take(160),c.getLong(1),c.getLong(2),c.getInt(3)==1))
                }
            } ?: run{failed=true}
        }catch(_:Exception){failed=true}
        runOnUiThread{
            if(generation==calendarGeneration&&!isDestroyed){
                calendarBusy=false;calendarError=failed;calendarEvents=if(failed)emptyList() else events
                publishCalendar()
            }
        }
    }.start()
 }
 private fun publishCalendar(){
    val enabled=shareCalendar&&calendarAllowed&&!calendarError
    val arr=JSONArray()
    if(enabled)calendarEvents.take(12).forEach{e->
        arr.put(JSONObject().put("title",e.title).put("begin",e.begin).put("end",e.end).put("allDay",e.allDay).put("when",formatEvent(e)))
    }
    val payload=JSONObject().put("enabled",enabled).put("events",arr).put("synced",System.currentTimeMillis())
    Wearable.getDataClient(this).putDataItem(PutDataRequest.create("/alfred/calendar").setData(payload.toString().toByteArray(Charsets.UTF_8)).setUrgent())
        .addOnFailureListener{ if(shareCalendar)wearStatus="Sincronização indisponível; tente novamente." }
 }
 private fun setSharing(value:Boolean){
    shareCalendar=value
    prefs.edit().putBoolean("share_calendar_wear",value).apply()
    if(value)refreshCalendar() else publishCalendar()
 }
 private fun showWearNodes(nodes:Set<Node>){
    wearReachable=nodes.isNotEmpty()
    wearStatus=if(wearReachable)nodes.joinToString(", "){it.displayName} else "Nenhum ALFRED encontrado no relógio"
 }
 private fun refreshWear(){
    Wearable.getCapabilityClient(this).getCapability("alfred_watch",CapabilityClient.FILTER_REACHABLE)
        .addOnSuccessListener{showWearNodes(it.nodes)}
        .addOnFailureListener{wearReachable=false;wearStatus="Wear OS indisponível"}
    Wearable.getDataClient(this).dataItems.addOnSuccessListener{buffer->
        try{for(item in buffer)importWorkout(item)}finally{buffer.release()}
    }
 }
 private fun importWorkout(item:DataItem){
    val path=item.uri.path?:return
    if(!path.startsWith("/alfred/workouts/"))return
    val id=path.substringAfterLast('/')
    if(id.isBlank()||id.length>60)return
    try{
        val raw=item.data?:return
        val data=JSONObject(String(raw,Charsets.UTF_8))
        val seconds=data.optLong("seconds",-1)
        if(seconds !in 1L..86400L)return
        val seen=prefs.getStringSet("wear_workout_ids",emptySet())?.toMutableSet()?:mutableSetOf()
        if(!seen.contains(id)){
            val a=load("train")
            val duration=if(seconds>=3600) "%dh %02dmin".format(seconds/3600,(seconds%3600)/60) else "%dmin %02ds".format(seconds/60,seconds%60)
            a.put("Galaxy Watch · "+duration)
            seen.add(id)
            if(!prefs.edit().putString("train",a.toString()).putStringSet("wear_workout_ids",seen).commit())return
            wearRevision++
        }
        Wearable.getDataClient(this).deleteDataItems(item.uri)
    }catch(_:Exception){}
 }
 override fun onResume(){
    super.onResume();active=true
    shareCalendar=prefs.getBoolean("share_calendar_wear",false)
    Wearable.getDataClient(this).addListener(wearListener)
    Wearable.getCapabilityClient(this).addListener(capabilityListener,"alfred_watch")
    refreshCalendar();refreshWear()
 }
 override fun onPause(){
    active=false
    if(observerRegistered){contentResolver.unregisterContentObserver(observer);observerRegistered=false}
    Wearable.getDataClient(this).removeListener(wearListener)
    Wearable.getCapabilityClient(this).removeListener(capabilityListener,"alfred_watch")
    super.onPause()
 }

 private val ink = Color(0xff08090b)
 private val panel = Color(0xff17191d)
 private val muted = Color(0xffa0a5af)
 private val silver = Color(0xffe5e8ee)
 private val rim = Color(0xff343840)
 private val accent = Color(0xffd0d8e6)
 private val panelShape = RoundedCornerShape(25.dp)

 @Composable private fun Screen() {
    var page by remember { mutableStateOf("Início") }
    var backgroundMotion by remember { mutableStateOf(prefs.getBoolean("ambient_motion",true)) }
    var revision by remember { mutableIntStateOf(0) }
    var desc by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val version = remember { packageManager.getPackageInfo(packageName, 0).longVersionCode }
    fun go(next:String) {
        if (page != next) {
            if (page == "Cofre") { unlocked = false; amount = ""; window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
            desc = ""; message = ""; focus.clearFocus(); page = next
        }
    }
    LaunchedEffect(page, unlocked) {
        if (page == "Cofre") window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    fun add(name:String,value:String) {
        val a=load(name); a.put(value); save(name,a); revision++
    }
    fun sendCommand() {
        val input=command.trim()
        if(input.isBlank()) return
        val t=input.lowercase(Locale.ROOT)
        when {
            t.contains("saldo")||t.contains("despesa")||t.contains("econom") -> { go("Cofre"); message="Autentique-se para acessar seus registros." }
            t.startsWith("agende ") -> { go("Agenda"); openCalendar(input.substringAfter(' ')); message="Confirme o compromisso na agenda." }
            t.contains("treino") -> go("Treino")
            t.contains("sono") -> go("Saúde")
            t.contains("token")||t=="ia"||t.contains("chatgpt")||t.contains("gemini")||t.contains("claude") -> go("IA")
            else -> message="Comandos locais: agenda, saldo, treino e sono."
        }
        command=""; focus.clearFocus()
    }
    Box(Modifier.fillMaxSize().background(ink)){
    LiquidMetalBackdrop(page,backgroundMotion,active,Modifier.matchParentSize())
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal=20.dp)
    ){
        Row(Modifier.fillMaxWidth().padding(top=14.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("alfred",color=silver,fontSize=29.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1.8).sp)
                Text(if(page=="Início") "Seu espaço pessoal" else "Seu espaço pessoal  /  "+page,
                    color=muted,fontSize=12.sp)
            }
            MetalIconButton("Sistema","Configurações"){go("Sistema")}
        }
        val entrance=remember(page){Animatable(0f)}
        LaunchedEffect(page){entrance.animateTo(1f,tween(260,easing=FastOutSlowInEasing))}
        key(page){
            Column(
                Modifier.weight(1f).fillMaxWidth().graphicsLayer{
                    alpha=entrance.value
                    translationY=(1f-entrance.value)*12.dp.toPx()
                }.verticalScroll(rememberScrollState()).padding(top=12.dp,bottom=16.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)
            ){
                when(page){
                    "Início" -> {
                        Hero()
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("Visão geral",fontSize=22.sp,fontWeight=FontWeight.SemiBold,color=silver)
                            Spacer(Modifier.weight(1f))
                            Text(java.text.SimpleDateFormat("dd MMM",Locale("pt","BR")).format(java.util.Date()),color=muted,fontSize=12.sp)
                        }
                        val agenda=remember(revision,calendarEvents){load("agenda").length()+calendarEvents.size}
                        val treino=remember(revision,wearRevision){load("train").length()}
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Tile("Agenda",agenda.toString(),if(agenda==1)"compromisso" else "compromissos",Modifier.weight(1f)){go("Agenda")}
                            Tile("Cofre","Privado","Dados financeiros",Modifier.weight(1f)){go("Cofre")}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Tile("Treino",treino.toString(),if(treino==1)"registro" else "registros",Modifier.weight(1f)){go("Treino")}
                            Tile("Saúde","Offline","Conectar futuramente",Modifier.weight(1f)){go("Saúde")}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Tile("IA","3 apps","Acesso rápido",Modifier.weight(1f)){go("IA")}
                            Tile("Sistema","Build "+version,"Atualizações",Modifier.weight(1f)){go("Sistema")}
                        }
                    }
                    "Cofre" -> {
                        PageTitle("Cofre","Seu controle financeiro")
                        if(!unlocked){
                            Section {
                                Glyph("Cofre",Modifier.size(32.dp),silver)
                                Text("Acesso protegido",fontSize=22.sp,fontWeight=FontWeight.SemiBold,color=silver)
                                Text("Use a biometria ou credencial do seu dispositivo.",color=muted,fontSize=14.sp)
                                SilverButton("Desbloquear"){auth()}
                            }
                        }else{
                            val a=remember(revision,unlocked){load("money")}
                            val total=(0 until a.length()).sumOf{a.getJSONObject(it).getDouble("value")}
                            Section {
                                Text("Saldo registrado",color=muted,fontSize=13.sp)
                                Text("R$ "+java.text.NumberFormat.getNumberInstance(Locale("pt","BR")).apply{minimumFractionDigits=2;maximumFractionDigits=2}.format(total),
                                    color=silver,fontSize=30.sp,fontWeight=FontWeight.SemiBold)
                                TextButton(onClick={unlocked=false;desc="";amount=""}){Text("Bloquear cofre",color=accent)}
                            }
                            Section {
                                Text("Novo lançamento",color=silver,fontWeight=FontWeight.SemiBold,fontSize=18.sp)
                                Field(desc,{desc=it},"Descrição")
                                Field(amount,{amount=it},"Valor • negativo para despesas")
                                SilverButton("Registrar lançamento"){
                                    val v=amount.replace(',','.').toDoubleOrNull()
                                    if(v!=null&&v.isFinite()&&desc.isNotBlank()){
                                        val records=load("money");records.put(JSONObject().put("name",desc.trim()).put("value",v))
                                        save("money",records); revision++;desc="";amount="";focus.clearFocus();message="Lançamento registrado."
                                    }else message="Informe a descrição e um valor válido."
                                }
                            }
                            if(a.length()>0){
                                Text("Lançamentos",fontSize=19.sp,color=silver,fontWeight=FontWeight.SemiBold)
                                Section{
                                    for(i in a.length()-1 downTo 0){
                                        val o=a.getJSONObject(i)
                                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                            Text(o.getString("name"),Modifier.weight(1f),color=silver,fontSize=15.sp)
                                            Text("R$ %.2f".format(o.getDouble("value")),color=accent,fontSize=14.sp)
                                        }
                                        if(i>0) HorizontalDivider(color=rim)
                                    }
                                }
                            }
                        }
                    }
                    "Treino" -> {
                        val records=remember(revision,wearRevision){load("train")}
                        val legacy=remember(records){(0 until records.length()).map{records.optString(it)}.filter{it.isNotBlank()&&!it.startsWith("Treino guiado · ")}}
                        WorkoutDashboard(workoutStore,legacy,{summary->add("train",summary);message="Sessão salva."},{note->add("train",note);message="Registro salvo."})
                    }
                    "Agenda" -> {
                        val isAgenda=page=="Agenda"
                        val name=if(isAgenda)"agenda" else "train"
                        val a=remember(revision,name,wearRevision){load(name)}
                        PageTitle(page,if(isAgenda)"Organize seu dia" else "Acompanhe seu progresso")

                        if(isAgenda){
                            Section{
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Glyph("Agenda",Modifier.size(25.dp),silver)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)){
                                        Text("Agenda do dispositivo",color=silver,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                                        Text(if(calendarAllowed)"Calendários sincronizados no Android" else "Permissão necessária",color=muted,fontSize=12.sp)
                                    }
                                }
                                if(!calendarAllowed){
                                    Text("Conecte suas agendas do Google ou Samsung que aparecem no calendário do celular.",color=muted,fontSize=13.sp)
                                    SilverButton("Conectar agenda"){connectCalendar()}
                                }else{
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Text("Próximos 14 dias",color=muted,modifier=Modifier.weight(1f),fontSize=13.sp)
                                        TextButton(onClick={refreshCalendar()}){Text("Atualizar")}
                                    }
                                    if(calendarBusy) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
                                    else if(calendarError) Text("Não foi possível ler a agenda.",color=muted,fontSize=14.sp)
                                    else if(calendarEvents.isEmpty()) Text("Nenhum compromisso encontrado.",color=muted,fontSize=14.sp)
                                    else calendarEvents.forEachIndexed{i,e->
                                        Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
                                            Text(e.title,color=silver,fontSize=15.sp,fontWeight=FontWeight.Medium)
                                            Text(formatEvent(e),color=muted,fontSize=12.sp)
                                        }
                                        if(i<calendarEvents.lastIndex)HorizontalDivider(color=rim)
                                    }
                                    OutlinedButton(onClick={openCalendar(desc)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Text("Novo evento na agenda")}
                                }
                            }
                        }

                        Section {
                            Text(if(isAgenda)"Anotação local" else "Novo treino",color=silver,fontSize=19.sp,fontWeight=FontWeight.SemiBold)
                            Field(desc,{desc=it},if(isAgenda)"Compromisso e horário" else "Exercício, carga e repetições")
                            SilverButton("Registrar"){
                                if(desc.isNotBlank()){add(name,desc.trim());desc="";focus.clearFocus();message="Registro salvo."}
                            }
                        }
                        Section{
                            if(a.length()==0){
                                Text("Nenhum registro",color=silver,fontWeight=FontWeight.Medium)
                                Text("Seus registros aparecerão aqui.",fontSize=14.sp,color=muted)
                            }else{
                                for(i in a.length()-1 downTo 0){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        Box(Modifier.size(8.dp).background(accent,CircleShape))
                                        Spacer(Modifier.width(12.dp))
                                        Text(a.getString(i),color=silver,modifier=Modifier.weight(1f),fontSize=15.sp)
                                    }
                                    if(i>0) HorizontalDivider(color=rim)
                                }
                            }
                        }
                    }
                    "Saúde" -> {
                        PageTitle("Saúde","Conectividade do dispositivo")
                        Section{
                            Glyph("Saúde",Modifier.size(32.dp),silver)
                            Text("Health Connect",fontSize=20.sp,color=silver,fontWeight=FontWeight.SemiBold)
                            Text("Integração ainda não disponível. Nenhum dado de saúde foi importado.",color=muted,fontSize=14.sp)
                        }
                    }
                    "IA" -> { AiShortcutsPage() }
                    "Sistema" -> {
                        PageTitle("Sistema","Configurações e manutenção")
                        Section{
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    Text("Fundo animado",color=silver,fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                                    Text("Reflexos de metal líquido e transições entre abas.",color=muted,fontSize=12.sp)
                                }
                                Switch(checked=backgroundMotion,onCheckedChange={backgroundMotion=it;prefs.edit().putBoolean("ambient_motion",it).apply()})
                            }
                        }

                        Section{
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Glyph("Sistema",Modifier.size(28.dp),silver)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)){
                                    Text("Galaxy Watch",fontSize=19.sp,color=silver,fontWeight=FontWeight.SemiBold)
                                    Text(wearStatus,color=if(wearReachable)Color(0xffa6e3c0) else muted,fontSize=12.sp)
                                }
                            }
                            Text("Instale a versão Wear do ALFRED no relógio emparelhado com este celular.",fontSize=13.sp,color=muted)
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Column(Modifier.weight(1f)){
                                    Text("Compartilhar agenda",color=silver,fontSize=15.sp)
                                    Text("Envia títulos e horários ao relógio. O cofre não é compartilhado.",color=muted,fontSize=12.sp)
                                }
                                Switch(checked=shareCalendar,onCheckedChange={value->if(value&&!calendarAllowed){setSharing(true);connectCalendar()}else setSharing(value)})
                            }
                            OutlinedButton(onClick={refreshWear();refreshCalendar()},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Text("Sincronizar agora")}
                            Text("Treinos salvos no relógio são importados quando o ALFRED estiver aberto neste celular.",color=muted,fontSize=12.sp)
                        }

                        Section {
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Glyph("Sistema",Modifier.size(30.dp),silver)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)){
                                    Text("ALFRED OS",fontSize=20.sp,color=silver,fontWeight=FontWeight.SemiBold)
                                    Text("Build "+version+" · Android",fontSize=13.sp,color=muted)
                                }
                            }
                            HorizontalDivider(color=rim)
                            SilverButton("Verificar atualizações"){checkUpdate(true)}
                            Text("Novas versões são verificadas ao iniciar o aplicativo.",color=muted,fontSize=13.sp)
                        }
                        Section{
                            Text("Notificações",fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=silver)
                            Text("Teste a entrega de alertas do Alfred.",color=muted,fontSize=13.sp)
                            OutlinedButton(onClick={notifyTest()},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Text("Enviar notificação de teste",color=silver)}
                        }
                    }
                }
            }
        }
        if(message.isNotBlank()){
            Text(message,color=accent,fontSize=12.sp,modifier=Modifier.fillMaxWidth().padding(bottom=8.dp))
        }
        if(page=="Início"){
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(panel.copy(alpha=.91f)).border(1.dp,rim,RoundedCornerShape(24.dp)).padding(5.dp),
                verticalAlignment=Alignment.CenterVertically){
                TextField(command,{command=it},modifier=Modifier.weight(1f),singleLine=true,
                    placeholder={Text("Pergunte ao Alfred",fontSize=14.sp,color=muted)},
                    colors=TextFieldDefaults.colors(focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent,
                        focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,focusedTextColor=silver,unfocusedTextColor=silver))
                MetalIconButton("Voz","Reconhecimento de voz"){
                    try{speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR"))}catch(e:Exception){message="Voz indisponível"}
                }
                Spacer(Modifier.width(4.dp))
                MetalIconButton("Enviar","Enviar comando",true){sendCommand()}
            }
            Spacer(Modifier.height(10.dp))
        }
        Dock(page,{go(it)})
        Spacer(Modifier.height(10.dp))
    }
    }
 }


 private data class AiShortcut(val name:String,val maker:String,val pkg:String,val url:String,val initial:String,val tint:Color)
 private val aiShortcuts=listOf(
    AiShortcut("ChatGPT","OpenAI","com.openai.chatgpt","https://chatgpt.com/","G",Color(0xffa6e3c0)),
    AiShortcut("Gemini","Google","com.google.android.apps.bard","https://gemini.google.com/","✦",Color(0xffa6c6ff)),
    AiShortcut("Claude","Anthropic","com.anthropic.claude","https://claude.ai/","C",Color(0xffedbb9d))
 )
 private fun removeLegacyAiCredentials(){
    if(prefs.getBoolean("ai_api_removed",false))return
    val deleted=runCatching{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        if(ks.containsAlias("alfred-ai-credentials"))ks.deleteEntry("alfred-ai-credentials")
        !ks.containsAlias("alfred-ai-credentials")
    }.getOrDefault(false)
    val cleared=runCatching{
        val ok=getSharedPreferences("alfred_ai",MODE_PRIVATE).edit().clear().commit()
        if(ok)deleteSharedPreferences("alfred_ai")
        ok
    }.getOrDefault(false)
    if(deleted&&cleared)prefs.edit().putBoolean("ai_api_removed",true).apply()
 }
 private fun openAiApp(shortcut:AiShortcut){
    val opened=runCatching{
        val launch=packageManager.getLaunchIntentForPackage(shortcut.pkg)
        if(launch==null)false else {startActivity(launch);true}
    }.getOrDefault(false)
    if(!opened)try{
        startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(shortcut.url)))
    }catch(_:Exception){message="Não foi possível abrir "+shortcut.name+"."}
 }
 @Composable private fun AiShortcutsPage(){
    PageTitle("Inteligência","Seus aplicativos de IA")
    Section{
        aiShortcuts.forEachIndexed{i,shortcut->
            val source=remember{MutableInteractionSource()}
            val pressed by source.collectIsPressedAsState()
            val scale by animateFloatAsState(if(pressed).97f else 1f,spring(dampingRatio=.8f,stiffness=400f),label="shortcut")
            val installedIcon=remember(shortcut.pkg){
                runCatching{
                    val drawable=packageManager.getApplicationIcon(shortcut.pkg)
                    val bitmap=android.graphics.Bitmap.createBitmap(96,96,android.graphics.Bitmap.Config.ARGB_8888)
                    drawable.setBounds(0,0,96,96)
                    drawable.draw(android.graphics.Canvas(bitmap))
                    bitmap.asImageBitmap()
                }.getOrNull()
            }
            Row(Modifier.fillMaxWidth().graphicsLayer{scaleX=scale;scaleY=scale}.clip(RoundedCornerShape(16.dp))
                .clickable(interactionSource=source,indication=null,role=Role.Button,onClickLabel="Abrir "+shortcut.name){openAiApp(shortcut)}
                .padding(vertical=10.dp,horizontal=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xff252930))
                    .border(1.dp,rim,RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){
                    if(installedIcon!=null)Image(installedIcon,contentDescription=null,modifier=Modifier.fillMaxSize())
                    else Text(shortcut.initial,color=shortcut.tint,fontSize=26.sp,fontWeight=FontWeight.Bold)
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Text(shortcut.name,color=silver,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                    Text(shortcut.maker,color=muted,fontSize=12.sp)
                }
                Text("↗",color=muted,fontSize=22.sp)
            }
            if(i<aiShortcuts.lastIndex)HorizontalDivider(color=rim)
        }
    }
    Text("Abre o aplicativo oficial instalado ou o site no navegador. Nenhuma chave de API é necessária.",color=muted,fontSize=12.sp)
 }

 @Composable private fun PageTitle(title:String,subtitle:String){
    Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text(title,color=silver,fontSize=32.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp)
        Text(subtitle,color=muted,fontSize=14.sp)
    }
 }

 @Composable private fun Section(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().clip(panelShape).background(panel.copy(alpha=.88f)).border(1.dp,rim,panelShape).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp),content=content)
 }

 @Composable private fun Field(value:String,onChange:(String)->Unit,hint:String){
    OutlinedTextField(value,onChange,modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(18.dp),
        label={Text(hint)},colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=accent,unfocusedBorderColor=rim,focusedTextColor=silver,unfocusedTextColor=silver))
 }

 @Composable private fun SilverButton(label:String,onClick:()->Unit){
    Button(onClick=onClick,modifier=Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(17.dp),
        colors=ButtonDefaults.buttonColors(containerColor=silver,contentColor=ink)){
        Text(label,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    }
 }

 @Composable private fun Hero(){
    val shape=RoundedCornerShape(30.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Color(0xff1b2028).copy(alpha=.86f),Color(0xff0b0d11).copy(alpha=.86f),Color(0xff101216).copy(alpha=.88f))))
        .border(1.dp,Brush.verticalGradient(listOf(Color(0xff646b76),Color(0xff242830))),shape)
        .padding(horizontal=20.dp,vertical=16.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(7.dp).background(Color(0xffa6e3c0),CircleShape))
            Spacer(Modifier.width(7.dp))
            Text("Assistente local",color=muted,fontSize=12.sp)
        }
        Orb()
        Text("À sua disposição, senhor.",color=silver,fontSize=19.sp,fontWeight=FontWeight.Medium,letterSpacing=(-.4).sp)
        Spacer(Modifier.height(4.dp))
    }
 }

 @Composable private fun Tile(name:String,value:String,detail:String,modifier:Modifier,onClick:()->Unit){
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if(pressed).96f else 1f,spring(dampingRatio=.75f,stiffness=400f),label="tilePress")
    val shape=RoundedCornerShape(24.dp)
    Column(modifier.height(126.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(shape)
        .background(Brush.linearGradient(listOf(Color(0xff252a31).copy(alpha=.85f),Color(0xff16181c).copy(alpha=.88f),Color(0xff1b1e23).copy(alpha=.88f))))
        .border(1.dp,Brush.linearGradient(listOf(Color(0xff555b64),Color(0xff282b31))),shape)
        .clickable(interactionSource=source,indication=null,role=Role.Button,onClick=onClick).padding(14.dp),
        verticalArrangement=Arrangement.SpaceBetween){
        Row(verticalAlignment=Alignment.CenterVertically){
            Glyph(name,Modifier.size(20.dp),accent)
            Spacer(Modifier.width(8.dp))
            Text(name,color=muted,fontSize=12.sp,fontWeight=FontWeight.Medium)
        }
        Column{
            Text(value,color=silver,fontSize=23.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.6).sp,maxLines=1)
            Text(detail,color=muted,fontSize=11.sp,maxLines=1)
        }
    }
 }

 @Composable private fun Dock(page:String,go:(String)->Unit){
    val tabs=listOf("Início","Agenda","Treino","Cofre","IA")
    val shape=RoundedCornerShape(28.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Color(0xff2c3037).copy(alpha=.90f),Color(0xff181a1f).copy(alpha=.92f))))
        .border(1.dp,Color(0xff454a54),shape).padding(5.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){
        tabs.forEach{tab->
            val selected=tab==page
            val highlight by animateFloatAsState(if(selected)1f else 0f,tween(220),label="dock")
            val tone=lerp(muted,ink,highlight)
            val tabShape=RoundedCornerShape(23.dp)
            Column(Modifier.weight(1f).clip(tabShape)
                .background(Brush.verticalGradient(listOf(lerp(Color(0xff2a3039),Color(0xfff1f3f7),highlight),lerp(Color(0xff15191f),Color(0xffb8c0ca),highlight))))
                .border(1.dp,lerp(Color(0xff3c434d),Color(0xfff0f4fa),highlight),tabShape)
                .clickable(role=Role.Tab){go(tab)}.padding(vertical=10.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                Glyph(tab,Modifier.size(20.dp),tone)
                Text(tab,fontSize=9.sp,color=tone,fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal,maxLines=1)
            }
        }
    }
 }

 @Composable private fun MetalIconButton(name:String,description:String,bright:Boolean=false,onClick:()->Unit){
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if(pressed).88f else 1f,spring(stiffness=450f),label="iconPress")
    Box(Modifier.size(44.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(CircleShape)
        .background(if(bright)silver else Color(0xff292d33))
        .border(1.dp,if(bright)Color(0xfff7f8fc) else rim,CircleShape)
        .clickable(interactionSource=source,indication=null,onClickLabel=description,role=Role.Button,onClick=onClick),
        contentAlignment=Alignment.Center){
        Glyph(name,Modifier.size(21.dp),if(bright)ink else silver)
    }
 }

 @Composable private fun Glyph(name:String,modifier:Modifier,color:Color){
    Canvas(modifier){
        val w=size.width;val h=size.height;val sw=w*.085f
        fun pt(x:Float,y:Float)=Offset(x*w,y*h)
        fun line(x1:Float,y1:Float,x2:Float,y2:Float){drawLine(color,pt(x1,y1),pt(x2,y2),sw,StrokeCap.Round)}
        fun path(vararg coords:Float,closed:Boolean=false){
            val p=Path();p.moveTo(coords[0]*w,coords[1]*h)
            for(i in 2 until coords.size step 2)p.lineTo(coords[i]*w,coords[i+1]*h)
            if(closed)p.close();drawPath(p,color,style=Stroke(sw,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        fun rect(x:Float,y:Float,r:Float,b:Float,corner:Float=.10f){
            drawRoundRect(color,pt(x,y),Size((r-x)*w,(b-y)*h),CornerRadius(w*corner),style=Stroke(sw))
        }
        when(name){
            "Início"->{path(.12f,.46f,.50f,.13f,.88f,.46f);path(.24f,.42f,.24f,.87f,.42f,.87f,.42f,.65f,.58f,.65f,.58f,.87f,.76f,.87f,.76f,.42f)}
            "Agenda"->{rect(.13f,.23f,.87f,.89f);line(.13f,.43f,.87f,.43f);line(.33f,.12f,.33f,.32f);line(.67f,.12f,.67f,.32f);drawCircle(color,w*.045f,pt(.35f,.63f));drawCircle(color,w*.045f,pt(.63f,.63f))}
            "Cofre"->{rect(.18f,.45f,.82f,.88f);drawArc(color,180f,180f,false,pt(.31f,.10f),Size(.38f*w,.59f*h),style=Stroke(sw,cap=StrokeCap.Round));line(.5f,.62f,.5f,.72f)}
            "Treino"->{line(.28f,.5f,.72f,.5f);line(.23f,.29f,.23f,.71f);line(.12f,.39f,.12f,.61f);line(.77f,.29f,.77f,.71f);line(.88f,.39f,.88f,.61f)}
            "Saúde"->{val p=Path();p.moveTo(w*.5f,h*.85f);p.cubicTo(w*.12f,h*.60f,w*.03f,h*.35f,w*.22f,h*.20f);p.cubicTo(w*.34f,h*.10f,w*.47f,h*.16f,w*.5f,h*.32f);p.cubicTo(w*.53f,h*.16f,w*.66f,h*.10f,w*.78f,h*.20f);p.cubicTo(w*.97f,h*.35f,w*.88f,h*.60f,w*.5f,h*.85f);drawPath(p,color,style=Stroke(sw,cap=StrokeCap.Round,join=StrokeJoin.Round))}
            "IA"->{path(.5f,.08f,.62f,.38f,.92f,.5f,.62f,.62f,.5f,.92f,.38f,.62f,.08f,.5f,.38f,.38f,closed=true)}
            "Sistema"->{drawCircle(color,w*.33f,pt(.5f,.5f),style=Stroke(sw));drawCircle(color,w*.11f,pt(.5f,.5f),style=Stroke(sw));for(i in 0..7){val a=i*Math.PI/4;line(.5f+(.34*cos(a)).toFloat(),.5f+(.34*sin(a)).toFloat(),.5f+(.45*cos(a)).toFloat(),.5f+(.45*sin(a)).toFloat())}}
            "Voz"->{rect(.34f,.09f,.66f,.61f,.16f);drawArc(color,0f,180f,false,pt(.20f,.23f),Size(.6f*w,.56f*h),style=Stroke(sw,cap=StrokeCap.Round));line(.5f,.79f,.5f,.92f);line(.36f,.92f,.64f,.92f)}
            "Enviar"->{line(.5f,.81f,.5f,.18f);path(.22f,.45f,.5f,.18f,.78f,.45f)}
        }
    }
 }

 @Composable private fun Orb(){
    val transition=rememberInfiniteTransition(label="liquid")
    val phase by transition.animateFloat(0f,2f*PI.toFloat(),infiniteRepeatable(tween(9500,easing=LinearEasing)),label="flow")
    Canvas(Modifier.fillMaxWidth().height(142.dp)){
        val center=Offset(size.width/2f,size.height/2f)
        val r=size.height*.34f
        val a=phase
        drawCircle(Brush.radialGradient(listOf(Color(0xffaebed7).copy(alpha=.20f),Color.Transparent),center=center,radius=r*1.95f),r*1.95f,center)
        val p=Path()
        for(i in 0..120){
            val t=i/120f*2f*PI.toFloat()
            val rr=r*(1f+.115f*sin(3f*t+a)+.065f*cos(2f*t-a)+.04f*sin(5f*t-2f*a))
            val x=center.x+rr*cos(t);val y=center.y+rr*sin(t)
            if(i==0)p.moveTo(x,y) else p.lineTo(x,y)
        }
        p.close()
        clipPath(p){
            drawRect(Brush.linearGradient(
                .0f to Color(0xff080a0e),.18f to Color(0xff7c8799),.31f to Color(0xffe8f0ff),.42f to Color(0xff424b5c),
                .55f to Color(0xff10141d),.70f to Color(0xffbcc8dc),.85f to Color(0xff5c697c),1f to Color(0xff10131a),
                start=Offset(center.x-r*1.4f,center.y-r+sin(a)*r*.36f),
                end=Offset(center.x+r,center.y+r+cos(a)*r*.45f)
            ))
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha=.91f),Color(0xffc5d4ec).copy(alpha=.25f),Color.Transparent),
                center=center+Offset(cos(a)*r*.47f,-r*.48f+sin(a)*r*.16f),radius=r*.90f),
                radius=r*2f,center=center)
            drawCircle(Brush.radialGradient(listOf(Color(0xff030509).copy(alpha=.86f),Color.Transparent),
                center=center+Offset(-cos(a)*r*.5f,r*.46f),radius=r*.75f),radius=r*2f,center=center)
        }
        drawPath(p,Brush.linearGradient(listOf(Color(0xffedf5ff),Color(0xff3d4656),Color(0xffb7c5dc)),start=center-Offset(r,r),end=center+Offset(r,r)),style=Stroke(1.25.dp.toPx()))
    }
 }
}
