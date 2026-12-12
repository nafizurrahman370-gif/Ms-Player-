package com.example.monetization

import android.app.Activity
import android.content.Context
import android.preference.PreferenceManager
import androidx.compose.runtime.Immutable
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class ConsentStatusUi(val label: String) {
    UNKNOWN("Checking Consent..."),
    NOT_REQUIRED("Consent Not Required"),
    REQUIRED("Consent Required"),
    OBTAINED("Consent Saved"),
    UNAVAILABLE("Offline / Local Default")
}

@Immutable
data class ConsentUiState(
    val canRequestAds: Boolean = false,
    val privacyOptionsRequired: Boolean = false,
    val consentStatus: ConsentStatusUi = ConsentStatusUi.UNKNOWN,
    val personalizedAdsAllowed: Boolean = false,
    val isUpdating: Boolean = false,
    val lastError: String? = null
)

/**
 * Google User Messaging Platform (UMP) consent lifecycle manager.
 *
 * Responsibilities:
 * - Updates consent information on each app launch (without duplicate concurrent requests).
 * - Presents required UMP consent forms automatically when needed.
 * - Exposes `canRequestAds` so ad loaders never fire before consent permits.
 * - Exposes the required Privacy Options entry point for Settings -> Privacy.
 * - Evaluates whether personalized ads are permitted; falls back to Non-Personalized Ads (NPA)
 *   whenever consent does not allow personalization.
 */
class ConsentManager(private val appContext: Context) {

    private val _consentState = MutableStateFlow(ConsentUiState())
    val consentState: StateFlow<ConsentUiState> = _consentState.asStateFlow()

    private val isRequestInFlight = AtomicBoolean(false)

    val canRequestAds: Boolean
        get() = _consentState.value.canRequestAds

    val privacyOptionsRequired: Boolean
        get() = _consentState.value.privacyOptionsRequired

    fun gatherConsent(
        activity: Activity,
        onConsentResult: (canRequestAds: Boolean) -> Unit = {}
    ) {
        if (!AdMobConfig.canInitializeMobileAdsSdk(appContext)) {
            _consentState.value = ConsentUiState(
                canRequestAds = false,
                privacyOptionsRequired = false,
                consentStatus = ConsentStatusUi.UNAVAILABLE,
                personalizedAdsAllowed = false,
                isUpdating = false,
                lastError = null
            )
            onConsentResult(false)
            return
        }

        if (!isRequestInFlight.compareAndSet(false, true)) {
            onConsentResult(_consentState.value.canRequestAds)
            return
        }

        val consentInformation = runCatching {
            UserMessagingPlatform.getConsentInformation(appContext)
        }.getOrNull()

        if (consentInformation == null) {
            isRequestInFlight.set(false)
            _consentState.value = ConsentUiState(
                canRequestAds = false,
                privacyOptionsRequired = false,
                consentStatus = ConsentStatusUi.UNAVAILABLE,
                personalizedAdsAllowed = false,
                isUpdating = false,
                lastError = "UMP SDK unavailable on this device"
            )
            onConsentResult(false)
            return
        }

        _consentState.value = _consentState.value.copy(isUpdating = true, lastError = null)

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (activity.isFinishing || activity.isDestroyed) {
                    isRequestInFlight.set(false)
                    publishSnapshot(consentInformation, error = null)
                    onConsentResult(_consentState.value.canRequestAds)
                    return@requestConsentInfoUpdate
                }
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    isRequestInFlight.set(false)
                    publishSnapshot(consentInformation, error = formError?.message)
                    onConsentResult(_consentState.value.canRequestAds)
                }
            },
            { requestError ->
                isRequestInFlight.set(false)
                // Preserve any previously cached UMP consent state when offline
                publishSnapshot(consentInformation, error = requestError.message)
                onConsentResult(_consentState.value.canRequestAds)
            }
        )
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onCompleted: (message: String) -> Unit
    ) {
        if (!AdMobConfig.canInitializeMobileAdsSdk(appContext)) {
            onCompleted(
                if (AdMobConfig.TEST_MODE) {
                    "Privacy Options form is available on physical Android devices with Google Play Services."
                } else {
                    "Ads are paused until production AdMob IDs are configured."
                }
            )
            return
        }

        val consentInformation = runCatching {
            UserMessagingPlatform.getConsentInformation(appContext)
        }.getOrNull()

        if (consentInformation == null) {
            onCompleted("Privacy consent service is unavailable on this device.")
            return
        }

        if (consentInformation.privacyOptionsRequirementStatus !=
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        ) {
            // Re-sync UMP status and inform the user honestly if no regional UMP form applies
            gatherConsent(activity) {
                val requiredAfterRefresh = _consentState.value.privacyOptionsRequired
                if (requiredAfterRefresh) {
                    showPrivacyOptionsForm(activity, onCompleted)
                } else {
                    onCompleted("Privacy preferences verified. No regional consent form is currently required in your region.")
                }
            }
            return
        }

        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            publishSnapshot(consentInformation, error = formError?.message)
            if (formError != null) {
                onCompleted("Could not open Privacy Options: ${formError.message}")
            } else {
                onCompleted("Privacy preferences updated.")
            }
        }
    }

    private fun publishSnapshot(consentInformation: ConsentInformation, error: String?) {
        val mappedStatus = when (consentInformation.consentStatus) {
            ConsentInformation.ConsentStatus.NOT_REQUIRED -> ConsentStatusUi.NOT_REQUIRED
            ConsentInformation.ConsentStatus.REQUIRED -> ConsentStatusUi.REQUIRED
            ConsentInformation.ConsentStatus.OBTAINED -> ConsentStatusUi.OBTAINED
            else -> if (error != null) ConsentStatusUi.UNAVAILABLE else ConsentStatusUi.UNKNOWN
        }
        val privacyRequired = consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        val canRequest = consentInformation.canRequestAds()
        val personalizedAllowed = resolvePersonalizationAllowed(mappedStatus, canRequest)

        _consentState.value = ConsentUiState(
            canRequestAds = canRequest,
            privacyOptionsRequired = privacyRequired,
            consentStatus = mappedStatus,
            personalizedAdsAllowed = personalizedAllowed,
            isUpdating = false,
            lastError = error
        )
    }

    /**
     * Checks IAB TCF v2 purpose consent strings written by Google UMP.
     * Defaults strictly to Non-Personalized Ads (NPA) when consent does not explicitly allow
     * Purposes 1, 3, and 4 (device storage, personalized ad profile, and personalized ad selection).
     */
    @Suppress("DEPRECATION")
    private fun resolvePersonalizationAllowed(
        status: ConsentStatusUi,
        canRequestAds: Boolean
    ): Boolean {
        if (!canRequestAds) return false
        if (status == ConsentStatusUi.NOT_REQUIRED) return true
        if (status != ConsentStatusUi.OBTAINED) return false

        return runCatching {
            val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
            val purposeConsents = prefs.getString("IABTCF_PurposeConsents", null)
            if (purposeConsents.isNullOrEmpty()) {
                // Non-TCF region with obtained consent (e.g., US state opt-out)
                val gdprApplies = prefs.getInt("IABTCF_gdprApplies", 0)
                gdprApplies == 0
            } else {
                // TCF v2: 1-based Purposes 1, 3, 4 correspond to indices 0, 2, 3
                purposeConsents.length >= 4 &&
                    purposeConsents[0] == '1' &&
                    purposeConsents[2] == '1' &&
                    purposeConsents[3] == '1'
            }
        }.getOrDefault(false)
    }
}
