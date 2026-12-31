package com.kirinyt.app.ui.more.settings.updating

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout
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
    private lateinit var emptyMessage: TextView
    private lateinit var retryButton: MaterialButton
    private lateinit var filterGroup: MaterialButtonToggleGroup
    private lateinit var versionSelector: TextInputLayout
    private lateinit var versionDropdown: MaterialAutoCompleteTextView

    private var allReleases: List<ChangelogRelease> = emptyList()
    private var filteredReleases: List<ChangelogRelease> = emptyList()

    private lateinit var changelogRepository: ChangelogRepository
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
        emptyMessage = view.findViewById(R.id.empty_message)
        retryButton = view.findViewById(R.id.changelog_retry)
        changelogRepository = ChangelogRepository(requireContext())
        filterGroup = view.findViewById(R.id.release_filter)
        versionSelector = view.findViewById(R.id.version_selector)
        versionDropdown = view.findViewById(R.id.version_dropdown)

        filterGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) showChannel(checkedId == R.id.changelog_filter_prerelease)
        }
        versionDropdown.setOnItemClickListener { _, _, position, _ ->
            showSelectedRelease(filteredReleases.getOrNull(position))
        }
        retryButton.setOnClickListener { loadReleases() }

        listAdapter = ChangelogAdapter(requireActivity())
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = listAdapter
        recyclerView.enableFastScroll()
        filterGroup.isVisible = false
        versionSelector.isVisible = false

        loadReleases()
    }

    private fun loadReleases() {
        loadJob?.cancel()
        loadingState.isVisible = true
        recyclerView.isVisible = false
        filterGroup.isVisible = false
        versionSelector.isVisible = false
        emptyState.isVisible = false
        errorState.isVisible = false
        retryButton.isVisible = false
        releaseCount.text = getString(R.string.changelog_loading_count)

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = changelogRepository.fetchReleases()
            if (!isAdded) return@launch

            loadingState.isVisible = false
            result.fold(
                onSuccess = { releases ->
                    retryButton.isVisible = false
                    allReleases = releases
                    filterGroup.isVisible = true
                    versionSelector.isVisible = true

                    val hasStable = releases.any { !it.prerelease }
                    filterGroup.check(
                        if (hasStable) R.id.changelog_filter_stable
                        else R.id.changelog_filter_prerelease
                    )
                    showChannel(isPrerelease = !hasStable)
                },
                onFailure = { error ->
                    releaseCount.text = getString(R.string.changelog_unavailable_count)
                    errorDetails.text = error.localizedMessage
                        ?.replace(Regex("\\s+"), " ")
                        ?.take(MAX_ERROR_MESSAGE_LENGTH)
                        .orEmpty()
                    errorDetails.isVisible = errorDetails.text.isNotBlank()
                    retryButton.isVisible = true
                    errorState.isVisible = true
                }
            )
        }
    }

    private fun showChannel(isPrerelease: Boolean) {
        val channelReleases = allReleases.filter { it.prerelease == isPrerelease }
        filteredReleases = channelReleases

        val labels = channelReleases.map { it.dropdownLabel }
        versionDropdown.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
        )
        versionSelector.isEnabled = channelReleases.isNotEmpty()
        versionDropdown.isEnabled = channelReleases.isNotEmpty()

        releaseCount.text = getString(
            R.string.changelog_release_count,
            channelReleases.size
        )
        listAdapter.setLatestReleaseTag(channelReleases.firstOrNull()?.tag_name)

        val selected = channelReleases.firstOrNull()
        versionDropdown.setText(selected?.dropdownLabel.orEmpty(), false)
        showSelectedRelease(selected)
    }

    private fun showSelectedRelease(release: ChangelogRelease?) {
        if (release == null) {
            listAdapter.submitList(emptyList())
            recyclerView.isVisible = false
            emptyMessage.text = getString(R.string.changelog_empty)
            emptyState.isVisible = true
            return
        }

        emptyState.isVisible = false
        recyclerView.isVisible = true
        listAdapter.submitList(listOf(release))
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
