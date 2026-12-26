package com.example.data

import com.example.data.db.FieldPinEntity
import com.example.data.db.PackEntryEntity
import com.example.data.db.RoadmapTaskEntity

data class SeedArticle(
    val title: String,
    val category: String,
    val sourceKind: String,
    val license: String,
    val body: String,
    val legacyTitles: List<String> = emptyList(),
    val guideKey: String = ""
)

object SeedContent {

    val articles: List<SeedArticle> = listOf(
        SeedArticle(
            title = "First Aid, CPR & Bleeding Control",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            legacyTitles = listOf("Backcountry Triage & Hypothermia"),
            guideKey = "first_aid",
            body = """
                # 1. Scene Safety & MARCH Trauma Triage
                [figure:firstaid_triage_plate|Emergency Stabilization: CPR, Direct Pressure & Tourniquet]
                CHECKLIST: Trauma gloves, gauze rolls, Israeli or pressure bandage, windlass tourniquet, trauma shears, thermal blanket.
                1. Scan overhead branches, steep slopes, traffic, water currents, or electrical hazards before kneeling beside the patient.
                2. Follow the MARCH priority order: Massive hemorrhage first, Airway, Respiration (chest seal/breathing), Circulation (shock/splints), and Hypothermia prevention.
                3. Check responsiveness with a firm shoulder tap and loud shout; if unresponsive and not breathing normally, begin CPR immediately.

                # 2. Severe Bleeding & Windlass Tourniquet
                WARNING: Never loosen a properly placed emergency tourniquet in the backcountry once bleeding stops unless cleared by medical rescue.
                1. Expose the wound completely by cutting or pushing aside soaked clothing so you see the exact bleeding vessel.
                2. Pack deep junctional or gaping extremity wounds tightly with sterile gauze directly onto the bleeding source, then hold hard continuous pressure for at least 3 full minutes.
                3. For life-threatening limb spurting or pooling blood that soaks through gauze, wrap a wide windlass tourniquet 5–8 cm (2–3 inches) above the wound—never directly over a knee or elbow joint.
                4. Pull the strap tight until flat against skin, twist the windlass rod until bright arterial bleeding stops and distal pulse disappears, then lock the rod in the clip.
                5. Write the exact tourniquet application time clearly on the strap or patient's forehead.

                # 3. Hands-Only & Rescue CPR Protocol
                [figure:firstaid_cpr_rhythm|CPR Compression Depth, 100–120 BPM Rate & Airway Position]
                1. Place the casualty flat on a firm surface, kneel beside their shoulders, and tilt the head gently back while lifting the chin to open the airway.
                2. Place the heel of one hand on the center of the lower breastbone (between the nipples), interlock your second hand on top, and lock elbows straight.
                3. Push hard and fast 5–6 cm (2–2.4 inches) deep at 100–120 compressions per minute, letting the chest recoil completely between every compression.
                4. If trained and safe, deliver 2 steady 1-second rescue breaths after every 30 compressions (watch for visible chest rise); otherwise continue uninterrupted hands-only compressions.
                5. Rotate compressors every 2 minutes if a partner is present to avoid shallow fatigue compressions.

                # 4. Hypothermia Wrap & Heat Stroke Cooling
                [figure:firstaid_hypothermia_wrap|Hypothermia Vapor-Barrier Burrito Wrap Layers]
                WARNING: Do NOT rub frostbitten tissue or give hot drinks to drowsy, confused, or shivering-stopped casualties—aspiration can be fatal.
                1. Mild hypothermia shows shivering, slurred speech, and clumsiness; severe hypothermia stops shivering and slows pulse. Handle severe cases gently—rough movement triggers cardiac arrest.
                2. Strip wet cotton layers inside wind protection, place an R-4+ foam pad beneath the patient, and wrap them inside dry loft, a foil/tarp vapor barrier, and core warm packs at chest, neck, and groin.
                3. For heat exhaustion (sweating, cramps, dizziness), move to deep shade, elevate legs, and sip electrolyte water.
                4. For heat stroke (confusion, slurred speech, or hot skin above 40°C), aggressively douse with cold water, fan continuously, and apply wet cloths to neck, armpits, and groin while calling rescue.

                # 5. Burns, Splints & Shock Care
                TIP: Cool minor and moderate thermal burns for 15–20 minutes using clean cool (never ice-cold) running water before covering loosely with non-stick sterile dressing.
                1. Remove rings, watches, and non-adherent gear near burned or fractured limbs immediately before swelling peaks.
                2. Immobilize suspected fractures in the position found using padded sticks, trekking poles, or rolled jackets spanning both the joint above and below the break.
                3. Keep trauma patients warm, flat with legs slightly raised (unless spinal/head injury is suspected), and monitor pulse and alertness every 10 minutes.
            """.trimIndent()
        ),
        SeedArticle(
            title = "Emergency Shelter Building & Firecraft",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            guideKey = "shelter_fire",
            body = """
                # 1. Site Selection & Widowmaker Safety
                WARNING: Look straight up before pitching camp—never sleep beneath dead hanging branches ("widowmakers"), avalanche chutes, or dry creek beds that flash-flood.
                1. Prioritize shelter before darkness whenever weather turns wet or windy; exposure drains core heat far faster than dehydration.
                2. Choose slightly elevated, well-drained ground sheltered from prevailing ridge winds while staying close enough to collect dry deadwood.
                3. Clear sharp rocks, damp sticks, and pinecones down to bare earth before laying insulation.

                # 2. Debris A-Frame Insulation Shelter
                [figure:shelter_fire_plate|Debris A-Frame Cross-Section, Ridgeline Tarp & Ferro Fire]
                CHECKLIST: Sturdy 3 m ridge pole, two forked uprights or tree fork, 20+ ribbed side branches, at least 60 cm compacted dry leaves/pine needles.
                1. Wedge a strong wrist-thick ridge pole horizontally into a tree crotch or forked stakes roughly waist-high at the entrance, sloping down to ground at the foot.
                2. Pack the narrow interior floor first with at least 10–15 cm of dry compressed leaves, grass, or evergreen boughs so cold ground never steals body heat.
                3. Lean sturdy ribbing sticks along both sides at 45-degree angles, spacing them tighter than your hand width, then weave thin cross-twigs to trap debris.
                4. Pile dry leaves, moss, and pine duff at least arm's-length thick (60+ cm) across top and sides; test insulation depth with your arm—if you feel cool air, pile deeper.
                5. Stuff a large debris bag or plug at the entrance once inside to seal warm air.

                # 3. Taut Ridgeline Tarp & Reflector Geometry
                [figure:shelter_thermal_profile|Heat Retention & Green-Log Fire Reflector Layout]
                1. Run 550 paracord tight between two living trees at chest height using a non-slipping anchor hitch on one end and a tensioning loop on the other.
                2. Hang the tarp ridgeline with two sliding Prusik knots attached by wooden toggles so the tarp centers cleanly and sheds rain off both sides.
                3. Stake lower corners close to the windward ground with taut-line hitches, raising only the leeward entry edge if building a warming fire out front.
                4. Stack green wet logs 1 m behind the fire pit facing your lean-to opening to reflect infrared warmth inward while letting smoke drift downwind.

                # 4. Dry Tinder Preparation & Ferro-Rod Ignition
                TIP: Gather dry standing dead twigs ("squaw wood") snapped from lower conifer trunks—ground wood holds hidden moisture even on sunny days.
                1. Prepare three distinct fuel piles BEFORE striking a spark: pencil-thin tinder nest, toothpick-to-finger kindling, and wrist-thick split fuelwood.
                2. Fluff birch bark, fatwood scrapings, dry cedar inner bark, cotton ball, or thistle down into a bird-nest bundle sitting off damp dirt on dry bark.
                3. Brace the tip of your ferrocerium rod firmly inside the tinder nest, hold the striker spine at 45 degrees, and pull the ferro rod backward smoothly—keeping your hand still so sparks stay focused on the tinder.
                4. Gently lift and cup the smoldering tinder nest, feeding slow bottom-up breath until open flame catches.

                # 5. Wet-Weather Split-Wood & Teepee Fire Lay
                WARNING: Always clear flammable duff down to mineral soil in a 2 m circle and fully douse/stir embers cold with water before leaving camp.
                1. In soaked woods, split wrist-thick standing dead branches lengthwise with a fixed-blade knife ("batoning") to reach bone-dry heartwood inside.
                2. Feather fine shavings ("feather sticks") along dry heartwood sticks without slicing curls off completely.
                3. Stack fine dry kindling in an airy cone (teepee lay) around the lit tinder nest so rising heat pre-dries slightly damp outer twigs.
                4. Feed heavier wood gradually from upwind without smothering airflow at the base embers.
            """.trimIndent()
        ),
        SeedArticle(
            title = "Water Purification & Wild Food Safety",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            legacyTitles = listOf("Field Water Purification & Hydration"),
            guideKey = "water_food",
            body = """
                # 1. Water Sourcing & Multi-Stage Pre-Filtration
                [figure:water_food_plate|Bio-Sand Field Filter, Rolling Boil & Solar Transpiration]
                TIP: Clear fast-flowing springs high in a watershed carry fewer pathogens than stagnant pools, yet ALL surface water should still be treated.
                1. Collect water upstream from trails, campsites, and livestock grazing zones whenever possible.
                2. Let silt and mud settle in a container for 20–30 minutes, then decant the clearer upper water through a bandana, coffee filter, or layered bottle filter (pebbles -> coarse sand -> fine sand -> crushed campfire charcoal).
                3. Pre-filtering does NOT kill viruses or bacteria—it only clears turbidity so boiling, chemical drops, or microfilters work reliably without clogging.

                # 2. Rolling Boil & Altitude Standards
                CHECKLIST: Metal pot or single-wall steel bottle (no plastic lining), lid to trap heat and cut fuel use, steady ember or stove flame.
                1. Bring pre-strained water to a vigorous rolling boil (large continuous bubbles breaking across the full surface).
                2. Maintain a rolling boil for 1 full minute below 2,000 meters (6,500 ft) elevation, or 3 full minutes above 2,000 meters where water boils at lower temperatures.
                3. Cover and allow water to cool naturally in the clean pot; pour back and forth between clean cups once cool to restore dissolved oxygen and improve taste.
                4. Never scoop cooled purified water with dirty trail cups used for raw creek collection.

                # 3. Chemical Disinfection & Solar Water (SODIS)
                WARNING: Unscented household bleach degrades quickly when old or heat-exposed, and chlorine/iodine alone are slow against Cryptosporidium in cold murky water—always clear cloudiness first.
                1. With 0.1–0.2 micron hollow-fiber filters, backflush gently per instructions and protect cartridges from freezing (ice shatters hollow fibers invisibly).
                2. For chlorine dioxide tablets, follow pack dosing strictly and wait the full 30 minutes (up to 4 hours in freezing water if Cryptosporidium risk is high).
                3. For unscented 5–8% liquid sodium hypochlorite bleach, add 2 drops per liter (4 drops if cold/cloudy), mix, cap slightly loose to flush threads, and wait 30–60 minutes until a faint chlorine odor remains.
                4. For emergency Solar Disinfection (SODIS), fill clear PET plastic bottles under 2 L and lay horizontally in full unobstructed sun for 6 hours (or 2 full overcast days).

                # 4. Solar Transpiration Bag & Morning Dew Harvesting
                1. Tie a clean transparent plastic bag tightly over a healthy, non-toxic sunlit leafy tree branch (avoid oleander, poison oak/ivy, or milky-sap shrubs).
                2. Place one small clean pebble inside the bottom corner of the bag so condensation pools away from leaves.
                3. Check after midday sun; carefully untie or pinhole-drain clear distilled water without bruising stems, then rotate the bag to fresh sunlit foliage.
                4. At dawn, drag an absorbent clean cloth across uncontaminated meadow grass and wring clean dew into a boiling pot.

                # 5. Universal Wild Plant Edibility Test
                [figure:water_edibility_flow|24-Hour Universal Wild Plant Edibility Test Sequence]
                WARNING: Never apply the Universal Edibility Test to mushrooms—many lethal fungi (such as Death Cap) taste pleasant and cause delayed liver/kidney failure days later.
                1. Test only ONE plant species at a time and separate leaves, stems, roots, and buds—edibility differs by plant part and season.
                2. Reject plants immediately if they have milky/colored sap, fine stinging hairs, three-leaved clusters, umbrella-shaped carrot-like flower heads (water hemlock risk), shiny seed pods, or bitter almond odors.
                3. Crush a sample on your inner wrist or elbow and wait 15 minutes for rash or stinging; if clear, touch briefly to corner of lip for 3 minutes, then hold a pinch on your tongue for 15 minutes without swallowing.
                4. Chew one small teaspoon sample for 15 minutes; spit immediately if soapy, intensely bitter, or numbing. Otherwise swallow and wait a full 8 hours drinking only pure water.
                5. If zero nausea, cramps, or dizziness appear after 8 hours, eat one quarter-cup and wait another 8 hours before considering that plant part safe in quantity.
            """.trimIndent()
        ),
        SeedArticle(
            title = "Essential Knots & Rope Rescue",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            guideKey = "knots_rope",
            body = """
                # 1. Cordage Selection & Safe Anchor Rules
                CHECKLIST: 550 paracord for shelter rigging, 6–8 mm static accessory cord for Prusiks/hauling, load-rated dynamic/static rope for life safety.
                WARNING: Hardware-store polypropylene or 550 paracord is NOT rated for human climbing falls or dynamic belays—never trust unrated cordage with body weight over drops.
                1. Inspect every meter of rope before loading for flat spots ("core shots"), frayed sheath fibers, glaze burns, or chemical stiffness.
                2. Leave at least 15 cm (6 inches) of tail past every dressed knot and tighten all four strands individually ("dressing") so loops never capsize.
                3. Keep V-anchor angles below 60 degrees between anchor legs so neither anchor multiplies pull force.

                # 2. Bowline Fixed Rescue Loop
                [figure:knots_rope_plate|Bowline, Figure-Eight Follow-Through, Clove Hitch & Prusik]
                1. Form an overhand small loop ("rabbit hole") in the standing rope with the load line underneath and working end on top.
                2. Pass the working end ("rabbit") UP through the loop from underneath.
                3. Wrap the working end cleanly BEHIND the standing line, then dive BACK DOWN through the same loop parallel to where it came up.
                4. Hold the working end together with the side of the bight and pull the standing line firmly to set the collar—even under massive tension a Bowline will never jam and breaks easily by pushing the collar collar-back.
                5. Tie a double overhand backup stopper on the tail when using slick synthetic cordage.

                # 3. Figure-Eight Follow-Through Anchor
                WARNING: Never rely on a single un-backed Bowline for life-critical climbing tie-ins; use a properly dressed Figure-Eight follow-through instead.
                1. Measure an arm's length of working rope (~1.2 m) and tie a loose Figure-Eight knot (form loop, wrap around back, pass down through front eye).
                2. Thread the working tail through both anchor rings or harness tie-in points.
                3. Trace the exact path of the original Figure-Eight backward step for step until five parallel twin strands sit neatly side by side without crossing.
                4. Pull every strand tight individually and verify at least a fist-width tail remains.

                # 4. Clove Hitch & Prusik Friction Ascender
                TIP: A Clove Hitch adjusts tension effortlessly on ridge trees or stakes, while a 3-wrap Prusik slides freely when unweighted and bites tight under load.
                1. For a Clove Hitch around a post or branch, wrap once around, cross diagonally over the standing part, wrap a second parallel turn, and tuck the working end beneath that second crossing turn.
                2. Add a slipped half-hitch lock on slippery nylon line so wind vibration cannot slacken camp ridge lines.
                3. For a Prusik hitch, join a 6–7 mm cord loop (~1/2 to 2/3 main rope diameter) with a double fisherman's bend.
                4. Pass the loop around the main rope three full wraps inside itself ("larks head stacked three times"), keeping coils neat and side-by-side without overlapping.
                5. Slide the Prusik bridge by pushing the loose wraps; pulling the loop immediately locks onto the standing line for hauling, tarp sliding toggles, or self-rescue ascent.

                # 5. Taut-Line Guyline & Shelter Tensioning
                [figure:knots_tautline_rigging|Taut-Line Hitch Adjustable Tent & Tarp Guyline]
                1. Run the corner tarp cord around your tent stake leaving ~35 cm of working tail.
                2. Wrap the working end around the standing cord TWICE moving backward toward the tarp inside the loop.
                3. Make ONE final wrap OUTSIDE the two coils (further toward the tarp) passing under itself to lock.
                4. Dress tightly and slide the knot away from the stake to pull fabric drum-tight in wind or rain.
            """.trimIndent()
        ),
        SeedArticle(
            title = "Off-Grid Solar, Radio & SOS Signaling",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            guideKey = "solar_comms",
            body = """
                # 1. Portable Solar Array & Controller Wiring
                [figure:solar_comms_plate|Off-Grid Solar Charge Rig, Mirror Aiming & Ground SOS]
                WARNING: Connect battery leads to your charge controller FIRST before plugging in solar panels—reversing sequence or polarity can permanently fry regulator electronics.
                1. Unfold panels in unshaded open light tilted roughly equal to your latitude angle facing true south (north in Southern Hemisphere); even partial leaf shadow across one cell drops array output by 70%+.
                2. Connect battery terminals (red positive, black negative) to the charge controller with an inline blade fuse on positive, verifying battery chemistry matches (LiFePO4 vs AGM/Lead-Acid).
                3. Plug solar MC4/Anderson input into the controller ONLY after battery voltage registers cleanly.
                4. Power phones, headlamps, and handheld radios from regulated USB/DC outputs rather than raw fluctuating panel ports whenever clouds pass.

                # 2. Battery Preservation & Cold-Weather Power
                CHECKLIST: Airplane Mode enabled, screen brightness <30%, dark Expedition theme, insulating battery pouch, spare USB-C/micro cables.
                1. Switch smartphones to Airplane Mode the moment signal vanishes; cell modems searching empty towers drain batteries 3–4x faster.
                2. Sleep lithium power banks and spare radio packs inside an inner jacket pocket or sleeping bag below 0°C—freezing lithium cells temporarily sag voltage by half and suffer permanent plating if charged below 0°C.
                3. Top up critical gear (GPS handheld, PLB check, medical headlamp, two-way radio) before charging secondary devices.

                # 3. FRS, GMRS & VHF Emergency Radio Discipline
                TIP: Radio waves on VHF/UHF travel line-of-sight—climbing just 30 vertical meters to a clear ridge often extends handheld range from 2 km to over 35 km.
                1. Keep common emergency listening frequencies ready: FRS/GMRS Channel 1 (462.5625 MHz) / Channel 20, NOAA Weather Channels (162.400–162.550 MHz), and VHF Marine Channel 16 (156.800 MHz) near waterways.
                2. Open squelch manually (Monitor button) when trying to pull faint weak distress calls out of static.
                3. Hold the antenna straight up vertically (never angled sideways), press PTT for 1 full second before speaking, speak slowly 5 cm off the mic, and release PTT cleanly.
                4. Transmit brief structured messages: "MAYDAY / EMERGENCY — Exact Latitude & Longitude — Number of injured — Nature of injury — Available supplies."

                # 4. Daylight Signal Mirror V-Finger Aiming
                1. Hold a dedicated glass/acrylic mirror (with aiming grid) or polished metal blade 10 cm from your face and extend your other hand in a V-sign toward the target aircraft, boat, or distant ridge.
                2. Sight the aircraft or horizon directly between your two extended fingers, angling the mirror until the bright reflected sun spot lands right across your V-fingers.
                3. Sweep the reflected flash smoothly across the target in steady 3-burst SOS groups—a properly aimed mirror flash is visible 15–40+ km away even in slight haze.

                # 5. Morse SOS Cadence & Ground-to-Air Signals
                [figure:comms_morse_sos|International Morse SOS Pulse Timing & ICAO Ground Symbols]
                1. International distress uses the universal Group of Three rule: three whistle blasts, three bright flashes, three smoky green-bough fires in a triangle, or Morse S-O-S (• • •   — — —   • • •).
                2. Build ground-to-air markers on open snow, gravel bars, or clearings at least 3 meters tall with a 6:1 length-to-width ratio using contrasting dark pine boughs, bright tarps, or rock shadows.
                3. Lay standard ICAO symbols cleanly: large "V" = Require Assistance; large "X" = Require Medical Assistance; "N" = No; "Y" = Yes; clean "→" Arrow = Proceeding in This Direction.
            """.trimIndent()
        ),
        SeedArticle(
            title = "Map Reading, Weather & Natural Navigation",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            legacyTitles = listOf("Offline Navigation & Bearing Checks"),
            guideKey = "map_weather_nav",
            body = """
                # 1. Reading Topographic Contours & Terrain Features
                [figure:nav_topo_contours|Topographic Contours, Terrain Shapes & Compass Declination]
                1. Identify the five major terrain features on any topo sheet: Hill (closed concentric rings), Ridge (elongated contour fingers), Valley (V/U contours pointing uphill), Saddle (hourglass dip between two peaks), and Depression (hachured closed loops).
                2. Check the contour interval printed in the map margin first—closely packed brown lines mean steep cliffs or impassable gorges, while wide open spacing indicates gentle walkable slopes.
                3. Match thumb-tracking along handrails (streams, ridgelines, fence lines, trails) against map terrain as you hike rather than trusting mileage guesses alone.

                # 2. Compass Declination & Map Bearing Transfer
                WARNING: Ignoring local magnetic declination causes errors of 15°+—enough to miss a trail junction or safe pass by more than 250 meters every kilometer traveled.
                1. Align your baseplate compass straightedge from Start point to Destination on the map with the direction-of-travel arrow pointing forward.
                2. Rotate the housing bezel until its interior meridian lines match the vertical True North grid lines on the map (ignoring the floating needle during this step).
                3. Read the True bearing at the index line, then adjust for local declination: if declination is East, subtract it from map bearing ("East is Least"); if West, add it ("West is Best").
                4. Hold the compass flat away from steel knives, car keys, and phone speakers, then turn your whole body until the red magnetic needle sits centered inside the orienting outline ("Red in the Shed")—follow the direction arrow to a visible landmark ahead.
                5. Verify distance with pace counts (calibrate how many double-steps equal 100 m on flat vs. steep terrain) and keep backup waypoints exported offline as GPX.

                # 3. Cloud Warning Signs & Storm Safety
                [figure:nav_weather_clouds|Cloud Progression Warning Ladder & Barometer Trend]
                TIP: High mare's-tail cirrus thickening downward into gray cirrostratus (often with a sun/moon halo) signals an approaching wet front within 12–24 hours—pitch camp early.
                1. Fair-weather cumulus are puffy, flat-bottomed, isolated white clouds drifting slowly; storm buildup starts when vertical towers swell rapidly upward around midday into dark flat cumulonimbus anvils.
                2. Sudden wind direction shifts paired with dropping air pressure or cool valley gusts signal imminent squalls or cold fronts.
                3. Apply the 30/30 Lightning Rule: if flash-to-thunder takes 30 seconds or less (lightning <10 km away), descend exposed ridges, isolated tall trees, wet caves, and metal gear immediately; seek low dense timber of uniform height and wait 30 minutes after the last thunderclap.

                # 4. Shadow-Stick & Analog Watch Navigation
                [figure:nav_solar_celestial|Shadow-Stick East-West Line & Polaris True North]
                1. Plant a straight meter-long stick vertically in level dirt where its shadow falls clearly and mark the exact tip of the shadow with a pebble ("West").
                2. Wait 15–20 minutes as the sun moves, then mark the new shadow tip with a second pebble ("East").
                3. Lay a straight stick across both pebbles: the line always runs roughly West-to-East (first mark = West, second mark = East); standing with West on your left faces True North.
                4. With an analog watch (Northern Hemisphere, solar/standard time), point the hour hand toward the sun—halfway between the hour hand and 12 o'clock marks South.

                # 5. Celestial Bearings: Polaris & Southern Cross
                CHECKLIST: Clear night sky, bright 2-star sighting reference, mental check of seasonal horizon offset.
                1. In the Northern Hemisphere, locate the Big Dipper's outer two bowl stars ("Pointer Stars" Dubhe and Merak) and trace an imaginary straight line 5 times the distance between them to Polaris (North Star), sitting within 1° of True North.
                2. If clouds obscure the Big Dipper, locate the W-shaped Cassiopeia opposite Polaris across the pole—its central peak points generally toward Polaris.
                3. In the Southern Hemisphere, trace the long spine of the Southern Cross (Crux) 4.5 times its own length past the foot toward the two bright Pointer stars' perpendicular bisector, then drop straight down to the horizon for True South.
            """.trimIndent()
        ),
        SeedArticle(
            title = "Offline AI Model Guide & Benchmarks",
            category = "Field Guide",
            sourceKind = "FIELD_GUIDE",
            license = "CC BY-SA 4.0",
            guideKey = "ai_model_guide",
            body = """
                # 1. How Local Offline AI (GGUF) Models Work
                TIP: Offline AI models run 100% inside your phone's RAM and CPU with zero internet, zero tracking, and zero cloud limits—your device's free memory and processor speed directly control answer quality and speed.
                1. Every local GGUF model is defined by its parameter count (e.g., 360M, 0.6B, 1.7B, 3B) and quantization (e.g., Q4_K_M or Q3_K_S), which compresses neural weights so they fit in phone RAM.
                2. More parameters hold broader world knowledge, follow complex instructions more reliably, and stay coherent across longer prompts.
                3. Larger models require proportionally more free RAM and CPU bandwidth—if a model is too big for your phone's available memory, loading slows down, heats up the battery, or gets closed by Android.

                # 2. What Tiny Models (~209 MB / 360M) Are Actually For
                WARNING: Tiny models (~150–300 MB such as SmolLM2-360M) have a narrow context window and weak factual reasoning. Never rely on a tiny model as a standalone medical, survival, or navigation manual, and Knowledge Base RAG is intentionally locked off on low-tier models so long reference chunks never overflow or cause misleading replies.
                1. Ultra-compact models around ~209 MB exist for instant startup (<2 seconds) and tight 3–4 GB RAM devices where heavier models cannot stay loaded.
                2. Best uses for a ~209 MB model: rewriting or shortening rough field notes, drafting quick messages or checklists, polishing grammar, extracting simple keywords, and answering short single-step questions.
                3. Avoid using a ~209 MB model for multi-document analysis, deep troubleshooting, step-by-step math, or long chat threads—always double-check critical steps directly in your Library guides.

                # 3. Choosing the Right Model Tier for Your Device
                CHECKLIST: Compare model footprint against free RAM—always leave at least 1.5x to 2x the GGUF file size available in RAM for the context cache and Android system.
                1. Ultra-Tiny (~150–300 MB · 135M–360M, e.g., SmolLM2-360M Q3/Q4): Built for speed on 4 GB RAM devices, short utility drafts, and basic offline chat with Knowledge Base disabled.
                2. Compact (~350–550 MB · 0.5B–0.6B, e.g., Qwen3-0.6B, Qwen2.5-0.5B): Fast decode on 4–6 GB devices and noticeably cleaner phrasing for brief offline Q&A, still limited on long-context reasoning.
                3. Balanced (~700 MB–1.2 GB · 1B–1.7B, e.g., Llama-3.2-1B, Gemma-3-1B, Qwen3-1.7B): Recommended sweet spot for 6–8 GB+ phones; models at 1.5B–1.7B+ unlock grounded Knowledge Base RAG so Ask can retrieve and cite your Library guides and PDFs.
                4. Standard / Heavy (~1.8–2.6 GB+ · 3B+): Strongest reasoning, multi-document synthesis, and lower hallucination risk—best reserved for 8–12 GB+ phones or tablets.

                # 4. Quantization & CPU Speed (Q3 vs Q4 vs Q8)
                1. Q4_K_M / Q4_0 is the default sweet spot: 4-bit weights preserve nearly all reasoning quality of the original model while fitting comfortably on mobile phones.
                2. Q3_K_S / Q3_K_M shrinks file size further (such as ~209 MB builds) so 3–4 GB RAM phones can load the model, at the cost of higher repetition and weaker accuracy.
                3. Q8_0 keeps near-full precision and double the RAM footprint—only pick Q8 on 12 GB+ devices with extra storage.
                4. Look for ARM dotprod or i8mm SIMD support in your device benchmark below: modern ARMv8.2+ chips decode GGUF models 2x–3x faster than older CPUs.

                # 5. Using the Benchmark Tool to Pick Your Best LLM
                TIP: Tap the Benchmark button above to measure your live RAM headroom, CPU SIMD extensions, storage throughput, and real token/sec generation speed before downloading large GGUF packs.
                1. Run On-Device Micro-Benchmarks first to see your Hardware Tier (4GB Compact, 8GB Mid, or 12GB+ Pro) and actual free memory.
                2. Load any GGUF model and run Thread Sweep (2 / 4 / 6 threads) to find your phone's fastest configuration without thermal throttling.
                3. Target at least 8–12+ tok/s for comfortable real-time reading; if your device measures under 4 tok/s on a large model, step down one size tier (for example 3B -> 1.7B -> 0.6B -> 360M) for a smooth offline experience.
            """.trimIndent()
        )
    )


