package com.example.game

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Snapshot of a board state taken immediately after a move, from the mover's perspective.
 */
data class NeuralSnapshot(
    val features: FloatArray,
    val player: Int,
    val materialDiffAfter: Float
)

enum class NeuralMatchSource {
    HUMAN,
    BOT,
    SELF_PLAY
}

data class NeuralStats(
    val gamesTrained: Int = 0,
    val humanGames: Int = 0,
    val botGames: Int = 0,
    val selfPlayGames: Int = 0,
    val generation: Int = 0,
    val totalUpdates: Int = 0,
    val lastLoss: Float = 0f,
    val recentWinRate: Float = 0f,
    val weightsCount: Int = NeuralEngine.TOTAL_PARAMS,
    val replaySize: Int = 0
)

/**
 * On-device Deep Reinforcement Learning value network (108 -> 64 -> 32 -> 1 tanh MLP).
 *
 * Implements:
 * - Forward inference & exact backpropagation
 * - Adam optimizer with gradient clipping & L2 weight decay
 * - Bounded experience replay ring buffer
 * - TD(lambda) discounted reward assignment from live human games, bot matches & self-play
 * - Compact versioned binary persistence
 */
class NeuralEngine(private val rng: Random = Random.Default) {

    companion object {
        const val INPUT_SIZE = NeuralSim.INPUT_SIZE // 108
        const val H1_SIZE = 64
        const val H2_SIZE = 32
        const val OUTPUT_SIZE = 1

        const val TOTAL_PARAMS =
            INPUT_SIZE * H1_SIZE + H1_SIZE +
                H1_SIZE * H2_SIZE + H2_SIZE +
                H2_SIZE * OUTPUT_SIZE + OUTPUT_SIZE // 9,089

        private const val MAGIC = 0x4B4E5631 // "KNV1"
        private const val FORMAT_VERSION = 1
        private const val MAX_REPLAY = 2048
        private const val MAX_TURNS_SIM = 120
        private const val DEFAULT_LR = 0.0025f
        private const val BETA1 = 0.9f
        private const val BETA2 = 0.999f
        private const val EPS = 1e-8f
        private const val WEIGHT_DECAY = 1e-4f
        private const val GRAD_CLIP = 2.0f
        private const val DISCOUNT_GAMMA = 0.96f
        private const val TD_LAMBDA = 0.72f
    }

    // Layer weights & biases
    private val w1 = FloatArray(INPUT_SIZE * H1_SIZE)
    private val b1 = FloatArray(H1_SIZE)
    private val w2 = FloatArray(H1_SIZE * H2_SIZE)
    private val b2 = FloatArray(H2_SIZE)
    private val w3 = FloatArray(H2_SIZE * OUTPUT_SIZE)
    private val b3 = FloatArray(OUTPUT_SIZE)

    // Adam first & second moment buffers
    private val mw1 = FloatArray(w1.size)
    private val vw1 = FloatArray(w1.size)
    private val mb1 = FloatArray(b1.size)
    private val vb1 = FloatArray(b1.size)
    private val mw2 = FloatArray(w2.size)
    private val vw2 = FloatArray(w2.size)
    private val mb2 = FloatArray(b2.size)
    private val vb2 = FloatArray(b2.size)
    private val mw3 = FloatArray(w3.size)
    private val vw3 = FloatArray(w3.size)
    private val mb3 = FloatArray(b3.size)
    private val vb3 = FloatArray(b3.size)
    private var adamStep: Int = 0

    // Experience replay ring buffer
    private val replayFeatures = arrayOfNulls<FloatArray>(MAX_REPLAY)
    private val replayTargets = FloatArray(MAX_REPLAY)
    private var replayHead = 0
    private var replayCount = 0

    // Training telemetry
    private var gamesTrained = 0
    private var humanGames = 0
    private var botGames = 0
    private var selfPlayGames = 0
    private var generation = 0
    private var totalUpdates = 0
    private var lastLoss = 0f
    private val recentResults = ArrayDeque<Float>(40)

    init {
        initXavier()
    }

