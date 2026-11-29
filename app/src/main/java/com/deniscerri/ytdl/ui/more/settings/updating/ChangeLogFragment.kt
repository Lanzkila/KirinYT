package com.kirinyt.app.ui.more.settings.updating

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kirinyt.app.R
import com.kirinyt.app.database.models.GithubRelease
import com.kirinyt.app.ui.adapter.ChangelogAdapter
import com.kirinyt.app.ui.more.settings.SettingsActivity
import com.kirinyt.app.util.Extensions.enableFastScroll
import com.kirinyt.app.util.UpdateUtil
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ChangeLogFragment : Fragment() {
    private lateinit var recyclerView: RecyclerView
    private lateinit var listAdapter: ChangelogAdapter
    private lateinit var filterGroup: MaterialButtonToggleGroup
    private lateinit var loadingState: LinearLayout
    private lateinit var emptyState: LinearLayout
    private lateinit var errorState: LinearLayout
    private lateinit var emptyMessage: TextView
    private lateinit var errorMessage: TextView
    private lateinit var releaseCount: TextView
    private lateinit var updateUtil: UpdateUtil

    private var allReleases: List<GithubRelease> = emptyList()
    private var loadJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        (activity as SettingsActivity).changeTopAppbarTitle(getString(R.string.changelog))
        updateUtil = UpdateUtil(requireContext())
        return inflater.inflate(R.layout.fragment_changelog, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recycler_view)
        filterGroup = view.findViewById(R.id.release_filter_group)
        loadingState = view.findViewById(R.id.loading_state)
        emptyState = view.findViewById(R.id.empty_state)
        errorState = view.findViewById(R.id.error_state)
        emptyMessage = view.findViewById(R.id.empty_message)
        errorMessage = view.findViewById(R.id.error_message)
        releaseCount = view.findViewById(R.id.release_count)

        listAdapter = ChangelogAdapter(requireActivity())
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = listAdapter
        recyclerView.enableFastScroll()

        filterGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked && allReleases.isNotEmpty()) {
                showFilteredReleases(checkedId)
            }
        }

        view.findViewById<MaterialButton>(R.id.retry_button).setOnClickListener {
            loadReleases()
        }

        loadReleases()
    }

    private fun loadReleases() {
        loadJob?.cancel()
        loadingState.isVisible = true
        recyclerView.isVisible = false
        emptyState.isVisible = false
        errorState.isVisible = false
        releaseCount.isVisible = false

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = updateUtil.fetchGithubReleases()
            if (!isAdded) return@launch

            loadingState.isVisible = false
            result.onSuccess { releases ->
                allReleases = releases
                listAdapter.setLatestReleaseTag(releases.firstOrNull()?.tag_name)
                showFilteredReleases(filterGroup.checkedButtonId)
            }.onFailure {
                allReleases = emptyList()
                errorMessage.setText(R.string.changelog_load_error)
                errorState.isVisible = true
            }
        }
    }

    private fun showFilteredReleases(checkedId: Int) {
        val filtered = when (checkedId) {
            R.id.filter_stable -> allReleases.filterNot { it.prerelease }
            R.id.filter_beta -> allReleases.filter { it.prerelease }
            else -> allReleases
        }

        listAdapter.submitList(filtered)
        releaseCount.text = getString(R.string.changelog_release_count, filtered.size)
        releaseCount.isVisible = allReleases.isNotEmpty()
        recyclerView.isVisible = filtered.isNotEmpty()
        emptyState.isVisible = filtered.isEmpty()

        emptyMessage.setText(
            if (allReleases.isEmpty()) {
                R.string.changelog_empty
            } else {
                R.string.changelog_no_matching_releases
            }
        )
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        loadJob = null
        super.onDestroyView()
    }
}