    val starterPacks: List<PackEntryEntity> = listOf(
        PackEntryEntity(
            id = "qwen3-0.6b-q4",
            name = "Qwen3-0.6B Instruct (Q4_0)",
            kind = "LLM",
            sizeMb = 480,
            minRamMb = 1500,
            license = "Apache-2.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Ultra-compact default LLM for 4 GB devices. Fast ARM NEON/KleidiAI decode for triage summaries & grounded RAG.",
            expectedExtension = "gguf"
        ),
        PackEntryEntity(
            id = "smollm2-360m-q4",
            name = "SmolLM2-360M Instruct (Q4_K_M)",
            kind = "LLM",
            sizeMb = 270,
            minRamMb = 1000,
            license = "Apache-2.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Minimum-footprint fallback model for tight RAM budgets and instant load/unload cycles.",
            expectedExtension = "gguf"
        ),
        PackEntryEntity(
            id = "qwen3-1.7b-q4",
            name = "Qwen3-1.7B Instruct (Q4_K_M)",
            kind = "LLM",
            sizeMb = 1120,
            minRamMb = 3200,
            license = "Apache-2.0",
            licenseWarning = false,
            recommendedTier = "8GB",
            summary = "Stronger reasoning and longer synthesis for 8 GB+ phones and tablets.",
            expectedExtension = "gguf"
        ),
        PackEntryEntity(
            id = "gemma3-1b-q4",
            name = "Gemma 3 1B IT (Q4_K_M)",
            kind = "LLM",
            sizeMb = 760,
            minRamMb = 2400,
            license = "Gemma ToU",
            licenseWarning = true,
            recommendedTier = "8GB",
            summary = "Optional user-supplied model. Non-OSI license — never bundled in F-Droid builds.",
            expectedExtension = "gguf"
        ),
        PackEntryEntity(
            id = "minilm-l6-int8",
            name = "all-MiniLM-L6-v2 (INT8)",
            kind = "EMBED",
            sizeMb = 22,
            minRamMb = 120,
            license = "Apache-2.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Compact 384-d semantic embedding model for sqlite-vec hybrid document RAG.",
            expectedExtension = "onnx"
        ),
        PackEntryEntity(
            id = "wikimed-mini-zim",
            name = "Wikimed Medical Mini (ZIM)",
            kind = "ZIM",
            sizeMb = 180,
            minRamMb = 120,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Offline medical encyclopedia subset readable directly via libzim with zero HTTP server.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "wikivoyage-mini-zim",
            name = "Wikivoyage Travel Mini (ZIM)",
            kind = "ZIM",
            sizeMb = 320,
            minRamMb = 150,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Offline travel, emergency embassies, and regional field guides.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "regional-osm-pmtiles",
            name = "Regional Topo Extract (PMTiles)",
            kind = "PMTILES",
            sizeMb = 190,
            minRamMb = 240,
            license = "ODbL (OSM)",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Single-file offline vector map archive streamed via pmtiles://file:// in MapLibre Native.",
            expectedExtension = "pmtiles"
        ),
        PackEntryEntity(
            id = "woodworking-se-zim",
            name = "Woodworking Guides (ZIM)",
            kind = "ZIM",
            sizeMb = 95,
            minRamMb = 120,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Offline joinery, hand tools, lumber selection, jigs, and finishing Q&A from Woodworking Stack Exchange.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "diy-home-se-zim",
            name = "DIY & Home Improvement (ZIM)",
            kind = "ZIM",
            sizeMb = 420,
            minRamMb = 140,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Practical carpentry, plumbing, electrical safety, insulation, and home repair knowledge base.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "ifixit-repair-zim",
            name = "iFixit Repair Manuals (ZIM)",
            kind = "ZIM",
            sizeMb = 2600,
            minRamMb = 180,
            license = "CC BY-NC-SA 3.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Step-by-step teardown and repair guides for electronics, appliances, tools, and field gear.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "cooking-recipes-se-zim",
            name = "Cooking Recipes & Techniques (ZIM)",
            kind = "ZIM",
            sizeMb = 160,
            minRamMb = 120,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Offline recipes, ingredient substitutions, food preservation, fermentation, and safe cooking temperatures.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "wikibooks-cookbook-zim",
            name = "Wikibooks Manuals & Cookbook (ZIM)",
            kind = "ZIM",
            sizeMb = 380,
            minRamMb = 140,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Community textbooks covering cooking recipes, crafts, first aid, electronics, and self-reliance.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "outdoors-survival-se-zim",
            name = "Survival & Great Outdoors (ZIM)",
            kind = "ZIM",
            sizeMb = 130,
            minRamMb = 120,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Shelter building, fire craft, knots, water sourcing, trail navigation, and backcountry safety.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "ready-gov-prep-zim",
            name = "Emergency Prep & Ready.gov (ZIM)",
            kind = "ZIM",
            sizeMb = 110,
            minRamMb = 120,
            license = "Public Domain",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Disaster readiness, emergency kits, flood/earthquake response, power outages, and family evacuation plans.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "fas-military-med-zim",
            name = "Army & Military Field Medicine (ZIM)",
            kind = "ZIM",
            sizeMb = 450,
            minRamMb = 140,
            license = "Public Domain",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Public-domain military medical, field hygiene, trauma stabilization, and expeditionary manuals.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "gardening-homestead-se-zim",
            name = "Gardening & Homesteading (ZIM)",
            kind = "ZIM",
            sizeMb = 210,
            minRamMb = 120,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Soil care, seed saving, composting, crop rotation, pests, and growing food offline.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "electronics-se-zim",
            name = "Electronics & Wiring (ZIM)",
            kind = "ZIM",
            sizeMb = 490,
            minRamMb = 150,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Solar circuits, battery packs, wiring troubleshooting, microcontrollers, and off-grid power basics.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "amateur-radio-se-zim",
            name = "Ham & Amateur Radio Comms (ZIM)",
            kind = "ZIM",
            sizeMb = 75,
            minRamMb = 120,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Antenna building, VHF/UHF/HF propagation, repeaters, and emergency off-grid radio communication.",
            expectedExtension = "zim"
        ),
        PackEntryEntity(
            id = "mechanics-auto-se-zim",
            name = "Vehicle & Motor Repair (ZIM)",
            kind = "ZIM",
            sizeMb = 260,
            minRamMb = 140,
            license = "CC BY-SA 4.0",
            licenseWarning = false,
            recommendedTier = "4GB",
            summary = "Engine diagnostics, electrical faults, brakes, fluids, and roadside maintenance Q&A.",
            expectedExtension = "zim"
        )
    )

