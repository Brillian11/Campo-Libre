package com.example.ui.store

import android.content.Context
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.ui.theme.NomadTheme
import org.json.JSONArray
import org.json.JSONObject

private data class MahjongTileFace(
    val id: String,
    val glyph: String,
    val sub: String,
    val color: Color
)

private val MahjongFaceBank = listOf(
    MahjongTileFace("b1", "竹", "1", Color(0xFF2E7D32)),
    MahjongTileFace("b2", "竹", "2", Color(0xFF388E3C)),
    MahjongTileFace("b3", "竹", "3", Color(0xFF1B5E20)),
    MahjongTileFace("c1", "●", "1", Color(0xFF1565C0)),
    MahjongTileFace("c2", "◎", "2", Color(0xFF0277BD)),
    MahjongTileFace("c3", "◉", "3", Color(0xFF00838F)),
    MahjongTileFace("w1", "萬", "1", Color(0xFFC62828)),
    MahjongTileFace("w2", "萬", "2", Color(0xFFD84315)),
    MahjongTileFace("w3", "萬", "3", Color(0xFFAD1457)),
    MahjongTileFace("d1", "中", "R", Color(0xFFB71C1C)),
    MahjongTileFace("d2", "發", "G", Color(0xFF2E7D32)),
    MahjongTileFace("d3", "白", "W", Color(0xFF455A64)),
    MahjongTileFace("e1", "東", "E", Color(0xFF4E342E)),
    MahjongTileFace("e2", "南", "S", Color(0xFF6D4C41)),
    MahjongTileFace("e3", "西", "W", Color(0xFF5D4037)),
    MahjongTileFace("e4", "北", "N", Color(0xFF37474F)),
    MahjongTileFace("f1", "梅", "F", Color(0xFF6A1B9A)),
    MahjongTileFace("f2", "蘭", "F", Color(0xFF00695C))
)

private data class MahjongSlot(val r: Int, val c: Int, val z: Int)

private data class MahjongTileInstance(
    val uid: Int,
    val slot: MahjongSlot,
    val face: MahjongTileFace
)

// 3-tier pyramid layouts scaling smoothly by level:
// EASY: 24 tiles (12 pairs), MEDIUM: 36 tiles (18 pairs), HARD: 48 tiles (24 pairs)
private fun mahjongLayoutSlots(level: GameLevel): List<MahjongSlot> = when (level) {
    GameLevel.EASY -> buildList {
        // Layer 0: 4x4 = 16 tiles
        for (r in 1..4) for (c in 1..4) add(MahjongSlot(r, c, 0))
        // Layer 1: 2x4 = 8 tiles (total 24 = 12 pairs)
        for (r in 1..2) for (c in 1..4) add(MahjongSlot(r, c, 1))
    }
    GameLevel.MEDIUM -> buildList {
        // Layer 0: 26 tiles (6x5 minus 4 corners)
        for (r in 0..4) for (c in 0..5) {
            if ((r == 0 || r == 4) && (c == 0 || c == 5)) continue
            add(MahjongSlot(r, c, 0))
        }
        // Layer 1: 2x4 = 8 tiles
        for (r in 1..2) for (c in 1..4) add(MahjongSlot(r, c, 1))
        // Layer 2: 2 tiles (total 36 = 18 pairs)
        add(MahjongSlot(1, 2, 2))
        add(MahjongSlot(1, 3, 2))
    }
    GameLevel.HARD -> buildList {
        // Layer 0 (bottom): 26 tiles (6x5 minus 4 corners)
        for (r in 0..4) for (c in 0..5) {
            if ((r == 0 || r == 4) && (c == 0 || c == 5)) continue
            add(MahjongSlot(r, c, 0))
        }
        // Layer 1 (middle): 4x4 = 16 tiles
        for (r in 0..3) for (c in 1..4) add(MahjongSlot(r, c, 1))
        // Layer 2 (top): 2x3 = 6 tiles (total 48 = 24 pairs)
        for (r in 1..2) for (c in 2..4) add(MahjongSlot(r, c, 2))
    }
}

private fun generateMahjongBoard(level: GameLevel = GameLevel.HARD): List<MahjongTileInstance> {
    val slots = mahjongLayoutSlots(level)
    val pairCount = slots.size / 2
    val faces = buildList {
        var idx = 0
        repeat(pairCount) {
            val f = MahjongFaceBank[idx % MahjongFaceBank.size]
            add(f); add(f)
            idx++
        }
    }.shuffled()
    return slots.mapIndexed { idx, slot -> MahjongTileInstance(idx, slot, faces[idx]) }
}

private fun isTileFree(tile: MahjongTileInstance, all: List<MahjongTileInstance>): Boolean {
    val s = tile.slot
    // Covered by any tile directly above
    val covered = all.any { other ->
        other.slot.z == s.z + 1 &&
            other.slot.r == s.r &&
            other.slot.c == s.c
    }
    if (covered) return false
    // Blocked on both left AND right on the same layer
    val leftBlocked = all.any { it.slot.z == s.z && it.slot.r == s.r && it.slot.c == s.c - 1 }
    val rightBlocked = all.any { it.slot.z == s.z && it.slot.r == s.r && it.slot.c == s.c + 1 }
    return !leftBlocked || !rightBlocked
}

