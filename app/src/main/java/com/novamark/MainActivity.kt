package com.novamark

import android.app.ActivityManager
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MainActivity:ComponentActivity(){
 external fun nativeCpuBench(seconds:Int,threads:Int):Double
 external fun nativeRamBench(megabytes:Int):Double
 external fun nativeGpuBench(width:Int,height:Int,frames:Int):Double
 companion object{init{System.loadLibrary("novamark")}}
 private val cpuSampler=CpuSampler()
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{NovaMarkScreen(this)}}
 fun sample():Stats{
  val cpu=cpuSampler.sample()
  val am=getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
  val mi=ActivityManager.MemoryInfo();am.getMemoryInfo(mi)
  val used=(mi.totalMem-mi.availMem).coerceAtLeast(0L)
  val b=registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
  val battery=b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1)?.let{if(it>=0)it/10f else null}
  val temp=File("/sys/class/thermal").listFiles()?.filter{it.name.startsWith("thermal_zone")}.orEmpty().mapNotNull{z->runCatching{
   val type=File(z,"type").readText().trim().lowercase(Locale.ROOT);val raw=File(z,"temp").readText().trim().toFloat()
   val c=if(raw>1000)raw/1000f else raw
   if(c in 1f..150f&&(type.contains("cpu")||type.contains("soc")||type.contains("ap")))c else null
  }.getOrNull()}.maxOrNull()
  val gpu=listOf("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage","/sys/devices/platform/17000000.gpu/utilization","/sys/class/devfreq/gpufreq/load").firstNotNullOfOrNull{p->runCatching{File(p).readText().trim().substringBefore(' ').toFloat().takeIf{it in 0f..100f}}.getOrNull()}
  val mhz=File("/sys/devices/system/cpu").listFiles()?.filter{it.name.matches(Regex("cpu[0-9]+"))}?.mapNotNull{c->runCatching{File(c,"cpufreq/scaling_cur_freq").readText().trim().toInt()/1000}.getOrNull()}.orEmpty()
  return Stats(cpu.first,cpu.second,used/1048576f,mi.totalMem/1048576f,temp,battery,gpu,mhz)
 }
}
data class Stats(val cpu:Float,val cores:List<Float>,val used:Float,val total:Float,val cpuTemp:Float?,val batteryTemp:Float?,val gpu:Float?,val mhz:List<Int>)
private class CpuSampler{
 private var previous:Array<LongArray>?=null
 fun sample():Pair<Float,List<Float>>{
  val parsed=runCatching{
   File("/proc/stat").bufferedReader().useLines{lines->
    lines.filter{it.startsWith("cpu ")||it.matches(Regex("cpu[0-9]+\\s+.*"))}.mapNotNull{line->
     val parts=line.trim().split(Regex("\\s+"));val values=parts.drop(1).mapNotNull{it.toLongOrNull()}
     if(values.size<4)null else{
      // Count Linux user/nice/system/idle/iowait/irq/softirq/steal; guest time is already included.
      val fields=values.take(8);val total=fields.sum();val idle=values[3]+(values.getOrNull(4)?:0L)
      longArrayOf(total,idle)
     }
    }.toList()
   }
  }.getOrNull()?:return Float.NaN to emptyList()
  if(parsed.isEmpty())return Float.NaN to emptyList()
  val now=parsed.map{it[0] to it[1]};val old=previous;previous=now.map{longArrayOf(it.first,it.second)}.toTypedArray()
  if(old==null||old.size!=now.size)return Float.NaN to emptyList()
  fun load(i:Int):Float{
   val total=(now[i].first-old[i][0]).coerceAtLeast(0L);val idle=(now[i].second-old[i][1]).coerceAtLeast(0L)
   return if(total>0)((total-idle).toFloat()/total*100f).coerceIn(0f,100f)else Float.NaN
  }
  return load(0) to (1 until now.size).map{load(it)}
 }
}
private val dark=Color(0xFF080B14);private val card=Color(0xFF121827);private val violet=Color(0xFF9B5CFF);private val blue=Color(0xFF38E8FF);private val gray=Color(0xFF9AA5BD)

