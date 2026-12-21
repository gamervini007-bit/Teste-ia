package com.alfred.os

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay

private val bright=Color(0xffe6ebf2)
private val muted=Color(0xffa6aeba)
private val amber=Color(0xffe3b9a7)
private val rim=Color(0xff414650)
private val shell=Color(0xff171a20)
private val shape=RoundedCornerShape(24.dp)
@Composable private fun Panel(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().clip(shape).background(shell.copy(alpha=.88f)).border(1.dp,rim,shape).padding(17.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable private fun MainButton(label:String,enabled:Boolean=true,action:()->Unit){
    Button(onClick=action,enabled=enabled,shape=RoundedCornerShape(17.dp),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
        colors=ButtonDefaults.buttonColors(containerColor=bright,contentColor=Color(0xff10131a))){Text(label,fontWeight=FontWeight.SemiBold)}
}
@Composable private fun Meter(value:Float){
    val f by animateFloatAsState(value.coerceIn(0f,1f),label="workout progress")
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0xff3b404a))){
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(amber,CircleShape))
    }
}
@Composable private fun Caption(t:String){Text(t,color=muted,fontSize=12.sp,lineHeight=17.sp)}
@Composable private fun Heading(t:String){Text(t,color=bright,fontSize=20.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.35).sp)}

@Composable private fun Demo(ex:Exercise,showDetails:Boolean=true){
    var playing by remember(ex.id){mutableStateOf(!holdMove(ex.move))}
    var position by remember(ex.id){mutableFloatStateOf(if(holdMove(ex.move))1f else 0f)}
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(Brush.verticalGradient(listOf(Color(0xff242a34),Color(0xff11151b),Color(0xff20252d))))
        .border(1.dp,Color(0xff4b5461),RoundedCornerShape(21.dp)).padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(ex.name,color=bright,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
                Caption(ex.gear.label)
            }
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xff383f49)).clickable{playing=!playing},contentAlignment=Alignment.Center){
                Text(if(playing)"Ⅱ" else "▶",color=bright,fontSize=17.sp)
            }
        }
        CoachFigure(ex,playing,position)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Início",color=muted,fontSize=11.sp)
            Slider(value=position,onValueChange={playing=false;position=it},modifier=Modifier.weight(1f),
                colors=SliderDefaults.colors(thumbColor=bright,activeTrackColor=amber,inactiveTrackColor=Color(0xff424956)))
            Text("Final",color=muted,fontSize=11.sp)
        }
        if(showDetails){
            Text(ex.cue,color=bright,fontSize=14.sp,lineHeight=20.sp)
            if(ex.caution.isNotBlank())Text(ex.caution,color=amber,fontSize=12.sp,lineHeight=17.sp)
        }
        Caption("Demonstração ilustrativa · execute no seu ritmo")
    }
}
@Composable private fun DayPicker(selected:Int,onSelect:(Int)->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        workoutDays.forEachIndexed{i,day->
            val active=i==selected
            Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(if(active)bright else Color(0xff21262e).copy(alpha=.83f))
                .border(1.dp,if(active)bright else rim,RoundedCornerShape(15.dp)).clickable{onSelect(i)}.padding(vertical=12.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(day.short,color=if(active)Color(0xff171b21) else muted,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                Box(Modifier.size(5.dp).background(if(i==todayWorkout())if(active)Color(0xff9d6450) else amber else Color.Transparent,CircleShape))
            }
        }
    }
}
private fun timeLabel(seconds:Int)=String.format(java.util.Locale.ROOT,"%02d:%02d",seconds.coerceAtLeast(0)/60,seconds.coerceAtLeast(0)%60)

