package com.camshield.app

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArraySet

/** Latest status, shared between the background service and the screen. */
object EnforcementState {

    enum class Reason { INSIDE_ZONE, NEAR_EDGE, FAKE_LOCATION, NONE }

    data class Snapshot(
        val locked: Boolean,
        val reason: Reason,
        val zoneName: String?,
        val nearestZoneName: String?,
        val nearestMeters: Double?,
        val changedAt: Long,
        val updatedAt: Long,
    )

    @Volatile
    var current: Snapshot? = null
        private set

    private val listeners = CopyOnWriteArraySet<(Snapshot) -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    fun publish(s: Snapshot) {
        current = s
        main.post { listeners.forEach { it(s) } }
    }

    fun addListener(l: (Snapshot) -> Unit) {
        listeners += l
    }

    fun removeListener(l: (Snapshot) -> Unit) {
        listeners -= l
    }
}
