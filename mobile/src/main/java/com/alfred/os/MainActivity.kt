package com.alfred.os
import android.app.*
import android.os.Bundle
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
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
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);checkUpdate();getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("brief","Alfred",NotificationManager.IMPORTANCE_DEFAULT));setContent{MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xffc5c7ca),background=Color(0xff08090a),surface=Color(0xff181a1c),onBackground=Color.White,onSurface=Color.White,onPrimary=Color.Black)){Surface(color=Color(0xff08090a),contentColor=Color.White){Screen()}}}}
 private fun notifyTest(){if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),7);return};getSystemService(NotificationManager::class.java).notify(1,Notification.Builder(this,"brief").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("ALFRED").setContentText("Seu centro de comando está ativo.").setVisibility(Notification.VISIBILITY_PRIVATE).build())}
 @Composable private fun Screen(){var page by remember{mutableStateOf("Início")};var revision by remember{mutableIntStateOf(0)};var desc by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};val tabs=listOf("Início","IA","Agenda","Saúde","Cofre","Treino");LaunchedEffect(page,unlocked){if(page=="Cofre"&&unlocked)window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)}
 fun add(name:String,value:String){val a=load(name);a.put(value);save(name,a);revision++}
 fun run(){val t=command.lowercase(Locale.ROOT);when{t.contains("saldo")||t.contains("despesa")||t.contains("econom")->{page="Cofre";message="Autentique-se e confirme o lançamento."};t.startsWith("agende ")->{add("agenda",command.substringAfter(' '));page="Agenda"};t.contains("treino")->page="Treino";t.contains("sono")->page="Saúde";t.contains("token")->page="IA";else->message="Comandos locais: agende, saldo, treino, sono, tokens."};command=""}
 Column(Modifier.fillMaxSize().background(Color(0xff08090a)).padding(16.dp).statusBarsPadding().navigationBarsPadding()){Text("A L F R E D",style=MaterialTheme.typography.headlineMedium);Text("LIQUID METAL • PERSONAL INTELLIGENCE",style=MaterialTheme.typography.labelSmall);Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){Spacer(Modifier.height(10.dp));Text(page,style=MaterialTheme.typography.headlineSmall);when(page){"Início"->{Orb();Text("À sua disposição, senhor.");tabs.drop(1).forEach{Button(onClick={page=it},modifier=Modifier.fillMaxWidth()){Text(it)}};OutlinedButton(onClick={notifyTest()}){Text("Testar notificação")};OutlinedButton(onClick={checkUpdate(true)}){Text("Verificar atualizações")}};"Cofre"->{if(!unlocked){Text("Dados financeiros protegidos");Button(onClick={auth()}){Text("Biometria / credencial do aparelho")}}else{val a=remember(revision,unlocked){load("money")};val total=(0 until a.length()).sumOf{a.getJSONObject(it).getDouble("value")};Text("Saldo registrado: R$ %.2f".format(total));OutlinedTextField(desc,{desc=it},label={Text("Descrição")});OutlinedTextField(amount,{amount=it},label={Text("Valor: negativo para despesa")});Button(onClick={val v=amount.replace(',','.').toDoubleOrNull();if(v!=null&&v.isFinite()&&desc.isNotBlank()){a.put(JSONObject().put("name",desc).put("value",v));save("money",a);revision++;desc="";amount=""}}){Text("Confirmar lançamento")};for(i in 0 until a.length()){val o=a.getJSONObject(i);Text(o.getString("name")+" • R$ "+o.getDouble("value"))};Button(onClick={unlocked=false}){Text("Bloquear")}}};"Agenda","Treino"->{val name=if(page=="Agenda")"agenda" else "train";val a=remember(revision,name){load(name)};OutlinedTextField(desc,{desc=it},label={Text(if(name=="agenda")"Compromisso e horário" else "Exercício, carga e repetições")});Button(onClick={if(desc.isNotBlank()){add(name,desc);desc=""}}){Text("Registrar")};for(i in 0 until a.length()){Text(a.getString(i))}};"Saúde"->Text("Health Connect ainda não conectado. Nenhuma medição inventada.");"IA"->Text("Conectores de uso e custos ainda não configurados. Nenhuma cota inventada.")}};Text(message,style=MaterialTheme.typography.bodySmall);Row(verticalAlignment=Alignment.CenterVertically){OutlinedTextField(command,{command=it},modifier=Modifier.weight(1f),placeholder={Text("Comando para Alfred")});TextButton(onClick={try{speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR"))}catch(e:Exception){message="Voz indisponível"}}){Text("Voz")};TextButton(onClick={run()}){Text("Ir")}};Row(Modifier.horizontalScroll(rememberScrollState())){tabs.forEach{t->TextButton(onClick={if(page=="Cofre"&&t!=page)unlocked=false;page=t;desc=""}){Text(t)}}}}}
 @Composable fun Orb(){val tr=rememberInfiniteTransition(label="metal");val angle by tr.animateFloat(0f,360f,infiniteRepeatable(tween(6500,easing=LinearEasing)),label="rotation");val pulse by tr.animateFloat(.92f,1.05f,infiniteRepeatable(tween(1800),RepeatMode.Reverse),label="pulse");Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){Box(Modifier.size(110.dp).scale(pulse).rotate(angle).clip(RoundedCornerShape(43,57,48,52)).background(Brush.radialGradient(listOf(Color.White,Color(0xff777b80),Color.Black,Color(0xffc5c8cc),Color(0xff303235),Color.LightGray))))}}
}
