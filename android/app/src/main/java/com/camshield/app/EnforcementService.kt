package com.camshield.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Runs in the background, watches the location and enforces the zones:
 * inside a zone -> camera locked, outside -> camera unlocked.
 */
class EnforcementService : Service() {

    private lateinit var fused: FusedLocationProviderClient
    private lateinit var policy: DevicePolicy
    private val db by lazy { FirebaseFirestore.getInstance() }

    private var lastLocation: Location? = null
    private var currentZoneId: String? = null      // zone that currently locks the camera
    private var currentZoneName: String? = null
    private var currentReason = EnforcementState.Reason.NONE
    private var lastChangeAt = System.currentTimeMillis()
    private var lastHeartbeatAt = 0L
    private var lastMockAt = 0L          // time of the last reading flagged as fake GPS
    private var initialized = false
    private var updatesRequested = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { onLocation(it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        policy = DevicePolicy(this)
        fused = LocationServices.getFusedLocationProviderClient(this)
        createChannel()
        ZoneStore.loadCache(this)
        ZoneStore.startListening(this) { lastLocation?.let { onLocation(it) } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification(getString(R.string.notif_starting))
        // The foreground-service type argument exists only on Android 10 (API 29) and later
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        requestUpdates()
        return START_STICKY
    }

    private fun requestUpdates() {
        if (updatesRequested) return
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "No location permission, stopping service")
            stopSelf()
            return
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
            .setMinUpdateIntervalMillis(2_000L)
            .build()
        try {
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            updatesRequested = true
        } catch (e: SecurityException) {
            Log.e(TAG, "Location permission missing", e)
            stopSelf()
        }
    }

    /** Decide what the camera should be for this location. */
    private fun onLocation(loc: Location) {
        lastLocation = loc
        val p = LatLng(loc.latitude, loc.longitude)
        val zones = ZoneStore.zones

        // On some phones (seen on Android 9) the fused location keeps delivering the fake
        // position but only some readings carry the mock flag. Once a fake reading is seen,
        // keep treating the location as fake until no flagged reading has come for MOCK_HOLD_MS.
        val now = System.currentTimeMillis()
        if (isMockLocation(loc)) lastMockAt = now
        val isMock = lastMockAt > 0 && now - lastMockAt < MOCK_HOLD_MS
        val inside = zones.firstOrNull { Geo.contains(p, it.points) }
        val nearest = zones
            .map { it to Geo.distanceToEdgeMeters(p, it.points) }
            .minByOrNull { it.second }

        // Safety margin: GPS can be off by "accuracy" metres. If we're that close to a zone
        // edge, we can't be sure we're outside, so we lock to be safe.
        val nearEdge = inside == null && nearest != null && loc.hasAccuracy() &&
            nearest.second <= loc.accuracy

        val reason: EnforcementState.Reason
        val zone: Zone?
        when {
            isMock && Prefs.lockOnMock(this) -> { reason = EnforcementState.Reason.FAKE_LOCATION; zone = null }
            inside != null -> { reason = EnforcementState.Reason.INSIDE_ZONE; zone = inside }
            nearEdge -> { reason = EnforcementState.Reason.NEAR_EDGE; zone = nearest!!.first }
            else -> { reason = EnforcementState.Reason.NONE; zone = null }
        }
        val shouldLock = reason != EnforcementState.Reason.NONE

        val changed = !initialized || reason != currentReason || zone?.id != currentZoneId
        if (changed) {
            logTransition(loc, zone, reason)
            currentZoneId = zone?.id
            currentZoneName = zone?.name
            currentReason = reason
            lastChangeAt = System.currentTimeMillis()
            initialized = true
        }

        // Enforce every time (cheap) so the camera can't drift from the expected state.
        if (policy.isCameraLocked() != shouldLock) policy.setCameraLocked(shouldLock)

        EnforcementState.publish(
            EnforcementState.Snapshot(
                locked = shouldLock,
                reason = reason,
                zoneName = zone?.name,
                nearestZoneName = nearest?.first?.name,
                nearestMeters = nearest?.second,
                changedAt = lastChangeAt,
                updatedAt = System.currentTimeMillis(),
            ),
        )

        if (changed) updateNotification(shouldLock, zone?.name, reason)

        if (changed || now - lastHeartbeatAt > HEARTBEAT_MS) {
            lastHeartbeatAt = now
            sendHeartbeat(loc, shouldLock, zone, isMock)
        }
    }

    /** True when the location comes from a fake GPS app. */
    @Suppress("DEPRECATION")
    private fun isMockLocation(loc: Location): Boolean =
        if (Build.VERSION.SDK_INT >= 31) loc.isMock else loc.isFromMockProvider

    /** Write ENTER / EXIT / FAKE_LOCATION events for the admin's event log. */
    private fun logTransition(loc: Location, newZone: Zone?, newReason: EnforcementState.Reason) {
        if (!initialized) {
            // First reading after start: only log if we start inside a zone or with fake GPS
            when (newReason) {
                EnforcementState.Reason.INSIDE_ZONE, EnforcementState.Reason.NEAR_EDGE -> writeEvent("ENTER", newZone, loc)
                EnforcementState.Reason.FAKE_LOCATION -> writeEvent("FAKE_LOCATION", null, loc)
                EnforcementState.Reason.NONE -> Unit
            }
            return
        }
        val oldZoneId = currentZoneId
        val oldZoneName = currentZoneName
        if (oldZoneId != null && oldZoneId != newZone?.id) {
            writeEvent("EXIT", Zone(oldZoneId, oldZoneName ?: "", emptyList()), loc)
        }
        if (newZone != null && newZone.id != oldZoneId) writeEvent("ENTER", newZone, loc)
        if (newReason == EnforcementState.Reason.FAKE_LOCATION && currentReason != newReason) {
            writeEvent("FAKE_LOCATION", null, loc)
        }
    }

    private fun writeEvent(type: String, zone: Zone?, loc: Location) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        Log.i(TAG, "Event $type ${zone?.name ?: ""}")
        db.collection("events").add(
            hashMapOf(
                "deviceId" to uid,
                "employeeName" to Prefs.employeeName(this),
                "type" to type,
                "zoneId" to zone?.id,
                "zoneName" to zone?.name,
                "lat" to loc.latitude,
                "lng" to loc.longitude,
                "at" to FieldValue.serverTimestamp(),
            ),
        )
    }

