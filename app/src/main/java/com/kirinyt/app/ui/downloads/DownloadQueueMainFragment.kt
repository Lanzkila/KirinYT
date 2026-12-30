package com.kirinyt.app.ui.downloads

import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import androidx.work.WorkManager
import com.kirinyt.app.MainActivity
import com.kirinyt.app.R
import com.kirinyt.app.database.viewmodel.DownloadCardViewModel
import com.kirinyt.app.database.viewmodel.DownloadViewModel
import com.kirinyt.app.util.NavbarUtil
import com.kirinyt.app.util.NotificationUtil
import com.kirinyt.app.util.UiUtil
import com.kirinyt.app.ui.theme.KirinTheme
import com.kirinyt.app.ui.theme.KirinSegmentedTabs
import com.kirinyt.app.ui.theme.KirinTabItem
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class DownloadQueueMainFragment : Fragment(){
    private lateinit var downloadViewModel: DownloadViewModel
    private lateinit var downloadCardViewModel: DownloadCardViewModel
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var workManager: WorkManager
    private lateinit var tabsComposeView: ComposeView
    private lateinit var viewPager2: ViewPager2
    private lateinit var fragmentAdapter : DownloadListFragmentAdapter
    private lateinit var mainActivity: MainActivity
    private lateinit var notificationUtil: NotificationUtil
    private lateinit var sharedPreferences: SharedPreferences

    private var selectedTabIndex by mutableIntStateOf(0)
    private var showCountDownloads = false
    private var activeCount by mutableIntStateOf(0)
    private var queuedCount by mutableIntStateOf(0)
    private var scheduledCount by mutableIntStateOf(0)
    private var cancelledCount by mutableIntStateOf(0)
    private var erroredCount by mutableIntStateOf(0)
    private var savedCount by mutableIntStateOf(0)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        mainActivity = activity as MainActivity
        notificationUtil = NotificationUtil(mainActivity)
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext())
        return inflater.inflate(R.layout.fragment_download_queue_main_screen, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        workManager = WorkManager.getInstance(requireContext())
        downloadViewModel = ViewModelProvider(requireActivity())[DownloadViewModel::class.java]
        downloadCardViewModel = ViewModelProvider(requireActivity())[DownloadCardViewModel::class.java]

        if (savedInstanceState != null) {
            selectedTabIndex = savedInstanceState.getInt("selected_download_tab", 0)
        }

        topAppBar = view.findViewById(R.id.downloads_toolbar)
        val isInNavBar = NavbarUtil.getNavBarItems(requireActivity()).any { n -> n.itemId == R.id.downloadQueueMainFragment && n.isVisible }
        if (isInNavBar) {
            topAppBar.navigationIcon = null
        }else{
            mainActivity.hideBottomNavigation()
        }
        topAppBar.setNavigationOnClickListener {
            mainActivity.onBackPressedDispatcher.onBackPressed()
        }

        tabsComposeView = view.findViewById(R.id.download_tabs)
        viewPager2 = view.findViewById(R.id.download_viewpager)

        (viewPager2.getChildAt(0) as? RecyclerView)?.apply {
            isNestedScrollingEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val fragments = mutableListOf(ActiveDownloadsFragment(), QueuedDownloadsFragment(), ScheduledDownloadsFragment(), CancelledDownloadsFragment(), ErroredDownloadsFragment(), SavedDownloadsFragment())

        fragmentAdapter = DownloadListFragmentAdapter(
            childFragmentManager,
            lifecycle,
            fragments
        )

        viewPager2.adapter = fragmentAdapter
        viewPager2.isSaveFromParentEnabled = false

        tabsComposeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        tabsComposeView.setContent {
            KirinTheme {
                KirinSegmentedTabs(
                    items = listOf(
                        KirinTabItem(getString(R.string.running), if (showCountDownloads) activeCount else null),
                        KirinTabItem(getString(R.string.in_queue), if (showCountDownloads) queuedCount else null),
                        KirinTabItem(getString(R.string.scheduled), if (showCountDownloads) scheduledCount else null),
                        KirinTabItem(getString(R.string.cancelled), if (showCountDownloads) cancelledCount else null),
                        KirinTabItem(getString(R.string.errored), if (showCountDownloads) erroredCount else null),
                        KirinTabItem(getString(R.string.saved), if (showCountDownloads) savedCount else null)
                    ),
                    selectedIndex = selectedTabIndex,
                    onSelect = { position ->
                        selectedTabIndex = position
                        viewPager2.setCurrentItem(position, true)
                    }
                )
            }
        }

        viewPager2.registerOnPageChangeCallback(object: ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                selectedTabIndex = position
                initMenu()
            }
        })
        viewPager2.setCurrentItem(selectedTabIndex, false)
        initMenu()

        if (arguments?.getString("tab") != null){
            selectedTabIndex = 4
            viewPager2.postDelayed( {
                viewPager2.setCurrentItem(4, false)
                val reconfigureID = arguments?.getLong("reconfigure")
                reconfigureID?.apply {
                    notificationUtil.cancelErroredNotification(this.toInt())
                    lifecycleScope.launch {
                        kotlin.runCatching {
                            val item = withContext(Dispatchers.IO){
                                downloadViewModel.getItemByID(reconfigureID)
                            }
                            downloadCardViewModel.setResultItem(downloadViewModel.createResultItemFromDownload(item))
                            downloadCardViewModel.setDownloadItem(item)
                            findNavController().navigate(R.id.downloadBottomSheetDialog, bundleOf(
                                Pair("type", item.type)
                                )
                            )
                        }
                    }

                }
            }, 200)
        }

        arguments?.clear()

        showCountDownloads = sharedPreferences.getBoolean("show_count_downloads", false)
        if (showCountDownloads) {
            lifecycleScope.launch {
                downloadViewModel.activeDownloadsCount.collectLatest { activeCount = it }
            }
            lifecycleScope.launch {
                downloadViewModel.queuedDownloadsCount.collectLatest { queuedCount = it }
            }
            lifecycleScope.launch {
                downloadViewModel.scheduledDownloadsCount.collectLatest { scheduledCount = it }
            }
            lifecycleScope.launch {
                downloadViewModel.cancelledDownloadsCount.collectLatest { cancelledCount = it }
            }
            lifecycleScope.launch {
                downloadViewModel.erroredDownloadsCount.collectLatest { erroredCount = it }
            }
            lifecycleScope.launch {
                downloadViewModel.savedDownloadsCount.collectLatest { savedCount = it }
            }
        }

    }

    private fun initMenu() {

        topAppBar.setOnMenuItemClickListener { m: MenuItem ->
            try{
                when(m.itemId){
                    R.id.clear_all -> {
                        UiUtil.showGenericDeleteAllDialog(requireContext()) {
                            downloadViewModel.deleteAll()
                        }
                    }
                    R.id.clear_queue -> {
                        UiUtil.showGenericDeleteAllDialog(requireContext()) {
                            downloadViewModel.cancelAllDownloads()
                        }
                    }
                }
            }catch (e: Exception){
                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
            }

            true
        }
    }

    fun scrollToActive(){
        selectedTabIndex = 0
        viewPager2.setCurrentItem(0, true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("selected_download_tab", selectedTabIndex)
    }
}