package com.example.game.session

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.game.diepio.GameMode
import com.example.game.diepio.TankClass
import com.example.game.diepio.TeamColor
import com.example.game.multiplayer.RoomPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Mirrors Unity's Application.internetReachability using native Android networking APIs.
 */
enum class NetworkReachability(val label: String, val syncIntervalSec: Float) {
    NONE("OFFLINE", 1.0f),
    LOW_NETWORK("LOW NET", 0.40f),
    CELLULAR("MOBILE", 0.22f),
    WIFI("WIFI", 0.12f),
    OTHER("ONLINE", 0.15f);

    val isOnline: Boolean get() = this != NONE
    val isLowNetwork: Boolean get() = this == LOW_NETWORK
}

/**
 * Distinct AI Bot difficulty archetypes instantiated in Offline Sandbox mode.
 */
enum class BotArchetype(
    val label: String,
    val aggroRange: Float,
    val aimWobbleAmp: Float,
    val leadFactor: Float,
    val strafeMag: Float,
    val chaseFactor: Float,
    val fireDutyCycle: Float,
    val starterXpOptions: IntArray
) {
    EASY(
        label = "Easy",
        aggroRange = 360f,
        aimWobbleAmp = 0.28f,
        leadFactor = 0.0f,
        strafeMag = 0.28f,
        chaseFactor = 0.40f,
        fireDutyCycle = 0.56f,
        starterXpOptions = intArrayOf(0, 20, 60, 120)
    ),
    NORMAL(
        label = "Normal",
        aggroRange = 490f,
        aimWobbleAmp = 0.14f,
        leadFactor = 0.18f,
        strafeMag = 0.52f,
        chaseFactor = 0.62f,
        fireDutyCycle = 0.82f,
        starterXpOptions = intArrayOf(40, 120, 280, 520)
    ),
    HARD(
        label = "Hard",
        aggroRange = 700f,
        aimWobbleAmp = 0.02f,
        leadFactor = 0.72f,
        strafeMag = 0.82f,
        chaseFactor = 0.88f,
        fireDutyCycle = 1.0f,
        starterXpOptions = intArrayOf(520, 1200, 2400, 4200)
    )
}

/**
 * Customizable AI bot behavior modes for Offline Sandbox.
 */
enum class BotBehavior(val label: String) {
    AGGRESSIVE("Aggressive"),
    PASSIVE("Passive"),
    RANDOM("Random")
}

/**
 * Local-only Offline Sandbox configuration persisted on-device.
 */
data class OfflineSandboxConfig(
    val botCount: Int = 8,
    val botDifficulty: BotArchetype = BotArchetype.NORMAL,
    val botBehavior: BotBehavior = BotBehavior.AGGRESSIVE,
    val unlimitedHealth: Boolean = true,
    val speedMultiplier: Float = 1.0f,
    val bulletPowerMultiplier: Float = 1.0f
) {
    fun clamped(): OfflineSandboxConfig = copy(
        botCount = botCount.coerceIn(1, 50),
        speedMultiplier = speedMultiplier.coerceIn(0.5f, 3.0f),
        bulletPowerMultiplier = bulletPowerMultiplier.coerceIn(0.5f, 5.0f)
    )
}

enum class SessionMode(val label: String) {
    OFFLINE_SANDBOX("OFFLINE SANDBOX"),
    ONLINE_MULTIPLAYER("ONLINE MULTIPLAYER")
}

/**
 * Preserved core simulation snapshot carried seamlessly across Online <-> Offline transitions.
 */
data class SessionSnapshot(
    val roomCode: String = "",
    val gameMode: GameMode = GameMode.TEAMS_4,
    val matchSeed: Int = 1024,
    val team: TeamColor? = null,
    val tankClass: TankClass = TankClass.TANK,
    val score: Int = 0,
    val level: Int = 1,
    val kills: Int = 0,
    val x: Float = 0f,
    val y: Float = 0f,
    val hp: Float = 100f,
    val capturedAtMs: Long = System.currentTimeMillis()
)

