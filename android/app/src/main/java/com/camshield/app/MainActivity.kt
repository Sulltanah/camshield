package com.camshield.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.util.Date
import kotlin.math.roundToInt

/**
 * The employee's status screen: "Camera locked" or "Camera unlocked".
 * The actual work happens in EnforcementService.
 */
class MainActivity : Activity() {

    private lateinit var policy: DevicePolicy

    private lateinit var statusCircle: FrameLayout
    private lateinit var statusIcon: ImageView
    private lateinit var statusBadge: TextView
    private lateinit var statusTitle: TextView
    private lateinit var statusSubtitle: TextView
    private lateinit var row1Label: TextView
    private lateinit var row1Value: TextView
    private lateinit var row2Label: TextView
    private lateinit var row2Value: TextView
    private lateinit var row3Value: TextView
    private lateinit var note: TextView
    private lateinit var footer: TextView
    private lateinit var ownerBadge: TextView
    private lateinit var ownerHelp: TextView
    private lateinit var btnRelease: Button

    private val listener: (EnforcementState.Snapshot) -> Unit = { render(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Prefs.isPaired(this)) {
            startActivity(Intent(this, PairActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)
        policy = DevicePolicy(this)

        statusCircle = findViewById(R.id.statusCircle)
        statusIcon = findViewById(R.id.statusIcon)
        statusBadge = findViewById(R.id.statusBadge)
        statusTitle = findViewById(R.id.statusTitle)
        statusSubtitle = findViewById(R.id.statusSubtitle)
        row1Label = findViewById(R.id.row1Label)
        row1Value = findViewById(R.id.row1Value)
        row2Label = findViewById(R.id.row2Label)
        row2Value = findViewById(R.id.row2Value)
        row3Value = findViewById(R.id.row3Value)
        note = findViewById(R.id.note)
        footer = findViewById(R.id.footer)
        ownerBadge = findViewById(R.id.ownerBadge)
        ownerHelp = findViewById(R.id.ownerHelp)
        btnRelease = findViewById(R.id.btnRelease)

        footer.text = getString(R.string.linked_to, Prefs.employeeName(this))
        btnRelease.setOnClickListener { releaseForTesting() }
    }

    override fun onResume() {
        super.onResume()
        if (!::policy.isInitialized) return
        prepareAndStart()
        EnforcementState.addListener(listener)
        render(EnforcementState.current)
    }

    override fun onPause() {
        EnforcementState.removeListener(listener)
        super.onPause()
    }

    /** Grant permissions (as Device Owner), apply protection, then start the background service. */
    private fun prepareAndStart() {
        if (policy.isOwner()) {
            policy.grantOwnPermissions()
            policy.applyProtection(Prefs.keepLocationOn(this), Prefs.blockUninstall(this))
        }

        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
            requestPermissions(perms.toTypedArray(), REQ_LOCATION)
            return
        }
        if (!has(Manifest.permission.ACCESS_BACKGROUND_LOCATION) && !askedBackground) {
            askedBackground = true
            requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), REQ_BACKGROUND)
        }
        startForegroundService(Intent(this, EnforcementService::class.java))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION && has(Manifest.permission.ACCESS_FINE_LOCATION)) prepareAndStart()
    }

    private fun has(perm: String) = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun render(s: EnforcementState.Snapshot?) {
        val locked = s?.locked ?: policy.isCameraLocked()
        val accent = if (locked) RED else GREEN

        (statusCircle.background?.mutate() as? GradientDrawable)?.setColor(accent)
        statusIcon.setImageResource(if (locked) R.drawable.ic_camera_off else R.drawable.ic_camera)
        statusIcon.setColorFilter(if (locked) Color.WHITE else BLACK)
        statusTitle.setText(if (locked) R.string.camera_locked else R.string.camera_unlocked)

        statusBadge.setTextColor(if (locked) RED_TEXT else GREEN_TEXT)
        statusBadge.setBackgroundResource(if (locked) R.drawable.badge_red else R.drawable.badge_green)

        when (s?.reason) {
            EnforcementState.Reason.INSIDE_ZONE -> {
                statusBadge.setText(R.string.badge_restricted)
                statusSubtitle.text = getString(R.string.sub_inside, s?.zoneName ?: "")
            }
            EnforcementState.Reason.NEAR_EDGE -> {
                statusBadge.setText(R.string.badge_restricted)
                statusSubtitle.text = getString(R.string.sub_near_edge, s?.zoneName ?: "")
            }
            EnforcementState.Reason.FAKE_LOCATION -> {
                statusBadge.setText(R.string.badge_fake)
                statusSubtitle.setText(R.string.sub_fake)
            }
            EnforcementState.Reason.NONE -> {
                statusBadge.setText(R.string.badge_outside)
                statusSubtitle.setText(R.string.sub_outside)
            }
            null -> {
                statusBadge.setText(R.string.badge_waiting)
                statusSubtitle.setText(R.string.sub_waiting)
            }
        }

        val zoneName = s?.zoneName
        val nearestName = s?.nearestZoneName
        val nearestMeters = s?.nearestMeters
        if (locked && zoneName != null) {
            row1Label.setText(R.string.row_zone)
            row1Value.text = zoneName
            row2Label.setText(R.string.row_locked_since)
        } else {
            row1Label.setText(R.string.row_nearest)
            row1Value.text = if (nearestName != null && nearestMeters != null) {
                getString(R.string.nearest_value, nearestName, formatMeters(nearestMeters))
            } else {
                getString(R.string.none)
            }
            row2Label.setText(R.string.row_last_change)
        }
        row2Value.text = s?.let { DateFormat.getTimeFormat(this).format(Date(it.changedAt)) } ?: "—"
        row3Value.text = if (s != null) getString(R.string.updated_just_now) else "—"
        note.setText(if (locked) R.string.note_locked else R.string.note_unlocked)

        val owner = policy.isOwner()
        ownerBadge.setText(if (owner) R.string.owner_yes else R.string.owner_no)
        ownerBadge.setTextColor(if (owner) GREEN_TEXT else RED_TEXT)
        ownerHelp.visibility = if (owner) View.GONE else View.VISIBLE
        btnRelease.isEnabled = owner
        btnRelease.alpha = if (owner) 1f else 0.35f
    }

    private fun formatMeters(m: Double): String =
        if (m >= 1000) "%.1f km".format(m / 1000) else "${m.roundToInt()} m"

    /** Testing only: stop everything and remove Device Owner so the app can be uninstalled. */
    private fun releaseForTesting() {
        stopService(Intent(this, EnforcementService::class.java))
        policy.releaseAll()
        Toast.makeText(this, R.string.toast_released, Toast.LENGTH_LONG).show()
        render(EnforcementState.current?.copy(locked = false))
    }

    companion object {
        private const val REQ_LOCATION = 10
        private const val REQ_BACKGROUND = 11
        private var askedBackground = false
        private val RED = Color.parseColor("#EF4444")
        private val GREEN = Color.parseColor("#22C55E")
        private val RED_TEXT = Color.parseColor("#F87171")
        private val GREEN_TEXT = Color.parseColor("#4ADE80")
        private val BLACK = Color.parseColor("#0B0C0F")
    }
}
