package com.alfred.os

import java.time.DayOfWeek
import java.time.LocalDate

internal enum class Move {
    FLOOR_PRESS, SHOULDER_PRESS, PUSH_UP, LATERAL_RAISE, SKULL_CRUSHER, ROPE,
    GOBLET, LUNGE, HINGE, CALF_RAISE, PLANK, ROW, ONE_ROW, PULLOVER,
    CURL, HAMMER, CRUNCH, LEG_RAISE, SIDE_PLANK, BICYCLE_CRUNCH, SUPERMAN,
    ARNOLD, ALTERNATE_CURL, KICKBACK, DEADLIFT, BRIDGE, SUMO, SINGLE_HINGE,
    WALK, BIKE, HAMSTRING, QUAD, FIGURE_FOUR, PEC_WALL, SHOULDER_STRETCH, CHILD, CALF_WALL
}
internal enum class Gear(val label:String){ DUMBBELLS("Halteres"), BAR("Barra"), BODY("Peso corporal"), MAT("Colchonete"), ROPE("Corda"), BIKE("Bicicleta"), SUPPORT("Apoio firme") }
internal enum class Measure(val label:String){ REPS("Repetições"), SECONDS("Segundos"), MINUTES("Minutos") }
internal data class Exercise(
    val id:String,val name:String,val move:Move,val gear:Gear,val sets:Int,val target:String,
    val suggested:Int,val rest:Int,val measure:Measure=Measure.REPS,val sides:Boolean=false,
    val weighted:Boolean=false,val cue:String,val caution:String=""
){
    fun withGentle():Exercise = if(measure==Measure.MINUTES) this
        else copy(sets=minOf(sets,2),target=when(move){
            Move.ROPE->"20 s leves"
            Move.PLANK,Move.SIDE_PLANK->"15–25 s"+if(sides)" por lado" else ""
            Move.PUSH_UP->"5–8 reps controladas"
            else->target
        },suggested=when(move){Move.ROPE->20;Move.PLANK,Move.SIDE_PLANK->20;Move.PUSH_UP->5;else->suggested})
}
internal data class WorkoutDay(val day:String,val short:String,val theme:String,val duration:String,val exercises:List<Exercise>)

private fun ex(id:String,name:String,move:Move,gear:Gear,sets:Int,target:String,reps:Int,rest:Int,
    cue:String,weighted:Boolean=false,sides:Boolean=false,measure:Measure=Measure.REPS,caution:String="")=
    Exercise(id,name,move,gear,sets,target,reps,rest,measure,sides,weighted,cue,caution)

private val rope=ex("rope","Corda",Move.ROPE,Gear.ROPE,5,"30 s / 30 s",30,30,
    "Saltos baixos e leves; mantenha cotovelos próximos ao corpo e gire pelos punhos.",measure=Measure.SECONDS,
    caution="Opcional. Prefira caminhada ou bicicleta se houver desconforto ou se ainda não estiver adaptado ao impacto.")
private val plank=ex("plank","Prancha",Move.PLANK,Gear.MAT,3,"30–60 s",30,45,
    "Antebraços apoiados, cotovelos sob os ombros. Mantenha tronco alinhado e respire.",measure=Measure.SECONDS,
    caution="Pode apoiar os joelhos. Termine antes de perder o alinhamento.")
private val walk=ex("walk","Caminhada leve",Move.WALK,Gear.BODY,1,"15–20 min",15,0,
    "Caminhe num ritmo confortável, em que consiga conversar normalmente.",measure=Measure.MINUTES)
private val bike=ex("bike","Bicicleta ergométrica",Move.BIKE,Gear.BIKE,1,"10–15 min",10,0,
    "Resistência baixa, postura confortável e ritmo que permita conversar. Ajuste o selim sem travar os joelhos.",measure=Measure.MINUTES)
private val press=ex("floor_press","Supino no chão com halteres",Move.FLOOR_PRESS,Gear.DUMBBELLS,4,"8–12",8,100,
    "Deite com joelhos dobrados, antebraços verticais e cotovelos a cerca de 45° do tronco. Toque de leve no chão e empurre.",true,
    caution="Use halteres que consiga posicionar e retirar com segurança, sobretudo ao treinar sozinho.")
private val row=ex("row_bar","Remada curvada com barra",Move.ROW,Gear.BAR,4,"8–12",8,100,
    "Incline pelo quadril com joelhos flexionados e coluna neutra. Puxe em direção à cintura; retorne devagar.",true)
private val curl=ex("curl","Rosca direta",Move.CURL,Gear.DUMBBELLS,3,"10–12",10,60,
    "Cotovelos junto ao tronco; flexione os braços sem balançar o corpo. Desça de forma controlada.",true)
private val hinge=ex("hinge","Stiff com barra",Move.HINGE,Gear.BAR,3,"10–12",10,100,
    "Joelhos ligeiramente flexionados, quadril para trás e barra perto do corpo. Limite a descida ao alcance confortável.",true,
    caution="Não force o alongamento nem arredonde a coluna. Se houver dor irradiada, não execute.")
