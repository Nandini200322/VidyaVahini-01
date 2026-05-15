package com.vidyavahini.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.vidyavahini.app.data.AdminSummary
import com.vidyavahini.app.data.BusRoute
import com.vidyavahini.app.data.EtaCalculator
import com.vidyavahini.app.data.FirebaseRouteRepository
import com.vidyavahini.app.data.Landmark
import com.vidyavahini.app.data.RouteRepository
import com.vidyavahini.app.data.RouteStatus
import com.vidyavahini.app.data.UserRole
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var repository: RouteRepository
    private val firebaseRepository = FirebaseRouteRepository()
    private val dateFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    private var pendingGpsRoute: BusRoute? = null
    private var activeRouteId: String? = null
    private var activeRouteListener: ValueEventListener? = null
    private var activeRoutesListener: ValueEventListener? = null
    private val colorPrimary = 0xFF14395B.toInt()
    private val colorPrimaryDark = 0xFF0D2438.toInt()
    private val colorSuccess = 0xFF247A4D.toInt()
    private val colorWarning = 0xFFB98222.toInt()
    private val colorDanger = 0xFFB3261E.toInt()
    private val colorSurface = 0xFFFFFFFF.toInt()
    private val colorBackground = 0xFFF3F6FA.toInt()
    private val colorBorder = 0xFFDCE4EE.toInt()
    private val colorText = 0xFF1F2D3D.toInt()
    private val colorMuted = 0xFF617083.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = RouteRepository(this)

        val selectedRoute = repository.selectedRoute()

        when {
            !repository.hasUserProfile() -> showProfileSetup()
            selectedRoute == null -> showRouteSelection()
            else -> showDashboard(selectedRoute)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_REQUEST_CODE) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            val route = pendingGpsRoute
            pendingGpsRoute = null
            if (granted && route != null) {
                autoPingFromGps(route)
            } else {
                Toast.makeText(this, "Location permission is needed for GPS auto-ping.", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        removeActiveRouteListener()
        removeRoutesListener()
        super.onDestroy()
    }


    override fun onBackPressed() {
        val route = repository.selectedRoute()
        if (route != null && currentScreen != Screen.DASHBOARD) {
            showDashboard(route)
        } else {
            super.onBackPressed()
        }
    }

    private var currentScreen = Screen.ROUTE_SELECTION

    private fun showProfileSetup() {
        currentScreen = Screen.PROFILE_SETUP

        val root = verticalRoot()
        root.addView(header("Vidya-Vahini Setup", "Choose how this phone will be used"))

        val card = card()
        val roles = UserRole.values()
        var selectedRole = repository.userRole()

        val nameInput = EditText(this).apply {
            hint = "Name"
            setSingleLine(true)
            textSize = 15f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(0xFFFFFFFF.toInt(), dp(8), 0xFFD5DEE8.toInt(), dp(1))
        }

        val phoneInput = EditText(this).apply {
            hint = "Parent / guardian phone number"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_PHONE
            textSize = 15f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(0xFFFFFFFF.toInt(), dp(8), 0xFFD5DEE8.toInt(), dp(1))
            visibility = if (selectedRole == UserRole.STUDENT || selectedRole == UserRole.PARENT) View.VISIBLE else View.GONE
        }

        val roleButton = Button(this).apply {
            text = "Role: ${selectedRole.displayName}"
            isAllCaps = false
            textSize = 15f
            setTextColor(colorPrimary)
            background = rounded(0xFFE8EEF5.toInt(), dp(8), 0xFFD5DEE8.toInt(), dp(1))
            setOnClickListener {
                val index = roles.indexOf(selectedRole)
                selectedRole = roles[(index + 1) % roles.size]
                phoneInput.visibility = if (selectedRole == UserRole.STUDENT || selectedRole == UserRole.PARENT) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
                text = "Role: ${selectedRole.displayName}"
            }
        }

        val saveButton = primaryButton("Save and continue").apply {
            setOnClickListener {
                val name = nameInput.text.toString().trim()
                val phone = phoneInput.text.toString().trim()

                if (name.isBlank()) {
                    Toast.makeText(this@MainActivity, "Enter student name", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val parentNeeded = selectedRole == UserRole.STUDENT || selectedRole == UserRole.PARENT
                if (parentNeeded && phone.length < 10) {
                    Toast.makeText(this@MainActivity, "Enter valid parent phone number", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                repository.saveUserProfile(name, phone, selectedRole)

                firebaseRepository.saveUserProfile(
                    name = name,
                    role = selectedRole.name,
                    parentPhone = phone,
                    onDone = { userId ->
                        repository.saveFirebaseUserId(userId)
                        Toast.makeText(this@MainActivity, "Profile saved to Firebase", Toast.LENGTH_SHORT).show()
                        showRouteSelection()
                    },
                    onError = {
                        Toast.makeText(this@MainActivity, "Profile saved locally. Firebase failed: $it", Toast.LENGTH_LONG).show()
                        showRouteSelection()
                    }
                )

            }
        }

        card.addView(titleText("User Details"))
        card.addView(bodyText("Parents view ETA, students use Safe-Reach, and conductors can update bus location with GPS.", 0xFF586575.toInt()))
        card.addView(roleButton, matchWrap().withMargins(0, dp(14), 0, 0))
        card.addView(nameInput, matchWrap().withMargins(0, dp(14), 0, 0))
        card.addView(phoneInput, matchWrap().withMargins(0, dp(10), 0, 0))
        card.addView(saveButton, matchWrap().withMargins(0, dp(16), 0, 0))

        root.addView(card)
        setContentView(scroll(root))
    }
    private fun showRouteSelection() {
        currentScreen = Screen.ROUTE_SELECTION
        removeActiveRouteListener()
        removeRoutesListener()
        val root = verticalRoot()
        root.addView(header("Vidya-Vahini", "Choose your bus route and nearest stop"))

        val search = EditText(this).apply {
            hint = "Search route, village, college or school"
            setSingleLine(true)
            textSize = 15f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(0xFFFFFFFF.toInt(), dp(8), 0xFFD5DEE8.toInt(), dp(1))
        }
        root.addView(search, matchWrap().withMargins(dp(16), dp(16), dp(16), dp(10)))

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list, matchWrap())

        var routesToShow = repository.routes

        fun render(query: String = "") {
            list.removeAllViews()
            val filtered = routesToShow.filter {
                val haystack = "${it.number} ${it.name} ${it.destination}".lowercase(Locale.getDefault())
                haystack.contains(query.lowercase(Locale.getDefault()))
            }
            filtered.forEach { route -> list.addView(routeSelectionCard(route)) }
            if (filtered.isEmpty()) {
                list.addView(bodyText("No matching routes found.", 0xFF586575.toInt()))
            }
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                render(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        render()
        setContentView(scroll(root))
        seedMissingFirebaseRoutes()

        activeRoutesListener = firebaseRepository.listenRoutes(
            onRoutesChanged = { firebaseRoutes ->
                if (currentScreen == Screen.ROUTE_SELECTION && firebaseRoutes.isNotEmpty()) {
                    routesToShow = mergeRoutes(repository.routes, firebaseRoutes)
                    render(search.text?.toString().orEmpty())
                    Toast.makeText(this, "Routes loaded from Firebase", Toast.LENGTH_SHORT).show()
                }
            },
            onError = {
                if (currentScreen == Screen.ROUTE_SELECTION) {
                    Toast.makeText(this, "Using local routes. Firebase failed: $it", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun mergeRoutes(localRoutes: List<BusRoute>, firebaseRoutes: List<BusRoute>): List<BusRoute> {
        val localIds = localRoutes.map { it.id }.toSet()
        return localRoutes + firebaseRoutes.filter { it.id !in localIds }
    }

    private fun seedMissingFirebaseRoutes() {
        firebaseRepository.seedMissingRoutes(
            routes = repository.routes,
            onDone = { addedCount ->
                if (addedCount > 0) {
                    Toast.makeText(this, "$addedCount more routes added to Firebase", Toast.LENGTH_LONG).show()
                }
            },
            onError = {
                Toast.makeText(this, "Could not add missing routes: $it", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun routeSelectionCard(route: BusRoute): View {
        val card = card()
        val title = titleText("Route ${route.number}")
        val subtitle = bodyText(route.name, colorText)
        val stops = bodyText("${route.landmarks.size} stops | Destination: ${route.destination}", colorMuted)
        val button = primaryButton("Select route").apply {
            setOnClickListener { chooseLandmark(route) }
        }
        card.addView(title)
        card.addView(subtitle)
        card.addView(stops)
        card.addView(button, matchWrap().withMargins(0, dp(14), 0, 0))
        return card
    }

    private fun chooseLandmark(route: BusRoute) {
        val names = route.landmarks.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Your waiting stop")
            .setItems(names) { _, which ->
                val selectedStop = route.landmarks[which]
                repository.saveSelection(route, selectedStop)

                firebaseRepository.updateUserRouteSelection(
                    userId = repository.firebaseUserId(),
                    routeId = route.id,
                    stopId = selectedStop.id,
                    onDone = {
                        Toast.makeText(this, "Route selection saved to Firebase", Toast.LENGTH_SHORT).show()
                        showDashboard(route)
                    },
                    onError = {
                        Toast.makeText(this, "Route saved locally. Firebase failed: $it", Toast.LENGTH_LONG).show()
                        showDashboard(route)
                    }
                )

            }
            .show()
    }

    private fun showDashboard(route: BusRoute) {
        currentScreen = Screen.DASHBOARD
        val status = repository.status(route)
        renderDashboard(route, status)
        startFirebaseRouteListener(route, status.selectedLandmark)
    }

    private fun renderDashboard(route: BusRoute, status: RouteStatus) {
        val role = repository.userRole()
        val root = verticalRoot()
        root.addView(header("Route ${route.number}", "${route.name} | ${role.displayName} mode"))

        if (status.isBreakdown) {
            root.addView(alertCard("Breakdown Alert", status.breakdownMessage ?: "Breakdown reported on this route."))
            if (role == UserRole.CONDUCTOR || role == UserRole.ADMIN) {
                root.addView(secondaryButton("Mark issue resolved") {
                    confirmClearBreakdown(route)
                }, matchWrap().withMargins(dp(16), 0, dp(16), dp(8)))
            }
        }

        val eta = EtaCalculator.calculateMinutes(
            route = route,
            lastPingLandmarkId = status.lastPing?.landmarkId,
            studentLandmarkId = status.selectedLandmark.id,
            pingTimestampMillis = status.lastPing?.timestampMillis ?: 0L
        )

        val etaCard = card()
        etaCard.addView(bodyText("ETA to ${status.selectedLandmark.name}", colorMuted))
        etaCard.addView(bigMetric(if (eta == null) "--" else "$eta min"))
        etaCard.addView(bodyText("Last seen at ${status.lastPing?.landmarkName ?: "unknown stop"}", colorText))
        etaCard.addView(bodyText("Updated by: ${status.lastPing?.pingedBy ?: "No update"}", colorMuted))
        etaCard.addView(bodyText("Updated ${formatTime(status.lastPing?.timestampMillis ?: 0L)}", colorMuted))
        root.addView(etaCard)

        root.addView(routeLine(route, status.lastPing?.landmarkId, status.selectedLandmark.id))

        val pingButton = primaryButton("Bus just crossed my stop").apply {
            background = rounded(colorWarning, dp(8), 0, 0)
            setOnClickListener {
                sendRoutePing(route, status.selectedLandmark, "community")
            }
        }
        root.addView(pingButton, matchWrap().withMargins(dp(16), dp(12), dp(16), 0))

        if (role == UserRole.CONDUCTOR || role == UserRole.ADMIN) {
            root.addView(conductorControls(route))
        } else {
            root.addView(infoCard("Trusted update model", "Students do not need to carry phones. A conductor, driver, teacher, or admin can update the bus position for every parent on this route."))
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        row.addView(secondaryButton("Safety Center") { showSafety(route) }, weightWrap())
        row.addView(dangerButton("Report Breakdown") {
            confirmBreakdown(route, status.selectedLandmark)
        }, weightWrap().withMargins(dp(8), 0, 0, 0))
        root.addView(row, matchWrap().withMargins(dp(16), dp(10), dp(16), dp(18)))

        root.addView(secondaryButton("Change route or stop") { showRouteSelection() }, matchWrap().withMargins(dp(16), 0, dp(16), dp(8)))
        root.addView(secondaryButton("Change role / profile") { showProfileSetup() }, matchWrap().withMargins(dp(16), 0, dp(16), dp(8)))
        if (role == UserRole.ADMIN) {
            root.addView(secondaryButton("Admin Summary") { showAdminSummary(route) }, matchWrap().withMargins(dp(16), 0, dp(16), dp(8)))
        }
        root.addView(infoCard("Live Firebase mode", "Route pings, user profiles, Safe-Reach logs, breakdown reports, and admin counts are connected to Firebase Realtime Database."))
        setContentView(scroll(root))
    }

    private fun startFirebaseRouteListener(route: BusRoute, selectedLandmark: Landmark) {
        if (activeRouteId == route.id && activeRouteListener != null) return
        removeActiveRouteListener()

        activeRouteId = route.id
        activeRouteListener = firebaseRepository.listenRouteStatus(
            routeId = route.id,
            selectedLandmark = selectedLandmark,
            onStatusChanged = { firebaseStatus ->
                if (currentScreen == Screen.DASHBOARD && activeRouteId == route.id) {
                    renderDashboard(firebaseStatus.route, firebaseStatus)
                }
            },
            onError = {
                Toast.makeText(this, "Firebase live update failed: $it", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun removeActiveRouteListener() {
        val routeId = activeRouteId
        val listener = activeRouteListener
        if (routeId != null && listener != null) {
            firebaseRepository.removeRouteStatusListener(routeId, listener)
        }
        activeRouteId = null
        activeRouteListener = null
    }

    private fun removeRoutesListener() {
        activeRoutesListener?.let { firebaseRepository.removeRoutesListener(it) }
        activeRoutesListener = null
    }

    private fun conductorControls(route: BusRoute): View {
        val panel = card()
        panel.addView(titleText("Conductor Auto-Ping"))
        panel.addView(bodyText("Use GPS to detect the nearest stop and update every parent/student on this route. Manual stop update is kept as backup.", 0xFF586575.toInt()))

        panel.addView(primaryButton("GPS auto-detect current stop").apply {
            setOnClickListener { requestGpsAutoPing(route) }
        }, matchWrap().withMargins(0, dp(14), 0, 0))

        panel.addView(secondaryButton("Manual conductor stop update") {
            chooseConductorStop(route)
        }, matchWrap().withMargins(0, dp(8), 0, 0))

        return panel
    }

    private fun requestGpsAutoPing(route: BusRoute) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingGpsRoute = route
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_REQUEST_CODE)
            return
        }
        autoPingFromGps(route)
    }

    private fun autoPingFromGps(route: BusRoute) {
        val location = lastKnownLocation()
        if (location == null) {
            Toast.makeText(this, "No GPS fix yet. Use manual conductor update for demo.", Toast.LENGTH_LONG).show()
            chooseConductorStop(route)
            return
        }

        val nearest = route.landmarks.minByOrNull { landmark ->
            distanceMeters(location.latitude, location.longitude, landmark.latitude, landmark.longitude)
        }

        if (nearest == null) {
            Toast.makeText(this, "No landmarks found for this route.", Toast.LENGTH_LONG).show()
            return
        }

        val distance = distanceMeters(location.latitude, location.longitude, nearest.latitude, nearest.longitude)
        if (distance <= nearest.radiusMeters) {
            sendRoutePing(route, nearest, "gps")
        } else {
            Toast.makeText(this, "Nearest stop is ${distance.toInt()}m away. Use manual update if this is a demo.", Toast.LENGTH_LONG).show()
            chooseConductorStop(route)
        }
    }

    private fun chooseConductorStop(route: BusRoute) {
        val names = route.landmarks.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Conductor stop update")
            .setItems(names) { _, which ->
                val landmark = route.landmarks[which]
                sendRoutePing(route, landmark, "manual")
            }
            .show()
    }

    private fun lastKnownLocation(): Location? {
        val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        return manager.getProviders(true)
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    private fun distanceMeters(startLat: Double, startLng: Double, endLat: Double, endLng: Double): Float {
        val result = FloatArray(1)
        Location.distanceBetween(startLat, startLng, endLat, endLng, result)
        return result[0]
    }

    private fun showSafety(route: BusRoute) {
        currentScreen = Screen.SAFETY
        val status = repository.status(route)
        val root = verticalRoot()
        root.addView(header("Safety Center", "Safe-Reach and emergency actions"))

        root.addView(infoCard("Student status", "Route ${route.number} | Waiting at ${status.selectedLandmark.name} | Destination: ${route.destination}"))

        val safeCard = card()
        safeCard.addView(titleText("Safe-Reach"))
        safeCard.addView(bodyText("Notify parent or guardian after reaching ${route.destination}.", 0xFF243447.toInt()))
        safeCard.addView(bodyText("Parent phone: ${repository.parentPhone()}", 0xFF647386.toInt()))
        val sentAt = repository.safeReachSentAt()
        val buttonText = if (sentAt > 0L) "Safe-Reach sent at ${formatTime(sentAt)}" else "Notify my parents now"
        safeCard.addView(primaryButton(buttonText).apply {
            isEnabled = sentAt == 0L
            if (!isEnabled) alpha = 0.65f
            setOnClickListener {
                sendSafeReach(route)
            }
        }, matchWrap().withMargins(0, dp(14), 0, 0))
        if (sentAt > 0L) {
            safeCard.addView(secondaryButton("Reset Safe-Reach for demo") {
                resetSafeReach(route)
            }, matchWrap().withMargins(0, dp(8), 0, 0))
        }
        root.addView(safeCard)

        root.addView(alertCard("Emergency Options", "Use breakdown reporting only when the bus is actually unable to continue."))
        root.addView(dangerButton("Report breakdown to route") {
            confirmBreakdown(route, status.selectedLandmark)
        }, matchWrap().withMargins(dp(16), dp(8), dp(16), 0))

        root.addView(infoCard("Safety tips", "Wait at the selected landmark. Keep a trusted contact informed. Call 112 in an emergency. Inform school staff if the bus is delayed."))
        root.addView(secondaryButton("Back to dashboard") { showDashboard(route) }, matchWrap().withMargins(dp(16), dp(16), dp(16), dp(18)))
        setContentView(scroll(root))
    }

    private fun showAdminSummary(route: BusRoute) {
        currentScreen = Screen.ADMIN_SUMMARY
        removeActiveRouteListener()

        val selectedLandmark = repository.status(route).selectedLandmark
        val root = verticalRoot()
        root.addView(header("Admin Summary", "Firebase overview for Route ${route.number}"))
        root.addView(infoCard("Loading Firebase", "Checking users, Safe-Reach logs, breakdown reports, and current bus status."))
        root.addView(secondaryButton("Back to dashboard") { showDashboard(route) }, matchWrap().withMargins(dp(16), dp(16), dp(16), dp(18)))
        setContentView(scroll(root))

        firebaseRepository.loadAdminSummary(
            routeId = route.id,
            selectedLandmark = selectedLandmark,
            onDone = { summary ->
                if (currentScreen == Screen.ADMIN_SUMMARY) {
                    renderAdminSummary(route, summary)
                }
            },
            onError = {
                Toast.makeText(this, "Admin summary failed: $it", Toast.LENGTH_LONG).show()
                renderAdminSummary(route, AdminSummary(0, 0, 0, null))
            }
        )
    }

    private fun renderAdminSummary(route: BusRoute, summary: AdminSummary) {
        val status = summary.routeStatus
        val root = verticalRoot()
        root.addView(header("Admin Summary", "Route ${route.number} school operations view"))

        val routeCard = card()
        routeCard.addView(titleText("Current Route Status"))
        routeCard.addView(bodyText("Route: ${status?.route?.name ?: route.name}", 0xFF243447.toInt()))
        routeCard.addView(bodyText("Destination: ${status?.route?.destination ?: route.destination}", 0xFF586575.toInt()))
        routeCard.addView(bodyText("Last ping stop: ${status?.lastPing?.landmarkName ?: "No ping yet"}", 0xFF243447.toInt()))
        routeCard.addView(bodyText("Updated by: ${status?.lastPing?.pingedBy ?: "No update"}", 0xFF647386.toInt()))
        routeCard.addView(bodyText("Updated: ${formatTime(status?.lastPing?.timestampMillis ?: 0L)}", 0xFF647386.toInt()))
        routeCard.addView(bodyText("Breakdown: ${if (status?.isBreakdown == true) "Active" else "No active issue"}", if (status?.isBreakdown == true) 0xFFB3261E.toInt() else 0xFF247A4D.toInt()))
        if (status?.isBreakdown == true) {
            routeCard.addView(bodyText("Message: ${status.breakdownMessage.orEmpty()}", 0xFF5F2120.toInt()))
        }
        root.addView(routeCard)

        root.addView(metricCard("Registered Users", summary.usersCount.toString(), "Profiles saved under Firebase users"))
        root.addView(metricCard("Safe-Reach Logs", summary.safeReachCount.toString(), "Successful destination confirmations"))
        root.addView(metricCard("Breakdown Logs", summary.breakdownCount.toString(), "Breakdown reports stored for review"))

        root.addView(secondaryButton("Refresh Summary") { showAdminSummary(route) }, matchWrap().withMargins(dp(16), dp(16), dp(16), dp(8)))
        root.addView(secondaryButton("Back to dashboard") { showDashboard(route) }, matchWrap().withMargins(dp(16), 0, dp(16), dp(18)))
        setContentView(scroll(root))
    }

    private fun confirmBreakdown(route: BusRoute, landmark: Landmark) {
        AlertDialog.Builder(this)
            .setTitle("Report breakdown?")
            .setMessage("This will mark Route ${route.number} as delayed near ${landmark.name}.")
            .setPositiveButton("Report") { _, _ ->
                sendBreakdownAlert(route, landmark)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmClearBreakdown(route: BusRoute) {
        AlertDialog.Builder(this)
            .setTitle("Mark issue resolved?")
            .setMessage("This will remove the active breakdown alert for Route ${route.number}.")
            .setPositiveButton("Resolve") { _, _ ->
                clearBreakdownAlert(route)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun sendRoutePing(route: BusRoute, landmark: Landmark, source: String) {
        val pingedBy = repository.userName().ifBlank { repository.userRole().displayName }
        repository.savePing(route, landmark, "$pingedBy (${sourceLabel(source)})")
        showDashboard(route)

        firebaseRepository.sendPing(
            routeId = route.id,
            landmark = landmark,
            pingedBy = pingedBy,
            source = source,
            onDone = {
                Toast.makeText(
                    this,
                    "Firebase updated: Route ${route.number} at ${landmark.name}",
                    Toast.LENGTH_LONG
                ).show()
            },
            onError = {
                Toast.makeText(
                    this,
                    "Saved locally, Firebase failed: $it",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    private fun sendBreakdownAlert(route: BusRoute, landmark: Landmark) {
        val message = "Breakdown reported near ${landmark.name}. Please arrange alternate transport."
        val timestamp = System.currentTimeMillis()
        val reportedBy = repository.userName().ifBlank { repository.userRole().displayName }
        repository.reportBreakdown(route, landmark)
        showDashboard(route)

        firebaseRepository.reportBreakdown(
            routeId = route.id,
            message = message,
            onDone = {
                Toast.makeText(this, "Firebase breakdown alert sent for Route ${route.number}", Toast.LENGTH_LONG).show()
            },
            onError = {
                Toast.makeText(this, "Saved locally, Firebase failed: $it", Toast.LENGTH_LONG).show()
            }
        )

        firebaseRepository.logBreakdown(
            userId = repository.firebaseUserId(),
            reportedBy = reportedBy,
            role = repository.userRole().name,
            routeId = route.id,
            landmarkName = landmark.name,
            message = message,
            timestamp = timestamp,
            onDone = {
                Toast.makeText(this, "Breakdown logged in Firebase", Toast.LENGTH_SHORT).show()
            },
            onError = {
                Toast.makeText(this, "Breakdown log failed: $it", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun clearBreakdownAlert(route: BusRoute) {
        repository.clearBreakdown(route)
        showDashboard(route)

        firebaseRepository.clearBreakdown(
            routeId = route.id,
            onDone = {
                Toast.makeText(this, "Breakdown cleared in Firebase", Toast.LENGTH_LONG).show()
            },
            onError = {
                Toast.makeText(this, "Cleared locally. Firebase failed: $it", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun sourceLabel(source: String): String = when (source) {
        "gps" -> "GPS auto-ping"
        "manual" -> "conductor manual"
        else -> "community ping"
    }

    private fun sendSafeReach(route: BusRoute) {
        val time = repository.markSafeReach()
        val studentName = repository.studentName().ifBlank { "Your child" }
        val message = "Dear Parent, $studentName has safely reached ${route.destination} at ${formatTime(time)}. - Vidya-Vahini"

        firebaseRepository.logSafeReach(
            userId = repository.firebaseUserId(),
            studentName = studentName,
            routeId = route.id,
            destination = route.destination,
            parentPhone = repository.parentPhone(),
            timestamp = time,
            onDone = {
                Toast.makeText(this, "Safe-Reach logged in Firebase", Toast.LENGTH_SHORT).show()
            },
            onError = {
                Toast.makeText(this, "Safe-Reach saved locally. Firebase failed: $it", Toast.LENGTH_LONG).show()
            }
        )

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${repository.parentPhone()}")
            putExtra("sms_body", message)
        }
        try {
            startActivity(intent)
            Toast.makeText(this, "SMS message prepared for parent", Toast.LENGTH_LONG).show()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Safe-Reach marked. No SMS app found on this device.", Toast.LENGTH_LONG).show()
        }
        showSafety(route)
    }

    private fun resetSafeReach(route: BusRoute) {
        repository.resetSafeReach()
        Toast.makeText(this, "Safe-Reach reset for demo", Toast.LENGTH_SHORT).show()
        showSafety(route)
    }

    private fun routeLine(route: BusRoute, busStopId: String?, selectedStopId: String): View {
        val scroll = HorizontalScrollView(this).apply {
            setBackgroundColor(colorBackground)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(18))
        }
        val busIndex = route.landmarks.indexOfFirst { it.id == busStopId }
        route.landmarks.forEachIndexed { index, landmark ->
            val stop = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumWidth = dp(92)
            }
            val dotColor = when {
                index == busIndex -> colorPrimary
                index <= busIndex -> colorSuccess
                else -> 0xFFB8C4D2.toInt()
            }
            stop.addView(TextView(this).apply {
                text = if (index == busIndex) "BUS" else if (landmark.id == selectedStopId) "YOU" else ""
                textSize = 11f
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(colorPrimary)
            }, fixed(dp(60), dp(20)))
            stop.addView(View(this).apply { background = rounded(dotColor, dp(999), 0, 0) }, fixed(dp(18), dp(18)))
            stop.addView(TextView(this).apply {
                text = landmark.name
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(colorMuted)
                maxLines = 2
            }, fixed(dp(88), dp(42)))
            row.addView(stop)
            if (index < route.landmarks.lastIndex) {
                row.addView(View(this).apply {
                    setBackgroundColor(if (index < busIndex) colorSuccess else 0xFFD5DEE8.toInt())
                }, fixed(dp(38), dp(4)))
            }
        }
        scroll.addView(row)
        return scroll
    }

    private fun verticalRoot() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(colorBackground)
    }

    private fun header(title: String, subtitle: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(28), dp(20), dp(22))
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(colorPrimaryDark, colorPrimary)
        )
        addView(TextView(context).apply {
            text = title
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        addView(TextView(context).apply {
            text = subtitle
            textSize = 14f
            setTextColor(0xFFE8EEF5.toInt())
            setLineSpacing(dp(2).toFloat(), 1.0f)
        }, matchWrap().withMargins(0, dp(6), 0, 0))
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = rounded(colorSurface, dp(8), colorBorder, dp(1))
        elevation = dp(3).toFloat()
        layoutParams = matchWrap().withMargins(dp(16), dp(10), dp(16), dp(6))
    }

    private fun alertCard(title: String, message: String): View = card().apply {
        background = rounded(0xFFFFF1F0.toInt(), dp(8), colorDanger, dp(2))
        addView(titleText(title).apply { setTextColor(colorDanger) })
        addView(bodyText(message, 0xFF5F2120.toInt()))
    }

    private fun infoCard(title: String, message: String): View = card().apply {
        addView(titleText(title))
        addView(bodyText(message, 0xFF586575.toInt()))
    }

    private fun metricCard(title: String, value: String, message: String): View = card().apply {
        addView(bodyText(title, 0xFF647386.toInt()))
        addView(bigMetric(value))
        addView(bodyText(message, 0xFF586575.toInt()))
    }

    private fun titleText(textValue: String) = TextView(this).apply {
        text = textValue
        textSize = 18f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(colorPrimary)
        includeFontPadding = true
    }

    private fun bodyText(textValue: String, color: Int) = TextView(this).apply {
        text = textValue
        textSize = 14f
        setTextColor(color)
        setPadding(0, dp(4), 0, 0)
        setLineSpacing(dp(2).toFloat(), 1.0f)
    }

    private fun bigMetric(textValue: String) = TextView(this).apply {
        text = textValue
        textSize = 42f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(colorSuccess)
        setPadding(0, dp(6), 0, dp(4))
    }

    private fun primaryButton(textValue: String) = Button(this).apply {
        text = textValue
        isAllCaps = false
        textSize = 16f
        setTextColor(0xFFFFFFFF.toInt())
        background = rounded(colorSuccess, dp(8), 0, 0)
        minHeight = dp(54)
    }

    private fun secondaryButton(textValue: String, action: () -> Unit) = Button(this).apply {
        text = textValue
        isAllCaps = false
        textSize = 14f
        setTextColor(colorPrimary)
        background = rounded(0xFFE8EEF5.toInt(), dp(8), 0xFFD5DEE8.toInt(), dp(1))
        minHeight = dp(48)
        setOnClickListener { action() }
    }

    private fun dangerButton(textValue: String, action: () -> Unit) = Button(this).apply {
        text = textValue
        isAllCaps = false
        textSize = 14f
        setTextColor(0xFFFFFFFF.toInt())
        background = rounded(colorDanger, dp(8), 0, 0)
        minHeight = dp(48)
        setOnClickListener { action() }
    }

    private fun scroll(content: View): ScrollView = ScrollView(this).apply {
        setBackgroundColor(colorBackground)
        addView(content)
    }

    private fun rounded(fill: Int, radius: Int, stroke: Int, strokeWidth: Int) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radius.toFloat()
            if (strokeWidth > 0) setStroke(strokeWidth, stroke)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun formatTime(timestamp: Long): String {
        if (timestamp <= 0L) return "--"
        return dateFormat.format(Date(timestamp))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun weightWrap() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

    private fun fixed(width: Int, height: Int) = LinearLayout.LayoutParams(width, height)

    private fun LinearLayout.LayoutParams.withMargins(left: Int, top: Int, right: Int, bottom: Int): LinearLayout.LayoutParams {
        setMargins(left, top, right, bottom)
        return this
    }

    private enum class Screen {
        PROFILE_SETUP,
        ROUTE_SELECTION,
        DASHBOARD,
        SAFETY,
        ADMIN_SUMMARY
    }

    private companion object {
        const val LOCATION_REQUEST_CODE = 42
    }

}
