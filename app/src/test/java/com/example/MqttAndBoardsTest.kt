package com.example

import com.example.game.ALL_MAPS
import com.example.game.ATAXX_ARCADE_MAPS
import com.example.game.GRID_SIZE
import com.example.game.SECTOR_MAPS
import com.example.game.isCornerCell
import com.example.multiplayer.MqttCodec
import com.example.multiplayer.MqttIncomingPacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MqttAndBoardsTest {

    @Test
    fun allBoardsHaveValidBoundsAndOpenCorners() {
        assertEquals(20, SECTOR_MAPS.size)
        assertEquals(19, ATAXX_ARCADE_MAPS.size)
        assertEquals(39, ALL_MAPS.size)

        for (map in ALL_MAPS) {
            for (b in map.blocks) {
                assertTrue("${map.name} row out of bounds: $b", b.r in 0 until GRID_SIZE)
                assertTrue("${map.name} col out of bounds: $b", b.c in 0 until GRID_SIZE)
                assertFalse("${map.name} blocks a starting corner: $b", isCornerCell(b.r, b.c))
            }
        }
    }

    @Test
    fun mqttConnectAndSubscribeHaveCorrectFixedHeaders() {
        val connect = MqttCodec.encodeConnect("kv1-test1234", 45)
        assertEquals(0x10, connect[0].toInt() and 0xFF)
        assertTrue(connect.size > 14)

        val sub = MqttCodec.encodeSubscribe(7, "kore-v1/room/ABC123")
        assertEquals(0x82, sub[0].toInt() and 0xFF)
    }

    @Test
    fun mqttPublishRoundTripAndPartialChunkReassembly() {
        val largePayload = "{\"t\":\"MOVE\",\"pad\":\"" + "X".repeat(220) + "\"}"
        val encoded = MqttCodec.encodePublish("kore-v1/room/Z9K4TM", largePayload)

        // Split packet across two chunks to test streaming reassembly
        val split = encoded.size / 2
        val (firstPackets, leftover) = MqttCodec.decodeStream(encoded.copyOfRange(0, split))
        assertTrue(firstPackets.isEmpty())

        val (secondPackets, finalLeftover) = MqttCodec.decodeStream(leftover + encoded.copyOfRange(split, encoded.size))
        assertEquals(1, secondPackets.size)
        assertEquals(0, finalLeftover.size)

        val pub = secondPackets[0] as MqttIncomingPacket.Publish
        assertEquals("kore-v1/room/Z9K4TM", pub.topic)
        assertEquals(largePayload, pub.payload)
    }

    @Test
    fun mqttConnAckSubAckAndPingRespDecodeCorrectly() {
        val stream = byteArrayOf(
            0x20, 0x02, 0x00, 0x00, // CONNACK accepted
            0x90.toByte(), 0x03, 0x00, 0x05, 0x00, // SUBACK id 5
            0xD0.toByte(), 0x00 // PINGRESP
        )
        val (packets, leftover) = MqttCodec.decodeStream(stream)
        assertEquals(0, leftover.size)
        assertEquals(3, packets.size)
        assertEquals(MqttIncomingPacket.ConnAck(0), packets[0])
        assertEquals(MqttIncomingPacket.SubAck(5), packets[1])
        assertEquals(MqttIncomingPacket.PingResp, packets[2])
    }
}
