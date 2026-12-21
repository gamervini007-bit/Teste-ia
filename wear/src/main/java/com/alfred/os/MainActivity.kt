package com.alfred.os

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.google.android.gms.wearable.*
import org.json.JSONObject
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity:ComponentActivity(){
    private data class Event(val title:String,val time:String,val end:Long)
    private var agenda by mutableStateOf<List<Event>>(emptyList())
    private var shared by mutableStateOf(false)
    private var synced by mutableStateOf(0L)
    private var phoneConnected by mutableStateOf(false)
    private var transfer by mutableStateOf("")
    private val silver=Color(0xffe7ebf1)
    private val muted=Color(0xffadb4bf)
    private val dark=Color(0xff16191e)
    private val dataListener=DataClient.OnDataChangedListener{events->
        for(e in events){
            if(e.dataItem.uri.path=="/alfred/calendar"){
                if(e.type==DataEvent.TYPE_CHANGED)readCalendar(e.dataItem)
                else if(e.type==DataEvent.TYPE_DELETED){agenda=emptyList();shared=false;synced=0L}
            }
        }
    }
    private val capabilityListener=CapabilityClient.OnCapabilityChangedListener{
        phoneConnected=it.nodes.isNotEmpty()
    }
    override fun onResume(){
        super.onResume()
        Wearable.getDataClient(this).addListener(dataListener)
        Wearable.getCapabilityClient(this).addListener(capabilityListener,"alfred_phone")
        refresh()
    }
    override fun onPause(){
        Wearable.getDataClient(this).removeListener(dataListener)
        Wearable.getCapabilityClient(this).removeListener(capabilityListener,"alfred_phone")
        super.onPause()
    }
    private fun refresh(){
        Wearable.getCapabilityClient(this).getCapability("alfred_phone",CapabilityClient.FILTER_REACHABLE)
            .addOnSuccessListener{phoneConnected=it.nodes.isNotEmpty()}
            .addOnFailureListener{phoneConnected=false}
        Wearable.getDataClient(this).dataItems.addOnSuccessListener{buffer->
            var found=false
            try{for(item in buffer)if(item.uri.path=="/alfred/calendar"){readCalendar(item);found=true}}
            finally{buffer.release()}
            if(!found){agenda=emptyList();shared=false;synced=0L}
        }
    }
    private fun readCalendar(item:DataItem){
        try{
            val payload=JSONObject(String(item.data?:return,Charsets.UTF_8))
            val updated=payload.optLong("synced")
            if(updated<synced)return
            synced=updated
            shared=payload.optBoolean("enabled")
            val events=payload.optJSONArray("events")
            agenda=if(!shared||events==null)emptyList() else (0 until events.length()).mapNotNull{i->
                val e=events.optJSONObject(i)?:return@mapNotNull null
                Event(e.optString("title","Compromisso"),e.optString("when"),e.optLong("end"))
            }.filter{it.end>=System.currentTimeMillis()}
        }catch(_:Exception){agenda=emptyList();shared=false}
    }
    private fun sendWorkout(seconds:Long,onSaved:()->Unit){
        if(seconds<=0||seconds>86400)return
        transfer="Enviando…"
        val payload=JSONObject().put("seconds",seconds).put("recorded",System.currentTimeMillis())
        val req=PutDataRequest.create("/alfred/workouts/"+UUID.randomUUID().toString()).setData(payload.toString().toByteArray(Charsets.UTF_8)).setUrgent()
        Wearable.getDataClient(this).putDataItem(req).addOnSuccessListener{
            transfer="Salvo para sincronizar";onSaved()
        }.addOnFailureListener{transfer="Não foi possível salvar. Tente novamente."}
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        setContent{
            MaterialTheme(colorScheme=darkColorScheme(primary=silver,onPrimary=Color.Black,background=Color.Black,surface=dark,onSurface=silver)){
                Surface(color=Color.Black,contentColor=silver){
                    WatchScreen()
                }
            }
        }
    }
    @Composable private fun WatchScreen(){
        var tab by rememberSaveable{mutableStateOf("Início")}
        var accumulated by rememberSaveable{mutableLongStateOf(0)}
        var start by rememberSaveable{mutableLongStateOf(0)}
        var elapsed by remember{mutableLongStateOf(0)}
        val running=start!=0L
        LaunchedEffect(start,accumulated){
            elapsed=accumulated+if(start!=0L)(SystemClock.elapsedRealtime()-start).coerceAtLeast(0)else 0
            while(start!=0L){kotlinx.coroutines.delay(250);elapsed=accumulated+(SystemClock.elapsedRealtime()-start).coerceAtLeast(0)}
        }
        val seconds=elapsed/1000
        Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(horizontal=27.dp,vertical=22.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text("alfred",fontSize=18.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.6).sp)
            if(tab=="Início"){
                Box(Modifier.size(38.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xff171d26),Color(0xfff0f3fa),Color(0xff6e788a),Color(0xff19212c)))).border(1.dp,silver.copy(alpha=.6f),CircleShape))
                Text(if(phoneConnected)"Celular conectado" else "Celular não encontrado",fontSize=11.sp,color=if(phoneConnected)Color(0xffa6e3c0)else muted)
                MetalButton("Agenda"+if(shared)" · "+agenda.size else ""){tab="Agenda"}
                MetalButton("Treino"){tab="Treino"}
                TextButton(onClick={refresh()}){Text("Atualizar",fontSize=12.sp)}
            }else if(tab=="Agenda"){
                Text("Agenda",fontSize=19.sp,fontWeight=FontWeight.SemiBold)
                if(!shared){
                    Text("Ative o compartilhamento de agenda no ALFRED do celular.",fontSize=13.sp,color=muted)
                }else if(agenda.isEmpty()){
                    Text("Sem próximos eventos",fontSize=13.sp,color=muted)
                }else{
                    agenda.forEach{event->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(dark).padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                            Text(event.title,fontSize=13.sp,color=silver,fontWeight=FontWeight.Medium)
                            Text(event.time,fontSize=10.sp,color=muted)
                        }
                    }
                }
                if(synced>0)Text("Sincronizado "+SimpleDateFormat("dd/MM HH:mm",Locale("pt","BR")).format(Date(synced)),color=muted,fontSize=10.sp)
                TextButton(onClick={refresh()}){Text("Atualizar",fontSize=12.sp)}
                MetalButton("Voltar"){tab="Início"}
            }else{
                Text("Treino",fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                Text(if(seconds>=3600)"%d:%02d:%02d".format(seconds/3600,(seconds%3600)/60,seconds%60)else "%02d:%02d".format(seconds/60,seconds%60),fontSize=30.sp,fontWeight=FontWeight.SemiBold)
                MetalButton(if(running)"Pausar" else if(elapsed>0)"Continuar" else "Iniciar"){
                    if(running){accumulated+=SystemClock.elapsedRealtime()-start;start=0}else start=SystemClock.elapsedRealtime()
                }
                if(!running && seconds>0){
                    Button(onClick={sendWorkout(seconds){accumulated=0;elapsed=0}},enabled=transfer!="Enviando…",modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp)){Text("Salvar no celular",fontSize=11.sp)}
                    TextButton(onClick={accumulated=0;elapsed=0;transfer=""}){Text("Zerar",fontSize=12.sp)}
                }
                if(transfer.isNotBlank())Text(transfer,fontSize=11.sp,color=muted)
                MetalButton("Voltar"){tab="Início"}
            }
        }
    }
    @Composable private fun MetalButton(label:String,onClick:()->Unit){
        Button(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=40.dp),shape=RoundedCornerShape(22.dp),
            colors=ButtonDefaults.buttonColors(containerColor=dark,contentColor=silver)){Text(label,fontSize=13.sp)}
    }
}