    /** Keep the admin dashboard up to date with this device's position and status. */
    private fun sendHeartbeat(loc: Location, locked: Boolean, zone: Zone?, isMock: Boolean) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        db.collection("devices").document(uid).set(
            hashMapOf(
                "lastSeen" to FieldValue.serverTimestamp(),
                "lat" to loc.latitude,
                "lng" to loc.longitude,
                "accuracy" to loc.accuracy.toDouble(),
                "cameraLocked" to locked,
                "zoneId" to zone?.id,
                "zoneName" to zone?.name,
                "mockDetected" to isMock,
                "isDeviceOwner" to policy.isOwner(),
            ),
            SetOptions.merge(),
        )
    }

    // ---------- Notification ----------

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(locked: Boolean, zoneName: String?, reason: EnforcementState.Reason) {
        val text = when {
            reason == EnforcementState.Reason.FAKE_LOCATION -> getString(R.string.notif_fake)
            locked -> getString(R.string.notif_locked, zoneName ?: "")
            else -> getString(R.string.notif_unlocked)
        }
        getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(text))
    }

    override fun onDestroy() {
        if (updatesRequested) fused.removeLocationUpdates(callback)
        ZoneStore.stopListening()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "CamShield"
        private const val CHANNEL_ID = "enforcement"
        private const val NOTIF_ID = 1
        private const val HEARTBEAT_MS = 30_000L
        private const val MOCK_HOLD_MS = 120_000L   // stay locked 2 min after the last fake reading
    }
}
