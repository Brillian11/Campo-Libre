package com.example.ui.store

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.store.OfflineGameSaveStore.optIntList
import com.example.ui.store.OfflineGameSaveStore.putIntList
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.abs

// ---------------------------------------------------------------------------
// 1. FIELD CHECKERS (8x8 Draughts vs Bot or 2P)
// ---------------------------------------------------------------------------
private data class CheckerMove(val fr: Int, val fc: Int, val tr: Int, val tc: Int, val jumpR: Int = -1, val jumpC: Int = -1)

private fun initCheckersBoard(): List<Char> {
    val b = MutableList(64) { '.' }
    for (r in 0..2) for (c in 0..7) if ((r + c) % 2 == 1) b[r * 8 + c] = 'b'
    for (r in 5..7) for (c in 0..7) if ((r + c) % 2 == 1) b[r * 8 + c] = 'w'
    return b
}

private fun checkerMovesForSquare(board: List<Char>, r: Int, c: Int): List<CheckerMove> {
    val ch = board[r * 8 + c]
    if (ch == '.') return emptyList()
    val isWhite = ch == 'w' || ch == 'W'
    val isKing = ch == 'W' || ch == 'B'
    val dirs = buildList {
        if (isWhite || isKing) { add(-1 to -1); add(-1 to 1) }
        if (!isWhite || isKing) { add(1 to -1); add(1 to 1) }
    }
    val jumps = mutableListOf<CheckerMove>()
    val steps = mutableListOf<CheckerMove>()
    for ((dr, dc) in dirs) {
        val nr = r + dr
        val nc = c + dc
        if (nr in 0..7 && nc in 0..7) {
            val mid = board[nr * 8 + nc]
            if (mid == '.') {
                steps.add(CheckerMove(r, c, nr, nc))
            } else {
                val midWhite = mid == 'w' || mid == 'W'
                val jr = r + 2 * dr
                val jc = c + 2 * dc
                if (midWhite != isWhite && jr in 0..7 && jc in 0..7 && board[jr * 8 + jc] == '.') {
                    jumps.add(CheckerMove(r, c, jr, jc, nr, nc))
                }
            }
        }
    }
    return jumps.ifEmpty { steps }
}

private fun allCheckerMoves(board: List<Char>, whiteTurn: Boolean): List<CheckerMove> {
    val all = mutableListOf<CheckerMove>()
    for (r in 0..7) for (c in 0..7) {
        val ch = board[r * 8 + c]
        if (ch != '.' && (ch == 'w' || ch == 'W') == whiteTurn) {
            all.addAll(checkerMovesForSquare(board, r, c))
        }
    }
    val jumps = all.filter { it.jumpR >= 0 }
    return jumps.ifEmpty { all }
}

private fun applyCheckerMove(board: List<Char>, m: CheckerMove): List<Char> {
    val next = board.toMutableList()
    var piece = next[m.fr * 8 + m.fc]
    next[m.fr * 8 + m.fc] = '.'
    if (m.jumpR >= 0) next[m.jumpR * 8 + m.jumpC] = '.'
    if (piece == 'w' && m.tr == 0) piece = 'W'
    if (piece == 'b' && m.tr == 7) piece = 'B'
    next[m.tr * 8 + m.tc] = piece
    return next
}

private data class CheckersSaved(val board: List<Char>, val whiteTurn: Boolean, val vsBot: Boolean)

private fun saveCheckersState(
    context: Context,
    board: List<Char>,
    whiteTurn: Boolean,
    vsBot: Boolean,
    outcome: String?
) {
    val resumable = outcome == null && board != initCheckersBoard()
    val obj = JSONObject().apply {
        put("board", board.joinToString(""))
        put("whiteTurn", whiteTurn)
        put("vsBot", vsBot)
    }
    OfflineGameSaveStore.save(context, OfflineGameId.CHECKERS, obj, resumable)
}

private fun loadCheckersState(context: Context): CheckersSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.CHECKERS) ?: return null
    val raw = obj.optString("board", "")
    if (raw.length != 64) return null
    return CheckersSaved(
        board = raw.toList(),
        whiteTurn = obj.optBoolean("whiteTurn", true),
        vsBot = obj.optBoolean("vsBot", true)
    )
}