    val starterPins: List<FieldPinEntity> = emptyList()

    val roadmapTasks: List<RoadmapTaskEntity> = listOf(
        RoadmapTaskEntity("p0_ndk", 0, "Phase 0 · Discovery & PoCs", "Cross-compile llama.cpp (NEON/KleidiAI, 16 KB aligned)", "Runs 10x load/unload on 4 GB phone with 0 leaks"),
        RoadmapTaskEntity("p0_zim", 0, "Phase 0 · Discovery & PoCs", "Verify libzim + WebResourceRequest interceptor", "Opens .zim offline with zero localhost TCP port"),
        RoadmapTaskEntity("p0_embed", 0, "Phase 0 · Discovery & PoCs", "Benchmark GGUF embedder vs ONNX MiniLM INT8", "Winner selected by APK delta & p95 latency"),
        RoadmapTaskEntity("p0_map", 0, "Phase 0 · Discovery & PoCs", "Render local .pmtiles via MapLibre v11.7+", "Airplane Mode render with bundled local glyphs"),
        RoadmapTaskEntity("p1_shell", 1, "Phase 1 · Offline Chat Shell", "Compose M3 shell + Engine Lease Governor", "4 GB mutex prevents concurrent heavy loads"),
        RoadmapTaskEntity("p1_packs", 1, "Phase 1 · Offline Chat Shell", "Resumable pack manager + SHA-256 + SAF import", "Corrupt file rejected before atomic rename"),
        RoadmapTaskEntity("p1_chat", 1, "Phase 1 · Offline Chat Shell", "Streaming Qwen3-0.6B chat + Room history", "≥8 tok/s & ≤2.5 s TTFT on 4 GB Tier A"),
        RoadmapTaskEntity("p2_reader", 2, "Phase 2 · Kiwix Knowledge", "Native ZIM search, bookmarks & serif reader", "Search returns <300 ms on 1–5 GB archive"),
        RoadmapTaskEntity("p2_bridge", 2, "Phase 2 · Kiwix Knowledge", "One-tap Cite & Ask passage handoff", "Cleanly swaps ZIM WebView lease → LLM"),
        RoadmapTaskEntity("p3_map", 3, "Phase 3 · Offline Maps", "Offline PMTiles viewer + local FTS5 gazetteer", "≥45 FPS pan/zoom with zero ANRs"),
        RoadmapTaskEntity("p3_pins", 3, "Phase 3 · Offline Maps", "Field pins, Haversine bearing & GPX export", "Verified coordinate import/export offline"),
        RoadmapTaskEntity("p4_ingest", 4, "Phase 4 · Document RAG", "SAF PDF/MD/TXT chunker + WorkManager queue", "200-page PDF indexed under thermal budget"),
        RoadmapTaskEntity("p4_hybrid", 4, "Phase 4 · Document RAG", "FTS5 + sqlite-vec RRF hybrid retriever", "≤400 ms p95 over 5k chunks + clickable [n]"),
        RoadmapTaskEntity("p5_sec", 5, "Phase 5 · Hardening & v1.0", "Zero-INTERNET air-gapped flavor & packet audit", "Verified 0 outbound bytes & GPL-3.0 notices"),
        RoadmapTaskEntity("p5_fdroid", 5, "Phase 5 · Hardening & v1.0", "Reproducible F-Droid build + 24 h soak test", "Public v1.0 release on GitHub & F-Droid")
    )
}