private fun findHintPair(tiles: List<MahjongTileInstance>): Pair<Int, Int>? {
    val free = tiles.filter { isTileFree(it, tiles) }
    for (i in free.indices) {
        for (j in i + 1 until free.size) {
            if (free[i].face.id == free[j].face.id) {
                return free[i].uid to free[j].uid
            }
        }
    }
    return null
}

private val MahjongFaceById = MahjongFaceBank.associateBy { it.id }

private fun saveMahjongState(context: Context, tiles: List<MahjongTileInstance>, initialCount: Int) {
    val arr = JSONArray().apply {
        tiles.forEach { t -> put("${t.uid}:${t.slot.r}:${t.slot.c}:${t.slot.z}:${t.face.id}") }
    }
    val obj = JSONObject()
        .put("tiles", arr)
        .put("initialCount", initialCount)
    val resumable = tiles.size in 1 until initialCount
    OfflineGameSaveStore.save(context, OfflineGameId.MAHJONG, obj, resumable)
}

private data class MahjongSaved(val tiles: List<MahjongTileInstance>, val initialCount: Int)

private fun loadMahjongState(context: Context): MahjongSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.MAHJONG) ?: return null
    val arr = obj.optJSONArray("tiles") ?: return null
    return runCatching {
        val out = ArrayList<MahjongTileInstance>(arr.length())
        for (i in 0 until arr.length()) {
            val parts = arr.optString(i, "").split(':')
            if (parts.size != 5) return null
            val uid = parts[0].toIntOrNull() ?: return null
            val r = parts[1].toIntOrNull() ?: return null
            val c = parts[2].toIntOrNull() ?: return null
            val z = parts[3].toIntOrNull() ?: return null
            val face = MahjongFaceById[parts[4]] ?: return null
            out.add(MahjongTileInstance(uid = uid, slot = MahjongSlot(r, c, z), face = face))
        }
        if (out.size % 2 != 0) return null
        val initialCount = obj.optInt("initialCount", out.size).coerceAtLeast(out.size)
        MahjongSaved(out, initialCount)
    }.getOrNull()
}