@Composable
fun CheckersGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadCheckersState(context) }
    var board by remember { mutableStateOf(saved?.board ?: initCheckersBoard()) }
    var history by remember { mutableStateOf(listOf<Pair<List<Char>, Boolean>>()) }
    var whiteTurn by remember { mutableStateOf(saved?.whiteTurn ?: true) }
    var vsBot by remember { mutableStateOf(saved?.vsBot ?: true) }
    var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val legalAll = remember(board, whiteTurn) { allCheckerMoves(board, whiteTurn) }
    val whiteCount = board.count { it == 'w' || it == 'W' }
    val blackCount = board.count { it == 'b' || it == 'B' }
    val outcome = when {
        blackCount == 0 || (legalAll.isEmpty() && !whiteTurn) -> "WHITE WINS"
        whiteCount == 0 || (legalAll.isEmpty() && whiteTurn) -> "BLACK WINS"
        else -> null
    }
    var winRecorded by remember { mutableStateOf(outcome != null) }
    val selectedMoves = remember(legalAll, selected) {
        val s = selected ?: return@remember emptyList()
        legalAll.filter { it.fr == s.first && it.fc == s.second }
    }

    fun resetCheckers() {
        board = initCheckersBoard()
        history = emptyList()
        whiteTurn = true
        selected = null
        winRecorded = false
        topBar.clearOutcome()
    }

    LaunchedEffect(outcome) {
        if (outcome != null && !winRecorded) {
            winRecorded = true
            when (outcome) {
                "WHITE WINS" -> {
                    if (vsBot) {
                        val isNew = OfflineGameSaveStore.recordWin(context, OfflineGameId.CHECKERS)
                        topBar.reportWin(
                            subtitle = "You outmaneuvered the bot!",
                            scoreSummary = "W $whiteCount · B $blackCount",
                            isNewRecord = isNew,
                            onRestart = ::resetCheckers
                        )
                    } else {
                        topBar.reportWin(
                            subtitle = "White wins the 2-player match!",
                            scoreSummary = "W $whiteCount · B $blackCount",
                            onRestart = ::resetCheckers
                        )
                    }
                }
                "BLACK WINS" -> {
                    if (vsBot) {
                        topBar.reportLose(
                            subtitle = "The bot captured your forces.",
                            scoreSummary = "W $whiteCount · B $blackCount",
                            onRestart = ::resetCheckers
                        )
                    } else {
                        topBar.reportWin(
                            subtitle = "Black wins the 2-player match!",
                            scoreSummary = "W $whiteCount · B $blackCount",
                            onRestart = ::resetCheckers
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(board, whiteTurn, vsBot, outcome) {
        saveCheckersState(context, board, whiteTurn, vsBot, outcome)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { resetCheckers() }
        onDispose {
            topBar.levelChangeHandler = null
            saveCheckersState(context, board, whiteTurn, vsBot, outcome)
        }
    }

    LaunchedEffect(history.size, vsBot, whiteTurn, outcome, board) {
        val inProgress = board != initCheckersBoard() && outcome == null
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && outcome == null,
                onClick = {
                    val stepsBack = if (vsBot && whiteTurn && history.size >= 2) 2 else 1
                    if (history.size >= stepsBack) {
                        val (prevBoard, prevTurn) = history[history.size - stepsBack]
                        board = prevBoard
                        whiteTurn = prevTurn
                        history = history.dropLast(stepsBack)
                        selected = null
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
                    resetCheckers()
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Game",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Restart Checkers?",
                confirmMessage = "Reset all pieces back to starting positions?",
                confirmActionLabel = "Restart",
                onClick = ::resetCheckers
            )
        )
    }

    LaunchedEffect(board, whiteTurn, vsBot, outcome, topBar.level) {
        if (vsBot && !whiteTurn && outcome == null) {
            delay(360)
            val pick = when (topBar.level) {
                GameLevel.EASY -> legalAll.randomOrNull()
                GameLevel.MEDIUM -> legalAll.filter { it.jumpR >= 0 }.ifEmpty { legalAll }.randomOrNull()
                GameLevel.HARD -> legalAll.maxByOrNull { m ->
                    val after = applyCheckerMove(board, m)
                    val oppBestJump = allCheckerMoves(after, true).any { it.jumpR >= 0 }
                    var sc = if (m.jumpR >= 0) 20 else 0
                    if (m.tr == 7) sc += 15
                    if (!oppBestJump) sc += 10
                    sc + (0..3).random()
                }
            }
            if (pick != null) {
                history = (history + (board to whiteTurn)).takeLast(40)
                board = applyCheckerMove(board, pick)
                whiteTurn = true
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
            leftLabel = "WHITE",
            leftValue = "$whiteCount",
            centerLabel = "BLACK",
            centerValue = "$blackCount",
            rightLabel = "STATUS",
            rightValue = outcome ?: if (whiteTurn) "WHITE" else "BLACK",
            accent = if (outcome != null) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF2B2118))
                .padding(4.dp)
        ) {
            for (r in 0..7) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0..7) {
                        val ch = board[r * 8 + c]
                        val isDark = (r + c) % 2 == 1
                        val isSel = selected == (r to c)
                        val moveTarget = selectedMoves.firstOrNull { it.tr == r && it.tc == c }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(
                                    when {
                                        isSel -> Color(0xFF558B2F)
                                        isDark -> Color(0xFF4A3B31)
                                        else -> Color(0xFFD7C6A8)
                                    }
                                )
                                .clickable(enabled = outcome == null && (!vsBot || whiteTurn)) {
                                    if (moveTarget != null) {
                                        history = (history + (board to whiteTurn)).takeLast(40)
                                        board = applyCheckerMove(board, moveTarget)
                                        selected = null
                                        whiteTurn = !whiteTurn
                                    } else if (legalAll.any { it.fr == r && it.fc == c }) {
                                        selected = r to c
                                    } else {
                                        selected = null
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (moveTarget != null) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFAED581).copy(alpha = 0.8f))
                                )
                            }
                            if (ch != '.') {
                                val isW = ch == 'w' || ch == 'W'
                                val isK = ch == 'W' || ch == 'B'
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isW) Color(0xFFECEFF1) else Color(0xFF1E2226)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isK) {
                                        Text(
                                            "K",
                                            color = if (isW) Color(0xFFB45309) else Color(0xFFFFD54F),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. CAMP FOUR (Connect 4 vs Smart Bot or 2P)
// ---------------------------------------------------------------------------
private fun dropConnect4(board: List<Int>, col: Int, player: Int): Pair<List<Int>, Int>? {
    for (r in 5 downTo 0) {
        val idx = r * 7 + col
        if (board[idx] == 0) {
            return board.toMutableList().also { it[idx] = player } to r
        }
    }
    return null
}

private fun checkConnect4Winner(board: List<Int>): Int {
    val dirs = listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)
    for (r in 0..5) for (c in 0..6) {
        val p = board[r * 7 + c]
        if (p == 0) continue
        for ((dr, dc) in dirs) {
            var count = 1
            for (k in 1..3) {
                val nr = r + dr * k
                val nc = c + dc * k
                if (nr in 0..5 && nc in 0..6 && board[nr * 7 + nc] == p) count++ else break
            }
            if (count == 4) return p
        }
    }
    return if (board.none { it == 0 }) -1 else 0
}

private fun pickConnect4BotCol(board: List<Int>, level: GameLevel): Int {
    val valid = (0..6).filter { dropConnect4(board, it, 2) != null }
    if (level == GameLevel.EASY) {
        valid.firstOrNull { c -> checkConnect4Winner(dropConnect4(board, c, 2)!!.first) == 2 }?.let { return it }
        return valid.randomOrNull() ?: 3
    }
    valid.firstOrNull { c ->
        val next = dropConnect4(board, c, 2)!!.first
        checkConnect4Winner(next) == 2
    }?.let { return it }
    valid.firstOrNull { c ->
        val next = dropConnect4(board, c, 1)!!.first
        checkConnect4Winner(next) == 1
    }?.let { return it }
    if (level == GameLevel.HARD) {
        val safeCols = valid.filter { c ->
            val after = dropConnect4(board, c, 2)!!.first
            (0..6).none { oc ->
                val opp = dropConnect4(after, oc, 1)?.first
                opp != null && checkConnect4Winner(opp) == 1
            }
        }
        return (safeCols.ifEmpty { valid }).minByOrNull { abs(it - 3) } ?: 3
    }
    return valid.minByOrNull { abs(it - 3) } ?: 3
}

private data class Connect4Saved(
    val board: List<Int>,
    val p1Turn: Boolean,
    val vsBot: Boolean,
    val p1Wins: Int,
    val p2Wins: Int
)

private fun saveConnect4State(
    context: Context,
    board: List<Int>,
    p1Turn: Boolean,
    vsBot: Boolean,
    p1Wins: Int,
    p2Wins: Int,
    winner: Int
) {
    val resumable = winner == 0 && board.any { it != 0 }
    val obj = JSONObject()
        .putIntList("board", board)
        .put("p1Turn", p1Turn)
        .put("vsBot", vsBot)
        .put("p1Wins", p1Wins)
        .put("p2Wins", p2Wins)
    OfflineGameSaveStore.save(context, OfflineGameId.CONNECT_4, obj, resumable)
}

private fun loadConnect4State(context: Context): Connect4Saved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.CONNECT_4) ?: return null
    val board = obj.optIntList("board", expectedSize = 42) ?: return null
    return Connect4Saved(
        board = board,
        p1Turn = obj.optBoolean("p1Turn", true),
        vsBot = obj.optBoolean("vsBot", true),
        p1Wins = obj.optInt("p1Wins", 0).coerceAtLeast(0),
        p2Wins = obj.optInt("p2Wins", 0).coerceAtLeast(0)
    )
}

@Composable
fun Connect4GameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadConnect4State(context) }
    var board by remember { mutableStateOf(saved?.board ?: List(42) { 0 }) } // 0 empty, 1 amber, 2 teal
    var history by remember { mutableStateOf(listOf<Pair<List<Int>, Boolean>>()) }
    var p1Turn by remember { mutableStateOf(saved?.p1Turn ?: true) }
    var vsBot by remember { mutableStateOf(saved?.vsBot ?: true) }
    var p1Wins by remember { mutableIntStateOf(saved?.p1Wins ?: 0) }
    var p2Wins by remember { mutableIntStateOf(saved?.p2Wins ?: 0) }
    val winner = checkConnect4Winner(board)

    fun resetConnect4() {
        board = List(42) { 0 }
        history = emptyList()
        p1Turn = true
        topBar.clearOutcome()
    }

    LaunchedEffect(board, p1Turn, vsBot, p1Wins, p2Wins, winner) {
        saveConnect4State(context, board, p1Turn, vsBot, p1Wins, p2Wins, winner)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { resetConnect4() }
        onDispose {
            topBar.levelChangeHandler = null
            saveConnect4State(context, board, p1Turn, vsBot, p1Wins, p2Wins, winner)
        }
    }

    LaunchedEffect(history.size, vsBot, p1Turn, winner, board) {
        val inProgress = winner == 0 && board.any { it != 0 }
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && winner == 0,
                onClick = {
                    val stepsBack = if (vsBot && p1Turn && history.size >= 2) 2 else 1
                    if (history.size >= stepsBack) {
                        val (prevBoard, prevTurn) = history[history.size - stepsBack]
                        board = prevBoard
                        p1Turn = prevTurn
                        history = history.dropLast(stepsBack)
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
                confirmMessage = "Switching to ${if (vsBot) "2-Player" else "vs Bot"} will start a new round.",
                confirmActionLabel = "Switch",
                onClick = {
                    vsBot = !vsBot
                    resetConnect4()
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Round",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Start New Camp Four Round?",
                confirmMessage = "Clear the current board and start a fresh round?",
                confirmActionLabel = "New Round",
                onClick = ::resetConnect4
            )
        )
    }

    LaunchedEffect(board, p1Turn, vsBot, winner, topBar.level) {
        if (vsBot && !p1Turn && winner == 0) {
            delay(320)
            val col = pickConnect4BotCol(board, topBar.level)
            dropConnect4(board, col, 2)?.let { (next, _) ->
                history = (history + (board to p1Turn)).takeLast(42)
                board = next
                val w = checkConnect4Winner(next)
                if (w == 2) {
                    p2Wins++
                    topBar.reportLose(
                        subtitle = "The bot connected four discs!",
                        scoreSummary = "You $p1Wins · Bot $p2Wins",
                        onRestart = ::resetConnect4
                    )
                } else if (w == -1) {
                    topBar.reportDraw(
                        subtitle = "The grid is completely full.",
                        scoreSummary = "You $p1Wins · Bot $p2Wins",
                        onRestart = ::resetConnect4
                    )
                }
                p1Turn = true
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
            leftLabel = "AMBER",
            leftValue = "$p1Wins",
            centerLabel = if (vsBot) "BOT" else "TEAL",
            centerValue = "$p2Wins",
            rightLabel = "STATE",
            rightValue = when (winner) {
                1 -> "AMBER!"
                2 -> "TEAL!"
                -1 -> "DRAW"
                else -> if (p1Turn) "AMBER" else "TEAL"
            },
            accent = if (winner != 0) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF153243))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (r in 0..5) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0..6) {
                        val v = board[r * 7 + c]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(
                                    when (v) {
                                        1 -> Color(0xFFFFB74D)
                                        2 -> Color(0xFF4DD0E1)
                                        else -> Color(0xFF0C1C26)
                                    }
                                )
                                .clickable(enabled = winner == 0 && (!vsBot || p1Turn)) {
                                    val player = if (p1Turn) 1 else 2
                                    dropConnect4(board, c, player)?.let { (next, _) ->
                                        history = (history + (board to p1Turn)).takeLast(42)
                                        board = next
                                        val w = checkConnect4Winner(next)
                                        if (w == 1) {
                                            p1Wins++
                                            val isNew = if (vsBot) OfflineGameSaveStore.recordWin(context, OfflineGameId.CONNECT_4) else false
                                            topBar.reportWin(
                                                subtitle = "Amber connected four in a row!",
                                                scoreSummary = "Amber $p1Wins · ${if (vsBot) "Bot" else "Teal"} $p2Wins",
                                                isNewRecord = isNew,
                                                onRestart = ::resetConnect4
                                            )
                                        } else if (w == 2) {
                                            p2Wins++
                                            topBar.reportWin(
                                                subtitle = "Teal connected four in a row!",
                                                scoreSummary = "Amber $p1Wins · Teal $p2Wins",
                                                onRestart = ::resetConnect4
                                            )
                                        } else if (w == -1) {
                                            topBar.reportDraw(
                                                subtitle = "The grid is completely full.",
                                                scoreSummary = "Amber $p1Wins · ${if (vsBot) "Bot" else "Teal"} $p2Wins",
                                                onRestart = ::resetConnect4
                                            )
                                        }
                                        p1Turn = !p1Turn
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
// 3. TRAIL BLOCKS (Falling Blocks / Tetris-style)
// ---------------------------------------------------------------------------
private data class TetroShape(val cells: List<Pair<Int, Int>>, val color: Color)

private val TetroBank = listOf(
    TetroShape(listOf(0 to -1, 0 to 0, 0 to 1, 0 to 2), Color(0xFF4DD0E1)), // I
    TetroShape(listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1), Color(0xFFFFD54F)),  // O
    TetroShape(listOf(0 to -1, 0 to 0, 0 to 1, 1 to 0), Color(0xFFBA68C8)), // T
    TetroShape(listOf(0 to 0, 0 to 1, 1 to -1, 1 to 0), Color(0xFF81C784)), // S
    TetroShape(listOf(0 to -1, 0 to 0, 1 to 0, 1 to 1), Color(0xFFE57373)), // Z
    TetroShape(listOf(0 to -1, 0 to 0, 0 to 1, 1 to -1), Color(0xFFFFB74D)),// L
    TetroShape(listOf(0 to -1, 0 to 0, 0 to 1, 1 to 1), Color(0xFF64B5F6))  // J
)

private data class FallingBlocksSaved(
    val grid: List<Int>,
    val pieceIdx: Int,
    val pieceCells: List<Pair<Int, Int>>,
    val pieceR: Int,
    val pieceC: Int,
    val score: Int,
    val lines: Int,
    val gameOver: Boolean
)

private fun saveFallingBlocksState(
    context: Context,
    grid: List<Int>,
    pieceIdx: Int,
    pieceCells: List<Pair<Int, Int>>,
    pieceR: Int,
    pieceC: Int,
    score: Int,
    lines: Int,
    gameOver: Boolean
) {
    val resumable = !gameOver && (lines > 0 || score > 0 || grid.any { it != 0 } || pieceR > 0)
    val obj = JSONObject()
        .putIntList("grid", grid)
        .put("pieceIdx", pieceIdx)
        .put("pieceCells", pieceCells.joinToString(",") { "${it.first}:${it.second}" })
        .put("pieceR", pieceR)
        .put("pieceC", pieceC)
        .put("score", score)
        .put("lines", lines)
        .put("gameOver", gameOver)
    OfflineGameSaveStore.save(context, OfflineGameId.FALLING_BLOCKS, obj, resumable)
}

private fun loadFallingBlocksState(context: Context, gridSize: Int): FallingBlocksSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.FALLING_BLOCKS) ?: return null
    val grid = obj.optIntList("grid", expectedSize = gridSize) ?: return null
    val pieceIdx = obj.optInt("pieceIdx", 0).takeIf { it in TetroBank.indices } ?: return null
    val cellsRaw = obj.optString("pieceCells", "").takeIf { it.isNotEmpty() } ?: return null
    val cells = cellsRaw.split(',').mapNotNull { token ->
        val p = token.split(':')
        if (p.size != 2) return@mapNotNull null
        val dr = p[0].toIntOrNull() ?: return@mapNotNull null
        val dc = p[1].toIntOrNull() ?: return@mapNotNull null
        dr to dc
    }
    if (cells.isEmpty()) return null
    return FallingBlocksSaved(
        grid = grid,
        pieceIdx = pieceIdx,
        pieceCells = cells,
        pieceR = obj.optInt("pieceR", 0).coerceAtLeast(0),
        pieceC = obj.optInt("pieceC", 4).coerceIn(0, 9),
        score = obj.optInt("score", 0).coerceAtLeast(0),
        lines = obj.optInt("lines", 0).coerceAtLeast(0),
        gameOver = obj.optBoolean("gameOver", false)
    )
}

@Composable
fun FallingBlocksGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val rows = 16
    val cols = 10
    val baseSpeedMs = when (topBar.level) {
        GameLevel.EASY -> 680L
        GameLevel.MEDIUM -> 490L
        GameLevel.HARD -> 330L
    }
    val targetLines = when (topBar.level) {
        GameLevel.EASY -> 6
        GameLevel.MEDIUM -> 12
        GameLevel.HARD -> 20
    }
    val saved = remember { loadFallingBlocksState(context, rows * cols) }
    val hasActiveSaved = remember(saved) {
        saved != null && !saved.gameOver && (saved.lines > 0 || saved.score > 0 || saved.grid.any { it != 0 } || saved.pieceR > 0)
    }
    var grid by remember { mutableStateOf(saved?.grid ?: List(rows * cols) { 0 }) }
    var pieceIdx by remember { mutableIntStateOf(saved?.pieceIdx ?: TetroBank.indices.random()) }
    var pieceCells by remember { mutableStateOf(saved?.pieceCells ?: TetroBank[pieceIdx].cells) }
    var pieceR by remember { mutableIntStateOf(saved?.pieceR ?: 0) }
    var pieceC by remember { mutableIntStateOf(saved?.pieceC ?: 4) }
    var score by remember { mutableIntStateOf(saved?.score ?: 0) }
    var lines by remember { mutableIntStateOf(saved?.lines ?: 0) }
    var runStartBest by remember {
        mutableStateOf(OfflineGameSaveStore.loadRecord(context, OfflineGameId.FALLING_BLOCKS)?.bestValue ?: 0L)
    }
    var targetWon by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(!hasActiveSaved && !(saved?.gameOver ?: false)) }
    var gameOver by remember { mutableStateOf(saved?.gameOver ?: false) }

    LaunchedEffect(Unit) {
        if ((saved?.score ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.FALLING_BLOCKS,
                saved!!.score.toLong()
            ) { "Best $it" }
        }
    }

    LaunchedEffect(grid, pieceIdx, pieceCells, pieceR, pieceC, score, lines, gameOver) {
        saveFallingBlocksState(context, grid, pieceIdx, pieceCells, pieceR, pieceC, score, lines, gameOver)
    }

    fun restartRun() {
        grid = List(rows * cols) { 0 }
        score = 0
        lines = 0
        runStartBest = OfflineGameSaveStore.loadRecord(context, OfflineGameId.FALLING_BLOCKS)?.bestValue ?: 0L
        targetWon = false
        gameOver = false
        running = true
        pieceIdx = TetroBank.indices.random()
        pieceCells = TetroBank[pieceIdx].cells
        pieceR = 0
        pieceC = 4
        topBar.clearOutcome()
    }

    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { restartRun() }
        onDispose {
            topBar.levelChangeHandler = null
            saveFallingBlocksState(context, grid, pieceIdx, pieceCells, pieceR, pieceC, score, lines, gameOver)
        }
    }

    LaunchedEffect(running, gameOver) {
        topBar.actions = listOf(
            GameTopAction(
                id = "pause",
                label = if (gameOver) "Retry" else if (running) "Pause" else "Resume",
                icon = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                active = !running && !gameOver,
                onClick = { if (gameOver) restartRun() else running = !running }
            ),
            GameTopAction(
                id = "restart",
                label = "Restart",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Restart Trail Blocks?",
                confirmMessage = "Clear the current board and start from 0 points?",
                confirmActionLabel = "Restart",
                onClick = ::restartRun
            )
        )
    }

    fun canPlace(cells: List<Pair<Int, Int>>, r: Int, c: Int): Boolean =
        cells.all { (dr, dc) ->
            val nr = r + dr
            val nc = c + dc
            nr in 0 until rows && nc in 0 until cols && grid[nr * cols + nc] == 0
        }

    fun lockAndSpawn() {
        val next = grid.toMutableList()
        pieceCells.forEach { (dr, dc) ->
            val nr = pieceR + dr
            val nc = pieceC + dc
            if (nr in 0 until rows && nc in 0 until cols) next[nr * cols + nc] = pieceIdx + 1
        }
        val remaining = mutableListOf<List<Int>>()
        var cleared = 0
        for (r in 0 until rows) {
            val rowSlice = next.subList(r * cols, (r + 1) * cols)
            if (rowSlice.all { it != 0 }) cleared++ else remaining.add(rowSlice.toList())
        }
        val rebuilt = buildList {
            repeat(cleared) { repeat(cols) { add(0) } }
            remaining.forEach { addAll(it) }
        }
        grid = rebuilt
        if (cleared > 0) {
            lines += cleared
            score += cleared * cleared * 100
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.FALLING_BLOCKS,
                score.toLong()
            ) { "Best $it" }
            if (!targetWon && lines >= targetLines) {
                targetWon = true
                running = false
                topBar.reportWin(
                    subtitle = "You cleared the $targetLines-line goal!",
                    scoreSummary = "Score $score · $lines lines",
                    isNewRecord = score.toLong() > runStartBest,
                    recordLabel = "Best $score",
                    onRestart = ::restartRun
                )
            }
        }
        val nextIdx = TetroBank.indices.random()
        pieceIdx = nextIdx
        pieceCells = TetroBank[nextIdx].cells
        pieceR = 0
        pieceC = 4
        if (!canPlace(pieceCells, pieceR, pieceC)) {
            gameOver = true
            running = false
            topBar.reportLose(
                subtitle = "The block stack reached the top.",
                scoreSummary = "Score $score · $lines lines",
                isNewRecord = score.toLong() > runStartBest && score > 0,
                recordLabel = "Best $score",
                onRestart = ::restartRun
            )
        }
    }

    LaunchedEffect(running, gameOver, pieceR, pieceC, pieceCells, baseSpeedMs) {
        if (!running || gameOver) return@LaunchedEffect
        val speedMs = (baseSpeedMs - lines * 14L).coerceAtLeast(130L)
        delay(speedMs)
        if (canPlace(pieceCells, pieceR + 1, pieceC)) pieceR++ else lockAndSpawn()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "SCORE",
            leftValue = "$score",
            centerLabel = "LINES",
            centerValue = "$lines",
            rightLabel = "STATE",
            rightValue = if (gameOver) "OVER" else if (running) "PLAY" else "PAUSE",
            accent = if (gameOver) MaterialTheme.colorScheme.error else NomadTheme.colors.ok
        )

        val activeSet = remember(pieceCells, pieceR, pieceC) {
            pieceCells.map { (dr, dc) -> (pieceR + dr) to (pieceC + dc) }.toSet()
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(cols.toFloat() / rows.toFloat())
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E1713))
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (r in 0 until rows) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in 0 until cols) {
                        val v = grid[r * cols + c]
                        val color = when {
                            (r to c) in activeSet -> TetroBank[pieceIdx].color
                            v > 0 -> TetroBank[v - 1].color.copy(alpha = 0.85f)
                            else -> Color(0xFF1A2820)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(3.dp)).background(color))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BlockBtn(onClick = { if (!gameOver && canPlace(pieceCells, pieceR, pieceC - 1)) pieceC-- }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Left")
            }
            BlockBtn(onClick = {
                if (!gameOver) {
                    val rotated = pieceCells.map { (dr, dc) -> dc to -dr }
                    if (canPlace(rotated, pieceR, pieceC)) pieceCells = rotated
                }
            }) { Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate") }
            BlockBtn(onClick = {
                if (!gameOver) {
                    while (canPlace(pieceCells, pieceR + 1, pieceC)) pieceR++
                    lockAndSpawn()
                }
            }) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Drop") }
            BlockBtn(onClick = { if (!gameOver && canPlace(pieceCells, pieceR, pieceC + 1)) pieceC++ }) {
                Icon(Icons.Rounded.ArrowForward, contentDescription = "Right")
            }
        }
    }
}

