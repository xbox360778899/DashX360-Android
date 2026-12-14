package com.dashx360.android

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.dashx360.android.ui.theme.DashX360Theme
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private enum class Sfx(val file: String) {
    FOCUS("sfx_focus.wav"), OPEN("sfx_open.wav"), BACK("sfx_back.wav"), BOOT("sfx_boot.wav")
}

private class LauncherSounds(context: Context) {
    private val preferences = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    private val pool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val loaded = mutableMapOf<Sfx, Int>()
    var enabled: Boolean
        get() = preferences.getBoolean("sound_enabled", true)
        set(value) { preferences.edit().putBoolean("sound_enabled", value).apply() }

    init {
        Sfx.entries.forEach { effect ->
            val privateFile = File(context.filesDir, "private_sfx/${effect.file}")
            val id = if (privateFile.isFile) {
                privateFile.inputStream().use { pool.load(it.fd, 0, it.channel.size(), 1) }
            } else {
                val resource = context.resources.openRawResourceFd(
                    context.resources.getIdentifier(effect.file.substringBefore('.'), "raw", context.packageName)
                )
                resource.use { pool.load(it.fileDescriptor, it.startOffset, it.length, 1) }
            }
            loaded[effect] = id
        }
    }

    fun play(effect: Sfx) {
        if (enabled) loaded[effect]?.let { pool.play(it, 0.55f, 0.55f, 1, 0, 1f) }
    }

    fun release() = pool.release()
}

class MainActivity : ComponentActivity() {
    private lateinit var sounds: LauncherSounds

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        sounds = LauncherSounds(this)
        setContent {
            DashX360Theme { DashHome(sounds, this@MainActivity) }
        }
    }

    override fun onDestroy() {
        if (::sounds.isInitialized) sounds.release()
        super.onDestroy()
    }
}

private data class Tile(val title: String, val color: Color)

private val tiles = listOf(
    Tile("Games", Color(0xFF107C10)),
    Tile("Music", Color(0xFF0078D7)),
    Tile("Video", Color(0xFFE81123)),
    Tile("Browser", Color(0xFFFF8C00)),
    Tile("Settings", Color(0xFF6B2FB5)),
    Tile("Files", Color(0xFF008272))
)

private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM")

