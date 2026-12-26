package com.example.ui.store

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.store.OfflineGameSaveStore.optIntList
import com.example.ui.store.OfflineGameSaveStore.putIntList
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

// ---------------------------------------------------------------------------
// 1. FIELD SWEEP (Minesweeper 7x9)
// ---------------------------------------------------------------------------
private data class MineCell(
    val isMine: Boolean = false,
    val isRevealed: Boolean = false,
    val isFlagged: Boolean = false,
    val adjacent: Int = 0
)

private fun newMineBoard(rows: Int = 9, cols: Int = 7, mines: Int = 10): List<MineCell> {
    val total = rows * cols
    val mineIndices = (0 until total).shuffled().take(mines).toSet()
    val board = MutableList(total) { idx -> MineCell(isMine = idx in mineIndices) }
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val idx = r * cols + c
            if (board[idx].isMine) continue
            var count = 0
            for (dr in -1..1) {
                for (dc in -1..1) {
                    if (dr == 0 && dc == 0) continue
                    val nr = r + dr
                    val nc = c + dc
                    if (nr in 0 until rows && nc in 0 until cols && board[nr * cols + nc].isMine) {
                        count++
                    }
                }
            }
            board[idx] = board[idx].copy(adjacent = count)
        }
    }
    return board
}

private fun revealMineCell(board: List<MineCell>, index: Int, rows: Int = 9, cols: Int = 7): List<MineCell> {
    val next = board.toMutableList()
    val stack = ArrayDeque<Int>()
    stack.add(index)
    while (stack.isNotEmpty()) {
        val cur = stack.removeLast()
        val cell = next[cur]
        if (cell.isRevealed || cell.isFlagged) continue
        next[cur] = cell.copy(isRevealed = true)
        if (!cell.isMine && cell.adjacent == 0) {
            val r = cur / cols
            val c = cur % cols
            for (dr in -1..1) {
                for (dc in -1..1) {
                    val nr = r + dr
                    val nc = c + dc
                    if (nr in 0 until rows && nc in 0 until cols) {
                        val nIdx = nr * cols + nc
                        if (!next[nIdx].isRevealed && !next[nIdx].isMine) {
                            stack.add(nIdx)
                        }
                    }
                }
            }
        }
    }
    return next
}

private data class MinesweeperSaved(
    val board: List<MineCell>,
    val flagMode: Boolean,
    val status: String,
    val seconds: Int
)

private fun saveMinesweeperState(
    context: Context,
    board: List<MineCell>,
    flagMode: Boolean,
    status: String,
    seconds: Int
) {
    val resumable = status == "PLAY" && (board.any { it.isRevealed || it.isFlagged } || seconds > 0)
    val cells = JSONArray().apply {
        board.forEach { c ->
            put("${if (c.isMine) 1 else 0}:${if (c.isRevealed) 1 else 0}:${if (c.isFlagged) 1 else 0}:${c.adjacent}")
        }
    }
    val obj = JSONObject().apply {
        put("cells", cells)
        put("flagMode", flagMode)
        put("status", status)
        put("seconds", seconds)
    }
    OfflineGameSaveStore.save(context, OfflineGameId.MINESWEEPER, obj, resumable)
}

private fun loadMinesweeperState(context: Context, expectedSize: Int): MinesweeperSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.MINESWEEPER) ?: return null
    val arr = obj.optJSONArray("cells") ?: return null
    if (arr.length() != expectedSize) return null
    return runCatching {
        val board = List(expectedSize) { i ->
            val p = arr.optString(i, "").split(':')
            if (p.size != 4) return null
            MineCell(
                isMine = p[0] == "1",
                isRevealed = p[1] == "1",
                isFlagged = p[2] == "1",
                adjacent = p[3].toIntOrNull() ?: return null
            )
        }
        val status = obj.optString("status", "PLAY").takeIf { it in setOf("PLAY", "WIN", "LOSE") } ?: "PLAY"
        MinesweeperSaved(
            board = board,
            flagMode = obj.optBoolean("flagMode", false),
            status = status,
            seconds = obj.optInt("seconds", 0).coerceAtLeast(0)
        )
    }.getOrNull()
}

