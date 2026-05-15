# Vidya-Vahini Firebase Realtime Database Integration

This is the next major step after the running local prototype.

Current app:

```text
Routes are inside Kotlin code
Pings are saved on one phone only
Other users cannot see updates
```

Firebase version:

```text
Routes live in Firebase
Conductor GPS/manual ping updates Firebase
Parents/students on the same route receive live updates
```

## Step 1: Create Firebase Project

1. Go to https://console.firebase.google.com/
2. Click **Add project**.
3. Project name:

```text
VidyaVahini
```

4. You can disable Google Analytics for now.
5. Click **Create project**.

## Step 2: Add Android App In Firebase

1. Inside Firebase project, click the Android icon.
2. Android package name must exactly match:

```text
com.vidyavahini.app
```

3. App nickname:

```text
VidyaVahini Android
```

4. Download:

```text
google-services.json
```

5. Put the file here:

```text
C:\Users\nandu\OneDrive\Desktop\intershipproject\app\google-services.json
```

Important: it must be inside the `app` folder, not the project root.

## Step 3: Enable Realtime Database

1. Firebase Console -> **Build** -> **Realtime Database**.
2. Click **Create Database**.
3. Choose nearest location.
4. Choose **Start in test mode** for project demo.

For final submission, do not keep public rules forever.

## Step 4: Temporary Database Rules For Demo

Firebase Console -> Realtime Database -> Rules.

Paste this:

```json
{
  "rules": {
    "schools": {
      ".read": true,
      ".write": true
    },
    "routes": {
      ".read": true,
      ".write": true
    },
    "students": {
      ".read": true,
      ".write": true
    },
    "parents": {
      ".read": true,
      ".write": true
    },
    "alerts": {
      ".read": true,
      ".write": true
    }
  }
}
```

These rules are only for prototype/demo. Later, add Firebase Authentication.

## Step 5: Add Sample Firebase Data

Realtime Database -> Data -> Import JSON.

Use this sample:

```json
{
  "schools": {
    "school_demo_001": {
      "name": "Demo Government School",
      "city": "Demo City"
    }
  },
  "routes": {
    "route_101": {
      "schoolId": "school_demo_001",
      "routeNumber": "101",
      "routeName": "Rural Block A to Government College",
      "destination": "Government College Campus",
      "lastPing": {
        "landmarkId": "stop_0",
        "landmarkName": "Rural Block A",
        "timestamp": 0,
        "pingedBy": "System seed",
        "source": "seed"
      },
      "isBreakdown": false,
      "breakdownMessage": "",
      "landmarks": {
        "stop_0": {
          "name": "Rural Block A",
          "order": 0,
          "minutesFromStart": 0,
          "latitude": 12.9711,
          "longitude": 77.594
        },
        "stop_1": {
          "name": "Panchayat Office",
          "order": 1,
          "minutesFromStart": 8,
          "latitude": 12.9752,
          "longitude": 77.5968
        },
        "stop_2": {
          "name": "Main Market Junction",
          "order": 2,
          "minutesFromStart": 15,
          "latitude": 12.979,
          "longitude": 77.6005
        },
        "stop_3": {
          "name": "Temple Road",
          "order": 3,
          "minutesFromStart": 22,
          "latitude": 12.9843,
          "longitude": 77.6042
        },
        "stop_4": {
          "name": "Government College Campus",
          "order": 4,
          "minutesFromStart": 35,
          "latitude": 12.991,
          "longitude": 77.6105
        }
      }
    }
  }
}
```

For another city, only change Firebase data. The Android app should not need new Kotlin route code.

## Step 6: Update Project Gradle File

Open:

```text
C:\Users\nandu\OneDrive\Desktop\intershipproject\build.gradle.kts
```

Change it to:

```kotlin
plugins {
    id("com.android.application") version "8.4.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    id("com.google.gms.google-services") version "4.4.4" apply false
}
```

## Step 7: Update App Gradle File

Open:

```text
C:\Users\nandu\OneDrive\Desktop\intershipproject\app\build.gradle.kts
```

Change it to:

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.vidyavahini.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vidyavahini.app"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:34.7.0"))
    implementation("com.google.firebase:firebase-database")
}
```

Important: use `firebase-database`, not `firebase-database-ktx`. Firebase stopped releasing new KTX modules in newer BoM versions.

## Step 8: Sync Gradle

In Android Studio:

```text
File > Sync Project with Gradle Files
```

If sync fails:

1. Check `google-services.json` is inside `app`.
2. Check package name is `com.vidyavahini.app`.
3. Check internet connection.
4. Clean and rebuild.

## Step 9: Add Firebase Kotlin Models

Create this file:

```text
app/src/main/java/com/vidyavahini/app/data/FirebaseModels.kt
```

Paste:

```kotlin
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
```

Firebase needs default values so it can convert database snapshots into Kotlin objects.

## Step 10: Add Firebase Repository

Create this file:

```text
app/src/main/java/com/vidyavahini/app/data/FirebaseRouteRepository.kt
```

Paste:

```kotlin
package com.vidyavahini.app.data

import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

class FirebaseRouteRepository {
    private val database = Firebase.database.reference

    fun listenRoutes(onRoutesChanged: (List<BusRoute>) -> Unit, onError: (String) -> Unit) {
        database.child("routes").addValueEventListener(object : ValueEventListener {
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
        })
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
```

## Step 11: First Safe Test

Before changing the whole app UI, test Firebase with only one simple write.

In `MainActivity.kt`, temporarily add this inside `onCreate()` after `repository = RouteRepository(this)`:

```kotlin
// Firebase test only. Remove after checking.
// FirebaseRouteRepository().sendPing(
//     routeId = "route_101",
//     landmark = repository.routes.first().landmarks.first(),
//     pingedBy = "Android test",
//     source = "test",
//     onDone = {
//         Toast.makeText(this, "Firebase write successful", Toast.LENGTH_SHORT).show()
//     },
//     onError = {
//         Toast.makeText(this, it, Toast.LENGTH_LONG).show()
//     }
// )
```

Uncomment it only after Gradle sync is successful.

Run the app. If Firebase is working, Realtime Database should update:

```text
routes/route_101/lastPing
```

## Step 12: After Test Works

Then replace local ping calls:

Current local call:

```kotlin
repository.savePing(route, landmark, "Manual update by conductor")
```

Firebase call:

```kotlin
FirebaseRouteRepository().sendPing(
    routeId = route.id,
    landmark = landmark,
    pingedBy = repository.userName().ifBlank { repository.userRole().displayName },
    source = "manual",
    onDone = {
        Toast.makeText(this, "Firebase route updated", Toast.LENGTH_SHORT).show()
    },
    onError = {
        Toast.makeText(this, it, Toast.LENGTH_LONG).show()
    }
)
```

Do this after your first Firebase write succeeds.

## Your Viva Explanation

```text
The first prototype used hardcoded local routes. In the Firebase version,
routes are stored under each school/city in Realtime Database. The Android app
fetches route data dynamically, so deploying the app in another city only
requires adding that city's route stops and GPS coordinates in Firebase. The
conductor phone sends GPS/manual pings to Firebase, and all parents/students
listening to the same route receive live ETA updates.
```