data class SessionHudStatus(
    val mode: SessionMode = SessionMode.OFFLINE_SANDBOX,
    val reachability: NetworkReachability = NetworkReachability.WIFI,
    val roomCode: String = "",
    val isOfflineFallback: Boolean = false,
    val isLowNetwork: Boolean = false,
    val lowDataModeEnabled: Boolean = false,
    val lastTransitionBanner: String = ""
)

/**
 * Shared contract between SessionStateMachine states and the core game simulation.
 * Prevents duplicating game loop or physics code across Online and Offline modes.
 */
interface SessionContext {
    fun captureSnapshot(): SessionSnapshot?
    fun enterOnlineSimulation(roomCode: String, snapshot: SessionSnapshot?)
    fun enterOfflineSandboxSimulation(
        snapshot: SessionSnapshot?,
        fallbackFromRoomCode: String
    )
    fun syncRemoteWorld(remotePlayers: List<RoomPlayer>, localUid: String)
    fun pushLocalStateToServer()
    fun showSessionBanner(message: String)
}

/**
 * State Pattern contract: each game mode is a distinct state sharing the same core simulation.
 */
interface GameSessionState {
    val mode: SessionMode
    val activeRoomCode: String
    val isOfflineFallback: Boolean

    fun onEnter(context: SessionContext, snapshot: SessionSnapshot?)
    fun onExit(context: SessionContext)
    fun routeInputTick(context: SessionContext, dt: Float)
    fun syncWorldState(context: SessionContext, remotePlayers: List<RoomPlayer>, localUid: String)
    fun onNetworkChanged(context: SessionContext, reachability: NetworkReachability): GameSessionState?
}

/**
 * Online Multiplayer State:
 * Initializes multiplayer sync, routes periodic local state/inputs to the room server,
 * and seamlessly transitions to OfflineSandboxState only when connectivity drops.
 */
class OnlineMultiplayerState(
    override val activeRoomCode: String,
    @Volatile private var syncIntervalSec: Float = 0.12f
) : GameSessionState {
    override val mode: SessionMode = SessionMode.ONLINE_MULTIPLAYER
    override val isOfflineFallback: Boolean = false
    private var syncAccumSec: Float = 0f

    fun updateSyncInterval(intervalSec: Float) {
        syncIntervalSec = intervalSec.coerceIn(0.10f, 0.80f)
    }

    override fun onEnter(context: SessionContext, snapshot: SessionSnapshot?) {
        syncAccumSec = 0f
        context.enterOnlineSimulation(activeRoomCode, snapshot)
        if (snapshot != null && snapshot.roomCode == activeRoomCode) {
            context.showSessionBanner("BACK ONLINE • SYNCED ROOM $activeRoomCode")
        }
    }

    override fun onExit(context: SessionContext) {
        syncAccumSec = 0f
    }

    override fun routeInputTick(context: SessionContext, dt: Float) {
        syncAccumSec += dt
        if (syncAccumSec >= syncIntervalSec) {
            syncAccumSec = 0f
            context.pushLocalStateToServer()
        }
    }

    override fun syncWorldState(
        context: SessionContext,
        remotePlayers: List<RoomPlayer>,
        localUid: String
    ) {
        context.syncRemoteWorld(remotePlayers, localUid)
    }

    override fun onNetworkChanged(
        context: SessionContext,
        reachability: NetworkReachability
    ): GameSessionState? {
        if (!reachability.isOnline) {
            return OfflineSandboxState(fallbackFromRoomCode = activeRoomCode)
        }
        syncIntervalSec = reachability.syncIntervalSec
        return null
    }
}

/**
 * Offline Sandbox State:
 * Uses the exact same large arena and core simulation as Online Multiplayer with customizable
 * local AI bots (1-50, Easy/Normal/Hard, Aggressive/Passive/Random) and player rules.
 * If entered due to disconnection, smoothly restores OnlineMultiplayerState when online again.
 */
