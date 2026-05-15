package com.vidyavahini.app.data

data class Landmark(
    val id: String,
    val name: String,
    val minutesFromStart: Int,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 150f
)

data class BusRoute(
    val id: String,
    val number: String,
    val name: String,
    val destination: String,
    val landmarks: List<Landmark>
)

data class Ping(
    val routeId: String,
    val landmarkId: String,
    val landmarkName: String,
    val timestampMillis: Long,
    val pingedBy: String
)

data class RouteStatus(
    val route: BusRoute,
    val selectedLandmark: Landmark,
    val lastPing: Ping?,
    val isBreakdown: Boolean,
    val breakdownMessage: String?
)

enum class UserRole(val displayName: String) {
    STUDENT("Student"),
    PARENT("Parent / Guardian"),
    CONDUCTOR("Conductor / Driver"),
    ADMIN("School Admin")
}
