package com.example.multiplayer

import com.example.game.GridPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

data class MqttBroker(val label: String, val wsUrl: String)

data class PublicRoomListing(
    val code: String,
    val mapIndex: Int,
    val hostColorIndex: Int,
    val lastSeenMs: Long
)

sealed interface MultiplayerEvent {
    data class JoinRequested(val senderId: String, val guestColorIndex: Int) : MultiplayerEvent
    data class MatchStarted(
        val senderId: String,
        val hostColorIndex: Int,
        val guestColorIndex: Int,
        val mapIndex: Int,
        val customBlocks: Set<GridPos>,
        val startingTurn: Int
    ) : MultiplayerEvent
    data class MoveReceived(
        val senderId: String,
        val r1: Int,
        val c1: Int,
        val r2: Int,
        val c2: Int,
        val player: Int,
        val seq: Int
    ) : MultiplayerEvent
    data class RematchRequested(
        val senderId: String,
        val mapIndex: Int,
        val customBlocks: Set<GridPos>,
        val startingTurn: Int
    ) : MultiplayerEvent
    data class PeerLeft(val senderId: String) : MultiplayerEvent
    data class Error(val message: String) : MultiplayerEvent
}

/**
 * Serverless online multiplayer powered by open-source OASIS MQTT v3.1.1 brokers over WebSockets.
 * Zero dedicated backend server, zero accounts, zero API keys.
 */
class MqttMultiplayerManager {

    private val brokers = listOf(
        MqttBroker("broker.emqx.io", "wss://broker.emqx.io:8084/mqtt"),
        MqttBroker("test.mosquitto.org", "wss://test.mosquitto.org:8081/mqtt"),
        MqttBroker("broker.hivemq.com", "wss://broker.hivemq.com:8884/mqtt")
    )

    private val lobbyTopic = "kore-v1/lobby/open"
    private fun roomTopic(code: String) = "kore-v1/room/${code.uppercase()}"

    val clientId: String = "kv1-${UUID.randomUUID().toString().take(8)}"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val packetIdGen = AtomicInteger(1)

    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var brokerIndex: Int = 0
    @Volatile
    private var isConnected: Boolean = false
    @Volatile
    private var activeRoomCode: String? = null
    @Volatile
    private var rxBuffer: ByteArray = ByteArray(0)
    @Volatile
    private var intentionalClose: Boolean = false

    private var pingJob: Job? = null
    private var beaconJob: Job? = null

    private val _events = MutableSharedFlow<MultiplayerEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<MultiplayerEvent> = _events.asSharedFlow()

    private val _connectedBrokerLabel = MutableStateFlow<String?>(null)
    val connectedBrokerLabel: StateFlow<String?> = _connectedBrokerLabel.asStateFlow()

    private val _isRelayReady = MutableStateFlow(false)
    val isRelayReady: StateFlow<Boolean> = _isRelayReady.asStateFlow()

    private val _openRooms = MutableStateFlow<List<PublicRoomListing>>(emptyList())
    val openRooms: StateFlow<List<PublicRoomListing>> = _openRooms.asStateFlow()

    fun ensureConnected(onReady: (() -> Unit)? = null) {
        if (isConnected && webSocket != null) {
            onReady?.invoke()
            return
        }
        connectToBroker(brokerIndex, onReady)
    }

