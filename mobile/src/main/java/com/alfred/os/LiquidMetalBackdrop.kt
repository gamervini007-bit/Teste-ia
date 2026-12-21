package com.alfred.os

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MetalScene(
    val light:Color,
    val shadow:Color,
    val axis:Float,
    val bend:Float,
    val spread:Float,
    val tilt:Float
)

private fun scene(page:String)=when(page){
    "Agenda" -> MetalScene(Color(0xff80c8ed),Color(0xff184b60),.77f,1.05f,.84f,-.46f)
    "Cofre" -> MetalScene(Color(0xffd5c09b),Color(0xff55402b),.30f,2.1f,.96f,.45f)
    "Treino" -> MetalScene(Color(0xffcc9586),Color(0xff652d35),.66f,3.05f,.83f,-.69f)
    "Saúde" -> MetalScene(Color(0xffa3d7ca),Color(0xff20574d),.27f,4.0f,1.12f,.42f)
    "IA" -> MetalScene(Color(0xffb4b9f5),Color(0xff3c386a),.69f,4.85f,.96f,-.37f)
    "Sistema" -> MetalScene(Color(0xffbac6d5),Color(0xff343e4d),.43f,5.65f,.78f,.15f)
    else -> MetalScene(Color(0xffb9cde6),Color(0xff30435c),.55f,0f,1f,.25f)
}

/**
 * One persistent canvas, independent of navigation content. The surface morphs
 * between scene parameters instead of restarting or cross-fading wallpapers.
 * Ambient movement is sampled at 25 fps only while the activity is visible.
 */
