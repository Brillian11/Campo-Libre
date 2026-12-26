package com.example.core

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoFontFamily

/**
 * Pure-Kotlin ISO/IEC 18004 Byte-mode QR code encoder (Versions 1..6, Error Correction Level M).
 * Supports up to 106 UTF-8 bytes without external dependencies, ideal for LAN URLs such as
 * http://192.168.43.1:8765.
 */
object NomadQrEncoder {

    data class QrMatrix(val size: Int, val modules: BooleanArray) {
        operator fun get(r: Int, c: Int): Boolean = modules[r * size + c]
    }

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val blockDataCounts: IntArray,
        val alignmentCenters: IntArray
    ) {
        val dataCapacityBytes: Int get() = blockDataCounts.sum() - 2
    }

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 26, 10, intArrayOf(16), intArrayOf()),
        VersionSpec(2, 25, 44, 16, intArrayOf(28), intArrayOf(6, 18)),
        VersionSpec(3, 29, 70, 26, intArrayOf(44), intArrayOf(6, 22)),
        VersionSpec(4, 33, 100, 18, intArrayOf(32, 32), intArrayOf(6, 26)),
        VersionSpec(5, 37, 134, 24, intArrayOf(43, 43), intArrayOf(6, 30)),
        VersionSpec(6, 41, 172, 16, intArrayOf(27, 27, 27, 27), intArrayOf(6, 34))
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun buildRsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val factor = intArrayOf(1, GF_EXP[i])
            val next = IntArray(poly.size + 1)
            for (p in poly.indices) {
                for (q in factor.indices) {
                    next[p + q] = next[p + q] xor gfMul(poly[p], factor[q])
                }
            }
            poly = next
        }
        return poly
    }

    private fun computeReedSolomonEc(data: IntArray, ecLen: Int): IntArray {
        val gen = buildRsGenerator(ecLen)
        val rem = IntArray(data.size + ecLen)
        data.copyInto(rem)
        for (i in data.indices) {
            val coef = rem[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    rem[i + j] = rem[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return rem.copyOfRange(data.size, rem.size)
    }

    fun encode(text: String): QrMatrix? {
        val payload = text.toByteArray(Charsets.UTF_8)
        val spec = VERSIONS.firstOrNull { payload.size <= it.dataCapacityBytes } ?: return null

        val totalDataCodewords = spec.blockDataCounts.sum()
        val bits = ArrayList<Int>(totalDataCodewords * 8)

        fun appendBits(value: Int, bitCount: Int) {
            for (b in bitCount - 1 downTo 0) {
                bits.add((value ushr b) and 1)
            }
        }

        // Byte mode indicator (0100) + 8-bit character count (Versions 1..9)
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        for (b in payload) appendBits(b.toInt() and 0xFF, 8)

        // Terminator & byte padding
        val maxBits = totalDataCodewords * 8
        val termBits = minOf(4, maxBits - bits.size)
        repeat(termBits) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val dataCodewords = IntArray(totalDataCodewords)
        var cwIdx = 0
        var bi = 0
        while (bi < bits.size && cwIdx < totalDataCodewords) {
            var v = 0
            for (k in 0 until 8) v = (v shl 1) or bits[bi + k]
            dataCodewords[cwIdx++] = v
            bi += 8
        }
        var padToggle = false
        while (cwIdx < totalDataCodewords) {
            dataCodewords[cwIdx++] = if (padToggle) 0x11 else 0xEC
            padToggle = !padToggle
        }

        // Split into RS blocks and interleave data + EC codewords
        val blocksData = ArrayList<IntArray>(spec.blockDataCounts.size)
        val blocksEc = ArrayList<IntArray>(spec.blockDataCounts.size)
        var offset = 0
        for (count in spec.blockDataCounts) {
            val block = dataCodewords.copyOfRange(offset, offset + count)
            blocksData.add(block)
            blocksEc.add(computeReedSolomonEc(block, spec.ecCodewordsPerBlock))
            offset += count
        }

        val finalCodewords = ArrayList<Int>(spec.totalCodewords)
        val maxDataBlockLen = spec.blockDataCounts.max()
        for (i in 0 until maxDataBlockLen) {
            for (b in blocksData) if (i < b.size) finalCodewords.add(b[i])
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (ec in blocksEc) if (i < ec.size) finalCodewords.add(ec[i])
        }

        val finalBits = BooleanArray(finalCodewords.size * 8 + 7) // includes up to 7 remainder zeros for v2..v6
        for (i in finalCodewords.indices) {
            val cw = finalCodewords[i]
            for (bit in 0 until 8) {
                finalBits[i * 8 + bit] = ((cw ushr (7 - bit)) and 1) != 0
            }
        }

        // Build base matrix with function patterns
        val n = spec.size
        val base = BooleanArray(n * n)
        val isFunction = BooleanArray(n * n)

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                val idx = r * n + c
                base[idx] = dark
                isFunction[idx] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val dark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)
                        )
                    setFunc(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (i in 8 until n - 8) {
            val dark = (i % 2) == 0
            setFunc(6, i, dark)
            setFunc(i, 6, dark)
        }

        // Alignment patterns (do not overlap finder patterns)
        for (rCenter in spec.alignmentCenters) {
            for (cCenter in spec.alignmentCenters) {
                val overlapsFinder =
                    (rCenter < 9 && cCenter < 9) ||
                        (rCenter < 9 && cCenter > n - 10) ||
                        (rCenter > n - 10 && cCenter < 9)
                if (overlapsFinder) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFunc(rCenter + dr, cCenter + dc, dist != 1)
                    }
                }
            }
        }

        // Reserve format info strips & dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) setFunc(8, n - 1 - i, false)
        for (i in 0..6) setFunc(n - 1 - i, 8, false)
        setFunc(n - 8, 8, true) // Dark module (4*version + 9, 8)

        // Place data bits in zig-zag order
        val unmasked = base.copyOf()
        var bitPtr = 0
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // skip timing column
            for (step in 0 until n) {
                val r = if (upward) n - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    val idx = r * n + c
                    if (!isFunction[idx]) {
                        unmasked[idx] = if (bitPtr < finalBits.size) finalBits[bitPtr++] else false
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Try all 8 masks and pick the lowest penalty
        var bestMatrix = unmasked
        var bestScore = Int.MAX_VALUE
        for (maskId in 0..7) {
            val candidate = unmasked.copyOf()
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val idx = r * n + c
                    if (!isFunction[idx] && isMaskInverted(maskId, r, c)) {
                        candidate[idx] = !candidate[idx]
                    }
                }
            }
            applyFormatBits(candidate, n, ecBits = 0b00, maskId = maskId)
            val score = penaltyScore(candidate, n)
            if (score < bestScore) {
                bestScore = score
                bestMatrix = candidate
            }
        }
        return QrMatrix(n, bestMatrix)
    }

    private fun isMaskInverted(maskId: Int, r: Int, c: Int): Boolean = when (maskId) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> ((r / 2) + (c / 3)) % 2 == 0
        5 -> ((r * c) % 2) + ((r * c) % 3) == 0
        6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
        7 -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
        else -> false
    }

    private fun applyFormatBits(m: BooleanArray, n: Int, ecBits: Int, maskId: Int) {
        val data = (ecBits shl 3) or maskId
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // Copy 1 around top-left finder
        for (i in 0..5) m[8 * n + i] = ((bits ushr (14 - i)) and 1) != 0
        m[8 * n + 7] = ((bits ushr 8) and 1) != 0
        m[8 * n + 8] = ((bits ushr 7) and 1) != 0
        m[7 * n + 8] = ((bits ushr 6) and 1) != 0
        for (i in 9..14) m[(14 - i) * n + 8] = ((bits ushr (14 - i)) and 1) != 0

        // Copy 2 around bottom-left and top-right finders
        for (i in 0..6) m[(n - 1 - i) * n + 8] = ((bits ushr (14 - i)) and 1) != 0
        for (i in 7..14) m[8 * n + (n - 15 + i)] = ((bits ushr (14 - i)) and 1) != 0
    }

    private fun penaltyScore(m: BooleanArray, n: Int): Int {
        var score = 0
        // Horizontal and vertical runs >= 5
        for (r in 0 until n) {
            var runLen = 1
            var prev = m[r * n]
            for (c in 1 until n) {
                val cur = m[r * n + c]
                if (cur == prev) runLen++ else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    prev = cur
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (c in 0 until n) {
            var runLen = 1
            var prev = m[c]
            for (r in 1 until n) {
                val cur = m[r * n + c]
                if (cur == prev) runLen++ else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    prev = cur
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        // 2x2 blocks
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val v = m[r * n + c]
                if (v == m[r * n + c + 1] && v == m[(r + 1) * n + c] && v == m[(r + 1) * n + c + 1]) {
                    score += 3
                }
            }
        }
        return score
    }
}

@Composable
fun QrCodeCanvas(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 152.dp
) {
    val matrix = remember(content) { NomadQrEncoder.encode(content) }
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (matrix == null) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.QrCode2,
                    contentDescription = "QR unavailable for long URL",
                    tint = Color.Black
                )
            }
        } else {
            Canvas(modifier = Modifier.size(size).padding(10.dp)) {
                val quiet = 2
                val totalModules = matrix.size + quiet * 2
                val cell = kotlin.math.min(this.size.width, this.size.height) / totalModules
                for (r in 0 until matrix.size) {
                    for (c in 0 until matrix.size) {
                        if (matrix[r, c]) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset((c + quiet) * cell, (r + quiet) * cell),
                                size = Size(cell + 0.5f, cell + 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ServerQrPairingRow(
    serverUrl: String,
    onExpandQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpandQr)
            .testTag("server_qr_card"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QrCodeCanvas(content = serverUrl, size = 84.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Scan to open in browser",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = serverUrl,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Tap QR to enlarge for another phone or laptop on this Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
