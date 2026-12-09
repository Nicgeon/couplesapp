package de.nicgeon.couplesapp.goodnews

import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import java.io.File

/**
 * Spielt eine geladene Story ab (lokale Datei, nie direkt vom Server). Sie startet erst nach einem Tippen (kein Autoplay, kein unerwarteter Ton),
 * ein Tippen hält an und spielt weiter; am Ende meldet [onEnded], damit wieder das Standbild steht.
 */
@Composable
internal fun StoryPlayer(file: File, from: String, onEnded: () -> Unit) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(true) }
    var ratio by remember { mutableFloatStateOf(9f / 16f) }
    val player = remember(file) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(file)))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying || player.playWhenReady && player.playbackState == Player.STATE_BUFFERING }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) onEnded() }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    val label = if (playing) t(R.string.goodnews_story_pause) else t(R.string.goodnews_story_play, from)
    Box(
        Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(24.dp)).background(Color.Black)
            .clickable(role = Role.Button, onClickLabel = label) { if (player.isPlaying) player.pause() else player.play() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
            modifier = Modifier.aspectRatio(ratio.coerceIn(0.3f, 3f), matchHeightConstraintsFirst = ratio < 1f)
        )
        if (!playing) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(36.dp)) }
        } else Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(40.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(22.dp)) }
        }
    }
}
