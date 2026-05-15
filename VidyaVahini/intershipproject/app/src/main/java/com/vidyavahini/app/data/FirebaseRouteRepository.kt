package com.vidyavahini.app.data

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class FirebaseRouteRepository {
  private val database = FirebaseDatabase
    .getInstance("https://vidya-vahini-80a40-default-rtdb.asia-southeast1.firebasedatabase.app")
    .reference


    fun listenRoutes(onRoutesChanged: (List<BusRoute>) -> Unit, onError: (String) -> Unit): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val routes = snapshot.children.mapNotNull { routeSnapshot ->
                    val routeId = routeSnapshot.key ?: return@mapNotNull null
                    val firebaseRoute = routeSnapshot.getValue(FirebaseRoute::class.java)
                        ?: return@mapNotNull null

                    firebaseRoute.toBusRoute(routeId)
                }
                onRoutesChanged(routes)
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }

        database.child("routes").addValueEventListener(listener)
        return listener
    }

    fun removeRoutesListener(listener: ValueEventListener) {
        database.child("routes").removeEventListener(listener)
    }

    fun seedMissingRoutes(
        routes: List<BusRoute>,
        onDone: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        database.child("routes").get()
            .addOnSuccessListener { snapshot ->
                val missingRoutes = routes.filter { route -> !snapshot.hasChild(route.id) }
                if (missingRoutes.isEmpty()) {
                    onDone(0)
                    return@addOnSuccessListener
                }

                val update = missingRoutes.associate { route ->
                    route.id to route.toFirebaseMap()
                }

                database.child("routes")
                    .updateChildren(update)
                    .addOnSuccessListener { onDone(missingRoutes.size) }
                    .addOnFailureListener { onError(it.message ?: "Route seed failed") }
            }
            .addOnFailureListener { onError(it.message ?: "Route check failed") }
    }

    fun saveUserProfile(
        name: String,
        role: String,
        parentPhone: String,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val userRef = database.child("users").push()
        val userId = userRef.key ?: ""

        val userData = mapOf(
            "name" to name,
            "role" to role,
            "parentPhone" to parentPhone,
            "selectedRouteId" to "",
            "selectedStopId" to "",
            "createdAt" to System.currentTimeMillis()
        )

        userRef.setValue(userData)
            .addOnSuccessListener { onDone(userId) }
            .addOnFailureListener { onError(it.message ?: "User profile save failed") }
    }

    fun updateUserRouteSelection(
        userId: String,
        routeId: String,
        stopId: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (userId.isBlank()) {
            onError("User ID missing")
            return
        }

        val update = mapOf<String, Any>(
            "selectedRouteId" to routeId,
            "selectedStopId" to stopId,
            "updatedAt" to System.currentTimeMillis()
        )

        database.child("users")
            .child(userId)
            .updateChildren(update)
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it.message ?: "Route selection update failed") }
    }


    fun sendPing(
        routeId: String,
        landmark: Landmark,
        pingedBy: String,
        source: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val ping = mapOf(
            "landmarkId" to landmark.id,
            "landmarkName" to landmark.name,
            "timestamp" to System.currentTimeMillis(),
            "pingedBy" to pingedBy,
            "source" to source
        )

        database.child("routes")
            .child(routeId)
            .child("lastPing")
            .setValue(ping)
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it.message ?: "Firebase ping failed") }
    }

    fun listenRouteStatus(
        routeId: String,
        selectedLandmark: Landmark,
        onStatusChanged: (RouteStatus) -> Unit,
        onError: (String) -> Unit
    ): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val firebaseRoute = snapshot.getValue(FirebaseRoute::class.java)
                if (firebaseRoute == null) {
                    onError("Route not found in Firebase")
                    return
                }

                val route = firebaseRoute.toBusRoute(routeId)
                val lastPing = firebaseRoute.lastPing?.let { ping ->
                    Ping(
                        routeId = routeId,
                        landmarkId = ping.landmarkId.orEmpty(),
                        landmarkName = ping.landmarkName.orEmpty(),
                        timestampMillis = ping.timestamp,
                        pingedBy = ping.pingedBy.orEmpty()
                    )
                }

                onStatusChanged(
                    RouteStatus(
                        route = route,
                        selectedLandmark = route.landmarks.firstOrNull { it.id == selectedLandmark.id }
                            ?: selectedLandmark,
                        lastPing = lastPing,
                        isBreakdown = firebaseRoute.isBreakdown,
                        breakdownMessage = firebaseRoute.breakdownMessage
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }

        database.child("routes").child(routeId).addValueEventListener(listener)
        return listener
    }

    fun removeRouteStatusListener(routeId: String, listener: ValueEventListener) {
        database.child("routes").child(routeId).removeEventListener(listener)
    }

    fun reportBreakdown(
        routeId: String,
        message: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val update = mapOf<String, Any>(
            "isBreakdown" to true,
            "breakdownMessage" to message
        )

        database.child("routes")
            .child(routeId)
            .updateChildren(update)
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it.message ?: "Breakdown update failed") }
    }

    fun clearBreakdown(
        routeId: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val update = mapOf<String, Any>(
            "isBreakdown" to false,
            "breakdownMessage" to ""
        )

        database.child("routes")
            .child(routeId)
            .updateChildren(update)
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it.message ?: "Clear breakdown failed") }
    }

    fun logSafeReach(
        userId: String,
        studentName: String,
        routeId: String,
        destination: String,
        parentPhone: String,
        timestamp: Long,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val logData = mapOf(
            "userId" to userId,
            "studentName" to studentName,
            "routeId" to routeId,
            "destination" to destination,
            "parentPhone" to parentPhone,
            "timestamp" to timestamp
        )

        database.child("safeReachLogs")
            .push()
            .setValue(logData)
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it.message ?: "Safe-Reach log failed") }
    }

    fun logBreakdown(
        userId: String,
        reportedBy: String,
        role: String,
        routeId: String,
        landmarkName: String,
        message: String,
        timestamp: Long,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val logData = mapOf(
            "userId" to userId,
            "reportedBy" to reportedBy,
            "role" to role,
            "routeId" to routeId,
            "landmarkName" to landmarkName,
            "message" to message,
            "timestamp" to timestamp
        )

        database.child("breakdownLogs")
            .push()
            .setValue(logData)
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it.message ?: "Breakdown log failed") }
    }

    fun loadAdminSummary(
        routeId: String,
        selectedLandmark: Landmark,
        onDone: (AdminSummary) -> Unit,
        onError: (String) -> Unit
    ) {
        database.child("users").get()
            .addOnSuccessListener { usersSnapshot ->
                database.child("safeReachLogs").get()
                    .addOnSuccessListener { safeReachSnapshot ->
                        database.child("breakdownLogs").get()
                            .addOnSuccessListener { breakdownSnapshot ->
                                database.child("routes").child(routeId).get()
                                    .addOnSuccessListener { routeSnapshot ->
                                        val routeStatus = routeSnapshot
                                            .getValue(FirebaseRoute::class.java)
                                            ?.toRouteStatus(routeId, selectedLandmark)

                                        onDone(
                                            AdminSummary(
                                                usersCount = usersSnapshot.childrenCount,
                                                safeReachCount = safeReachSnapshot.childrenCount,
                                                breakdownCount = breakdownSnapshot.childrenCount,
                                                routeStatus = routeStatus
                                            )
                                        )
                                    }
                                    .addOnFailureListener { onError(it.message ?: "Route status load failed") }
                            }
                            .addOnFailureListener { onError(it.message ?: "Breakdown logs load failed") }
                    }
                    .addOnFailureListener { onError(it.message ?: "Safe-Reach logs load failed") }
            }
            .addOnFailureListener { onError(it.message ?: "Users load failed") }
    }

    private fun FirebaseRoute.toRouteStatus(routeId: String, selectedLandmark: Landmark): RouteStatus {
        val route = toBusRoute(routeId)
        val lastPing = lastPing?.let { ping ->
            Ping(
                routeId = routeId,
                landmarkId = ping.landmarkId.orEmpty(),
                landmarkName = ping.landmarkName.orEmpty(),
                timestampMillis = ping.timestamp,
                pingedBy = ping.pingedBy.orEmpty()
            )
        }

        return RouteStatus(
            route = route,
            selectedLandmark = route.landmarks.firstOrNull { it.id == selectedLandmark.id } ?: selectedLandmark,
            lastPing = lastPing,
            isBreakdown = isBreakdown,
            breakdownMessage = breakdownMessage
        )
    }

    private fun BusRoute.toFirebaseMap(): Map<String, Any> {
        return mapOf(
            "schoolId" to "school_demo_001",
            "routeNumber" to number,
            "routeName" to name,
            "destination" to destination,
            "isBreakdown" to false,
            "breakdownMessage" to "",
            "lastPing" to mapOf(
                "landmarkId" to landmarks.firstOrNull()?.id.orEmpty(),
                "landmarkName" to landmarks.firstOrNull()?.name.orEmpty(),
                "timestamp" to 0L,
                "pingedBy" to "System seed",
                "source" to "seed"
            ),
            "landmarks" to landmarks.mapIndexed { index, landmark ->
                landmark.id to mapOf(
                    "name" to landmark.name,
                    "order" to index,
                    "minutesFromStart" to landmark.minutesFromStart,
                    "latitude" to landmark.latitude,
                    "longitude" to landmark.longitude
                )
            }.toMap()
        )
    }

    private fun FirebaseRoute.toBusRoute(routeId: String): BusRoute {
        val sortedLandmarks = landmarks.orEmpty()
            .toList()
            .sortedBy { it.second.order }
            .map { item ->
                Landmark(
                    id = item.first,
                    name = item.second.name.orEmpty(),
                    minutesFromStart = item.second.minutesFromStart,
                    latitude = item.second.latitude,
                    longitude = item.second.longitude
                )
            }

        return BusRoute(
            id = routeId,
            number = routeNumber.orEmpty(),
            name = routeName.orEmpty(),
            destination = destination.orEmpty(),
            landmarks = sortedLandmarks
        )
    }
}
