package com.musictrainer.dccompanion.dataroot

import androidx.lifecycle.ViewModel

/**
 * Consumer of the application-wide [DataRootManager]: it only exposes its state and forwards events. It owns no copy
 * and no operation, so destroying it loses nothing.
 */
class DataRootViewModel(private val manager: DataRootManager) : ViewModel() {
    val state: DataRootState get() = manager.state
    val isStorageUncertain: Boolean get() = manager.isStorageUncertain
    val lastOutcome: DataRootOutcome? get() = manager.lastOutcome

    /** The folder needs the user's attention (shown as an indicator on the folder icon). Never "not configured". */
    val needsAttention: Boolean
        get() = manager.isStorageUncertain || manager.state.let { it is DataRootState.Inaccessible || it == DataRootState.Unreadable }

    fun onRefresh() = manager.onRefresh()

    /** Opening the window: forgets the previous message and checks the access again. */
    fun onDialogOpened() {
        manager.onOutcomeCleared()
        manager.onRefresh()
    }

    /** Null = the picker was cancelled. */
    fun onRootPicked(directoryUri: String?) = manager.onRootPicked(directoryUri)
}
