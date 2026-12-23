package com.camshield.app

import android.content.Context
import android.content.SharedPreferences

/** Small local settings saved on the phone. */
object Prefs {
    private fun sp(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences("camshield", Context.MODE_PRIVATE)

    fun isPaired(ctx: Context) = sp(ctx).getBoolean("paired", false)
    fun employeeName(ctx: Context) = sp(ctx).getString("employeeName", "") ?: ""
    fun keepLocationOn(ctx: Context) = sp(ctx).getBoolean("keepLocationOn", true)
    fun lockOnMock(ctx: Context) = sp(ctx).getBoolean("lockOnMock", true)
    fun blockUninstall(ctx: Context) = sp(ctx).getBoolean("blockUninstall", false)

    fun savePairing(
        ctx: Context,
        employeeName: String,
        keepLocationOn: Boolean,
        lockOnMock: Boolean,
        blockUninstall: Boolean,
    ) {
        sp(ctx).edit()
            .putBoolean("paired", true)
            .putString("employeeName", employeeName)
            .putBoolean("keepLocationOn", keepLocationOn)
            .putBoolean("lockOnMock", lockOnMock)
            .putBoolean("blockUninstall", blockUninstall)
            .apply()
    }

    fun clear(ctx: Context) = sp(ctx).edit().clear().apply()

    // Offline copy of the zones, so locking works without internet
    fun cachedZones(ctx: Context) = sp(ctx).getString("zonesJson", null)
    fun saveZones(ctx: Context, json: String) = sp(ctx).edit().putString("zonesJson", json).apply()
}
