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
    private lateinit var buildSelector: TextInputLayout
    private lateinit var buildDropdown: MaterialAutoCompleteTextView

    private var isShowingPrerelease = false
    private var prereleaseFamilies: List<Pair<String, List<ChangelogRelease>>> = emptyList()
    private var selectedPrereleaseFamily: Pair<String, List<ChangelogRelease>>? = null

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
        buildSelector = view.findViewById(R.id.build_selector)
        buildDropdown = view.findViewById(R.id.build_dropdown)

        filterGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) showChannel(checkedId == R.id.changelog_filter_prerelease)
        }
        versionDropdown.setOnItemClickListener { _, _, position, _ ->
            if (isShowingPrerelease) {
                showPrereleaseFamily(position)
            } else {
                showSelectedRelease(filteredReleases.getOrNull(position))
            }
        }
        buildDropdown.setOnItemClickListener { _, _, position, _ ->
            selectedPrereleaseFamily?.second?.getOrNull(position)?.let { release ->
                selectedPrereleaseFamily?.first?.let { familyVersion ->
                    changelogPreferences().edit()
                        .putString(prereleaseBuildPreferenceKey(familyVersion), release.tag_name)
                        .apply()
                }
                showSelectedRelease(release)
            }
        }
        retryButton.setOnClickListener { loadReleases() }

        listAdapter = ChangelogAdapter(requireActivity())
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = listAdapter
        recyclerView.enableFastScroll()
        filterGroup.isVisible = false
        versionSelector.isVisible = false
        buildSelector.isVisible = false

        loadReleases()
    }

    private fun loadReleases() {
        loadJob?.cancel()
        loadingState.isVisible = true
        recyclerView.isVisible = false
        filterGroup.isVisible = false
        versionSelector.isVisible = false
        buildSelector.isVisible = false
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
        this.isShowingPrerelease = isPrerelease
        val channelReleases = allReleases.filter { it.prerelease == isPrerelease }
        filteredReleases = channelReleases

        releaseCount.text = getString(
            R.string.changelog_release_count,
            channelReleases.size
        )
        listAdapter.setLatestReleaseTag(channelReleases.firstOrNull()?.tag_name)
        versionSelector.isEnabled = channelReleases.isNotEmpty()
        versionDropdown.isEnabled = channelReleases.isNotEmpty()

        if (isPrerelease) {
            versionSelector.hint = getString(R.string.changelog_version_family)
            prereleaseFamilies = channelReleases
                .groupBy { it.displayVersion }
                .map { (familyVersion, releases) -> familyVersion to releases }

            val familyLabels = prereleaseFamilies.map { (familyVersion, releases) ->
                if (releases.size > 1) {
                    getString(R.string.changelog_family_build_count, familyVersion, releases.size)
                } else {
                    familyVersion
                }
            }
            versionDropdown.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, familyLabels)
            )

            val rememberedFamily = changelogPreferences()
                .getString(KEY_LAST_PRERELEASE_FAMILY, null)
            val selectedIndex = prereleaseFamilies.indexOfFirst { it.first == rememberedFamily }
                .takeIf { it >= 0 } ?: 0
            showPrereleaseFamily(selectedIndex)
        } else {
            // Stable intentionally keeps its existing one-dropdown-per-release behavior.
            prereleaseFamilies = emptyList()
            selectedPrereleaseFamily = null
            buildSelector.isVisible = false
            versionSelector.hint = getString(R.string.changelog_version)

            val labels = channelReleases.map { it.dropdownLabel }
            versionDropdown.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
            )
            val selected = channelReleases.firstOrNull()
            versionDropdown.setText(selected?.dropdownLabel.orEmpty(), false)
            showSelectedRelease(selected)
        }
    }

    private fun showPrereleaseFamily(position: Int) {
        val family = prereleaseFamilies.getOrNull(position) ?: run {
            selectedPrereleaseFamily = null
            buildSelector.isVisible = false
            showSelectedRelease(null)
            return
        }
        selectedPrereleaseFamily = family
        changelogPreferences().edit()
            .putString(KEY_LAST_PRERELEASE_FAMILY, family.first)
            .apply()

        val familyLabel = if (family.second.size > 1) {
            getString(R.string.changelog_family_build_count, family.first, family.second.size)
        } else {
            family.first
        }
        versionDropdown.setText(familyLabel, false)

        val familyReleases = family.second
        val buildLabels = familyReleases.map(::buildDropdownLabel)
        buildDropdown.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, buildLabels)
        )
        buildSelector.isVisible = familyReleases.size > 1
        buildSelector.isEnabled = familyReleases.size > 1
        buildDropdown.isEnabled = familyReleases.size > 1

        val rememberedTag = changelogPreferences()
            .getString(prereleaseBuildPreferenceKey(family.first), null)
        val selected = familyReleases.firstOrNull { it.tag_name == rememberedTag }
            ?: familyReleases.firstOrNull()
        buildDropdown.setText(selected?.let(::buildDropdownLabel).orEmpty(), false)
        selected?.let {
            changelogPreferences().edit()
                .putString(prereleaseBuildPreferenceKey(family.first), it.tag_name)
                .apply()
        }
        showSelectedRelease(selected)
    }

    private fun buildDropdownLabel(release: ChangelogRelease): String {
        val build = release.legacyBuildNumber
        val isBeta = release.tag_name.contains("-beta", ignoreCase = true)
        return when {
            build != null && isBeta -> getString(R.string.changelog_build_beta_option, build)
            build != null -> getString(R.string.changelog_build_option, build)
            isBeta -> getString(R.string.changelog_beta_base_release)
            else -> getString(R.string.changelog_base_release)
        }
    }

    private fun changelogPreferences() =
        requireContext().getSharedPreferences(PREFERENCES_NAME, 0)

    private fun prereleaseBuildPreferenceKey(familyVersion: String) =
        "$KEY_PRERELEASE_BUILD_PREFIX$familyVersion"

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
        const val PREFERENCES_NAME = "changelog_ui_state"
        const val KEY_LAST_PRERELEASE_FAMILY = "last_prerelease_family"
        const val KEY_PRERELEASE_BUILD_PREFIX = "prerelease_build_"
    }
}
