package com.alfred.os

import android.content.Context
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class SetLog(val id:String,val label:String,val set:Int,val value:Int,val unit:String,val weight:String)
internal data class GuidedSession(
    val day:Int,val gentle:Boolean,val lowImpact:Boolean,val index:Int=0,val set:Int=0,
    val started:Long=System.currentTimeMillis(),val restUntil:Long=0,val logs:List<SetLog> = emptyList(),val skipped:Int=0
)
internal data class CompletedWorkout(val day:Int,val finished:Long,val gentle:Boolean,val logs:List<SetLog>,val skipped:Int)
internal class WorkoutStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("alfred_guided_workout",Context.MODE_PRIVATE)
    var selectedDay by mutableIntStateOf(todayWorkout())
        private set
    var gentle by mutableStateOf(prefs.getBoolean("gentle",true))
        private set
    var lowImpact by mutableStateOf(prefs.getBoolean("low_impact",true))
        private set
    var session by mutableStateOf(readSession())
        private set
    var history by mutableStateOf(readHistory())
        private set
    fun choose(day:Int){selectedDay=day.coerceIn(0,6)}
    fun updateGentle(value:Boolean){gentle=value;prefs.edit().putBoolean("gentle",value).apply()}
    fun updateLowImpact(value:Boolean){lowImpact=value;prefs.edit().putBoolean("low_impact",value).apply()}
    fun start(){
        if(session!=null)return
        val s=GuidedSession(selectedDay,gentle,lowImpact);persist(s)
    }
    private fun logsJson(logs:List<SetLog>)=JSONArray().apply{
        logs.forEach{l->put(JSONObject().put("id",l.id).put("label",l.label).put("set",l.set).put("value",l.value).put("unit",l.unit).put("weight",l.weight))}
    }
    private fun parseLogs(arr:JSONArray)= (0 until arr.length()).mapNotNull{i->
        val o=arr.optJSONObject(i)?:return@mapNotNull null
        SetLog(o.optString("id"),o.optString("label"),o.optInt("set"),o.optInt("value"),o.optString("unit"),o.optString("weight"))
    }
    private fun sessionJson(s:GuidedSession)=JSONObject().put("day",s.day).put("gentle",s.gentle).put("lowImpact",s.lowImpact)
        .put("index",s.index).put("set",s.set).put("started",s.started).put("restUntil",s.restUntil).put("logs",logsJson(s.logs)).put("skipped",s.skipped)
    private fun readSession():GuidedSession?=runCatching{
        val raw=prefs.getString("active",null)?:return null
        val j=JSONObject(raw);val day=j.getInt("day");val g=j.getBoolean("gentle");val l=j.getBoolean("lowImpact")
        val index=j.getInt("index");val set=j.getInt("set")
        if(day !in 0..6||index !in 0..trainingExercises(day,g,l).size||set<0)return null
        GuidedSession(day,g,l,index,set,j.getLong("started"),j.optLong("restUntil"),parseLogs(j.getJSONArray("logs")),j.optInt("skipped"))
    }.getOrNull()
    private fun readHistory():List<CompletedWorkout> = runCatching{
        val a=JSONArray(prefs.getString("history","[]"))
        (0 until a.length()).mapNotNull{i->
            val o=a.optJSONObject(i)?:return@mapNotNull null
            val day=o.optInt("day",-1)
            if(day !in 0..6)return@mapNotNull null
            CompletedWorkout(day,o.optLong("finished"),o.optBoolean("gentle"),parseLogs(o.optJSONArray("logs")?:JSONArray()),o.optInt("skipped"))
        }
    }.getOrElse{emptyList()}
    private fun persist(s:GuidedSession?){
        val e=prefs.edit()
        if(s==null)e.remove("active")else e.putString("active",sessionJson(s).toString())
        if(e.commit())session=s
    }
    fun record(value:Int,weight:String){
        val s=session?:return
        if(s.restUntil>System.currentTimeMillis()||value !in 1..9999)return
        val exercises=trainingExercises(s.day,s.gentle,s.lowImpact)
        val e=exercises.getOrNull(s.index)?:return
        val unit=when(e.measure){Measure.REPS->"reps";Measure.SECONDS->"s";Measure.MINUTES->"min"}+if(e.sides)" por lado" else ""
        val log=SetLog(e.id,e.name,s.set+1,value,unit,weight)
        val nextSet=s.set+1
        val nextIndex=if(nextSet>=e.sets)s.index+1 else s.index
        val rest=if(nextIndex>=exercises.size)0L else System.currentTimeMillis()+e.rest*1000L
        persist(s.copy(index=nextIndex,set=if(nextSet>=e.sets)0 else nextSet,logs=s.logs+log,restUntil=rest))
    }
    fun skip(){
        val s=session?:return;val size=trainingExercises(s.day,s.gentle,s.lowImpact).size
        if(s.index<size)persist(s.copy(index=s.index+1,set=0,skipped=s.skipped+1,restUntil=0))
    }
    fun endRest(){session?.let{persist(it.copy(restUntil=0))}}
    fun discard(){persist(null)}
    fun finish():String?{
        val s=session?:return null
        if(s.logs.isEmpty()){discard();return null}
        val result=CompletedWorkout(s.day,System.currentTimeMillis(),s.gentle,s.logs,s.skipped)
        val updated=(listOf(result)+history).take(60)
        val arr=JSONArray().apply{updated.forEach{w->put(JSONObject().put("day",w.day).put("finished",w.finished).put("gentle",w.gentle).put("logs",logsJson(w.logs)).put("skipped",w.skipped))}}
        if(!prefs.edit().putString("history",arr.toString()).remove("active").commit())return null
        history=updated;session=null
        return "Treino guiado · "+workoutDays[s.day].theme+" · "+s.logs.size+" séries registradas"
    }
    fun last(id:String):SetLog?=history.asSequence().flatMap{it.logs.asReversed().asSequence()}.firstOrNull{it.id==id}
    fun date(time:Long)=SimpleDateFormat("dd/MM · HH:mm",Locale("pt","BR")).format(Date(time))
}
