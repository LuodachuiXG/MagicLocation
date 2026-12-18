package com.magiclocation.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.magiclocation.app.data.LocationRepository
import com.magiclocation.app.location.AppPermissions
import com.magiclocation.app.location.AppPermissionState
import com.magiclocation.app.location.MagicLocationService
import com.magiclocation.app.model.Direction
import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.LocationBookmark
import com.magiclocation.app.model.MovementMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LocationRepository(application)
    private val localMessages = MutableSharedFlow<String>(extraBufferCapacity = 2)

    val session = MagicLocationService.state
    val messages: Flow<String> = merge(MagicLocationService.events, localMessages)

    private val mutablePermissions = MutableStateFlow(AppPermissions.read(application))
    val permissions: StateFlow<AppPermissionState> = mutablePermissions.asStateFlow()

    private val mutableBookmarks = MutableStateFlow(repository.bookmarks())
    val bookmarks: StateFlow<List<LocationBookmark>> = mutableBookmarks.asStateFlow()

    private val mutableSavedLocation = MutableStateFlow(repository.lastLocation())
    val savedLocation: StateFlow<GeoPoint> = mutableSavedLocation.asStateFlow()

    private val mutableStepMeters = MutableStateFlow(repository.stepMeters())
    val stepMeters: StateFlow<Int> = mutableStepMeters.asStateFlow()

    private val mutableOverlayEnabled = MutableStateFlow(repository.overlayEnabled())
    val overlayEnabled: StateFlow<Boolean> = mutableOverlayEnabled.asStateFlow()

    init {
        viewModelScope.launch {
            MagicLocationService.bookmarkUpdates.collect {
                mutableBookmarks.value = repository.bookmarks()
            }
        }
    }

    fun refresh() {
        mutablePermissions.value = AppPermissions.read(getApplication())
        mutableBookmarks.value = repository.bookmarks()
        mutableSavedLocation.value = repository.lastLocation()
    }

    fun start(target: GeoPoint, origin: GeoPoint, mode: MovementMode, durationSeconds: Int) {
        MagicLocationService.start(
            context = getApplication(),
            target = target,
            origin = origin,
            mode = mode,
            durationSeconds = durationSeconds,
            stepMeters = mutableStepMeters.value
        )
    }

    fun updateTarget(target: GeoPoint, mode: MovementMode, durationSeconds: Int) {
        if (mode == MovementMode.JUMP) {
            MagicLocationService.jump(getApplication(), target)
        } else {
            MagicLocationService.fly(getApplication(), target, durationSeconds)
        }
    }

    fun stop() = MagicLocationService.stop(getApplication())

    fun move(direction: Direction) = MagicLocationService.move(getApplication(), direction)

    fun cancelRoute() = MagicLocationService.cancelRoute(getApplication())

    fun updateStep(value: Int) {
        val step = value.coerceIn(10, 500)
        mutableStepMeters.value = step
        repository.saveStepMeters(step)
        if (session.value.isRunning) MagicLocationService.setStep(getApplication(), step)
    }

    fun setOverlayEnabled(enabled: Boolean) {
        mutableOverlayEnabled.value = enabled
        repository.saveOverlayEnabled(enabled)
        if (session.value.isRunning) {
            MagicLocationService.setOverlay(getApplication(), enabled)
        }
    }

    fun addBookmark(name: String, point: GeoPoint) {
        if (name.isBlank()) return
        repository.addBookmark(name, point)
        mutableBookmarks.value = repository.bookmarks()
        showMessage("已收藏 ${name.trim()}")
    }

    fun deleteBookmark(bookmark: LocationBookmark) {
        repository.deleteBookmark(bookmark.id)
        mutableBookmarks.value = repository.bookmarks()
        showMessage("已删除 ${bookmark.name}")
    }

    fun showMessage(message: String) {
        localMessages.tryEmit(message)
    }
}
