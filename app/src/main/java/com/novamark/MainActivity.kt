package com.novamark

import android.app.Activity
import android.opengl.GLES30
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    external fun nativeCpuScore(): Double
    external fun nativeRamScore(): Double
    companion object { init { System.loadLibrary("novamark") } }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaMarkScreen(this) }
    }
}

private val Ink = Color(0xFF080B14)
private val Panel = Color(0xFF121827)
private val Purple = Color(0xFF9B5CFF)
private val Cyan = Color(0xFF38E8FF)

@Composable
private fun NovaMarkScreen(activity: MainActivity) {
    var running by remember { mutableStateOf(false) }
    var cpu by remember { mutableStateOf("--") }
    var ram by remember { mutableStateOf("--") }
    var status by remember { mutableStateOf("READY TO TEST") }
    val glInfo = remember { runCatching { GLES30.glGetString(GLES30.GL_RENDERER) }.getOrNull() ?: "OpenGL ES renderer detected on test start" }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF15112B), Ink, Ink))).padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NOVAMARK", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("ANDROID PERFORMANCE LAB", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp)
            }
            Text("ALPHA 0.1", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DEVICE", color = Purple, fontSize = 11.sp, letterSpacing = 2.sp)
                Text(Build.MODEL ?: "Android device", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(Build.HARDWARE ?: "Hardware info unavailable", color = Color.LightGray, fontSize = 12.sp)
                Text(glInfo, color = Cyan, fontSize = 12.sp)
            }
        }
        Text("PERFORMANCE MODULES", color = Color.White, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ScoreCard("CPU", cpu, "compute index", Modifier.weight(1f))
            ScoreCard("RAM", ram, "GB/s estimate", Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("GPU • GRAPHICS", color = Cyan, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Graphics workload is in development. Renderer detection is shown above; GPU score is not yet available.", color = Color.LightGray, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(status, color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp)
        Button(onClick = {
            if (!running) {
                running = true; status = "RUNNING CPU + MEMORY TEST"
                androidx.compose.runtime.LaunchedEffect(Unit) { }
            }
        }, enabled = !running, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Purple), shape = RoundedCornerShape(18.dp)) {
            Text(if (running) "TEST RUNNING…" else "RUN QUICK TEST", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        LaunchedEffect(running) {
            if (running) {
                val results = withContext(Dispatchers.Default) { activity.nativeCpuScore() to activity.nativeRamScore() }
                cpu = "%.0f".format(results.first)
                ram = "%.2f".format(results.second)
                status = "TEST COMPLETE • EXPERIMENTAL"
                running = false
            }
        }
        Text("Early scores are experimental and not comparable to established benchmark suites.", color = Color.Gray, fontSize = 10.sp)
    }
}

@Composable
private fun ScoreCard(title: String, score: String, unit: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(score, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
            Text(unit, color = Color.Gray, fontSize = 10.sp)
        }
    }
}
