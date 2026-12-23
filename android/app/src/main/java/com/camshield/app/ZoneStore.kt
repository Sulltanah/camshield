package com.camshield.app

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the list of active zones in memory, in sync with Firestore,
 * and saved on the phone for offline use.
 */
object ZoneStore {
    private const val TAG = "CamShield"

    @Volatile
    var zones: List<Zone> = emptyList()
        private set

    private var registration: ListenerRegistration? = null

    fun loadCache(ctx: Context) {
        val json = Prefs.cachedZones(ctx) ?: return
        try {
            val arr = JSONArray(json)
            zones = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val pts = o.getJSONArray("points")
                Zone(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    points = (0 until pts.length()).map { k ->
                        val p = pts.getJSONObject(k)
                        LatLng(p.getDouble("lat"), p.getDouble("lng"))
                    },
                )
            }
            Log.i(TAG, "Loaded ${zones.size} cached zones")
        } catch (e: Exception) {
            Log.w(TAG, "Could not read cached zones", e)
        }
    }

    fun startListening(ctx: Context, onChange: () -> Unit) {
        registration?.remove()
        registration = FirebaseFirestore.getInstance()
            .collection("zones")
            .whereEqualTo("isActive", true)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Zone listener error", error)
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                zones = snap.documents.mapNotNull { parse(it) }
                saveCache(ctx)
                Log.i(TAG, "Zones updated: ${zones.size}")
                onChange()
            }
    }

    fun stopListening() {
        registration?.remove()
        registration = null
    }

    private fun parse(doc: DocumentSnapshot): Zone? {
        val raw = doc.get("points") as? List<*> ?: return null
        val points = raw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val lat = (m["lat"] as? Number)?.toDouble()
            val lng = (m["lng"] as? Number)?.toDouble()
            if (lat == null || lng == null) null else LatLng(lat, lng)
        }
        if (points.size < 3) return null
        return Zone(doc.id, doc.getString("name") ?: "Restricted zone", points)
    }

    private fun saveCache(ctx: Context) {
        val arr = JSONArray()
        zones.forEach { z ->
            val pts = JSONArray()
            z.points.forEach { p -> pts.put(JSONObject().put("lat", p.lat).put("lng", p.lng)) }
            arr.put(JSONObject().put("id", z.id).put("name", z.name).put("points", pts))
        }
        Prefs.saveZones(ctx, arr.toString())
    }
}
