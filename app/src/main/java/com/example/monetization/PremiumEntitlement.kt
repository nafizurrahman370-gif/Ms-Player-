package com.example.monetization

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Capabilities granted when a cryptographically or store-verified Premium entitlement is active.
 */
enum class PremiumFeature(val label: String) {
    AD_FREE_BROWSING("Ad-Free Browsing"),
    AD_FREE_PLAYBACK("Ad-Free Playback"),
    PRIORITY_SUPPORT("Priority Support")
}

/**
 * Represents the authoritative source of a Premium entitlement.
 * Local client booleans are intentionally unsupported to prevent insecure client-side unlocks.
 */
sealed interface PremiumVerificationSource {
    data object None : PremiumVerificationSource

    data class VerifiedStoreReceipt(
        val storeName: String,
        val verifiedAtEpochMs: Long
    ) : PremiumVerificationSource
}

@Immutable
data class PremiumEntitlementState(
    val isPremiumActive: Boolean = false,
    val activeFeatures: Set<PremiumFeature> = emptySet(),
    val verificationSource: PremiumVerificationSource = PremiumVerificationSource.None,
    val statusLabel: String = "Standard (Free)"
) {
    val isAdFree: Boolean
        get() = isPremiumActive &&
            PremiumFeature.AD_FREE_BROWSING in activeFeatures &&
            PremiumFeature.AD_FREE_PLAYBACK in activeFeatures
}

/**
 * Store-agnostic Premium Entitlement interface.
 *
 * Implementations must validate entitlements via the target store's official billing SDK
 * (e.g., Google Play Billing Library + server receipt verification) or verified account backend.
 * Do NOT back this interface with an unverified local boolean preference.
 */
interface PremiumEntitlementProvider {
    val entitlementState: StateFlow<PremiumEntitlementState>

    suspend fun refreshEntitlements()

    fun hasFeature(feature: PremiumFeature): Boolean =
        entitlementState.value.isPremiumActive && feature in entitlementState.value.activeFeatures
}

/**
 * Safe default entitlement provider for store distributions without an active billing backend.
 * Always reports Standard (Free) with zero fake purchases or insecure local unlock toggles.
 */
class StandardFreeEntitlementProvider : PremiumEntitlementProvider {
    private val _entitlementState = MutableStateFlow(PremiumEntitlementState())
    override val entitlementState: StateFlow<PremiumEntitlementState> = _entitlementState.asStateFlow()

    override suspend fun refreshEntitlements() {
        // No store billing SDK attached in this build; keep verified Standard (Free) state.
    }
}
