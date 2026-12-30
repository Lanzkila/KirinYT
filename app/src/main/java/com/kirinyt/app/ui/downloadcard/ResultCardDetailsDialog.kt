package com.kirinyt.app.ui.downloadcard

import android.annotation.SuppressLint
import android.app.Dialog
import android.app.DownloadManager
import android.content.Context
import android.content.DialogInterface
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.os.bundleOf
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.ui.PlayerView
import androidx.navigation.fragment.findNavController
import androidx.paging.filter
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.work.WorkManager
import com.kirinyt.app.R
import com.kirinyt.app.database.enums.DownloadType
import com.kirinyt.app.database.models.DownloadItem
import com.kirinyt.app.database.models.ResultItem
import com.kirinyt.app.database.repository.DownloadRepository
import com.kirinyt.app.database.viewmodel.DownloadCardViewModel
import com.kirinyt.app.database.viewmodel.DownloadViewModel
import com.kirinyt.app.database.viewmodel.ResultViewModel
import com.kirinyt.app.database.viewmodel.YTDLPViewModel
import com.kirinyt.app.ui.adapter.ActiveDownloadMinifiedAdapter
import com.kirinyt.app.ui.adapter.GenericDownloadAdapter
import com.kirinyt.app.ui.player.KirinPlayerChrome
import com.kirinyt.app.ui.player.PlayerStyle
import com.kirinyt.app.ui.player.PlayerStyleStore
import com.kirinyt.app.ui.theme.KirinTheme
import com.kirinyt.app.util.NotificationUtil
import com.kirinyt.app.util.UiUtil
import com.kirinyt.app.util.VideoPlayerUtil
import com.kirinyt.app.util.WorkerEventBus
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.elevation.SurfaceColors
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import it.xabaras.android.recyclerview.swipedecorator.RecyclerViewSwipeDecorator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext


class ResultCardDetailsDialog : BottomSheetDialogFragment(), GenericDownloadAdapter.OnItemClickListener, ActiveDownloadMinifiedAdapter.OnItemClickListener {
    private lateinit var notificationUtil: NotificationUtil
    private lateinit var videoView: PlayerView
    private lateinit var player: ExoPlayer
    private lateinit var playerChromeView: ComposeView
    private lateinit var playerContainer: MaterialCardView
    private lateinit var detailsScroll: View
    private lateinit var downloadViewModel: DownloadViewModel
    private lateinit var resultViewModel: ResultViewModel
    private lateinit var ytdlpViewModel: YTDLPViewModel
    private lateinit var downloadCardViewModel: DownloadCardViewModel

    private lateinit var activeAdapter: ActiveDownloadMinifiedAdapter
    private lateinit var queuedAdapter: GenericDownloadAdapter