    private fun initXavier() {
        fillXavier(w1, INPUT_SIZE, H1_SIZE)
        b1.fill(0f)
        fillXavier(w2, H1_SIZE, H2_SIZE)
        b2.fill(0f)
        fillXavier(w3, H2_SIZE, OUTPUT_SIZE)
        b3.fill(0f)
        clearMoments()
    }

    private fun fillXavier(arr: FloatArray, fanIn: Int, fanOut: Int) {
        val limit = sqrt(6.0 / (fanIn + fanOut)).toFloat()
        for (i in arr.indices) {
            arr[i] = (rng.nextFloat() * 2f - 1f) * limit
        }
    }

    private fun clearMoments() {
        mw1.fill(0f); vw1.fill(0f); mb1.fill(0f); vb1.fill(0f)
        mw2.fill(0f); vw2.fill(0f); mb2.fill(0f); vb2.fill(0f)
        mw3.fill(0f); vw3.fill(0f); mb3.fill(0f); vb3.fill(0f)
        adamStep = 0
    }

    @Synchronized
    fun reset() {
        initXavier()
        replayFeatures.fill(null)
        replayTargets.fill(0f)
        replayHead = 0
        replayCount = 0
        gamesTrained = 0
        humanGames = 0
        botGames = 0
        selfPlayGames = 0
        generation = 0
        totalUpdates = 0
        lastLoss = 0f
        recentResults.clear()
    }

    @Synchronized
    fun stats(): NeuralStats {
        val winRate = if (recentResults.isEmpty()) 0f else {
            recentResults.sum() / recentResults.size.toFloat()
        }
        return NeuralStats(
            gamesTrained = gamesTrained,
            humanGames = humanGames,
            botGames = botGames,
            selfPlayGames = selfPlayGames,
            generation = generation,
            totalUpdates = totalUpdates,
            lastLoss = lastLoss,
            recentWinRate = winRate,
            weightsCount = TOTAL_PARAMS,
            replaySize = replayCount
        )
    }

    /**
     * Forward pass returning expected value in [-1, +1] for the perspective encoded in [features].
     */
    @Synchronized
    fun predict(features: FloatArray): Float {
        val h1 = FloatArray(H1_SIZE)
        val h2 = FloatArray(H2_SIZE)
        return forwardInternal(features, h1, h2)
    }

    private fun forwardInternal(x: FloatArray, h1: FloatArray, h2: FloatArray): Float {
        for (j in 0 until H1_SIZE) {
            var sum = b1[j]
            val offset = j * INPUT_SIZE
            for (i in 0 until INPUT_SIZE) {
                sum += w1[offset + i] * x[i]
            }
            h1[j] = tanh(sum.toDouble()).toFloat()
        }
        for (j in 0 until H2_SIZE) {
            var sum = b2[j]
            val offset = j * H1_SIZE
            for (i in 0 until H1_SIZE) {
                sum += w2[offset + i] * h1[i]
            }
            h2[j] = tanh(sum.toDouble()).toFloat()
        }
        var out = b3[0]
        for (i in 0 until H2_SIZE) {
            out += w3[i] * h2[i]
        }
        return tanh(out.toDouble()).toFloat()
    }

