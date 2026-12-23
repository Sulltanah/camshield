package com.camshield.app

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context

/**
 * The Device Admin receiver. Android uses this component to identify
 * CamShield as the Device Owner of the phone.
 *
 * Make the app Device Owner (emulator / test phone with NO accounts):
 *   adb shell dpm set-device-owner com.camshield.app/.AdminReceiver
 */
class AdminReceiver : DeviceAdminReceiver() {

    companion object {
        fun component(context: Context): ComponentName =
            ComponentName(context.applicationContext, AdminReceiver::class.java)
    }
}
