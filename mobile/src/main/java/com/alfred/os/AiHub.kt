package com.alfred.os

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay

private val aiInk=Color(0xff08090b)
private val aiSilver=Color(0xffe5e8ee)
private val aiMuted=Color(0xffa0a5af)
private val aiRim=Color(0xff343840)
private val aiPanel=Color(0xff17191d)
private val aiShape=RoundedCornerShape(23.dp)

private fun accent(p:AiProvider)=when(p){
    AiProvider.GPT->Color(0xffa6e3c0)
    AiProvider.GEMINI->Color(0xffa6c6ff)
    AiProvider.CLAUDE->Color(0xffedbb9d)
}

@Composable private fun AiPanel(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().clip(aiShape).background(aiPanel).border(1.dp,aiRim,aiShape).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable private fun Primary(label:String,enabled:Boolean=true,action:()->Unit){
    Button(onClick=action,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
        shape=RoundedCornerShape(16.dp),colors=ButtonDefaults.buttonColors(containerColor=aiSilver,contentColor=aiInk)){
        Text(label,fontWeight=FontWeight.SemiBold)
    }
}
@Composable private fun AiMeter(fraction:Float,color:Color){
    val animated by animateFloatAsState(fraction.coerceIn(0f,1f),label="aiMeter")
    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(aiRim)){
        Box(Modifier.fillMaxWidth(animated).fillMaxHeight().clip(CircleShape).background(color))
    }
}

