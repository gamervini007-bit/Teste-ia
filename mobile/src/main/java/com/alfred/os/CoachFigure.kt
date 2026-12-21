package com.alfred.os

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import kotlin.math.*

private data class Limb(val root:Offset,val joint:Offset,val end:Offset,val tip:Offset=end)
private data class Rig(val head:Offset,val neck:Offset,val pelvis:Offset,val arms:List<Limb>,val legs:List<Limb>)
private fun p(x:Number,y:Number)=Offset(x.toFloat(),y.toFloat())
private fun limb(r:Offset,j:Offset,e:Offset,t:Offset=e)=Limb(r,j,e,t)
private fun shifted(l:Limb,d:Offset)=Limb(l.root+d,l.joint+d,l.end+d,l.tip+d)
private fun side(h:Offset,n:Offset,pelvis:Offset,el:Offset,hand:Offset,k:Offset,foot:Offset,toe:Offset,
    farEl:Offset?=null,farHand:Offset?=null,farK:Offset?=null,farFoot:Offset?=null,farToe:Offset?=null):Rig{
    val a=limb(n,el,hand)
    val l=limb(pelvis,k,foot,toe)
    val da=p(-4,-4);val dl=p(5,-3)
    return Rig(h,n,pelvis,listOf(limb(n+da,farEl?:el+da,farHand?:hand+da),a),
        listOf(limb(pelvis+dl,farK?:k+dl,farFoot?:foot+dl,farToe?:toe+dl),l))
}
private fun front(headY:Float=31f,neckY:Float=52f,hipY:Float=106f,el:Offset=p(133,83),hand:Offset=p(126,109),
    knee:Offset=p(144,143),foot:Offset=p(143,179),toe:Offset=p(130,179),shoulder:Float=21f,hipWidth:Float=12f,
    rightEl:Offset?=null,rightHand:Offset?=null):Rig{
    fun mirror(v:Offset)=p(320-v.x,v.y)
    val n=p(160,neckY); val hip=p(160,hipY)
    return Rig(p(160,headY),n,hip,listOf(limb(p(160-shoulder,neckY),el,hand),limb(p(160+shoulder,neckY),rightEl?:mirror(el),rightHand?:mirror(hand))),
        listOf(limb(p(160-hipWidth,hipY),knee,foot,toe),limb(p(160+hipWidth,hipY),mirror(knee),mirror(foot),mirror(toe))))
}
private fun standing(el:Offset=p(153,85),hand:Offset=p(156,112))=
    side(p(161,31),p(157,52),p(157,105),el,hand,p(158,143),p(158,179),p(173,179))
private fun lying(el:Offset=p(110,163),hand:Offset=p(110,126))=
    side(p(69,165),p(91,166),p(168,169),el,hand,p(203,124),p(231,179),p(248,179))
private fun hinge(top:Boolean,row:Boolean=false,kick:Boolean=false):Rig{
    val h=p(215,89);val n=p(196,98);val hip=p(132,111)
    val el=if(kick)p(166,101) else if(row&&top)p(163,88) else p(195,125)
    val hand=if(kick){if(top)p(131,101)else p(167,128)}else if(row&&top)p(168,120)else p(195,153)
    return side(h,n,hip,el,hand,p(158,145),p(158,179),p(175,179))
}
private fun squat(bottom:Boolean):Rig=if(!bottom)
    side(p(163,31),p(160,52),p(155,106),p(178,77),p(176,56),p(159,143),p(158,179),p(177,179))
    else side(p(169,77),p(160,98),p(128,137),p(181,114),p(180,95),p(180,145),p(158,179),p(177,179))
