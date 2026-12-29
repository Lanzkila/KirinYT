package com.kirinyt.app.ui.player

import android.content.ComponentName
import android.media.AudioManager
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.common.util.concurrent.ListenableFuture
import com.kirinyt.app.R
import com.kirinyt.app.services.KirinPlayerService

class KirinPlayerActivity : AppCompatActivity() {
    private lateinit var playerView: PlayerView
    private lateinit var playerToolbar: MaterialToolbar
    private lateinit var playerContainer: android.widget.FrameLayout
    private lateinit var playerChromeView: ComposeView
    private lateinit var nowPlaying: TextView
    private lateinit var queueSummary: TextView
    private lateinit var queueList: RecyclerView
    private lateinit var controls: android.view.View
    private lateinit var shuffleButton: MaterialButton
    private lateinit var repeatButton: MaterialButton
    private lateinit var speedButton: MaterialButton
    private lateinit var pictureInPictureButton: MaterialButton

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingItems: List<MediaItem>? = null
    private lateinit var queueAdapter: PlayerQueueAdapter
    private var appliedOrientation: Int = Configuration.ORIENTATION_UNDEFINED
    private var resizeModeIndex = 0
    private var playerFullscreen = false
    private var playerControlsLocked = false
    private var normalPlayerContainerParams: ViewGroup.LayoutParams? = null
    private var normalSystemUiVisibility: Int? = null

    private var composeShuffleEnabled by mutableStateOf(false)
    private var composeRepeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
    private var composePlaybackSpeed by mutableStateOf(1f)
    private var composeResizeMode by mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    private var composeControlsLocked by mutableStateOf(false)

