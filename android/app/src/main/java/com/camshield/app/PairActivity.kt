package com.camshield.app

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException

/**
 * First run: the employee enters the 6-digit code shown on the admin dashboard.
 * This links the phone to the employee. It only happens once — there is no logout.
 */
class PairActivity : Activity() {

    private lateinit var codeInput: EditText
    private lateinit var linkButton: Button
    private lateinit var message: TextView

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pair)

        codeInput = findViewById(R.id.codeInput)
        linkButton = findViewById(R.id.linkButton)
        message = findViewById(R.id.pairMessage)

        linkButton.setOnClickListener { onLink() }
        ensureSignedIn {}
    }

    /** Each phone signs in anonymously so Firestore knows who is writing. */
    private fun ensureSignedIn(then: (String) -> Unit) {
        val user = auth.currentUser
        if (user != null) {
            then(user.uid)
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { then(it.user!!.uid) }
            .addOnFailureListener {
                Log.e(TAG, "Anonymous sign-in failed", it)
                showError(getString(R.string.pair_error_network))
            }
    }

    private fun onLink() {
        val code = codeInput.text.toString().trim()
        if (code.length != 6 || !code.all { it.isDigit() }) {
            showError(getString(R.string.pair_error_format))
            return
        }
        setBusy(true)
        ensureSignedIn { uid -> checkCode(code, uid) }
    }

    private fun checkCode(code: String, uid: String) {
        val codeRef = db.collection("pairingCodes").document(code)
        codeRef.get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener showError(getString(R.string.pair_error_not_found))
                if (doc.getBoolean("used") == true) return@addOnSuccessListener showError(getString(R.string.pair_error_used))
                val expiresAt = doc.getTimestamp("expiresAt")
                if (expiresAt != null && expiresAt < Timestamp.now()) {
                    return@addOnSuccessListener showError(getString(R.string.pair_error_expired))
                }

                val name = doc.getString("employeeName") ?: ""
                val employeeId = doc.getString("employeeId") ?: ""
                @Suppress("UNCHECKED_CAST")
                val protection = doc.get("protection") as? Map<String, Any?> ?: emptyMap()
                val keepLocationOn = protection["keepLocationOn"] as? Boolean ?: true
                val lockOnMock = protection["lockOnMock"] as? Boolean ?: true
                val blockUninstall = protection["blockUninstall"] as? Boolean ?: false

                val batch = db.batch()
                batch.set(
                    db.collection("devices").document(uid),
                    hashMapOf(
                        "authUid" to uid,
                        "employeeName" to name,
                        "employeeId" to employeeId,
                        "model" to "${Build.MANUFACTURER} ${Build.MODEL}",
                        "pairedAt" to FieldValue.serverTimestamp(),
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "cameraLocked" to false,
                        "protection" to protection,
                        "pairingCode" to code,
                    ),
                )
                batch.update(codeRef, mapOf("used" to true, "deviceId" to uid))
                batch.set(
                    db.collection("events").document(),
                    hashMapOf(
                        "deviceId" to uid,
                        "employeeName" to name,
                        "type" to "PAIRED",
                        "at" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.commit()
                    .addOnSuccessListener {
                        Prefs.savePairing(this, name, keepLocationOn, lockOnMock, blockUninstall)
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                    .addOnFailureListener {
                        Log.e(TAG, "Pairing failed", it)
                        // Denied by the security rules: the code was used by another phone,
                        // expired, or is not valid any more
                        showError(getString(if (isDenied(it)) R.string.pair_error_invalid else R.string.pair_error_network))
                    }
            }
            .addOnFailureListener {
                Log.e(TAG, "Could not read code", it)
                // The rules only let a phone read a code that exists, is unused and has not expired
                showError(getString(if (isDenied(it)) R.string.pair_error_invalid else R.string.pair_error_network))
            }
    }

    private fun isDenied(e: Exception): Boolean =
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED

    private fun setBusy(busy: Boolean) {
        linkButton.isEnabled = !busy
        linkButton.alpha = if (busy) 0.5f else 1f
        linkButton.setText(if (busy) R.string.pair_linking else R.string.pair_button)
        if (busy) message.visibility = View.GONE
    }

    private fun showError(text: String) {
        setBusy(false)
        message.text = text
        message.visibility = View.VISIBLE
    }

    companion object {
        private const val TAG = "CamShield"
    }
}