private val calf=ex("calf","Panturrilha em pé",Move.CALF_RAISE,Gear.BODY,3,"15–20",15,60,
    "Em piso plano, eleve os calcanhares devagar, pause e retorne. Apoie-se em algo estável se precisar.")
private val stretchSet=listOf(
    ex("hamstretch","Posterior de coxa sentado",Move.HAMSTRING,Gear.MAT,2,"30 s",30,20,"Sente-se com pernas estendidas; incline levemente pelo quadril, sem arredondar as costas nem forçar.",measure=Measure.SECONDS),
    ex("quadstretch","Quadríceps em pé",Move.QUAD,Gear.SUPPORT,2,"30 s por lado",30,20,"Com apoio firme, aproxime o pé do glúteo, mantendo os joelhos próximos. Sem puxar demais.",sides=true,measure=Measure.SECONDS),
    ex("fig4","Glúteo · figura 4",Move.FIGURE_FOUR,Gear.MAT,2,"30 s por lado",30,20,"Deitado, apoie o tornozelo sobre a coxa oposta. Aproxime a coxa de apoio apenas até uma tensão suave.",sides=true,measure=Measure.SECONDS),
    ex("pecwall","Peitoral na parede",Move.PEC_WALL,Gear.SUPPORT,2,"30 s por lado",30,20,"Antebraço apoiado e cotovelo próximo da altura do ombro; gire o tronco suavemente para fora.",sides=true,measure=Measure.SECONDS),
    ex("shoulderstretch","Ombro · braço cruzado",Move.SHOULDER_STRETCH,Gear.BODY,2,"30 s por lado",30,20,"Traga o braço à frente do peito, usando a outra mão para apoiar. Relaxe os ombros.",sides=true,measure=Measure.SECONDS),
    ex("child","Postura da criança",Move.CHILD,Gear.MAT,2,"45 s",45,20,"Apoie joelhos e mãos no colchonete; leve o quadril para os calcanhares apenas até onde for confortável.",measure=Measure.SECONDS),
    ex("calfwall","Panturrilha na parede",Move.CALF_WALL,Gear.SUPPORT,2,"30 s por lado",30,20,"Apoie as mãos na parede, um pé à frente do outro. Mantenha o calcanhar traseiro no chão.",sides=true,measure=Measure.SECONDS)
)

