package io.github.gamehacra.appscaler.ui

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.gamehacra.appscaler.compat.PrivilegeChecker
import io.github.gamehacra.appscaler.compat.PrivilegeStatus
import io.github.gamehacra.appscaler.compat.PrivilegedCompatBridge
import io.github.gamehacra.appscaler.data.AppFilter
import io.github.gamehacra.appscaler.data.AppRepository
import io.github.gamehacra.appscaler.data.LocaleHelper
import io.github.gamehacra.appscaler.data.ManagedApp
import io.github.gamehacra.appscaler.data.ScalePreferencesStore
import io.github.gamehacra.appscaler.domain.AppScaleController
import io.github.gamehacra.appscaler.domain.ApplyResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class LaunchPromptState(
    val packageName: String,
    val appLabel: String,
    val scalePercent: Int,
    val canLaunch: Boolean
)

sealed interface SnackbarEvent {
    data class ApplyFailed(val errorMessage: String) : SnackbarEvent
    data class Reapplied(val succeeded: Int, val total: Int) : SnackbarEvent
    data object NothingToReapply : SnackbarEvent
    data class ResetAllDone(val count: Int) : SnackbarEvent
    data class LaunchFailed(val appLabel: String) : SnackbarEvent
}

data class AppScalerUiState(
    val isLoading: Boolean = true,
    val isApplying: Boolean = false,
    val allApps: List<ManagedApp> = emptyList(),
    val filteredApps: List<ManagedApp> = emptyList(),
    val selectedFilter: AppFilter = AppFilter.USER,
    val onlyModified: Boolean = false,
    val showNonLaunchable: Boolean = false,
    val searchQuery: String = "",
    val filterCounts: Map<AppFilter, Int> = emptyMap(),
    val modifiedCount: Int = 0,
    val nativeWidth: Int = 1080,
    val nativeHeight: Int = 2400,
    val privilegeStatus: PrivilegeStatus,
    val selectedAppForSheet: ManagedApp? = null,
    val launchPrompt: LaunchPromptState? = null,
    val showSettingsSheet: Boolean = false,
    val showLanguageDialog: Boolean = false,
    val selectedLanguageTag: String = "",
    val showDiagnosticsDialog: Boolean = false,
    val showResetAllDialog: Boolean = false,
    val snackbarEvent: SnackbarEvent? = null
)

class AppScalerViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ScalePreferencesStore(application)
    private val bridge = PrivilegedCompatBridge(application)
    private val repository = AppRepository(application, store, bridge)
    private val controller = AppScaleController(application, store, bridge)

    private val _uiState = MutableStateFlow(
        AppScalerUiState(
            privilegeStatus = PrivilegeChecker.inspect(application),
            selectedLanguageTag = LocaleHelper.getSelectedLanguageTag(application)
        )
    )
    val uiState: StateFlow<AppScalerUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val status = PrivilegeChecker.inspect(getApplication())
            val (nativeW, nativeH) = repository.getNativeResolution()
            val apps = repository.loadApps()
            _uiState.update { state ->
                recomputeState(
                    state.copy(
                        isLoading = false,
                        allApps = apps,
                        nativeWidth = nativeW,
                        nativeHeight = nativeH,
                        privilegeStatus = status
                    )
                )
            }
        }
    }

    suspend fun loadIcon(packageName: String): Drawable? = repository.loadAppIcon(packageName)

    fun selectFilter(filter: AppFilter) {
        _uiState.update { recomputeState(it.copy(selectedFilter = filter)) }
    }

    fun toggleOnlyModified() {
        _uiState.update { recomputeState(it.copy(onlyModified = !it.onlyModified)) }
    }

    fun toggleShowNonLaunchable() {
        _uiState.update { recomputeState(it.copy(showNonLaunchable = !it.showNonLaunchable)) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { recomputeState(it.copy(searchQuery = query)) }
    }

    fun openScaleSheet(app: ManagedApp) {
        _uiState.update { it.copy(selectedAppForSheet = app) }
    }

    fun dismissScaleSheet() {
        _uiState.update { it.copy(selectedAppForSheet = null) }
    }

    fun dismissLaunchPrompt() {
        _uiState.update { it.copy(launchPrompt = null) }
    }

    fun openSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = true) }
    }

    fun dismissSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    fun openLanguageDialog() {
        _uiState.update { it.copy(showLanguageDialog = true) }
    }

    fun dismissLanguageDialog() {
        _uiState.update { it.copy(showLanguageDialog = false) }
    }

    fun setSelectedLanguageTag(tag: String) {
        _uiState.update {
            it.copy(
                selectedLanguageTag = tag,
                showLanguageDialog = false,
                showSettingsSheet = false
            )
        }
    }

    fun openDiagnostics() {
        _uiState.update {
            it.copy(
                privilegeStatus = PrivilegeChecker.inspect(getApplication()),
                showDiagnosticsDialog = true
            )
        }
    }

    fun dismissDiagnostics() {
        _uiState.update { it.copy(showDiagnosticsDialog = false) }
    }

    fun openResetAllDialog() {
        _uiState.update { it.copy(showResetAllDialog = true) }
    }

    fun dismissResetAllDialog() {
        _uiState.update { it.copy(showResetAllDialog = false) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarEvent = null) }
    }

    fun emitLaunchFailed(appLabel: String) {
        _uiState.update { it.copy(snackbarEvent = SnackbarEvent.LaunchFailed(appLabel)) }
    }

    fun applyScale(app: ManagedApp, scalePercent: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, selectedAppForSheet = null) }
            when (val result = controller.applyScaleAndRestart(app, scalePercent)) {
                is ApplyResult.Success -> {
                    val updatedList = _uiState.value.allApps.map { item ->
                        if (item.packageName == result.packageName) {
                            item.copy(
                                scalePercent = result.scalePercent,
                                liveScalePercent = result.scalePercent
                            )
                        } else {
                            item
                        }
                    }
                    _uiState.update { state ->
                        recomputeState(
                            state.copy(
                                isApplying = false,
                                allApps = updatedList,
                                launchPrompt = LaunchPromptState(
                                    packageName = result.packageName,
                                    appLabel = result.appLabel,
                                    scalePercent = result.scalePercent,
                                    canLaunch = result.canLaunch
                                )
                            )
                        )
                    }
                }

                is ApplyResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isApplying = false,
                            snackbarEvent = SnackbarEvent.ApplyFailed(result.errorMessage)
                        )
                    }
                }
            }
        }
    }

    fun reapplyAllSaved() {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val summary = controller.reapplyAllSaved()
            val event = if (summary.total == 0) {
                SnackbarEvent.NothingToReapply
            } else {
                SnackbarEvent.Reapplied(summary.succeeded, summary.total)
            }
            _uiState.update { it.copy(isApplying = false, snackbarEvent = event) }
            refresh()
        }
    }

    fun confirmResetAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, showResetAllDialog = false) }
            val summary = controller.resetAll()
            _uiState.update {
                it.copy(
                    isApplying = false,
                    snackbarEvent = SnackbarEvent.ResetAllDone(summary.succeeded)
                )
            }
            refresh()
        }
    }

    private fun recomputeState(state: AppScalerUiState): AppScalerUiState {
        val visibleBase = state.allApps.filter { app ->
            state.showNonLaunchable || app.isLaunchable || app.scalePercent != 100
        }

        val counts = mapOf(
            AppFilter.USER to visibleBase.count { !it.isSystem },
            AppFilter.SYSTEM to visibleBase.count { it.isSystem },
            AppFilter.GAMES to visibleBase.count { it.isGame },
            AppFilter.ALL to visibleBase.size
        )

        val query = state.searchQuery.trim().lowercase(Locale.getDefault())
        val filtered = visibleBase.filter { app ->
            val matchesCategory = when (state.selectedFilter) {
                AppFilter.USER -> !app.isSystem
                AppFilter.SYSTEM -> app.isSystem
                AppFilter.GAMES -> app.isGame
                AppFilter.ALL -> true
            }
            val matchesModified = !state.onlyModified || app.scalePercent != 100
            val matchesQuery = query.isEmpty() ||
                app.label.lowercase(Locale.getDefault()).contains(query) ||
                app.packageName.lowercase(Locale.getDefault()).contains(query)

            matchesCategory && matchesModified && matchesQuery
        }

        return state.copy(
            filteredApps = filtered,
            filterCounts = counts,
            modifiedCount = state.allApps.count { it.scalePercent != 100 }
        )
    }
}