@Composable internal fun WorkoutDashboard(store:WorkoutStore,legacy:List<String>,onFinish:(String)->Unit,onManual:(String)->Unit){
    val session=store.session
    Text("Treino",color=bright,fontSize=34.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1.2).sp)
    Caption("Seu plano em casa · força e condicionamento")
    if(session!=null){
        ActiveWorkout(store,session,onFinish)
        return
    }
    val day=workoutDays[store.selectedDay]
    val exercises=remember(store.selectedDay,store.gentle,store.lowImpact){trainingExercises(store.selectedDay,store.gentle,store.lowImpact)}
    var preview by remember(store.selectedDay,store.gentle,store.lowImpact){mutableIntStateOf(0)}
    val ex=exercises[preview.coerceIn(0,exercises.lastIndex)]
    DayPicker(store.selectedDay,store::choose)
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Caption(day.day.uppercase(java.util.Locale("pt","BR")))
                Text(day.theme,color=bright,fontSize=28.sp,lineHeight=32.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.7).sp)
                Text(exercises.size.toString()+" exercícios · "+(if(store.gentle)"volume reduzido" else day.duration+" no plano original"),color=muted,fontSize=12.sp)
            }
            Box(Modifier.size(64.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xffb2a18f),Color(0xff2d3038))))
                .border(1.dp,Color(0xffaa9290),CircleShape),contentAlignment=Alignment.Center){
                Text((store.selectedDay+1).toString().padStart(2,'0'),color=bright,fontSize=25.sp,fontWeight=FontWeight.Light)
            }
        }
        MainButton("Iniciar sessão"){store.start()}
        Caption("Aqueça de 5 a 10 min com caminhada ou pedal leve e movimentos sem peso. Faça uma série de aproximação leve antes do primeiro exercício com carga.")
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Heading("Demonstração");Spacer(Modifier.weight(1f));Caption((preview+1).toString()+" de "+exercises.size)
    }
    Demo(ex)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(onClick={preview--},enabled=preview>0,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("Anterior")}
        OutlinedButton(onClick={preview++},enabled=preview<exercises.lastIndex,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("Próximo")}
    }
    Panel{
        Heading("Exercícios")
        exercises.forEachIndexed{i,e->
            val active=i==preview
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if(active)Color(0xff343a43) else Color.Transparent)
                .clickable{preview=i}.padding(9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
                Text((i+1).toString().padStart(2,'0'),color=if(active)amber else muted,fontSize=14.sp,fontWeight=FontWeight.Medium)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(e.name,color=bright,fontSize=15.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal)
                    Caption(e.sets.toString()+" × "+e.target+" · "+e.gear.label)
                    val last=store.last(e.id)
                    if(last!=null)Caption("Última série: "+last.value+" "+last.unit+if(last.weight.isNotBlank())" · "+last.weight else "")
                }
                Text(if(active)"●" else "›",color=if(active)amber else muted,fontSize=16.sp)
            }
            if(i<exercises.lastIndex)HorizontalDivider(color=rim.copy(alpha=.55f))
        }
    }
    Panel{
        Heading("Personalizar intensidade")
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("Começar leve",color=bright,fontWeight=FontWeight.Medium)
                Caption("Até 2 séries por exercício. Sem ir até a falha.")
            }
            Switch(checked=store.gentle,onCheckedChange=store::updateGentle)
        }
        HorizontalDivider(color=rim)
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("Cardio de baixo impacto",color=bright,fontWeight=FontWeight.Medium)
                Caption("Troca corda por bicicleta em ritmo confortável.")
            }
            Switch(checked=store.lowImpact,onCheckedChange=store::updateLowImpact)
        }
        Caption("O PDF é a referência, não uma obrigação. Descanse ou use a sessão de recuperação quando necessário. Comece com carga leve, deixando repetições em reserva. Se houver dor aguda, irradiada, tontura ou mal-estar, pare e procure orientação profissional. Em caso de sintomas ou lesão, valide o treino com um profissional antes de iniciar.")
    }
    Panel{
        Heading("Histórico")
        var expanded by remember{mutableStateOf<Long?>(null)}
        if(store.history.isEmpty()&&legacy.isEmpty())Caption("Suas sessões registradas aparecerão aqui.")
        store.history.take(10).forEach{w->
            val open=expanded==w.finished
            Row(Modifier.fillMaxWidth().clickable{expanded=if(open)null else w.finished}.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(workoutDays[w.day].theme,color=bright,fontSize=16.sp,fontWeight=FontWeight.Medium)
                    Caption(store.date(w.finished)+" · "+w.logs.size+" séries"+if(w.gentle)" · leve" else "")
                }
                Text(if(open)"−" else "+",color=amber,fontSize=21.sp)
            }
            if(open){
                w.logs.groupBy{it.label}.forEach{(name,logs)->
                    Text(name,color=bright,fontSize=13.sp,fontWeight=FontWeight.Medium)
                    Caption(logs.joinToString("  ·  "){l->l.value.toString()+" "+l.unit+if(l.weight.isNotBlank())" / "+l.weight else ""})
                }
                if(w.skipped>0)Caption(w.skipped.toString()+" exercícios pulados")
            }
            HorizontalDivider(color=rim)
        }
        legacy.takeLast(12).asReversed().forEach{record->
            Text(record,color=bright,fontSize=14.sp)
            HorizontalDivider(color=rim)
        }
        var note by remember{mutableStateOf("")}
        OutlinedTextField(note,{if(it.length<=250)note=it},modifier=Modifier.fillMaxWidth(),label={Text("Registro livre (opcional)")},shape=RoundedCornerShape(15.dp))
        OutlinedButton(onClick={if(note.isNotBlank()){onManual(note.trim());note=""}},enabled=note.isNotBlank(),modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp)){Text("Salvar registro livre")}
    }
}

