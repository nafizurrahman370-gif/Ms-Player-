package com.example.monetization

import androidx.compose.runtime.Immutable
import com.google.android.gms.ads.initialization.AdapterStatus
import com.google.android.gms.ads.initialization.InitializationStatus

/**
 * Supported AdMob Mediation partner identifiers.
 * AdMob Direct works completely independently with zero third-party SDK dependencies.
 */
enum class MediationPartnerId(val displayName: String, val expectedAdapterClass: String) {
    ADMOB_DIRECT(
        displayName = "Google AdMob (Direct)",
        expectedAdapterClass = "com.google.android.gms.ads.MobileAds"
    ),
    APPLOVIN(
        displayName = "AppLovin Mediation",
        expectedAdapterClass = "com.google.ads.mediation.applovin.AppLovinMediationAdapter"
    ),
    UNITY_ADS(
        displayName = "Unity Ads Mediation",
        expectedAdapterClass = "com.google.ads.mediation.unity.UnityMediationAdapter"
    ),
    META_AUDIENCE_NETWORK(
        displayName = "Meta Audience Network",
        expectedAdapterClass = "com.google.ads.mediation.facebook.FacebookMediationAdapter"
    ),
    INMOBI(
        displayName = "InMobi Mediation",
        expectedAdapterClass = "com.google.ads.mediation.inmobi.InMobiMediationAdapter"
    ),
    LIFTOFF_VUNGLE(
        displayName = "Liftoff Monetize (Vungle)",
        expectedAdapterClass = "com.google.ads.mediation.vungle.VungleMediationAdapter"
    )
}

enum class MediationAdapterState(val label: String) {
    READY("Active"),
    AVAILABLE_NOT_INITIALIZED("Installed (Idle)"),
    NOT_CONFIGURED("Not Installed")
}

@Immutable
data class MediationPartnerSnapshot(
    val partnerId: MediationPartnerId,
    val state: MediationAdapterState,
    val description: String
)

/**
 * Modular contract for an AdMob Mediation partner adapter.
 */
interface MediationPartnerAdapter {
    val partnerId: MediationPartnerId

    fun isAdapterInstalled(): Boolean

    fun inspect(initializationStatus: InitializationStatus?): MediationPartnerSnapshot
}

/**
 * Built-in Google AdMob Direct adapter (always available, requires no third-party SDKs).
 */
class AdMobDirectMediationAdapter : MediationPartnerAdapter {
    override val partnerId: MediationPartnerId = MediationPartnerId.ADMOB_DIRECT

    override fun isAdapterInstalled(): Boolean = true

    override fun inspect(initializationStatus: InitializationStatus?): MediationPartnerSnapshot {
        val status = initializationStatus?.adapterStatusMap?.get(partnerId.expectedAdapterClass)
        val state = when (status?.initializationState) {
            AdapterStatus.State.READY -> MediationAdapterState.READY
            AdapterStatus.State.NOT_READY -> MediationAdapterState.AVAILABLE_NOT_INITIALIZED
            null -> MediationAdapterState.READY
        }
        return MediationPartnerSnapshot(
            partnerId = partnerId,
            state = state,
            description = status?.description?.takeIf { it.isNotBlank() }
                ?: "Primary network (operates independently)"
        )
    }
}

/**
 * Optional partner adapter detector. Detects official AdMob mediation adapters via class lookup
 * without bundling any third-party SDK dependencies in MS Player.
 */
class OptionalPartnerMediationAdapter(
    override val partnerId: MediationPartnerId
) : MediationPartnerAdapter {

    override fun isAdapterInstalled(): Boolean = runCatching {
        Class.forName(partnerId.expectedAdapterClass)
        true
    }.getOrDefault(false)

    override fun inspect(initializationStatus: InitializationStatus?): MediationPartnerSnapshot {
        if (!isAdapterInstalled()) {
            return MediationPartnerSnapshot(
                partnerId = partnerId,
                state = MediationAdapterState.NOT_CONFIGURED,
                description = "Optional partner adapter not added"
            )
        }
        val status = initializationStatus?.adapterStatusMap?.get(partnerId.expectedAdapterClass)
        val state = when (status?.initializationState) {
            AdapterStatus.State.READY -> MediationAdapterState.READY
            else -> MediationAdapterState.AVAILABLE_NOT_INITIALIZED
        }
        return MediationPartnerSnapshot(
            partnerId = partnerId,
            state = state,
            description = status?.description?.takeIf { it.isNotBlank() } ?: "Official adapter detected"
        )
    }
}

/**
 * Registry coordinating AdMob Direct plus any optional official mediation adapters.
 */
class AdMediationRegistry(
    private val adapters: List<MediationPartnerAdapter> = defaultAdapters()
) {
    @Volatile
    private var latestSnapshots: List<MediationPartnerSnapshot> = adapters.map { it.inspect(null) }

    fun onMobileAdsInitialized(initializationStatus: InitializationStatus) {
        latestSnapshots = adapters.map { it.inspect(initializationStatus) }
    }

    fun getSnapshots(): List<MediationPartnerSnapshot> = latestSnapshots

    fun activePartnersSummary(): String {
        val active = latestSnapshots.filter { it.state == MediationAdapterState.READY }
        return if (active.isEmpty()) {
            MediationPartnerId.ADMOB_DIRECT.displayName
        } else {
            active.joinToString(" • ") { it.partnerId.displayName }
        }
    }

    companion object {
        fun defaultAdapters(): List<MediationPartnerAdapter> = listOf(
            AdMobDirectMediationAdapter(),
            OptionalPartnerMediationAdapter(MediationPartnerId.APPLOVIN),
            OptionalPartnerMediationAdapter(MediationPartnerId.UNITY_ADS),
            OptionalPartnerMediationAdapter(MediationPartnerId.META_AUDIENCE_NETWORK),
            OptionalPartnerMediationAdapter(MediationPartnerId.INMOBI),
            OptionalPartnerMediationAdapter(MediationPartnerId.LIFTOFF_VUNGLE)
        )
    }
}
