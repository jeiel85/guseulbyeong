package com.jeiel85.guseulbyeong.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.guseulbyeong.core.Shelf
import com.jeiel85.guseulbyeong.core.Sorting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("shelf", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val sorting = remember(number) { Sorting(Shelf(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) PLACES[0] else sorting.shelf.place
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (sorting.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(sorting, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("shelf", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("제자리를 찾으니 마음도 가지런해요.", "한 알씩 옮기면 돼요.", "빈 병 하나가 큰 도움이 돼요.", "섞였던 것도 결국 모여요.", "오늘도 한 칸, 말끔히 정리했어요.")

private class Fly(var at: Offset, val speed: Offset, var life: Float, val size: Float, val beat: Float)
/** A bead on its way from one jar to another. */
private class Hop(val colour: Int, val from: Offset, val to: Offset, val into: Int, var done: Float = 0f)

@Composable
private fun Play(sorting: Sorting, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val shelf = sorting.shelf; val place = shelf.place
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(sorting.done) }
    // The jar whose top bead is held up, and how far up it has come.
    var pick by remember { mutableIntStateOf(-1) }
    var lift by remember { mutableFloatStateOf(0f) }
    var full by remember { mutableIntStateOf((0 until sorting.count).count { Shelf.full(sorting.jar(it)) }) }
    val hops = remember { ArrayList<Hop>() }
    val flies = remember { ArrayList<Fly>() }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 20 * px
        val area = if (wide) Rect(gap, bar, w * .58f, h - bar) else Rect(gap, bar + gap, w - gap, h - 210 * px)
        // A split screen can be lower than the bars; the jars are then small, never of no size.
        val rack = Rack(sorting.count, area.center, area.width.coerceAtLeast(1f), area.height.coerceAtLeast(1f), 96 * px)

        /** What follows a move that has just been made, with the bead flying from [from]. */
        fun changed(from: Offset?) {
            version++; save(sorting.log)
            val move = sorting.last
            // A bead still on its way has landed as far as the jars are concerned; without this, taking the move back would hide another bead.
            hops.clear()
            if (from != null && move != null) hops += Hop(sorting.jar(move.second).last(), from, rack.bead(move.second, sorting.jar(move.second).size - 1), move.second)
            pick = -1
            val now = (0 until sorting.count).count { Shelf.full(sorting.jar(it)) }
            if (now > full) { sound.place(now); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } else sound.tok(if (from != null) .28f else .18f)
            full = now
            if (sorting.done && !finished) { finished = true; sound.bowl(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        }

        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t; time += dt
                lift += (1f - lift) * (dt * 14f).coerceAtMost(1f)
                hops.removeAll { it.done += dt / .24f; it.done >= 1f }
                flies.removeAll { f -> f.at += f.speed * dt; f.life -= dt * .14f; f.life <= 0 }
                if (finished && flies.size < 26 && Random.nextFloat() < dt * 5) flies += Fly(Offset(Random.nextFloat() * w, h * (.2f + Random.nextFloat() * .6f)), Offset((Random.nextFloat() - .5f) * 30 * px, -(8 + Random.nextFloat() * 22) * px), 1f, (1.6f + Random.nextFloat() * 2) * px, Random.nextFloat() * 6f)
            }
        }

        val told = when { version < 0 -> ""; finished -> "${shelf.number}번째 선반, 구슬을 모두 모았어요"; else -> "병 ${sorting.count}개 중 ${full}개를 채웠어요. ${sorting.moves}번 옮겼어요" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (finished) return@awaitEachGesture
                down.consume(); var far = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) far = true
                    change.consume()
                    if (!change.pressed) break
                }
                if (far) return@awaitEachGesture
                val jar = rack.jarAt(down.position); val held = pick
                when {
                    jar == null || jar == held -> pick = -1
                    held >= 0 && sorting.move(held, jar) -> changed(rack.above(held))
                    // Another jar that takes no bead of this colour: its own top bead is held up instead.
                    sorting.jar(jar).isNotEmpty() -> { pick = jar; lift = 0f; sound.tok(.16f) }
                    else -> pick = -1
                }
            }
        }) {
            time; version
            for (i in 0 until sorting.count) {
                val beads = sorting.jar(i); val away = hops.count { it.into == i }
                jar(rack.foot(i), rack.bead, place.ink, Shelf.full(beads) && away == 0, i == pick)
                for (k in 0 until beads.size - away) {
                    val rest = rack.bead(i, k)
                    bead(beads[k], if (i == pick && k == beads.lastIndex) rest + (rack.above(i) - rest) * lift else rest, rack.bead)
                }
            }
            // Up out of one jar, across, and down into the other.
            for (hop in hops) { val p = hop.done; val ease = p * p * (3 - 2 * p); bead(hop.colour, Offset(hop.from.x + (hop.to.x - hop.from.x) * ease, hop.from.y + (hop.to.y - hop.from.y) * ease * ease - rack.bead * .5f * sin(p * 3.14159f)), rack.bead) }
            for (f in flies) { val a = (f.life * 3).coerceAtMost(1f) * (.5f + .5f * sin(time * 4f + f.beat)); drawCircle(Color(0xFFFFD98A).copy(alpha = .25f * a), f.size * 3.2f, f.at); drawCircle(Color(0xFFFFF6DC).copy(alpha = a), f.size, f.at) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${shelf.number}번째 선반", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = place.ink)
            Text(if (version >= 0) "${place.name} · ${sorting.moves}번" else "", Modifier.weight(1f).padding(start = 10.dp), color = place.ink)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", place.ink, setSound)
            Tool(Icons.Outlined.GridView, "정리한 선반 보기", place.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (shelf.number < 3) "병을 눌러 구슬을 들고, 옮길 병을 눌러 주세요" else if (shelf.number < 6) "같은 빛깔 위나 빈 병에만 놓을 수 있어요" else "", Modifier.weight(1f).padding(start = 4.dp), color = place.ink)
            Tool(Icons.AutoMirrored.Outlined.Undo, "한 번 되돌리기", place.ink) { if (sorting.undo()) changed(null) }
            Tool(Icons.Outlined.Lightbulb, "한 알 옮겨 주기", place.ink) {
                val before = sorting.moves; val held = pick
                if (sorting.hint()) changed(sorting.last?.takeIf { sorting.moves > before }?.let { (from, _) -> if (from == held) rack.above(from) else rack.bead(from, sorting.jar(from).size) })
            }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("구슬 ${shelf.colours}빛깔을\n모두 모았어요", color = place.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[shelf.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = place.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(place.ink, place.ground)) { Text("다음 선반으로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Place, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 정리한 선반이\n없어요" else "가지런한 선반\n${done}칸", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Shelf, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Shelf(i).let { it to portrait(it) } } }
            val light = card?.first?.place ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 선반" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Place) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
