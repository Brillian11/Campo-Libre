package com.example.ui.store

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.store.OfflineGameSaveStore.optBoolList
import com.example.ui.store.OfflineGameSaveStore.optIntList
import com.example.ui.store.OfflineGameSaveStore.optLongList
import com.example.ui.store.OfflineGameSaveStore.putBoolList
import com.example.ui.store.OfflineGameSaveStore.putIntList
import com.example.ui.store.OfflineGameSaveStore.putLongList
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

// ---------------------------------------------------------------------------
// 1. CLASSIC SUDOKU (9x9)
// ---------------------------------------------------------------------------
private val SudokuPuzzles = listOf(
    "530070000600195000098000060800060003400803001700020006060000280000419005000080079" to
        "534678912672195348198342567859761423426853791713924856961537284287419635345286179",
    "003020600900305001001806400008102900700000008006708200002609500800203009005010300" to
        "483921657967345821251876493548132976729564138136798245372689514814253769695417382",
    "200080300060070084030500209000105408000000000402706000301007040720040060004010003" to
        "245981376169273584837564219976125438513498627482736951391657842728349165654812793"
)

private data class SudokuSaved(val puzzleIdx: Int, val grid: List<Int>)

private fun saveSudokuState(
    context: Context,
    puzzleIdx: Int,
    grid: List<Int>,
    clues: List<Int>,
    won: Boolean
) {
    val resumable = !won && grid != clues
    val obj = JSONObject()
        .put("puzzleIdx", puzzleIdx)
        .putIntList("grid", grid)
    OfflineGameSaveStore.save(context, OfflineGameId.SUDOKU, obj, resumable)
}

private fun loadSudokuState(context: Context): SudokuSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.SUDOKU) ?: return null
    val idx = obj.optInt("puzzleIdx", 0).coerceAtLeast(0)
    val grid = obj.optIntList("grid", expectedSize = 81) ?: return null
    return SudokuSaved(puzzleIdx = idx, grid = grid)
}

private fun buildSudokuCluesForLevel(baseClues: String, solution: String, level: GameLevel): List<Int> {
    val grid = baseClues.map { it - '0' }.toMutableList()
    val sol = solution.map { it - '0' }
    when (level) {
        GameLevel.EASY -> {
            val empties = grid.indices.filter { grid[it] == 0 }.take(10)
            empties.forEach { grid[it] = sol[it] }
        }
        GameLevel.MEDIUM -> Unit
        GameLevel.HARD -> {
            val filled = grid.indices.filter { grid[it] != 0 }.take(6)
            filled.forEach { grid[it] = 0 }
        }
    }
    return grid
}

