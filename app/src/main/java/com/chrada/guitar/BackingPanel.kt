package com.chrada.guitar

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

internal data class Track(
    val file: String, val title: String, val titlePl: String, val bpm: Int, val key: String, val mode: String,
    val bars: Int, val beats: Int,
) {
    fun label(polish: Boolean) = if (polish) titlePl else title
}

internal fun readBackingCatalog(assets: AssetManager): List<Track> {
    val json = JSONObject(assets.open("backing/catalog.json").bufferedReader().use { it.readText() })
    check(json.getInt("version") == 1)
    val tracks = json.getJSONArray("tracks")
    return List(tracks.length()) {
        val item = tracks.getJSONObject(it)
        val file = item.getString("file")
        check(file.matches(Regex("jam_[0-9]{2}_[0-9]{2}\\.ogg")))
        Track(file, item.getString("title"), item.getString("title_pl"), item.getInt("bpm"),
            item.getString("key"), item.getString("mode"), item.getInt("bars"), item.getInt("beats_per_bar"))
    }.also { catalog -> check(catalog.map(Track::file).distinct().size == catalog.size) }
}

internal class BackingPlayer(private val assets: AssetManager) {
    private var player: MediaPlayer? = null
    var current by mutableStateOf<Track?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf(false)
        private set
    var looping by mutableStateOf(true)
        private set
    var volume by mutableFloatStateOf(0.48f)
        private set

    fun setLoop(value: Boolean) {
        looping = value
        if (!loading) player?.isLooping = value
    }

    fun changeVolume(value: Float) {
        volume = value
        if (!loading) player?.setVolume(value, value)
    }

    fun start(track: Track) {
        stop()
        error = false
        current = track
        loading = true
        val media = MediaPlayer()
        player = media
        try {
            media.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            assets.openFd("backing/${track.file}").use { file ->
                media.setDataSource(file.fileDescriptor, file.startOffset, file.length)
            }
            media.setOnPreparedListener {
                if (player === media) {
                    media.isLooping = looping
                    media.setVolume(volume, volume)
                    media.start()
                    loading = false
                }
            }
            media.setOnCompletionListener { if (player === media) stop() }
            media.setOnErrorListener { _, _, _ ->
                if (player === media) {
                    stop()
                    error = true
                }
                true
            }
            media.prepareAsync()
        } catch (_: java.io.IOException) {
            stop()
            error = true
        } catch (_: IllegalStateException) {
            stop()
            error = true
        }
    }

    fun stop() {
        player?.release()
        player = null
        current = null
        loading = false
    }
}

@Composable
internal fun BackingPanel(audioReady: Boolean, player: BackingPlayer) {
    val assets = LocalContext.current.assets
    val polish = LocalConfiguration.current.locales[0].language == "pl"
    var tracks by remember { mutableStateOf<List<Track>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var key by rememberSaveable { mutableIntStateOf(0) }
    var pace by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(assets) {
        tracks = withContext(Dispatchers.IO) { runCatching { readBackingCatalog(assets) }.getOrNull() }
        failed = tracks == null
    }
    val choices = tracks?.filter { track ->
        (key == 0 || PitchNames[key - 1] == track.key) && when (pace) {
            1 -> track.bpm < 90
            2 -> track.bpm in 90..119
            3 -> track.bpm >= 120
            else -> true
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        player.current?.let { active ->
            Surface(
                Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(active.label(polish), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(player::stop) { Text(stringResource(R.string.stop)) }
                    }
                    if (player.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().testTag("backing-tracks"), contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                StudioCard {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val keys = listOf(stringResource(R.string.all_keys)) + PitchNames
                        Choice(keys[key], keys) { key = it }
                        val speeds = listOf(R.string.all_tempos, R.string.slow_tempos, R.string.mid_tempos, R.string.fast_tempos)
                            .map { stringResource(it) }
                        Choice(speeds[pace], speeds) { pace = it }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.backing_volume, (player.volume * 100).roundToInt()))
                            Slider(player.volume, player::changeVolume)
                        }
                        Column {
                            val loopLabel = stringResource(R.string.loop)
                            Text(loopLabel)
                            Switch(player.looping, player::setLoop, Modifier.semantics { contentDescription = loopLabel })
                        }
                    }
                    if (failed || player.error) Text(stringResource(R.string.backing_error), color = MaterialTheme.colorScheme.error)
                }
            }
            if (choices == null && !failed) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (choices?.isEmpty() == true) item { Text(stringResource(R.string.no_tracks)) }
            if (choices != null) {
                items(choices, key = Track::file) { track ->
                    ListItem(
                        headlineContent = { Text(track.label(polish)) },
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                        colors = ListItemDefaults.colors(containerColor = if (track == player.current)
                            MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
                        supportingContent = {
                            val mode = if (polish) when (track.mode) {
                                "major" -> "dur"
                                "minor" -> "moll"
                                "Dorian" -> "dorycka"
                                "Lydian" -> "lidyjska"
                                "Mixolydian" -> "miksolidyjska"
                                else -> track.mode
                            } else track.mode
                            Text(stringResource(R.string.track_info, "${track.key} $mode",
                                track.bpm, track.bars, track.beats, if (track.beats == 6) 8 else 4))
                        },
                        trailingContent = {
                            TextButton({ player.start(track) }, enabled = audioReady && track != player.current) {
                                Text(stringResource(R.string.play))
                            }
                        }
                    )
                }
            }
        }
    }
}
