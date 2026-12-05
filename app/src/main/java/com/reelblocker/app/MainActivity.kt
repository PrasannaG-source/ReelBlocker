package com.reelblocker.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val Bg = Color(0xFF0B0C10)
private val CardC = Color(0xFF15171E)
private val Line = Color(0xFF23262F)
private val Ink = Color(0xFFF2F3F5)
private val Muted = Color(0xFF8A8F9C)
private val Lime = Color(0xFFA3E635)
private val Red = Color(0xFFF87171)

class MainActivity : ComponentActivity() {
    private val tick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UnscrollScreen(tick.intValue) }
    }

    override fun onResume() {
        super.onResume()
        tick.intValue++
    }
}

private fun serviceEnabled(c: Context): Boolean {
    val enabled = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?: return false
    val me = ComponentName(c, BlockerService::class.java)
    val s = TextUtils.SimpleStringSplitter(':')
    s.setString(enabled)
    while (s.hasNext()) if (me == ComponentName.unflattenFromString(s.next())) return true
    return false
}

@Composable
fun UnscrollScreen(resumeTick: Int) {
    val c = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    // Live refresh while the screen is open.
    LaunchedEffect(Unit) {
        while (true) { delay(2000); refresh++ }
    }
    val key = resumeTick + refresh * 1000
    val on = remember(key) { serviceEnabled(c) }
    val shorts = remember(key) { Prefs.shortsToday(c) }
    val blocked = remember(key) { Prefs.blockedToday(c) }
    val total = remember(key) { Prefs.shortsAllTime(c) }
    val week = remember(key) { Prefs.lastWeek(c) }

    var blockReels by remember { mutableStateOf(Prefs.blockReels(c)) }
    var showCounter by remember { mutableStateOf(Prefs.showCounter(c)) }
    var limit by remember { mutableIntStateOf(Prefs.limit(c)) }
    var stopAtLimit by remember { mutableStateOf(Prefs.stopAtLimit(c)) }
    var detective by remember { mutableStateOf(Prefs.detective(c)) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(CardC),
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.ic_logo), null, Modifier.size(44.dp))
            }
            Text(
                "Unscroll", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 12.dp).weight(1f)
            )
            Text(
                if (on) "ACTIVE" else "OFF",
                color = if (on) Bg else Red, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Lime else Color(0xFF3A1F24))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Text("Take your time back.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp, bottom = 20.dp))

        // Setup
        AnimatedVisibility(!on) {
            Column {
                Card {
                    Text("Turn on Unscroll", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Unscroll needs Accessibility access to spot Reels and Shorts. It only acts on Instagram and YouTube. Nothing leaves your phone.",
                        color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
                    )
                    Btn("Open Accessibility settings", Lime, Bg) {
                        c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                    Spacer(Modifier.height(8.dp))
                    Btn("Blocked? Open App info", Line, Ink) {
                        c.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))
                        )
                    }
                    Text(
                        "1. Accessibility → Downloaded apps → Unscroll → On\n" +
                            "2. \"App was denied access\"? App info → ⋮ → Allow restricted settings\n" +
                            "3. Realme / Oppo / OnePlus: App info → Battery → Allow background activity",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 12.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        // Hero: 🧠 count with ring toward daily limit
        Card(center = true) {
            Text("SHORTS TODAY", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            val shown by animateIntAsState(shorts, tween(600), label = "count")
            val progress by animateFloatAsState((shorts.toFloat() / limit).coerceIn(0f, 1f), tween(700), label = "ring")
            val over = shorts >= limit
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 12.dp.toPx()
                    val inset = w / 2
                    val sz = Size(size.width - w, size.height - w)
                    drawArc(Line, 135f, 270f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                    drawArc(
                        if (over) Red else Lime, 135f, 270f * progress, false, Offset(inset, inset), sz,
                        style = Stroke(w, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🧠", fontSize = 34.sp)
                    Text("$shown", color = if (over) Red else Ink, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                    Text("of $limit", color = Muted, fontSize = 13.sp)
                }
            }
            Text(
                when {
                    shorts == 0 -> "Clean brain so far today"
                    shorts < limit / 2 -> "Doing okay"
                    shorts < limit -> "Careful, the rot is setting in"
                    else -> "Brain rot detected"
                },
                color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(14.dp))

        // Small stats
        Row {
            Box(Modifier.weight(1f)) {
                Card {
                    Text("Reels blocked", color = Muted, fontSize = 13.sp)
                    Text("$blocked", color = Lime, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(14.dp))
            Box(Modifier.weight(1f)) {
                Card {
                    Text("Shorts all-time", color = Muted, fontSize = 13.sp)
                    Text("$total", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // Last 7 days
        Card {
            Text("Last 7 days", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            WeekChart(week, limit)
        }
        Spacer(Modifier.height(14.dp))

        // Daily limit
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily Shorts limit", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("$limit", color = Lime, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = limit.toFloat(),
                onValueChange = { limit = (Math.round(it / 5f) * 5).coerceIn(5, 100); Prefs.setLimit(c, limit) },
                valueRange = 5f..100f,
                steps = 18,
                colors = SliderDefaults.colors(
                    thumbColor = Lime, activeTrackColor = Lime, inactiveTrackColor = Line,
                    activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent
                )
            )
            Toggle("Stop Shorts at limit", "Leaves Shorts once you hit $limit", stopAtLimit) {
                stopAtLimit = it; Prefs.setStopAtLimit(c, it)
            }
        }
        Spacer(Modifier.height(14.dp))

        // Settings
        Card {
            Toggle("Block Instagram Reels", "Stories and DMs still work", blockReels) {
                blockReels = it; Prefs.setBlockReels(c, it)
            }
            Divider()
            Toggle("🧠 counter on YouTube", "Live count in the top-right corner", showCounter) {
                showCounter = it; Prefs.setShowCounter(c, it)
            }
        }
        Spacer(Modifier.height(14.dp))

        // Detective mode
        Card {
            Toggle("Detective mode", "Records what Instagram and YouTube show, to fix detection", detective) {
                detective = it; Prefs.setDetective(c, it)
            }
            AnimatedVisibility(detective) {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(
                        "Open Instagram Reels, then scroll 5 YouTube Shorts. Come back and tap Share report.",
                        color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Btn("Share report", Lime, Bg) { shareReport(c) }
                    Spacer(Modifier.height(8.dp))
                    Btn("Clear report", Line, Ink) {
                        Detective.clear(c)
                        Toast.makeText(c, "Report cleared", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        Btn("Reset today's count", CardC, Muted) {
            Prefs.resetToday(c); refresh++
        }
    }
}

private fun shareReport(c: Context) {
    val f = Detective.file(c)
    if (!f.exists()) {
        Toast.makeText(c, "No report yet. Open Instagram and YouTube first.", Toast.LENGTH_LONG).show()
        return
    }
    val text = f.readText()
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Unscroll detective report")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    c.startActivity(Intent.createChooser(send, "Share report"))
}

@Composable
private fun WeekChart(week: IntArray, limit: Int) {
    val max = maxOf(week.maxOrNull() ?: 0, limit, 1)
    val labels = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        val f = SimpleDateFormat("EEE", Locale.getDefault())
        List(7) { val s = f.format(cal.time).take(2); cal.add(Calendar.DAY_OF_YEAR, 1); s }
    }
    Row(
        Modifier.fillMaxWidth().height(130.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        week.forEachIndexed { i, v ->
            val frac by animateFloatAsState(v.toFloat() / max, tween(700), label = "bar$i")
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text("$v", color = if (i == 6) Ink else Muted, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .width(18.dp)
                        .height((90 * frac).dp.coerceAtLeast(4.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                v >= limit -> Red
                                i == 6 -> Lime
                                else -> Lime.copy(alpha = 0.35f)
                            }
                        )
                )
                Spacer(Modifier.height(6.dp))
                Text(labels[i], color = if (i == 6) Ink else Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Card(center: Boolean = false, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardC)
            .border1()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start
    ) { content() }
}

private fun Modifier.border1(): Modifier =
    this.then(Modifier.border(BorderStroke(1.dp, Line), RoundedCornerShape(22.dp)))

@Composable
private fun Divider() {
    Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp).background(Line))
}

@Composable
private fun Toggle(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(hint, color = Muted, fontSize = 13.sp)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Bg, checkedTrackColor = Lime,
                uncheckedThumbColor = Muted, uncheckedTrackColor = Line, uncheckedBorderColor = Line
            )
        )
    }
}

@Composable
private fun Btn(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
