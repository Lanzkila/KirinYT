package com.kirinyt.app.database.viewmodel

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Application
import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.preference.PreferenceManager
import com.kirinyt.app.App
import com.kirinyt.app.R
import com.kirinyt.app.database.DBManager
import com.kirinyt.app.database.dao.ResultDao
import com.kirinyt.app.database.models.ChapterItem
import com.kirinyt.app.database.models.Format
import com.kirinyt.app.database.models.ResultItem
import com.kirinyt.app.database.models.SearchHistoryItem
import com.kirinyt.app.database.repository.CustomHomeFeedSources
import com.kirinyt.app.database.repository.ResultRepository
import com.kirinyt.app.database.repository.SearchHistoryRepository
import com.kirinyt.app.util.NotificationUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.CancellationException
import kotlin.collections.filter


private const val KEY_LAST_HOME_FEED_SIGNATURE = "last_home_feed_signature"
private const val KEY_HOME_FEED_REFRESH_REQUIRED = "home_feed_refresh_required"

@OptIn(ExperimentalCoroutinesApi::class)
class ResultViewModel(private val application: Application) : AndroidViewModel(application) {
    private val tag: String = "ResultViewModel"
    val repository : ResultRepository
    private val searchHistoryRepository : SearchHistoryRepository
    val playlistFilter = MutableStateFlow("")

    var paginatedItems : Flow<PagingData<ResultItem>>
    var totalCount = MutableStateFlow(0)
    var firstResult = MutableStateFlow<ResultItem?>(null)
    var playlistResults : StateFlow<List<String>>


    private val notificationUtil: NotificationUtil
    private val dao: ResultDao
    data class ResultsUiState(
        var processing: Boolean,
        var errorMessage: String?,
        var canContinueOnError: Boolean = false
    )

    val uiState: MutableStateFlow<ResultsUiState> = MutableStateFlow(ResultsUiState(
        processing = false,
        errorMessage = null,
    ))


    val updatingData: MutableStateFlow<Boolean> = MutableStateFlow(false)
    var updateResultData: MutableStateFlow<List<ResultItem?>?> = MutableStateFlow(null)
    private var updateResultDataJob : Job? = null

    val updatingFormats: MutableStateFlow<Boolean> = MutableStateFlow(false)
    var updateFormatsResultData: MutableStateFlow<MutableList<Format>?> = MutableStateFlow(null)
    private var updateFormatsResultDataJob: Job? = null

    private var parsingQueries: Job? = null
    private var parsingQueriesJobList : MutableList<Job> = mutableListOf()

    private val sharedPreferences: SharedPreferences
    private val homeFeedRefreshMutex = Mutex()
    val homeFeedRefreshing = MutableStateFlow(false)
    val homeFeedRefreshErrors = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        val dbManager = DBManager.getInstance(application)
        dao = dbManager.resultDao
        val commandTemplateDao = dbManager.commandTemplateDao
        repository = ResultRepository(dao, commandTemplateDao, getApplication<Application>().applicationContext)
        searchHistoryRepository = SearchHistoryRepository(DBManager.getInstance(application).searchHistoryDao)

