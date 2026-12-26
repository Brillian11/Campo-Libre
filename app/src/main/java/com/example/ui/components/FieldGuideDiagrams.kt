package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

data class FieldFigureSpec(
    val key: String,
    val title: String,
    val legend: String,
    @DrawableRes val drawableRes: Int? = null
)

object FieldGuideDiagramRegistry {

    private val specs: Map<String, FieldFigureSpec> = listOf(
        FieldFigureSpec(
            key = "firstaid_triage_plate",
            title = "Plate 1 · CPR, Pressure Bandage & Windlass Tourniquet",
            legend = "Center heel of hands on lower sternum; pack deep bleeds before direct pressure; apply tourniquet high and tight until bright bleeding stops.",
            drawableRes = R.drawable.img_guide_firstaid_1797910250030
        ),
        FieldFigureSpec(
            key = "firstaid_cpr_rhythm",
            title = "Schematic 1A · CPR Compression Cadence & Airway",
            legend = "Maintain 100–120 compressions per minute at 5–6 cm depth allowing full chest recoil. Place breathing unconscious casualties in side recovery position.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "firstaid_hypothermia_wrap",
            title = "Schematic 1B · Hypothermia Vapor-Barrier Burrito Wrap",
            legend = "Isolate patient from cold ground with foam pad, dry loft layers, waterproof vapor barrier, and core-only warm packs.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "shelter_fire_plate",
            title = "Plate 2 · Debris A-Frame, Tarp Ridgeline & Ferro Fire",
            legend = "Build 60 cm+ dry leaf shell over a sturdy ridge pole and raised bough bed; ignite dry fibrous tinder under teepee kindling with a ferrocerium rod.",
            drawableRes = R.drawable.img_guide_shelter_fire_1797910251771
        ),
        FieldFigureSpec(
            key = "shelter_thermal_profile",
            title = "Schematic 2A · Shelter Heat Retention & Log Reflector",
            legend = "Stack green logs behind the fire to bounce infrared heat back into your sheltered sleeping platform while venting smoke downwind.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "water_food_plate",
            title = "Plate 3 · Bio-Sand Filter, Rolling Boil & Solar Bag",
            legend = "Always pre-filter cloudy water through charcoal/sand/cloth before disinfecting via 1–3 minute rolling boil; collect dew via solar transpiration.",
            drawableRes = R.drawable.img_guide_water_food_1797910252632
        ),
        FieldFigureSpec(
            key = "water_edibility_flow",
            title = "Schematic 3A · Universal Wild Plant Edibility Sequence",
            legend = "Test one isolated plant part across 24 hours: skin -> lip -> tongue -> chew -> small swallow wait. Reject milky sap, umbrellas, or mushrooms.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "knots_rope_plate",
            title = "Plate 4 · Bowline, Figure-Eight, Clove Hitch & Prusik",
            legend = "Use Bowline or Figure-Eight follow-through for non-slipping rescue loops, Clove Hitch for quick timber anchors, and Prusik coils to grip standing lines.",
            drawableRes = R.drawable.img_guide_knots_rope_1797910251970
        ),
        FieldFigureSpec(
            key = "knots_tautline_rigging",
            title = "Schematic 4A · Taut-Line Guyline Hitch Geometry",
            legend = "Wrap two coils inside the loop and one locking half-hitch outside; slide knot toward stake to tension shelter corners cleanly.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "solar_comms_plate",
            title = "Plate 5 · Solar Charge Rig, Signal Mirror & Ground SOS",
            legend = "Wire panel through charge controller before connecting loads; aim flash reflection through V-fingers; build high-contrast 6:1 rock ground signals.",
            drawableRes = R.drawable.img_guide_solar_comms_1797910253819
        ),
        FieldFigureSpec(
            key = "comms_morse_sos",
            title = "Schematic 5A · Morse SOS Timing & ICAO Air Signals",
            legend = "Send three short dots, three long dashes, three short dots; lay 'V' for assistance, 'X' for medical emergency, and arrows showing travel bearing.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "nav_topo_contours",
            title = "Schematic 6A · Topographic Contours & Declination",
            legend = "Closely spaced contour rings mean steep cliffs or slopes; closed summit loops rise inward. Always match True North map lines to Magnetic declination.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "nav_weather_clouds",
            title = "Schematic 6B · Cloud Warning Ladder & Storm Safety",
            legend = "Lowering overcast decks precede fronts by 12–24 hours; cumulonimbus anvils signal lightning/squalls—descend ridges before thunder lags under 30s.",
            drawableRes = null
        ),
        FieldFigureSpec(
            key = "nav_solar_celestial",
            title = "Schematic 6C · Shadow-Stick East/West & Polaris True North",
            legend = "Mark shadow tip, wait 15 minutes, mark second tip: the line runs West-to-East. At night follow Big Dipper outer cup stars 5x straight to Polaris.",
            drawableRes = null
        )
    ).associateBy { it.key }

