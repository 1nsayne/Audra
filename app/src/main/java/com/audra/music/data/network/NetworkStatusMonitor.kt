package com.audra.music.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class NetworkConnectionState {
    CONNECTED,
    SLOW,
    OFFLINE
}

data class NetworkStatus(
    val state: NetworkConnectionState = NetworkConnectionState.CONNECTED,
    val showBanner: Boolean = false,
    val isOnWifi: Boolean = true,
    val isOnCellular: Boolean = false
) {
    val isOffline: Boolean
        get() = state == NetworkConnectionState.OFFLINE
}

/**
 * Monitors real-time Android network connectivity and stream/buffering latency to surface
 * clean "No connection", "Slow connection", and "Connected" banners without false flickers.
 */
class NetworkStatusMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var hasSystemNetwork: Boolean = true
    private var isValidated: Boolean = true
    private var isOnWifi: Boolean = true
    private var isOnCellular: Boolean = false
    private var downstreamKbps: Int = Int.MAX_VALUE
    private var unvalidatedTimedOut: Boolean = false
    private var isLatencySlow: Boolean = false
    private var wasDegraded: Boolean = false
    private var dismissedForState: NetworkConnectionState? = null
    private var currentState: NetworkConnectionState = NetworkConnectionState.CONNECTED

    private var offlineDebounceJob: Job? = null
    private var unvalidatedSlowJob: Job? = null
    private var connectedAutoHideJob: Job? = null
    private var latencySlowAutoClearJob: Job? = null

    private val _status = MutableStateFlow(NetworkStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch {
                offlineDebounceJob?.cancel()
                refreshFromActiveNetwork()
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            scope.launch {
                val active = connectivityManager.activeNetwork
                if (active != null && active != network) return@launch
                offlineDebounceJob?.cancel()
                applyCapabilities(networkCapabilities)
            }
        }

        override fun onLost(network: Network) {
            scope.launch {
                offlineDebounceJob?.cancel()
                // Brief debounce prevents false "No connection" flashes during Wi-Fi <-> Cellular handoffs
                offlineDebounceJob = scope.launch {
                    delay(650L)
                    refreshFromActiveNetwork()
                }
            }
        }

        override fun onUnavailable() {
            scope.launch {
                offlineDebounceJob?.cancel()
                hasSystemNetwork = false
                isValidated = false
                unvalidatedTimedOut = false
                downstreamKbps = 0
                evaluateState()
            }
        }
    }

    init {
        refreshFromActiveNetwork(isInitialCheck = true)
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }
    }

    /** Called when stream resolution or ExoPlayer buffering stalls abnormally while online. */
    fun reportSlowNetwork() {
        scope.launch {
            if (!hasSystemNetwork) return@launch
            isLatencySlow = true
            latencySlowAutoClearJob?.cancel()
            latencySlowAutoClearJob = scope.launch {
                delay(15_000L)
                isLatencySlow = false
                evaluateState()
            }
            evaluateState()
        }
    }

    /** Called when playback starts cleanly or a fast network response completes. */
    fun reportHealthyNetwork() {
        scope.launch {
            if (!isLatencySlow) return@launch
            latencySlowAutoClearJob?.cancel()
            isLatencySlow = false
            evaluateState()
        }
    }

    /** Allows the user to manually dismiss the persistent Offline/Slow pill until state changes. */
    fun dismissBanner() {
        scope.launch {
            dismissedForState = currentState
            _status.value = _status.value.copy(showBanner = false)
        }
    }

    fun release() {
        runCatching {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        }
        scope.cancel()
    }

    private fun refreshFromActiveNetwork(isInitialCheck: Boolean = false) {
        val active = runCatching { connectivityManager.activeNetwork }.getOrNull()
        val caps = active?.let { runCatching { connectivityManager.getNetworkCapabilities(it) }.getOrNull() }
        if (caps == null) {
            hasSystemNetwork = false
            isValidated = false
            isOnWifi = false
            isOnCellular = false
            unvalidatedTimedOut = false
            downstreamKbps = 0
            unvalidatedSlowJob?.cancel()
            evaluateState(isInitialCheck)
        } else {
            applyCapabilities(caps, isInitialCheck)
        }
    }

    private fun applyCapabilities(caps: NetworkCapabilities, isInitialCheck: Boolean = false) {
        hasSystemNetwork = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        isOnWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        isOnCellular = !isOnWifi && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        downstreamKbps = caps.linkDownstreamBandwidthKbps

        if (hasSystemNetwork && !isValidated) {
            if (unvalidatedSlowJob?.isActive != true && !unvalidatedTimedOut) {
                unvalidatedSlowJob = scope.launch {
                    delay(2_500L)
                    if (hasSystemNetwork && !isValidated) {
                        unvalidatedTimedOut = true
                        evaluateState()
                    }
                }
            }
        } else {
            unvalidatedSlowJob?.cancel()
            unvalidatedTimedOut = false
        }

        evaluateState(isInitialCheck)
    }

    private fun evaluateState(isInitialCheck: Boolean = false) {
        val isLowBandwidth = downstreamKbps in 1..650
        val isOsSlow = hasSystemNetwork && (isLowBandwidth || unvalidatedTimedOut)

        val target = when {
            !hasSystemNetwork -> NetworkConnectionState.OFFLINE
            isOsSlow || isLatencySlow -> NetworkConnectionState.SLOW
            else -> NetworkConnectionState.CONNECTED
        }

        val previous = currentState
        currentState = target

        when (target) {
            NetworkConnectionState.OFFLINE -> {
                connectedAutoHideJob?.cancel()
                latencySlowAutoClearJob?.cancel()
                isLatencySlow = false
                wasDegraded = true
                if (previous != NetworkConnectionState.OFFLINE) {
                    dismissedForState = null
                }
                _status.value = NetworkStatus(
                    state = NetworkConnectionState.OFFLINE,
                    showBanner = dismissedForState != NetworkConnectionState.OFFLINE,
                    isOnWifi = false,
                    isOnCellular = false
                )
            }

            NetworkConnectionState.SLOW -> {
                connectedAutoHideJob?.cancel()
                wasDegraded = true
                if (previous != NetworkConnectionState.SLOW) {
                    dismissedForState = null
                }
                _status.value = NetworkStatus(
                    state = NetworkConnectionState.SLOW,
                    showBanner = dismissedForState != NetworkConnectionState.SLOW,
                    isOnWifi = isOnWifi,
                    isOnCellular = isOnCellular
                )
            }

            NetworkConnectionState.CONNECTED -> {
                if (!isInitialCheck && wasDegraded) {
                    wasDegraded = false
                    dismissedForState = null
                    _status.value = NetworkStatus(
                        state = NetworkConnectionState.CONNECTED,
                        showBanner = true,
                        isOnWifi = isOnWifi,
                        isOnCellular = isOnCellular
                    )
                    connectedAutoHideJob?.cancel()
                    connectedAutoHideJob = scope.launch {
                        delay(2_800L)
                        if (currentState == NetworkConnectionState.CONNECTED) {
                            _status.value = NetworkStatus(
                                state = NetworkConnectionState.CONNECTED,
                                showBanner = false,
                                isOnWifi = isOnWifi,
                                isOnCellular = isOnCellular
                            )
                        }
                    }
                } else {
                    _status.value = NetworkStatus(
                        state = NetworkConnectionState.CONNECTED,
                        showBanner = if (isInitialCheck) false else _status.value.showBanner,
                        isOnWifi = isOnWifi,
                        isOnCellular = isOnCellular
                    )
                }
            }
        }
    }
}
