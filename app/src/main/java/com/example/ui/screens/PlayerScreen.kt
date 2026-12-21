package com.example.ui.screens

import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.auth.findActivity
import com.example.data.model.PlaybackRequest
import com.example.data.model.VideoQuality
import com.example.data.video.VideoSourceResolver
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WaveCrimson
import com.example.ui.theme.WaveCyan
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    preferredQualityCode: String,
    autoPlayNextEnabled: Boolean,
    onPersistProgress: (positionMs: Long, durationMs: Long, sourceUrl: String, quality: String, sessionMinutesDelta: Long) -> Unit,
    onPlayNextEpisode: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val defaultSourceIndex = remember(request.mediaId, request.episodeId, request.sources) {
        request.sources.indexOfFirst { it.primary }.takeIf { it >= 0 } ?: 0
    }
    var selectedSourceIndex by remember(request.mediaId, request.episodeId) {
        mutableIntStateOf(defaultSourceIndex)
    }
    var selectedQuality by remember(request.mediaId, preferredQualityCode) {
        mutableStateOf(VideoQuality.fromCode(preferredQualityCode))
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showVolumeSlider by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember(request.mediaId, request.episodeId) { mutableStateOf(true) }
    var currentPositionMs by remember(request.mediaId, request.episodeId) {
        mutableLongStateOf(request.resumePositionMs)
    }
    var durationMs by remember(request.mediaId, request.episodeId) { mutableLongStateOf(0L) }
    var bufferedMs by remember(request.mediaId, request.episodeId) { mutableLongStateOf(0L) }
    var isSeeking by remember(request.mediaId, request.episodeId) { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(1f) }
    var previousVolume by remember { mutableFloatStateOf(1f) }
    var errorMessage by remember(request.mediaId, request.episodeId) { mutableStateOf<String?>(null) }
    var resumedBannerText by remember(request.mediaId, request.episodeId) { mutableStateOf<String?>(null) }
    var nextCountdownSeconds by remember(request.mediaId, request.episodeId) { mutableIntStateOf(-1) }
    var watchedSecondsAccumulator by remember(request.mediaId, request.episodeId) { mutableLongStateOf(0L) }
    var reportedMinutes by remember(request.mediaId, request.episodeId) { mutableLongStateOf(0L) }
    var hasFlushedOnExit by remember { mutableStateOf(false) }
    var lastLoadedSourceIndex by remember(request.mediaId, request.episodeId) { mutableIntStateOf(-1) }

    val activeSource = request.sources.getOrNull(selectedSourceIndex) ?: request.sources.firstOrNull()
    val currentRequestState by rememberUpdatedState(request)
    val currentAutoPlayNextState by rememberUpdatedState(autoPlayNextEnabled)
    val currentActiveSourceState by rememberUpdatedState(activeSource)
    val currentQualityState by rememberUpdatedState(selectedQuality)
    val currentOnPersistProgress by rememberUpdatedState(onPersistProgress)
    val currentOnPlayNextEpisode by rememberUpdatedState(onPlayNextEpisode)
    val currentWatchedSecondsState by rememberUpdatedState(watchedSecondsAccumulator)
    val currentReportedMinutesState by rememberUpdatedState(reportedMinutes)

    val exoPlayer = remember(context) {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("CineWave/1.0 (Android Media3)")
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    fun applyQuality(quality: VideoQuality) {
        val params = exoPlayer.trackSelectionParameters.buildUpon()
        val maxH = quality.maxHeight
        if (maxH == null) {
            params.clearVideoSizeConstraints()
        } else {
            params.setMaxVideoSize(Int.MAX_VALUE, maxH)
        }
        exoPlayer.trackSelectionParameters = params.build()
    }

    fun loadSource(sourceIndex: Int, seekToMs: Long) {
        val src = request.sources.getOrNull(sourceIndex)
        if (src == null) {
            isBuffering = false
            errorMessage = "Aucune source vidéo disponible pour ce titre."
            controlsVisible = true
            return
        }
        errorMessage = null
        isBuffering = true
        nextCountdownSeconds = -1
        val mediaItem = VideoSourceResolver.buildMediaItem(src, request.title)
        exoPlayer.setMediaItem(mediaItem, seekToMs.coerceAtLeast(0L))
        applyQuality(selectedQuality)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun flushProgress(markExitFlush: Boolean = false) {
        val src = currentActiveSourceState ?: return
        if (currentRequestState.isPreview) return
        if (markExitFlush) hasFlushedOnExit = true
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val totalMins = currentWatchedSecondsState / 60L
        val delta = (totalMins - currentReportedMinutesState).coerceAtLeast(0L)
        if (delta > 0L) reportedMinutes += delta
        currentOnPersistProgress(pos, dur, src.url, currentQualityState.code, delta)
    }

    fun setFullscreenMode(enable: Boolean) {
        isFullscreen = enable
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (enable) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            setFullscreenMode(false)
        } else {
            flushProgress(markExitFlush = true)
            onClose()
        }
    }

    // Load initial / changed source or episode
    LaunchedEffect(request.mediaId, request.episodeId, selectedSourceIndex) {
        val isInitialEpisodeLoad = lastLoadedSourceIndex == -1
        val startPos = if (isInitialEpisodeLoad) {
            request.resumePositionMs
        } else {
            currentPositionMs
        }
        lastLoadedSourceIndex = selectedSourceIndex
        loadSource(selectedSourceIndex, startPos)
        if (isInitialEpisodeLoad && startPos > 5_000L && resumedBannerText == null) {
            resumedBannerText = "Reprise automatique à ${formatTime(startPos)}"
        }
    }

    LaunchedEffect(resumedBannerText) {
        if (resumedBannerText != null) {
            delay(3500L)
            resumedBannerText = null
        }
    }

    // Player listener & lifecycle cleanup
    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) flushProgress()
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorMessage = null
                }
                if (state == Player.STATE_ENDED) {
                    flushProgress()
                    val latestReq = currentRequestState
                    if (currentAutoPlayNextState && latestReq.nextEpisode != null && !latestReq.isPreview) {
                        nextCountdownSeconds = 6
                    } else {
                        controlsVisible = true
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = VideoSourceResolver.explainPlaybackError(error)
                controlsVisible = true
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    exoPlayer.pause()
                    if (!hasFlushedOnExit) flushProgress()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            if (!hasFlushedOnExit) flushProgress()
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Position ticker & periodic cloud progress save
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isSeeking) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val d = exoPlayer.duration
            if (d > 0L) durationMs = d
            if (exoPlayer.isPlaying) {
                watchedSecondsAccumulator++
                tick++
                if (tick >= 15) {
                    tick = 0
                    flushProgress()
                }
            }
            delay(1000L)
        }
    }

    // Auto-hide controls while playing
    LaunchedEffect(controlsVisible, isPlaying, showSettingsSheet, showVolumeSlider, errorMessage) {
        if (controlsVisible && isPlaying && !showSettingsSheet && !showVolumeSlider && errorMessage == null) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Auto-play next episode countdown
    LaunchedEffect(nextCountdownSeconds) {
        if (nextCountdownSeconds > 0) {
            delay(1000L)
            nextCountdownSeconds--
        } else if (nextCountdownSeconds == 0) {
            nextCountdownSeconds = -1
            flushProgress()
            currentOnPlayNextEpisode()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { controlsVisible = !controlsVisible }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player != exoPlayer) view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Spinner
        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp),
                color = WaveCrimson,
                strokeWidth = 4.dp
            )
        }

        // Auto-resume badge
        AnimatedVisibility(
            visible = resumedBannerText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VoidObsidian.copy(alpha = 0.85f)
            ) {
                Text(
                    text = resumedBannerText.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = WaveCyan,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.78f),
                            0.3f to Color.Black.copy(alpha = 0.25f),
                            0.7f to Color.Black.copy(alpha = 0.25f),
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            flushProgress(markExitFlush = true)
                            onClose()
                        },
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sourceInfo = activeSource?.let { "${it.format} · ${selectedQuality.code}" } ?: selectedQuality.code
                        val sub = listOfNotNull(request.subtitle, sourceInfo)
                            .joinToString(" • ")
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = WaveCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("player_quality_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Qualité et sources", tint = Color.White)
                    }
                }

                // Center Play / Pause / Skip Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    IconButton(
                        onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            currentPositionMs = target
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .background(VoidObsidian.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Reculer de 10 secondes", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .background(WaveCrimson.copy(alpha = 0.92f), CircleShape)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Lire",
                            tint = VoidObsidian,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val dur = exoPlayer.duration.coerceAtLeast(0L)
                            val target = if (dur > 0L) (exoPlayer.currentPosition + 10_000L).coerceAtMost(dur) else exoPlayer.currentPosition + 10_000L
                            exoPlayer.seekTo(target)
                            currentPositionMs = target
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .background(VoidObsidian.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Avancer de 10 secondes", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Bottom Bar (Seekbar + Time + Volume + Fullscreen + Next Ep)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (showVolumeSlider) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VoidObsidian.copy(alpha = 0.85f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = WaveCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Slider(
                                    value = volume,
                                    onValueChange = {
                                        volume = it
                                        exoPlayer.volume = it
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = WaveCyan,
                                        activeTrackColor = WaveCyan,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                    )
                                )
                                Text(
                                    "${(volume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.width(36.dp),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }

                    val safeMax = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = currentPositionMs.toFloat().coerceIn(0f, safeMax),
                        onValueChange = {
                            isSeeking = true
                            currentPositionMs = it.toLong()
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(currentPositionMs)
                            isSeeking = false
                        },
                        valueRange = 0f..safeMax,
                        colors = SliderDefaults.colors(
                            thumbColor = WaveCrimson,
                            activeTrackColor = WaveCrimson,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_seek_bar")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatTime(currentPositionMs)} / ${formatTime(durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (request.nextEpisode != null) {
                                IconButton(
                                    onClick = {
                                        flushProgress()
                                        onPlayNextEpisode()
                                    },
                                    modifier = Modifier.testTag("player_next_episode_button")
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Épisode suivant", tint = WaveCyan)
                                }
                            }
                            IconButton(
                                onClick = {
                                    showVolumeSlider = !showVolumeSlider
                                },
                                modifier = Modifier.testTag("player_volume_button")
                            ) {
                                Icon(
                                    imageVector = if (volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Réglage du volume",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (volume > 0.01f) {
                                        previousVolume = volume
                                        volume = 0f
                                        exoPlayer.volume = 0f
                                    } else {
                                        volume = previousVolume.coerceAtLeast(0.5f)
                                        exoPlayer.volume = volume
                                    }
                                }
                            ) {
                                Text(
                                    text = if (volume <= 0.01f) "OFF" else "ON",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (volume <= 0.01f) WaveCrimson else WaveCyan
                                )
                            }
                            IconButton(
                                onClick = { setFullscreenMode(!isFullscreen) },
                                modifier = Modifier.testTag("player_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = if (isFullscreen) "Quitter plein écran" else "Plein écran",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Next Episode Countdown Card
        if (nextCountdownSeconds > 0 && request.nextEpisode != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ElevatedCard.copy(alpha = 0.96f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        "Épisode suivant dans ${nextCountdownSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaveCyan
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${request.nextEpisode.codeLabel} · ${request.nextEpisode.title}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { nextCountdownSeconds = -1 }, modifier = Modifier.height(48.dp)) {
                            Text("Annuler", color = Color.White)
                        }
                        Button(
                            onClick = {
                                nextCountdownSeconds = -1
                                flushProgress()
                                onPlayNextEpisode()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WaveCrimson,
                                contentColor = VoidObsidian
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Lancer")
                        }
                    }
                }
            }
        }

        // Friendly French Error Overlay
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidObsidian.copy(alpha = 0.92f))
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = WaveCrimson,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Erreur de lecture",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (request.sources.isNotEmpty()) {
                            Button(
                                onClick = { loadSource(selectedSourceIndex, currentPositionMs) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WaveCrimson,
                                    contentColor = VoidObsidian
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Réessayer")
                            }
                        }
                        if (request.sources.size > 1) {
                            OutlinedButton(
                                onClick = {
                                    val nextIdx = (selectedSourceIndex + 1) % request.sources.size
                                    selectedSourceIndex = nextIdx
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Autre source", color = WaveCyan)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                hasFlushedOnExit = true
                                onClose()
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Fermer", color = Color.White)
                        }
                    }
                }
            }
        }

        // Quality & Sources Bottom Sheet
        if (showSettingsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showSettingsSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ElevatedCard
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text("Qualité vidéo", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    VideoQuality.entries.forEach { q ->
                        val active = selectedQuality == q
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) WaveCrimson.copy(alpha = 0.2f) else GlassSurface.copy(alpha = 0.4f))
                                .clickable {
                                    selectedQuality = q
                                    applyQuality(q)
                                    showSettingsSheet = false
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(q.labelFr, color = if (active) Color.White else TextSecondary, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            if (active) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WaveCrimson)
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Sources vidéo (${request.sources.size})", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    request.sources.forEachIndexed { idx, src ->
                        val active = idx == selectedSourceIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) WaveCyan.copy(alpha = 0.18f) else GlassSurface.copy(alpha = 0.4f))
                                .clickable {
                                    if (idx != selectedSourceIndex) {
                                        selectedSourceIndex = idx
                                    }
                                    showSettingsSheet = false
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.label, color = Color.White, style = MaterialTheme.typography.titleSmall)
                                Text("${src.format} · ${src.quality}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            if (active) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WaveCyan)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
