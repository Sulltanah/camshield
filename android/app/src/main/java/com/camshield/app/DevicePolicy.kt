package com.camshield.app

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.UserManager
import android.util.Log

/**
 * Everything that needs Device Owner rights lives here.
 */
class DevicePolicy(context: Context) {

    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin = AdminReceiver.component(context)
    private val pkg = context.packageName

    fun isOwner(): Boolean = dpm.isDeviceOwnerApp(pkg)

    /** null = has ANY admin on the device disabled the camera */
    fun isCameraLocked(): Boolean = dpm.getCameraDisabled(null)

    /** The core of CamShield: turn every camera on the device off or on. */
    fun setCameraLocked(locked: Boolean) {
        if (!isOwner()) return
        try {
            dpm.setCameraDisabled(admin, locked)
            Log.i(TAG, "Camera ${if (locked) "LOCKED" else "UNLOCKED"}")
        } catch (e: SecurityException) {
            Log.e(TAG, "Could not change camera policy", e)
        }
    }

    /** As Device Owner, CamShield can grant its own permissions so the employee isn't asked. */
    fun grantOwnPermissions() {
        if (!isOwner()) return
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        )
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        perms.forEach { perm ->
            try {
                dpm.setPermissionGrantState(admin, pkg, perm, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
            } catch (e: Exception) {
                Log.w(TAG, "Could not grant $perm", e)
            }
        }
    }

    /** Hardening: keep location on and (optionally) stop CamShield from being uninstalled. */
    fun applyProtection(keepLocationOn: Boolean, blockUninstall: Boolean) {
        if (!isOwner()) return
        try {
            if (keepLocationOn) {
                if (Build.VERSION.SDK_INT >= 30) dpm.setLocationEnabled(admin, true)
                dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_LOCATION)
            } else {
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_LOCATION)
            }
            dpm.setUninstallBlocked(admin, pkg, blockUninstall)
        } catch (e: Exception) {
            Log.w(TAG, "Could not apply protection", e)
        }
    }

    /** Testing only: undo everything and give up Device Owner so the app can be removed. */
    @Suppress("DEPRECATION")
    fun releaseAll() {
        if (!isOwner()) return
        try {
            dpm.setCameraDisabled(admin, false)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_LOCATION)
            dpm.setUninstallBlocked(admin, pkg, false)
            dpm.clearDeviceOwnerApp(pkg)
            Log.i(TAG, "Device Owner released")
        } catch (e: Exception) {
            Log.e(TAG, "Could not release Device Owner", e)
        }
    }

    companion object {
        private const val TAG = "CamShield"
    }
}
