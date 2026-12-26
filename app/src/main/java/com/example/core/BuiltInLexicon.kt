package com.example.core

/**
 * Curated offline bilingual (Indonesian & English) starter lexicon so the Dictionary mode
 * of the Field Toolkit works instantly on first launch before importing StarDict/JSON packs.
 */
object BuiltInLexicon {

    private const val SRC = "Built-in Lexicon"

    val entries: List<DictionaryEntry> = listOf(
        // --- Indonesian core & everyday words ---
        DictionaryEntry(
            headword = "rumah",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈru.mah/",
            definitions = listOf(
                "A building for human habitation; a house or home.",
                "A dwelling place, shelter, or family household."
            ),
            synonyms = listOf("kediaman", "hunian", "tempat tinggal", "wisma"),
            antonyms = listOf("luar", "jalanan"),
            examples = listOf(
                "Saya mau pergi ke rumah. (I want to go home.)",
                "Rumah itu berdiri di tepi sungai. (That house stands by the river.)"
            ),
            etymology = "From Proto-Austronesian *Rumaq (dwelling, house).",
            inflections = listOf("perumahan", "rumahnya", "rumahku", "rumahmu"),
            quickGloss = "house / home",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "saya",
            languageCode = "id",
            partOfSpeech = "pronoun",
            pronunciation = "/ˈsa.ja/",
            definitions = listOf(
                "First-person singular pronoun meaning 'I' or 'me' (polite/standard register)."
            ),
            synonyms = listOf("aku", "diriku"),
            antonyms = listOf("kamu", "anda"),
            examples = listOf("Saya sedang membaca peta. (I am reading the map.)"),
            etymology = "From Sanskrit sahāya (companion/helper), adopted in Malay as a polite pronoun.",
            inflections = listOf("ku"),
            quickGloss = "I / me (polite)",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "mau",
            languageCode = "id",
            partOfSpeech = "auxiliary / verb",
            pronunciation = "/ˈma.u/",
            definitions = listOf(
                "To want, wish, or be willing to do something.",
                "Indicates near-future intention in colloquial Indonesian."
            ),
            synonyms = listOf("ingin", "hendak", "bersedia"),
            antonyms = listOf("enggan", "menolak"),
            examples = listOf("Saya mau minum air. (I want to drink water.)"),
            etymology = "From Malay mahu (to wish, intend).",
            inflections = listOf("kemauan", "maunya"),
            quickGloss = "want / will",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "pergi",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈpər.ɡi/",
            definitions = listOf(
                "To go, leave, or depart from one place to another."
            ),
            synonyms = listOf("berangkat", "keluar", "menuju"),
            antonyms = listOf("pulang", "datang", "tinggal"),
            examples = listOf("Kami pergi ke puncak sebelum fajar. (We head to the summit before dawn.)"),
            etymology = "From Malay pergi.",
            inflections = listOf("bepergian", "kepergian"),
            quickGloss = "go / depart",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "ke",
            languageCode = "id",
            partOfSpeech = "preposition",
            pronunciation = "/kə/",
            definitions = listOf(
                "Indicates direction or destination toward a place, person, or goal ('to', 'toward')."
            ),
            synonyms = listOf("menuju"),
            antonyms = listOf("dari"),
            examples = listOf("Belok ke utara di persimpangan. (Turn north at the junction.)"),
            etymology = "From Proto-Malayo-Polynesian *ka.",
            quickGloss = "to / toward",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "air",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈa.ir/",
            definitions = listOf(
                "Clear liquid essential for life; water.",
                "Body of water such as a spring, river, or rain."
            ),
            synonyms = listOf("tirta", "banyu"),
            antonyms = listOf("kering", "padat"),
            examples = listOf("Rebus air selama satu menit sebelum diminum. (Boil water for one minute before drinking.)"),
            etymology = "From Proto-Austronesian *waSiR.",
            inflections = listOf("perairan", "mengairi", "airnya"),
            quickGloss = "water",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "api",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈa.pi/",
            definitions = listOf(
                "Combustion producing heat, light, and flame; fire."
            ),
            synonyms = listOf("nyala", "bara", "kobaran"),
            antonyms = listOf("es", "air"),
            examples = listOf("Jauhkan tenda dari api unggun. (Keep the tent away from the campfire.)"),
            etymology = "From Proto-Austronesian *Sapuy.",
            inflections = listOf("perapian", "berapi"),
            quickGloss = "fire / flame",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "makan",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈma.kan/",
            definitions = listOf("To eat or consume food for nourishment."),
            synonyms = listOf("santap", "melahap"),
            antonyms = listOf("puasa", "lapar"),
            examples = listOf("Kita makan siang di pos pertama. (We eat lunch at the first post.)"),
            inflections = listOf("makanan", "memakan", "termakan"),
            quickGloss = "eat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "minum",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈmi.num/",
            definitions = listOf("To drink a liquid."),
            synonyms = listOf("meneguk", "menyeruput"),
            antonyms = listOf("haus"),
            examples = listOf("Minum air bersih setiap jam. (Drink clean water every hour.)"),
            inflections = listOf("minuman", "meminum"),
            quickGloss = "drink",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "jalan",
            languageCode = "id",
            partOfSpeech = "noun / verb",
            pronunciation = "/ˈdʒa.lan/",
            definitions = listOf(
                "A road, path, trail, or route.",
                "To walk, move forward, or function."
            ),
            synonyms = listOf("rute", "jalur", "lintasan", "berjalan"),
            antonyms = listOf("berhenti", "buntu"),
            examples = listOf("Ikuti jalan setapak ke timur. (Follow the footpath east.)"),
            inflections = listOf("berjalan", "perjalanan", "menjalankan"),
            quickGloss = "road / path / walk",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "hujan",
            languageCode = "id",
            partOfSpeech = "noun / verb",
            pronunciation = "/ˈhu.dʒan/",
            definitions = listOf(
                "Precipitation falling as liquid water drops from clouds; rain."
            ),
            synonyms = listOf("gerimis", "deras", "curah"),
            antonyms = listOf("cerah", "kemarau"),
            examples = listOf("Rapat ditunda karena hujan deras. (The meeting was postponed due to heavy rain.)"),
            inflections = listOf("kehujanan", "penghujan", "menghujani"),
            quickGloss = "rain",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "tolong",
            languageCode = "id",
            partOfSpeech = "verb / interjection",
            pronunciation = "/ˈto.lɔŋ/",
            definitions = listOf(
                "To help or assist someone in need.",
                "Polite request marker meaning 'please'."
            ),
            synonyms = listOf("bantu", "pertolongan", "mohon"),
            antonyms = listOf("abaikan", "halangi"),
            examples = listOf("Tolong kirim lokasi koordinat Anda. (Please send your coordinates.)"),
            inflections = listOf("menolong", "pertolongan", "penolong"),
            quickGloss = "help / please",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "aman",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/ˈa.man/",
            definitions = listOf("Safe, secure, free from danger or harm."),
            synonyms = listOf("selamat", "terlindungi", "tentram"),
            antonyms = listOf("bahaya", "rawan", "berisiko"),
            examples = listOf("Jalur ini aman dilalui saat siang. (This trail is safe during daytime.)"),
            etymology = "From Arabic amān (safety, peace).",
            inflections = listOf("keamanan", "mengamankan"),
            quickGloss = "safe / secure",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "bahaya",
            languageCode = "id",
            partOfSpeech = "noun / adjective",
            pronunciation = "/baˈha.ja/",
            definitions = listOf("Danger, hazard, or risk of injury or loss."),
            synonyms = listOf("ancaman", "risiko", "darurat"),
            antonyms = listOf("aman", "selamat"),
            examples = listOf("Waspada bahaya longsor setelah hujan. (Watch for landslide hazards after rain.)"),
            etymology = "From Sanskrit bhaya (fear, peril).",
            inflections = listOf("berbahaya", "membahayakan"),
            quickGloss = "danger / hazard",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "obat",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈo.bat/",
            definitions = listOf("Medicine, remedy, or therapeutic drug used to treat illness or injury."),
            synonyms = listOf("penawar", "terapi", "resep"),
            examples = listOf("Simpan obat di tempat kering dan sejuk. (Store medicine in a cool, dry place.)"),
            inflections = listOf("berobat", "mengobati", "pengobatan"),
            quickGloss = "medicine / remedy",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "dokter",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈdɔk.tər/",
            definitions = listOf("A licensed medical practitioner; doctor or physician."),
            synonyms = listOf("tabib", "medis", "spesialis"),
            examples = listOf("Hubungi dokter terdekat untuk luka berat. (Contact the nearest doctor for severe wounds.)"),
            etymology = "From Dutch dokter / Latin doctor (teacher).",
            quickGloss = "doctor / physician",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "utara",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/uˈta.ra/",
            definitions = listOf("The cardinal compass direction north (0° / 360°)."),
            antonyms = listOf("selatan"),
            examples = listOf("Arah jarum kompas menunjuk ke utara. (The compass needle points north.)"),
            etymology = "From Sanskrit uttara (north, upper).",
            quickGloss = "north",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "selatan",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/səˈla.tan/",
            definitions = listOf("The cardinal compass direction south (180°)."),
            antonyms = listOf("utara"),
            examples = listOf("Sungai mengalir menuju selatan. (The river flows south.)"),
            quickGloss = "south",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "timur",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈti.mur/",
            definitions = listOf("The cardinal compass direction east (90°), where the sun rises."),
            antonyms = listOf("barat"),
            examples = listOf("Matahari terbit di sebelah timur. (The sun rises in the east.)"),
            quickGloss = "east",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "barat",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈba.rat/",
            definitions = listOf("The cardinal compass direction west (270°), where the sun sets."),
            antonyms = listOf("timur"),
            examples = listOf("Awan gelap datang dari barat. (Dark clouds are coming from the west.)"),
            quickGloss = "west",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "tenda",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈten.da/",
            definitions = listOf("A portable canvas or nylon shelter supported by poles; tent."),
            synonyms = listOf("kemah", "tempat berteduh"),
            examples = listOf("Dirikan tenda di tanah yang rata dan tinggi. (Pitch the tent on level, high ground.)"),
            etymology = "From Portuguese tenda / Latin tendere (to stretch).",
            quickGloss = "tent / shelter",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "luka",
            languageCode = "id",
            partOfSpeech = "noun / verb",
            pronunciation = "/ˈlu.ka/",
            definitions = listOf("An injury to body tissue such as a cut, tear, or burn; wound."),
            synonyms = listOf("cedera", "goresan", "terluka"),
            antonyms = listOf("sembuh", "sehat"),
            examples = listOf("Bersihkan luka dengan air mengalir. (Clean the wound with running water.)"),
            inflections = listOf("terluka", "melukai"),
            quickGloss = "wound / injury",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "sinyal",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈsi.ɲal/",
            definitions = listOf("A transmitted sign, radio wave, or beacon used for communication."),
            synonyms = listOf("isyarat", "tanda", "gelombang"),
            examples = listOf("Gunakan cermin untuk sinyal darurat. (Use a mirror for emergency signaling.)"),
            quickGloss = "signal / beacon",
            sourceLabel = SRC
        ),

        // --- English core & field/survival vocabulary ---
        DictionaryEntry(
            headword = "resilient",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/rɪˈzɪl.jənt/",
            definitions = listOf(
                "Able to withstand or recover quickly from difficult conditions, stress, or failure.",
                "Capable of springing back into original shape after bending or compression."
            ),
            synonyms = listOf("tough", "adaptable", "hardy", "flexible", "buoyant"),
            antonyms = listOf("fragile", "brittle", "vulnerable", "rigid"),
            examples = listOf(
                "An offline toolkit keeps navigation resilient when cell towers fail.",
                "She remained resilient through the storm."
            ),
            etymology = "From Latin resilīre ('to leap back, recoil'), from re- + salīre ('to jump').",
            inflections = listOf("resilience", "resiliently"),
            quickGloss = "tangguh / ulet",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "run",
            languageCode = "en",
            partOfSpeech = "verb / noun",
            pronunciation = "/rʌn/",
            definitions = listOf(
                "To move swiftly on foot faster than a walk.",
                "To operate, function, or execute (a device, program, or system).",
                "A continuous stretch, route, or period of activity."
            ),
            synonyms = listOf("sprint", "jog", "operate", "execute", "manage"),
            antonyms = listOf("stop", "walk", "halt", "idle"),
            examples = listOf(
                "This map engine runs completely offline.",
                "We made a quick run to the creek for water."
            ),
            etymology = "From Old English rinnan / iernan (to flow, move rapidly).",
            inflections = listOf("runs", "ran", "running", "runner"),
            quickGloss = "berlari / berjalan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "house",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/haʊs/",
            definitions = listOf(
                "A building designed for human habitation; a dwelling or home.",
                "To provide shelter, accommodation, or protective storage for."
            ),
            synonyms = listOf("home", "dwelling", "residence", "shelter", "abode"),
            antonyms = listOf("outdoors", "wilderness"),
            examples = listOf("They reached the house before nightfall."),
            etymology = "From Old English hūs (dwelling, shelter).",
            inflections = listOf("houses", "housed", "housing"),
            quickGloss = "rumah / tempat tinggal",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "home",
            languageCode = "en",
            partOfSpeech = "noun / adverb",
            pronunciation = "/hoʊm/",
            definitions = listOf(
                "The place where one lives permanently; a base or safe refuge.",
                "To or toward one's residence or base."
            ),
            synonyms = listOf("house", "residence", "base", "haven"),
            antonyms = listOf("away", "abroad"),
            examples = listOf("I want to go home before dark."),
            etymology = "From Old English hām (village, dwelling).",
            inflections = listOf("homes", "homing"),
            quickGloss = "rumah / pulang",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "water",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/ˈwɔː.tər/",
            definitions = listOf(
                "A colorless, transparent, odorless liquid (H₂O) essential for all known life.",
                "To supply liquid to plants, animals, or soil."
            ),
            synonyms = listOf("aqua", "fluid", "hydration", "rain"),
            antonyms = listOf("drought", "dryness"),
            examples = listOf("Filter and boil surface water before drinking."),
            etymology = "From Old English wæter, Proto-Germanic *watōr.",
            inflections = listOf("waters", "watered", "watering"),
            quickGloss = "air",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "shelter",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/ˈʃɛl.tər/",
            definitions = listOf(
                "A structure or natural cover giving protection from weather or danger.",
                "To take refuge or protect from wind, rain, sun, or cold."
            ),
            synonyms = listOf("refuge", "cover", "haven", "tent", "bivouac"),
            antonyms = listOf("exposure", "open"),
            examples = listOf("Build windproof shelter well above the dry creek bed."),
            etymology = "Probably from Old English scield (shield) + truma (troop/fortification).",
            inflections = listOf("shelters", "sheltered", "sheltering"),
            quickGloss = "tempat berlindung / tenda",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "compass",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/ˈkʌm.pəs/",
            definitions = listOf(
                "A navigation instrument containing a magnetized pointer showing magnetic north and bearings."
            ),
            synonyms = listOf("bearing dial", "navigator", "needle"),
            examples = listOf("Adjust your compass for local magnetic declination."),
            etymology = "From Old French compas (circle, measure), Latin com- + passus (step).",
            inflections = listOf("compasses"),
            quickGloss = "kompas",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "bearing",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/ˈbɛər.ɪŋ/",
            definitions = listOf(
                "The horizontal direction or angle of a landmark relative to north, measured in degrees (0°–360°).",
                "One's awareness of position and direction."
            ),
            synonyms = listOf("heading", "azimuth", "course", "direction"),
            examples = listOf("Lock a 045° bearing toward the ridge saddle."),
            inflections = listOf("bearings"),
            quickGloss = "arah / azimuth",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "triage",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/triˈɑːʒ/",
            definitions = listOf(
                "The rapid sorting of patients or injuries by severity to prioritize urgent care when resources are limited."
            ),
            synonyms = listOf("prioritization", "sorting", "assessment"),
            examples = listOf("Perform airway and bleeding triage first."),
            etymology = "From French trier (to sort, select).",
            inflections = listOf("triaged", "triaging"),
            quickGloss = "triase / pemilahan darurat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "signal",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/ˈsɪɡ.nəl/",
            definitions = listOf(
                "A gesture, sound, flash, or radio transmission conveying information or warning."
            ),
            synonyms = listOf("beacon", "cue", "alert", "transmission"),
            examples = listOf("Three short flashes repeated is the international SOS signal."),
            etymology = "From Latin signālis (pertaining to a sign).",
            inflections = listOf("signals", "signaled", "signaling"),
            quickGloss = "sinyal / isyarat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "rain",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/reɪn/",
            definitions = listOf(
                "Liquid water droplets condensing from atmospheric vapor and falling under gravity."
            ),
            synonyms = listOf("rainfall", "downpour", "shower", "drizzle"),
            antonyms = listOf("sunshine", "drought"),
            examples = listOf("The meeting was postponed due to rain."),
            etymology = "From Old English regn, Proto-Germanic *regną.",
            inflections = listOf("rains", "rained", "raining", "rainy"),
            quickGloss = "hujan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "meeting",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/ˈmiː.tɪŋ/",
            definitions = listOf(
                "A scheduled assembly or gathering of people for discussion, briefing, or decision-making."
            ),
            synonyms = listOf("gathering", "assembly", "briefing", "session"),
            examples = listOf("The morning safety meeting starts at 07:00."),
            inflections = listOf("meetings"),
            quickGloss = "rapat / pertemuan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "postpone",
            languageCode = "en",
            partOfSpeech = "verb",
            pronunciation = "/poʊstˈpoʊn/",
            definitions = listOf(
                "To arrange for an event or task to happen at a later time; to delay or defer."
            ),
            synonyms = listOf("delay", "defer", "reschedule", "adjourn"),
            antonyms = listOf("advance", "expedite", "proceed"),
            examples = listOf("The meeting was postponed due to rain."),
            etymology = "From Latin postpōnere (to place after).",
            inflections = listOf("postpones", "postponed", "postponing", "postponement"),
            quickGloss = "menunda / ditunda",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "storm",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/stɔːrm/",
            definitions = listOf(
                "A violent atmospheric disturbance marked by strong winds, heavy rain, thunder, or snow."
            ),
            synonyms = listOf("tempest", "squall", "gale", "cyclone"),
            antonyms = listOf("calm", "stillness"),
            examples = listOf("A rapid 4 hPa barometric drop signals an approaching storm."),
            inflections = listOf("storms", "stormy", "stormed"),
            quickGloss = "badai",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "battery",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/ˈbæt.ər.i/",
            definitions = listOf(
                "A container of one or more electrochemical cells converting stored chemical energy into electricity."
            ),
            synonyms = listOf("cell", "power pack", "accumulator"),
            examples = listOf("Keep spare batteries warm inside your jacket in freezing weather."),
            inflections = listOf("batteries"),
            quickGloss = "baterai / aki",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "solar",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/ˈsoʊ.lər/",
            definitions = listOf(
                "Relating to or powered by radiant energy emitted from the sun."
            ),
            synonyms = listOf("photovoltaic", "sun-powered"),
            examples = listOf("Angle the solar panel perpendicular to midday sun."),
            etymology = "From Latin sōlāris, from sōl (sun).",
            quickGloss = "surya / tenaga matahari",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "north",
            languageCode = "en",
            partOfSpeech = "noun / adjective",
            pronunciation = "/nɔːrθ/",
            definitions = listOf("The cardinal direction toward the Earth's geographic North Pole (0°)."),
            antonyms = listOf("south"),
            examples = listOf("True north differs from magnetic north by declination."),
            inflections = listOf("northern", "northward"),
            quickGloss = "utara",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "south",
            languageCode = "en",
            partOfSpeech = "noun / adjective",
            pronunciation = "/saʊθ/",
            definitions = listOf("The cardinal direction opposite north (180°)."),
            antonyms = listOf("north"),
            inflections = listOf("southern", "southward"),
            quickGloss = "selatan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "east",
            languageCode = "en",
            partOfSpeech = "noun / adjective",
            pronunciation = "/iːst/",
            definitions = listOf("The cardinal direction where the sun rises (90°)."),
            antonyms = listOf("west"),
            inflections = listOf("eastern", "eastward"),
            quickGloss = "timur",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "west",
            languageCode = "en",
            partOfSpeech = "noun / adjective",
            pronunciation = "/wɛst/",
            definitions = listOf("The cardinal direction where the sun sets (270°)."),
            antonyms = listOf("east"),
            inflections = listOf("western", "westward"),
            quickGloss = "barat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "help",
            languageCode = "en",
            partOfSpeech = "verb / noun",
            pronunciation = "/hɛlp/",
            definitions = listOf("To assist, rescue, or make it easier for someone to do something."),
            synonyms = listOf("assist", "aid", "support", "rescue"),
            antonyms = listOf("hinder", "obstruct"),
            examples = listOf("Call for help immediately if someone loses consciousness."),
            inflections = listOf("helps", "helped", "helping", "helpful"),
            quickGloss = "tolong / bantuan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "wound",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/wuːnd/",
            definitions = listOf("An injury involving a break, cut, or damage to skin or underlying tissue."),
            synonyms = listOf("injury", "laceration", "lesion", "trauma"),
            examples = listOf("Apply direct pressure to control bleeding from the wound."),
            inflections = listOf("wounds", "wounded"),
            quickGloss = "luka",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "fire",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/faɪər/",
            definitions = listOf("Rapid oxidation producing sustained heat, flames, and light."),
            synonyms = listOf("flame", "blaze", "ember", "campfire"),
            examples = listOf("Fully drown the fire and stir ashes until cool to the touch."),
            inflections = listOf("fires", "fired", "firing"),
            quickGloss = "api",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "knot",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/nɒt/",
            definitions = listOf(
                "A fastening formed by looping and tightening rope, cord, or webbing.",
                "A unit of speed equal to one nautical mile per hour (1.852 km/h)."
            ),
            synonyms = listOf("hitch", "bend", "loop", "tie"),
            examples = listOf("Tie a bowline knot to form a secure non-slip loop."),
            inflections = listOf("knots", "knotted", "knotting"),
            quickGloss = "simpul / ikatan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "map",
            languageCode = "en",
            partOfSpeech = "noun / verb",
            pronunciation = "/mæp/",
            definitions = listOf("A diagrammatic representation of terrain, roads, water, and elevation."),
            synonyms = listOf("chart", "atlas", "topo"),
            examples = listOf("Orient your paper map so contour lines match surrounding ridges."),
            inflections = listOf("maps", "mapped", "mapping"),
            quickGloss = "peta",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "radio",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/ˈreɪ.di.oʊ/",
            definitions = listOf("Communication via electromagnetic waves without wires or cellular towers."),
            synonyms = listOf("transceiver", "VHF", "UHF", "wireless"),
            examples = listOf("Monitor emergency radio channels at the top of every hour."),
            inflections = listOf("radios"),
            quickGloss = "radio / HT",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "safe",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/seɪf/",
            definitions = listOf("Protected from or not exposed to danger, harm, or risk."),
            synonyms = listOf("secure", "protected", "harmless"),
            antonyms = listOf("dangerous", "hazardous", "unsafe"),
            examples = listOf("Confirm the slope angle is safe before crossing."),
            inflections = listOf("safety", "safely"),
            quickGloss = "aman / selamat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "danger",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/ˈdeɪn.dʒər/",
            definitions = listOf("The possibility of suffering harm, injury, or severe peril."),
            synonyms = listOf("hazard", "peril", "risk", "threat"),
            antonyms = listOf("safety", "security"),
            examples = listOf("Lightning poses severe danger on exposed ridges."),
            inflections = listOf("dangerous", "dangerously"),
            quickGloss = "bahaya",
            sourceLabel = SRC
        ),

        // --- High-frequency English colors, prepositions, directions & everyday verbs ---
        DictionaryEntry(
            headword = "red",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/rɛd/",
            definitions = listOf(
                "Of the color at the end of the visible spectrum next to orange, like blood or ripe tomatoes.",
                "A primary pigment or hue used to indicate urgency, stop signals, or hazard warnings."
            ),
            synonyms = listOf("crimson", "scarlet", "ruby", "vermilion"),
            antonyms = listOf("green", "blue"),
            examples = listOf(
                "Follow the red trail markers along the ridge.",
                "Red warning tags mark unsafe equipment."
            ),
            etymology = "From Old English rēad, Proto-Germanic *raudaz.",
            inflections = listOf("redder", "reddest", "reddish", "redness"),
            quickGloss = "merah",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "blue",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/bluː/",
            definitions = listOf("Of a color intermediate between green and violet, like a clear daytime sky or deep water."),
            synonyms = listOf("azure", "cobalt", "indigo", "navy"),
            examples = listOf("Look for the blue trail blazes near the creek."),
            inflections = listOf("bluer", "bluest", "bluish"),
            quickGloss = "biru",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "green",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ɡriːn/",
            definitions = listOf("Of the color between blue and yellow in the spectrum, typical of leaves and grass."),
            synonyms = listOf("emerald", "olive", "verdant"),
            examples = listOf("Green status means the offline pack is verified."),
            inflections = listOf("greener", "greenest", "greenish"),
            quickGloss = "hijau",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "yellow",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈjɛl.oʊ/",
            definitions = listOf("Of the color between green and orange, like sunlight or lemons."),
            synonyms = listOf("amber", "gold", "ochre"),
            examples = listOf("Yellow markers indicate caution."),
            quickGloss = "kuning",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "black",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/blæk/",
            definitions = listOf("Of the very darkest color owing to the absence or complete absorption of light."),
            synonyms = listOf("ebony", "jet", "charcoal"),
            antonyms = listOf("white", "bright"),
            quickGloss = "hitam",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "white",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/waɪt/",
            definitions = listOf("Of the lightest color, reflecting nearly all visible wavelengths, like fresh snow or milk."),
            synonyms = listOf("ivory", "snowy", "chalky"),
            antonyms = listOf("black", "dark"),
            quickGloss = "putih",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "left",
            languageCode = "en",
            partOfSpeech = "adjective / adverb / noun",
            pronunciation = "/lɛft/",
            definitions = listOf(
                "On, toward, or relating to the side of a person or object facing west when looking north.",
                "Remaining or still present after others have gone or been used."
            ),
            synonyms = listOf("port", "sinister", "remaining"),
            antonyms = listOf("right", "starboard"),
            examples = listOf(
                "Read the map coordinates from left to right.",
                "Turn left at the stone cairn."
            ),
            quickGloss = "kiri / tersisa",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "right",
            languageCode = "en",
            partOfSpeech = "adjective / adverb / noun",
            pronunciation = "/raɪt/",
            definitions = listOf(
                "On, toward, or relating to the side facing east when looking north.",
                "Morally good, true, or factually correct."
            ),
            synonyms = listOf("starboard", "correct", "accurate", "proper"),
            antonyms = listOf("left", "wrong", "incorrect"),
            examples = listOf("Bear right past the ridge junction."),
            inflections = listOf("rightly", "rightward"),
            quickGloss = "kanan / benar",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "read",
            languageCode = "en",
            partOfSpeech = "verb",
            pronunciation = "/riːd/",
            definitions = listOf(
                "To look at and understand written or printed words, symbols, or instruments.",
                "To inspect or interpret a map, gauge, or compass scale."
            ),
            synonyms = listOf("scan", "interpret", "study", "peruse"),
            antonyms = listOf("write", "ignore"),
            examples = listOf("Read instructions from left to right before operating."),
            etymology = "From Old English rǣdan (to advise, interpret, read).",
            inflections = listOf("reads", "reading", "reader"),
            quickGloss = "membaca",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "write",
            languageCode = "en",
            partOfSpeech = "verb",
            pronunciation = "/raɪt/",
            definitions = listOf("To mark letters, numbers, or symbols on a surface or compose text."),
            synonyms = listOf("record", "note", "compose", "inscribe"),
            antonyms = listOf("read", "erase"),
            inflections = listOf("writes", "wrote", "written", "writing"),
            quickGloss = "menulis",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "tow",
            languageCode = "en",
            partOfSpeech = "verb / noun",
            pronunciation = "/toʊ/",
            definitions = listOf(
                "To pull another vehicle, boat, or heavy load along behind using a rope, chain, or bar.",
                "The act of pulling or hauling a disabled vehicle or craft."
            ),
            synonyms = listOf("pull", "haul", "drag", "tug"),
            antonyms = listOf("push"),
            examples = listOf("Attach the tow strap only to rated recovery hooks."),
            inflections = listOf("tows", "towed", "towing"),
            quickGloss = "menarik / derek",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "to",
            languageCode = "en",
            partOfSpeech = "preposition / particle",
            pronunciation = "/tuː/",
            definitions = listOf(
                "Expressing motion or direction toward a point, person, or destination.",
                "Infinitive marker placed before a base verb (e.g., to read, to go)."
            ),
            synonyms = listOf("toward", "into", "until"),
            antonyms = listOf("from"),
            examples = listOf("Walk from the camp to the spring."),
            quickGloss = "ke / untuk",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "from",
            languageCode = "en",
            partOfSpeech = "preposition",
            pronunciation = "/frʌm/",
            definitions = listOf(
                "Indicating the starting point in space, time, or origin of an action or movement.",
                "Indicating source, separation, or cause."
            ),
            synonyms = listOf("out of", "since", "starting at"),
            antonyms = listOf("to", "toward"),
            examples = listOf("Read the gauge from left to right."),
            quickGloss = "dari",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "for",
            languageCode = "en",
            partOfSpeech = "preposition / conjunction",
            pronunciation = "/fɔːr/",
            definitions = listOf(
                "Indicating purpose, intended recipient, benefit, or duration.",
                "Because; on account of."
            ),
            synonyms = listOf("toward", "on behalf of", "intended for"),
            examples = listOf("Boil water for three minutes at high altitude."),
            quickGloss = "untuk / bagi",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "with",
            languageCode = "en",
            partOfSpeech = "preposition",
            pronunciation = "/wɪð/",
            definitions = listOf("Accompanied by; using or possessing a tool, quality, or ingredient."),
            synonyms = listOf("alongside", "using", "via"),
            antonyms = listOf("without"),
            quickGloss = "dengan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "and",
            languageCode = "en",
            partOfSpeech = "conjunction",
            pronunciation = "/ænd/",
            definitions = listOf("Connects words, clauses, or ideas of equal grammatical rank."),
            quickGloss = "dan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "or",
            languageCode = "en",
            partOfSpeech = "conjunction",
            pronunciation = "/ɔːr/",
            definitions = listOf("Used to link alternatives or choices."),
            quickGloss = "atau",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "in",
            languageCode = "en",
            partOfSpeech = "preposition / adverb",
            pronunciation = "/ɪn/",
            definitions = listOf("Enclosed within, surrounded by, or inside a place, container, or period of time."),
            antonyms = listOf("out", "outside"),
            quickGloss = "di dalam / di",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "on",
            languageCode = "en",
            partOfSpeech = "preposition / adverb",
            pronunciation = "/ɒn/",
            definitions = listOf("Physically in contact with and supported by a top surface; active or operating."),
            antonyms = listOf("off", "under"),
            quickGloss = "di atas / menyala",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "go",
            languageCode = "en",
            partOfSpeech = "verb",
            pronunciation = "/ɡoʊ/",
            definitions = listOf("To move from one place to another; to travel or depart."),
            synonyms = listOf("travel", "move", "proceed", "depart"),
            antonyms = listOf("stay", "stop", "come"),
            inflections = listOf("goes", "went", "gone", "going"),
            quickGloss = "pergi",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "come",
            languageCode = "en",
            partOfSpeech = "verb",
            pronunciation = "/kʌm/",
            definitions = listOf("To move toward or arrive at the speaker or a specified place."),
            synonyms = listOf("arrive", "approach", "reach"),
            antonyms = listOf("go", "leave"),
            inflections = listOf("comes", "came", "coming"),
            quickGloss = "datang",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "want",
            languageCode = "en",
            partOfSpeech = "verb / noun",
            pronunciation = "/wɒnt/",
            definitions = listOf("To have a desire to possess or do something; to wish for or need."),
            synonyms = listOf("desire", "wish", "need", "require"),
            inflections = listOf("wants", "wanted", "wanting"),
            quickGloss = "ingin / mau",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "good",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/ɡʊd/",
            definitions = listOf("Of high quality, safe, useful, or morally sound."),
            synonyms = listOf("fine", "solid", "reliable", "beneficial"),
            antonyms = listOf("bad", "poor", "harmful"),
            quickGloss = "baik / bagus",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "bad",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/bæd/",
            definitions = listOf("Of poor quality, defective, harmful, or unfavorable."),
            synonyms = listOf("poor", "faulty", "harmful", "severe"),
            antonyms = listOf("good", "safe"),
            quickGloss = "buruk / jelek",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "big",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/bɪɡ/",
            definitions = listOf("Of considerable size, extent, or intensity."),
            synonyms = listOf("large", "huge", "major"),
            antonyms = listOf("small", "tiny", "minor"),
            quickGloss = "besar",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "small",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/smɔːl/",
            definitions = listOf("Of limited size, amount, or scale."),
            synonyms = listOf("little", "compact", "tiny", "minor"),
            antonyms = listOf("big", "large"),
            quickGloss = "kecil",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "hot",
            languageCode = "en",
            partOfSpeech = "adjective",
            pronunciation = "/hɒt/",
            definitions = listOf("Having a high degree of heat or a high temperature."),
            synonyms = listOf("warm", "heated", "scalding"),
            antonyms = listOf("cold", "cool", "freezing"),
            quickGloss = "panas",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "cold",
            languageCode = "en",
            partOfSpeech = "adjective / noun",
            pronunciation = "/koʊld/",
            definitions = listOf("Of or at a low or relatively low temperature."),
            synonyms = listOf("chilly", "cool", "frigid", "icy"),
            antonyms = listOf("hot", "warm"),
            quickGloss = "dingin",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "up",
            languageCode = "en",
            partOfSpeech = "adverb / preposition",
            pronunciation = "/ʌp/",
            definitions = listOf("Toward a higher place, elevation, or value."),
            antonyms = listOf("down"),
            quickGloss = "atas / naik",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "down",
            languageCode = "en",
            partOfSpeech = "adverb / preposition",
            pronunciation = "/daʊn/",
            definitions = listOf("Toward or in a lower place, slope, or value."),
            antonyms = listOf("up"),
            quickGloss = "bawah / turun",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "open",
            languageCode = "en",
            partOfSpeech = "verb / adjective",
            pronunciation = "/ˈoʊ.pən/",
            definitions = listOf("Allowing access or passage; not closed, blocked, or restricted."),
            antonyms = listOf("close", "shut"),
            inflections = listOf("opens", "opened", "opening"),
            quickGloss = "buka / terbuka",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "close",
            languageCode = "en",
            partOfSpeech = "verb / adjective",
            pronunciation = "/kloʊz/",
            definitions = listOf(
                "To shut or seal an opening, file, or valve.",
                "Near in distance or time (/kloʊs/)."
            ),
            synonyms = listOf("shut", "seal", "near"),
            antonyms = listOf("open", "far"),
            inflections = listOf("closes", "closed", "closing"),
            quickGloss = "tutup / dekat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "food",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/fuːd/",
            definitions = listOf("Any nutritious substance eaten to sustain energy, growth, and life."),
            synonyms = listOf("rations", "provisions", "nourishment"),
            quickGloss = "makanan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "light",
            languageCode = "en",
            partOfSpeech = "noun / adjective / verb",
            pronunciation = "/laɪt/",
            definitions = listOf(
                "Visible electromagnetic radiation enabling sight; illumination.",
                "Of little weight; not heavy."
            ),
            synonyms = listOf("lamp", "beam", "bright", "lightweight"),
            antonyms = listOf("dark", "heavy"),
            inflections = listOf("lights", "lit", "lighting", "lighter"),
            quickGloss = "cahaya / ringan",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "time",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/taɪm/",
            definitions = listOf("The indefinite continued progress of existence and events measured in seconds, minutes, or hours."),
            synonyms = listOf("duration", "hour", "moment", "period"),
            inflections = listOf("times", "timed", "timing"),
            quickGloss = "waktu",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "day",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/deɪ/",
            definitions = listOf("A 24-hour period or the sunlit hours between sunrise and sunset."),
            antonyms = listOf("night"),
            inflections = listOf("days", "daily"),
            quickGloss = "hari / siang",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "night",
            languageCode = "en",
            partOfSpeech = "noun",
            pronunciation = "/naɪt/",
            definitions = listOf("The period of ambient darkness between sunset and sunrise."),
            antonyms = listOf("day", "daylight"),
            inflections = listOf("nights", "nightly"),
            quickGloss = "malam",
            sourceLabel = SRC
        ),

        // --- High-frequency Indonesian particles, colors, directions & everyday verbs ---
        DictionaryEntry(
            headword = "untuk",
            languageCode = "id",
            partOfSpeech = "preposition",
            pronunciation = "/ˈun.tuk/",
            definitions = listOf(
                "Preposition indicating purpose, goal, or intended recipient ('for', 'in order to').",
                "Introduces the purpose or action of a following verb ('to')."
            ),
            synonyms = listOf("bagi", "guna", "buat", "demi"),
            examples = listOf(
                "Tarik tuas untuk membuka pintu. (Pull the lever to open the door.)",
                "Air bersih ini untuk minum. (This clean water is for drinking.)"
            ),
            etymology = "From Malay untuk (share, portion, purpose).",
            inflections = listOf("peruntukan", "diperuntukkan"),
            quickGloss = "for / to / in order to",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "dari",
            languageCode = "id",
            partOfSpeech = "preposition",
            pronunciation = "/ˈda.ri/",
            definitions = listOf(
                "Indicates point of origin, starting place, material, or cause ('from', 'out of').",
                "Used in comparisons ('than')."
            ),
            synonyms = listOf("sejak", "asal", "daripada"),
            antonyms = listOf("ke", "menuju"),
            examples = listOf(
                "Baca peta dari kiri ke kanan. (Read the map from left to right.)",
                "Angin bertiup dari barat. (The wind blows from the west.)"
            ),
            quickGloss = "from / out of",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "dengan",
            languageCode = "id",
            partOfSpeech = "preposition / conjunction",
            pronunciation = "/ˈdə.ŋan/",
            definitions = listOf(
                "Indicates accompaniment, instrument, tool, or manner ('with', 'by means of')."
            ),
            synonyms = listOf("bersama", "memakai", "secara"),
            antonyms = listOf("tanpa"),
            examples = listOf("Ikat tali dengan simpul bowline. (Tie the rope with a bowline knot.)"),
            quickGloss = "with / by",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "di",
            languageCode = "id",
            partOfSpeech = "preposition",
            pronunciation = "/di/",
            definitions = listOf("Indicates static location in space or time ('in', 'at', 'on')."),
            synonyms = listOf("pada", "dalam"),
            examples = listOf("Kemah berada di atas bukit. (The camp is on the hill.)"),
            quickGloss = "in / at / on",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "dan",
            languageCode = "id",
            partOfSpeech = "conjunction",
            pronunciation = "/dan/",
            definitions = listOf("Coordinating conjunction linking equal words or clauses ('and')."),
            synonyms = listOf("serta"),
            quickGloss = "and",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "atau",
            languageCode = "id",
            partOfSpeech = "conjunction",
            pronunciation = "/ˈa.tau/",
            definitions = listOf("Conjunction indicating an alternative or choice ('or')."),
            quickGloss = "or",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "yang",
            languageCode = "id",
            partOfSpeech = "pronoun / particle",
            pronunciation = "/jaŋ/",
            definitions = listOf("Relative marker introducing a modifier or clause ('that', 'which', 'who')."),
            examples = listOf("Pilih jalur yang aman. (Choose the trail that is safe.)"),
            quickGloss = "that / which / who",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "tidak",
            languageCode = "id",
            partOfSpeech = "adverb",
            pronunciation = "/ˈti.dak/",
            definitions = listOf("Standard negation particle for verbs and adjectives ('no', 'not')."),
            synonyms = listOf("bukan", "tak", "belum"),
            antonyms = listOf("ya", "benar"),
            quickGloss = "no / not",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "merah",
            languageCode = "id",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈme.rah/",
            definitions = listOf(
                "The color of blood or ripe chili peppers; red.",
                "Often used as a visual signal for alert, stop, or danger."
            ),
            synonyms = listOf("jingga tua", "marun"),
            examples = listOf("Ikuti tanda merah di jalur pendakian. (Follow the red markers on the hiking trail.)"),
            inflections = listOf("memerah", "kemerahan", "pemerah"),
            quickGloss = "red",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "biru",
            languageCode = "id",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈbi.ru/",
            definitions = listOf("The color of a clear sky or deep sea; blue."),
            inflections = listOf("kebiruan", "membiru"),
            quickGloss = "blue",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "hijau",
            languageCode = "id",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈhi.dʒau/",
            definitions = listOf("The color of fresh leaves and grass; green."),
            inflections = listOf("menghijau", "kehijauan", "penghijauan"),
            quickGloss = "green",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "kuning",
            languageCode = "id",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈku.niŋ/",
            definitions = listOf("The color of ripe lemons or gold; yellow."),
            inflections = listOf("menguning", "kekuningan"),
            quickGloss = "yellow",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "hitam",
            languageCode = "id",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈhi.tam/",
            definitions = listOf("The darkest color, without light; black."),
            antonyms = listOf("putih"),
            inflections = listOf("menghitam", "kehitaman"),
            quickGloss = "black",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "putih",
            languageCode = "id",
            partOfSpeech = "adjective / noun",
            pronunciation = "/ˈpu.tih/",
            definitions = listOf("The lightest color, like snow or paper; white."),
            antonyms = listOf("hitam"),
            inflections = listOf("memutih", "keputihan"),
            quickGloss = "white",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "kiri",
            languageCode = "id",
            partOfSpeech = "noun / adjective",
            pronunciation = "/ˈki.ri/",
            definitions = listOf("The left side or direction relative to the viewer or traveler."),
            antonyms = listOf("kanan"),
            examples = listOf("Membaca dari kiri ke kanan. (Reading from left to right.)"),
            quickGloss = "left",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "kanan",
            languageCode = "id",
            partOfSpeech = "noun / adjective",
            pronunciation = "/ˈka.nan/",
            definitions = listOf("The right side or direction relative to the viewer or traveler."),
            antonyms = listOf("kiri"),
            examples = listOf("Ambil cabang jalur sebelah kanan. (Take the right-hand fork.)"),
            quickGloss = "right",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "baca",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈba.tʃa/",
            definitions = listOf(
                "To read and understand written text, signs, or gauges.",
                "To interpret a map, compass bearing, or instrument readout."
            ),
            synonyms = listOf("telaah", "simak"),
            antonyms = listOf("tulis"),
            examples = listOf("Ia membaca peta topografi sebelum berangkat. (He reads the topographic map before departing.)"),
            inflections = listOf("membaca", "dibaca", "bacaan", "pembaca", "terbaca"),
            quickGloss = "read",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "tulis",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈtu.lis/",
            definitions = listOf("To write letters, notes, or records."),
            synonyms = listOf("catat", "karang"),
            antonyms = listOf("baca"),
            inflections = listOf("menulis", "ditulis", "tulisan", "penulis"),
            quickGloss = "write",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "datang",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈda.taŋ/",
            definitions = listOf("To arrive or come toward a location."),
            synonyms = listOf("tiba", "hadir"),
            antonyms = listOf("pergi", "pulang"),
            inflections = listOf("kedatangan", "mendatangi", "pendatang"),
            quickGloss = "come / arrive",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "baik",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/ˈba.ik/",
            definitions = listOf("Good, well, healthy, or functioning properly."),
            synonyms = listOf("bagus", "sehat", "ramah"),
            antonyms = listOf("buruk", "jahat"),
            inflections = listOf("kebaikan", "memperbaiki", "terbaik"),
            quickGloss = "good / well",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "buruk",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/ˈbu.ruk/",
            definitions = listOf("Bad, poor, spoiled, or severe (such as bad weather)."),
            synonyms = listOf("jelek", "rusak", "parah"),
            antonyms = listOf("baik", "bagus"),
            inflections = listOf("memburuk", "keburukan"),
            quickGloss = "bad / severe",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "besar",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/bəˈsar/",
            definitions = listOf("Big, large in size, volume, or importance."),
            antonyms = listOf("kecil"),
            inflections = listOf("membesar", "kebesaran", "terbesar"),
            quickGloss = "big / large",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "kecil",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/kəˈtʃil/",
            definitions = listOf("Small, compact, or minor in size or quantity."),
            antonyms = listOf("besar"),
            inflections = listOf("mengecil", "terkecil"),
            quickGloss = "small / little",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "panas",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/ˈpa.nas/",
            definitions = listOf("Hot, having high temperature or fever."),
            antonyms = listOf("dingin", "sejuk"),
            inflections = listOf("kepanasan", "memanaskan", "pemanas"),
            quickGloss = "hot / heat",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "dingin",
            languageCode = "id",
            partOfSpeech = "adjective",
            pronunciation = "/ˈdi.ŋin/",
            definitions = listOf("Cold, chilly, or low in temperature."),
            antonyms = listOf("panas", "hangat"),
            inflections = listOf("kedinginan", "mendinginkan"),
            quickGloss = "cold",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "buka",
            languageCode = "id",
            partOfSpeech = "verb",
            pronunciation = "/ˈbu.ka/",
            definitions = listOf("To open a door, file, path, or container."),
            antonyms = listOf("tutup"),
            inflections = listOf("membuka", "terbuka", "pembuka"),
            quickGloss = "open",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "tutup",
            languageCode = "id",
            partOfSpeech = "verb / noun",
            pronunciation = "/ˈtu.tup/",
            definitions = listOf("To close or cover; a lid or cap."),
            antonyms = listOf("buka"),
            inflections = listOf("menutup", "tertutup", "penutup"),
            quickGloss = "close / cover",
            sourceLabel = SRC
        ),
        DictionaryEntry(
            headword = "peta",
            languageCode = "id",
            partOfSpeech = "noun",
            pronunciation = "/ˈpə.ta/",
            definitions = listOf("A map showing terrain, roads, rivers, or elevation contours."),
            examples = listOf("Buka peta offline sebelum memasuki lembah. (Open the offline map before entering the valley.)"),
            inflections = listOf("memetakan", "pemetaan"),
            quickGloss = "map",
            sourceLabel = SRC
        )
    )
}