private fun plankPose()=side(p(247,142),p(225,147),p(151,159),p(222,178),p(245,178),p(102,166),p(65,178),p(65,184))
private fun frames(m:Move):Pair<Rig,Rig> = when(m){
    Move.FLOOR_PRESS -> lying(p(122,172),p(122,132)) to lying(p(94,127),p(94,91))
    Move.SHOULDER_PRESS -> front(el=p(115,85),hand=p(119,50)) to front(el=p(138,33),hand=p(140,8))
    Move.ARNOLD -> front(el=p(142,88),hand=p(150,51)) to front(el=p(137,34),hand=p(140,8))
    Move.PUSH_UP -> side(p(250,99),p(228,108),p(150,134),p(231,143),p(230,180),p(108,154),p(62,178),p(62,185)) to
        side(p(257,145),p(232,150),p(150,160),p(205,135),p(230,180),p(108,170),p(62,178),p(62,185))
    Move.LATERAL_RAISE -> front() to front(el=p(108,53),hand=p(78,55))
    Move.SKULL_CRUSHER -> lying(p(95,126),p(95,90)) to lying(p(95,126),p(63,141))
    Move.ROPE -> front(el=p(128,85),hand=p(105,103)) to front(23f,44f,98f,p(128,77),p(105,95),p(144,135),p(143,171),p(130,171))
    Move.GOBLET -> squat(false) to squat(true)
    Move.LUNGE -> standing() to side(p(163,55),p(160,75),p(154,128),p(181,105),p(165,125),p(194,139),p(194,179),p(211,179),
        farK=p(111,171),farFoot=p(88,179),farToe=p(80,185))
    Move.HINGE -> standing(p(150,87),p(150,123)) to hinge(false)
    Move.CALF_RAISE -> front() to front(24f,45f,99f,p(133,76),p(126,102),p(144,136),p(143,172),p(130,179))
    Move.PLANK -> plankPose() to plankPose()
    Move.ROW -> hinge(false,true) to hinge(true,true)
    Move.ONE_ROW -> side(p(221,84),p(201,96),p(133,109),p(189,129),p(188,163),p(164,145),p(163,179),p(180,179),
        p(230,115),p(250,134),p(118,145),p(113,179),p(126,179)) to
        side(p(221,84),p(201,96),p(133,109),p(166,91),p(168,127),p(164,145),p(163,179),p(180,179),
        p(230,115),p(250,134),p(118,145),p(113,179),p(126,179))
    Move.PULLOVER -> lying(p(95,127),p(95,93)) to lying(p(69,136),p(41,118))
    Move.CURL,Move.HAMMER -> front(el=p(137,84),hand=p(137,119)) to front(el=p(137,84),hand=p(139,54))
    Move.ALTERNATE_CURL -> front(el=p(137,84),hand=p(137,119),rightEl=p(183,84),rightHand=p(181,54)) to
        front(el=p(137,84),hand=p(139,54),rightEl=p(183,84),rightHand=p(183,119))
    Move.CRUNCH -> lying(p(93,144),p(75,153)) to side(p(91,139),p(107,153),p(168,169),p(101,124),p(87,133),p(203,124),p(231,179),p(248,179))
    Move.LEG_RAISE -> side(p(69,165),p(91,166),p(168,169),p(122,176),p(152,176),p(212,153),p(257,137),p(272,137)) to
        side(p(69,165),p(91,166),p(168,169),p(122,176),p(152,176),p(184,123),p(188,76),p(202,76))
    Move.SIDE_PLANK -> side(p(247,140),p(225,147),p(151,158),p(220,178),p(247,178),p(103,168),p(64,178),p(64,184),p(198,122),p(166,150)) to
        side(p(247,140),p(225,147),p(151,158),p(220,178),p(247,178),p(103,168),p(64,178),p(64,184),p(198,122),p(166,150))
    Move.BICYCLE_CRUNCH -> side(p(88,124),p(106,139),p(160,169),p(110,112),p(89,116),p(174,117),p(214,118),p(219,108),
        p(82,126),p(98,117),p(210,156),p(257,146),p(264,136)) to
        side(p(88,124),p(106,139),p(160,169),p(82,126),p(96,117),p(210,156),p(257,146),p(264,136),
        p(110,112),p(89,116),p(174,117),p(214,118),p(219,108))
    Move.SUPERMAN -> side(p(252,168),p(230,168),p(150,170),p(263,174),p(292,174),p(101,174),p(56,176),p(44,176)) to
        side(p(249,150),p(229,157),p(150,170),p(262,152),p(289,147),p(101,163),p(56,154),p(44,154))
    Move.KICKBACK -> hinge(false,kick=true) to hinge(true,kick=true)
    Move.DEADLIFT -> side(p(205,84),p(189,96),p(128,131),p(184,131),p(180,166),p(169,145),p(157,179),p(176,179)) to
        standing(p(154,86),p(154,122))
    Move.BRIDGE -> lying(p(122,175),p(150,175)) to side(p(69,165),p(91,165),p(166,126),p(122,175),p(150,175),p(204,118),p(231,179),p(248,179))
    Move.SUMO -> front(el=p(148,84),hand=p(154,120),knee=p(132,143),foot=p(116,179),toe=p(101,179),hipWidth=14f) to
        front(57f,78f,134f,p(149,110),p(154,147),p(115,147),p(116,179),p(101,179),hipWidth=15f)
    Move.SINGLE_HINGE -> standing() to side(p(226,99),p(204,105),p(143,111),p(209,132),p(211,155),p(159,145),p(158,179),p(175,179),
        farK=p(96,112),farFoot=p(51,114),farToe=p(41,122))
    Move.WALK -> side(p(160,31),p(158,52),p(157,105),p(144,82),p(132,105),p(182,142),p(195,179),p(207,179),
        p(172,82),p(185,103),p(137,145),p(119,179),p(132,179)) to
        side(p(160,31),p(158,52),p(157,105),p(172,82),p(185,103),p(137,145),p(119,179),p(132,179),
        p(144,82),p(132,105),p(182,142),p(195,179),p(207,179))
    Move.BIKE -> standing() to standing()
    Move.HAMSTRING -> side(p(132,81),p(132,103),p(132,170),p(157,134),p(181,155),p(180,171),p(232,173),p(232,160)) to
        side(p(179,122),p(161,134),p(132,170),p(186,151),p(211,164),p(180,171),p(232,173),p(232,160))
    Move.QUAD -> side(p(162,31),p(160,52),p(157,105),p(139,83),p(123,105),p(158,143),p(158,179),p(173,179),
        p(179,79),p(193,65),p(153,142),p(120,128),p(110,121)) to
        side(p(162,31),p(160,52),p(157,105),p(139,85),p(124,109),p(158,143),p(158,179),p(173,179),
        p(179,79),p(193,65),p(153,142),p(126,109),p(117,105))
    Move.FIGURE_FOUR -> lying(p(130,152),p(186,142)) to
        side(p(69,165),p(91,166),p(168,169),p(137,135),p(183,119),p(203,106),p(229,145),p(244,145),
        p(134,140),p(184,113),p(211,143),p(191,111),p(180,108))
    Move.PEC_WALL -> front(el=p(112,60),hand=p(112,26),rightEl=p(182,84),rightHand=p(185,115)) to
        front(el=p(105,61),hand=p(105,26),rightEl=p(184,84),rightHand=p(190,115))
    Move.SHOULDER_STRETCH -> front(el=p(137,83),hand=p(136,116)) to front(el=p(162,59),hand=p(202,63),rightEl=p(187,84),rightHand=p(159,60))
    Move.CHILD -> side(p(204,118),p(193,135),p(142,113),p(220,159),p(243,180),p(176,166),p(128,177),p(114,178)) to
        side(p(186,158),p(168,151),p(123,140),p(209,170),p(244,180),p(174,170),p(122,177),p(109,178))
    Move.CALF_WALL -> side(p(207,44),p(196,66),p(166,113),p(224,84),p(252,83),p(192,148),p(205,179),p(221,179),
        p(227,83),p(252,89),p(129,146),p(96,179),p(112,179)) to
        side(p(221,49),p(207,69),p(177,113),p(232,84),p(252,83),p(207,145),p(205,179),p(221,179),
        p(227,83),p(252,89),p(133,146),p(96,179),p(112,179))
}
private fun mix(a:Offset,b:Offset,t:Float)=a+(b-a)*t
private fun blend(a:Limb,b:Limb,t:Float)=Limb(mix(a.root,b.root,t),mix(a.joint,b.joint,t),mix(a.end,b.end,t),mix(a.tip,b.tip,t))
private fun blend(a:Rig,b:Rig,t:Float)=Rig(mix(a.head,b.head,t),mix(a.neck,b.neck,t),mix(a.pelvis,b.pelvis,t),
    a.arms.zip(b.arms){x,y->blend(x,y,t)},a.legs.zip(b.legs){x,y->blend(x,y,t)})

