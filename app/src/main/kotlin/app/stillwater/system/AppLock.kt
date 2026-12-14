package app.stillwater.system

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.stillwater.domain.AppLockPolicy
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The optional app lock (Settings > Privacy > App lock). It keeps Lull's screens covered until the
 * person passes the phone's own biometric or screen-lock check. It is an access gate for the UI on an
 * unlocked phone; it does not encrypt stored data (see docs/security/SECURITY_AUDIT.md, LULL-SEC-018).
 */
@Singleton
class AppLock @Inject constructor() {
    private val _locked = MutableStateFlow(true)
    /** True while the lock screen must cover the app. Only meaningful when the setting is on. */
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    private var everUnlocked = false
    private var backgroundedAt: Long? = null

    fun onForeground(enabled: Boolean) {
        if (AppLockPolicy.shouldLock(enabled, everUnlocked, backgroundedAt, SystemClock.elapsedRealtime())) _locked.value = true
        backgroundedAt = null
    }

    fun onBackground() { if (!_locked.value) backgroundedAt = SystemClock.elapsedRealtime() }

    /** Called only from a successful BiometricPrompt result. */
    fun markUnlocked() { everUnlocked = true; backgroundedAt = null; _locked.value = false }

    companion object {
        /** Biometrics with the screen lock as fallback. Strong biometrics need API 30+ to pair with the PIN. */
        val authenticators: Int = if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_STRONG or DEVICE_CREDENTIAL else BIOMETRIC_WEAK or DEVICE_CREDENTIAL

        /** The phone has a screen lock (and so something to check against). */
        fun canAuthenticate(context: Context): Boolean =
            BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS

        /**
         * Shows the system prompt. [onResult] gets true only on success; cancel, lockout and errors give
         * false and a short message suitable for the screen.
         */
        fun authenticate(context: Context, title: String, subtitle: String?, onResult: (Boolean, String?) -> Unit) {
            val activity = context.findFragmentActivity() ?: return onResult(false, "Can't show the unlock prompt here.")
            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true, null)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON || errorCode == BiometricPrompt.ERROR_CANCELED
                    onResult(false, if (cancelled) null else errString.toString())
                }
                // A failed fingerprint try keeps the prompt open; nothing to do.
            })
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .apply { if (subtitle != null) setSubtitle(subtitle) }
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)
                .build()
            prompt.authenticate(info)
        }

        private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
            is FragmentActivity -> this
            is ContextWrapper -> baseContext.findFragmentActivity()
            else -> null
        }
    }
}