@Composable private fun ActiveWorkout(store:WorkoutStore,s:GuidedSession,onFinish:(String)->Unit){
    val exercises=remember(s.day,s.gentle,s.lowImpact){trainingExercises(s.day,s.gentle,s.lowImpact)}
    val current=exercises.getOrNull(s.index)
    val completed=s.logs.size
    val total=exercises.sumOf{it.sets}
    var confirmEnd by remember{mutableStateOf(false)}
    Panel{
        Caption(workoutDays[s.day].day+" · "+if(s.gentle)"Sessão leve" else "Plano completo")
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Heading(workoutDays[s.day].theme)
                Caption(completed.toString()+" séries registradas · "+s.skipped+" exercícios pulados")
            }
            Text((100f*s.index/exercises.size).toInt().toString()+"%",color=amber,fontSize=25.sp,fontWeight=FontWeight.SemiBold)
        }
        Meter(s.index.toFloat()/exercises.size)
        if(current!=null)Caption("Exercício "+(s.index+1)+" de "+exercises.size+" · Série "+(s.set+1)+" de "+current.sets)
    }
    if(current==null){
        Panel{
            Heading("Sessão concluída")
            Text("Você registrou "+completed+" de "+total+" séries planejadas. Recupere-se e respeite seu ritmo.",color=bright,fontSize=15.sp)
            MainButton(if(completed>0)"Salvar treino" else "Encerrar"){store.finish()?.let(onFinish)}
        }
        return
    }
    var now by remember(s.restUntil){mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(s.restUntil){while(s.restUntil>System.currentTimeMillis()){now=System.currentTimeMillis();delay(250)};now=System.currentTimeMillis()}
    val rest=((s.restUntil-now+999L)/1000L).coerceAtLeast(0).toInt()
    if(rest>0)Panel{
        Caption("Recuperação entre séries")
        Text(timeLabel(rest),color=bright,fontSize=37.sp,fontWeight=FontWeight.Light)
        Meter((rest.toFloat()/maxOf(1,current.rest)).coerceIn(0f,1f))
        OutlinedButton(onClick=store::endRest,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp)){Text("Encerrar descanso")}
    }
    Demo(current)
    var value by remember(s.index,s.set){mutableStateOf(current.suggested.toString())}
    var weight by remember(s.index,s.set){mutableStateOf(store.last(current.id)?.weight?.substringBefore(" kg")?.takeIf{it.all{c->c.isDigit()||c==','||c=='.'}}?:"")}
    var workEnd by remember(s.index,s.set){mutableLongStateOf(0L)}
    var workRemaining by remember(s.index,s.set){mutableIntStateOf(if(current.measure==Measure.MINUTES)current.suggested*60 else current.suggested)}
    LaunchedEffect(workEnd){
        if(workEnd>0){
            while(SystemClock.elapsedRealtime()<workEnd){workRemaining=((workEnd-SystemClock.elapsedRealtime()+999)/1000).coerceAtLeast(0).toInt();delay(250)}
            workRemaining=0;workEnd=0
        }
    }
    Panel{
        Heading("Registrar série "+(s.set+1))
        Text(current.sets.toString()+" × "+current.target,color=amber,fontSize=22.sp,fontWeight=FontWeight.SemiBold)
        if(current.sides)Caption("Use o valor por lado e repita com o outro lado antes de registrar.")
        if(current.measure!=Measure.REPS){
            Text(timeLabel(workRemaining),color=bright,fontSize=30.sp,fontWeight=FontWeight.Light)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick={
                    if(workEnd>0){workEnd=0}else{
                        if(workRemaining<=0)workRemaining=if(current.measure==Measure.MINUTES)current.suggested*60 else current.suggested
                        workEnd=SystemClock.elapsedRealtime()+workRemaining*1000L
                    }
                },enabled=rest==0,modifier=Modifier.weight(1f),shape=RoundedCornerShape(13.dp)){Text(if(workEnd>0)"Pausar" else "Cronometrar")}
                OutlinedButton(onClick={workEnd=0;workRemaining=if(current.measure==Measure.MINUTES)current.suggested*60 else current.suggested},modifier=Modifier.weight(1f),shape=RoundedCornerShape(13.dp)){Text("Reiniciar")}
            }
        }
        OutlinedTextField(value,{if(it.length<=4&&it.all(Char::isDigit))value=it},modifier=Modifier.fillMaxWidth(),singleLine=true,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),label={Text(current.measure.label+if(current.sides)" por lado" else " realizados")},shape=RoundedCornerShape(15.dp))
        if(current.weighted){
            OutlinedTextField(weight,{if(it.length<=7&&it.all{c->c.isDigit()||c=='.'||c==','})weight=it},modifier=Modifier.fillMaxWidth(),singleLine=true,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),label={Text(if(current.gear==Gear.BAR)"Carga total da barra (kg)" else "Carga por halter (kg)")},shape=RoundedCornerShape(15.dp))
        }
        val number=value.toIntOrNull()
        val kg=weight.replace(',','.').toFloatOrNull()
        val validWeight=weight.isBlank()||(kg!=null&&kg.isFinite()&&kg>=0)
        MainButton("Concluir série",rest==0&&number!=null&&number in 1..9999&&validWeight){
            val actual=number?:return@MainButton
            val label=if(current.weighted&&kg!=null)weight+" kg"+if(current.gear==Gear.BAR)" total" else " por halter" else ""
            workEnd=0;store.record(actual,label)
        }
        TextButton(onClick={workEnd=0;store.skip()},modifier=Modifier.fillMaxWidth()){Text("Pular exercício")}
        Caption("Pare antes de perder a técnica. Você pode reduzir o volume ou encerrar a sessão a qualquer momento.")
    }
    OutlinedButton(onClick={confirmEnd=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Text("Encerrar sessão")}
    if(confirmEnd)AlertDialog(onDismissRequest={confirmEnd=false},title={Text("Encerrar treinamento?")},
        text={Text(if(completed>0)"Salve as séries que realizou ou descarte a sessão." else "Nenhuma série foi concluída.")},
        confirmButton={TextButton(onClick={confirmEnd=false;if(completed>0){store.finish()?.let(onFinish)}else store.discard()}){Text(if(completed>0)"Salvar parcial" else "Encerrar")}},
        dismissButton={Row{TextButton(onClick={confirmEnd=false}){Text("Continuar")};TextButton(onClick={confirmEnd=false;store.discard()}){Text("Descartar")}}})
}