    private fun connectToBroker(index: Int, onReady: (() -> Unit)?) {
        intentionalClose = false
        val safeIdx = index % brokers.size
        brokerIndex = safeIdx
        val broker = brokers[safeIdx]

        webSocket?.close(1000, "switch")
        webSocket = null
        isConnected = false
        _isRelayReady.value = false
        _connectedBrokerLabel.value = null
        rxBuffer = ByteArray(0)

        val req = Request.Builder()
            .url(broker.wsUrl)
            .header("Sec-WebSocket-Protocol", "mqtt")
            .build()

        webSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                ws.send(MqttCodec.encodeConnect(clientId).toByteString())
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                handleIncomingBytes(ws, bytes.toByteArray(), broker, onReady)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (intentionalClose || ws !== webSocket) return
                isConnected = false
                _isRelayReady.value = false
                _connectedBrokerLabel.value = null
                pingJob?.cancel()

                // Failover to next free open-source MQTT broker
                if (index + 1 < brokers.size * 2) {
                    scope.launch {
                        delay(700L)
                        if (!intentionalClose) {
                            connectToBroker(index + 1, onReady)
                        }
                    }
                } else {
                    _events.tryEmit(
                        MultiplayerEvent.Error(t.message ?: "Could not reach open MQTT relays")
                    )
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (ws !== webSocket) return
                isConnected = false
                _isRelayReady.value = false
                pingJob?.cancel()
            }
        })
    }

    private fun handleIncomingBytes(
        ws: WebSocket,
        chunk: ByteArray,
        broker: MqttBroker,
        onReady: (() -> Unit)?
    ) {
        val combined = rxBuffer + chunk
        val (packets, leftover) = MqttCodec.decodeStream(combined)
        rxBuffer = leftover

        for (pkt in packets) {
            when (pkt) {
                is MqttIncomingPacket.ConnAck -> {
                    if (pkt.returnCode == 0) {
                        isConnected = true
                        _isRelayReady.value = true
                        _connectedBrokerLabel.value = broker.label
                        ws.send(MqttCodec.encodeSubscribe(packetIdGen.getAndIncrement(), lobbyTopic).toByteString())
                        activeRoomCode?.let { code ->
                            ws.send(
                                MqttCodec.encodeSubscribe(
                                    packetIdGen.getAndIncrement(),
                                    roomTopic(code)
                                ).toByteString()
                            )
                        }
                        startKeepAlive()
                        onReady?.invoke()
                    } else {
                        _events.tryEmit(MultiplayerEvent.Error("Relay rejected connection (${pkt.returnCode})"))
                    }
                }

                is MqttIncomingPacket.Publish -> {
                    handlePublish(pkt.topic, pkt.payload)
                }

                is MqttIncomingPacket.SubAck, MqttIncomingPacket.PingResp -> Unit
            }
        }
    }

    private fun handlePublish(topic: String, payload: String) {
        try {
            val json = JSONObject(payload)
            if (topic == lobbyTopic) {
                handleLobbyMessage(json)
                return
            }

            val senderId = json.optString("id")
            if (senderId.isBlank() || senderId == clientId) return

            when (json.optString("t")) {
                "JOIN" -> {
                    _events.tryEmit(
                        MultiplayerEvent.JoinRequested(
                            senderId = senderId,
                            guestColorIndex = json.optInt("color", 5)
                        )
                    )
                }

                "START" -> {
                    _events.tryEmit(
                        MultiplayerEvent.MatchStarted(
                            senderId = senderId,
                            hostColorIndex = json.optInt("hostColor", 0),
                            guestColorIndex = json.optInt("guestColor", 5),
                            mapIndex = json.optInt("map", 0),
                            customBlocks = parseBlocks(json.optJSONArray("blocks")),
                            startingTurn = json.optInt("first", 1)
                        )
                    )
                }

                "MOVE" -> {
                    _events.tryEmit(
                        MultiplayerEvent.MoveReceived(
                            senderId = senderId,
                            r1 = json.optInt("r1"),
                            c1 = json.optInt("c1"),
                            r2 = json.optInt("r2"),
                            c2 = json.optInt("c2"),
                            player = json.optInt("p"),
                            seq = json.optInt("seq", -1)
                        )
                    )
                }

                "REMATCH" -> {
                    _events.tryEmit(
                        MultiplayerEvent.RematchRequested(
                            senderId = senderId,
                            mapIndex = json.optInt("map", 0),
                            customBlocks = parseBlocks(json.optJSONArray("blocks")),
                            startingTurn = json.optInt("first", 1)
                        )
                    )
                }

                "LEAVE" -> {
                    _events.tryEmit(MultiplayerEvent.PeerLeft(senderId))
                }
            }
        } catch (_: Throwable) {
            // Ignore malformed messages from shared public topics
        }
    }

    private fun handleLobbyMessage(json: JSONObject) {
        val code = json.optString("code").uppercase()
        if (code.length != 6) return
        val sender = json.optString("id")
        if (sender == clientId) return
        val open = json.optBoolean("open", true)
        val now = System.currentTimeMillis()

        val current = _openRooms.value.filter { now - it.lastSeenMs < 25_000L && it.code != code }
        _openRooms.value = if (open) {
            (listOf(
                PublicRoomListing(
                    code = code,
                    mapIndex = json.optInt("map", 0),
                    hostColorIndex = json.optInt("color", 0),
                    lastSeenMs = now
                )
            ) + current).take(8)
        } else {
            current
        }
    }

    fun refreshLobby() {
        val now = System.currentTimeMillis()
        _openRooms.value = _openRooms.value.filter { now - it.lastSeenMs < 25_000L }
        ensureConnected()
    }

    fun hostRoom(code: String, mapIndex: Int, hostColorIndex: Int) {
        val clean = code.uppercase()
        activeRoomCode = clean
        ensureConnected {
            subscribeRoom(clean)
            startLobbyBeacon(clean, mapIndex, hostColorIndex)
        }
    }

    fun stopLobbyBeacon(code: String?) {
        beaconJob?.cancel()
        beaconJob = null
        if (code != null && isConnected) {
            val closeJson = JSONObject()
                .put("id", clientId)
                .put("code", code.uppercase())
                .put("open", false)
            publish(lobbyTopic, closeJson.toString())
        }
    }

    fun joinRoom(code: String, guestColorIndex: Int) {
        val clean = code.uppercase()
        activeRoomCode = clean
        ensureConnected {
            subscribeRoom(clean)
            scope.launch {
                delay(250L)
                val joinMsg = JSONObject()
                    .put("t", "JOIN")
                    .put("id", clientId)
                    .put("color", guestColorIndex)
                publish(roomTopic(clean), joinMsg.toString())
            }
        }
    }

    fun sendStart(
        code: String,
        hostColorIndex: Int,
        guestColorIndex: Int,
        mapIndex: Int,
        customBlocks: Set<GridPos>,
        startingTurn: Int
    ) {
        stopLobbyBeacon(code)
        val msg = JSONObject()
            .put("t", "START")
            .put("id", clientId)
            .put("hostColor", hostColorIndex)
            .put("guestColor", guestColorIndex)
            .put("map", mapIndex)
            .put("blocks", encodeBlocks(customBlocks))
            .put("first", startingTurn)
        publish(roomTopic(code), msg.toString())
    }

    fun sendMove(code: String, r1: Int, c1: Int, r2: Int, c2: Int, player: Int, seq: Int) {
        val msg = JSONObject()
            .put("t", "MOVE")
            .put("id", clientId)
            .put("r1", r1)
            .put("c1", c1)
            .put("r2", r2)
            .put("c2", c2)
            .put("p", player)
            .put("seq", seq)
        publish(roomTopic(code), msg.toString())
    }

    fun sendRematch(code: String, mapIndex: Int, customBlocks: Set<GridPos>, startingTurn: Int) {
        val msg = JSONObject()
            .put("t", "REMATCH")
            .put("id", clientId)
            .put("map", mapIndex)
            .put("blocks", encodeBlocks(customBlocks))
            .put("first", startingTurn)
        publish(roomTopic(code), msg.toString())
    }

    fun leaveRoom() {
        val code = activeRoomCode
        stopLobbyBeacon(code)
        if (code != null && isConnected) {
            val msg = JSONObject()
                .put("t", "LEAVE")
                .put("id", clientId)
            publish(roomTopic(code), msg.toString())
            webSocket?.send(
                MqttCodec.encodeUnsubscribe(packetIdGen.getAndIncrement(), roomTopic(code)).toByteString()
            )
        }
        activeRoomCode = null
    }

    fun disconnectAll() {
        intentionalClose = true
        stopLobbyBeacon(activeRoomCode)
        pingJob?.cancel()
        webSocket?.let { ws ->
            if (isConnected) {
                ws.send(MqttCodec.encodeDisconnect().toByteString())
            }
            ws.close(1000, "closed")
        }
        webSocket = null
        isConnected = false
        _isRelayReady.value = false
        _connectedBrokerLabel.value = null
        activeRoomCode = null
    }

    fun release() {
        disconnectAll()
        scope.cancel()
        httpClient.dispatcher.executorService.shutdown()
    }

    private fun subscribeRoom(code: String) {
        webSocket?.send(
            MqttCodec.encodeSubscribe(packetIdGen.getAndIncrement(), roomTopic(code)).toByteString()
        )
    }

    private fun publish(topic: String, payload: String) {
        val ws = webSocket ?: return
        if (!isConnected) return
        ws.send(MqttCodec.encodePublish(topic, payload).toByteString())
    }

    private fun startKeepAlive() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive && isConnected) {
                delay(22_000L)
                webSocket?.send(MqttCodec.encodePingReq().toByteString())
            }
        }
    }

    private fun startLobbyBeacon(code: String, mapIndex: Int, hostColorIndex: Int) {
        beaconJob?.cancel()
        beaconJob = scope.launch {
            while (isActive && activeRoomCode == code) {
                val beacon = JSONObject()
                    .put("id", clientId)
                    .put("code", code)
                    .put("map", mapIndex)
                    .put("color", hostColorIndex)
                    .put("open", true)
                publish(lobbyTopic, beacon.toString())
                delay(3_500L)
            }
        }
    }

    private fun encodeBlocks(blocks: Set<GridPos>): JSONArray {
        val arr = JSONArray()
        for (b in blocks) {
            arr.put(JSONArray().put(b.r).put(b.c))
        }
        return arr
    }

    private fun parseBlocks(arr: JSONArray?): Set<GridPos> {
        if (arr == null) return emptySet()
        val set = mutableSetOf<GridPos>()
        for (i in 0 until arr.length()) {
            val pair = arr.optJSONArray(i) ?: continue
            if (pair.length() >= 2) {
                set.add(GridPos(pair.optInt(0), pair.optInt(1)))
            }
        }
        return set
    }

    companion object {
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateRoomCode(): String = buildString(6) {
            repeat(6) {
                append(CODE_CHARS[Random.nextInt(CODE_CHARS.length)])
            }
        }
    }
}