@Composable private fun NovaMarkScreen(a:MainActivity){
 var s by remember{mutableStateOf(Stats(0f,emptyList(),0f,0f,null,null,null,emptyList()))}
 var cpuH by remember{mutableStateOf(List(60){0f})};var ramH by remember{mutableStateOf(List(60){0f})};var gpuH by remember{mutableStateOf(List(60){0f})}
 var running by remember{mutableStateOf(false)};var cpuScore by remember{mutableStateOf("--")};var ramScore by remember{mutableStateOf("--")};var gpuScore by remember{mutableStateOf("--")};var status by remember{mutableStateOf("LIVE MONITORING ACTIVE")}
 LaunchedEffect(Unit){while(true){val v=withContext(Dispatchers.IO){a.sample()};s=v;cpuH=(cpuH+(if(v.cpu.isFinite())v.cpu else 0f)).takeLast(60);ramH=(ramH+(if(v.total>0)v.used/v.total*100f else 0f)).takeLast(60);gpuH=(gpuH+(v.gpu?:0f)).takeLast(60);delay(1000)}}
 Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17112D),dark,dark)))){
  LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   item{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("NOVAMARK",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Black,letterSpacing=2.sp);Text("ANDROID TASK MANAGER • PERFORMANCE LAB",color=blue,fontSize=10.sp)};val pulse=rememberInfiniteTransition(label="live-pulse").animateFloat(initialValue=0.35f,targetValue=1f,animationSpec=infiniteRepeatable(tween(900),RepeatMode.Reverse),label="pulse").value
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){Box(Modifier.size(7.dp).background(blue.copy(alpha=pulse),RoundedCornerShape(50)));Text("LIVE",color=blue,fontWeight=FontWeight.Bold,fontSize=11.sp)}}}
   item{Card(colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
    Text(Build.MANUFACTURER.uppercase()+" • "+Build.MODEL,color=Color.White,fontWeight=FontWeight.Bold)
    Text("Android "+Build.VERSION.RELEASE+" • "+Build.HARDWARE,color=gray,fontSize=12.sp)
    Text("CPU cores: "+Runtime.getRuntime().availableProcessors()+" • Clock: "+(s.mhz.maxOrNull()?.toString()?.plus(" MHz")?:"N/A"),color=gray,fontSize=12.sp)
   }}}
   item{Text("LIVE TASK MANAGER",color=Color.White,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}
   item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("CPU",if(s.cpu.isFinite())"%.0f%%".format(s.cpu)else"N/A",if(s.cpu.isFinite())"System load"else"Sampling unavailable",blue,Modifier.weight(1f));Metric("RAM",if(s.total>0)"%.0f%%".format(s.used/s.total*100f)else"--",if(s.total>0)s.used.toInt().toString()+" / "+s.total.toInt()+" MB" else"Unavailable",violet,Modifier.weight(1f))}}
   item{Graph("CPU LOAD • 60 SEC",cpuH,blue)}
   item{Card(colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    Text("PER-CORE CPU",color=blue,fontWeight=FontWeight.Bold,fontSize=12.sp)
    s.cores.forEachIndexed{i,v->Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Text("Core "+i,color=gray,fontSize=10.sp,modifier=Modifier.width(44.dp))
     Box(Modifier.weight(1f).height(7.dp).background(Color(0xFF283146),RoundedCornerShape(8.dp))){Box(Modifier.fillMaxWidth(v/100f).fillMaxHeight().background(blue,RoundedCornerShape(8.dp)))}
     Text("%.0f%%".format(v),color=Color.White,fontSize=10.sp,modifier=Modifier.width(34.dp))
    }}
   }}}
   item{Graph("RAM USE • 60 SEC",ramH,violet)}
   item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("CPU TEMP",s.cpuTemp?.let{"%.1f°C".format(it)}?:"N/A",if(s.cpuTemp==null)"Sensor restricted" else"Thermal zone",Color(0xFFFF9B6A),Modifier.weight(1f));Metric("BATTERY TEMP",s.batteryTemp?.let{"%.1f°C".format(it)}?:"N/A","Battery sensor",Color(0xFFFFD166),Modifier.weight(1f))}}
   item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("GPU LOAD",s.gpu?.let{"%.0f%%".format(it)}?:"N/A",if(s.gpu==null)"Driver unavailable" else"Utilization",blue,Modifier.weight(1f));Metric("GPU SHADER",gpuScore,"FPS offscreen",violet,Modifier.weight(1f))}}
   item{if(s.gpu!=null)Graph("GPU LOAD • 60 SEC",gpuH,blue)}
   item{Card(colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
    Text("BENCHMARK SUITE",color=Color.White,fontWeight=FontWeight.Bold)
    Text("CPU • multi-thread sustained math",color=blue,fontWeight=FontWeight.Bold);Text(cpuScore+" operations/sec",color=Color.White,fontSize=18.sp)
    Text("RAM • 96 MB read/write bandwidth",color=violet,fontWeight=FontWeight.Bold);Text(ramScore+" GB/s",color=Color.White,fontSize=18.sp)
    Text("GPU • OpenGL ES shader stress",color=blue,fontWeight=FontWeight.Bold);Text(gpuScore+" FPS",color=Color.White,fontSize=18.sp)
    if(running)LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=violet)
    Text(status,color=blue,fontSize=10.sp)
    Button(onClick={if(!running){running=true;status="RUNNING • DEVICE WILL WARM UP"}},enabled=!running,modifier=Modifier.fillMaxWidth().height(52.dp),colors=ButtonDefaults.buttonColors(containerColor=violet),shape=RoundedCornerShape(16.dp)){Text(if(running)"BENCHMARK RUNNING…" else"RUN FULL BENCHMARK",fontWeight=FontWeight.Bold)}
   }}}
   item{Text("Android may restrict hardware sensors. N/A means the device does not expose that value to ordinary apps. Battery temperature is not CPU temperature.",color=gray,fontSize=11.sp)}
  }
 }
 LaunchedEffect(running){if(running){val result=withContext(Dispatchers.Default){Triple(a.nativeCpuBench(5,Runtime.getRuntime().availableProcessors().coerceAtLeast(1)),a.nativeRamBench(96),a.nativeGpuBench(720,1280,120))};cpuScore="%.0f".format(result.first);ramScore="%.2f".format(result.second);gpuScore=if(result.third>0)"%.1f".format(result.third)else"N/A";status="COMPLETE • DEVICE-DEPENDENT RESULTS";running=false}}
}
@Composable private fun Metric(title:String,value:String,sub:String,tint:Color,modifier:Modifier=Modifier){Card(modifier,colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(title,color=tint,fontSize=10.sp,fontWeight=FontWeight.Bold);Text(value,color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Black);Text(sub,color=gray,fontSize=10.sp)
 val pct=value.removeSuffix("%").toFloatOrNull()?.div(100f)?.coerceIn(0f,1f)
 if(pct!=null){val anim by animateFloatAsState(targetValue=pct,animationSpec=tween(650),label="metric-meter");Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF283146),RoundedCornerShape(8.dp))){Box(Modifier.fillMaxWidth(anim).fillMaxHeight().background(tint,RoundedCornerShape(8.dp)))}}}}
}
@Composable private fun Graph(title:String,values:List<Float>,tint:Color){Card(colors=CardDefaults.cardColors(containerColor=card),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Text(title,color=tint,fontWeight=FontWeight.Bold,fontSize=11.sp);Canvas(Modifier.fillMaxWidth().height(88.dp)){val p=Path();values.forEachIndexed{i,v->val x=if(values.size<2)0f else size.width*i/(values.size-1);val y=size.height-v.coerceIn(0f,100f)/100f*size.height;if(i==0)p.moveTo(x,y)else p.lineTo(x,y)};drawPath(p,tint,style=Stroke(width=3.dp.toPx()))};Text("60-second history",color=gray,fontSize=10.sp)}}}
