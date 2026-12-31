package com.kirinyt.app.database.viewmodel

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import androidx.work.WorkManager
import com.kirinyt.app.App
import com.kirinyt.app.BuildConfig
import com.kirinyt.app.database.DBManager
import com.kirinyt.app.database.models.RestoreAppDataItem
import com.kirinyt.app.database.models.SearchSettingsItem
import com.kirinyt.app.database.repository.CommandTemplateRepository
import com.kirinyt.app.database.repository.CookieRepository
import com.kirinyt.app.database.repository.DownloadRepository
import com.kirinyt.app.database.repository.HistoryRepository
import com.kirinyt.app.database.repository.ObserveSourcesRepository
import com.kirinyt.app.database.repository.SearchHistoryRepository
import com.kirinyt.app.ui.more.settings.SettingsRegistry
import com.kirinyt.app.util.BackupSettingsUtil
import com.kirinyt.app.util.BackupFormatUtil
import com.kirinyt.app.util.FileUtil
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar


class SettingsViewModel(private val application: Application) : AndroidViewModel(application) {
    private val workManager : WorkManager = WorkManager.getInstance(application)
    private val preferences : SharedPreferences = PreferenceManager.getDefaultSharedPreferences(application)

    private val historyRepository : HistoryRepository
    private val downloadRepository : DownloadRepository
    private val cookieRepository : CookieRepository
    private val commandTemplateRepository : CommandTemplateRepository
    private val searchHistoryRepository : SearchHistoryRepository
    private val observeSourcesRepository : ObserveSourcesRepository

    private val _settingsFlow = MutableStateFlow<List<SearchSettingsItem>>(emptyList())
    val settingsFlow: StateFlow<Pair<List<SearchSettingsItem>, String>>
    private val _searchQuery = MutableStateFlow("")

    init {
        val dbManager = DBManager.getInstance(application)
        historyRepository = HistoryRepository(dbManager.historyDao)
        downloadRepository = DownloadRepository(dbManager.downloadDao)
        cookieRepository = CookieRepository(dbManager.cookieDao)
        commandTemplateRepository = CommandTemplateRepository(dbManager.commandTemplateDao)
        searchHistoryRepository = SearchHistoryRepository(dbManager.searchHistoryDao)
        observeSourcesRepository = ObserveSourcesRepository(dbManager.observeSourcesDao)

        settingsFlow = combine(_settingsFlow, _searchQuery) { items, query ->
            if (query.isBlank()) {
                Pair(emptyList(), "")
            } else {
                Pair(items, query)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Pair(emptyList(), ""))
    }

    fun indexSearchSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val indexedItems = SettingsRegistry.indexAll(App.instance)
            _settingsFlow.emit(indexedItems)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    suspend fun backup(items: List<String> = listOf(), format: String? = null) : Result<String> {
        var list = items
        if (list.isEmpty()) {
            list = listOf("settings", "downloads", "queued", "scheduled", "cancelled", "errored", "saved", "cookies", "templates", "shortcuts", "searchHistory", "observeSources")
        }

        val selectedFormat = format
            ?: preferences.getString("backup_format", "kyt")
            ?: "kyt"

        val json = JsonObject()
        json.addProperty("app", "KirinYT_backup")
        json.addProperty("backup_schema_version", 1)
        list.forEach {
            runCatching {
                when(it){
                    "settings" -> json.add("settings", BackupSettingsUtil.backupSettings(preferences))
                    "downloads" -> json.add("downloads", BackupSettingsUtil.backupHistory(historyRepository))
                    "queued" -> json.add("queued", BackupSettingsUtil.backupQueuedDownloads(downloadRepository))
                    "scheduled" -> json.add("scheduled", BackupSettingsUtil.backupScheduledDownloads(downloadRepository))
                    "cancelled" -> json.add("cancelled", BackupSettingsUtil.backupCancelledDownloads(downloadRepository))
                    "errored" -> json.add("errored", BackupSettingsUtil.backupErroredDownloads(downloadRepository))
                    "saved" -> json.add("saved", BackupSettingsUtil.backupSavedDownloads(downloadRepository))
                    "cookies" -> json.add("cookies", BackupSettingsUtil.backupCookies(cookieRepository))
                    "templates" -> json.add("templates", BackupSettingsUtil.backupCommandTemplates(commandTemplateRepository))
                    "shortcuts" -> json.add("shortcuts", BackupSettingsUtil.backupShortcuts(commandTemplateRepository))
                    "searchHistory" -> json.add("search_history", BackupSettingsUtil.backupSearchHistory(searchHistoryRepository))
                    "observeSources" -> json.add("observe_sources", BackupSettingsUtil.backupObserveSources(observeSourcesRepository))
                }
            }.onFailure {err ->
                return Result.failure(err)
            }
        }

        val currentTime = Calendar.getInstance()
        val dir = File(FileUtil.getBackupPath(application))
        dir.mkdirs()

        val extension = BackupFormatUtil.fileExtension(selectedFormat)
        val saveFile = File(
            "${dir.absolutePath}/KirinYT_Backup_${BuildConfig.VERSION_NAME}_${currentTime.get(Calendar.YEAR)}-${currentTime.get(Calendar.MONTH) + 1}-${currentTime.get(Calendar.DAY_OF_MONTH)}_${currentTime.get(Calendar.HOUR)}-${currentTime.get(Calendar.MINUTE)}-${currentTime.get(Calendar.SECOND)}.${extension}"
        )
        val backupJson = GsonBuilder().setPrettyPrinting().create().toJson(json)
        val encodedBackup = BackupFormatUtil.encode(backupJson, selectedFormat)

        withContext(Dispatchers.IO) {
            if (saveFile.exists()) saveFile.delete()
            saveFile.writeBytes(encodedBackup)
            FileUtil.scanMedia(listOf(saveFile.absolutePath), application)
        }

        return Result.success(saveFile.absolutePath)
    }

    suspend fun restoreData(data: RestoreAppDataItem, context: Context, resetData: Boolean = false) : Boolean {
        val result = kotlin.runCatching {
            data.settings?.apply {
                val prefs = this
                PreferenceManager.getDefaultSharedPreferences(context).edit(commit = true){
                    if (resetData) clear()
                    prefs.forEach {
                        val key = it.key
                        when(it.type){
                            "String" -> {
                                putString(key, it.value)
                            }
                            "Boolean" -> {
                                putBoolean(key, it.value.toBoolean())
                            }
                            "Int" -> {
                                putInt(key, it.value.toInt())
                            }
                            "Long" -> putLong(key, it.value.toLong())
                            "Float" -> putFloat(key, it.value.toFloat())
                            "StringSetJson" -> {
                                val values = JsonParser.parseString(it.value).asJsonArray.map { value -> value.asString }
                                putStringSet(key, values.toSet())
                            }
                            "HashSet" -> {
                                val value = it.value.replace("(\")|(\\[)|(])|([ \\t])".toRegex(), "").split(",")
                                putStringSet(key, value.toHashSet())
                            }
                        }
                    }
                }
            }


            data.downloads?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) historyRepository.deleteAll(false)
                    data.downloads!!.forEach {
                        historyRepository.insert(it)
                    }
                }
            }

