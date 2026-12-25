package dev.juniorz.buscore.core.designsystem

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Result of asking the user to prove it is them (fingerprint, face or the device PIN/pattern). */
enum class UnlockResult { SUCCESS, CANCELLED, UNAVAILABLE }

// Android 10 cannot combine a strong biometric with the device credential in one prompt.
private val AUTHENTICATORS =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) BIOMETRIC_STRONG or DEVICE_CREDENTIAL else BIOMETRIC_WEAK or DEVICE_CREDENTIAL

/** True when the phone has a fingerprint, face or at least a screen lock (PIN, pattern, password). */
fun canUnlockWithDevice(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

private tailrec fun Context.fragmentActivity(): FragmentActivity? =
    when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.fragmentActivity()
        else -> null
    }

/**
 * Returns a function that shows the system prompt (fingerprint or face, with the device PIN as
 * fallback) and reports the result. The prompt is the system's own UI; nothing biometric reaches
 * the app.
 */
@Composable
fun rememberDeviceUnlock(onResult: (UnlockResult) -> Unit): (title: String, subtitle: String) -> Unit {
    val context = LocalContext.current
    val latest = rememberUpdatedState(onResult)
    return remember(context) {
        { title, subtitle ->
            val activity = context.fragmentActivity()
            if (activity == null || !canUnlockWithDevice(context)) {
                latest.value(UnlockResult.UNAVAILABLE)
            } else {
                val prompt =
                    BiometricPrompt(
                        activity,
                        ContextCompat.getMainExecutor(context),
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                                latest.value(UnlockResult.SUCCESS)

                            override fun onAuthenticationError(
                                errorCode: Int,
                                errString: CharSequence,
                            ) = latest.value(UnlockResult.CANCELLED)
                            // A single failed finger is not final: the system prompt lets the user try again.
                        },
                    )
                prompt.authenticate(
                    BiometricPrompt.PromptInfo
                        .Builder()
                        .setTitle(title)
                        .setSubtitle(subtitle)
                        .setAllowedAuthenticators(AUTHENTICATORS)
                        .build(),
                )
            }
        }
    }
}