@Composable
private fun BlockBtn(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(52.dp)
    ) { Box(contentAlignment = Alignment.Center) { content() } }
}

// ---------------------------------------------------------------------------
// 4. WORD SCOUT (Offline Survival & Craft Word Guess)
// ---------------------------------------------------------------------------
private val ScoutWordBank = listOf(
    "COMPASS" to "Magnetic navigation tool",
    "BOWLINE" to "Non-slip loop knot",
    "TARPAULIN" to "Waterproof shelter sheet",
    "TOURNIQUET" to "Stops severe limb bleeding",
    "KINDLING" to "Dry twigs that start a fire",
    "CARABINER" to "Locking climbing clip",
    "SHELTER" to "Protection from wind & rain",
    "BANDAGE" to "Dresses wounds cleanly",
    "PARACORD" to "Strong braided utility rope",
    "LANTERN" to "Portable camp light",
    "PURIFIER" to "Makes stream water safe",
    "ANTENNA" to "Radio signal receiver"
)

private data class WordScoutSaved(
    val entry: Pair<String, String>,
    val guessed: Set<Char>,
    val streak: Int
)

private fun saveWordScoutState(
    context: Context,
    word: String,
    guessed: Set<Char>,
    streak: Int,
    won: Boolean,
    lost: Boolean
) {
    val resumable = guessed.isNotEmpty() && !won && !lost
    val obj = JSONObject().apply {
        put("word", word)
        put("guessed", guessed.joinToString(""))
        put("streak", streak)
    }
    OfflineGameSaveStore.save(context, OfflineGameId.WORD_SCOUT, obj, resumable)
}