@Composable internal fun LiquidMetalBackdrop(
    page:String, enabled:Boolean, visible:Boolean, modifier:Modifier=Modifier
){
    val target=scene(page)
    val motion=enabled&&ValueAnimator.areAnimatorsEnabled()
    val duration=if(motion)1100 else 0
    val light by animateColorAsState(target.light,tween(duration,easing=FastOutSlowInEasing),label="metal light")
    val shadow by animateColorAsState(target.shadow,tween(duration,easing=FastOutSlowInEasing),label="metal shadow")
    val axis by animateFloatAsState(target.axis,tween(duration,easing=FastOutSlowInEasing),label="metal axis")
    val bend by animateFloatAsState(target.bend,tween(duration,easing=FastOutSlowInEasing),label="metal bend")
    val spread by animateFloatAsState(target.spread,tween(duration,easing=FastOutSlowInEasing),label="metal width")
    val tilt by animateFloatAsState(target.tilt,tween(duration,easing=FastOutSlowInEasing),label="metal tilt")
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(motion,visible){
        if(motion&&visible){
            var last=SystemClock.elapsedRealtime()
            while(ValueAnimator.areAnimatorsEnabled()){
                delay(40)
                val now=SystemClock.elapsedRealtime()
                val elapsed=(now-last).coerceIn(0,120)
                phase=(phase+elapsed*.00024f)%(2f*PI.toFloat())
                last=now
            }
        }
    }
    Canvas(modifier=modifier){
        val w=size.width
        val h=size.height
        if(w<=0f||h<=0f)return@Canvas
        val a=phase
        val b=bend
        val pivot=axis
        val breadth=spread
        val slope=tilt
        val hi=light
        val lo=shadow
        val steel=lerp(hi,Color(0xfff3f6ff),.46f)
        drawRect(Brush.verticalGradient(listOf(Color(0xff07090c),Color(0xff0b0e13),Color(0xff050608))))
        // A large, soft light source travels behind the polished surface.
        val glow=Offset(w*(pivot+sin(a+b)*.11f),h*(.25f+cos(a*.8f+b)*.11f))
        drawRect(Brush.radialGradient(listOf(lo.copy(alpha=.63f),lo.copy(alpha=.16f),Color.Transparent),
            center=glow,radius=maxOf(w,h)*.72f))
        val secondGlow=Offset(w*(1f-pivot+cos(a*.7f+b)*.15f),h*(.87f+sin(a+b)*.07f))
        drawRect(Brush.radialGradient(listOf(hi.copy(alpha=.15f),lo.copy(alpha=.09f),Color.Transparent),
            center=secondGlow,radius=w*1.22f))

        // The broad fold has a narrow specular ridge and a darker return side.
        // Curvature is a continuous function of time and of the selected page.
        fun middle(t:Float):Float{
            return w*(pivot+slope*(t-.5f)+.26f*sin(t*5.15f+b+a*.65f)+.085f*cos(t*9.2f-b+a))
        }
        fun halfWidth(t:Float):Float{
            return w*breadth*(.21f+.055f*cos(t*7f+b+a*.6f)+.034f*sin(t*12f-a))
        }
        fun y(t:Float)=h*(-.18f+1.36f*t)
        fun fold(left:Float,right:Float):Path{
            val p=Path()
            val n=64
            for(i in 0..n){
                val t=i.toFloat()/n
                val x=middle(t)+halfWidth(t)*left
                if(i==0)p.moveTo(x,y(t))else p.lineTo(x,y(t))
            }
            for(i in n downTo 0){
                val t=i.toFloat()/n
                p.lineTo(middle(t)+halfWidth(t)*right,y(t))
            }
            p.close()
            return p
        }
        fun edge(f:Float):Path{
            val p=Path()
            for(i in 0..64){
                val t=i/64f
                val x=middle(t)+halfWidth(t)*f
                if(i==0)p.moveTo(x,y(t))else p.lineTo(x,y(t))
            }
            return p
        }
        val diagonalStart=Offset(w*(pivot-.55f),h*.12f)
        val diagonalEnd=Offset(w*(pivot+.48f),h*.85f)
        drawPath(fold(-1f,1f),Brush.linearGradient(
            0f to lo.copy(alpha=.04f),
            .20f to lo.copy(alpha=.32f),
            .36f to hi.copy(alpha=.13f),
            .48f to steel.copy(alpha=.38f),
            .55f to hi.copy(alpha=.14f),
            .68f to Color(0xff010205).copy(alpha=.75f),
            .79f to lo.copy(alpha=.49f),
            1f to Color.Transparent,start=diagonalStart,end=diagonalEnd
        ))
        drawPath(fold(-.93f,-.24f),Brush.linearGradient(
            0f to Color.Transparent,.23f to hi.copy(alpha=.10f),.43f to steel.copy(alpha=.27f),
            .53f to hi.copy(alpha=.08f),.72f to Color(0xff050609).copy(alpha=.50f),1f to Color.Transparent,
            start=Offset(w*(pivot-.44f),0f),end=Offset(w*(pivot+.13f),h*.82f)
        ))
        drawPath(fold(.15f,.96f),Brush.linearGradient(
            0f to Color.Transparent,.31f to lo.copy(alpha=.22f),.48f to Color(0xff030406).copy(alpha=.62f),
            .65f to hi.copy(alpha=.20f),.78f to steel.copy(alpha=.29f),1f to Color.Transparent,
            start=Offset(w*(pivot-.08f),h*.07f),end=Offset(w*(pivot+.48f),h*.92f)
        ))
        val highlight=Brush.verticalGradient(
            0f to Color.Transparent,.20f to hi.copy(alpha=.08f),.43f to steel.copy(alpha=.38f),
            .58f to hi.copy(alpha=.13f),.76f to steel.copy(alpha=.25f),1f to Color.Transparent,startY=0f,endY=h
        )
        drawPath(edge(-.88f),highlight,style=Stroke(width=1.25.dp.toPx(),cap=StrokeCap.Round))
        drawPath(edge(.94f),Brush.verticalGradient(listOf(Color.Transparent,hi.copy(alpha=.13f),steel.copy(alpha=.24f),Color.Transparent)),
            style=Stroke(width=.9.dp.toPx(),cap=StrokeCap.Round))
        // Narrow reflected light across the negative space, like a second fold.
        val reflected=Path()
        for(i in 0..48){
            val t=i/48f
            val q=w*(1f-pivot-slope*(t-.5f)*.72f+.14f*sin(t*6f+b+a*.4f+1.4f))
            if(i==0)reflected.moveTo(q,y(t))else reflected.lineTo(q,y(t))
        }
        drawPath(reflected,Brush.verticalGradient(listOf(Color.Transparent,lo.copy(alpha=.12f),hi.copy(alpha=.17f),Color.Transparent)),
            style=Stroke(width=(w*.023f).coerceAtLeast(3f),cap=StrokeCap.Round))
        drawPath(reflected,Brush.verticalGradient(listOf(Color.Transparent,steel.copy(alpha=.17f),Color.Transparent)),
            style=Stroke(width=.7.dp.toPx(),cap=StrokeCap.Round))

        // Preserve consistent contrast at top chrome and bottom navigation.
        drawRect(Brush.verticalGradient(0f to Color(0xff05070a).copy(alpha=.44f),
            .16f to Color.Transparent,.74f to Color.Transparent,1f to Color(0xff050608).copy(alpha=.75f)))
    }
}
