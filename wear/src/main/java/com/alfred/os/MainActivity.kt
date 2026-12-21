package com.alfred.os
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{MaterialTheme(colorScheme=darkColorScheme()){var running by remember{mutableStateOf(false)};var seconds by remember{mutableIntStateOf(0)};LaunchedEffect(running){while(running){kotlinx.coroutines.delay(1000);seconds++}};Column(Modifier.fillMaxSize().background(Color.Black).padding(25.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){Text("A L F R E D",style=MaterialTheme.typography.labelMedium);Box(Modifier.size(45.dp).background(Brush.radialGradient(listOf(Color.White,Color.DarkGray,Color.Black,Color.LightGray)),CircleShape));Text("%02d:%02d".format(seconds/60,seconds%60),style=MaterialTheme.typography.headlineMedium);Button(onClick={running=!running}){Text(if(running)"Pausar" else "Treino")};TextButton(onClick={running=false;seconds=0}){Text("Zerar")};Text("Sincronização pendente",style=MaterialTheme.typography.labelSmall)}}}}}