private fun bicycleRig(theta:Float):Rig{
    val hip=p(130,101); val n=p(183,58); val h=p(205,41)
    val center=p(160,147)
    fun leg(a:Float):Limb{
        val pedal=center+p(cos(a)*24f,sin(a)*24f)
        val v=pedal-hip;val len=v.getDistance().coerceAtLeast(1f)
        val d=v/len
        val middle=hip+d*(len/2f)
        val perpendicular=p(d.y,-d.x)
        val knee=middle+perpendicular*sqrt((43f*43f-len*len/4f).coerceAtLeast(0f))
        return limb(hip,knee,pedal,pedal+p(13,0))
    }
    return Rig(h,n,hip,listOf(limb(n+p(4,-4),p(203,83),p(225,83)),limb(n,p(205,90),p(230,87))),
        listOf(leg(theta+PI.toFloat()),leg(theta)))
}

private fun DrawScope.capsule(a:Offset,b:Offset,width:Float,far:Boolean=false){
    val dark=if(far)Color(0xff414856) else Color(0xff717d8b)
    val bright=if(far)Color(0xff9aa5b2) else Color(0xffcbd5e2)
    drawLine(Color(0xff10151d),a,b,width+2f,StrokeCap.Round)
    drawLine(dark,a,b,width,StrokeCap.Round)
    val v=b-a;val len=v.getDistance().coerceAtLeast(1f);val d=p(-v.y/len,v.x/len)*width*.21f
    drawLine(bright.copy(alpha=.88f),a-d,b-d,width*.38f,StrokeCap.Round)
    drawLine(Color.White.copy(alpha=if(far).12f else .35f),a-d*1.5f,b-d*1.5f,width*.10f,StrokeCap.Round)
}
private fun DrawScope.joint(o:Offset,r:Float,far:Boolean){
    drawCircle(Color(0xff202833),r+1f,o)
    drawCircle(Brush.radialGradient(listOf(if(far)Color(0xff9aa7b2) else Color(0xffe0e8ef),Color(0xff536071),Color(0xff303842)),o-p(r*.29f,r*.3f),r*1.6f),r,o)
}
private fun DrawScope.arm(a:Limb,far:Boolean){capsule(a.root,a.joint,12f,far);capsule(a.joint,a.end,10f,far);joint(a.joint,5.1f,far);joint(a.end,5.3f,far)}
private fun DrawScope.leg(a:Limb,far:Boolean){capsule(a.root,a.joint,18f,far);capsule(a.joint,a.end,13f,far);capsule(a.end,a.tip,8.5f,far);joint(a.joint,6.2f,far)}
private fun DrawScope.figure(r:Rig){
    leg(r.legs[0],true);arm(r.arms[0],true)
    val shoulder=r.arms[1].root-r.arms[0].root
    val hip=r.legs[1].root-r.legs[0].root
    if(abs(shoulder.x)>22f){
        val shape=Path().apply{
            moveTo(r.arms[0].root.x-7f,r.arms[0].root.y-3f)
            lineTo(r.arms[1].root.x+7f,r.arms[1].root.y-3f)
            lineTo(r.legs[1].root.x+8f,r.legs[1].root.y+2f)
            lineTo(r.legs[0].root.x-8f,r.legs[0].root.y+2f)
            close()
        }
        drawPath(shape,Brush.horizontalGradient(listOf(Color(0xff3e4755),Color(0xffc7d1dc),Color(0xff798492),Color(0xff454d5b)),startX=r.arms[0].root.x-7f,endX=r.arms[1].root.x+7f))
        drawPath(shape,Color(0xffb9c3d0).copy(alpha=.4f),style=Stroke(1f))
        capsule(r.pelvis-p(hip.x*.5f,0),r.pelvis+p(hip.x*.5f,0),19f)
    }else{
        capsule(r.neck,r.pelvis,30f)
    }
    capsule(r.neck,r.head,10f)
    drawCircle(Color(0xff242d39),15.5f,r.head)
    drawCircle(Brush.radialGradient(listOf(Color(0xfff0f3f6),Color(0xffaebbc8),Color(0xff525d6b),Color(0xff252c35)),center=r.head-p(5,5),radius=23f),14f,r.head)
    drawOval(Color(0xff1d2734).copy(alpha=.70f),topLeft=r.head-p(10,3),size=Size(20f,5f))
    leg(r.legs[1],false);arm(r.arms[1],false)
}
private fun DrawScope.weightAt(o:Offset,vertical:Boolean=false){
    val a=if(vertical)p(0,-11)else p(-11,0)
    val b=if(vertical)p(0,11)else p(11,0)
    drawLine(Color(0xffb2b7c0),o+a,o+b,4f,StrokeCap.Round)
    val v=if(vertical)p(7,0)else p(0,7)
    drawLine(Color(0xff20252d),o+a-v,o+a+v,8f,StrokeCap.Round)
    drawLine(Color(0xff20252d),o+b-v,o+b+v,8f,StrokeCap.Round)
    drawLine(Color(0xff97a8b5),o+a-v,o+a+v,3f,StrokeCap.Round)
    drawLine(Color(0xff97a8b5),o+b-v,o+b+v,3f,StrokeCap.Round)
}
private fun DrawScope.drawEquipment(m:Move,gear:Gear,r:Rig,t:Float,theta:Float){
    if(gear==Gear.DUMBBELLS){
        if(m in listOf(Move.GOBLET,Move.SUMO,Move.PULLOVER)) weightAt(r.arms[1].end,vertical=m==Move.GOBLET||m==Move.SUMO)
        else {weightAt(r.arms[0].end,vertical=m==Move.HAMMER);weightAt(r.arms[1].end,vertical=m==Move.HAMMER)}
    }
    if(gear==Gear.BAR){
        val c=r.arms[1].end
        drawLine(Color(0xffa5b3c0),c-p(22,0),c+p(22,0),3.5f,StrokeCap.Round)
        drawCircle(Color(0xff333b46),10f,c-p(21,0));drawCircle(Color(0xff6f7e8d),8f,c+p(21,0),style=Stroke(3f))
    }
    if(m==Move.ROPE){
        val a=r.arms[0].end;val b=r.arms[1].end
        val arc=Path().apply{moveTo(a.x,a.y);quadraticBezierTo(160f,if(t<.5f)-20f else 252f,b.x,b.y)}
        drawPath(arc,Color(0xffdb9b83),style=Stroke(2f,cap=StrokeCap.Round))
    }
}
private fun DrawScope.supportFor(m:Move){
    val c=Color(0xff485565)
    when(m){
        Move.ONE_ROW -> {drawLine(c,p(232,137),p(279,137),9f,StrokeCap.Round);drawLine(c,p(238,138),p(238,182),5f);drawLine(c,p(274,138),p(274,182),5f)}
        Move.QUAD -> {drawLine(c,p(194,65),p(194,181),6f);drawLine(c,p(181,180),p(207,180),5f)}
        Move.PEC_WALL -> drawLine(c,p(102,18),p(102,181),3f)
        Move.CALF_WALL -> drawLine(c,p(252,28),p(252,181),5f)
        Move.BIKE -> {
            val center=p(160,147);val rear=p(107,181);val front=p(223,181)
            drawLine(c,rear,front,6f,StrokeCap.Round);drawLine(c,center,p(130,100),6f,StrokeCap.Round)
            drawLine(c,center,p(214,92),6f,StrokeCap.Round);drawLine(c,p(214,92),p(230,87),6f,StrokeCap.Round)
            drawLine(c,p(115,104),p(144,104),8f,StrokeCap.Round)
            drawCircle(Color(0xff2f3946),27f,center);drawCircle(c,25f,center,style=Stroke(3f))
        }
        else->Unit
    }
}
internal fun holdMove(m:Move)=m in listOf(Move.PLANK,Move.SIDE_PLANK,Move.HAMSTRING,Move.QUAD,Move.FIGURE_FOUR,Move.PEC_WALL,Move.SHOULDER_STRETCH,Move.CHILD,Move.CALF_WALL)

