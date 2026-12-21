package com.alfred.os

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.time.LocalDate
import java.text.DateFormat
import java.util.Date

internal enum class AiProvider(val title:String,val maker:String,val defaultModel:String,val account:String,val usage:String,val keys:String,val apiUsage:String){
    GPT("ChatGPT","OpenAI","gpt-6.1-terra","https://chatgpt.com/","https://chatgpt.com/","https://platform.openai.com/api-keys","https://platform.openai.com/usage"),
    GEMINI("Gemini","Google","gemini-3.8-flash","https://gemini.google.com/","https://gemini.google.com/","https://aistudio.google.com/apikey","https://aistudio.google.com/rate-limit?timeRange=last-28-days"),
    CLAUDE("Claude","Anthropic","claude-haiku-5-5","https://claude.ai/","https://claude.ai/settings/usage","https://platform.claude.com/settings/keys","https://platform.claude.com/settings/usage")
}

internal data class AiTurn(val user:String,val answer:String)
internal data class AiReply(val text:String,val tokens:Long,val remaining:String,val limit:String,val reset:String,val error:String="")
internal data class AiUsage(val attempts:Int,val tokens:Long,val cap:Int,val remaining:String,val limit:String,val reset:String,val sampled:Long,val model:String)

internal class AiController(context:Context){
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("alfred_ai",Context.MODE_PRIVATE)
    private val main=Handler(Looper.getMainLooper())
    var selected by mutableStateOf(runCatching{AiProvider.valueOf(prefs.getString("provider","GPT")!!)}.getOrDefault(AiProvider.GPT))
        private set
    var busy by mutableStateOf<AiProvider?>(null)
        private set
    var revision by mutableIntStateOf(0)
        private set
    val history=mutableStateMapOf<AiProvider,List<AiTurn>>()
    val errors=mutableStateMapOf<AiProvider,String>()
    private fun id(p:AiProvider,s:String)=p.name+"_"+s
    fun select(p:AiProvider){selected=p;prefs.edit().putString("provider",p.name).apply()}
    fun model(p:AiProvider)=prefs.getString(id(p,"model"),p.defaultModel)?:p.defaultModel
    fun configured(p:AiProvider)=prefs.contains(id(p,"key"))
    private fun today()=LocalDate.now().toString()
    private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        return (ks.getKey("alfred-ai-credentials",null) as? SecretKey)?:KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder("alfred-ai-credentials",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun encrypt(value:String):String{
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE,key())
        return Base64.encodeToString(c.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
    }
    private fun credential(p:AiProvider):String{
        val raw=prefs.getString(id(p,"key"),null)?:return ""
        val parts=raw.split(":")
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)))
        return String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),Charsets.UTF_8)
    }
    fun configure(p:AiProvider,newKey:String,model:String,cap:Int):String?{
        if(busy!=null)return "Aguarde a resposta em andamento."
        val m=model.trim()
        val k=newKey.trim()
        if(!m.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,119}")))return "Informe um ID de modelo válido."
        if(cap !in 1..1000)return "O limite deve estar entre 1 e 1000 solicitações por dia."
        if(k.isEmpty()&&!configured(p))return "Informe sua chave de API."
        if(k.isNotEmpty()&&(k.length !in 10..4096||k.any{it.isWhitespace()||Character.isISOControl(it)}))return "A chave parece inválida."
        return try{
            val e=prefs.edit().putString(id(p,"model"),m).putInt(id(p,"cap"),cap)
            if(k.isNotEmpty())e.putString(id(p,"key"),encrypt(k))
            if(k.isNotEmpty()||m!=this.model(p)){
                e.remove(id(p,"sampled")).remove(id(p,"remaining")).remove(id(p,"limit")).remove(id(p,"reset")).remove(id(p,"sample_model"))
                history.remove(p);errors.remove(p)
            }
            if(!e.commit())return "Não foi possível salvar a configuração."
            revision++;null
        }catch(_:Exception){"Não foi possível proteger a chave no dispositivo."}
    }
    fun disconnect(p:AiProvider){
        if(busy!=null)return
        prefs.edit().remove(id(p,"key")).remove(id(p,"sampled")).remove(id(p,"remaining")).remove(id(p,"limit")).remove(id(p,"reset")).remove(id(p,"sample_model")).apply()
        history.remove(p);errors.remove(p);revision++
    }
    fun usage(p:AiProvider):AiUsage{
        val same=prefs.getString(id(p,"day"),"")==today()
        return AiUsage(if(same)prefs.getInt(id(p,"attempts"),0) else 0,
            if(same)prefs.getLong(id(p,"tokens"),0) else 0,prefs.getInt(id(p,"cap"),20),
            prefs.getString(id(p,"remaining"),"")?:"",
            prefs.getString(id(p,"limit"),"")?:"",
            prefs.getString(id(p,"reset"),"")?:"",
            prefs.getLong(id(p,"sampled"),0),
            prefs.getString(id(p,"sample_model"),"")?:"")
    }
    fun manualRemaining(p:AiProvider)=prefs.getInt(id(p,"manual"),-1)
    fun manualTime(p:AiProvider)=prefs.getLong(id(p,"manual_time"),0)
    fun setManual(p:AiProvider,n:Int?){
        val e=prefs.edit()
        if(n==null)e.remove(id(p,"manual")).remove(id(p,"manual_time"))
        else e.putInt(id(p,"manual"),n.coerceIn(0,100)).putLong(id(p,"manual_time"),System.currentTimeMillis())
        e.apply();revision++
    }
    fun dateLabel(time:Long)=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(time))
    fun open(url:String){
        try{app.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
        catch(_:Exception){errors[selected]="Não foi possível abrir o navegador."}
    }
    fun clear(p:AiProvider){if(busy==null){history.remove(p);errors.remove(p)}}
    fun send(p:AiProvider,input:String):Boolean{
        val text=input.trim()
        if(text.isEmpty()||busy!=null)return false
        if(text.length>4000){errors[p]="A mensagem deve ter até 4.000 caracteres.";return false}
        val current=usage(p)
        if(current.attempts>=current.cap){errors[p]="Limite diário local atingido. Nenhuma solicitação foi enviada.";return false}
        val secret=try{credential(p)}catch(_:Exception){errors[p]="Não foi possível acessar a chave. Configure-a novamente.";return false}
        if(secret.isEmpty()){errors[p]="Configure sua chave de API primeiro.";return false}
        val day=today()
        if(!prefs.edit().putString(id(p,"day"),day).putInt(id(p,"attempts"),current.attempts+1).putLong(id(p,"tokens"),current.tokens).commit()){
            errors[p]="Não foi possível registrar o consumo. Nada foi enviado.";return false
        }
        val m=model(p)
        val previous=history[p].orEmpty().takeLast(6)
        busy=p;errors.remove(p);revision++
        Thread{
            val r=try{request(p,m,secret,previous,text)}catch(_:Exception){
                AiReply("",0,"","","","Falha de conexão. Verifique a internet; o serviço pode ter processado a solicitação.")
            }
            main.post{
                val editor=prefs.edit()
                if(prefs.getString(id(p,"day"),"")==day)editor.putLong(id(p,"tokens"),prefs.getLong(id(p,"tokens"),0)+r.tokens)
                editor.putString(id(p,"remaining"),r.remaining).putString(id(p,"limit"),r.limit).putString(id(p,"reset"),r.reset).putString(id(p,"sample_model"),m)
                    .putLong(id(p,"sampled"),System.currentTimeMillis()).apply()
                if(r.error.isNotEmpty())errors[p]=r.error
                else history[p]=(previous+AiTurn(text,r.text)).takeLast(7)
                busy=null;revision++
            }
        }.start()
        return true
    }

    private fun partsText(arr:JSONArray?,field:String="text"):String{
        if(arr==null)return ""
        return (0 until arr.length()).mapNotNull{i->
            val part=arr.optJSONObject(i)?:return@mapNotNull null
            if(part.optBoolean("thought",false))null else part.optString(field,"").takeIf{it.isNotBlank()}
        }.joinToString("\n")
    }
    private fun request(p:AiProvider,m:String,secret:String,previous:List<AiTurn>,input:String):AiReply{
        val endpoint=when(p){
            AiProvider.GPT->"https://api.openai.com/v1/responses"
            AiProvider.GEMINI->"https://generativelanguage.googleapis.com/v1beta/models/"+m+":generateContent"
            AiProvider.CLAUDE->"https://api.anthropic.com/v1/messages"
        }
        val system="Você é ALFRED, um assistente pessoal prestativo. Responda em português do Brasil quando apropriado. Seja claro e preciso; não alegue acesso aos dados do aparelho."
        val messages=JSONArray()
        fun append(role:String,value:String){
            if(p==AiProvider.GEMINI)messages.put(JSONObject().put("role",if(role=="assistant")"model" else "user").put("parts",JSONArray().put(JSONObject().put("text",value))))
            else messages.put(JSONObject().put("role",role).put("content",value))
        }
        previous.forEach{append("user",it.user);append("assistant",it.answer.take(6000))}
        append("user",input)
        val payload=when(p){
            AiProvider.GPT->JSONObject().put("model",m).put("instructions",system).put("input",messages).put("max_output_tokens",2048).put("store",false)
            AiProvider.GEMINI->JSONObject().put("contents",messages).put("systemInstruction",JSONObject().put("parts",JSONArray().put(JSONObject().put("text",system)))).put("generationConfig",JSONObject().put("maxOutputTokens",2048))
            AiProvider.CLAUDE->JSONObject().put("model",m).put("system",system).put("messages",messages).put("max_tokens",2048)
        }
        val conn=URL(endpoint).openConnection() as HttpsURLConnection
        try{
            conn.requestMethod="POST";conn.connectTimeout=15000;conn.readTimeout=90000;conn.doOutput=true;conn.instanceFollowRedirects=false
            conn.setRequestProperty("Content-Type","application/json")
            when(p){
                AiProvider.GPT->conn.setRequestProperty("Authorization","Bearer "+secret)
                AiProvider.GEMINI->conn.setRequestProperty("x-goog-api-key",secret)
                AiProvider.CLAUDE->{conn.setRequestProperty("x-api-key",secret);conn.setRequestProperty("anthropic-version","2023-06-01")}
            }
            conn.outputStream.use{it.write(payload.toString().toByteArray(Charsets.UTF_8))}
            val code=conn.responseCode
            val prefix=when(p){AiProvider.GPT->"x-ratelimit-";AiProvider.CLAUDE->"anthropic-ratelimit-";else->""}
            fun header(name:String)=if(prefix.isEmpty())"" else conn.getHeaderField(prefix+name)?.take(100).orEmpty()
            val remaining=header(if(p==AiProvider.GPT)"remaining-requests" else "requests-remaining")
            val limit=header(if(p==AiProvider.GPT)"limit-requests" else "requests-limit")
            val reset=header(if(p==AiProvider.GPT)"reset-requests" else "requests-reset")
            if(code !in 200..299){
                val reason=when(code){
                    400->"Solicitação recusada. Confira o ID do modelo, a chave e o faturamento no painel oficial."
                    401,403->"Acesso recusado. Confira a chave e as permissões do serviço."
                    404->"Modelo ou rota indisponível. Confira o ID do modelo no painel oficial."
                    429->"O serviço atingiu um limite de velocidade, cota ou créditos. Consulte o painel oficial."
                    in 500..599->"Serviço temporariamente indisponível. Tente novamente mais tarde."
                    else->"O serviço recusou a solicitação (HTTP "+code+")."
                }
                return AiReply("",0,remaining,limit,reset,reason)
            }
            val j=JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText()})
            var tokens=0L
            val answer=when(p){
                AiProvider.GPT->{
                    tokens=j.optJSONObject("usage")?.optLong("total_tokens",0)?:0
                    val output=j.optJSONArray("output")?:JSONArray()
                    (0 until output.length()).mapNotNull{i->
                        val item=output.optJSONObject(i)
                        if(item?.optString("type")=="message")partsText(item?.optJSONArray("content")).takeIf{it.isNotBlank()} else null
                    }.joinToString("\n")
                }
                AiProvider.GEMINI->{
                    tokens=j.optJSONObject("usageMetadata")?.optLong("totalTokenCount",0)?:0
                    partsText(j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts"))
                }
                AiProvider.CLAUDE->{
                    val u=j.optJSONObject("usage")
                    tokens=(u?.optLong("input_tokens",0)?:0)+(u?.optLong("output_tokens",0)?:0)+(u?.optLong("cache_creation_input_tokens",0)?:0)+(u?.optLong("cache_read_input_tokens",0)?:0)
                    partsText(j.optJSONArray("content"))
                }
            }
            return AiReply(answer,tokens.coerceAtLeast(0),remaining,limit,reset,if(answer.isBlank())"O serviço não retornou texto. Confira o modelo ou tente uma mensagem mais curta." else "")
        }finally{conn.disconnect()}
    }
}