    private var composeController by mutableStateOf<MediaController?>(null)
    private var selectedPlayerStyle by mutableStateOf(PlayerStyle.STORYBOARD)

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            refreshPlayerUi()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            refreshPlayerUi()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            refreshPlayerUi()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            refreshPlayerUi()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            refreshPlayerUi()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            refreshPlayerUi()
        }
    }

    private val openSubtitleLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> attachExternalSubtitle(uri) }

    private val openFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val items = uris.mapNotNull(::createMediaItem)
        if (items.isEmpty()) {
            Toast.makeText(this, R.string.player_no_supported_files, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        appendQueue(items)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appliedOrientation = resources.configuration.orientation
        playerFullscreen = savedInstanceState?.getBoolean("player_fullscreen", false) == true
        playerControlsLocked = savedInstanceState?.getBoolean("player_controls_locked", false) == true
        resizeModeIndex = getPreferences(MODE_PRIVATE).getInt("player_resize_mode", 0).coerceIn(0, 2)
        setContentView(R.layout.activity_kirin_player)

        playerView = findViewById(R.id.player_view)
        playerToolbar = findViewById(R.id.player_toolbar)
        playerContainer = findViewById(R.id.player_container)
        composeResizeMode = resizeModeForIndex(resizeModeIndex)
        playerView.resizeMode = composeResizeMode
        playerChromeView = findViewById(R.id.player_chrome)
        nowPlaying = findViewById(R.id.player_now_playing)
        queueSummary = findViewById(R.id.player_queue_summary)
        queueList = findViewById(R.id.player_queue_list)
        controls = findViewById(R.id.player_controls)
        (controls.parent as? View)?.isVisible = false
        shuffleButton = findViewById(R.id.player_shuffle)
        repeatButton = findViewById(R.id.player_repeat)
        speedButton = findViewById(R.id.player_speed)
        pictureInPictureButton = findViewById(R.id.player_pip)

        selectedPlayerStyle = PlayerStyleStore.load(this)
        playerView.useController = false
        playerChromeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        playerChromeView.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    KirinPlayerChrome(
                        player = composeController,
                        style = selectedPlayerStyle,
                        shuffleEnabled = composeShuffleEnabled,
                        repeatMode = composeRepeatMode,
                        playbackSpeed = composePlaybackSpeed,
                        resizeMode = composeResizeMode,
                        locked = composeControlsLocked,
                        onBack = { finish() },
                        onPrevious = { skipToPreviousItem() },
                        onNext = { skipToNextItem() },
                        onToggleShuffle = { toggleShuffle() },
                        onToggleRepeat = { toggleRepeat() },
                        onAudioTracks = { showAudioTrackPicker() },
                        onSubtitles = { showSubtitleOptions() },
                        onResize = { cycleResizeMode() },
                        onQueue = { showQueueDialog() },
                        onAddFiles = { openFilesLauncher.launch(arrayOf("audio/*", "video/*")) },
                        onPictureInPicture = { enterPictureInPictureIfSupported() },
                        onFullscreen = { togglePlayerFullscreen() },
                        onPlayerStyle = { showPlayerStyleDialog() },
                        onLockChanged = { setPlayerControlsLocked(it) },
                        onSpeedChanged = { setPlaybackSpeed(it) },
                        onVolumeChanged = { controller?.volume = it.coerceIn(0f, 1f) },
                    )
                }
            }
        }

        playerToolbar.setNavigationOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.player_add_files).setOnClickListener {
            openFilesLauncher.launch(arrayOf("audio/*", "video/*"))
        }
        shuffleButton.setOnClickListener { toggleShuffle() }
        repeatButton.setOnClickListener { toggleRepeat() }
        speedButton.setOnClickListener { showPlaybackSpeeds() }
        pictureInPictureButton.setOnClickListener { enterPictureInPictureIfSupported() }

        queueAdapter = PlayerQueueAdapter { position ->
            controller?.let { player ->
                if (position in 0 until player.mediaItemCount) {
                    player.seekToDefaultPosition(position)
                    player.playWhenReady = true
                }
            }
        }
        queueList.layoutManager = LinearLayoutManager(this)
        queueList.adapter = queueAdapter

        val incomingUri = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && incomingUri != null) {
            createMediaItem(incomingUri)?.let { pendingItems = listOf(it) }
        }

        connectController()
        playerContainer.post { applyPlayerChromeVisibility() }
    }

    override fun onResume() {
        super.onResume()
        selectedPlayerStyle = PlayerStyleStore.load(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation != appliedOrientation) {
            appliedOrientation = newConfig.orientation
            // Re-inflate so Android can select layout-land; the MediaSession keeps playback alive.
            recreate()
        }
    }

    private fun connectController() {
        val token = SessionToken(this, ComponentName(this, KirinPlayerService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (isFinishing || isDestroyed) return@addListener
            runCatching { future.get() }
                .onSuccess { mediaController ->
                    controller = mediaController
                    composeController = mediaController
                    playerView.player = mediaController
                    mediaController.addListener(playerListener)
                    pendingItems?.let {
                        pendingItems = null
                        replaceQueue(it)
                    }
                    refreshPlayerUi()
                }
                .onFailure {
                    Toast.makeText(
                        this,
                        getString(R.string.player_connection_failed, it.message.orEmpty()),
                        Toast.LENGTH_LONG
                    ).show()
                }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun createMediaItem(uri: Uri): MediaItem? {
        val mimeType = contentResolver.getType(uri)
            ?: intent?.type?.takeIf { intent?.data == uri }
            ?: return null
        val isVideo = mimeType.startsWith("video/")
        if (!isVideo && !mimeType.startsWith("audio/")) return null

        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val title = queryDisplayName(uri)
        val mediaType = if (isVideo) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setMediaType(mediaType)
            .build()

        return MediaItem.Builder()
            .setMediaId(uri.toString())
            .setUri(uri)
            .setMimeType(mimeType)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun queryDisplayName(uri: Uri): String {
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameColumn >= 0 && cursor.moveToFirst()) {
                cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: getString(R.string.player_unknown_track)
    }

    private fun replaceQueue(items: List<MediaItem>) {
        val activePlayer = controller
        if (activePlayer == null) {
            pendingItems = items
            return
        }
        activePlayer.setMediaItems(items, 0, C.TIME_UNSET)
        activePlayer.prepare()
        activePlayer.play()
        refreshPlayerUi()
    }

    private fun appendQueue(items: List<MediaItem>) {
        val activePlayer = controller
        if (activePlayer == null) {
            pendingItems = (pendingItems.orEmpty() + items)
            return
        }
        if (activePlayer.mediaItemCount == 0) {
            replaceQueue(items)
            return
        }

        val firstAddedIndex = activePlayer.mediaItemCount
        val wasEnded = activePlayer.playbackState == Player.STATE_ENDED
        activePlayer.addMediaItems(items)
        if (wasEnded) {
            activePlayer.seekToDefaultPosition(firstAddedIndex)
            activePlayer.prepare()
            activePlayer.play()
        }
        refreshPlayerUi()
    }

    private fun toggleShuffle() {
        controller?.let {
            it.shuffleModeEnabled = !it.shuffleModeEnabled
            refreshPlayerUi()
        }
    }

    private fun toggleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            refreshPlayerUi()
        }
    }

    private fun showPlaybackSpeeds() {
        val speeds = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        val labels = speeds.map { "${it}×" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.player_speed)
            .setItems(labels) { _, which ->
                controller?.playbackParameters = PlaybackParameters(speeds[which], 1f)
                refreshPlayerUi()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun refreshPlayerUi() {
        val player = controller ?: return
        val mediaItem = player.currentMediaItem
        val title = mediaItem?.mediaMetadata?.title?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.player_nothing_playing)
        nowPlaying.text = title
        queueSummary.text = getString(R.string.player_queue_count, player.mediaItemCount)
        queueAdapter.submitItems(
            List(player.mediaItemCount) { index -> player.getMediaItemAt(index) },
            player.currentMediaItemIndex
        )
        shuffleButton.text = getString(
            if (player.shuffleModeEnabled) R.string.player_shuffle_on else R.string.player_shuffle
        )
        repeatButton.text = getString(
            when (player.repeatMode) {
                Player.REPEAT_MODE_ALL -> R.string.player_repeat_all
                Player.REPEAT_MODE_ONE -> R.string.player_repeat_one
                else -> R.string.player_repeat
            }
        )
        speedButton.text = getString(R.string.player_speed_value, player.playbackParameters.speed)
        pictureInPictureButton.isVisible =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                mediaItem?.mediaMetadata?.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO
    }

    private fun enterPictureInPictureIfSupported() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, R.string.player_pip_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        if (controller?.currentMediaItem?.mediaMetadata?.mediaType != MediaMetadata.MEDIA_TYPE_VIDEO) {
            Toast.makeText(this, R.string.player_pip_video_only, Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            enterPictureInPictureMode(
                android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        }.onFailure {
            Toast.makeText(this, R.string.player_pip_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            controller?.isPlaying == true &&
            controller?.currentMediaItem?.mediaMetadata?.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO
        ) {
            enterPictureInPictureIfSupported()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        controls.isVisible = !isInPictureInPictureMode
        queueSummary.isVisible = !isInPictureInPictureMode
        queueList.isVisible = !isInPictureInPictureMode
        playerChromeView.isVisible = !isInPictureInPictureMode
        playerView.useController = false
    }

    override fun onDestroy() {
        controller?.removeListener(playerListener)
        playerView.player = null
        composeController = null
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}