class OfflineSandboxState(
    private val fallbackFromRoomCode: String = ""
) : GameSessionState {
    override val mode: SessionMode = SessionMode.OFFLINE_SANDBOX
    override val activeRoomCode: String = fallbackFromRoomCode
    override val isOfflineFallback: Boolean = fallbackFromRoomCode.isNotEmpty()

    override fun onEnter(context: SessionContext, snapshot: SessionSnapshot?) {
        context.enterOfflineSandboxSimulation(
            snapshot = snapshot,
            fallbackFromRoomCode = fallbackFromRoomCode
        )
        if (isOfflineFallback) {
            context.showSessionBanner("OFFLINE • FULL-SCALE SANDBOX ACTIVE")
        }
    }

    override fun onExit(context: SessionContext) = Unit

    override fun routeInputTick(context: SessionContext, dt: Float) {
        // Pure local simulation: inputs stay local without sending network traffic.
    }

    override fun syncWorldState(
        context: SessionContext,
        remotePlayers: List<RoomPlayer>,
        localUid: String
    ) {
        // Ignored while offline so stale remote packets cannot corrupt the local sandbox.
    }

    override fun onNetworkChanged(
        context: SessionContext,
        reachability: NetworkReachability
    ): GameSessionState? {
        if (reachability.isOnline && isOfflineFallback) {
            return OnlineMultiplayerState(
                activeRoomCode = fallbackFromRoomCode,
                syncIntervalSec = reachability.syncIntervalSec
            )
        }
        return null
    }
}

/**
 * Decoupled State Pattern controller coordinating Online Multiplayer <-> Offline Sandbox transitions.
 */
class SessionStateMachine(
    private val context: SessionContext
) {
    private var currentState: GameSessionState = OfflineSandboxState()
    private var lastSnapshot: SessionSnapshot? = null
    private var currentReachability: NetworkReachability = NetworkReachability.WIFI
    @Volatile private var lowDataModeEnabled: Boolean = false

    private val _status = MutableStateFlow(SessionHudStatus())
    val status: StateFlow<SessionHudStatus> = _status.asStateFlow()

    val currentMode: SessionMode get() = currentState.mode
    val isOfflineFallback: Boolean get() = currentState.isOfflineFallback
    val isOnline: Boolean get() = currentReachability.isOnline
    val isLowNetworkEffective: Boolean get() = lowDataModeEnabled || currentReachability.isLowNetwork

    fun effectiveSyncIntervalMs(): Long =
        (if (lowDataModeEnabled) NetworkReachability.LOW_NETWORK.syncIntervalSec else currentReachability.syncIntervalSec)
            .let { (it * 1000f).toLong().coerceIn(100L, 800L) }

    fun setLowDataMode(enabled: Boolean) {
        if (lowDataModeEnabled == enabled) return
        lowDataModeEnabled = enabled
        val interval = if (enabled) NetworkReachability.LOW_NETWORK.syncIntervalSec else currentReachability.syncIntervalSec
        (currentState as? OnlineMultiplayerState)?.updateSyncInterval(interval)
        publishStatus(
            if (enabled) "LOW-DATA MODE ON • REDUCED BANDWIDTH"
            else "LOW-DATA MODE OFF • ADAPTIVE SYNC"
        )
    }

    fun startOfflineSandbox(preserveSnapshot: Boolean = false) {
        val snap = if (preserveSnapshot) context.captureSnapshot() else null
        transitionTo(OfflineSandboxState(fallbackFromRoomCode = ""), snap, banner = "")
    }

    fun startOnlineMultiplayer(roomCode: String, preserveSnapshot: Boolean = false) {
        val snap = if (preserveSnapshot) context.captureSnapshot() else null
        if (!currentReachability.isOnline) {
            transitionTo(
                OfflineSandboxState(fallbackFromRoomCode = roomCode),
                snap,
                banner = "Disconnected — Offline Sandbox active until online."
            )
            return
        }
        val interval = if (lowDataModeEnabled) NetworkReachability.LOW_NETWORK.syncIntervalSec else currentReachability.syncIntervalSec
        transitionTo(OnlineMultiplayerState(activeRoomCode = roomCode, syncIntervalSec = interval), snap, banner = "")
    }

    fun handleNetworkChange(reachability: NetworkReachability) {
        if (currentReachability == reachability) return
        val prev = currentReachability
        currentReachability = reachability
        val next = currentState.onNetworkChanged(context, reachability)
        val interval = if (lowDataModeEnabled) NetworkReachability.LOW_NETWORK.syncIntervalSec else reachability.syncIntervalSec
        (currentState as? OnlineMultiplayerState)?.updateSyncInterval(interval)
        if (next != null) {
            val snap = context.captureSnapshot() ?: lastSnapshot
            val banner = if (next.mode == SessionMode.OFFLINE_SANDBOX) {
                "Disconnected — Offline Sandbox active (5000x5000)."
            } else {
                "Connection restored — rejoining room ${next.activeRoomCode}."
            }
            transitionTo(next, snap, banner)
        } else {
            val banner = when {
                reachability == NetworkReachability.LOW_NETWORK && prev != NetworkReachability.LOW_NETWORK ->
                    "LOW NETWORK • ADAPTIVE SYNC ACTIVE"
                prev == NetworkReachability.LOW_NETWORK && reachability.isOnline ->
                    "CONNECTION IMPROVED • NORMAL SYNC"
                else -> ""
            }
            publishStatus(banner)
        }
    }

    fun routeInputTick(dt: Float) {
        currentState.routeInputTick(context, dt)
    }

    fun syncWorldState(remotePlayers: List<RoomPlayer>, localUid: String) {
        currentState.syncWorldState(context, remotePlayers, localUid)
    }

    private fun transitionTo(next: GameSessionState, snapshot: SessionSnapshot?, banner: String) {
        if (snapshot != null) lastSnapshot = snapshot
        currentState.onExit(context)
        currentState = next
        currentState.onEnter(context, snapshot ?: lastSnapshot)
        publishStatus(banner)
    }

    private fun publishStatus(banner: String) {
        _status.value = SessionHudStatus(
            mode = currentState.mode,
            reachability = currentReachability,
            roomCode = currentState.activeRoomCode,
            isOfflineFallback = currentState.isOfflineFallback,
            isLowNetwork = isLowNetworkEffective,
            lowDataModeEnabled = lowDataModeEnabled,
            lastTransitionBanner = banner
        )
    }
}