    private val base64ThumbCache = ConcurrentHashMap<Int, String>()
    private val jpegBytesCache = ConcurrentHashMap<Int, ByteArray>()

    fun resolve(key: String): FieldFigureSpec? = specs[key]

    fun getAssetBytes(context: Context, key: String, isDark: Boolean): Pair<String, ByteArray>? {
        val spec = resolve(key) ?: return null
        if (spec.drawableRes != null) {
            val jpeg = encodeWebDrawableBytes(context, spec.drawableRes)
            if (jpeg != null) return "image/jpeg" to jpeg
        }
        val svg = buildVectorWebSvg(key, isDark)
        return "image/svg+xml; charset=utf-8" to svg.toByteArray(Charsets.UTF_8)
    }

    fun getWebFigureHtml(context: Context, key: String, caption: String, isDark: Boolean): String {
        val spec = resolve(key) ?: return ""
        val displayTitle = caption.ifBlank { spec.title }
        val border = if (isDark) "#28322F" else "#D9D0BE"
        val cardBg = if (isDark) "#161D1B" else "#F2ECE0"
        val muted = if (isDark) "#ABA99E" else "#4F5955"
        val accent = if (isDark) "#E89D3C" else "#A8640E"

        val mediaBlock = if (spec.drawableRes != null) {
            val b64 = encodeWebDrawableBase64(context, spec.drawableRes)
            if (b64 != null) {
                """<img src="data:image/jpeg;base64,$b64" alt="${escapeHtmlAttr(displayTitle)}" style="width:100%;height:auto;border-radius:8px;display:block;" />"""
            } else {
                buildVectorWebSvg(key, isDark)
            }
        } else {
            buildVectorWebSvg(key, isDark)
        }

        return """
            <figure style="margin:14px 0;padding:10px;border:1px solid $border;border-radius:10px;background:$cardBg;">
              $mediaBlock
              <figcaption style="margin-top:8px;font-family:sans-serif;font-size:12px;color:$muted;line-height:1.45;">
                <strong style="color:$accent;">${escapeHtmlAttr(displayTitle)}</strong><br/>
                ${escapeHtmlAttr(spec.legend)}
              </figcaption>
            </figure>
        """.trimIndent()
    }