@Composable
fun MinesweeperGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val rows = 9
    val cols = 7
    val totalMines = when (topBar.level) {
        GameLevel.EASY -> 8
        GameLevel.MEDIUM -> 12
        GameLevel.HARD -> 16
    }
    val saved = remember { loadMinesweeperState(context, rows * cols) }
    var board by remember { mutableStateOf(saved?.board ?: newMineBoard(rows, cols, totalMines)) }
    var flagMode by remember { mutableStateOf(saved?.flagMode ?: false) }
    var status by remember { mutableStateOf(saved?.status ?: "PLAY") } // PLAY, WIN, LOSE
    var seconds by remember { mutableIntStateOf(saved?.seconds ?: 0) }

    fun restartBoard(mines: Int = totalMines) {
        board = newMineBoard(rows, cols, mines)
        status = "PLAY"
        seconds = 0
        flagMode = false
        topBar.clearOutcome()
    }

    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { lvl ->
            val m = when (lvl) {
                GameLevel.EASY -> 8
                GameLevel.MEDIUM -> 12
                GameLevel.HARD -> 16
            }
            restartBoard(m)
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveMinesweeperState(context, board, flagMode, status, seconds)
        }
    }

    LaunchedEffect(board, flagMode, status, seconds) {
        saveMinesweeperState(context, board, flagMode, status, seconds)
    }

    LaunchedEffect(flagMode, status, totalMines) {
        topBar.actions = listOf(
            GameTopAction(
                id = "mode",
                label = if (flagMode) "Mode: Flag" else "Mode: Reveal",
                icon = if (flagMode) Icons.Rounded.Flag else Icons.Rounded.Visibility,
                active = flagMode,
                enabled = status == "PLAY",
                onClick = { flagMode = !flagMode }
            ),
            GameTopAction(
                id = "restart",
                label = "New Board",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Start New Minesweeper Board?",
                confirmMessage = "Generate a new minefield? Current progress and timer will reset.",
                confirmActionLabel = "New Board",
                onClick = { restartBoard(totalMines) }
            )
        )
    }

    LaunchedEffect(status, board) {
        if (status == "PLAY" && board.any { it.isRevealed }) {
            while (status == "PLAY") {
                delay(1000)
                seconds++
            }
        }
    }

    val flagsUsed = board.count { it.isFlagged }
    val remainingMines = totalMines - flagsUsed

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "MINES",
            leftValue = "$remainingMines",
            centerLabel = "TIME",
            centerValue = "${seconds}s",
            rightLabel = "STATUS",
            rightValue = when (status) {
                "WIN" -> "CLEARED"
                "LOSE" -> "BOOM"
                else -> "ACTIVE"
            },
            accent = when (status) {
                "WIN" -> NomadTheme.colors.ok
                "LOSE" -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val cell = board[idx]
                        val bg = when {
                            cell.isRevealed && cell.isMine -> MaterialTheme.colorScheme.errorContainer
                            cell.isRevealed -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                            cell.isFlagged -> NomadTheme.colors.warnContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        val label = when {
                            cell.isRevealed && cell.isMine -> "*"
                            cell.isRevealed && cell.adjacent > 0 -> cell.adjacent.toString()
                            !cell.isRevealed && cell.isFlagged -> "F"
                            else -> ""
                        }
                        val labelColor = when {
                            cell.isRevealed && cell.isMine -> MaterialTheme.colorScheme.error
                            !cell.isRevealed && cell.isFlagged -> NomadTheme.colors.warn
                            cell.adjacent == 1 -> Color(0xFF42A5F5)
                            cell.adjacent == 2 -> Color(0xFF66BB6A)
                            cell.adjacent == 3 -> Color(0xFFEF5350)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(bg)
                                .clickable(enabled = status == "PLAY") {
                                    if (flagMode) {
                                        if (!cell.isRevealed) {
                                            board = board.toMutableList().also {
                                                it[idx] = cell.copy(isFlagged = !cell.isFlagged)
                                            }
                                        }
                                    } else if (!cell.isFlagged && !cell.isRevealed) {
                                        if (cell.isMine) {
                                            board = board.map { if (it.isMine) it.copy(isRevealed = true) else it }
                                            status = "LOSE"
                                            topBar.reportLose(
                                                subtitle = "You hit a buried hazard mine.",
                                                scoreSummary = "Time ${seconds}s",
                                                onRestart = { restartBoard(totalMines) }
                                            )
                                        } else {
                                            val updated = revealMineCell(board, idx, rows, cols)
                                            board = updated
                                            val safeLeft = updated.count { !it.isMine && !it.isRevealed }
                                            if (safeLeft == 0) {
                                                status = "WIN"
                                                val clearSec = seconds.coerceAtLeast(1)
                                                val isNew = OfflineGameSaveStore.recordWin(
                                                    context = context,
                                                    game = OfflineGameId.MINESWEEPER,
                                                    metricValue = clearSec.toLong(),
                                                    lowerIsBetter = true
                                                ) { w, bestSec ->
                                                    if (bestSec > 0L) "${w}W · ${bestSec}s" else "${w}W"
                                                }
                                                topBar.reportWin(
                                                    subtitle = "All safe sector tiles cleared!",
                                                    scoreSummary = "Time ${clearSec}s",
                                                    isNewRecord = isNew,
                                                    recordLabel = "${clearSec}s",
                                                    onRestart = { restartBoard(totalMines) }
                                                )
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = labelColor,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. BASECAMP 2048
// ---------------------------------------------------------------------------
private fun spawn2048Tile(grid: List<Int>): List<Int> {
    val empties = grid.mapIndexedNotNull { idx, v -> if (v == 0) idx else null }
    if (empties.isEmpty()) return grid
    val pick = empties.random()
    val value = if (Random.nextFloat() < 0.9f) 2 else 4
    return grid.toMutableList().also { it[pick] = value }
}

private fun mergeLineLeft(line: List<Int>): Pair<List<Int>, Int> {
    val compact = line.filter { it != 0 }.toMutableList()
    val out = mutableListOf<Int>()
    var gained = 0
    var i = 0
    while (i < compact.size) {
        if (i + 1 < compact.size && compact[i] == compact[i + 1]) {
            val merged = compact[i] * 2
            out.add(merged)
            gained += merged
            i += 2
        } else {
            out.add(compact[i])
            i += 1
        }
    }
    while (out.size < 4) out.add(0)
    return out to gained
}

private fun move2048(grid: List<Int>, dir: String): Pair<List<Int>, Int> {
    val next = MutableList(16) { 0 }
    var gained = 0
    when (dir) {
        "L" -> for (r in 0 until 4) {
            val row = (0 until 4).map { c -> grid[r * 4 + c] }
            val (merged, pts) = mergeLineLeft(row)
            gained += pts
            for (c in 0 until 4) next[r * 4 + c] = merged[c]
        }
        "R" -> for (r in 0 until 4) {
            val row = (3 downTo 0).map { c -> grid[r * 4 + c] }
            val (merged, pts) = mergeLineLeft(row)
            gained += pts
            for (c in 0 until 4) next[r * 4 + (3 - c)] = merged[c]
        }
        "U" -> for (c in 0 until 4) {
            val col = (0 until 4).map { r -> grid[r * 4 + c] }
            val (merged, pts) = mergeLineLeft(col)
            gained += pts
            for (r in 0 until 4) next[r * 4 + c] = merged[r]
        }
        "D" -> for (c in 0 until 4) {
            val col = (3 downTo 0).map { r -> grid[r * 4 + c] }
            val (merged, pts) = mergeLineLeft(col)
            gained += pts
            for (r in 0 until 4) next[(3 - r) * 4 + c] = merged[r]
        }
    }
    return next to gained
}

private fun canMove2048(grid: List<Int>): Boolean {
    if (grid.any { it == 0 }) return true
    for (r in 0 until 4) {
        for (c in 0 until 4) {
            val v = grid[r * 4 + c]
            if (c + 1 < 4 && grid[r * 4 + c + 1] == v) return true
            if (r + 1 < 4 && grid[(r + 1) * 4 + c] == v) return true
        }
    }
    return false
}

private data class Saved2048(val grid: List<Int>, val score: Int, val best: Int)

private fun save2048State(context: Context, grid: List<Int>, score: Int, best: Int, gameOver: Boolean) {
    val resumable = score > 0 && !gameOver
    val obj = JSONObject()
        .putIntList("grid", grid)
        .put("score", score)
        .put("best", best)
    OfflineGameSaveStore.save(context, OfflineGameId.GAME_2048, obj, resumable)
}

private fun load2048State(context: Context): Saved2048? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.GAME_2048) ?: return null
    val grid = obj.optIntList("grid", expectedSize = 16) ?: return null
    return Saved2048(
        grid = grid,
        score = obj.optInt("score", 0).coerceAtLeast(0),
        best = obj.optInt("best", 0).coerceAtLeast(0)
    )
}

@Composable
fun Game2048View(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { load2048State(context) }
    val targetTile = when (topBar.level) {
        GameLevel.EASY -> 512
        GameLevel.MEDIUM -> 1024
        GameLevel.HARD -> 2048
    }
    var grid by remember { mutableStateOf(saved?.grid ?: spawn2048Tile(spawn2048Tile(List(16) { 0 }))) }
    var history by remember { mutableStateOf(listOf<Pair<List<Int>, Int>>()) }
    var score by remember { mutableIntStateOf(saved?.score ?: 0) }
    var best by remember { mutableIntStateOf(saved?.best ?: 0) }
    var runStartBest by remember { mutableIntStateOf(saved?.best ?: 0) }
    var wonReported by remember { mutableStateOf(grid.any { it >= targetTile }) }
    var loseReported by remember { mutableStateOf(!canMove2048(grid)) }
    val gameOver = !canMove2048(grid)

    fun reset2048() {
        grid = spawn2048Tile(spawn2048Tile(List(16) { 0 }))
        history = emptyList()
        score = 0
        runStartBest = best
        wonReported = false
        loseReported = false
        topBar.clearOutcome()
    }

    LaunchedEffect(Unit) {
        if ((saved?.best ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.GAME_2048,
                saved!!.best.toLong()
            ) { "Best $it" }
        }
    }

    LaunchedEffect(grid, score, best, gameOver) {
        save2048State(context, grid, score, best, gameOver)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { reset2048() }
        onDispose {
            topBar.levelChangeHandler = null
            save2048State(context, grid, score, best, gameOver)
        }
    }

    LaunchedEffect(history.size) {
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty(),
                onClick = {
                    if (history.isNotEmpty()) {
                        val (prevGrid, prevScore) = history.last()
                        grid = prevGrid
                        score = prevScore
                        history = history.dropLast(1)
                        loseReported = false
                    }
                }
            ),
            GameTopAction(
                id = "restart",
                label = "Reset Board",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Reset 2048 Board?",
                confirmMessage = "Start a new board? Your current tiles and score will reset (Best stays saved).",
                confirmActionLabel = "Reset",
                onClick = ::reset2048
            )
        )
    }

    fun applyMove(dir: String) {
        val (moved, pts) = move2048(grid, dir)
        if (moved != grid) {
            history = (history + (grid to score)).takeLast(15)
            val nextGrid = spawn2048Tile(moved)
            grid = nextGrid
            score += pts
            if (score > best) best = score
            if (best > 0) {
                OfflineGameSaveStore.recordBestHigh(
                    context,
                    OfflineGameId.GAME_2048,
                    best.toLong()
                ) { "Best $it" }
            }
            val newRec = score > runStartBest && score > 0
            if (!wonReported && nextGrid.any { it >= targetTile }) {
                wonReported = true
                topBar.reportWin(
                    subtitle = "You merged the $targetTile tile!",
                    scoreSummary = "Score $score",
                    isNewRecord = newRec,
                    recordLabel = "Best $best",
                    onRestart = ::reset2048
                )
            } else if (!loseReported && !canMove2048(nextGrid)) {
                loseReported = true
                topBar.reportLose(
                    subtitle = "No more valid merges left.",
                    scoreSummary = "Score $score",
                    isNewRecord = newRec,
                    recordLabel = "Best $best",
                    onRestart = ::reset2048
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "SCORE",
            leftValue = "$score",
            centerLabel = "BEST",
            centerValue = "$best",
            rightLabel = "STATE",
            rightValue = if (gameOver) "GAME OVER" else if (grid.any { it >= 2048 }) "2048!" else "LIVE",
            accent = if (gameOver) MaterialTheme.colorScheme.error else NomadTheme.colors.ok
        )

        var dragX by remember { mutableStateOf(0f) }
        var dragY by remember { mutableStateOf(0f) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(10.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDrag = { _, amount -> dragX += amount.x; dragY += amount.y },
                        onDragEnd = {
                            if (abs(dragX) > abs(dragY) && abs(dragX) > 40f) {
                                applyMove(if (dragX > 0) "R" else "L")
                            } else if (abs(dragY) > 40f) {
                                applyMove(if (dragY > 0) "D" else "U")
                            }
                        }
                    )
                },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (r in 0 until 4) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (c in 0 until 4) {
                        val v = grid[r * 4 + c]
                        val bg = when (v) {
                            0 -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f)
                            2 -> Color(0xFF2E3B33)
                            4 -> Color(0xFF394D3E)
                            8 -> Color(0xFFB45309)
                            16 -> Color(0xFFC2410C)
                            32 -> Color(0xFFB91C1C)
                            64 -> Color(0xFF991B1B)
                            128 -> Color(0xFF1D4ED8)
                            256 -> Color(0xFF6D28D9)
                            512 -> Color(0xFF0F766E)
                            else -> Color(0xFFCA8A04)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (v != 0) {
                                Text(
                                    text = "$v",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (v >= 1024) 20.sp else 24.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        DirectionPad(onDir = ::applyMove)
    }
}

// ---------------------------------------------------------------------------
// 3. TRAIL SNAKE
// ---------------------------------------------------------------------------
private data class GridPoint(val x: Int, val y: Int)

private val DefaultSnakeBody = listOf(GridPoint(7, 7), GridPoint(6, 7), GridPoint(5, 7))

private data class SnakeSaved(
    val snake: List<GridPoint>,
    val dir: GridPoint,
    val food: GridPoint,
    val score: Int,
    val best: Int,
    val dead: Boolean
)

private fun saveSnakeState(
    context: Context,
    snake: List<GridPoint>,
    dir: GridPoint,
    food: GridPoint,
    score: Int,
    best: Int,
    dead: Boolean
) {
    val resumable = !dead && (score > 0 || snake != DefaultSnakeBody)
    val obj = JSONObject().apply {
        put("snake", snake.joinToString(",") { "${it.x}:${it.y}" })
        put("dir", "${dir.x}:${dir.y}")
        put("food", "${food.x}:${food.y}")
        put("score", score)
        put("best", best)
        put("dead", dead)
    }
    OfflineGameSaveStore.save(context, OfflineGameId.SNAKE, obj, resumable)
}

private fun parseGridPoint(raw: String, gridSize: Int, allowNegativeUnit: Boolean = false): GridPoint? {
    val parts = raw.split(':')
    if (parts.size != 2) return null
    val x = parts[0].toIntOrNull() ?: return null
    val y = parts[1].toIntOrNull() ?: return null
    if (!allowNegativeUnit && (x !in 0 until gridSize || y !in 0 until gridSize)) return null
    return GridPoint(x, y)
}

private fun loadSnakeState(context: Context, gridSize: Int): SnakeSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.SNAKE) ?: return null
    val snakeStr = obj.optString("snake", "").takeIf { it.isNotEmpty() } ?: return null
    val snake = snakeStr.split(',').mapNotNull { parseGridPoint(it, gridSize) }
    if (snake.size < 3) return null
    val dir = parseGridPoint(obj.optString("dir", ""), gridSize, allowNegativeUnit = true)
        ?.takeIf { abs(it.x) + abs(it.y) == 1 } ?: GridPoint(1, 0)
    val food = parseGridPoint(obj.optString("food", ""), gridSize) ?: GridPoint(10, 7)
    return SnakeSaved(
        snake = snake,
        dir = dir,
        food = food,
        score = obj.optInt("score", 0).coerceAtLeast(0),
        best = obj.optInt("best", 0).coerceAtLeast(0),
        dead = obj.optBoolean("dead", false)
    )
}

@Composable
fun SnakeGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val size = 14
    val baseTickMs = when (topBar.level) {
        GameLevel.EASY -> 210L
        GameLevel.MEDIUM -> 155L
        GameLevel.HARD -> 110L
    }
    val targetScore = when (topBar.level) {
        GameLevel.EASY -> 100
        GameLevel.MEDIUM -> 180
        GameLevel.HARD -> 260
    }
    val saved = remember { loadSnakeState(context, size) }
    val hasActiveSaved = remember(saved) {
        saved != null && !saved.dead && (saved.score > 0 || saved.snake != DefaultSnakeBody)
    }
    var snake by remember { mutableStateOf(saved?.snake ?: DefaultSnakeBody) }
    var dir by remember { mutableStateOf(saved?.dir ?: GridPoint(1, 0)) }
    var food by remember { mutableStateOf(saved?.food ?: GridPoint(10, 7)) }
    var score by remember { mutableIntStateOf(saved?.score ?: 0) }
    var best by remember { mutableIntStateOf(saved?.best ?: 0) }
    var runStartBest by remember { mutableIntStateOf(saved?.best ?: 0) }
    var targetWon by remember { mutableStateOf(false) }
    // Resume active runs paused so the user can get ready before moving
    var running by remember { mutableStateOf(!hasActiveSaved && !(saved?.dead ?: false)) }
    var dead by remember { mutableStateOf(saved?.dead ?: false) }

    LaunchedEffect(Unit) {
        if ((saved?.best ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.SNAKE,
                saved!!.best.toLong()
            ) { "Best $it" }
        }
    }

    LaunchedEffect(snake, dir, food, score, best, dead) {
        saveSnakeState(context, snake, dir, food, score, best, dead)
    }

    fun reset() {
        snake = DefaultSnakeBody
        dir = GridPoint(1, 0)
        food = GridPoint(10, 7)
        score = 0
        runStartBest = best
        targetWon = false
        dead = false
        running = true
        topBar.clearOutcome()
    }

    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { reset() }
        onDispose {
            topBar.levelChangeHandler = null
            saveSnakeState(context, snake, dir, food, score, best, dead)
        }
    }

    LaunchedEffect(running, dead) {
        topBar.actions = listOf(
            GameTopAction(
                id = "pause",
                label = if (dead) "Play Again" else if (running) "Pause" else "Resume",
                icon = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                active = !running && !dead,
                onClick = { if (!dead) running = !running else reset() }
            ),
            GameTopAction(
                id = "restart",
                label = "Restart",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Restart Trail Snake?",
                confirmMessage = "Start a fresh run from score 0? (Personal best stays saved.)",
                confirmActionLabel = "Restart",
                onClick = ::reset
            )
        )
    }

    LaunchedEffect(running, dead, snake.size, baseTickMs, targetScore) {
        if (!running || dead) return@LaunchedEffect
        val tickMs = (baseTickMs - (score * 2L)).coerceAtLeast(70L)
        while (running && !dead) {
            delay(tickMs)
            val head = snake.first()
            val next = GridPoint(head.x + dir.x, head.y + dir.y)
            val hitWall = next.x !in 0 until size || next.y !in 0 until size
            val hitSelf = next in snake.dropLast(1)
            if (hitWall || hitSelf) {
                dead = true
                running = false
                topBar.reportLose(
                    subtitle = if (hitWall) "You hit the boundary wall." else "You ran into your own trail.",
                    scoreSummary = "Score $score",
                    isNewRecord = score > runStartBest && score > 0,
                    recordLabel = "Best $best",
                    onRestart = ::reset
                )
            } else if (next == food) {
                val grown = listOf(next) + snake
                snake = grown
                score += 10
                if (score > best) best = score
                OfflineGameSaveStore.recordBestHigh(
                    context,
                    OfflineGameId.SNAKE,
                    best.toLong()
                ) { "Best $it" }
                if (!targetWon && score >= targetScore) {
                    targetWon = true
                    running = false
                    topBar.reportWin(
                        subtitle = "You reached the $targetScore-point trail target!",
                        scoreSummary = "Score $score",
                        isNewRecord = score > runStartBest,
                        recordLabel = "Best $best",
                        onRestart = ::reset
                    )
                }
                val emptyCells = buildList {
                    for (y in 0 until size) for (x in 0 until size) {
                        val p = GridPoint(x, y)
                        if (p !in grown) add(p)
                    }
                }
                if (emptyCells.isNotEmpty()) food = emptyCells.random()
            } else {
                snake = listOf(next) + snake.dropLast(1)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "SCORE",
            leftValue = "$score",
            centerLabel = "BEST",
            centerValue = "$best",
            rightLabel = "STATE",
            rightValue = if (dead) "CRASHED" else if (running) "ACTIVE" else "PAUSED",
            accent = if (dead) MaterialTheme.colorScheme.error else NomadTheme.colors.ok
        )

        var snakeDragX by remember { mutableStateOf(0f) }
        var snakeDragY by remember { mutableStateOf(0f) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0E1713))
                .padding(6.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { snakeDragX = 0f; snakeDragY = 0f },
                        onDrag = { _, amount -> snakeDragX += amount.x; snakeDragY += amount.y },
                        onDragEnd = {
                            val candidate = when {
                                abs(snakeDragX) > abs(snakeDragY) && abs(snakeDragX) > 32f ->
                                    if (snakeDragX > 0) GridPoint(1, 0) else GridPoint(-1, 0)
                                abs(snakeDragY) > 32f ->
                                    if (snakeDragY > 0) GridPoint(0, 1) else GridPoint(0, -1)
                                else -> null
                            }
                            if (candidate != null && (candidate.x != -dir.x || candidate.y != -dir.y)) {
                                dir = candidate
                                if (!dead) running = true
                            }
                        }
                    )
                },
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val snakeSet = remember(snake) { snake.toSet() }
            val head = snake.first()
            for (y in 0 until size) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (x in 0 until size) {
                        val p = GridPoint(x, y)
                        val color = when {
                            p == head -> Color(0xFF81C784)
                            p in snakeSet -> Color(0xFF2E7D32)
                            p == food -> Color(0xFFFFB74D)
                            else -> Color(0xFF16241D)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                }
            }
        }

        DirectionPad(onDir = { d ->
            val candidate = when (d) {
                "U" -> GridPoint(0, -1)
                "D" -> GridPoint(0, 1)
                "L" -> GridPoint(-1, 0)
                else -> GridPoint(1, 0)
            }
            if (candidate.x != -dir.x || candidate.y != -dir.y) {
                dir = candidate
                if (!dead) running = true
            }
        })
    }
}

@Composable
internal fun GameStatStrip(
    leftLabel: String,
    leftValue: String,
    centerLabel: String,
    centerValue: String,
    rightLabel: String,
    rightValue: String,
    accent: Color
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatMini(leftLabel, leftValue, MaterialTheme.colorScheme.onSurface)
            StatMini(centerLabel, centerValue, MaterialTheme.colorScheme.primary)
            StatMini(rightLabel, rightValue, accent)
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DirectionPad(onDir: (String) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PadButton(onClick = { onDir("U") }) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PadButton(onClick = { onDir("L") }) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Left") }
            PadButton(onClick = { onDir("D") }) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down") }
            PadButton(onClick = { onDir("R") }) { Icon(Icons.Rounded.ArrowForward, contentDescription = "Right") }
        }
    }
}

@Composable
private fun PadButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(54.dp)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
