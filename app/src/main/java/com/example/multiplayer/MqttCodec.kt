package com.example.multiplayer

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

sealed interface MqttIncomingPacket {
    data class ConnAck(val returnCode: Int) : MqttIncomingPacket
    data class SubAck(val packetId: Int) : MqttIncomingPacket
    data class Publish(val topic: String, val payload: String, val retained: Boolean) : MqttIncomingPacket
    data object PingResp : MqttIncomingPacket
}

/**
 * Minimal, pure-Kotlin OASIS MQTT v3.1.1 binary frame encoder/decoder.
 * Free, open standard protocol — runs over any WebSocket MQTT broker with no proprietary SDKs.
 */
object MqttCodec {

    fun encodeConnect(clientId: String, keepAliveSeconds: Int = 45): ByteArray {
        val body = ByteArrayOutputStream()
        writeUtf8(body, "MQTT")
        body.write(0x04) // Protocol level: 3.1.1
        body.write(0x02) // Connect flags: Clean Session
        body.write((keepAliveSeconds ushr 8) and 0xFF)
        body.write(keepAliveSeconds and 0xFF)
        writeUtf8(body, clientId)
        return frame(0x10, body.toByteArray())
    }

    fun encodeSubscribe(packetId: Int, topicFilter: String): ByteArray {
        val body = ByteArrayOutputStream()
        body.write((packetId ushr 8) and 0xFF)
        body.write(packetId and 0xFF)
        writeUtf8(body, topicFilter)
        body.write(0x00) // QoS 0
        return frame(0x82, body.toByteArray())
    }

    fun encodeUnsubscribe(packetId: Int, topicFilter: String): ByteArray {
        val body = ByteArrayOutputStream()
        body.write((packetId ushr 8) and 0xFF)
        body.write(packetId and 0xFF)
        writeUtf8(body, topicFilter)
        return frame(0xA2, body.toByteArray())
    }

    fun encodePublish(topic: String, payload: String, retain: Boolean = false): ByteArray {
        val body = ByteArrayOutputStream()
        writeUtf8(body, topic)
        body.write(payload.toByteArray(StandardCharsets.UTF_8))
        val header = if (retain) 0x31 else 0x30 // QoS 0
        return frame(header, body.toByteArray())
    }

    fun encodePingReq(): ByteArray = byteArrayOf(0xC0.toByte(), 0x00)

    fun encodeDisconnect(): ByteArray = byteArrayOf(0xE0.toByte(), 0x00)

    fun decodeStream(buffer: ByteArray): Pair<List<MqttIncomingPacket>, ByteArray> {
        val packets = mutableListOf<MqttIncomingPacket>()
        var offset = 0

        while (offset < buffer.size) {
            if (offset + 1 >= buffer.size) break
            val header = buffer[offset].toInt() and 0xFF
            val packetType = header ushr 4

            // Decode variable-byte Remaining Length
            var multiplier = 1
            var remainingLength = 0
            var lengthBytes = 0
            var completeLength = false
            while (offset + 1 + lengthBytes < buffer.size && lengthBytes < 4) {
                val digit = buffer[offset + 1 + lengthBytes].toInt() and 0xFF
                remainingLength += (digit and 0x7F) * multiplier
                lengthBytes++
                if ((digit and 0x80) == 0) {
                    completeLength = true
                    break
                }
                multiplier *= 128
            }
            if (!completeLength) break

            val frameStart = offset + 1 + lengthBytes
            val frameEnd = frameStart + remainingLength
            if (frameEnd > buffer.size) break

            when (packetType) {
                2 -> { // CONNACK
                    if (remainingLength >= 2) {
                        val returnCode = buffer[frameStart + 1].toInt() and 0xFF
                        packets.add(MqttIncomingPacket.ConnAck(returnCode))
                    }
                }
                9 -> { // SUBACK
                    if (remainingLength >= 2) {
                        val id = ((buffer[frameStart].toInt() and 0xFF) shl 8) or
                            (buffer[frameStart + 1].toInt() and 0xFF)
                        packets.add(MqttIncomingPacket.SubAck(id))
                    }
                }
                3 -> { // PUBLISH
                    if (remainingLength >= 2) {
                        val topicLen = ((buffer[frameStart].toInt() and 0xFF) shl 8) or
                            (buffer[frameStart + 1].toInt() and 0xFF)
                        val topicStart = frameStart + 2
                        val topicEnd = topicStart + topicLen
                        if (topicEnd <= frameEnd) {
                            val topic = String(buffer, topicStart, topicLen, StandardCharsets.UTF_8)
                            val qos = (header ushr 1) and 0x03
                            val payloadStart = if (qos > 0) topicEnd + 2 else topicEnd
                            if (payloadStart <= frameEnd) {
                                val payload = String(
                                    buffer,
                                    payloadStart,
                                    frameEnd - payloadStart,
                                    StandardCharsets.UTF_8
                                )
                                val retained = (header and 0x01) != 0
                                packets.add(MqttIncomingPacket.Publish(topic, payload, retained))
                            }
                        }
                    }
                }
                13 -> { // PINGRESP
                    packets.add(MqttIncomingPacket.PingResp)
                }
            }

            offset = frameEnd
        }

        val leftover = if (offset < buffer.size) buffer.copyOfRange(offset, buffer.size) else ByteArray(0)
        return packets to leftover
    }

    private fun frame(fixedHeader: Int, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(body.size + 5)
        out.write(fixedHeader)
        var x = body.size
        do {
            var digit = x % 128
            x /= 128
            if (x > 0) digit = digit or 0x80
            out.write(digit)
        } while (x > 0)
        out.write(body)
        return out.toByteArray()
    }

    private fun writeUtf8(out: ByteArrayOutputStream, value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        out.write((bytes.size ushr 8) and 0xFF)
        out.write(bytes.size and 0xFF)
        out.write(bytes)
    }
}