    private fun encodeWebDrawableBytes(context: Context, @DrawableRes resId: Int): ByteArray? {
        jpegBytesCache[resId]?.let { return it }
        return runCatching {
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, optsBounds)
            var sample = 1
            while (optsBounds.outWidth / sample > 960) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            val bytes = out.toByteArray()
            jpegBytesCache[resId] = bytes
            bytes
        }.getOrNull()
    }

    private fun encodeWebDrawableBase64(context: Context, @DrawableRes resId: Int): String? {
        base64ThumbCache[resId]?.let { return it }
        val bytes = encodeWebDrawableBytes(context, resId) ?: return null
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        base64ThumbCache[resId] = encoded
        return encoded
    }

    private fun buildVectorWebSvg(key: String, isDark: Boolean): String {
        val bg = if (isDark) "#111615" else "#F7F3EA"
        val panel = if (isDark) "#1A2220" else "#ECE6D8"
        val ink = if (isDark) "#EDE8DC" else "#171C1A"
        val muted = if (isDark) "#9AA7B0" else "#4F5955"
        val grid = if (isDark) "#26322E" else "#DDD4C1"
        val amber = if (isDark) "#E89D3C" else "#A8640E"
        val sage = if (isDark) "#6FB387" else "#236942"
        val cyan = if (isDark) "#5BC0D5" else "#1E5F6E"
        val red = if (isDark) "#E46A5B" else "#B42318"
        val body = when (key) {
            "firstaid_cpr_rhythm" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">CPR CADENCE: 30 COMPRESSIONS : 2 BREATHS</text>
                <rect x="24" y="54" width="250" height="190" rx="12" fill="$panel" stroke="$red" stroke-opacity="0.6" stroke-width="2"/>
                <text x="40" y="80" fill="$ink" font-family="monospace" font-size="12" font-weight="bold">STERNUM DEPTH</text>
                <text x="40" y="100" fill="$red" font-family="monospace" font-size="12" font-weight="bold">5–6 CM (2–2.4 IN)</text>
                <line x1="149" y1="118" x2="149" y2="176" stroke="$red" stroke-width="5" stroke-linecap="round"/>
                <polyline points="135,160 149,178 163,160" fill="none" stroke="$red" stroke-width="4" stroke-linecap="round"/>
                <rect x="50" y="184" width="198" height="28" rx="10" fill="$ink" fill-opacity="0.18" stroke="$muted" stroke-width="1.5"/>
                <text x="72" y="202" fill="$ink" font-family="monospace" font-size="11">FULL CHEST RECOIL</text>
                <rect x="296" y="54" width="280" height="190" rx="12" fill="$panel" stroke="$cyan" stroke-opacity="0.6" stroke-width="2"/>
                <text x="312" y="80" fill="$ink" font-family="monospace" font-size="12" font-weight="bold">100–120 BPM RHYTHM</text>
                <polyline points="314,155 344,155 360,115 376,185 392,155 432,155 448,115 464,185 480,155 556,155" fill="none" stroke="$cyan" stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round"/>
                <text x="312" y="220" fill="$sage" font-family="monospace" font-size="11">MINIMIZE PAUSES &lt; 10 SEC</text>
            """
            "firstaid_hypothermia_wrap" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">HYPOTHERMIA VAPOR-BARRIER BURRITO WRAP</text>
                <rect x="34" y="64" width="532" height="176" rx="18" fill="none" stroke="$cyan" stroke-width="3"/>
                <rect x="58" y="86" width="484" height="132" rx="14" fill="$panel" stroke="$sage" stroke-width="2.5"/>
                <rect x="86" y="108" width="428" height="88" rx="12" fill="$bg" stroke="$amber" stroke-width="2"/>
                <ellipse cx="195" cy="152" rx="52" ry="22" fill="$red" fill-opacity="0.32" stroke="$red" stroke-width="2"/>
                <text x="150" y="156" fill="$ink" font-family="monospace" font-size="11" font-weight="bold">CORE HEAT</text>
                <text x="275" y="148" fill="$amber" font-family="monospace" font-size="11">1. DRY BASE + LOFT LAYERS</text>
                <text x="275" y="168" fill="$cyan" font-family="monospace" font-size="11">2. FOIL / TARP VAPOR BARRIER</text>
                <rect x="34" y="250" width="532" height="16" rx="4" fill="$muted" fill-opacity="0.3"/>
                <text x="160" y="262" fill="$ink" font-family="monospace" font-size="10" font-weight="bold">FOAM PAD / BOUGHS (GROUND INSULATION)</text>
            """
            "shelter_thermal_profile" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">RADIANT REFLECTOR WALL &amp; LEAN-TO THERMAL PROFILE</text>
                <polygon points="48,224 210,82 210,224" fill="$panel" stroke="$sage" stroke-width="3"/>
                <line x1="88" y1="208" x2="196" y2="208" stroke="$amber" stroke-width="6" stroke-linecap="round"/>
                <text x="92" y="196" fill="$ink" font-family="monospace" font-size="11">INSULATED BED</text>
                <polygon points="325,224 352,162 378,224" fill="$red" fill-opacity="0.45" stroke="$amber" stroke-width="2.5"/>
                <rect x="430" y="96" width="28" height="128" rx="6" fill="$sage" fill-opacity="0.45" stroke="$sage" stroke-width="2"/>
                <circle cx="444" cy="114" r="10" fill="$panel" stroke="$sage"/><circle cx="444" cy="144" r="10" fill="$panel" stroke="$sage"/><circle cx="444" cy="174" r="10" fill="$panel" stroke="$sage"/><circle cx="444" cy="204" r="10" fill="$panel" stroke="$sage"/>
                <path d="M416 142 Q320 112 222 152" fill="none" stroke="$amber" stroke-width="3" stroke-dasharray="6,5"/>
                <text x="236" y="114" fill="$amber" font-family="monospace" font-size="11">RADIANT HEAT BOUNCE</text>
                <text x="468" y="156" fill="$sage" font-family="monospace" font-size="11">GREEN LOG</text>
                <text x="468" y="172" fill="$sage" font-family="monospace" font-size="11">REFLECTOR</text>
            """
            "water_edibility_flow" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">UNIVERSAL EDIBILITY TEST (1 PLANT PART · 24H)</text>
                <rect x="24" y="68" width="120" height="62" rx="10" fill="$panel" stroke="$cyan" stroke-width="2"/><text x="42" y="103" fill="$ink" font-family="monospace" font-size="11" font-weight="bold">1. SKIN 15m</text>
                <rect x="166" y="68" width="120" height="62" rx="10" fill="$panel" stroke="$cyan" stroke-width="2"/><text x="184" y="103" fill="$ink" font-family="monospace" font-size="11" font-weight="bold">2. LIP 15m</text>
                <rect x="308" y="68" width="120" height="62" rx="10" fill="$panel" stroke="$amber" stroke-width="2"/><text x="320" y="103" fill="$ink" font-family="monospace" font-size="11" font-weight="bold">3. CHEW 15m</text>
                <rect x="450" y="68" width="126" height="62" rx="10" fill="$panel" stroke="$sage" stroke-width="2"/><text x="462" y="103" fill="$ink" font-family="monospace" font-size="11" font-weight="bold">4. WAIT 8 HRS</text>
                <line x1="144" y1="99" x2="166" y2="99" stroke="$muted" stroke-width="2.5"/>
                <line x1="286" y1="99" x2="308" y2="99" stroke="$muted" stroke-width="2.5"/>
                <line x1="428" y1="99" x2="450" y2="99" stroke="$muted" stroke-width="2.5"/>
                <rect x="24" y="160" width="552" height="86" rx="12" fill="$red" fill-opacity="0.14" stroke="$red" stroke-width="2"/>
                <text x="42" y="190" fill="$red" font-family="monospace" font-size="12" font-weight="bold">ABORT IMMEDIATELY IF:</text>
                <text x="42" y="212" fill="$ink" font-family="sans-serif" font-size="13">Milky/colored sap, umbrella flowers, bitter/soapy taste, mushrooms, or burning.</text>
            """
            "knots_tautline_rigging" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">TAUT-LINE FRICTION HITCH GEOMETRY</text>
                <line x1="44" y1="150" x2="556" y2="150" stroke="$cyan" stroke-width="4" stroke-linecap="round"/>
                <path d="M510 150 C560 95, 560 205, 510 150" fill="none" stroke="$amber" stroke-width="4"/>
                <rect x="190" y="128" width="22" height="44" rx="8" fill="$amber" fill-opacity="0.4" stroke="$amber" stroke-width="3"/>
                <rect x="220" y="128" width="22" height="44" rx="8" fill="$amber" fill-opacity="0.4" stroke="$amber" stroke-width="3"/>
                <rect x="275" y="128" width="22" height="44" rx="8" fill="$sage" fill-opacity="0.4" stroke="$sage" stroke-width="3"/>
                <text x="172" y="106" fill="$amber" font-family="monospace" font-size="11" font-weight="bold">2 COILS INSIDE</text>
                <text x="262" y="206" fill="$sage" font-family="monospace" font-size="11" font-weight="bold">1 LOCKING HITCH</text>
                <text x="478" y="220" fill="$cyan" font-family="monospace" font-size="11">STAKE LOOP</text>
            """
            "comms_morse_sos" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">MORSE SOS &amp; GROUND-TO-AIR SYMBOLS (6:1 CONTRAST)</text>
                <rect x="24" y="56" width="552" height="72" rx="10" fill="$panel" stroke="$amber" stroke-opacity="0.5"/>
                <circle cx="62" cy="92" r="9" fill="$amber"/><circle cx="92" cy="92" r="9" fill="$amber"/><circle cx="122" cy="92" r="9" fill="$amber"/>
                <rect x="166" y="84" width="38" height="16" rx="6" fill="$red"/><rect x="216" y="84" width="38" height="16" rx="6" fill="$red"/><rect x="266" y="84" width="38" height="16" rx="6" fill="$red"/>
                <circle cx="342" cy="92" r="9" fill="$amber"/><circle cx="372" cy="92" r="9" fill="$amber"/><circle cx="402" cy="92" r="9" fill="$amber"/>
                <text x="438" y="97" fill="$ink" font-family="monospace" font-size="15" font-weight="bold">S · O · S</text>
                <rect x="24" y="148" width="170" height="104" rx="10" fill="$panel" stroke="$cyan" stroke-width="1.5"/>
                <polyline points="80,174 109,224 138,174" fill="none" stroke="$cyan" stroke-width="6" stroke-linecap="round"/>
                <text x="44" y="242" fill="$ink" font-family="monospace" font-size="11">V = NEED HELP</text>
                <rect x="214" y="148" width="170" height="104" rx="10" fill="$panel" stroke="$red" stroke-width="1.5"/>
                <line x1="274" y1="174" x2="324" y2="224" stroke="$red" stroke-width="6" stroke-linecap="round"/><line x1="324" y1="174" x2="274" y2="224" stroke="$red" stroke-width="6" stroke-linecap="round"/>
                <text x="234" y="242" fill="$ink" font-family="monospace" font-size="11">X = MEDICAL AID</text>
                <rect x="404" y="148" width="172" height="104" rx="10" fill="$panel" stroke="$sage" stroke-width="1.5"/>
                <line x1="448" y1="198" x2="532" y2="198" stroke="$sage" stroke-width="6" stroke-linecap="round"/>
                <polyline points="508,176 534,198 508,220" fill="none" stroke="$sage" stroke-width="6" stroke-linecap="round"/>
                <text x="424" y="242" fill="$ink" font-family="monospace" font-size="11">→ = TRAVEL DIR</text>
            """
            "nav_topo_contours" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">TOPOGRAPHIC CONTOURS &amp; MAGNETIC DECLINATION</text>
                <ellipse cx="185" cy="158" rx="135" ry="86" fill="none" stroke="$sage" stroke-width="2"/>
                <ellipse cx="178" cy="154" rx="98" ry="62" fill="none" stroke="$sage" stroke-width="2"/>
                <ellipse cx="170" cy="150" rx="64" ry="38" fill="none" stroke="$amber" stroke-width="2.5"/>
                <ellipse cx="164" cy="147" rx="30" ry="18" fill="$amber" fill-opacity="0.25" stroke="$amber" stroke-width="2.5"/>
                <text x="132" y="151" fill="$ink" font-family="monospace" font-size="10" font-weight="bold">SUMMIT</text>
                <text x="44" y="262" fill="$muted" font-family="monospace" font-size="11">CLOSE RINGS = STEEP CLIFF</text>
                <rect x="355" y="62" width="218" height="186" rx="12" fill="$panel" stroke="$cyan" stroke-width="1.5"/>
                <line x1="440" y1="226" x2="440" y2="92" stroke="$ink" stroke-width="3"/><text x="422" y="84" fill="$ink" font-family="monospace" font-size="11" font-weight="bold">TRUE N</text>
                <line x1="440" y1="226" x2="496" y2="98" stroke="$red" stroke-width="3" stroke-dasharray="6,4"/><text x="488" y="92" fill="$red" font-family="monospace" font-size="11" font-weight="bold">MAG N</text>
                <text x="372" y="238" fill="$amber" font-family="monospace" font-size="10">EAST DECL: ADD · WEST: SUB</text>
            """
            "nav_weather_clouds" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">CLOUD WARNING LADDER &amp; BAROMETRIC DROP</text>
                <line x1="36" y1="234" x2="564" y2="234" stroke="$sage" stroke-width="3"/>
                <text x="44" y="82" fill="$cyan" font-family="monospace" font-size="11" font-weight="bold">HIGH CIRRUS (24–36h)</text>
                <path d="M44 96 Q90 84 140 96 Q175 88 210 98" fill="none" stroke="$cyan" stroke-width="3"/>
                <text x="44" y="136" fill="$amber" font-family="monospace" font-size="11" font-weight="bold">LOWERING ALTOCUMULUS (12h)</text>
                <ellipse cx="145" cy="154" rx="88" ry="16" fill="$panel" stroke="$amber" stroke-width="2"/>
                <polygon points="344,196 368,88 536,88 552,196" fill="$red" fill-opacity="0.22" stroke="$red" stroke-width="2.5"/>
                <text x="364" y="76" fill="$red" font-family="monospace" font-size="11" font-weight="bold">CUMULONIMBUS ANVIL</text>
                <polyline points="445,196 428,215 446,215 432,232" fill="none" stroke="$amber" stroke-width="3.5"/>
                <text x="358" y="258" fill="$red" font-family="monospace" font-size="10">FLASH-TO-BANG &lt; 30s = SHELTER</text>
            """
            "nav_solar_celestial" -> """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">SHADOW-STICK E–W LINE &amp; POLARIS TRUE NORTH</text>
                <rect x="24" y="58" width="262" height="196" rx="12" fill="$panel" stroke="$amber" stroke-opacity="0.6"/>
                <line x1="155" y1="168" x2="155" y2="104" stroke="$ink" stroke-width="4" stroke-linecap="round"/>
                <circle cx="96" cy="194" r="7" fill="$cyan"/><text x="64" y="216" fill="$cyan" font-family="monospace" font-size="11" font-weight="bold">W (MARK 1)</text>
                <circle cx="222" cy="194" r="7" fill="$amber"/><text x="192" y="216" fill="$amber" font-family="monospace" font-size="11" font-weight="bold">E (+15m)</text>
                <line x1="96" y1="194" x2="222" y2="194" stroke="$sage" stroke-width="3"/>
                <rect x="306" y="58" width="270" height="196" rx="12" fill="$panel" stroke="$cyan" stroke-opacity="0.6"/>
                <circle cx="485" cy="96" r="10" fill="$amber"/><text x="456" y="80" fill="$amber" font-family="monospace" font-size="11" font-weight="bold">POLARIS (N)</text>
                <circle cx="348" cy="204" r="4" fill="$ink"/><circle cx="378" cy="212" r="4" fill="$ink"/><circle cx="404" cy="194" r="4" fill="$ink"/><circle cx="430" cy="204" r="4" fill="$ink"/><circle cx="448" cy="182" r="4" fill="$ink"/>
                <line x1="430" y1="204" x2="485" y2="96" stroke="$cyan" stroke-width="2" stroke-dasharray="5,4"/>
                <text x="328" y="242" fill="$cyan" font-family="monospace" font-size="10">BIG DIPPER POINTER x5 → NORTH</text>
            """
            else -> {
                val spec = resolve(key)
                """
                <text x="24" y="34" fill="$amber" font-family="monospace" font-size="13" font-weight="bold">FIELD DIAGRAM · ${escapeHtmlAttr(spec?.title ?: key)}</text>
                <line x1="24" y1="48" x2="576" y2="48" stroke="$sage" stroke-opacity="0.4" stroke-width="1"/>
                <circle cx="56" cy="135" r="22" fill="none" stroke="$cyan" stroke-width="2.5"/>
                <circle cx="56" cy="135" r="6" fill="$red"/>
                <path d="M96 155 L165 110 L235 162 L315 100 L405 148" fill="none" stroke="$sage" stroke-width="3.5" stroke-linecap="round"/>
                <text x="96" y="202" fill="$ink" font-family="sans-serif" font-size="13">${escapeHtmlAttr((spec?.legend ?: "").take(82))}</text>
                """
            }
        }
        return """
            <svg viewBox="0 0 600 280" width="100%" style="border-radius:8px;background:$bg;display:block;" xmlns="http://www.w3.org/2000/svg">
              <defs>
                <pattern id="g" width="32" height="32" patternUnits="userSpaceOnUse">
                  <path d="M 32 0 L 0 0 0 32" fill="none" stroke="$grid" stroke-width="0.7" stroke-opacity="0.5"/>
                </pattern>
              </defs>
              <rect width="600" height="280" fill="url(#g)"/>
              <rect x="6" y="6" width="588" height="268" rx="10" fill="none" stroke="$amber" stroke-opacity="0.45" stroke-width="1.5"/>
              $body
            </svg>
        """.trimIndent()
    }

    private fun escapeHtmlAttr(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}