@Composable
fun MahjongGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadMahjongState(context) }
    var initialCount by remember { mutableStateOf(saved?.initialCount ?: mahjongLayoutSlots(topBar.level).size) }
    var tiles by remember { mutableStateOf(saved?.tiles ?: generateMahjongBoard(topBar.level)) }
    var history by remember { mutableStateOf(listOf<List<MahjongTileInstance>>()) }
    var selectedUid by remember { mutableStateOf<Int?>(null) }
    var hintPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var loseReported by remember { mutableStateOf(false) }

    val freeSet = remember(tiles) {
        tiles.filter { isTileFree(it, tiles) }.map { it.uid }.toSet()
    }
    val hasMoves = remember(tiles) { findHintPair(tiles) != null }
    val won = tiles.isEmpty()

    fun resetMahjong(targetLevel: GameLevel = topBar.level) {
        val board = generateMahjongBoard(targetLevel)
        initialCount = board.size
        tiles = board
        history = emptyList()
        selectedUid = null
        hintPair = null
        loseReported = false
        topBar.clearOutcome()
    }

    LaunchedEffect(hasMoves, tiles.size) {
        if (!hasMoves && tiles.isNotEmpty() && !loseReported) {
            loseReported = true
            topBar.reportLose(
                subtitle = "No matching free pairs left (${tiles.size} tiles remaining).",
                scoreSummary = "Cleared ${initialCount - tiles.size}/$initialCount tiles",
                onRestart = { resetMahjong(topBar.level) }
            )
        } else if (hasMoves) {
            loseReported = false
        }
    }

    LaunchedEffect(tiles, initialCount) {
        saveMahjongState(context, tiles, initialCount)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { nextLevel ->
            OfflineGameSaveStore.saveLevel(context, OfflineGameId.MAHJONG, nextLevel)
            resetMahjong(nextLevel)
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveMahjongState(context, tiles, initialCount)
        }
    }

    LaunchedEffect(tiles, history.size, topBar.level) {
        topBar.actions = listOf(
            GameTopAction(
                id = "hint",
                label = "Hint",
                icon = Icons.Rounded.Lightbulb,
                enabled = tiles.isNotEmpty(),
                onClick = { hintPair = findHintPair(tiles) }
            ),
            GameTopAction(
                id = "mix",
                label = "Mix",
                icon = Icons.Rounded.Shuffle,
                enabled = tiles.isNotEmpty(),
                onClick = {
                    val shuffledFaces = tiles.map { it.face }.shuffled()
                    tiles = tiles.mapIndexed { idx, t -> t.copy(face = shuffledFaces[idx]) }
                    selectedUid = null
                    hintPair = null
                    loseReported = false
                    topBar.clearOutcome()
                }
            ),
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty(),
                onClick = {
                    if (history.isNotEmpty()) {
                        tiles = history.last()
                        history = history.dropLast(1)
                        selectedUid = null
                        hintPair = null
                        loseReported = false
                        topBar.clearOutcome()
                    }
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Board",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Start New Mahjong Board?",
                confirmMessage = "Shuffle and deal a new ${mahjongLayoutSlots(topBar.level).size}-tile board?",
                confirmActionLabel = "New Board",
                onClick = { resetMahjong(topBar.level) }
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF102820))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "TILES",
            leftValue = "${tiles.size}",
            centerLabel = "PAIRS",
            centerValue = "${tiles.size / 2}",
            rightLabel = "STATUS",
            rightValue = when {
                won -> "CLEARED!"
                !hasMoves -> "NO MOVES"
                else -> "MATCH"
            },
            accent = when {
                won -> NomadTheme.colors.ok
                !hasMoves -> NomadTheme.colors.warn
                else -> MaterialTheme.colorScheme.primary
            }
        )

        // 3D-layered pyramid board
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A1D17))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (won) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Board Cleared!", style = MaterialTheme.typography.headlineSmall, color = NomadTheme.colors.ok)
                    Text(
                        "Tap New Board in the top bar to play again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Render layer by layer from z=0 to z=2
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(6f / 5.4f)
                ) {
                    for (layer in 0..2) {
                        val layerTiles = tiles.filter { it.slot.z == layer }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .offset(x = (-layer * 3).dp, y = (-layer * 4).dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            for (r in 0..4) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    for (c in 0..5) {
                                        val tile = layerTiles.firstOrNull { it.slot.r == r && it.slot.c == c }
                                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                            if (tile != null) {
                                                val free = tile.uid in freeSet
                                                val isSel = selectedUid == tile.uid
                                                val isHint = hintPair?.first == tile.uid || hintPair?.second == tile.uid
                                                MahjongTileView(
                                                    face = tile.face,
                                                    layer = layer,
                                                    isFree = free,
                                                    isSelected = isSel,
                                                    isHint = isHint,
                                                    onClick = {
                                                        if (!free) return@MahjongTileView
                                                        hintPair = null
                                                        val prevUid = selectedUid
                                                        if (prevUid == tile.uid) {
                                                            selectedUid = null
                                                        } else if (prevUid != null) {
                                                            val prev = tiles.firstOrNull { it.uid == prevUid }
                                                            if (prev != null && prev.face.id == tile.face.id) {
                                                                history = history + listOf(tiles)
                                                                val nextTiles = tiles.filter { it.uid != prev.uid && it.uid != tile.uid }
                                                                tiles = nextTiles
                                                                selectedUid = null
                                                                if (nextTiles.isEmpty()) {
                                                                    val isNew = OfflineGameSaveStore.recordWin(
                                                                        context,
                                                                        OfflineGameId.MAHJONG
                                                                    ) { w, _ ->
                                                                        if (w == 1) "1 cleared" else "$w cleared"
                                                                    }
                                                                    val rec = OfflineGameSaveStore.getRecordLabel(context, OfflineGameId.MAHJONG).orEmpty()
                                                                    topBar.reportWin(
                                                                        subtitle = "Cleared all $initialCount tiles on ${topBar.level.label}!",
                                                                        scoreSummary = "${initialCount / 2} pairs matched",
                                                                        isNewRecord = isNew,
                                                                        recordLabel = rec,
                                                                        onRestart = { resetMahjong(topBar.level) }
                                                                    )
                                                                }
                                                            } else {
                                                                selectedUid = tile.uid
                                                            }
                                                        } else {
                                                            selectedUid = tile.uid
                                                        }
                                                    }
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
    }
}

@Composable
private fun MahjongTileView(
    face: MahjongTileFace,
    layer: Int,
    isFree: Boolean,
    isSelected: Boolean,
    isHint: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        isSelected -> Color(0xFFFFF59D)
        isHint -> Color(0xFFC8E6C9)
        isFree -> when (layer) {
            2 -> Color(0xFFFFFBF2)
            1 -> Color(0xFFF3ECDC)
            else -> Color(0xFFE6DCC8)
        }
        else -> Color(0xFF9EA59E)
    }
    val borderColor = when {
        isSelected -> Color(0xFFF57F17)
        isHint -> Color(0xFF2E7D32)
        else -> Color(0xFF455A64)
    }
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = isFree, onClick = onClick),
        shape = RoundedCornerShape(7.dp),
        color = bg,
        border = BorderStroke(if (isSelected || isHint) 2.5.dp else 1.dp, borderColor),
        shadowElevation = (2 + layer * 2).dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = face.glyph,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isFree) face.color else face.color.copy(alpha = 0.45f),
                    lineHeight = 20.sp
                )
                Text(
                    text = face.sub,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isFree) Color(0xFF37474F) else Color(0xFF455A64).copy(alpha = 0.5f),
                    lineHeight = 10.sp
                )
            }
        }
    }
}