    /**
     * Runs one exact mini-batch backpropagation step with Adam updates on [samples].
     * Returns mean squared error (MSE) loss before the weight update.
     */
    @Synchronized
    fun trainBatch(samples: List<Pair<FloatArray, Float>>, lr: Float = DEFAULT_LR): Float {
        if (samples.isEmpty()) return 0f

        val gw1 = FloatArray(w1.size)
        val gb1 = FloatArray(b1.size)
        val gw2 = FloatArray(w2.size)
        val gb2 = FloatArray(b2.size)
        val gw3 = FloatArray(w3.size)
        val gb3 = FloatArray(b3.size)

        val h1 = FloatArray(H1_SIZE)
        val h2 = FloatArray(H2_SIZE)
        val d2 = FloatArray(H2_SIZE)
        val d1 = FloatArray(H1_SIZE)

        var totalSqError = 0f
        for ((x, targetRaw) in samples) {
            val target = targetRaw.coerceIn(-1f, 1f)
            val pred = forwardInternal(x, h1, h2)
            val err = pred - target
            totalSqError += err * err

            // dL/dy * dy/dz3 where L = 0.5*(pred-target)^2, y = tanh(z3)
            val d3 = clipGrad(err * (1f - pred * pred))
            gb3[0] += d3
            for (i in 0 until H2_SIZE) {
                gw3[i] += d3 * h2[i]
                val back = d3 * w3[i]
                d2[i] = clipGrad(back * (1f - h2[i] * h2[i]))
            }
            for (j in 0 until H2_SIZE) {
                val dj = d2[j]
                gb2[j] += dj
                val off = j * H1_SIZE
                for (i in 0 until H1_SIZE) {
                    gw2[off + i] += dj * h1[i]
                }
            }
            for (i in 0 until H1_SIZE) {
                var sum = 0f
                for (j in 0 until H2_SIZE) {
                    sum += d2[j] * w2[j * H1_SIZE + i]
                }
                d1[i] = clipGrad(sum * (1f - h1[i] * h1[i]))
            }
            for (j in 0 until H1_SIZE) {
                val dj = d1[j]
                gb1[j] += dj
                val off = j * INPUT_SIZE
                for (i in 0 until INPUT_SIZE) {
                    gw1[off + i] += dj * x[i]
                }
            }
        }

        val invN = 1f / samples.size.toFloat()
        adamStep++
        val bc1 = (1.0 - BETA1.toDouble().pow(adamStep)).toFloat().coerceAtLeast(1e-6f)
        val bc2 = (1.0 - BETA2.toDouble().pow(adamStep)).toFloat().coerceAtLeast(1e-6f)

        applyAdam(w1, mw1, vw1, gw1, invN, lr, bc1, bc2, decay = true)
        applyAdam(b1, mb1, vb1, gb1, invN, lr, bc1, bc2, decay = false)
        applyAdam(w2, mw2, vw2, gw2, invN, lr, bc1, bc2, decay = true)
        applyAdam(b2, mb2, vb2, gb2, invN, lr, bc1, bc2, decay = false)
        applyAdam(w3, mw3, vw3, gw3, invN, lr, bc1, bc2, decay = true)
        applyAdam(b3, mb3, vb3, gb3, invN, lr, bc1, bc2, decay = false)

        val mse = totalSqError * invN
        lastLoss = mse
        totalUpdates++
        return mse
    }

    private fun applyAdam(
        params: FloatArray,
        m: FloatArray,
        v: FloatArray,
        grads: FloatArray,
        invN: Float,
        lr: Float,
        bc1: Float,
        bc2: Float,
        decay: Boolean
    ) {
        for (i in params.indices) {
            var g = clipGrad(grads[i] * invN)
            if (decay) g += WEIGHT_DECAY * params[i]
            val mi = BETA1 * m[i] + (1f - BETA1) * g
            val vi = BETA2 * v[i] + (1f - BETA2) * g * g
            m[i] = mi
            v[i] = vi
            val mHat = mi / bc1
            val vHat = vi / bc2
            val updated = params[i] - lr * mHat / (sqrt(vHat) + EPS)
            params[i] = if (updated.isFinite()) updated.coerceIn(-6f, 6f) else 0f
        }
    }

    private fun clipGrad(g: Float): Float {
        if (!g.isFinite()) return 0f
        return g.coerceIn(-GRAD_CLIP, GRAD_CLIP)
    }

    private fun pushReplay(features: FloatArray, target: Float) {
        replayFeatures[replayHead] = features
        replayTargets[replayHead] = target.coerceIn(-1f, 1f)
        replayHead = (replayHead + 1) % MAX_REPLAY
        if (replayCount < MAX_REPLAY) replayCount++
    }