@Composable
fun SudokuGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadSudokuState(context) }
    var puzzleIdx by remember { mutableIntStateOf(saved?.puzzleIdx ?: 0) }
    val (clueStr, solStr) = SudokuPuzzles[puzzleIdx % SudokuPuzzles.size]
    val clues = remember(puzzleIdx, topBar.level) { buildSudokuCluesForLevel(clueStr, solStr, topBar.level) }
    val solution = remember(puzzleIdx) { solStr.map { it - '0' } }
    var grid by remember { mutableStateOf(saved?.grid ?: clues) }
    var history by remember { mutableStateOf(listOf<List<Int>>()) }
    var selected by remember { mutableStateOf<Int?>(null) }

    val emptyCount = grid.count { it == 0 }
    val won = grid == solution

    fun startSudokuPuzzle(nextIdx: Int, lvl: GameLevel = topBar.level) {
        puzzleIdx = nextIdx
        val (cStr, sStr) = SudokuPuzzles[nextIdx % SudokuPuzzles.size]
        grid = buildSudokuCluesForLevel(cStr, sStr, lvl)
        history = emptyList()
        selected = null
        topBar.clearOutcome()
    }

    fun applyGridChange(nextGrid: List<Int>) {
        if (nextGrid == grid) return
        val wasWon = grid == solution
        history = (history + listOf(grid)).takeLast(40)
        grid = nextGrid
        if (!wasWon && nextGrid == solution) {
            val isNew = OfflineGameSaveStore.recordWin(context, OfflineGameId.SUDOKU) { w, _ ->
                if (w == 1) "1 solved" else "$w solved"
            }
            topBar.reportWin(
                subtitle = "Sudoku puzzle #${(puzzleIdx % SudokuPuzzles.size) + 1} solved!",
                scoreSummary = "Completed",
                isNewRecord = isNew,
                onRestart = { startSudokuPuzzle(puzzleIdx + 1) }
            )
        }
    }

    LaunchedEffect(puzzleIdx, grid, won) {
        saveSudokuState(context, puzzleIdx, grid, clues, won)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { lvl -> startSudokuPuzzle(puzzleIdx, lvl) }
        onDispose {
            topBar.levelChangeHandler = null
            saveSudokuState(context, puzzleIdx, grid, clues, won)
        }
    }

    LaunchedEffect(history.size, won, selected, grid, puzzleIdx) {
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && !won,
                onClick = {
                    if (history.isNotEmpty()) {
                        grid = history.last()
                        history = history.dropLast(1)
                    }
                }
            ),
            GameTopAction(
                id = "hint",
                label = "Hint",
                icon = Icons.Rounded.Lightbulb,
                enabled = !won,
                onClick = {
                    val target = selected?.takeIf { clues[it] == 0 && grid[it] != solution[it] }
                        ?: grid.indices.firstOrNull { grid[it] != solution[it] }
                    if (target != null) {
                        selected = target
                        applyGridChange(grid.toMutableList().also { it[target] = solution[target] })
                    }
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Puzzle",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Start New Sudoku Puzzle?",
                confirmMessage = "Load the next puzzle board? Your current digits will be cleared.",
                confirmActionLabel = "New Puzzle",
                onClick = { startSudokuPuzzle(puzzleIdx + 1) }
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "PUZZLE",
            leftValue = "#${(puzzleIdx % SudokuPuzzles.size) + 1}",
            centerLabel = "LEFT",
            centerValue = "$emptyCount",
            rightLabel = "STATE",
            rightValue = if (won) "SOLVED!" else "PLAYING",
            accent = if (won) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        // 9x9 Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.outline)
                .padding(2.dp)
        ) {
            val selR = selected?.div(9)
            val selC = selected?.rem(9)
            for (r in 0..8) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = if (r == 2 || r == 5) 2.5.dp else 0.75.dp)
                ) {
                    for (c in 0..8) {
                        val idx = r * 9 + c
                        val value = grid[idx]
                        val isClue = clues[idx] != 0
                        val isSelected = selected == idx
                        val isRelated = selR == r || selC == c || (selR != null && selC != null && selR / 3 == r / 3 && selC / 3 == c / 3)
                        val isWrong = value != 0 && value != solution[idx]
                        val bg = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            isRelated -> MaterialTheme.colorScheme.surfaceContainerHigh
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(end = if (c == 2 || c == 5) 2.5.dp else 0.75.dp)
                                .background(bg)
                                .clickable { selected = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (value != 0) {
                                Text(
                                    text = value.toString(),
                                    fontFamily = MonoFontFamily,
                                    fontSize = 17.sp,
                                    fontWeight = if (isClue) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isWrong -> MaterialTheme.colorScheme.error
                                        isClue -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Number pad 1..9
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                (1..5).forEach { n ->
                    Surface(
                        onClick = {
                            val idx = selected ?: return@Surface
                            if (clues[idx] == 0 && !won) {
                                applyGridChange(grid.toMutableList().also { it[idx] = n })
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(n.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                (6..9).forEach { n ->
                    Surface(
                        onClick = {
                            val idx = selected ?: return@Surface
                            if (clues[idx] == 0 && !won) {
                                applyGridChange(grid.toMutableList().also { it[idx] = n })
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(n.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(
                    onClick = {
                        val idx = selected ?: return@Surface
                        if (clues[idx] == 0 && !won) {
                            applyGridChange(grid.toMutableList().also { it[idx] = 0 })
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Backspace, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. REVERSI / OTHELLO (8x8 vs Bot or 2P)
// ---------------------------------------------------------------------------
private fun initReversiBoard(): List<Int> = MutableList(64) { 0 }.apply {
    this[3 * 8 + 3] = 2; this[3 * 8 + 4] = 1
    this[4 * 8 + 3] = 1; this[4 * 8 + 4] = 2
}

private fun reversiFlips(board: List<Int>, r: Int, c: Int, player: Int): List<Int> {
    if (board[r * 8 + c] != 0) return emptyList()
    val opp = if (player == 1) 2 else 1
    val flips = mutableListOf<Int>()
    for (dr in -1..1) for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val line = mutableListOf<Int>()
        var nr = r + dr
        var nc = c + dc
        while (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == opp) {
            line.add(nr * 8 + nc)
            nr += dr; nc += dc
        }
        if (line.isNotEmpty() && nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == player) {
            flips.addAll(line)
        }
    }
    return flips
}

private fun legalReversiMoves(board: List<Int>, player: Int): Map<Int, List<Int>> {
    val out = mutableMapOf<Int, List<Int>>()
    for (r in 0..7) for (c in 0..7) {
        val f = reversiFlips(board, r, c, player)
        if (f.isNotEmpty()) out[r * 8 + c] = f
    }
    return out
}

private data class ReversiSaved(val board: List<Int>, val p1Turn: Boolean, val vsBot: Boolean)

private fun saveReversiState(
    context: Context,
    board: List<Int>,
    p1Turn: Boolean,
    vsBot: Boolean,
    gameOver: Boolean
) {
    val resumable = !gameOver && board != initReversiBoard()
    val obj = JSONObject()
        .putIntList("board", board)
        .put("p1Turn", p1Turn)
        .put("vsBot", vsBot)
    OfflineGameSaveStore.save(context, OfflineGameId.REVERSI, obj, resumable)
}

private fun loadReversiState(context: Context): ReversiSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.REVERSI) ?: return null
    val board = obj.optIntList("board", expectedSize = 64) ?: return null
    return ReversiSaved(
        board = board,
        p1Turn = obj.optBoolean("p1Turn", true),
        vsBot = obj.optBoolean("vsBot", true)
    )
}

@Composable
fun ReversiGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadReversiState(context) }
    var board by remember { mutableStateOf(saved?.board ?: initReversiBoard()) }
    var history by remember { mutableStateOf(listOf<Pair<List<Int>, Boolean>>()) }
    var p1Turn by remember { mutableStateOf(saved?.p1Turn ?: true) } // 1 = Black, 2 = White
    var vsBot by remember { mutableStateOf(saved?.vsBot ?: true) }

    val curPlayer = if (p1Turn) 1 else 2
    val moves = remember(board, curPlayer) { legalReversiMoves(board, curPlayer) }
    val oppMoves = remember(board, curPlayer) { legalReversiMoves(board, if (p1Turn) 2 else 1) }
    val gameOver = moves.isEmpty() && oppMoves.isEmpty()
    val bCount = board.count { it == 1 }
    val wCount = board.count { it == 2 }
    var winRecorded by remember { mutableStateOf(gameOver) }

    fun resetReversi() {
        board = initReversiBoard()
        history = emptyList()
        p1Turn = true
        winRecorded = false
        topBar.clearOutcome()
    }

    LaunchedEffect(gameOver, bCount, wCount) {
        if (gameOver && !winRecorded) {
            winRecorded = true
            when {
                bCount > wCount -> {
                    val isNew = if (vsBot) {
                        OfflineGameSaveStore.recordWin(
                            context = context,
                            game = OfflineGameId.REVERSI,
                            metricValue = bCount.toLong(),
                            higherIsBetter = true
                        ) { w, bestDiscs ->
                            if (bestDiscs > 0L) "${w}W · $bestDiscs discs" else "${w}W"
                        }
                    } else false
                    topBar.reportWin(
                        subtitle = if (vsBot) "You defeated the bot!" else "Black wins the 2-player match!",
                        scoreSummary = "B $bCount · W $wCount",
                        isNewRecord = isNew,
                        recordLabel = "$bCount discs",
                        onRestart = ::resetReversi
                    )
                }
                wCount > bCount -> {
                    if (vsBot) {
                        topBar.reportLose(
                            subtitle = "The bot finished with more discs.",
                            scoreSummary = "B $bCount · W $wCount",
                            onRestart = ::resetReversi
                        )
                    } else {
                        topBar.reportWin(
                            subtitle = "White wins the 2-player match!",
                            scoreSummary = "B $bCount · W $wCount",
                            onRestart = ::resetReversi
                        )
                    }
                }
                else -> {
                    topBar.reportDraw(
                        subtitle = "Both sides ended with equal discs.",
                        scoreSummary = "B $bCount · W $wCount",
                        onRestart = ::resetReversi
                    )
                }
            }
        }
    }

    LaunchedEffect(board, p1Turn, vsBot, gameOver) {
        saveReversiState(context, board, p1Turn, vsBot, gameOver)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { resetReversi() }
        onDispose {
            topBar.levelChangeHandler = null
            saveReversiState(context, board, p1Turn, vsBot, gameOver)
        }
    }

    LaunchedEffect(history.size, vsBot, p1Turn, gameOver, board) {
        val inProgress = !gameOver && board != initReversiBoard()
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && !gameOver,
                onClick = {
                    val stepsBack = if (vsBot && p1Turn && history.size >= 2) 2 else 1
                    if (history.size >= stepsBack) {
                        val (prevBoard, prevTurn) = history[history.size - stepsBack]
                        board = prevBoard
                        p1Turn = prevTurn
                        history = history.dropLast(stepsBack)
                        winRecorded = false
                        topBar.clearOutcome()
                    }
                }
            ),
            GameTopAction(
                id = "mode",
                label = if (vsBot) "vs Bot" else "2-Player",
                icon = if (vsBot) Icons.Rounded.SmartToy else Icons.Rounded.Group,
                active = vsBot,
                requiresConfirm = inProgress,
                confirmTitle = "Switch Game Mode?",
                confirmMessage = "Switching to ${if (vsBot) "2-Player" else "vs Bot"} will start a new board.",
                confirmActionLabel = "Switch",
                onClick = {
                    vsBot = !vsBot
                    resetReversi()
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Game",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Restart Reversi?",
                confirmMessage = "Reset all discs back to the starting center?",
                confirmActionLabel = "Restart",
                onClick = ::resetReversi
            )
        )
    }

    LaunchedEffect(board, p1Turn, moves, oppMoves, topBar.level) {
        if (!gameOver && moves.isEmpty()) {
            delay(400)
            p1Turn = !p1Turn
        } else if (vsBot && !p1Turn && moves.isNotEmpty()) {
            delay(360)
            val corners = setOf(0, 7, 56, 63)
            val xSquares = setOf(9, 14, 49, 54)
            val pick = when (topBar.level) {
                GameLevel.EASY -> moves.entries.randomOrNull()
                GameLevel.MEDIUM -> moves.entries.maxByOrNull { (idx, flips) ->
                    (if (idx in corners) 100 else 0) + flips.size
                }
                GameLevel.HARD -> moves.entries.maxByOrNull { (idx, flips) ->
                    val r = idx / 8
                    val c = idx % 8
                    val edge = if (r == 0 || r == 7 || c == 0 || c == 7) 18 else 0
                    (if (idx in corners) 120 else 0) + edge + flips.size - (if (idx in xSquares) 40 else 0)
                }
            }
            if (pick != null) {
                history = (history + (board to p1Turn)).takeLast(40)
                board = board.toMutableList().also {
                    it[pick.key] = 2
                    pick.value.forEach { f -> it[f] = 2 }
                }
                p1Turn = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "BLACK",
            leftValue = "$bCount",
            centerLabel = "WHITE",
            centerValue = "$wCount",
            rightLabel = "STATE",
            rightValue = when {
                gameOver && bCount > wCount -> "BLACK!"
                gameOver && wCount > bCount -> "WHITE!"
                gameOver -> "DRAW"
                else -> if (p1Turn) "BLACK" else "WHITE"
            },
            accent = if (gameOver) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1B5E20))
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (r in 0..7) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in 0..7) {
                        val idx = r * 8 + c
                        val v = board[idx]
                        val flips = moves[idx]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(Color(0xFF2E7D32))
                                .clickable(enabled = flips != null && (!vsBot || p1Turn)) {
                                    history = (history + (board to p1Turn)).takeLast(40)
                                    board = board.toMutableList().also {
                                        it[idx] = curPlayer
                                        flips?.forEach { f -> it[f] = curPlayer }
                                    }
                                    p1Turn = !p1Turn
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                v == 1 -> Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF121619)))
                                v == 2 -> Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFF5F5F5)))
                                flips != null -> Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.38f)))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. LIGHTS OUT (5x5 Lantern Toggle Puzzle)
// ---------------------------------------------------------------------------
private fun toggleLights(board: List<Boolean>, idx: Int): List<Boolean> {
    val next = board.toMutableList()
    val r = idx / 5
    val c = idx % 5
    listOf(r to c, r - 1 to c, r + 1 to c, r to c - 1, r to c + 1).forEach { (nr, nc) ->
        if (nr in 0..4 && nc in 0..4) next[nr * 5 + nc] = !next[nr * 5 + nc]
    }
    return next
}

private fun newLightsOutPuzzle(scrambles: Int = 10): List<Boolean> {
    var b = List(25) { false }
    repeat(scrambles) { b = toggleLights(b, Random.nextInt(25)) }
    if (b.none { it }) b = toggleLights(b, 12)
    return b
}

private data class LightsOutSaved(val board: List<Boolean>, val moves: Int)

private fun saveLightsOutState(context: Context, board: List<Boolean>, moves: Int, won: Boolean) {
    val resumable = !won && moves > 0
    val obj = JSONObject()
        .putBoolList("board", board)
        .put("moves", moves)
    OfflineGameSaveStore.save(context, OfflineGameId.LIGHTS_OUT, obj, resumable)
}

private fun loadLightsOutState(context: Context): LightsOutSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.LIGHTS_OUT) ?: return null
    val board = obj.optBoolList("board", expectedSize = 25) ?: return null
    return LightsOutSaved(board = board, moves = obj.optInt("moves", 0).coerceAtLeast(0))
}

@Composable
fun LightsOutGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val scrambles = when (topBar.level) {
        GameLevel.EASY -> 4
        GameLevel.MEDIUM -> 7
        GameLevel.HARD -> 12
    }
    val moveBudget = when (topBar.level) {
        GameLevel.EASY -> 16
        GameLevel.MEDIUM -> 24
        GameLevel.HARD -> 32
    }
    val saved = remember { loadLightsOutState(context) }
    var board by remember { mutableStateOf(saved?.board ?: newLightsOutPuzzle(scrambles)) }
    var history by remember { mutableStateOf(listOf<List<Boolean>>()) }
    var moves by remember { mutableIntStateOf(saved?.moves ?: 0) }
    val litCount = board.count { it }
    val won = litCount == 0
    val outOfMoves = !won && moves >= moveBudget

    fun resetLights(level: GameLevel = topBar.level) {
        val sc = when (level) {
            GameLevel.EASY -> 4
            GameLevel.MEDIUM -> 7
            GameLevel.HARD -> 12
        }
        board = newLightsOutPuzzle(sc)
        history = emptyList()
        moves = 0
        topBar.clearOutcome()
    }

    LaunchedEffect(board, moves, won) {
        saveLightsOutState(context, board, moves, won)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { lvl -> resetLights(lvl) }
        onDispose {
            topBar.levelChangeHandler = null
            saveLightsOutState(context, board, moves, won)
        }
    }

    LaunchedEffect(history.size, won, outOfMoves) {
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && !won && !outOfMoves,
                onClick = {
                    if (history.isNotEmpty()) {
                        board = history.last()
                        history = history.dropLast(1)
                        moves = (moves - 1).coerceAtLeast(0)
                    }
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Grid",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Generate New Lantern Grid?",
                confirmMessage = "Start a fresh puzzle? Current lantern states and moves will reset.",
                confirmActionLabel = "New Grid",
                onClick = { resetLights() }
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "LIT",
            leftValue = "$litCount",
            centerLabel = "MOVES",
            centerValue = "$moves/$moveBudget",
            rightLabel = "STATE",
            rightValue = when {
                won -> "ALL OFF!"
                outOfMoves -> "OUT"
                else -> "SOLVE"
            },
            accent = when {
                won -> NomadTheme.colors.ok
                outOfMoves -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )
        Text(
            "Turn off every camp lantern within $moveBudget moves. Tapping flips a tile and its 4 neighbors.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF101815))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (r in 0..4) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0..4) {
                        val idx = r * 5 + c
                        val on = board[idx]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (on) Color(0xFFFFD54F) else Color(0xFF1E2B26))
                                .clickable(enabled = !won && !outOfMoves) {
                                    history = (history + listOf(board)).takeLast(40)
                                    val nextBoard = toggleLights(board, idx)
                                    val nextMoves = moves + 1
                                    board = nextBoard
                                    moves = nextMoves
                                    if (nextBoard.none { it }) {
                                        val isNew = OfflineGameSaveStore.recordWin(
                                            context = context,
                                            game = OfflineGameId.LIGHTS_OUT,
                                            metricValue = nextMoves.toLong(),
                                            lowerIsBetter = true
                                        ) { w, bestMoves ->
                                            if (bestMoves > 0L) "${w}W · ${bestMoves}m" else "${w}W"
                                        }
                                        topBar.reportWin(
                                            subtitle = "Every camp lantern turned off!",
                                            scoreSummary = "$nextMoves moves",
                                            isNewRecord = isNew,
                                            recordLabel = "$nextMoves moves",
                                            onRestart = { resetLights() }
                                        )
                                    } else if (nextMoves >= moveBudget) {
                                        topBar.reportLose(
                                            subtitle = "You ran out of moves ($moveBudget max).",
                                            scoreSummary = "${nextBoard.count { it }} lit left",
                                            onRestart = { resetLights() }
                                        )
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. SIMON SIGNAL (4-Tone Memory Sequence)
// ---------------------------------------------------------------------------
private data class SimonSaved(val sequence: List<Int>, val best: Int, val status: String)

private fun saveSimonState(context: Context, sequence: List<Int>, best: Int, status: String) {
    val resumable = sequence.isNotEmpty()
    val obj = JSONObject()
        .putIntList("sequence", sequence)
        .put("best", best)
        .put("status", status)
    OfflineGameSaveStore.save(context, OfflineGameId.SIMON_SIGNAL, obj, resumable)
}

private fun loadSimonState(context: Context): SimonSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.SIMON_SIGNAL) ?: return null
    val seq = obj.optIntList("sequence")?.filter { it in 0..3 }.orEmpty()
    val best = obj.optInt("best", 0).coerceAtLeast(0)
    val status = if (seq.isNotEmpty()) "REPEAT" else "START"
    return SimonSaved(sequence = seq, best = best, status = status)
}

@Composable
fun SimonGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = remember { listOf(Color(0xFFE53935), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFFFDD835)) }
    val tones = remember { listOf(ToneGenerator.TONE_DTMF_1, ToneGenerator.TONE_DTMF_3, ToneGenerator.TONE_DTMF_5, ToneGenerator.TONE_DTMF_8) }
    val toneGen = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }.getOrNull() }

    val targetRound = when (topBar.level) {
        GameLevel.EASY -> 5
        GameLevel.MEDIUM -> 8
        GameLevel.HARD -> 12
    }
    val flashDelayMs = when (topBar.level) {
        GameLevel.EASY -> 480L
        GameLevel.MEDIUM -> 380L
        GameLevel.HARD -> 270L
    }
    val saved = remember { loadSimonState(context) }
    var sequence by remember { mutableStateOf(saved?.sequence ?: emptyList()) }
    var userIdx by remember { mutableIntStateOf(0) }
    var activePad by remember { mutableIntStateOf(-1) }
    var playingBack by remember { mutableStateOf(false) }
    var best by remember { mutableIntStateOf(saved?.best ?: 0) }
    var runStartBest by remember { mutableIntStateOf(saved?.best ?: 0) }
    var status by remember { mutableStateOf(saved?.status ?: "START") }

    LaunchedEffect(Unit) {
        if ((saved?.best ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.SIMON_SIGNAL,
                saved!!.best.toLong()
            ) { "Best $it" }
        }
    }

    LaunchedEffect(sequence, best, status) {
        saveSimonState(context, sequence, best, status)
    }

    fun flashPad(idx: Int) {
        runCatching { toneGen?.startTone(tones[idx], 180) }
    }

    fun playSequence(seq: List<Int>, delayMs: Long = flashDelayMs) {
        scope.launch {
            playingBack = true
            status = "WATCH"
            delay(350)
            for (p in seq) {
                activePad = p
                flashPad(p)
                delay(delayMs)
                activePad = -1
                delay(160)
            }
            playingBack = false
            status = "REPEAT"
            userIdx = 0
        }
    }

    fun startNew() {
        topBar.clearOutcome()
        runStartBest = best
        val next = listOf(Random.nextInt(4))
        sequence = next
        playSequence(next)
    }

    DisposableEffect(Unit) {
        topBar.levelChangeHandler = {
            sequence = emptyList()
            userIdx = 0
            status = "START"
            topBar.clearOutcome()
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveSimonState(context, sequence, best, status)
            toneGen?.release()
        }
    }

    LaunchedEffect(sequence.size, playingBack) {
        topBar.actions = buildList {
            if (sequence.isNotEmpty()) {
                add(
                    GameTopAction(
                        id = "replay",
                        label = "Replay",
                        icon = Icons.Rounded.Replay,
                        enabled = !playingBack,
                        onClick = { playSequence(sequence) }
                    )
                )
            }
            add(
                GameTopAction(
                    id = "restart",
                    label = if (sequence.isEmpty()) "Start Sequence" else "Restart",
                    icon = if (sequence.isEmpty()) Icons.Rounded.PlayArrow else Icons.Rounded.Refresh,
                    enabled = !playingBack,
                    requiresConfirm = sequence.isNotEmpty(),
                    confirmTitle = "Restart Simon Sequence?",
                    confirmMessage = "Start over from Round 1?",
                    confirmActionLabel = "Restart",
                    onClick = ::startNew
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "ROUND",
            leftValue = "${sequence.size}/$targetRound",
            centerLabel = "BEST",
            centerValue = "$best",
            rightLabel = "STATE",
            rightValue = status,
            accent = if (status == "MISS") MaterialTheme.colorScheme.error else NomadTheme.colors.ok
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (r in 0..1) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in 0..1) {
                        val idx = r * 2 + c
                        val lit = activePad == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors[idx].copy(alpha = if (lit) 1f else 0.48f))
                                .clickable(enabled = !playingBack && sequence.isNotEmpty() && status == "REPEAT") {
                                    scope.launch {
                                        activePad = idx
                                        flashPad(idx)
                                        delay(170)
                                        activePad = -1
                                    }
                                    if (sequence[userIdx] == idx) {
                                        val nextPos = userIdx + 1
                                        if (nextPos >= sequence.size) {
                                            val clearedRound = sequence.size
                                            if (clearedRound > best) best = clearedRound
                                            OfflineGameSaveStore.recordBestHigh(
                                                context,
                                                OfflineGameId.SIMON_SIGNAL,
                                                best.toLong()
                                            ) { "Best $it" }
                                            if (clearedRound >= targetRound) {
                                                status = "WIN"
                                                sequence = emptyList()
                                                topBar.reportWin(
                                                    subtitle = "Completed all $targetRound signal rounds!",
                                                    scoreSummary = "Round $clearedRound",
                                                    isNewRecord = clearedRound > runStartBest,
                                                    recordLabel = "Best $best",
                                                    onRestart = ::startNew
                                                )
                                            } else {
                                                val grown = sequence + Random.nextInt(4)
                                                sequence = grown
                                                playSequence(grown)
                                            }
                                        } else userIdx = nextPos
                                    } else {
                                        val reached = (sequence.size - 1).coerceAtLeast(0)
                                        status = "MISS"
                                        sequence = emptyList()
                                        topBar.reportLose(
                                            subtitle = "Wrong signal pad tapped!",
                                            scoreSummary = "Round $reached",
                                            isNewRecord = reached > runStartBest && reached > 0,
                                            recordLabel = "Best $best",
                                            onRestart = ::startNew
                                        )
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. REFLEX LAB (Reaction Speed Timer)
// ---------------------------------------------------------------------------
private data class ReactionSaved(val lastMs: Long, val bestMs: Long, val samples: List<Long>)

private fun saveReactionState(context: Context, lastMs: Long, bestMs: Long, samples: List<Long>) {
    val obj = JSONObject()
        .put("lastMs", lastMs)
        .put("bestMs", bestMs)
        .putLongList("samples", samples)
    OfflineGameSaveStore.save(context, OfflineGameId.REACTION_TIMER, obj, resumable = false)
}

private fun loadReactionState(context: Context): ReactionSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.REACTION_TIMER) ?: return null
    val lastMs = obj.optLong("lastMs", 0L).coerceAtLeast(0L)
    val bestMs = obj.optLong("bestMs", 0L).coerceAtLeast(0L)
    val samples = obj.optLongList("samples").orEmpty().filter { it > 0L }.takeLast(5)
    return ReactionSaved(lastMs = lastMs, bestMs = bestMs, samples = samples)
}

@Composable
fun ReactionTimerGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val targetMs = when (topBar.level) {
        GameLevel.EASY -> 420L
        GameLevel.MEDIUM -> 320L
        GameLevel.HARD -> 250L
    }
    val saved = remember { loadReactionState(context) }
    var phase by remember { mutableStateOf(if ((saved?.lastMs ?: 0L) > 0L) "RESULT" else "IDLE") } // IDLE, WAIT, GO, RESULT, EARLY
    var startNs by remember { mutableLongStateOf(0L) }
    var lastMs by remember { mutableLongStateOf(saved?.lastMs ?: 0L) }
    var bestMs by remember { mutableLongStateOf(saved?.bestMs ?: 0L) }
    var samples by remember { mutableStateOf(saved?.samples ?: emptyList()) }

    fun resetSession() {
        lastMs = 0L
        samples = emptyList()
        phase = "IDLE"
        topBar.clearOutcome()
    }

    LaunchedEffect(Unit) {
        if ((saved?.bestMs ?: 0L) > 0L) {
            OfflineGameSaveStore.recordBestLow(
                context,
                OfflineGameId.REACTION_TIMER,
                saved!!.bestMs
            ) { "Best ${it}ms" }
        }
    }

    LaunchedEffect(lastMs, bestMs, samples) {
        saveReactionState(context, lastMs, bestMs, samples)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = {
            phase = "IDLE"
            topBar.clearOutcome()
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveReactionState(context, lastMs, bestMs, samples)
        }
    }

    LaunchedEffect(lastMs, samples.size) {
        topBar.actions = listOf(
            GameTopAction(
                id = "restart",
                label = "Reset Session",
                icon = Icons.Rounded.Refresh,
                enabled = lastMs > 0L || samples.isNotEmpty(),
                requiresConfirm = true,
                confirmTitle = "Reset Reflex Session?",
                confirmMessage = "Clear recent reaction samples and last score? (Your personal record stays saved.)",
                confirmActionLabel = "Reset",
                onClick = ::resetSession
            )
        )
    }

    LaunchedEffect(phase) {
        if (phase == "WAIT") {
            delay(Random.nextLong(1400L, 3800L))
            startNs = System.nanoTime()
            phase = "GO"
        }
    }

    val avgMs = if (samples.isNotEmpty()) samples.average().toLong() else 0L
    val padColor = when (phase) {
        "WAIT" -> Color(0xFFB71C1C)
        "GO" -> Color(0xFF2E7D32)
        "EARLY" -> Color(0xFFE65100)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val headline = when (phase) {
        "IDLE" -> "Tap to Start"
        "WAIT" -> "Wait for GREEN…"
        "GO" -> "TAP NOW!"
        "EARLY" -> "Too Soon! Tap to Retry"
        else -> "${lastMs} ms"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "LAST",
            leftValue = if (lastMs > 0) "${lastMs}ms" else "—",
            centerLabel = "GOAL",
            centerValue = "<${targetMs}ms",
            rightLabel = "BEST",
            rightValue = if (bestMs > 0) "${bestMs}ms" else "—",
            accent = NomadTheme.colors.ok
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = padColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            onClick = {
                when (phase) {
                    "IDLE", "RESULT", "EARLY" -> phase = "WAIT"
                    "WAIT" -> {
                        phase = "EARLY"
                        topBar.reportLose(
                            subtitle = "False start! Wait for green before tapping.",
                            scoreSummary = "Goal <${targetMs}ms",
                            onRestart = { phase = "WAIT" }
                        )
                    }
                    "GO" -> {
                        val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        lastMs = ms
                        val prevBest = bestMs
                        if (bestMs == 0L || ms < bestMs) bestMs = ms
                        val isNew = OfflineGameSaveStore.recordBestLow(
                            context,
                            OfflineGameId.REACTION_TIMER,
                            ms
                        ) { "Best ${it}ms" } || (prevBest > 0L && ms < prevBest)
                        samples = (samples + ms).takeLast(5)
                        phase = "RESULT"
                        if (ms <= targetMs) {
                            topBar.reportWin(
                                subtitle = "Beat the ${targetMs}ms target!",
                                scoreSummary = "${ms} ms",
                                isNewRecord = isNew,
                                recordLabel = "${ms}ms",
                                onRestart = { phase = "WAIT" }
                            )
                        } else {
                            topBar.reportLose(
                                subtitle = "Needed under ${targetMs}ms for ${topBar.level.shortLabel}.",
                                scoreSummary = "${ms} ms",
                                isNewRecord = isNew,
                                recordLabel = "${ms}ms",
                                onRestart = { phase = "WAIT" }
                            )
                        }
                    }
                }
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = headline,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (phase == "IDLE") MaterialTheme.colorScheme.onSurface else Color.White
                    )
                    Text(
                        text = if (phase == "RESULT") "Avg ${avgMs}ms · Tap again for another test" else "Target under ${targetMs}ms · true tap latency",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (phase == "IDLE") MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