            data.queued?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) downloadRepository.deleteQueued()
                    data.queued!!.forEach {
                        downloadRepository.insert(it)
                    }
                    downloadRepository.startDownloadWorker(listOf(), application)
                }
            }

            data.scheduled?.apply {
                withContext(Dispatchers.IO) {
                    if (resetData) downloadRepository.deleteScheduled()
                    data.scheduled!!.forEach {
                        downloadRepository.insert(it)
                    }
                    if (data.scheduled!!.isNotEmpty()) {
                        downloadRepository.startDownloadWorker(data.scheduled!!, application)
                    }
                }
            }

            data.cancelled?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) downloadRepository.deleteCancelled()
                    data.cancelled!!.forEach {
                        downloadRepository.insert(it)
                    }
                }
            }

            data.errored?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) downloadRepository.deleteErrored()
                    data.errored!!.forEach {
                        downloadRepository.insert(it)
                    }
                }
            }

            data.saved?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) downloadRepository.deleteSaved()
                    data.saved!!.forEach {
                        downloadRepository.insert(it)
                    }
                }
            }

            data.cookies?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) cookieRepository.deleteAll()
                    data.cookies!!.forEach {
                        cookieRepository.insert(it)
                    }
                }
            }

            data.templates?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) commandTemplateRepository.deleteAll()
                    data.templates!!.forEach {
                        commandTemplateRepository.insert(it)
                    }
                }
            }

            data.shortcuts?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) commandTemplateRepository.deleteAllShortcuts()
                    data.shortcuts!!.forEach {
                        commandTemplateRepository.insertShortcut(it)
                    }
                }
            }

            data.searchHistory?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) searchHistoryRepository.deleteAll()
                    data.searchHistory!!.forEach {
                        searchHistoryRepository.insert(it.query)
                    }
                }
            }

            data.observeSources?.apply {
                withContext(Dispatchers.IO){
                    if (resetData) observeSourcesRepository.deleteAll()
                    data.observeSources!!.forEach {
                        observeSourcesRepository.insert(it)
                    }
                }
            }

        }

        return result.isSuccess
    }

}