@Composable internal fun AiHub(controller:AiController){
    val p=controller.selected
    val revision=controller.revision
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit){while(true){delay(30000);clock=System.currentTimeMillis()}}
    // Keep the user's choice, chats and counters across navigation; drafts stay local to this page.
    val u=remember(p,revision,clock){controller.usage(p)}
    val manual=remember(p,revision){controller.manualRemaining(p)}
    val manualTime=remember(p,revision){controller.manualTime(p)}
    val configured=remember(p,revision){controller.configured(p)}
    val model=remember(p,revision){controller.model(p)}
    var apiMode by remember { mutableStateOf(false) }
    var configDialog by remember { mutableStateOf(false) }
    var manualDialog by remember { mutableStateOf(false) }
    var disconnectDialog by remember { mutableStateOf(false) }
    var input by remember(p) { mutableStateOf("") }
    val focus=LocalFocusManager.current
    val isBusy=controller.busy!=null
    Text("Inteligência",color=aiSilver,fontSize=32.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp)
    Text("Escolha quem vai ajudar você.",color=aiMuted,fontSize=14.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        AiProvider.entries.forEach{provider->
            val active=p==provider
            val providerUsage=remember(provider,revision,clock){controller.usage(provider)}
            val balance=remember(provider,revision){controller.manualRemaining(provider)}
            val border by animateColorAsState(if(active)accent(provider) else aiRim,label="provider")
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(if(active)Color(0xff323944) else Color(0xff24272d),aiPanel)))
                .border(1.dp,border,RoundedCornerShape(20.dp)).clickable{controller.select(provider)}
                .padding(vertical=14.dp,horizontal=5.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                Box(Modifier.size(32.dp).clip(CircleShape).background(accent(provider).copy(alpha=.16f)),contentAlignment=Alignment.Center){
                    Text(when(provider){AiProvider.GPT->"G";AiProvider.GEMINI->"✦";AiProvider.CLAUDE->"C"},fontSize=21.sp,fontWeight=FontWeight.Bold,color=accent(provider))
                }
                Text(provider.title,color=aiSilver,fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
                Text(if(apiMode)(providerUsage.cap-providerUsage.attempts).coerceAtLeast(0).toString()+" local" else if(balance>=0)balance.toString()+"% manual" else "Não informado",color=aiMuted,fontSize=10.sp,maxLines=1)
                Box(Modifier.size(6.dp).background(if(active)accent(provider) else aiRim,CircleShape))
            }
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(aiPanel).border(1.dp,aiRim,RoundedCornerShape(17.dp)).padding(4.dp),
        horizontalArrangement=Arrangement.spacedBy(4.dp)){
        listOf(false to "Minhas contas",true to "Chat via API").forEach{(mode,label)->
            val active=apiMode==mode
            Box(Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if(active)Color(0xff414650) else Color.Transparent)
                .clickable{apiMode=mode}.padding(vertical=12.dp),contentAlignment=Alignment.Center){
                Text(label,color=if(active)aiSilver else aiMuted,fontSize=13.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
    if(!apiMode){
        AiPanel{
            Text(p.title+" · "+p.maker,color=aiSilver,fontWeight=FontWeight.SemiBold,fontSize=20.sp)
            Text("Uso da assinatura",color=aiMuted,fontSize=13.sp)
            Text(if(manual>=0)manual.toString()+"% restante" else "Não informado",color=aiSilver,fontSize=28.sp,fontWeight=FontWeight.SemiBold)
            if(manual>=0){
                AiMeter(manual/100f,accent(p))
                Text("Estimativa manual · "+controller.dateLabel(manualTime),color=aiMuted,fontSize=12.sp)
            }else Text("Os limites da conta não são consultados pelo ALFRED.",color=aiMuted,fontSize=13.sp)
            OutlinedButton(onClick={manualDialog=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp)){
                Text("Registrar saldo manualmente")
            }
            Primary("Abrir "+p.title){controller.open(p.account)}
            if(p==AiProvider.CLAUDE)TextButton(onClick={controller.open(p.usage)},modifier=Modifier.fillMaxWidth()){Text("Ver uso na conta oficial")}
            Text("Use a assinatura existente no serviço oficial. Não é necessário fornecer sua senha ao ALFRED.",fontSize=12.sp,color=aiMuted)
        }
    }else{
        AiPanel{
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(p.title+" API",color=aiSilver,fontWeight=FontWeight.SemiBold,fontSize=21.sp)
                    Text(model,color=aiMuted,fontSize=12.sp)
                }
                Box(Modifier.size(8.dp).background(if(configured)accent(p) else aiMuted,CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(if(configured)"Chave salva" else "Não conectado",color=aiMuted,fontSize=11.sp)
            }
            Text("Uso de hoje no ALFRED",color=aiMuted,fontSize=13.sp)
            Text((u.cap-u.attempts).coerceAtLeast(0).toString()+" restantes",fontSize=30.sp,fontWeight=FontWeight.SemiBold,color=aiSilver)
            AiMeter((u.cap-u.attempts).coerceAtLeast(0).toFloat()/u.cap.coerceAtLeast(1),accent(p))
            Text(u.attempts.toString()+" / "+u.cap+" tentativas · "+u.tokens+" tokens informados pelo serviço",color=aiMuted,fontSize=12.sp)
            Text("Limite diário local, não representa créditos ou saldo da assinatura.",color=aiMuted,fontSize=12.sp)
            HorizontalDivider(color=aiRim)
            Text("Cota oficial da API",color=aiSilver,fontWeight=FontWeight.Medium,fontSize=15.sp)
            if(u.sampled>0&&u.model==model&&u.remaining.isNotBlank()){
                Text(u.remaining+(if(u.limit.isNotBlank())" / "+u.limit else "")+" requisições na janela",color=accent(p),fontSize=17.sp,fontWeight=FontWeight.Medium)
                if(u.reset.isNotBlank())Text("Reset informado: "+u.reset,color=aiMuted,fontSize=12.sp)
                Text("Última resposta: "+controller.dateLabel(u.sampled)+" · Não é saldo em tempo real.",color=aiMuted,fontSize=12.sp)
            }else Text("Sem cota automática disponível. Consulte o painel do provedor.",color=aiMuted,fontSize=13.sp)
            OutlinedButton(onClick={controller.open(p.apiUsage)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp)){Text("Painel oficial de consumo")}
            Primary(if(configured)"Configurar modelo e limite" else "Conectar API",!isBusy){configDialog=true}
            if(configured)TextButton(onClick={disconnectDialog=true},enabled=!isBusy,modifier=Modifier.fillMaxWidth()){Text("Remover chave")}
            Text("Chamadas de API podem gerar cobrança separada da assinatura. Somente mensagens digitadas e o histórico desta conversa são enviados; o cofre e a agenda não são incluídos.",color=aiMuted,fontSize=12.sp)
        }
        AiPanel{
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Conversa",color=aiSilver,fontSize=20.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                if(controller.history[p].orEmpty().isNotEmpty())TextButton(onClick={controller.clear(p)},enabled=!isBusy){Text("Limpar")}
            }
            if(controller.history[p].orEmpty().isEmpty())Text("Envie uma mensagem para "+p.title+".",color=aiMuted,fontSize=14.sp)
            controller.history[p].orEmpty().forEach{turn->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xff262a30)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text("Você",color=aiMuted,fontSize=12.sp,fontWeight=FontWeight.Medium)
                    SelectionContainer{Text(turn.user,color=aiSilver,fontSize=14.sp)}
                }
                Text(p.title,color=accent(p),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                SelectionContainer{Text(turn.answer,color=aiSilver,fontSize=15.sp,lineHeight=21.sp)}
                HorizontalDivider(color=aiRim)
            }
            if(controller.busy==p)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp,color=accent(p))
                Text("Aguardando resposta…",color=aiMuted,fontSize=13.sp)
            }
            if(controller.busy!=null&&controller.busy!=p)Text("Outra IA está respondendo.",color=aiMuted,fontSize=13.sp)
            OutlinedTextField(value=input,onValueChange={if(it.length<=4000)input=it},modifier=Modifier.fillMaxWidth(),minLines=2,maxLines=5,
                enabled=configured&&!isBusy,label={Text("Mensagem para "+p.title)},shape=RoundedCornerShape(17.dp))
            Primary("Enviar para "+p.title,configured&&!isBusy&&input.isNotBlank()&&u.attempts<u.cap){
                if(controller.send(p,input)){input="";focus.clearFocus()}
            }
            Text(if(!configured)"Conecte uma chave para conversar dentro do ALFRED." else "Histórico temporário e separado por IA; não é salvo no aparelho.",color=aiMuted,fontSize=12.sp)
        }
    }
    controller.errors[p]?.let{Text(it,color=Color(0xffefb4ae),fontSize=13.sp)}
    if(configDialog){
        var secret by remember(p){mutableStateOf("")}
        var chosenModel by remember(p){mutableStateOf(model)}
        var cap by remember(p){mutableStateOf(u.cap.toString())}
        var error by remember{mutableStateOf("")}
        AlertDialog(onDismissRequest={configDialog=false},
            title={Text("Conectar "+p.title)},
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text("Use uma chave pessoal de API. Ela será criptografada no aparelho. Cada solicitação pode gerar custos.")
                    TextButton(onClick={controller.open(p.keys)}){Text("Obter chave no site oficial")}
                    OutlinedTextField(secret,{secret=it},label={Text(if(configured)"Nova chave (opcional)" else "Chave de API")},singleLine=true,
                        visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(chosenModel,{chosenModel=it},label={Text("ID do modelo")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    TextButton(onClick={chosenModel=p.defaultModel}){Text("Usar modelo sugerido")}
                    OutlinedTextField(cap,{if(it.length<=4&&it.all(Char::isDigit))cap=it},label={Text("Tentativas por dia no ALFRED")},singleLine=true,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
                    Text("O limite local não bloqueia cobranças fora do ALFRED. Use também os controles de gasto do provedor.",fontSize=12.sp,color=aiMuted)
                    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error,fontSize=12.sp)
                }
            },
            confirmButton={TextButton(onClick={
                val value=cap.toIntOrNull()
                val result=if(value==null)"Informe um limite válido." else controller.configure(p,secret,chosenModel,value)
                if(result==null){secret="";configDialog=false}else error=result
            }){Text("Salvar")}},
            dismissButton={TextButton(onClick={secret="";configDialog=false}){Text("Cancelar")}})
    }
    if(manualDialog){
        var value by remember(p){mutableStateOf(if(manual>=0)manual.toString() else "")}
        val valid=value.toIntOrNull()?.let{it in 0..100}==true
        AlertDialog(onDismissRequest={manualDialog=false},title={Text("Saldo da assinatura")},
            text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                Text("Informe a porcentagem restante exibida na sua conta. O registro é manual e não se atualiza sozinho.")
                OutlinedTextField(value,{if(it.length<=3&&it.all(Char::isDigit))value=it},label={Text("Restante (%)")},singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
                if(manual>=0)TextButton(onClick={controller.setManual(p,null);manualDialog=false}){Text("Apagar registro")}
            }},
            confirmButton={TextButton(onClick={controller.setManual(p,value.toInt());manualDialog=false},enabled=valid){Text("Salvar")}},
            dismissButton={TextButton(onClick={manualDialog=false}){Text("Cancelar")}})
    }
    if(disconnectDialog){
        AlertDialog(onDismissRequest={disconnectDialog=false},title={Text("Remover chave?")},
            text={Text("Isso remove a credencial e a conversa do ALFRED, mas não revoga a chave no provedor.")},
            confirmButton={TextButton(onClick={controller.disconnect(p);disconnectDialog=false}){Text("Remover")}},
            dismissButton={TextButton(onClick={disconnectDialog=false}){Text("Cancelar")}})
    }
}
