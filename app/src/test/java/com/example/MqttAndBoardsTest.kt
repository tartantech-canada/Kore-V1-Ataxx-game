package com.example

import com.example.game.ALL_MAPS
import com.example.game.DIFF_NAMES
import com.example.game.GRID_SIZE
import com.example.game.PUZZLE_CHALLENGES
import com.example.game.isCornerCell
import com.example.game.layoutSignature
import com.example.game.parsePuzzleBoard
import com.example.multiplayer.MqttCodec
import com.example.multiplayer.MqttIncomingPacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MqttAndBoardsTest {

    @Test
    fun difficultyLevelsAreNumberedOneThroughEight() {
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8"), DIFF_NAMES)
    }

    @Test
    fun allBoardsAreUniqueWithValidBoundsAndOpenCorners() {
        val signatures = mutableSetOf<String>()
        for (map in ALL_MAPS) {
            val sig = map.layoutSignature()
            assertTrue("Duplicate board layout detected: ${map.name}", signatures.add(sig))
            for (b in map.blocks) {
                assertTrue("${map.name} block row out of bounds: $b", b.r in 0 until GRID_SIZE)
                assertTrue("${map.name} block col out of bounds: $b", b.c in 0 until GRID_SIZE)
                assertFalse("${map.name} blocks starting corner: $b", isCornerCell(b.r, b.c))
            }
            for (h in map.hazards) {
                assertTrue("${map.name} hazard row out of bounds: $h", h.r in 0 until GRID_SIZE)
                assertTrue("${map.name} hazard col out of bounds: $h", h.c in 0 until GRID_SIZE)
                assertFalse("${map.name} hazard on starting corner: $h", isCornerCell(h.r, h.c))
            }
        }
        assertTrue("Expected at least 35 unique boards", ALL_MAPS.size >= 35)
    }

    @Test
    fun allPuzzlesParseWithValidDimensionsAndHeroAndKorePieces() {
        assertEquals(7, PUZZLE_CHALLENGES.size)
        for (p in PUZZLE_CHALLENGES) {
            val board = parsePuzzleBoard(p)
            val expectedSize = if (p.isOthello) 8 else GRID_SIZE
            assertEquals(expectedSize, board.size)
            for (row in board) assertEquals(expectedSize, row.size)
            val heroCount = board.flatten().count { it == 1 }
            val koreCount = board.flatten().count { it == 2 }
            assertTrue("${p.id} must have Hero pieces", heroCount >= 1)
            assertTrue("${p.id} must have Kore pieces", koreCount >= 1)
        }
    }

    @Test
    fun mqttPublishRoundTripAndPartialChunkReassembly() {
        val largePayload = "{\"t\":\"MOVE\",\"pad\":\"" + "X".repeat(220) + "\"}"
        val encoded = MqttCodec.encodePublish("kore-v1/room/Z9K4TM", largePayload)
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
            0x20, 0x02, 0x00, 0x00,
            0x90.toByte(), 0x03, 0x00, 0x05, 0x00,
            0xD0.toByte(), 0x00
        )
        val (packets, leftover) = MqttCodec.decodeStream(stream)
        assertEquals(0, leftover.size)
        assertEquals(3, packets.size)
        assertEquals(MqttIncomingPacket.ConnAck(0), packets[0])
        assertEquals(MqttIncomingPacket.SubAck(5), packets[1])
        assertEquals(MqttIncomingPacket.PingResp, packets[2])
    }
}