        playlistResults = dao.getDistinctPlaylistNamesFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        val filters = listOf(dao.getResultsFlow(), playlistFilter)
        paginatedItems = combine(filters) { f ->
            val playlistF = f[1] as String
            var pager = Pager(
                config = PagingConfig(pageSize = 20, initialLoadSize = 20, prefetchDistance = 1),
                pagingSourceFactory = {
                    dao.getPaginatedFilteredFlow(playlistF)
                }
            ).flow

            withContext(Dispatchers.IO) {
                firstResult.value = dao.getFirstMatchingResult(playlistF)
                totalCount.value = repository.getFilteredIDs(playlistFilter.value).size
            }

            pager
        }.flatMapLatest { it }

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(application)
        notificationUtil = NotificationUtil(application)
    }

    fun setPlaylistFilter(p: String){
        playlistFilter.value = p
    }

    private fun resetPlaylistFilter() = viewModelScope.launch(Dispatchers.Main) {
        playlistFilter.value = ""
    }

    private fun currentHomeFeedSignature(): String {
        val source = sharedPreferences.getString("recommendations_home", "").orEmpty()
        return if (source == "custom") {
            "$source\n${CustomHomeFeedSources.signature(
                sharedPreferences.getString("custom_home_recommendation_url", "")
            )}"
        } else {
            source
        }
    }

    fun invalidateHomeFeedCache() {
        sharedPreferences.edit()
            .putBoolean(KEY_HOME_FEED_REFRESH_REQUIRED, true)
            .apply()
    }

    fun checkTrending() = viewModelScope.launch(Dispatchers.IO) {
        try {
            val source = sharedPreferences.getString("recommendations_home", "").orEmpty()
            val refreshRequired = sharedPreferences.getBoolean(KEY_HOME_FEED_REFRESH_REQUIRED, false)
            if (source.isBlank() && !refreshRequired) return@launch

            val item = repository.getFirstResult()
            val signature = currentHomeFeedSignature()
            val previousSignature = sharedPreferences.getString(KEY_LAST_HOME_FEED_SIGNATURE, null)
            val firstFeedLoad = item == null && previousSignature == null && source.isNotBlank()
            val sourceChanged = previousSignature != null && previousSignature != signature
            val legacyTrendingExpired = previousSignature == null &&
                item != null &&
                item.playlistTitle == getApplication<App>().getString(R.string.trendingPlaylist) &&
                item.creationTime < (System.currentTimeMillis() / 1000) - 86400

            if (refreshRequired || firstFeedLoad || sourceChanged || legacyTrendingExpired) {
                refreshHomeRecommendations()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e(tag, "Unable to check Home feed freshness", error)
            homeFeedRefreshErrors.tryEmit(Unit)
        }
    }

    suspend fun refreshHomeRecommendations(): Result<Unit> = homeFeedRefreshMutex.withLock {
        withContext(Dispatchers.IO) {
            val source = sharedPreferences.getString("recommendations_home", "").orEmpty()
            val refreshRequired = sharedPreferences.getBoolean(KEY_HOME_FEED_REFRESH_REQUIRED, false)
            if (source.isBlank() && !refreshRequired) {
                return@withContext Result.success(Unit)
            }

            homeFeedRefreshing.value = true
            val requestedSignature = currentHomeFeedSignature()
            try {
                if (source.isBlank()) {
                    repository.deleteAll()
                    repository.itemCount.value = 0
                    playlistFilter.value = ""
                } else {
                    repository.getHomeRecommendations()
                }

                if (currentHomeFeedSignature() != requestedSignature) {
                    throw CancellationException("Home feed settings changed during refresh")
                }

                sharedPreferences.edit()
                    .putString(KEY_LAST_HOME_FEED_SIGNATURE, requestedSignature)
                    .putBoolean(KEY_HOME_FEED_REFRESH_REQUIRED, false)
                    .apply()

                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(tag, "Unable to refresh Home feed", error)
                homeFeedRefreshErrors.tryEmit(Unit)
                Result.failure(error)
            } finally {
                homeFeedRefreshing.value = false
            }
        }
    }

    fun cancelParsingQueries(){
        parsingQueries?.cancel()
        parsingQueriesJobList.forEach { it.cancel() }
        parsingQueriesJobList.clear()
        uiState.update { it.copy(processing = false) }
    }

    private suspend fun parseQueriesImpl(inputQueries: List<String>, onResult: (list: List<ResultItem?>) -> Unit) {
        if (inputQueries.size > 1){
            repository.itemCount.value = inputQueries.size
        }
        val resetResults = inputQueries.size == 1
        uiState.update {it.copy(processing = true, errorMessage = null)}

        val res = mutableListOf<ResultItem?>()
        val requestSemaphore = Semaphore(10)

        try {
            coroutineScope {
                inputQueries.forEach { inputQuery ->
                    launch(Dispatchers.IO) {
                        requestSemaphore.withPermit {
                            try {
                                val results = repository.getResultsFromSource(inputQuery, resetResults)
                                synchronized(res) { res.addAll(results) }
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                if (isActive) {
                                    uiState.update { it.copy(processing = false, errorMessage = e.message.toString()) }
                                }
                            }
                        }
                    }
                }
            }

            if (currentCoroutineContext().isActive) {
                onResult(res)
            }

        } catch (e: CancellationException) {
            Log.d(tag, "Parsing queries cancelled.")
        } finally {
            uiState.update { it.copy(processing = false) }
            if (!isForegrounded() && inputQueries.size > 1) {
                notificationUtil.showQueriesFinished()
            }
        }
    }

    suspend fun parseQueries(inputQueries: List<String>, onResult: (list: List<ResultItem?>) -> Unit) {
        if (parsingQueries == null || parsingQueries?.isCancelled == true || parsingQueries?.isCompleted == true) {
            parsingQueries = viewModelScope.launch(Dispatchers.IO) {
                parseQueriesImpl(inputQueries) {
                    onResult(it)
                }
            }
        }else{
            onResult(listOf())
        }
    }

    private fun isForegrounded(): Boolean {
        return kotlin.runCatching {
            val appProcessInfo = RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(appProcessInfo)
            appProcessInfo.importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
                    appProcessInfo.importance == RunningAppProcessInfo.IMPORTANCE_VISIBLE
        }.getOrElse { true }
    }



    fun insert(items: ArrayList<ResultItem?>) = viewModelScope.launch(Dispatchers.IO){
        items.forEach {
            repository.insert(it!!)
        }
    }

    suspend fun deleteAll() = viewModelScope.launch(Dispatchers.IO) {
        repository.deleteAll()
        resetPlaylistFilter()
    }

    fun update(item: ResultItem) = viewModelScope.launch(Dispatchers.IO){
        repository.update(item)
    }

    fun getItemByURL(url: String) : ResultItem? {
        return repository.getItemByURL(url)
    }

    fun getAllByURL(url: String) : List<ResultItem> {
        return repository.getAllByURL(url)
    }

    fun getByID(id: Long) : ResultItem? {
        return repository.getItemByID(id)
    }

    fun addSearchQueryToHistory(query: String) = viewModelScope.launch(Dispatchers.IO) {
        val allQueries = searchHistoryRepository.getAll()
        if (allQueries.none { it.query == query }){
            searchHistoryRepository.insert(query)
        }

    }

    fun removeSearchQueryFromHistory(query: String) = viewModelScope.launch(Dispatchers.IO) {
        val allQueries = searchHistoryRepository.getAll()
        if (allQueries.any { it.query == query }){
            searchHistoryRepository.delete(query)
        }

    }

    fun deleteAllSearchQueryHistory() = viewModelScope.launch(Dispatchers.IO){
        searchHistoryRepository.deleteAll()
    }

    fun getSearchHistory() : List<SearchHistoryItem> {
        return searchHistoryRepository.getAll()
    }

    fun deleteSelected(selectedItems : List<Long>) = viewModelScope.launch(Dispatchers.IO) {
        selectedItems.forEach {
            repository.delete(it)
        }
    }


    suspend fun updateItemData(res: ResultItem){
        if (updateResultDataJob?.isActive == true) return
        updateResultData.emit(null)
        updateResultData.value = null

        updateResultDataJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                updatingData.value = true
                parseQueriesImpl(listOf(res.url)) { result ->
                    if (isActive) {
                        updateResultData.value = result
                    }
                }
            } catch (e: CancellationException) {
            } finally {
                updatingData.emit(false)
                updatingData.value = false

            }
        }
    }

    suspend fun cancelUpdateItemData() = viewModelScope.launch(Dispatchers.IO) {
        updateResultDataJob?.cancel(CancellationException())
        updatingData.emit(false)
        updatingData.value = false
        updateResultData.emit(null)
        updateResultData.value = null
    }

    suspend fun cancelUpdateFormatsItemData() = viewModelScope.launch(Dispatchers.IO) {
        updatingFormats.emit(false)
        updatingFormats.value = false
        updateFormatsResultData.emit(null)
        updateFormatsResultData.value = null
        updateFormatsResultDataJob?.cancel(CancellationException())
    }

    suspend fun updateFormatItemData(result: ResultItem){
        if (updateFormatsResultDataJob?.isActive == true) return
        updateFormatsResultData.emit(null)
        updateFormatsResultData.value = null

        updateFormatsResultDataJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                updatingFormats.value = true
                val formats = getFormats(result.url)
                ensureActive()
                if (formats.isNotEmpty()) {
                    getItemByURL(result.url)?.apply {
                        this.formats = formats.toMutableList()
                        update(this)
                    }
                    updateFormatsResultData.emit(formats.toMutableList())
                }
            } catch (e: CancellationException) {

            } catch (e: Exception) {
                uiState.update {
                    it.copy(processing = false, errorMessage = e.message.toString())
                }
                Log.e(tag, "Error updating formats: $e")
            } finally {
                updatingFormats.emit(false)
                updatingFormats.value = false
            }
        }
    }

    data class MultipleFormatProgress(
        val url: String,
        val formats: List<Format>,
        val unavailable : Boolean = false,
        val unavailableMessage: String = ""
    )


    fun getFormats(url: String, source: String? = null) : List<Format> {
        return repository.getFormats(url, source)
    }

    suspend fun getFormatsMultiple(urls: List<String>, source: String? = null, progress: (progress: MultipleFormatProgress) -> Unit) : MutableList<MutableList<Format>> {
        val res = repository.getFormatsMultiple(urls, source) {
            progress(it)
        }
        return res
    }

    fun getResultsBetweenTwoItems(item1: Long, item2: Long) : List<ResultItem>{
        return dao.getResultsBetweenTwoItems(item1, item2)
    }

    fun getSearchSuggestions(searchQuery: String) : ArrayList<String> {
        return repository.getSearchSuggestions(searchQuery)
    }

    fun getStreamingUrlAndChapters(url: String) : Pair<List<String>, List<ChapterItem>?> {
        return repository.getStreamingUrlAndChapters(url)
    }

    fun getItemIDsNotPresentIn(not: List<Long>) : List<Long> {
        val ids = repository.getFilteredIDs(playlistFilter.value)
        return ids.filter { !not.contains(it) }
    }

    fun getAllIds() : List<Long> {
        return repository.getFilteredIDs(playlistFilter.value)
    }

    fun reverseResults(resultItems: List<Long>): List<Long> {
        val latestResult = resultItems.max()
        val newIdsMap = mutableListOf<Pair<Long, Long>>()

        var i = 0
        resultItems.reversed().forEach {
            newIdsMap.add(Pair(it, latestResult + (++i)))
        }

        viewModelScope.launch(Dispatchers.IO) {
            delay(1000)
            newIdsMap.forEach {
                repository.updateID(it.first, it.second)
            }
        }

        return newIdsMap.map { it.second }
    }
}