    private fun sampleReplayBatch(batchSize: Int): List<Pair<FloatArray, Float>> {
        if (replayCount == 0) return emptyList()
        val n = batchSize.coerceAtMost(replayCount)
        val batch = ArrayList<Pair<FloatArray, Float>>(n)
        repeat(n) {
            val idx = rng.nextInt(replayCount)
            val f = replayFeatures[idx]
            if (f != null) {
                batch.add(f to replayTargets[idx])
            }
        }
        return batch
    }

    /**
     * Learns from a completed match using TD(lambda) target blending + experience replay.
     *
     * @param trackedPlayer Optional perspective whose win/loss should feed `recentWinRate`
     *                      (for example [CELL_KORE] when Neural plays P2 against a human or bot).
     */
    @Synchronized
    fun learnFromMatch(
        snapshots: List<NeuralSnapshot>,
        winner: Int,
        source: NeuralMatchSource,
        trackedPlayer: Int = CELL_KORE,
        epochs: Int = 2,
        batchSize: Int = 32
    ): Float {
        if (snapshots.isNotEmpty()) {
            val lastIdx = snapshots.lastIndex
            // Backward TD(lambda) discounted outcome assignment
            var nextBootstrapP1 = outcomeFor(winner, CELL_HERO)
            var nextBootstrapP2 = outcomeFor(winner, CELL_KORE)

            for (idx in lastIdx downTo 0) {
                val snap = snapshots[idx]
                val terminal = outcomeFor(winner, snap.player)
                val shaped = (terminal * 0.85f + snap.materialDiffAfter.coerceIn(-1f, 1f) * 0.15f)
                    .coerceIn(-1f, 1f)
                val pred = predict(snap.features)
                val nextVal = if (snap.player == CELL_HERO) nextBootstrapP1 else nextBootstrapP2
                val target = if (idx == lastIdx) {
                    shaped
                } else {
                    ((1f - TD_LAMBDA) * pred + TD_LAMBDA * (DISCOUNT_GAMMA * nextVal))
                        .coerceIn(-1f, 1f)
                }
                val anchored = (target * 0.65f + shaped * 0.35f).coerceIn(-1f, 1f)
                pushReplay(snap.features, anchored)

                if (snap.player == CELL_HERO) {
                    nextBootstrapP1 = anchored
                } else {
                    nextBootstrapP2 = anchored
                }
            }
        }

        gamesTrained++
        when (source) {
            NeuralMatchSource.HUMAN -> humanGames++
            NeuralMatchSource.BOT -> botGames++
            NeuralMatchSource.SELF_PLAY -> selfPlayGames++
        }

        // Update rolling win rate from tracked perspective
        val trackedOutcome = when (winner) {
            trackedPlayer -> 1f
            0 -> 0.5f
            else -> 0f
        }
        if (source != NeuralMatchSource.SELF_PLAY) {
            if (recentResults.size >= 40) recentResults.removeFirst()
            recentResults.addLast(trackedOutcome)
        }

        var loss = lastLoss
        val lr = when (source) {
            NeuralMatchSource.HUMAN -> 0.0032f // Higher weight on human gameplay insight
            NeuralMatchSource.BOT -> 0.0024f
            NeuralMatchSource.SELF_PLAY -> 0.0018f
        }
        repeat(epochs.coerceAtLeast(1)) {
            val batch = sampleReplayBatch(batchSize)
            if (batch.isNotEmpty()) {
                loss = trainBatch(batch, lr = lr)
            }
        }
        generation = (gamesTrained / 5).coerceAtLeast(if (gamesTrained > 0) 1 else 0)
        return loss
    }

    private fun outcomeFor(winner: Int, player: Int): Float = when {
        winner == 0 -> 0f
        winner == player -> 1f
        else -> -1f
    }

    /**
     * Evaluates every legal move through the neural network and selects a move according to
     * numbered difficulty level (0..7 representing levels 1..8).
     */
    @Synchronized
    fun chooseMove(
        board: List<List<Int>>,
        moves: List<GameMove>,
        player: Int,
        shields: Set<GridPos>,
        diffLevel: Int
    ): GameMove {
        val flat = NeuralSim.boardToFlat(board)
        val shieldArr = NeuralSim.shieldsToFlat(shields)
        return chooseMoveFlat(flat, moves, player, shieldArr, diffLevel)
    }

