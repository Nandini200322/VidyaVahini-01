package com.vidyavahini.app.data

import android.content.Context

class RouteRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("vidya_vahini", Context.MODE_PRIVATE)

    val routes: List<BusRoute> = listOf(
        BusRoute(
            id = "route_101",
            number = "101",
            name = "Rural Block A to Government College",
            destination = "Government College Campus",
            landmarks = listOf(
                Landmark("stop_0", "Rural Block A", 0, 12.9711, 77.5940),
                Landmark("stop_1", "Panchayat Office", 8, 12.9752, 77.5968),
                Landmark("stop_2", "Main Market Junction", 15, 12.9790, 77.6005),
                Landmark("stop_3", "Temple Road", 22, 12.9843, 77.6042),
                Landmark("stop_4", "Government College Campus", 35, 12.9910, 77.6105)
            )
        ),
        BusRoute(
            id = "route_102",
            number = "102",
            name = "Village Nagar to High School",
            destination = "High School Gate",
            landmarks = listOf(
                Landmark("stop_0", "Village Nagar Bus Stand", 0, 12.9310, 77.5540),
                Landmark("stop_1", "Dairy Farm Cross", 10, 12.9368, 77.5592),
                Landmark("stop_2", "Water Tank Junction", 18, 12.9425, 77.5655),
                Landmark("stop_3", "High School Gate", 28, 12.9502, 77.5710)
            )
        ),
        BusRoute(
            id = "route_203",
            number = "203",
            name = "Lake Road to Polytechnic",
            destination = "Polytechnic Main Gate",
            landmarks = listOf(
                Landmark("stop_0", "Lake Road", 0, 13.0112, 77.6310),
                Landmark("stop_1", "Primary Health Centre", 7, 13.0160, 77.6364),
                Landmark("stop_2", "Old Banyan Circle", 14, 13.0206, 77.6401),
                Landmark("stop_3", "Railway Crossing", 25, 13.0275, 77.6483),
                Landmark("stop_4", "Polytechnic Main Gate", 38, 13.0344, 77.6558)
            )
        )
    )

    fun selectedRoute(): BusRoute? = prefs.getString(KEY_ROUTE_ID, null)?.let(::routeById)

    fun selectedLandmark(route: BusRoute): Landmark {
        val id = prefs.getString(KEY_LANDMARK_ID, null)
        return route.landmarks.firstOrNull { it.id == id } ?: route.landmarks.last()
    }

    fun saveSelection(route: BusRoute, landmark: Landmark) {
        prefs.edit()
            .putString(KEY_ROUTE_ID, route.id)
            .putString(KEY_LANDMARK_ID, landmark.id)
            .apply()
    }

    fun status(route: BusRoute): RouteStatus {
        val selectedLandmark = selectedLandmark(route)
        val pingLandmarkId = prefs.getString("${route.id}_ping_landmark_id", null)
        val pingLandmarkName = prefs.getString("${route.id}_ping_landmark_name", null)
        val pingTimestamp = prefs.getLong("${route.id}_ping_time", 0L)
        val ping = if (pingLandmarkId != null && pingLandmarkName != null && pingTimestamp > 0L) {
            Ping(
                route.id,
                pingLandmarkId,
                pingLandmarkName,
                pingTimestamp,
                prefs.getString("${route.id}_pinged_by", null) ?: "Route user"
            )
        } else {
            val initial = route.landmarks.first()
            Ping(route.id, initial.id, initial.name, System.currentTimeMillis() - 4 * 60_000L, "Demo seed")
        }

        return RouteStatus(
            route = route,
            selectedLandmark = selectedLandmark,
            lastPing = ping,
            isBreakdown = prefs.getBoolean("${route.id}_breakdown", false),
            breakdownMessage = prefs.getString("${route.id}_breakdown_message", null)
        )
    }

    fun savePing(route: BusRoute, landmark: Landmark, pingedBy: String = userName().ifBlank { userRole().displayName }) {
        prefs.edit()
            .putString("${route.id}_ping_landmark_id", landmark.id)
            .putString("${route.id}_ping_landmark_name", landmark.name)
            .putLong("${route.id}_ping_time", System.currentTimeMillis())
            .putString("${route.id}_pinged_by", pingedBy)
            .putBoolean("${route.id}_breakdown", false)
            .remove("${route.id}_breakdown_message")
            .apply()
    }

    fun reportBreakdown(route: BusRoute, landmark: Landmark) {
        prefs.edit()
            .putBoolean("${route.id}_breakdown", true)
            .putString(
                "${route.id}_breakdown_message",
                "Breakdown reported near ${landmark.name}. Please arrange alternate transport."
            )
            .apply()
    }

    fun clearBreakdown(route: BusRoute) {
        prefs.edit()
            .putBoolean("${route.id}_breakdown", false)
            .remove("${route.id}_breakdown_message")
            .apply()
    }

    fun markSafeReach(): Long {
        val sentAt = System.currentTimeMillis()
        prefs.edit().putLong(KEY_SAFE_REACH_SENT_AT, sentAt).apply()
        return sentAt
    }

    fun safeReachSentAt(): Long = prefs.getLong(KEY_SAFE_REACH_SENT_AT, 0L)

    fun resetSafeReach() {
        prefs.edit().remove(KEY_SAFE_REACH_SENT_AT).apply()
    }

    fun hasStudentProfile(): Boolean = hasUserProfile()

    fun hasUserProfile(): Boolean {
        val hasName = userName().isNotBlank()
        val parentNeeded = userRole() == UserRole.STUDENT || userRole() == UserRole.PARENT
        return hasName && (!parentNeeded || parentPhone().isNotBlank())
    }

    fun saveStudentProfile(name: String, phone: String) {
        saveUserProfile(name, phone, UserRole.STUDENT)
    }

    fun saveUserProfile(name: String, phone: String, role: UserRole) {
        prefs.edit()
            .putString(KEY_USER_NAME, name)
            .putString(KEY_PARENT_PHONE, phone)
            .putString(KEY_USER_ROLE, role.name)
            .apply()
    }

    fun studentName(): String = userName()

    fun userName(): String = prefs.getString(KEY_USER_NAME, null) ?: ""

    fun parentPhone(): String = prefs.getString(KEY_PARENT_PHONE, null) ?: ""

    fun userRole(): UserRole = runCatching {
        UserRole.valueOf(prefs.getString(KEY_USER_ROLE, null) ?: UserRole.STUDENT.name)
    }.getOrDefault(UserRole.STUDENT)

    fun saveFirebaseUserId(userId: String) {
        prefs.edit()
            .putString(KEY_FIREBASE_USER_ID, userId)
            .apply()
    }

    fun firebaseUserId(): String {
        return prefs.getString(KEY_FIREBASE_USER_ID, null) ?: ""
    }



    private fun routeById(id: String): BusRoute? = routes.firstOrNull { it.id == id }

    private companion object {
        const val KEY_ROUTE_ID = "selected_route_id"
        const val KEY_LANDMARK_ID = "selected_landmark_id"
        const val KEY_SAFE_REACH_SENT_AT = "safe_reach_sent_at"
        const val KEY_USER_NAME = "user_name"
        const val KEY_USER_ROLE = "user_role"
        const val KEY_PARENT_PHONE = "parent_phone"
        const val KEY_FIREBASE_USER_ID = "firebase_user_id"

    }

}