@Composable
private fun DashHome(sounds: LauncherSounds, context: Context) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var status by rememberSaveable { mutableStateOf("Ready") }
    var soundOn by remember { mutableStateOf(sounds.enabled) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val requesters = remember { List(tiles.size) { FocusRequester() } }
    val privateBackground = remember(context) { loadPrivateBackground(context) }

    LaunchedEffect(Unit) {
        requesters[0].requestFocus()
        sounds.play(Sfx.BOOT)
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    fun moveTo(index: Int) {
        val next = index.coerceIn(0, tiles.lastIndex)
        selected = next
        requesters[next].requestFocus()
    }

    fun activate(index: Int) {
        val tile = tiles[index]
        sounds.play(Sfx.OPEN)
        if (tile.title == "Settings") {
            soundOn = !soundOn
            sounds.enabled = soundOn
            status = "Settings  •  Sound: ${if (soundOn) "On" else "Off"}"
        } else {
            status = "${tile.title} selected"
        }
    }

    BackHandler {
        sounds.play(Sfx.BACK)
        status = "Back"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0B0B))) {
        if (privateBackground != null) {
            androidx.compose.foundation.Image(
                bitmap = privateBackground,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.20f,
                modifier = Modifier.fillMaxSize()
            )
        }
        val columns = if (maxWidth < 600.dp) 2 else 3
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC0B0B0B))
                .padding(start = 18.dp, top = 18.dp, end = 28.dp, bottom = 18.dp)
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionRight -> { moveTo(selected + 1); true }
                        Key.DirectionLeft -> { moveTo(selected - 1); true }
                        Key.DirectionDown -> { moveTo(selected + columns); true }
                        Key.DirectionUp -> { moveTo(selected - columns); true }
                        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { activate(selected); true }
                        Key.Back, Key.Escape -> { sounds.play(Sfx.BACK); status = "Back"; true }
                        else -> false
                    }
                }
        ) {
            BladeRail()
            Spacer(Modifier.width(22.dp))
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("DASHX360", color = Color(0xFF63D471), fontSize = 27.sp)
                    Spacer(Modifier.width(18.dp))
                    Text("HOME", color = Color(0xFFD7D7D7), fontSize = 15.sp)
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(now.format(clockFormatter), color = Color.White, fontSize = 18.sp)
                        Text(now.format(dateFormatter), color = Color(0xFF8D8D8D), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("MY DASHBOARD", color = Color.White, fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Text("6 tiles  •  controller ready", color = Color(0xFF8D8D8D), fontSize = 12.sp)
                }
                Spacer(Modifier.height(16.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(tiles) { index, tile ->
                        MetroTile(tile, requesters[index], index == selected, sounds) {
                            selected = index
                            activate(index)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(status, color = Color(0xFFD7D7D7), fontSize = 14.sp)
                Spacer(Modifier.height(5.dp))
                Text("D-pad: navigate    A/Enter: open    B/Back: back", color = Color(0xFF777777), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun BladeRail() {
    Column(
        modifier = Modifier.width(78.dp).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("DX", color = Color(0xFF63D471), fontSize = 25.sp)
        Spacer(Modifier.height(28.dp))
        RailLabel("HOME", true)
        RailLabel("MEDIA", false)
        RailLabel("SYSTEM", false)
        Spacer(Modifier.weight(1f))
        Text("v1.0", color = Color(0xFF666666), fontSize = 11.sp)
    }
}

@Composable
private fun RailLabel(label: String, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 10.dp)) {
        Box(Modifier.width(if (active) 42.dp else 2.dp).height(3.dp).background(if (active) Color(0xFF63D471) else Color.Transparent))
        Spacer(Modifier.height(5.dp))
        Text(label, color = if (active) Color.White else Color(0xFF777777), fontSize = 10.sp)
    }
}

@Composable
private fun MetroTile(tile: Tile, requester: FocusRequester, focused: Boolean, sounds: LauncherSounds, onOpen: () -> Unit) {
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(130), label = "tileScale")
    Card(
        colors = CardDefaults.cardColors(containerColor = tile.color),
        border = if (focused) BorderStroke(3.dp, Color.White) else BorderStroke(1.dp, Color(0x22000000)),
        modifier = Modifier
            .fillMaxWidth()
            .height(154.dp)
            .scale(scale)
            .focusRequester(requester)
            .focusable()
            .onFocusChanged { if (it.isFocused) sounds.play(Sfx.FOCUS) }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key in setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter)) {
                    onOpen()
                    true
                } else false
            }
    ) {
        Box(Modifier.fillMaxSize().padding(17.dp)) {
            MetroIcon(tile.title, Modifier.size(46.dp).align(Alignment.TopStart))
            Text(
                text = tile.title,
                color = Color.White,
                fontSize = 16.sp,
                maxLines = 2,
                softWrap = true,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

@Composable
private fun MetroIcon(title: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val white = Color.White
        val stroke = Stroke(width = size.minDimension * 0.075f)
        when (title) {
            "Games" -> {
                drawRoundRect(white, Offset(size.width * 0.08f, size.height * 0.20f), Size(size.width * 0.84f, size.height * 0.62f), CornerRadius(size.width * 0.10f), style = stroke)
                drawLine(white, Offset(center.x - size.width * 0.22f, center.y), Offset(center.x + size.width * 0.04f, center.y), stroke.width)
                drawLine(white, Offset(center.x - size.width * 0.09f, center.y - size.height * 0.13f), Offset(center.x - size.width * 0.09f, center.y + size.height * 0.13f), stroke.width)
                drawCircle(white, size.width * 0.055f, Offset(size.width * 0.69f, size.height * 0.42f))
                drawCircle(white, size.width * 0.055f, Offset(size.width * 0.78f, size.height * 0.52f))
            }
            "Music" -> {
                drawLine(white, Offset(size.width * 0.68f, size.height * 0.16f), Offset(size.width * 0.68f, size.height * 0.67f), stroke.width)
                drawLine(white, Offset(size.width * 0.68f, size.height * 0.18f), Offset(size.width * 0.32f, size.height * 0.29f), stroke.width)
                drawCircle(white, size.width * 0.14f, Offset(size.width * 0.28f, size.height * 0.72f), style = stroke)
                drawCircle(white, size.width * 0.14f, Offset(size.width * 0.68f, size.height * 0.70f), style = stroke)
            }
            "Video" -> {
                drawRoundRect(white, Offset(size.width * 0.08f, size.height * 0.18f), Size(size.width * 0.80f, size.height * 0.64f), CornerRadius(size.width * 0.08f), style = stroke)
                val triangle = Path().apply {
                    moveTo(size.width * 0.42f, size.height * 0.34f)
                    lineTo(size.width * 0.42f, size.height * 0.66f)
                    lineTo(size.width * 0.67f, size.height * 0.50f)
                    close()
                }
                drawPath(triangle, white)
            }
            "Browser" -> {
                drawCircle(white, size.minDimension * 0.35f, center, style = stroke)
                drawLine(white, Offset(center.x - size.width * 0.33f, center.y), Offset(center.x + size.width * 0.33f, center.y), stroke.width)
                drawOval(white, Offset(center.x - size.width * 0.18f, center.y - size.height * 0.35f), Size(size.width * 0.36f, size.height * 0.70f), style = stroke)
            }
            "Settings" -> {
                drawCircle(white, size.minDimension * 0.23f, center, style = stroke)
                drawCircle(white, size.minDimension * 0.07f, center)
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0)
                    val x1 = center.x + kotlin.math.cos(angle).toFloat() * size.minDimension * 0.29f
                    val y1 = center.y + kotlin.math.sin(angle).toFloat() * size.minDimension * 0.29f
                    val x2 = center.x + kotlin.math.cos(angle).toFloat() * size.minDimension * 0.40f
                    val y2 = center.y + kotlin.math.sin(angle).toFloat() * size.minDimension * 0.40f
                    drawLine(white, Offset(x1, y1), Offset(x2, y2), stroke.width)
                }
            }
            else -> {
                drawRoundRect(white, Offset(size.width * 0.08f, size.height * 0.27f), Size(size.width * 0.86f, size.height * 0.47f), CornerRadius(size.width * 0.07f), style = stroke)
                drawLine(white, Offset(size.width * 0.08f, size.height * 0.34f), Offset(size.width * 0.34f, size.height * 0.12f), stroke.width)
                drawLine(white, Offset(size.width * 0.34f, size.height * 0.12f), Offset(size.width * 0.58f, size.height * 0.12f), stroke.width)
            }
        }
    }
}

private fun loadPrivateBackground(context: Context): ImageBitmap? {
    val directory = File(context.filesDir, "private_bg")
    val candidates = listOf("background.png", "background.jpg", "background.jpeg")
    val file = candidates.asSequence().map { File(directory, it) }.firstOrNull(File::isFile) ?: return null
    return BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
}