    fun chooseMoveFlat(
        flat: IntArray,
        moves: List<GameMove>,
        player: Int,
        shields: BooleanArray?,
        diffLevel: Int,
        explorationOverride: Float? = null
    ): GameMove {
        if (moves.size <= 1) return moves.first()
        val level = diffLevel.coerceIn(0, DIFF_NAMES.lastIndex)
        val epsilon = explorationOverride ?: ((DIFF_NAMES.lastIndex - level) * 0.08f)
        if (epsilon > 0f && rng.nextFloat() < epsilon) {
            return moves[rng.nextInt(moves.size)]
        }

        var bestMove = moves[0]
        var bestVal = Float.NEGATIVE_INFINITY
        for (move in moves) {
            val next = NeuralSim.applyMoveCopy(flat, move, player, shields)
            val feat = NeuralSim.extractFeatures(next, player, shields)
            val value = predict(feat) + rng.nextFloat() * 0.008f
            if (value > bestVal) {
                bestVal = value
                bestMove = move
            }
        }
        return bestMove
    }

    /**
     * Plays [games] full autonomous NEURAL vs NEURAL self-play games across unique boards
     * and updates weights via TD(lambda) + replay buffer after each game.
     */
    fun runSelfPlayTraining(
        games: Int = 20,
        onProgress: (completed: Int, total: Int, stats: NeuralStats) -> Unit = { _, _, _ -> }
    ): NeuralStats {
        val total = games.coerceAtLeast(1)
        for (g in 1..total) {
            val map = ALL_MAPS[rng.nextInt(ALL_MAPS.size)]
            val flat = NeuralSim.buildFlatBoard(map)
            val snapshots = ArrayList<NeuralSnapshot>(48)
            var turn = if (g % 2 == 0) CELL_KORE else CELL_HERO
            var turns = 0

            while (turns < MAX_TURNS_SIM) {
                val h = NeuralSim.countPiece(flat, CELL_HERO)
                val k = NeuralSim.countPiece(flat, CELL_KORE)
                if (h == 0 || k == 0 || NeuralSim.countLandable(flat) == 0) break

                val moves = NeuralSim.getAllMoves(flat, turn)
                if (moves.isEmpty()) {
                    val opp = if (turn == CELL_HERO) CELL_KORE else CELL_HERO
                    if (!NeuralSim.hasAnyMove(flat, opp)) break
                    turn = opp
                    continue
                }

                // Balanced epsilon exploration during self-play to discover diverse tactics
                val move = chooseMoveFlat(flat, moves, turn, null, diffLevel = 5, explorationOverride = 0.22f)
                NeuralSim.applyMoveInPlace(flat, move, turn, null)
                val feat = NeuralSim.extractFeatures(flat, turn, null)
                val matAfter = computeMatDiff(flat, turn)
                snapshots.add(NeuralSnapshot(feat, turn, matAfter))

                turn = if (turn == CELL_HERO) CELL_KORE else CELL_HERO
                turns++
            }

            val finalH = NeuralSim.countPiece(flat, CELL_HERO)
            val finalK = NeuralSim.countPiece(flat, CELL_KORE)
            val winner = when {
                finalH > finalK -> CELL_HERO
                finalK > finalH -> CELL_KORE
                else -> 0
            }
            learnFromMatch(
                snapshots = snapshots,
                winner = winner,
                source = NeuralMatchSource.SELF_PLAY,
                trackedPlayer = CELL_KORE,
                epochs = 2
            )
            onProgress(g, total, stats())
        }
        return stats()
    }