private fun loadWordScoutState(context: Context): WordScoutSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.WORD_SCOUT) ?: return null
    val word = obj.optString("word", "")
    val entry = ScoutWordBank.firstOrNull { it.first == word } ?: return null
    val guessed = obj.optString("guessed", "").filter { it in 'A'..'Z' }.toSet()
    val streak = obj.optInt("streak", 0).coerceAtLeast(0)
    return WordScoutSaved(entry = entry, guessed = guessed, streak = streak)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordScoutGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadWordScoutState(context) }
    var entry by remember { mutableStateOf(saved?.entry ?: ScoutWordBank.random()) }
    var guessed by remember { mutableStateOf(saved?.guessed ?: emptySet()) }
    var streak by remember { mutableIntStateOf(saved?.streak ?: 0) }
    val word = entry.first
    val wrong = guessed.count { it !in word }
    val maxWrong = when (topBar.level) {
        GameLevel.EASY -> 8
        GameLevel.MEDIUM -> 6
        GameLevel.HARD -> 4
    }
    val won = word.all { it in guessed }
    val lost = wrong >= maxWrong

    fun nextScoutWord() {
        entry = ScoutWordBank.filter { it.first != word }.random()
        guessed = emptySet()
        topBar.clearOutcome()
    }

    LaunchedEffect(Unit) {
        if ((saved?.streak ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.WORD_SCOUT,
                saved!!.streak.toLong()
            ) { "Streak $it" }
        }
    }

    LaunchedEffect(word, guessed, streak, won, lost) {
        saveWordScoutState(context, word, guessed, streak, won, lost)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { nextScoutWord() }
        onDispose {
            topBar.levelChangeHandler = null
            saveWordScoutState(context, word, guessed, streak, won, lost)
        }
    }

    LaunchedEffect(won, lost, word) {
        topBar.actions = listOf(
            GameTopAction(
                id = "restart",
                label = if (won || lost) "Next Word" else "New Word",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = !won && !lost,
                confirmTitle = "Skip Current Word?",
                confirmMessage = "Deal a new survival word? Guessed letters will reset.",
                confirmActionLabel = "New Word",
                onClick = ::nextScoutWord
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "LIVES",
            leftValue = "${(maxWrong - wrong).coerceAtLeast(0)}/$maxWrong",
            centerLabel = "STREAK",
            centerValue = "$streak",
            rightLabel = "STATE",
            rightValue = when {
                won -> "SOLVED"
                lost -> "FAILED"
                else -> "GUESS"
            },
            accent = when {
                won -> NomadTheme.colors.ok
                lost -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Hint: ${entry.second}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = word.map { if (it in guessed || lost) it else '_' }.joinToString(" "),
                    fontFamily = MonoFontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (lost) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ('A'..'Z').forEach { ch ->
                val used = ch in guessed
                val hit = used && ch in word
                Surface(
                    onClick = {
                        if (!used && !won && !lost) {
                            val next = guessed + ch
                            guessed = next
                            if (word.all { it in next }) {
                                streak++
                                val isNew = OfflineGameSaveStore.recordBestHigh(
                                    context,
                                    OfflineGameId.WORD_SCOUT,
                                    streak.toLong()
                                ) { "Streak $it" }
                                topBar.reportWin(
                                    subtitle = "Solved \"$word\"!",
                                    scoreSummary = "Streak $streak",
                                    isNewRecord = isNew,
                                    recordLabel = "Streak $streak",
                                    onRestart = ::nextScoutWord
                                )
                            } else if (next.count { it !in word } >= maxWrong) {
                                val prevStreak = streak
                                streak = 0
                                topBar.reportLose(
                                    subtitle = "The word was \"$word\".",
                                    scoreSummary = "Streak $prevStreak",
                                    onRestart = ::nextScoutWord
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        hit -> NomadTheme.colors.okContainer
                        used -> MaterialTheme.colorScheme.surfaceContainerLow
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            ch.toString(),
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                hit -> NomadTheme.colors.ok
                                used -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}
