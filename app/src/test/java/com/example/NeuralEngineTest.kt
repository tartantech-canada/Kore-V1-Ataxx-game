package com.example

import com.example.game.ALL_MAPS
import com.example.game.AiPersonality
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.NeuralEngine
import com.example.game.NeuralMatchSource
import com.example.game.NeuralSim
import com.example.game.NeuralSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class NeuralEngineTest {

    @Test
    fun personalityCatalogIncludesNeuralAsFifthPersonality() {
        assertEquals(5, AiPersonality.entries.size)
        assertEquals(AiPersonality.NEURAL, AiPersonality.entries.last())
        assertEquals("Neural", AiPersonality.NEURAL.label)
    }

    @Test
    fun forwardPassProducesBoundedFinitePrediction() {
        val engine = NeuralEngine(Random(42))
        val flat = NeuralSim.buildFlatBoard(ALL_MAPS.first())
        val feat = NeuralSim.extractFeatures(flat, CELL_KORE)
        assertEquals(NeuralSim.INPUT_SIZE, feat.size)

        val pred = engine.predict(feat)
        assertTrue("Prediction must be finite", pred.isFinite())
        assertTrue("Prediction must lie in [-1, 1]", pred in -1f..1f)
    }

    @Test
    fun backpropagationWithAdamStrictlyReducesMseLoss() {
        val engine = NeuralEngine(Random(7))
        val xPos = FloatArray(NeuralSim.INPUT_SIZE) { i -> if (i % 2 == 0) 0.8f else -0.4f }
        val xNeg = FloatArray(NeuralSim.INPUT_SIZE) { i -> if (i % 2 == 0) -0.8f else 0.4f }
        val dataset = listOf(xPos to 0.9f, xNeg to -0.9f)

        val initialLoss = engine.trainBatch(dataset, lr = 0.01f)
        var finalLoss = initialLoss
        repeat(45) {
            finalLoss = engine.trainBatch(dataset, lr = 0.01f)
        }
        assertTrue("Expected final loss ($finalLoss) < initial loss ($initialLoss)", finalLoss < initialLoss * 0.25f)
        assertTrue("Positive input should score > 0", engine.predict(xPos) > 0.5f)
        assertTrue("Negative input should score < 0", engine.predict(xNeg) < -0.5f)
    }

    @Test
    fun selfPlayAndBotTrainingAndHumanLearningUpdateStatsAndWeights() {
        val engine = NeuralEngine(Random(123))
        val flat = NeuralSim.buildFlatBoard(ALL_MAPS.first())
        val probeFeat = NeuralSim.extractFeatures(flat, CELL_KORE)
        val beforePred = engine.predict(probeFeat)

        val selfStats = engine.runSelfPlayTraining(games = 4)
        assertEquals(4, selfStats.selfPlayGames)
        assertEquals(4, selfStats.gamesTrained)
        assertTrue(selfStats.generation >= 1)
        assertTrue(selfStats.replaySize > 0)

        val botStats = engine.runBotTraining(games = 4)
        assertEquals(4, botStats.botGames)
        assertEquals(8, botStats.gamesTrained)

        val humanSnapshots = listOf(
            NeuralSnapshot(probeFeat, CELL_KORE, 0.2f),
            NeuralSnapshot(NeuralSim.extractFeatures(flat, CELL_HERO), CELL_HERO, -0.2f)
        )
        engine.learnFromMatch(humanSnapshots, winner = CELL_KORE, source = NeuralMatchSource.HUMAN)
        val finalStats = engine.stats()
        assertEquals(1, finalStats.humanGames)
        assertEquals(9, finalStats.gamesTrained)
        assertTrue(finalStats.lastLoss.isFinite())

        val afterPred = engine.predict(probeFeat)
        assertTrue("Weights must change after real training", afterPred != beforePred)
        assertTrue(afterPred.isFinite() && afterPred in -1f..1f)
    }

    @Test
    fun binaryPersistenceRoundTripsWeightsAndStats() {
        val engine = NeuralEngine(Random(99))
        engine.runSelfPlayTraining(games = 3)
        val flat = NeuralSim.buildFlatBoard(ALL_MAPS[1])
        val probe = NeuralSim.extractFeatures(flat, CELL_KORE)
        val expectedPred = engine.predict(probe)
        val expectedStats = engine.stats()

        val tmpFile = File.createTempFile("kore_neural_test_", ".bin")
        try {
            assertTrue("saveTo should succeed", engine.saveTo(tmpFile))
            val restored = NeuralEngine(Random(1))
            assertTrue("loadFrom should succeed", restored.loadFrom(tmpFile))
            assertEquals(expectedPred, restored.predict(probe), 1e-6f)
            assertEquals(expectedStats.gamesTrained, restored.stats().gamesTrained)
            assertEquals(expectedStats.selfPlayGames, restored.stats().selfPlayGames)
            assertEquals(expectedStats.generation, restored.stats().generation)
            assertEquals(expectedStats.totalUpdates, restored.stats().totalUpdates)
        } finally {
            tmpFile.delete()
        }
    }
}