@Composable internal fun CoachFigure(exercise:Exercise,playing:Boolean,progress:Float,modifier:Modifier=Modifier){
    val endpoints=remember(exercise.move){frames(exercise.move)}
    val running=playing&&ValueAnimator.areAnimatorsEnabled()
    val phase=if(running){
        val transition=rememberInfiniteTransition(label="coach")
        transition.animateFloat(0f,1f,infiniteRepeatable(tween(if(exercise.move==Move.ROPE)1250 else 3200,easing=LinearEasing),RepeatMode.Restart),label="motion")
    }else null
    Canvas(modifier.fillMaxWidth().height(215.dp)){
        val factor=minOf(size.width/320f,size.height/205f)
        val left=(size.width-320f*factor)*.5f;val top=(size.height-205f*factor)*.5f
        withTransform({translate(left,top);scale(factor,factor,pivot=Offset.Zero)}){
            drawOval(Brush.radialGradient(listOf(Color(0xffb6cadc).copy(alpha=.16f),Color.Transparent),center=p(160,112),radius=139f),p(22,10),Size(276f,183f))
            drawLine(Color(0xff81909e).copy(alpha=.36f),p(31,184),p(289,184),1f)
            drawOval(Color(0xff05070a).copy(alpha=.65f),p(68,180),Size(184f,7f))
            val cycle=phase?.value?:progress.coerceIn(0f,1f)
            val t=if(running)(.5f-.5f*cos(2f*PI.toFloat()*cycle)) else cycle
            val rig=if(exercise.move==Move.BIKE)bicycleRig(cycle*2f*PI.toFloat()) else blend(endpoints.first,endpoints.second,t)
            supportFor(exercise.move);figure(rig);drawEquipment(exercise.move,exercise.gear,rig,t,cycle)
            if(exercise.move==Move.BIKE){
                val center=p(160,147)
                rig.legs.forEach{drawLine(Color(0xffa3b2c2),center,it.end,2f,StrokeCap.Round)}
            }
        }
    }
}
