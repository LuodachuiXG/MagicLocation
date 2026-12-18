package com.magiclocation.app.model

data class LocationSessionState(
    val status: SessionStatus = SessionStatus.STOPPED,
    val currentPoint: GeoPoint? = null,
    val mode: MovementMode = MovementMode.JUMP,
    val routeTarget: GeoPoint? = null,
    val routeDurationSeconds: Int = 0,
    val routeRemainingSeconds: Int = 0,
    val stepMeters: Int = 100,
    val joystickVisible: Boolean = false,
    val providerDiagnostics: String = "",
    val providerWarning: Boolean = false,
    val verifiedProviderCount: Int = 0,
    val errorMessage: String? = null
) {
    val isRunning: Boolean
        get() = status == SessionStatus.STARTING || status == SessionStatus.RUNNING
}

data class LocationBookmark(
    val id: Long,
    val name: String,
    val point: GeoPoint
)
