package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GamePackageRepository
import com.example.data.ImportOutcome
import com.example.model.ImportedPackage
import com.example.model.LauncherUiState
import com.example.model.PackageStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LauncherViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = GamePackageRepository(application)
    private var inspectJob: Job? = null

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        restoreSavedPackage()
    }

    private fun restoreSavedPackage() {
        viewModelScope.launch {
            when (val result = repository.loadSavedPackage()) {
                null -> _uiState.update { it.copy(status = PackageStatus.Empty) }
                is ImportOutcome.Failure -> _uiState.update {
                    it.copy(
                        status = PackageStatus.Error(
                            kind = result.kind,
                            message = result.message
                        )
                    )
                }
                is ImportOutcome.Success -> {
                    _uiState.update { it.copy(status = PackageStatus.Imported(result.pkg)) }
                    runInspection(result.pkg)
                }
            }
        }
    }

    fun onDocumentSelected(uri: Uri?) {
        if (uri == null) return
        inspectJob?.cancel()

        viewModelScope.launch {
            val previous = _uiState.value.activePackage
            _uiState.update {
                it.copy(
                    status = PackageStatus.Validating,
                    runtimeNotice = null
                )
            }

            when (val outcome = repository.importPackage(uri)) {
                is ImportOutcome.Failure -> {
                    _uiState.update {
                        it.copy(
                            status = PackageStatus.Error(
                                kind = outcome.kind,
                                message = outcome.message,
                                previousPackage = previous
                            )
                        )
                    }
                }
                is ImportOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            status = PackageStatus.Imported(outcome.pkg),
                            runtimeNotice = null
                        )
                    }
                    runInspection(outcome.pkg)
                }
            }
        }
    }

    fun rescanActivePackage() {
        val active = _uiState.value.activePackage ?: return
        val inspectingPkg = active.copy(isInspecting = true)
        _uiState.update {
            it.copy(
                status = PackageStatus.Imported(inspectingPkg),
                runtimeNotice = null
            )
        }
        runInspection(inspectingPkg)
    }

    private fun runInspection(pkg: ImportedPackage) {
        inspectJob?.cancel()
        inspectJob = viewModelScope.launch {
            val inspection = repository.inspectArchiveMetadata(pkg.uriString)
            _uiState.update { state ->
                val current = state.activePackage
                if (current == null || current.uriString != pkg.uriString) {
                    state
                } else {
                    state.copy(
                        status = PackageStatus.Imported(
                            current.copy(
                                inspection = inspection,
                                isInspecting = false
                            )
                        )
                    )
                }
            }
        }
    }

    fun clearPackage() {
        inspectJob?.cancel()
        repository.clearSavedPackage()
        _uiState.update {
            LauncherUiState(status = PackageStatus.Empty)
        }
    }

    fun onStartGameClicked() {
        if (!_uiState.value.canStartGame) return
        _uiState.update {
            it.copy(
                runtimeNotice = RUNTIME_REQUIRED_MESSAGE,
                showRuntimeSheet = true
            )
        }
    }

    fun openRuntimeSheet() {
        _uiState.update { it.copy(showRuntimeSheet = true) }
    }

    fun dismissRuntimeSheet() {
        _uiState.update { it.copy(showRuntimeSheet = false) }
    }

    fun openArchiveSheet() {
        if (_uiState.value.activePackage == null) return
        _uiState.update {
            it.copy(
                showArchiveSheet = true,
                archiveSearchQuery = ""
            )
        }
    }

    fun dismissArchiveSheet() {
        _uiState.update {
            it.copy(
                showArchiveSheet = false,
                archiveSearchQuery = ""
            )
        }
    }

    fun onArchiveSearchQueryChanged(query: String) {
        _uiState.update { it.copy(archiveSearchQuery = query) }
    }

    companion object {
        const val RUNTIME_REQUIRED_MESSAGE = "Compatible game runtime required."
    }
}