internal val workoutDays=listOf(
    WorkoutDay("Segunda","Seg","Empurrar","50–60 min",listOf(
        press,
        ex("shoulder_press","Desenvolvimento em pé",Move.SHOULDER_PRESS,Gear.DUMBBELLS,3,"8–12",8,90,"Comece com halteres na altura dos ombros; empurre acima da cabeça sem arquear a lombar.",true),
        ex("pushup","Flexão de braço",Move.PUSH_UP,Gear.BODY,3,"Até 1–2 reps em reserva",6,75,"Mãos um pouco além dos ombros; corpo alinhado. Desça e empurre sem perder a postura.",caution="Se estiver difícil, use uma parede ou superfície firme mais alta. Não é necessário ir à falha."),
        ex("lateral","Elevação lateral",Move.LATERAL_RAISE,Gear.DUMBBELLS,3,"12–15",12,60,"Com carga leve, eleve os braços até a altura dos ombros, cotovelos suavemente dobrados.",true),
        ex("skull","Tríceps testa no chão",Move.SKULL_CRUSHER,Gear.DUMBBELLS,3,"10–12",10,60,"Deitado, aponte os braços ao teto. Flexione os cotovelos, aproximando os pesos das laterais da cabeça, e estenda.",true),
        rope
    )),
    WorkoutDay("Terça","Ter","Pernas · coxa","45–55 min",listOf(
        ex("goblet","Agachamento goblet",Move.GOBLET,Gear.DUMBBELLS,4,"8–12",8,100,"Segure o halter junto ao peito. Quadril para trás e para baixo, joelhos acompanhando os pés; suba com controle.",true),
        ex("lunge","Afundo reverso",Move.LUNGE,Gear.BODY,3,"10 por lado",10,75,"Dê um passo para trás, flexione os joelhos com equilíbrio e retorne pela perna da frente.",sides=true,caution="Comece sem carga e próximo a um apoio firme."),
        hinge,calf,plank
    )),
    WorkoutDay("Quarta","Qua","Puxar · abdômen","50–60 min",listOf(
        row,
        ex("one_row","Remada unilateral",Move.ONE_ROW,Gear.DUMBBELLS,3,"10–12 por lado",10,75,"Apoie uma mão em superfície firme; mantenha coluna neutra e puxe o halter em direção ao quadril.",true,true,caution="O apoio deve ser estável, sem risco de deslizar."),
        ex("pullover","Pullover no chão",Move.PULLOVER,Gear.DUMBBELLS,3,"12",12,60,"Deitado, segure o halter acima do peito com ambas as mãos. Leve para trás da cabeça só até o limite confortável e retorne.",true),
        curl,
        ex("hammer","Rosca martelo",Move.HAMMER,Gear.DUMBBELLS,3,"12",12,60,"Palmas voltadas uma à outra durante todo o movimento; mantenha os cotovelos no lugar.",true),
        ex("crunch","Abdominal crunch",Move.CRUNCH,Gear.MAT,3,"15",15,45,"Joelhos dobrados e pés apoiados; eleve só as escápulas, sem puxar o pescoço."),
        ex("legraise","Elevação de pernas",Move.LEG_RAISE,Gear.MAT,3,"12",12,45,"Deitado, eleve as pernas sem perder o controle da lombar. Dobre os joelhos ou diminua a amplitude se precisar.",caution="Não execute se aumentar dor lombar ou irradiada.")
    )),
    WorkoutDay("Quinta","Qui","Cardio · core","30–35 min",listOf(
        rope.copy(id="rope_interval",name="Corda · intervalos",sets=10,target="40 s / 20 s",suggested=40,rest=20,
            cue="Intervalos opcionais só se estiver bem adaptado ao exercício. Mantenha saltos baixos e boa técnica."),
        plank.copy(target="40 s",suggested=40),
        ex("sideplank","Prancha lateral",Move.SIDE_PLANK,Gear.MAT,3,"30 s por lado",30,45,"Cotovelo sob o ombro; eleve o quadril mantendo cabeça, tronco e pernas alinhados.",sides=true,measure=Measure.SECONDS,caution="Pode apoiar os joelhos e reduzir o tempo."),
        ex("bicycle_crunch","Abdominal bicicleta",Move.BICYCLE_CRUNCH,Gear.MAT,3,"20 total",20,45,"Alterne joelho e ombro opostos sem puxar a cabeça. Mantenha o movimento lento e a lombar controlada."),
        ex("superman","Super-homem",Move.SUPERMAN,Gear.MAT,3,"15",15,45,"De bruços, faça uma elevação pequena e controlada, olhando para baixo. Não force a extensão.",caution="Opcional; omita se houver desconforto lombar ou irradiado.")
    )),
    WorkoutDay("Sexta","Sex","Superiores","50–60 min",listOf(
        press.copy(id="floor_press_fri",name="Supino no chão · halteres",target="6–10",suggested=6,
            caution="Substituição pelo halter do supino com barra do PDF: mais prático quando você está sem banco e sem parceiro."),
        row.copy(id="row_db",name="Remada curvada com halteres",gear=Gear.DUMBBELLS,target="8–10"),
        ex("arnold","Desenvolvimento Arnold",Move.ARNOLD,Gear.DUMBBELLS,3,"10",10,90,"Comece com palmas voltadas a você; gire-as suavemente enquanto empurra os pesos, sem arquear a lombar.",true),
        curl.copy(id="alt_curl",name="Rosca alternada",move=Move.ALTERNATE_CURL,target="12 por lado",suggested=12,sides=true),
        ex("kickback","Tríceps coice",Move.KICKBACK,Gear.DUMBBELLS,3,"12",12,60,"Incline o tronco pelo quadril, cotovelo junto ao corpo; estenda o antebraço para trás sem mover o ombro.",true),
        rope
    )),
    WorkoutDay("Sábado","Sáb","Glúteo · posterior","50–60 min",listOf(
        ex("deadlift","Levantamento terra · técnica",Move.DEADLIFT,Gear.BAR,4,"6–8",6,120,"Barra perto das pernas, pés firmes, coluna neutra. Estenda quadris e joelhos juntos e desça com controle.",true,
            caution="Aprenda a técnica sem carga ou com carga leve. Se as anilhas forem pequenas, eleve a barra em suporte firme. Evite se estiver com dor."),
        ex("bridge","Elevação pélvica no chão",Move.BRIDGE,Gear.MAT,4,"10–15",10,75,"Deitado, pés apoiados, eleve o quadril até alinhar o tronco às coxas. Evite hiperestender a lombar.",caution="Comece sem peso; use carga apenas se conseguir posicioná-la com segurança."),
        ex("sumo","Agachamento sumô",Move.SUMO,Gear.DUMBBELLS,3,"12",12,90,"Pés afastados, pontas ligeiramente voltadas para fora. Segure o halter centralmente e desça com os joelhos acompanhando os pés.",true),
        ex("single_hinge","Stiff unilateral",Move.SINGLE_HINGE,Gear.BODY,3,"10 por lado",10,75,"Com apoio opcional, incline o tronco pelo quadril e leve a outra perna para trás. Mantenha a pelve alinhada.",sides=true,caution="Comece sem carga e com pequena amplitude; não execute se houver dor."),
        rope.copy(id="rope_sat",sets=8)
    )),
    WorkoutDay("Domingo","Dom","Recuperação ativa","25–35 min",listOf(walk)+stretchSet)
)

internal fun todayWorkout()=LocalDate.now().dayOfWeek.value-1
internal fun trainingExercises(day:Int,gentle:Boolean,lowImpact:Boolean):List<Exercise>{
    val original=workoutDays[day.coerceIn(0,6)].exercises
    val adapted=original.map{ e ->
        if(e.move==Move.ROPE&&lowImpact)bike.copy(id=e.id+"_bike") else e
    }
    return if(gentle)adapted.map{it.withGentle()}else adapted
}
