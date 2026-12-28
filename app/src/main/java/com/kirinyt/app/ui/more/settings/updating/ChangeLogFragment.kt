package com.kirinyt.app.ui.more.settings.updating

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kirinyt.app.R
import com.kirinyt.app.ui.adapter.ChangelogAdapter
import com.kirinyt.app.ui.more.settings.SettingsActivity
import com.kirinyt.app.util.Extensions.enableFastScroll
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ChangeLogFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var listAdapter: ChangelogAdapter
    private lateinit var loadingState: LinearLayout
    private lateinit var emptyState: LinearLayout
    private lateinit var errorState: LinearLayout
    private lateinit var releaseCount: TextView
    private lateinit var errorDetails: TextView

    private val changelogRepository = ChangelogRepository()
    private var loadJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        (activity as SettingsActivity).changeTopAppbarTitle(
            getString(R.string.changelog)
        )
        return inflater.inflate(R.layout.fragment_changelog, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recycler_view)
        loadingState = view.findViewById(R.id.loading_state)
        emptyState = view.findViewById(R.id.empty_state)
        errorState = view.findViewById(R.id.error_state)
        releaseCount = view.findViewById(R.id.release_count)
        errorDetails = view.findViewById(R.id.error_details)

        listAdapter = ChangelogAdapter(requireActivity())
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = listAdapter
        recyclerView.enableFastScroll()

        loadReleases()
    }

    private fun loadReleases() {
        loadJob?.cancel()
        loadingState.isVisible = true
        recyclerView.isVisible = false
        emptyState.isVisible = false
        errorState.isVisible = false
        releaseCount.text = getString(R.string.changelog_loading_count)

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = changelogRepository.fetchReleases()
            if (!isAdded) return@launch

            loadingState.isVisible = false
            result.fold(
                onSuccess = { releases ->
                    releaseCount.text = getString(
                        R.string.changelog_release_count,
                        releases.size
                    )

                    if (releases.isEmpty()) {
                        emptyState.isVisible = true
                        return@fold
                    }

                    listAdapter.setLatestReleaseTag(releases.firstOrNull()?.tag_name)
                    listAdapter.submitList(releases)
                    recyclerView.isVisible = true
                },
                onFailure = { error ->
                    releaseCount.text = getString(R.string.changelog_unavailable_count)
                    errorDetails.text = error.localizedMessage
                        ?.replace(Regex("\\s+"), " ")
                        ?.take(MAX_ERROR_MESSAGE_LENGTH)
                        .orEmpty()
                    errorDetails.isVisible = errorDetails.text.isNotBlank()
                    errorState.isVisible = true
                }
            )
        }
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        loadJob = null
        super.onDestroyView()
    }

    private companion object {
        const val MAX_ERROR_MESSAGE_LENGTH = 180
    }
}