    /**
     * Trains Neural against rotating built-in personalities (Mimic, Hunter, Warden, Trickster),
     * alternating first/second seat across unique boards.
     */
    fun runBotTraining(
        games: Int = 20,
        onProgress: (completed: Int, total: Int, stats: NeuralStats) -> Unit = { _, _, _ -> }
    ): NeuralStats {
        val opponents = listOf(
            AiPersonality.MIMIC,
            AiPersonality.HUNTER,
            AiPersonality.WARDEN,
            AiPersonality.TRICKSTER
        )
        val total = games.coerceAtLeast(1)
        for (g in 1..total) {
            val map = ALL_MAPS[rng.nextInt(ALL_MAPS.size)]
            val botPersona = opponents[(g - 1) % opponents.size]
            val neuralSeat = if (g % 2 == 0) CELL_KORE else CELL_HERO
            val flat = NeuralSim.buildFlatBoard(map)
            val snapshots = ArrayList<NeuralSnapshot>(48)
            var turn = CELL_HERO
            var turns = 0

            while (turns < MAX_TURNS_SIM) {
                val h = NeuralSim.countPiece(flat, CELL_HERO)
                val k = NeuralSim.countPiece(flat, CELL_KORE)
                if (h == 0 || k == 0 || NeuralSim.countLandable(flat) == 0) break

                val moves = NeuralSim.getAllMoves(flat, turn)
                if (moves.isEmpty()) {
                    val opp = if (turn == CELL_HERO) CELL_KORE else CELL_HERO
                    if (!NeuralSim.hasAnyMove(flat, opp)) break
                    turn = opp
                    continue
                }

                val move = if (turn == neuralSeat) {
                    chooseMoveFlat(flat, moves, turn, null, diffLevel = 6, explorationOverride = 0.14f)
                } else {
                    NeuralSim.choosePersonalityBotMove(flat, moves, turn, botPersona, rng)
                }
                NeuralSim.applyMoveInPlace(flat, move, turn, null)
                val feat = NeuralSim.extractFeatures(flat, turn, null)
                val matAfter = computeMatDiff(flat, turn)
                snapshots.add(NeuralSnapshot(feat, turn, matAfter))

                turn = if (turn == CELL_HERO) CELL_KORE else CELL_HERO
                turns++
            }

            val finalH = NeuralSim.countPiece(flat, CELL_HERO)
            val finalK = NeuralSim.countPiece(flat, CELL_KORE)
            val winner = when {
                finalH > finalK -> CELL_HERO
                finalK > finalH -> CELL_KORE
                else -> 0
            }
            learnFromMatch(
                snapshots = snapshots,
                winner = winner,
                source = NeuralMatchSource.BOT,
                trackedPlayer = neuralSeat,
                epochs = 2
            )
            onProgress(g, total, stats())
        }
        return stats()
    }

    private fun computeMatDiff(flat: IntArray, player: Int): Float {
        val opp = if (player == CELL_HERO) CELL_KORE else CELL_HERO
        val p = NeuralSim.countPiece(flat, player)
        val o = NeuralSim.countPiece(flat, opp)
        return (p - o) / 49f
    }