    private lateinit var downloadManager: DownloadManager

    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var dialogView : View
    private lateinit var item: ResultItem
    private var selectedPlayerStyle by mutableStateOf(PlayerStyle.STORYBOARD)
    private var composePlaybackSpeed by mutableStateOf(1f)
    private var composeResizeMode by mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    private var composeControlsLocked by mutableStateOf(false)
    private var composeFullscreen by mutableStateOf(false)
    private var playerFullscreen = false
    private var normalSheetHeight = 0
    private var normalDialogSystemUiVisibility: Int? = null
    private var playerReleased = false
    private var resizeModeIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationUtil = NotificationUtil(requireActivity())
        downloadViewModel = ViewModelProvider(this)[DownloadViewModel::class.java]
        resultViewModel = ViewModelProvider(this)[ResultViewModel::class.java]
        ytdlpViewModel = ViewModelProvider(this)[YTDLPViewModel::class.java]
        downloadCardViewModel = ViewModelProvider(requireActivity())[DownloadCardViewModel::class.java]
        downloadManager = requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflate the layout to use as dialog or embedded fragment
        dialogView =  inflater.inflate(R.layout.result_card_details, container, false)
        return dialogView
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        return dialog
    }


    override fun onStart() {
        super.onStart()
        dialog?.window?.navigationBarColor = SurfaceColors.SURFACE_1.getColor(requireActivity())
        dialog?.window?.setDimAmount(0.28f)

        val sheet = dialog?.findViewById<FrameLayout>(
            com.google.android.material.R.id.design_bottom_sheet
        ) ?: return
        val screenHeight = resources.displayMetrics.heightPixels
        normalSheetHeight = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            screenHeight
        } else {
            (screenHeight * 0.92f).toInt()
        }

        sheet.layoutParams = sheet.layoutParams.apply { height = normalSheetHeight }
        BottomSheetBehavior.from(sheet).apply {
            peekHeight = normalSheetHeight
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
        sheet.post { updatePlayerFrameHeight() }
    }


    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val i = if (Build.VERSION.SDK_INT >= 33){
            arguments?.getParcelable("result", ResultItem::class.java)
        }else{
            arguments?.getParcelable<ResultItem>("result")
        }

        if (i == null) {
            dismiss()
            return
        }

        item = i

        //remove outdated player url of 1hr so it can refetch it in the player
        if (item.creationTime > System.currentTimeMillis() - 3600000) item.urls = ""

        activeAdapter = ActiveDownloadMinifiedAdapter(this,requireActivity())
        queuedAdapter = GenericDownloadAdapter(this,requireActivity())

        val bottomSheetLink = view.findViewById<MaterialButton>(R.id.bottom_sheet_link)
        val downloadThumb = view.findViewById<MaterialButton>(R.id.download_thumb)
        val title = view.findViewById<TextView>(R.id.title)
        val bottomInfo = view.findViewById<TextView>(R.id.bottom_info)
        val downloadMusic = view.findViewById<Button>(R.id.download_music)
        val downloadVideo = view.findViewById<Button>(R.id.download_video)

        val runningRecycler = view.findViewById<RecyclerView>(R.id.running_recycler)
        val running = view.findViewById<TextView>(R.id.running)
        val queuedRecycler = view.findViewById<RecyclerView>(R.id.queued_recycler)
        val queued = view.findViewById<TextView>(R.id.queued)

        runningRecycler.adapter = activeAdapter
        runningRecycler.layoutManager = GridLayoutManager(context, 1)

        val preferences = PreferenceManager.getDefaultSharedPreferences(requireContext())
        if (preferences.getBoolean("swipe_gestures", true)){
            val itemTouchHelper = ItemTouchHelper(simpleCallback)
            itemTouchHelper.attachToRecyclerView(queuedRecycler)
        }

        queuedRecycler.adapter = queuedAdapter
        queuedRecycler.layoutManager = GridLayoutManager(context, resources.getInteger(R.integer.grid_size))

        lifecycleScope.launch {
            downloadViewModel.activeDownloads.map { it.filter { d -> d.url == item.url } }.collectLatest {
                delay(500)
                activeAdapter.submitList(it)
                if (it.isEmpty()){
                    running.visibility = View.GONE
                    runningRecycler.visibility = View.GONE
                }else{
                    running.visibility = View.VISIBLE
                    runningRecycler.visibility = View.VISIBLE
                }
            }
        }

        WorkManager.getInstance(requireContext())
            .getWorkInfosByTagLiveData("download")
            .observe(viewLifecycleOwner){ list ->
                list.forEach {work ->
                    if (work == null) return@forEach
                    val id = work.progress.getLong("id", 0L)
                    if(id == 0L) return@forEach

                    val progress = work.progress.getInt("progress", 0)
                    val progressBar = view.findViewWithTag<LinearProgressIndicator>("$id##progress")
                    requireActivity().runOnUiThread {
                        try {
                            progressBar?.setProgressCompat(progress, true)
                        }catch (ignored: Exception) {}
                    }
                }
            }

        lifecycleScope.launch {
            downloadViewModel.queuedDownloads.map { it.filter { d -> d.url == item.url } }.collectLatest {
                queuedAdapter.submitData(it)
            }
        }

        queuedAdapter.addLoadStateListener { loadState ->
            lifecycleScope.launch {
                if (loadState.append.endOfPaginationReached )
                {
                    if (queuedAdapter.itemCount < 1){
                        queued.visibility = View.GONE
                        queuedRecycler.visibility = View.GONE
                    }else{
                        queued.visibility = View.VISIBLE
                        queuedRecycler.visibility = View.VISIBLE
                    }
                }
            }
        }


        bottomSheetLink.text = item.url
        bottomSheetLink.setOnClickListener{
            UiUtil.openLinkIntent(requireContext(), item.url)
        }
        bottomSheetLink.setOnLongClickListener{
            UiUtil.copyLinkToClipBoard(requireContext(), item.url)
            true
        }

        downloadThumb.isVisible = item.thumb.isNotBlank()
        downloadThumb.setOnClickListener {
            UiUtil.openLinkIntent(requireContext(), item.thumb)
        }

        title.text = item.title
        bottomInfo.text = item.author

        downloadMusic.setOnClickListener {
            onButtonClick(DownloadType.audio)
        }
        downloadMusic.setOnLongClickListener {
            onButtonClick(DownloadType.audio)
            true
        }

        downloadVideo.setOnClickListener {
            onButtonClick(DownloadType.video)
        }
        downloadVideo.setOnLongClickListener {
            onButtonClick(DownloadType.video)
            true
        }


        videoView = view.findViewById(R.id.video_view)
        playerContainer = view.findViewById(R.id.frame_layout)
        playerChromeView = view.findViewById(R.id.player_chrome)
        detailsScroll = view.findViewById(R.id.details_scroll)
        val loading = view.findViewById<ProgressBar>(R.id.loading)

        player = VideoPlayerUtil.buildPlayer(requireContext())
        playerReleased = false
        videoView.player = player
        videoView.useController = false
        composeResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        videoView.resizeMode = composeResizeMode
        selectedPlayerStyle = PlayerStyleStore.load(requireContext())
        composePlaybackSpeed = player.playbackParameters.speed
        composeControlsLocked = false
        composeFullscreen = false
        playerFullscreen = false

        playerChromeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        playerChromeView.setContent {
            KirinTheme {
                Box(Modifier.fillMaxSize()) {
                    KirinPlayerChrome(
                        player = player,
                        style = selectedPlayerStyle,
                        activity = requireActivity(),
                        videoSurface = videoView.videoSurfaceView ?: videoView,
                        feedbackHost = playerContainer,
                        gesturePreferences = sharedPreferences,
                        shuffleEnabled = false,
                        repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF,
                        playbackSpeed = composePlaybackSpeed,
                        resizeMode = composeResizeMode,
                        locked = composeControlsLocked,
                        fullscreen = composeFullscreen,
                        onBack = {
                            if (playerFullscreen) setPlayerFullscreen(false) else dismiss()
                        },
                        onPrevious = {},
                        onNext = {},
                        onToggleShuffle = {},
                        onToggleRepeat = {},
                        onAudioTracks = { showTrackSelection(C.TRACK_TYPE_AUDIO, "Audio track") },
                        onSubtitles = { showSubtitleOptions() },
                        onResize = { cycleResizeMode() },
                        onQueue = {},
                        onAddFiles = {},
                        onPictureInPicture = {},
                        onFullscreen = { setPlayerFullscreen(!playerFullscreen) },
                        onPlayerStyle = { showPlayerStyleDialog() },
                        onLockChanged = { composeControlsLocked = it },
                        onSpeedChanged = {
                            player.playbackParameters = PlaybackParameters(it, 1f)
                            composePlaybackSpeed = it
                        },
                        onVolumeChanged = { player.volume = it.coerceIn(0f, 1f) },
                        showTrackNavigation = false,
                        showPlaylistActions = false,
                        showPictureInPicture = false,
                    )
                }
            }
        }

        playerContainer.post { updatePlayerFrameHeight() }

        lifecycleScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    if (item.urls.isEmpty()) {
                        resultViewModel.getStreamingUrlAndChapters(item.url)
                    } else {
                        Pair(item.urls.split("\n"), null)
                    }
                }

                if (data.first.isEmpty()) throw Exception("No streaming formats returned")
                loading.isVisible = false

                val urls = data.first
                if (urls.size == 2) {
                    val audioSource: MediaSource =
                        DefaultMediaSourceFactory(requireContext())
                            .createMediaSource(MediaItem.fromUri(Uri.parse(urls[0])))
                    val videoSource: MediaSource =
                        DefaultMediaSourceFactory(requireContext())
                            .createMediaSource(MediaItem.fromUri(Uri.parse(urls[1])))
                    player.setMediaSource(MergingMediaSource(videoSource, audioSource))
                } else {
                    player.setMediaItem(MediaItem.fromUri(Uri.parse(urls[0])))
                }

                player.prepare()
                player.play()
            } catch (e: Exception) {
                loading.isVisible = false
                Toast.makeText(
                    requireContext(),
                    "Unable to load this video stream: ${e.message.orEmpty()}",
                    Toast.LENGTH_LONG
                ).show()
                e.printStackTrace()
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WorkerEventBus.events.collectLatest { event ->
                    val progressBar = requireView().findViewWithTag<LinearProgressIndicator>("${event.downloadItemID}##progress")
                    val outputText = requireView().findViewWithTag<TextView>("${event.downloadItemID}##output")

                    requireActivity().runOnUiThread {
                        try {
                            progressBar?.setProgressCompat(event.progress, true)
                            outputText?.text = event.output
                        }catch (ignored: Exception) {}
                    }
                }
            }
        }
    }

    private data class TrackChoice(
        val group: androidx.media3.common.Tracks.Group,
        val trackIndex: Int,
        val label: String,
        val selected: Boolean,
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun updatePlayerFrameHeight() {
        if (!::playerContainer.isInitialized || playerFullscreen) return
        val measuredWidth = playerContainer.width.takeIf { it > 0 }
            ?: (resources.displayMetrics.widthPixels - dp(28))
        val frameHeight = (measuredWidth * 9f / 16f).toInt()
        val params = playerContainer.layoutParams as? LinearLayout.LayoutParams ?: return
        if (params.height != frameHeight || params.weight != 0f) {
            params.height = frameHeight
            params.weight = 0f
            playerContainer.layoutParams = params
        }
    }

    private fun setPlayerFullscreen(fullscreen: Boolean) {
        if (!isAdded || !::playerContainer.isInitialized) return
        playerFullscreen = fullscreen
        composeFullscreen = fullscreen
        view?.findViewById<View>(R.id.sheet_drag_handle)?.isVisible = !fullscreen
        detailsScroll.isVisible = !fullscreen

        val frameParams = playerContainer.layoutParams as? LinearLayout.LayoutParams ?: return
        if (fullscreen) {
            frameParams.height = 0
            frameParams.weight = 1f
            frameParams.setMargins(0, 0, 0, 0)
            playerContainer.radius = 0f
            playerContainer.strokeWidth = 0
        } else {
            val width = playerContainer.width.takeIf { it > 0 }
                ?: (resources.displayMetrics.widthPixels - dp(28))
            frameParams.height = width * 9 / 16
            frameParams.weight = 0f
            frameParams.setMargins(dp(14), 0, dp(14), dp(12))
            playerContainer.radius = dp(18).toFloat()
            playerContainer.strokeWidth = dp(1)
        }
        playerContainer.layoutParams = frameParams

        val sheet = dialog?.findViewById<FrameLayout>(
            com.google.android.material.R.id.design_bottom_sheet
        )
        val targetHeight = if (fullscreen) resources.displayMetrics.heightPixels else normalSheetHeight
        sheet?.layoutParams = sheet?.layoutParams?.apply { height = targetHeight }
        sheet?.let {
            BottomSheetBehavior.from(it).apply {
                peekHeight = targetHeight
                skipCollapsed = true
                state = BottomSheetBehavior.STATE_EXPANDED
            }
        }
        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, targetHeight)

        val decor = dialog?.window?.decorView
        if (fullscreen) {
            if (normalDialogSystemUiVisibility == null) normalDialogSystemUiVisibility = decor?.systemUiVisibility
            decor?.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            normalDialogSystemUiVisibility?.let { decor?.systemUiVisibility = it }
            normalDialogSystemUiVisibility = null
        }
    }

    private fun cycleResizeMode() {
        resizeModeIndex = (resizeModeIndex + 1) % 3
        composeResizeMode = when (resizeModeIndex) {
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        videoView.resizeMode = composeResizeMode
    }

    private fun showPlayerStyleDialog() {
        val styles = PlayerStyle.entries
        val labels = styles.map { it.title }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.player_design)
            .setSingleChoiceItems(labels, styles.indexOf(selectedPlayerStyle).coerceAtLeast(0)) { dialog, index ->
                selectedPlayerStyle = styles[index]
                PlayerStyleStore.save(requireContext(), selectedPlayerStyle)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showSubtitleOptions() {
        val options = arrayOf("Select subtitle track", "Turn subtitles off")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Subtitles")
            .setItems(options) { _, selected ->
                if (selected == 0) {
                    showTrackSelection(C.TRACK_TYPE_TEXT, "Subtitle track")
                } else {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showTrackSelection(trackType: Int, title: String) {
        val choices = mutableListOf<TrackChoice>()
        player.currentTracks.groups.forEach { group ->
            if (group.type == trackType) {
                for (index in 0 until group.length) {
                    if (!group.isTrackSupported(index)) continue
                    val format = group.getTrackFormat(index)
                    val base = format.label?.takeIf { it.isNotBlank() }
                        ?: format.language?.takeIf { it.isNotBlank() }
                        ?: if (trackType == C.TRACK_TYPE_AUDIO) "Audio track" else "Subtitle track"
                    val label = if (format.language != null && format.language != base) "$base · ${format.language}" else base
                    choices += TrackChoice(group, index, label, group.isTrackSelected(index))
                }
            }
        }

        if (choices.isEmpty()) {
            Toast.makeText(requireContext(), "No supported ${title.lowercase()} found.", Toast.LENGTH_SHORT).show()
            return
        }
        val firstChoice = if (trackType == C.TRACK_TYPE_TEXT) "Off" else "Automatic"
        val labels = listOf(firstChoice) + choices.map { it.label }
        val selectedIndex = choices.indexOfFirst { it.selected }.let {
            if (trackType == C.TRACK_TYPE_TEXT && it < 0) 0 else if (it >= 0) it + 1 else 0
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(labels.toTypedArray(), selectedIndex) { dialog, selected ->
                val builder = player.trackSelectionParameters.buildUpon().clearOverridesOfType(trackType)
                if (trackType == C.TRACK_TYPE_TEXT && selected == 0) {
                    builder.setTrackTypeDisabled(trackType, true)
                } else {
                    builder.setTrackTypeDisabled(trackType, false)
                    if (selected > 0) {
                        val choice = choices[selected - 1]
                        builder.setOverrideForType(TrackSelectionOverride(choice.group.mediaTrackGroup, choice.trackIndex))
                    }
                }
                player.trackSelectionParameters = builder.build()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun onButtonClick(type: DownloadType){
        if (sharedPreferences.getBoolean("download_card", true)) {
            val bundle = Bundle()
            downloadCardViewModel.setResultItem(item)
            downloadCardViewModel.setDownloadItem(null)
            bundle.putSerializable("type", type)
            findNavController().navigateUp()
            findNavController().navigate(R.id.downloadBottomSheetDialog, bundle)
        } else {
            lifecycleScope.launch{
                val downloadItem = withContext(Dispatchers.IO){
                    downloadViewModel.createDownloadItemFromResult(
                        result = item,
                        givenType = type)
                }
                downloadViewModel.queueDownloads(listOf(downloadItem))
                findNavController().navigateUp()
            }
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        cleanUp()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        cleanUp()
    }


    private fun cleanUp() {
        normalDialogSystemUiVisibility?.let { dialog?.window?.decorView?.systemUiVisibility = it }
        normalDialogSystemUiVisibility = null
        playerFullscreen = false
        if (playerReleased) return
        playerReleased = true
        runCatching { videoView.player = null }
        runCatching { player.stop() }
        runCatching { player.release() }
    }

    override fun onDestroyView() {
        cleanUp()
        if (::playerChromeView.isInitialized) playerChromeView.disposeComposition()
        super.onDestroyView()
    }

    private fun removeQueuedItem(id: Long){
        lifecycleScope.launch {
            val item = withContext(Dispatchers.IO){
                downloadViewModel.getItemByID(id)
            }
            val deleteDialog = MaterialAlertDialogBuilder(requireContext())
            deleteDialog.setTitle(getString(R.string.you_are_going_to_delete) + " \"" + item.title + "\"!")
            deleteDialog.setNegativeButton(getString(R.string.cancel)) { dialogInterface: DialogInterface, _: Int -> dialogInterface.cancel() }
            deleteDialog.setPositiveButton(getString(R.string.ok)) { _: DialogInterface?, _: Int ->
                item.status = DownloadRepository.Status.Cancelled.toString()
                lifecycleScope.launch(Dispatchers.IO){
                    downloadViewModel.updateDownload(item)
                }

                Snackbar.make(requireView().rootView, getString(R.string.cancelled) + ": " + item.title, Snackbar.LENGTH_LONG)
                    .setAction(getString(R.string.undo)) {
                        lifecycleScope.launch(Dispatchers.IO) {
                            downloadViewModel.deleteDownload(item.id)
                            downloadViewModel.queueDownloads(listOf(item))
                        }
                    }.show()
            }
            deleteDialog.show()
        }
    }

    private var simpleCallback: ItemTouchHelper.SimpleCallback =
        object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder
            ): Boolean {
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val itemID = viewHolder.itemView.tag.toString().toLong()
                when (direction) {
                    ItemTouchHelper.LEFT -> {
                        lifecycleScope.launch {
                            val deletedItem = withContext(Dispatchers.IO){
                                downloadViewModel.getItemByID(itemID)
                            }
                            queuedAdapter.notifyItemChanged(viewHolder.bindingAdapterPosition)
                            removeQueuedItem(deletedItem.id)
                        }
                    }

                }
            }

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                RecyclerViewSwipeDecorator.Builder(
                    requireContext(),
                    c,
                    recyclerView,
                    viewHolder,
                    dX,
                    dY,
                    actionState,
                    isCurrentlyActive
                )
                    .addSwipeLeftBackgroundColor(Color.RED)
                    .addSwipeLeftActionIcon(R.drawable.baseline_delete_24)
                    .addSwipeRightBackgroundColor(
                        MaterialColors.getColor(
                            requireContext(),
                            R.attr.colorOnSurfaceInverse, Color.TRANSPARENT
                        )
                    )
                    .create()
                    .decorate()
                super.onChildDraw(
                    c,
                    recyclerView,
                    viewHolder,
                    dX,
                    dY,
                    actionState,
                    isCurrentlyActive
                )
            }
        }

    override fun onActionButtonClick(itemID: Long) {
        removeQueuedItem(itemID)
    }

    override fun onCardClick(itemID: Long) {
        lifecycleScope.launch {
            val item = withContext(Dispatchers.IO){
                downloadViewModel.getItemByID(itemID)
            }

            UiUtil.showDownloadItemDetailsCard(
                item,
                requireActivity(),
                DownloadRepository.Status.valueOf(item.status),
                ytdlpViewModel,
                sharedPreferences,
                removeItem = { it: DownloadItem, sheet: BottomSheetDialog ->
                    sheet.hide()
                    removeQueuedItem(itemID)
                },
                downloadItem = {
                    runBlocking{
                        downloadViewModel.queueDownloads(listOf(it))
                    }
                },
                longClickDownloadButton = {
                    downloadCardViewModel.setResultItem(downloadViewModel.createResultItemFromDownload(it))
                    downloadCardViewModel.setDownloadItem(it)

                    findNavController().navigate(R.id.downloadBottomSheetDialog, bundleOf(
                        Pair("type", it.type)
                    )
                    )
                },
                scheduleButtonClick = {}
            )
        }
    }

    override fun onCardSelect(isChecked: Boolean, position: Int) {}

    override fun onCancelClick(itemID: Long) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO){
                downloadViewModel.cancelDownload(itemID)
            }
        }
    }

    override fun onPauseClick(itemID: Long, position: Int) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO){
                downloadViewModel.pauseDownload(itemID)
            }
            activeAdapter.notifyItemChanged(position)
        }
    }

    override fun onResumeClick(itemID: Long, position: Int) {
        downloadViewModel.resumeDownload(itemID)
    }

    override fun onCardClick() {
        this.dismiss()
        findNavController().navigate(
            R.id.downloadQueueMainFragment
        )
    }
}
