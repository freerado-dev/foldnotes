package com.foldnotes.app.data

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/** Fingerprint, face or the phone's PIN through the system dialog. */
object AppLock {
    fun available(a: Activity) = a.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    @Suppress("DEPRECATION")
    fun ask(a: Activity, title: String, onOk: () -> Unit) {
        // Without any screen lock there is nothing to check against; never lock the user out of the notes.
        if (!available(a)) { onOk(); return }
        val b = BiometricPrompt.Builder(a).setTitle(title)
        if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        else b.setDeviceCredentialAllowed(true)
        b.build().authenticate(CancellationSignal(), a.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onOk()
        })
    }
}