    @Synchronized
    fun saveTo(file: File): Boolean {
        return try {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            DataOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(FORMAT_VERSION)
                out.writeInt(INPUT_SIZE)
                out.writeInt(H1_SIZE)
                out.writeInt(H2_SIZE)
                out.writeInt(OUTPUT_SIZE)

                out.writeInt(adamStep)
                out.writeInt(gamesTrained)
                out.writeInt(humanGames)
                out.writeInt(botGames)
                out.writeInt(selfPlayGames)
                out.writeInt(generation)
                out.writeInt(totalUpdates)
                out.writeFloat(lastLoss)

                out.writeInt(recentResults.size)
                for (r in recentResults) out.writeFloat(r)

                writeArray(out, w1)
                writeArray(out, b1)
                writeArray(out, w2)
                writeArray(out, b2)
                writeArray(out, w3)
                writeArray(out, b3)

                writeArray(out, mw1); writeArray(out, vw1)
                writeArray(out, mb1); writeArray(out, vb1)
                writeArray(out, mw2); writeArray(out, vw2)
                writeArray(out, mb2); writeArray(out, vb2)
                writeArray(out, mw3); writeArray(out, vw3)
                writeArray(out, mb3); writeArray(out, vb3)
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun loadFrom(file: File): Boolean {
        if (!file.exists() || file.length() < 64L || file.length() > 2_000_000L) return false
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { inp ->
                if (inp.readInt() != MAGIC) return false
                if (inp.readInt() != FORMAT_VERSION) return false
                if (inp.readInt() != INPUT_SIZE || inp.readInt() != H1_SIZE ||
                    inp.readInt() != H2_SIZE || inp.readInt() != OUTPUT_SIZE
                ) return false

                val loadedAdam = inp.readInt().coerceAtLeast(0)
                val loadedGames = inp.readInt().coerceAtLeast(0)
                val loadedHuman = inp.readInt().coerceAtLeast(0)
                val loadedBot = inp.readInt().coerceAtLeast(0)
                val loadedSelf = inp.readInt().coerceAtLeast(0)
                val loadedGen = inp.readInt().coerceAtLeast(0)
                val loadedUpdates = inp.readInt().coerceAtLeast(0)
                val loadedLoss = inp.readFloat().let { if (it.isFinite() && it >= 0f) it else 0f }

                val resCount = inp.readInt().coerceIn(0, 40)
                val loadedResults = ArrayList<Float>(resCount)
                repeat(resCount) {
                    val v = inp.readFloat()
                    loadedResults.add(if (v.isFinite()) v.coerceIn(0f, 1f) else 0.5f)
                }

                val nw1 = readArray(inp, w1.size) ?: return false
                val nb1 = readArray(inp, b1.size) ?: return false
                val nw2 = readArray(inp, w2.size) ?: return false
                val nb2 = readArray(inp, b2.size) ?: return false
                val nw3 = readArray(inp, w3.size) ?: return false
                val nb3 = readArray(inp, b3.size) ?: return false

                val nmw1 = readArray(inp, w1.size) ?: return false
                val nvw1 = readArray(inp, w1.size) ?: return false
                val nmb1 = readArray(inp, b1.size) ?: return false
                val nvb1 = readArray(inp, b1.size) ?: return false
                val nmw2 = readArray(inp, w2.size) ?: return false
                val nvw2 = readArray(inp, w2.size) ?: return false
                val nmb2 = readArray(inp, b2.size) ?: return false
                val nvb2 = readArray(inp, b2.size) ?: return false
                val nmw3 = readArray(inp, w3.size) ?: return false
                val nvw3 = readArray(inp, w3.size) ?: return false
                val nmb3 = readArray(inp, b3.size) ?: return false
                val nvb3 = readArray(inp, b3.size) ?: return false

                nw1.copyInto(w1); nb1.copyInto(b1)
                nw2.copyInto(w2); nb2.copyInto(b2)
                nw3.copyInto(w3); nb3.copyInto(b3)
                nmw1.copyInto(mw1); nvw1.copyInto(vw1)
                nmb1.copyInto(mb1); nvb1.copyInto(vb1)
                nmw2.copyInto(mw2); nvw2.copyInto(vw2)
                nmb2.copyInto(mb2); nvb2.copyInto(vb2)
                nmw3.copyInto(mw3); nvw3.copyInto(vw3)
                nmb3.copyInto(mb3); nvb3.copyInto(vb3)

                adamStep = loadedAdam
                gamesTrained = loadedGames
                humanGames = loadedHuman
                botGames = loadedBot
                selfPlayGames = loadedSelf
                generation = loadedGen
                totalUpdates = loadedUpdates
                lastLoss = loadedLoss
                recentResults.clear()
                recentResults.addAll(loadedResults)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun writeArray(out: DataOutputStream, arr: FloatArray) {
        for (v in arr) out.writeFloat(if (v.isFinite()) v else 0f)
    }

    private fun readArray(inp: DataInputStream, expected: Int): FloatArray? {
        val arr = FloatArray(expected)
        for (i in 0 until expected) {
            val v = inp.readFloat()
            if (!v.isFinite() || abs(v) > 1e6f) return null
            arr[i] = v
        }
        return arr
    }
}