/**
 * Continuous Android connectivity listener (equivalent to polling Application.internetReachability in Unity).
 */
class ConnectivityMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _reachability = MutableStateFlow(readCurrentReachability())
    val reachability: StateFlow<NetworkReachability> = _reachability.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _reachability.value = readCurrentReachability()
        }

        override fun onLost(network: Network) {
            _reachability.value = readCurrentReachability()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _reachability.value = classifyCapabilities(networkCapabilities)
        }
    }

    fun start() {
        val cm = connectivityManager ?: return
        if (registered) return
        _reachability.value = readCurrentReachability()
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            registered = true
        } catch (_: Exception) {
            registered = false
        }
    }

    fun stop() {
        val cm = connectivityManager ?: return
        if (!registered) return
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        } finally {
            registered = false
        }
    }

    private fun readCurrentReachability(): NetworkReachability {
        val cm = connectivityManager ?: return NetworkReachability.NONE
        val network = cm.activeNetwork ?: return NetworkReachability.NONE
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkReachability.NONE
        return classifyCapabilities(caps)
    }

    private fun classifyCapabilities(caps: NetworkCapabilities): NetworkReachability {
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return NetworkReachability.NONE
        }
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val downKbps = caps.linkDownstreamBandwidthKbps
        val upKbps = caps.linkUpstreamBandwidthKbps
        val isSlowLink = !validated ||
            (downKbps in 1..1_500) ||
            (upKbps in 1..512)
        if (isSlowLink) {
            return NetworkReachability.LOW_NETWORK
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkReachability.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkReachability.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkReachability.OTHER
            else -> NetworkReachability.OTHER
        }
    }
}
