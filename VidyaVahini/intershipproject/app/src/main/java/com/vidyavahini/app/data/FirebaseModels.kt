package com.vidyavahini.app.data

data class FirebaseLandmark(
    var name: String? = "",
    var order: Int = 0,
    var minutesFromStart: Int = 0,
    var latitude: Double = 0.0,
    var longitude: Double = 0.0
)

data class FirebaseLastPing(
    var landmarkId: String? = "",
    var landmarkName: String? = "",
    var timestamp: Long = 0L,
    var pingedBy: String? = "",
    var source: String? = ""
)

data class FirebaseRoute(
    var schoolId: String? = "",
    var routeNumber: String? = "",
    var routeName: String? = "",
    var destination: String? = "",
    var landmarks: Map<String, FirebaseLandmark>? = emptyMap(),
    var lastPing: FirebaseLastPing? = null,
    var isBreakdown: Boolean = false,
    var breakdownMessage: String? = ""
)

data class AdminSummary(
    val usersCount: Long,
    val safeReachCount: Long,
    val breakdownCount: Long,
    val routeStatus: RouteStatus?
)