@Composable
fun FieldGuideDiagramGraphic(
    spec: FieldFigureSpec,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    if (spec.drawableRes != null) {
        Image(
            painter = painterResource(id = spec.drawableRes),
            contentDescription = spec.title,
            contentScale = contentScale,
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFFF6F1E6))
        )
    } else {
        val palette = SchematicPalette(
            bg = MaterialTheme.colorScheme.surfaceContainerLowest,
            panelBg = MaterialTheme.colorScheme.surfaceContainerHigh,
            ink = MaterialTheme.colorScheme.onSurface,
            muted = MaterialTheme.colorScheme.onSurfaceVariant,
            grid = NomadTheme.colors.mapGrid,
            amber = MaterialTheme.colorScheme.primary,
            sage = NomadTheme.colors.ok,
            cyan = NomadTheme.colors.info,
            red = MaterialTheme.colorScheme.error
        )
        FieldGuideVectorSchematic(
            key = spec.key,
            palette = palette,
            modifier = modifier
        )
    }
}

@Composable
fun FieldGuideDiagramCard(
    figureKey: String,
    caption: String,
    onZoomClick: (FieldFigureSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = remember(figureKey) { FieldGuideDiagramRegistry.resolve(figureKey) } ?: return
    val displayTitle = caption.ifBlank { spec.title }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onZoomClick(spec) }
            .testTag("figure_card_${spec.key}"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (spec.drawableRes != null) 4f / 3f else 16f / 10f)
            ) {
                FieldGuideDiagramGraphic(
                    spec = spec,
                    contentScale = if (spec.drawableRes != null) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = "Tap to inspect diagram",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Zoom",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = spec.legend,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FieldGuideZoomLightbox(
    spec: FieldFigureSpec,
    onDismiss: () -> Unit
) {
    var scale by remember(spec.key) { mutableFloatStateOf(1f) }
    var offset by remember(spec.key) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pinch or double-tap to zoom (${"%.1f".format(scale)}x)",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.2f
                                }
                            },
                            modifier = Modifier.testTag("lightbox_toggle_zoom")
                        ) {
                            Icon(
                                imageVector = if (scale > 1.2f) Icons.Rounded.ZoomOut else Icons.Rounded.ZoomIn,
                                contentDescription = "Toggle zoom"
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("lightbox_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close diagram viewer")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(spec.key) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                }
                            )
                        }
                        .pointerInput(spec.key) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                offset = if (nextScale <= 1.02f) Offset.Zero else offset + pan
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (spec.drawableRes != null) 4f / 3f else 16f / 10f)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    ) {
                        FieldGuideDiagramGraphic(
                            spec = spec,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = spec.legend,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}
