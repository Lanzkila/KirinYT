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
import android.webkit.MimeTypeMap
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.common.util.concurrent.ListenableFuture
import com.kirinyt.app.R
import com.kirinyt.app.services.KirinPlayerService
import com.kirinyt.app.ui.theme.KirinTheme

@UnstableApi
class KirinPlayerActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_MEDIA_URIS = "com.kirinyt.app.extra.MEDIA_URIS"
    }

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
    private var normalPlayerColumnParams: LinearLayout.LayoutParams? = null
    private var fullscreenQueuePane: View? = null
    private var normalQueuePaneVisibility: Int? = null
    private var normalSystemUiVisibility: Int? = null

    private var composeShuffleEnabled by mutableStateOf(false)
    private var composeRepeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
    private var composePlaybackSpeed by mutableStateOf(1f)
    private var composeResizeMode by mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    private var composeControlsLocked by mutableStateOf(false)
    private var composeFullscreen by mutableStateOf(false)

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
        composeFullscreen = playerFullscreen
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

        // Disabled: eight player variants remain in source but are not loaded or selectable.
        playerView.useController = false
        playerChromeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        playerChromeView.setContent {
            KirinTheme {
                Box(Modifier.fillMaxSize()) {
                    KirinPlayerChrome(
                        player = composeController,
                        style = selectedPlayerStyle,
                        activity = this@KirinPlayerActivity,
                        videoSurface = playerView.videoSurfaceView ?: playerView,
                        feedbackHost = playerContainer,
                        gesturePreferences = PreferenceManager.getDefaultSharedPreferences(this@KirinPlayerActivity),
                        shuffleEnabled = composeShuffleEnabled,
                        repeatMode = composeRepeatMode,
                        playbackSpeed = composePlaybackSpeed,
                        resizeMode = composeResizeMode,
                        locked = composeControlsLocked,
                        fullscreen = composeFullscreen,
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
                        onPlayerStyle = {
                            // Disabled: keep all eight style implementations archived in source.
                        },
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

        @Suppress("DEPRECATION")
        val incomingUris = intent.getParcelableArrayListExtra<Uri>(EXTRA_MEDIA_URIS).orEmpty()
        if (intent.action == Intent.ACTION_VIEW) {
            val mediaItems = if (incomingUris.isNotEmpty()) {
                incomingUris.mapNotNull { createMediaItem(it, intent.type) }
            } else {
                intent.data?.let { listOfNotNull(createMediaItem(it, intent.type)) }.orEmpty()
            }
            if (mediaItems.isNotEmpty()) pendingItems = mediaItems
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

    private fun createMediaItem(uri: Uri): MediaItem? = createMediaItem(uri, null)

    private fun createMediaItem(uri: Uri, fallbackMimeType: String?): MediaItem? {
        val extension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            .ifBlank { uri.lastPathSegment?.substringAfterLast('.', "").orEmpty() }
            .lowercase()
        val mimeType = contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: fallbackMimeType
            ?: intent?.type?.takeIf { intent.data == uri }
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

        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(uri.toString())
            .setUri(uri)
            .setMediaMetadata(metadata)
        if (mimeType != "video/*" && mimeType != "audio/*") {
            mediaItemBuilder.setMimeType(mimeType)
        }
        return mediaItemBuilder.build()
    }

    private fun queryDisplayName(uri: Uri): String {
        if (uri.scheme == "content") {
            runCatching {
                contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )
            }.getOrNull()?.use { cursor ->
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameColumn >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }?.let { return it }
                }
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
        composeShuffleEnabled = player.shuffleModeEnabled
        composeRepeatMode = player.repeatMode
        composePlaybackSpeed = player.playbackParameters.speed
        composeResizeMode = resizeModeForIndex(resizeModeIndex)
        composeControlsLocked = playerControlsLocked
        pictureInPictureButton.isVisible =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                mediaItem?.mediaMetadata?.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO
    }

    private data class TrackChoice(
        val group: androidx.media3.common.Tracks.Group,
        val trackIndex: Int,
        val label: String,
        val selected: Boolean,
    )

    private fun resizeModeForIndex(index: Int): Int = when (index.coerceIn(0, 2)) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    private fun cycleResizeMode() {
        resizeModeIndex = (resizeModeIndex + 1) % 3
        composeResizeMode = resizeModeForIndex(resizeModeIndex)
        playerView.resizeMode = composeResizeMode
        getPreferences(MODE_PRIVATE).edit().putInt("player_resize_mode", resizeModeIndex).apply()
        val label = when (resizeModeIndex) {
            1 -> "Zoom"
            2 -> "Fill"
            else -> "Fit"
        }
        Toast.makeText(this, "Video display: " + label, Toast.LENGTH_SHORT).show()
    }

    private fun setPlaybackSpeed(speed: Float) {
        if (!speed.isFinite()) return
        val safeSpeed = speed.coerceIn(0.25f, 3f)
        controller?.playbackParameters = PlaybackParameters(safeSpeed, 1f)
        composePlaybackSpeed = safeSpeed
        refreshPlayerUi()
    }

    private fun skipToPreviousItem() {
        val player = controller ?: return
        if (player.currentPosition > 3_000L || !player.hasPreviousMediaItem()) {
            player.seekTo(0L)
        } else {
            player.seekToPreviousMediaItem()
        }
        player.play()
    }

    private fun skipToNextItem() {
        val player = controller ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else {
            Toast.makeText(this, "No next item in the queue.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showQueueDialog() {
        val player = controller ?: return
        if (player.mediaItemCount == 0) {
            Toast.makeText(this, R.string.player_queue_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val labels = List(player.mediaItemCount) { index ->
            val title = player.getMediaItemAt(index).mediaMetadata.title?.toString()
            (if (index == player.currentMediaItemIndex) "▶  " else "") +
                (title?.takeIf { it.isNotBlank() } ?: getString(R.string.player_track_number, index + 1))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Queue / Playlist")
            .setSingleChoiceItems(labels.toTypedArray(), player.currentMediaItemIndex) { dialog, index ->
                player.seekToDefaultPosition(index)
                player.play()
                dialog.dismiss()
            }
            .setNeutralButton("Add media") { _, _ ->
                openFilesLauncher.launch(arrayOf("audio/*", "video/*"))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showAudioTrackPicker() {
        showTrackSelection(C.TRACK_TYPE_AUDIO, "Audio track")
    }

    private fun showSubtitleOptions() {
        val options = arrayOf("Select subtitle track", "Open external subtitle", "Turn subtitles off")
        MaterialAlertDialogBuilder(this)
            .setTitle("Subtitles")
            .setItems(options) { _, selected ->
                when (selected) {
                    0 -> showTrackSelection(C.TRACK_TYPE_TEXT, "Subtitle track")
                    1 -> openSubtitleLauncher.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream"))
                    else -> {
                        val player = controller ?: return@setItems
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showTrackSelection(trackType: Int, title: String) {
        val player = controller ?: return
        val choices = mutableListOf<TrackChoice>()
        player.currentTracks.groups.forEach { group ->
            if (group.type == trackType) {
                for (index in 0 until group.length) {
                    if (!group.isTrackSupported(index)) continue
                    val format = group.getTrackFormat(index)
                    val base = format.label?.takeIf { it.isNotBlank() }
                        ?: format.language?.takeIf { it.isNotBlank() }
                        ?: if (trackType == C.TRACK_TYPE_AUDIO) "Audio track" else "Subtitle track"
                    val detail = if (format.language != null && format.language != base) {
                        base + " · " + format.language
                    } else base
                    choices += TrackChoice(group, index, detail, group.isTrackSelected(index))
                }
            }
        }
        if (choices.isEmpty()) {
            Toast.makeText(this, "No supported " + title.lowercase() + " found.", Toast.LENGTH_SHORT).show()
            return
        }
        val firstChoice = if (trackType == C.TRACK_TYPE_TEXT) "Off" else "Automatic"
        val labels = listOf(firstChoice) + choices.map { it.label }
        val selectedIndex = choices.indexOfFirst { it.selected }.let {
            if (trackType == C.TRACK_TYPE_TEXT && it < 0) 0 else if (it >= 0) it + 1 else 0
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels.toTypedArray(), selectedIndex) { dialog, selected ->
                val builder = player.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(trackType)
                if (trackType == C.TRACK_TYPE_TEXT && selected == 0) {
                    builder.setTrackTypeDisabled(trackType, true)
                } else {
                    builder.setTrackTypeDisabled(trackType, false)
                    if (selected > 0) {
                        val choice = choices[selected - 1]
                        builder.setOverrideForType(
                            TrackSelectionOverride(choice.group.mediaTrackGroup, choice.trackIndex)
                        )
                    }
                }
                player.trackSelectionParameters = builder.build()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun attachExternalSubtitle(uri: Uri?) {
        if (uri == null) return
        val player = controller ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val currentIndex = player.currentMediaItemIndex
        val current = player.currentMediaItem ?: return
        val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mimeType = when (extension) {
            "vtt" -> MimeTypes.TEXT_VTT
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            else -> contentResolver.getType(uri) ?: MimeTypes.APPLICATION_SUBRIP
        }
        val subtitle = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLanguage("und")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val updated = current.buildUpon()
            .setSubtitleConfigurations(current.localConfiguration?.subtitleConfigurations.orEmpty() + subtitle)
            .build()
        val items = List(player.mediaItemCount) { index ->
            if (index == currentIndex) updated else player.getMediaItemAt(index)
        }
        val position = player.currentPosition
        val wasPlaying = player.playWhenReady
        player.setMediaItems(items, currentIndex, position)
        player.prepare()
        player.playWhenReady = wasPlaying
        Toast.makeText(this, "External subtitle added.", Toast.LENGTH_SHORT).show()
    }

    // Disabled for now; the original implementation is retained below as line comments.
    // private fun showPlayerStyleDialog() {
    //     val styles = PlayerStyle.entries
    //     val labels = styles.map { it.title }.toTypedArray()
    //     val selected = styles.indexOf(selectedPlayerStyle).coerceAtLeast(0)
    //     MaterialAlertDialogBuilder(this)
    //         .setTitle(R.string.player_design)
    //         .setSingleChoiceItems(labels, selected) { dialog, index ->
    //             selectedPlayerStyle = styles[index]
    //             PlayerStyleStore.save(this, selectedPlayerStyle)
    //             dialog.dismiss()
    //         }
    //         .setNegativeButton(R.string.cancel, null)
    //         .show()
    // }
    //
    //    private fun togglePlayerFullscreen() {
        playerFullscreen = !playerFullscreen
        composeFullscreen = playerFullscreen
        applyPlayerChromeVisibility()
    }

    private fun setPlayerControlsLocked(locked: Boolean) {
        playerControlsLocked = locked
        composeControlsLocked = locked
        applyPlayerChromeVisibility()
    }

    private fun applyPlayerChromeVisibility() {
        if (!::playerToolbar.isInitialized) return
        val pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
        val hideOutside = playerFullscreen || playerControlsLocked || pip
        playerToolbar.isVisible = !hideOutside
        nowPlaying.isVisible = !hideOutside
        queueSummary.isVisible = !hideOutside
        queueList.isVisible = !hideOutside
        (controls.parent as? View)?.isVisible = false

        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            val queuePane = queueSummary.parent as? View
            if (queuePane != null) {
                if (hideOutside && normalQueuePaneVisibility == null) {
                    fullscreenQueuePane = queuePane
                    normalQueuePaneVisibility = queuePane.visibility
                } else if (!hideOutside && fullscreenQueuePane != null) {
                    fullscreenQueuePane?.visibility = normalQueuePaneVisibility ?: View.VISIBLE
                    fullscreenQueuePane = null
                    normalQueuePaneVisibility = null
                }
                queuePane.isVisible = !hideOutside
            }
        }

        if (playerFullscreen && !pip) {
            if (normalPlayerContainerParams == null) {
                val current = playerContainer.layoutParams
                normalPlayerContainerParams = if (current is LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams(current)
                } else {
                    ViewGroup.LayoutParams(current)
                }
            }
            playerContainer.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )

            // The landscape layout places the video column beside a queue pane.
            // Expand the video column to the full window while fullscreen is active.
            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                val playerColumn = playerContainer.parent as? LinearLayout
                val rootRow = playerColumn?.parent as? LinearLayout
                if (playerColumn != null && rootRow != null) {
                    if (normalPlayerColumnParams == null) {
                        (playerColumn.layoutParams as? LinearLayout.LayoutParams)?.let {
                            normalPlayerColumnParams = LinearLayout.LayoutParams(it)
                        }
                    }
                    val sidePane = rootRow.getChildAt(1)
                    if (fullscreenQueuePane !== sidePane) {
                        fullscreenQueuePane = sidePane
                        if (normalQueuePaneVisibility == null) normalQueuePaneVisibility = sidePane.visibility
                    }
                    sidePane.visibility = View.GONE
                    playerColumn.layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0f,
                    )
                }
            }

            if (normalSystemUiVisibility == null) {
                normalSystemUiVisibility = window.decorView.systemUiVisibility
            }
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            normalPlayerContainerParams?.let {
                playerContainer.layoutParams = it
                normalPlayerContainerParams = null
            }
            normalPlayerColumnParams?.let {
                (playerContainer.parent as? View)?.layoutParams = it
                normalPlayerColumnParams = null
            }
            normalSystemUiVisibility?.let {
                window.decorView.systemUiVisibility = it
                normalSystemUiVisibility = null
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("player_fullscreen", playerFullscreen)
        outState.putBoolean("player_controls_locked", playerControlsLocked)
        super.onSaveInstanceState(outState)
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
        playerChromeView.isVisible = !isInPictureInPictureMode
        applyPlayerChromeVisibility()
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
