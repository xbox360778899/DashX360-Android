package com.dashx360.android

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.dashx360.android.ui.theme.DashX360Theme
import java.io.File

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
            DashX360Theme {
                DashHome(sounds)
            }
        }
    }

    override fun onDestroy() {
        if (::sounds.isInitialized) sounds.release()
        super.onDestroy()
    }
}

private data class Tile(val title: String, val glyph: String, val color: Color)

private val tiles = listOf(
    Tile("Games", "▶", Color(0xFF107C10)),
    Tile("Music", "♫", Color(0xFF0078D7)),
    Tile("Video", "▣", Color(0xFFE81123)),
    Tile("Browser", "◎", Color(0xFFFF8C00)),
    Tile("Settings", "⚙", Color(0xFF6B2FB5)),
    Tile("Files", "▰", Color(0xFF008272))
)

@Composable
private fun DashHome(sounds: LauncherSounds) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var status by rememberSaveable { mutableStateOf("Ready") }
    var soundOn by remember { mutableStateOf(sounds.enabled) }
    val requesters = remember { List(tiles.size) { FocusRequester() } }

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
            status = "Sound: ${if (soundOn) "On" else "Off"}"
        } else {
            status = "${tile.title} selected"
        }
    }

    BackHandler {
        sounds.play(Sfx.BACK)
        status = "Back"
    }

    LaunchedEffect(Unit) {
        requesters[0].requestFocus()
        sounds.play(Sfx.BOOT)
    }

    Surface(color = Color(0xFF101010), modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionRight -> { moveTo(selected + 1); true }
                        Key.DirectionLeft -> { moveTo(selected - 1); true }
                        Key.DirectionDown -> { moveTo(selected + 3); true }
                        Key.DirectionUp -> { moveTo(selected - 3); true }
                        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { activate(selected); true }
                        Key.Back, Key.Escape -> { sounds.play(Sfx.BACK); status = "Back"; true }
                        else -> false
                    }
                }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("DASHX360", color = Color(0xFF63D471), fontSize = 28.sp)
                Spacer(Modifier.width(18.dp))
                Text("HOME", color = Color(0xFFB8C0C8), fontSize = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text("A simple, controller-first home screen", color = Color(0xFF858585), fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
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
            Text(status, color = Color(0xFFB8C0C8), fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp))
            Text("D-pad: navigate   A/Enter: open   B/Back: back", color = Color(0xFF666666), fontSize = 12.sp)
        }
    }
}

@Composable
private fun MetroTile(tile: Tile, requester: FocusRequester, focused: Boolean, sounds: LauncherSounds, onOpen: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = tile.color),
        border = if (focused) BorderStroke(3.dp, Color.White) else null,
        modifier = Modifier
            .height(142.dp)
            .focusRequester(requester)
            .focusable()
            .onFocusChanged { if (it.isFocused) sounds.play(Sfx.FOCUS) }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key in setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter)) {
                    onOpen(); true
                } else false
            }
    ) {
        Box(Modifier.fillMaxSize().padding(18.dp)) {
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(tile.glyph, color = Color.White, fontSize = 34.sp)
                Text(tile.title, color = Color.White, fontSize = 20.sp)
            }
        }
    }
}
