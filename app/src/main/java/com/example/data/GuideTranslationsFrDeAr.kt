package com.example.data

object GuideTranslationsFrDeAr {

    val frenchGuides: List<LocalizedGuideEntry> = listOf(
        LocalizedGuideEntry(
            guideKey = "first_aid",
            title = "Premiers Secours, RCP & Contrôle Hémorragique",
            body = """
                # 1. Sécurité de Zone & Triage Trauma MARCH
                [figure:firstaid_triage_plate|Stabilisation d'Urgence : RCP, Pression Directe & Garrot]
                CHECKLIST: Gants nitriles, compresses de gaze, pansement compressif, garrot à tourniquet, ciseaux Gesco, couverture de survie.
                1. Vérifiez les branches instables, pentes raides, courants ou risques électriques avant de vous agenouiller près de la victime.
                2. Appliquez l'ordre MARCH : Hémorragie massive d'abord, Voies aériennes, Respiration, Circulation (choc/attelles) et Hypothermie.
                3. Vérifiez la conscience par stimulation verbale et tactile ; sans réponse ni respiration normale, démarrez la RCP aussitôt.

                # 2. Hémorragie Sévère & Pose du Garrot
                WARNING: Ne desserrez jamais un garrot posé en urgence sur le terrain une fois le saignement arrêté sans avis médical d'évacuation.
                1. Dénudez complètement la plaie en coupant les vêtements imbibés pour localiser précisément le saignement.
                2. Comprimez une plaie profonde avec de la gaze stérile directement sur la source pendant au moins 3 minutes continues.
                3. En cas d'hémorragie artérielle vitale d'un membre, posez le garrot 5 à 8 cm au-dessus de la plaie—jamais sur le genou ni le coude.
                4. Serrez la sangle à plat, tournez le bâtonnet jusqu'à l'arrêt complet du sang rouge vif, puis verrouillez-le dans le clip.
                5. Notez l'heure exacte de pose de façon lisible sur la sangle ou le front du blessé.

                # 3. Protocole RCP Compression Thoracique
                [figure:firstaid_cpr_rhythm|Profondeur RCP, Cadence 100–120 BPM & Position Voies Aériennes]
                1. Allongez la victime sur un sol ferme et basculez doucement la tête en arrière en soulevant le menton.
                2. Placez le talon d'une main au centre du sternum, croisez l'autre main par-dessus et verrouillez les coudes tendus.
                3. Appuyez fermement de 5–6 cm à 100–120 compressions par minute en laissant le thorax remonter pleinement entre chaque appui.
                4. Si formé et sûr, alternez 30 compressions et 2 insufflations de 1 seconde ; sinon poursuivez sans interruption.
                5. Relayez-vous toutes les 2 minutes si vous êtes deux secouristes pour éviter la fatigue.

                # 4. Enveloppe Hypothermie & Coup de Chaleur
                [figure:firstaid_hypothermia_wrap|Couches Isolantes Pare-Vapeur Anti-Hypothermie]
                WARNING: Ne frottez JAMAIS des gelures et ne donnez rien à boire à une personne confuse ou dont les frissons ont cessé.
                1. L'hypothermie légère provoque frissons et maladresse ; en hypothermie sévère les frissons cessent—manipulez le blessé avec grande douceur.
                2. Retirez les couches humides à l'abri du vent, isolez du sol avec un tapis R-4+, enveloppez en couches sèches, pare-vapeur et sources tièdes sur torse, cou et aines.
                3. En épuisement thermique, mettez à l'ombre, surélevez les jambes et hydratez avec électrolytes par petites gorgées.
                4. En coup de chaleur (confusion ou peau >40°C), arrosez abondamment d'eau fraîche, ventilez fort et appliquez linges mouillés au cou, aisselles et aines.

                # 5. Brûlures, Attelles & État de Choc
                TIP: Refroidissez toute brûlure thermique légère à modérée sous eau fraîche courante (non glacée) pendant 15–20 minutes avant de couvrir d'un pansement non adhérent.
                1. Retirez bagues, montres et objets serrés avant l'apparition de l'œdème.
                2. Immobilisez toute fracture suspectée dans sa position en incluant les articulations sus- et sous-jacentes.
                3. Gardez le blessé en choc au chaud, allongé jambes légèrement surélevées (hors trauma crânien/rachis) et contrôlez le pouls chaque 10 min.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "shelter_fire",
            title = "Abris d'Urgence & Techniques de Feu",
            body = """
                # 1. Choix du Site & Danger des Branches Mortes
                WARNING: Inspectez toujours la canopée avant de camper : jamais sous des branches mortes suspendues, couloirs d'avalanche ou lits secs inondables.
                1. Construisez l'abri avant la nuit par temps humide ou venteux ; le froid tue plus vite que la soif.
                2. Choisissez un terrain légèrement surélevé, drainé, abrité du vent dominant et proche de bois mort sec.
                3. Nettoyez cailloux tranchants, bois humide et cônes jusqu'au sol nu avant d'étaler l'isolant.

                # 2. Abri Isolant A-Frame en Débris Forestiers
                [figure:shelter_fire_plate|Coupe Abri A-Frame, Bâche sur Faîtière & Pyrobarre]
                CHECKLIST: Poutre faîtière de 3 m solide, deux fourches stables, 20+ chevrons latéraux et au moins 60 cm de feuilles sèches tassées.
                1. Callez une faîtière épaisse à hauteur de taille à l'entrée et inclinée jusqu'au sol aux pieds.
                2. Tapissez d'abord l'intérieur étroit de 10–15 cm de feuilles sèches ou aiguilles de pin pour stopper le froid du sol.
                3. Appuyez des branches latérales à 45° espacées de moins d'une main et tressez des rameaux horizontaux.
                4. Empilez au moins 60 cm de feuilles sèches et mousse sur tout le toit et les flancs ; si le bras sent l'air frais, ajoutez davantage.
                5. Bouchez l'entrée avec un gros tas de feuilles une fois allongé pour piéger la chaleur.

                # 3. Bâche Tendue & Réflecteur de Chaleur
                [figure:shelter_thermal_profile|Géométrie de Rétention Thermique & Mur Réflecteur]
                1. Tendez du paracord 550 à hauteur de poitrine entre deux arbres sains avec nœud d'ancre fixe et boucle de tension.
                2. Suspendez la bâche avec deux nœuds Prusik coulissants et bâtonnets pour la centrer solidement.
                3. Piquetez les coins bas face au vent avec des nœuds tendeurs Taut-Line.
                4. Empilez des rondins verts humides 1 m derrière le foyer face à l'abri pour renvoyer la chaleur infrarouge vers votre couche.

                # 4. Amadou Sec & Allumage au Ferrocerium
                TIP: Récoltez les fines branches mortes restées accrochées au bas des conifères ; le bois au sol garde une humidité cachée.
                1. Préparez trois tas AVANT l'étincelle : nid d'amadou fibreux, petit bois calibre crayon et bûches fendues calibre poignet.
                2. Effilochez écorce de bouleau, copeaux résineux ou coton sec en nid posé sur écorce sèche.
                3. Ancrez la pointe de la tige ferrocerium dans l'amadou, plaquez le grattoir à 45° et tirez la tige en arrière d'un coup sec.
                4. Soulevez doucement le nid fumant et soufflez par-dessous jusqu'à l'embrasement.

                # 5. Feu par Temps Humide & Montage en Tipi
                WARNING: Dégagez 2 m jusqu'à terre minérale autour du foyer et noyez/remuez complètement les braises froides avant tout départ.
                1. En forêt détrempée, fendez des branches mortes épaisses ("bâtonnage") pour atteindre le cœur parfaitement sec.
                2. Taillez de fins copeaux frisés ("feather sticks") sans les détacher du bâton central.
                3. Dressez les brindilles sèches en tipi aéré autour du nid enflammé pour sécher l'extérieur.
                4. Alimentez progressivement en bois plus gros côté vent sans étouffer l'air sous les braises.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "water_food",
            title = "Purification d'Eau & Plantes Sauvages Sûres",
            body = """
                # 1. Captage & Préfiltration Multi-Couches
                [figure:water_food_plate|Filtre Sable-Charbon, Ébullition & Sac de Transpiration]
                TIP: L'eau vive claire en amont contient moins de germes que les mares stagnantes, mais TOUTE eau sauvage doit être traitée.
                1. Prélevez en amont des sentiers, bivouacs et pâturages dès que possible.
                2. Laissez décanter la boue 20–30 minutes puis passez l'eau claire à travers tissu ou filtre bouteille en couches (graviers -> gros sable -> sable fin -> charbon pilé).
                3. La préfiltration n'élimine PAS virus ni bactéries : elle clarifie simplement l'eau pour l'ébullition ou le traitement chimique.

                # 2. Norme d'Ébullition & Altitude
                CHECKLIST: Popote ou gourde inox simple paroi (sans revêtement plastique), couvercle économiseur et source de chaleur stable.
                1. Portez l'eau préfiltrée à ébullition franche avec gros bouillons sur toute la surface.
                2. Maintenez l'ébullition continue 1 minute pleine sous 2 000 m d'altitude, ou 3 minutes pleines au-dessus de 2 000 m.
                3. Couvrez pour refroidir naturellement puis transvasez d'un récipient propre à l'autre pour réoxygéner le goût.
                4. Ne trempez jamais un gobelet contaminé d'eau brute dans l'eau purifiée.

                # 3. Désinfection Chimique & Solaire (SODIS)
                WARNING: L'eau de Javel ancienne perd son chlore actif et agit lentement sur Cryptosporidium en eau froide trouble—clarifiez toujours avant.
                1. Protégez vos microfiltres 0,1–0,2 micron du gel car la glace fissure invisiblement les fibres creuses.
                2. Avec pastilles de dioxyde de chlore, attendez 30 minutes complètes (jusqu'à 4 h en eau glacée).
                3. Avec eau de Javel non parfumée à 5–8 %, versez 2 gouttes par litre (4 si froide/trouble), rincez le pas de vis et attendez 30–60 minutes.
                4. En méthode SODIS, exposez des bouteilles PET transparentes (<2 L) couchées au grand soleil durant 6 heures (ou 2 jours couverts).

                # 4. Sac de Transpiration Solaire & Rosée Matinale
                1. Attachez hermétiquement un sac plastique propre transparent sur une branche feuillue saine et ensoleillée (évitez toute sève laiteuse).
                2. Placez un petit caillou propre au coin bas du sac pour regrouper les gouttelettes loin du feuillage.
                3. Récupérez l'eau distillée après les heures chaudes puis déplacez sur une nouvelle branche.
                4. À l'aube, passez un linge propre absorbant dans l'herbe saine et essorez la rosée pour la faire bouillir.

                # 5. Test Universel de Comestibilité Végétale
                [figure:water_edibility_flow|Séquence de Test de Comestibilité sur 24 Heures]
                WARNING: N'appliquez JAMAIS ce test aux champignons : des espèces mortelles (Amanite phalloïde) ont bon goût et détruisent foie et reins à retardement.
                1. Ne testez qu'UNE seule espèce à la fois en isolant feuilles, tiges, racines et bourgeons.
                2. Rejetez toute plante à latex blanc/coloré, poils urticants, feuilles trifoliées, ombelles type carotte sauvage (ciguë) ou odeur d'amande amère.
                3. Frottez sur l'intérieur du poignet 15 min ; puis touchez la lèvre 3 min, puis posez sur la langue 15 min sans avaler.
                4. Mâchez une petite cuillerée 15 min ; recrachez aussitôt si goût savonneux, très amer ou engourdissant. Sinon avalez et attendez 8 heures en ne buvant que de l'eau pure.
                5. Sans nausée ni douleur après 8 h, mangez un quart de tasse et patientez encore 8 h.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "knots_rope",
            title = "Nœuds Essentiels & Secours sur Corde",
            body = """
                # 1. Choix du Cordage & Règles d'Ancrage
                CHECKLIST: Paracord 550 pour bâches, cordino statique 6–8 mm pour Prusik/mouflage, corde normée dynamique/statique pour charge humaine.
                WARNING: Le paracord 550 ou cordes de bricolage ne sont PAS homologués pour retenir une chute humaine—ne confiez jamais votre vie à un cordage non certifié.
                1. Contrôlez toute la longueur à la recherche de zones molles, gaine effilochée, brûlures ou rigidité chimique.
                2. Laissez au moins 15 cm de brin libre au-delà du nœud et serrez chaque brin séparément avant mise en tension.
                3. Gardez l'angle d'un ancrage en V sous 60 degrés afin d'éviter la surcharge des points.

                # 2. Nœud de Chaise (Boucle Fixe de Sauvetage)
                [figure:knots_rope_plate|Nœud de Chaise, Huit Double, Cabestan & Prusik]
                1. Formez une petite boucle ("puits") sur le dormant avec brin de charge dessous et brin libre dessus.
                2. Passez le courant de BAS en HAUT à travers la boucle.
                3. Contournez par DERRIÈRE le dormant, puis replongez DANS le même puits parallèlement à l'entrée.
                4. Serrez en tirant le dormant—le nœud ne glisse ni ne se bloque jamais et se défait aisément en cassant le col.
                5. Ajoutez un nœud d'arrêt double sur le brin libre avec les cordes synthétiques lisses.

                # 3. Nœud en Huit Double Tissée (Encordement)
                WARNING: Utilisez toujours un Huit double correctement peiné—jamais un Nœud de Chaise seul non sécurisé—pour l'encordement vital.
                1. Mesurez une brassée (~1,2 m) et réalisez un Huit simple lâche.
                2. Passez le brin libre dans vos deux points d'encordement ou d'ancrage.
                3. Suivez exactement le tracé inverse du Huit initial jusqu'à obtenir cinq paires parallèles nettes sans croisement.
                4. Serrez chaque brin individuellement en gardant la largeur d'un poing de marge finale.

                # 4. Nœud de Cabestan & Autobloquant Prusik
                TIP: Le Cabestan règle vite la tension sur un tronc ; le Prusik à 3 tours glisse librement sans poids et bloque instantanément en charge.
                1. Pour le Cabestan, faites un tour mort, croisez en diagonale sur le dormant, faites un second tour parallèle et glissez l'extrémité sous ce croisement.
                2. Sécurisez par une demi-clé gansée sur cordage glissant exposé au vent.
                3. Pour le Prusik, nouez un anneau de 6–7 mm par un nœud de pêcheur double.
                4. Enroulez l'anneau trois fois bien parallèles autour de la corde principale sans chevaucher les spires.
                5. Poussez les spires pour coulisser ; tirez la boucle pour bloquer la charge en mouflage ou remontée.

                # 5. Nœud Taut-Line Tendeur de Hauban
                [figure:knots_tautline_rigging|Géométrie du Nœud Tendeur Coulissant Taut-Line]
                1. Faites le tour du piquet avec 35 cm de brin libre.
                2. Enroulez DEUX tours vers l'abri à l'intérieur de la boucle formée.
                3. Effectuez UN dernier tour à l'EXTÉRIEUR (vers l'abri) en passant sous lui-même pour verrouiller.
                4. Serrez et faites glisser en éloignant du piquet pour tendre parfaitement la toile.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "solar_comms",
            title = "Solaire Hors-Réseau, Radio & Signalisation SOS",
            body = """
                # 1. Panneau Solaire Portable & Régulateur
                [figure:solar_comms_plate|Kit Solaire Autonome, Miroir de Signalisation & SOS au Sol]
                WARNING: Branchez TOUJOURS la batterie au régulateur avant de raccorder le panneau solaire : inverser l'ordre ou la polarité peut griller l'électronique.
                1. Déployez le panneau sans ombre, incliné selon votre latitude face au plein sud (nord dans l'hémisphère sud) ; l'ombre d'une feuille réduit la puissance de 70 %+.
                2. Connectez les bornes batterie (+ rouge, - noir) avec fusible adapté à la chimie (LiFePO4 vs AGM).
                3. Branchez ensuite l'entrée solaire MC4 lorsque la tension batterie est détectée.
                4. Alimentez téléphones et radios sur les sorties USB/DC régulées et non en direct sur panneau fluctuant.

                # 2. Préservation Batterie & Grand Froid
                CHECKLIST: Mode Avion actif, luminosité <30 %, thème sombre Expedition, pochette isolante, câbles de secours.
                1. Activez le Mode Avion dès perte de réseau : la recherche d'antenne consomme 3 à 4 fois plus.
                2. Gardez batteries lithium au chaud contre le corps sous 0°C—le gel chute la tension et recharger sous zéro détruit les cellules.
                3. Rechargez d'abord GPS/PLB, frontale médicale et radio avant tout appareil annexe.

                # 3. Discipline Radio d'Urgence FRS, GMRS & VHF
                TIP: Les ondes VHF/UHF voyagent à vue directe ; gagner 30 m d'altitude sur crête étend souvent la portée de 2 km à plus de 35 km.
                1. Veillez les fréquences standard : PMR446 Canal 8 / FRS-GMRS Canal 1 & 20, météo NOAA et Canal 16 VHF Marine (156,800 MHz).
                2. Ouvrez manuellement le squelch (touche Monitor) pour capter un appel lointain faible.
                3. Tenez l'antenne strictement verticale, pressez PTT 1 seconde avant de parler posément à 5 cm du micro puis relâchez.
                4. Message type : "MAYDAY / URGENCE — Coordonnées Lat/Lon exactes — Nombre de blessés — Nature des blessures — Moyens sur place."

                # 4. Visée au Miroir de Signalisation (Doigts en V)
                1. Tenez le miroir à 10 cm du visage et tendez deux doigts en V vers l'aéronef, navire ou crête visée.
                2. Placez la cible au creux du V tout en inclinant le miroir jusqu'à voir la tache solaire lumineuse juste sur vos doigts en V.
                3. Balayez en groupes réguliers de 3 éclats SOS—visibles à 15–40+ km par temps clair.

                # 5. Cadence Morse SOS & Codes Sol-Air OACI
                [figure:comms_morse_sos|Séquence Morse SOS Internationale & Symboles Sol-Air]
                1. La détresse universelle suit la règle de Trois : 3 coups de sifflet, 3 éclats lumineux, 3 feux fumants en triangle ou Morse S-O-S (• • •   — — —   • • •).
                2. Tracez des signes au sol d'au moins 3 m de haut (ratio longueur/largeur 6:1) très contrastés.
                3. Codes OACI : grand "V" = Besoin d'Assistance ; "X" = Assistance Médicale ; "N" = Non ; "Y" = Oui ; "→" Flèche = Direction de Marche.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "map_weather_nav",
            title = "Lecture de Carte, Météo & Orientation Naturelle",
            body = """
                # 1. Courbes de Niveau Topographiques & Relief
                [figure:nav_topo_contours|Courbes de Niveau, Formes du Terrain & Déclinaison]
                1. Repérez les 5 formes de relief : Sommet (cercles fermés), Crête (doigts allongés), Vallée (V/U pointant vers l'amont), Col (creux entre deux sommets) et Dépression.
                2. Vérifiez l'équidistance en marge : des courbes très serrées signalent falaises et pentes raides.
                3. Suivez des lignes d'appui ("mains courantes" comme cours d'eau, crêtes ou sentiers) en gardant le pouce sur votre position.

                # 2. Déclinaison Magnétique & Azimut à la Boussole
                WARNING: Négliger la déclinaison locale crée une dérive de 15°+—plus de 250 mètres d'erreur par kilomètre parcouru.
                1. Posez la boussole du point de Départ vers l'Objectif, flèche de direction vers l'avant.
                2. Tournez le cadran jusqu'à aligner les lignes internes sur les méridiens Nord de la carte.
                3. Lisez l'azimut vrai puis corrigez la déclinaison locale (Est = soustraire ; Ouest = ajouter).
                4. Tenez la boussole à plat loin de tout métal, pivotez tout votre corps pour encadrer l'aiguille rouge et marchez sur un repère lointain.
                5. Comptez vos doubles-pas par 100 m et conservez vos points clés hors-ligne en GPX.

                # 3. Signes Nuageux & Règle d'Orage 30/30
                [figure:nav_weather_clouds|Échelle Nuageuse d'Alerte & Tendance Barométrique]
                TIP: Des cirrus élevés s'épaississant en voile gris (halo solaire/lunaire) annoncent un front pluvieux sous 12–24 h—installez le bivouac tôt.
                1. Cumulus blancs plats = beau temps ; cumulonimbus sombres à enclume = orages violents et bourrasques.
                2. Une saute brusque du vent couplée à une chute barométrique annonce un grain imminent.
                3. Règle 30/30 Foudre : si l'éclair précède le tonnerre de <=30 s (<10 km), quittez crêtes, arbres isolés et métal ; réfugiez-vous en futaie basse homogène jusqu'à 30 min après le dernier grondement.

                # 4. Bâton d'Ombre & Montre Analogique
                [figure:nav_solar_celestial|Axe Ouest-Est au Bâton d'Ombre & Étoile Polaire]
                1. Plantez un bâton droit de 1 m sur sol plat ensoleillé et marquez d'un caillou la pointe de son ombre ("Ouest").
                2. Patientez 15–20 minutes puis marquez la nouvelle pointe d'ombre ("Est").
                3. Reliez les deux cailloux : la droite va d'Ouest en Est ; avec l'Ouest à gauche vous faites face au Nord Géographique.
                4. Avec montre à aiguilles (hémisphère nord, heure solaire), pointez la petite aiguille vers le soleil : la bissectrice entre elle et 12 h indique le Sud.

                # 5. Repères Stellaires : Polaire & Croix du Sud
                CHECKLIST: Ciel dégagé, deux étoiles guides nettes, repère de l'horizon.
                1. Hémisphère Nord : prenez les deux étoiles du bord externe de la Grande Ourse et prolongez 5 fois leur écart en ligne droite jusqu'à l'Étoile Polaire (Nord à ±1°).
                2. Par ciel partiel, repérez le W de Cassiopée face à la Grande Ourse ; sa pointe centrale désigne la Polaire.
                3. Hémisphère Sud : prolongez le grand axe de la Croix du Sud 4,5 fois vers la perpendiculaire aux deux pointeurs brillants puis descendez à l'horizon pour le Sud exact.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "ai_model_guide",
            title = "Guide des Modèles IA Hors-Ligne & Benchmarks",
            body = """
                # 1. Fonctionnement des Modèles IA Locaux (GGUF)
                TIP: Les modèles GGUF tournent 100 % dans la RAM et le CPU de votre téléphone sans internet—la mémoire libre et le processeur fixent vitesse et qualité.
                1. Chaque modèle se définit par ses paramètres (360M, 0.6B, 1.7B, 3B) et sa quantification (Q4_K_M, Q3_K_S) réduisant l'empreinte mémoire.
                2. Plus de paramètres offrent un meilleur suivi d'instructions et moins d'erreurs logiques.
                3. Un modèle trop lourd sature la RAM libre, chauffe l'appareil ou est arrêté par Android.

                # 2. À Quoi Servent les Petits Modèles (~209 Mo / 360M)
                WARNING: Les modèles ultra-compacts (~150–300 Mo comme SmolLM2-360M) ont un contexte court et un raisonnement limité. Ne les utilisez jamais comme guide médical ou de survie autonome ; la Base de Connaissances RAG est désactivée pour éviter les confusions.
                1. Un modèle ~209 Mo sert au démarrage instantané (<2 s) sur appareils modestes (3–4 Go de RAM).
                2. Usages adaptés : reformuler des notes brèves, corriger du texte, extraire des mots-clés, rédiger des listes simples et répondre à des questions directes.
                3. Évitez-le pour l'analyse de longs documents—vérifiez toujours les procédures critiques directement dans la Bibliothèque.

                # 3. Choisir Selon Taille & RAM
                CHECKLIST: Gardez au moins 1,5x à 2x la taille du fichier GGUF disponible en RAM libre pour le cache de contexte et le système.
                1. Ultra-Léger (~150–300 Mo · 135M–360M) : Vitesse maximale sur 4 Go de RAM et brouillons rapides sans RAG.
                2. Compact (~350–550 Mo · 0.5B–0.6B, ex. Qwen3-0.6B) : Décodage rapide sur 4–6 Go pour questions courtes hors-ligne.
                3. Équilibré (~700 Mo–1,2 Go · 1B–1.7B, ex. Llama-3.2-1B, Qwen3-1.7B) : Idéal sur 6–8 Go+ ; dès 1.5B–1.7B+, active le RAG pour citer vos guides et PDF.
                4. Standard (~1,8–2,6 Go+ · 3B+) : Raisonnement approfondi sur appareils 8–12 Go+.

                # 4. Quantification & Vitesse CPU (Q3, Q4, Q8)
                1. Q4_K_M / Q4_0 offre le meilleur compromis qualité/mémoire.
                2. Q3_K_S / Q3_K_M réduit encore la taille (~209 Mo) pour petits téléphones au prix de répétitions possibles.
                3. Q8_0 double la RAM requise et vise les appareils 12 Go+.
                4. Vérifiez le support ARM dotprod / i8mm dans le benchmark pour 2x–3x plus de vitesse.

                # 5. Utiliser le Bouton Benchmark
                TIP: Appuyez sur Benchmark ci-dessus pour mesurer RAM libre, SIMD et tok/s réels avant de télécharger un gros LLM.
                1. Lancez d'abord les micro-benchmarks pour identifier votre catégorie matérielle.
                2. Avec un modèle chargé, testez le balayage de threads (2 / 4 / 6) pour trouver la vitesse optimale.
                3. Visez 8–12+ tok/s ; sous 4 tok/s, passez à une taille de modèle inférieure.
            """.trimIndent()
        )
    )

    val germanGuides: List<LocalizedGuideEntry> = listOf(
        LocalizedGuideEntry(
            guideKey = "first_aid",
            title = "Erste Hilfe, HLW & Blutstillung",
            body = """
                # 1. Eigenschutz & MARCH-Traumatriage
                [figure:firstaid_triage_plate|Notfallstabilisierung: Herzdruckmassage, Druckverband & Tourniquet]
                CHECKLIST: Schutzhandschuhe, Mullbinden, Druckverband, Windlass-Tourniquet, Kleiderschere, Rettungsdecke.
                1. Prüfe herabhängende Äste, Steilhänge, Strömung oder Stromgefahren, bevor du dich zum Verletzten kniest.
                2. Arbeite nach dem MARCH-Schema: Massive Blutungen zuerst, Atemwege, Atmung, Kreislauf/Schienung und Wärmeerhalt.
                3. Prüfe Reaktion durch Ansprechen und Schulterrütteln; ohne normale Atmung sofort mit HLW beginnen.

                # 2. Lebensbedrohliche Blutung & Tourniquet
                WARNING: Löse ein im Gelände korrekt angelegtes Notfall-Tourniquet nach Blutstillung niemals selbst ohne ärztliche Anweisung.
                1. Lege die Wunde vollständig frei, um das blutende Gefäß genau zu sehen.
                2. Stopfe tiefe Wunden fest mit steriler Gaze direkt auf die Blutungsquelle aus und übe mindestens 3 Minuten ununterbrochen starken Druck aus.
                3. Bei spritzender Extremitätenblutung lege ein breites Tourniquet 5–8 cm oberhalb der Wunde an—niemals direkt über Knie- oder Ellenbogengelenk.
                4. Ziehe das Band flach fest, drehe den Knebelstab bis zum vollständigen Blutungsstopp und sichere ihn im Clip.
                5. Notiere die genaue Abbindezeit gut sichtbar auf dem Band oder der Stirn.

                # 3. Herzdruckmassage (HLW / CPR)
                [figure:firstaid_cpr_rhythm|Drucktiefe 5–6 cm, Takt 100–120/min & Atemwegsposition]
                1. Lagere die Person flach auf festem Untergrund und überstrecke den Kopf vorsichtig am Kinn, um den Atemweg zu öffnen.
                2. Setze einen Handballen mittig auf das untere Brustbein, verschränke die zweite Hand darüber und halte die Arme gestreckt.
                3. Drücke kräftig 5–6 cm tief mit 100–120 Stößen pro Minute und entlaste den Brustkorb nach jedem Druck vollständig.
                4. Wenn geübt und sicher, gib nach je 30 Kompressionen 2 ruhige Atemspenden à 1 Sekunde; sonst durchgehend weiterdrücken.
                5. Wechselt bei zwei Helfern alle 2 Minuten, um Ermüdung vorzubeugen.

                # 4. Unterkühlung (Hypothermie) & Hitzschlag
                [figure:firstaid_hypothermia_wrap|Dampfsperren-Wärmepaket gegen Unterkühlung]
                WARNING: Reibe KEINE Erfrierungen ein und gib schläfrigen oder nicht mehr zitternden Patienten keine warmen Getränke.
                1. Leichte Hypothermie zeigt Zittern und verwaschene Sprache; schwere beendet das Zittern—Patienten extrem behutsam bewegen.
                2. Entferne nasse Baumwolle windgeschützt, isoliere den Boden mit R-4+-Matte und umhülle trocken samt Dampfsperre und Wärmepacks an Brust, Hals und Leisten.
                3. Bei Hitzeerschöpfung in den Schatten bringen, Beine hochlagern und Elektrolytlösung schluckweise geben.
                4. Bei Hitzschlag (Verwirrtheit oder >40°C) massiv mit kaltem Wasser kühlen, fächeln und feuchte Tücher an Hals, Achseln und Leisten legen.

                # 5. Verbrennungen, Schienung & Schock
                TIP: Kühle thermische Verbrennungen 15–20 Minuten mit sauberem kühlem (nicht eiskaltem) Wasser vor dem sterilen Abdecken.
                1. Entferne Ringe und Uhren frühzeitig vor einsetzender Schwellung.
                2. Schiene vermutete Brüche in vorgefundener Lage einschließlich angrenzender Gelenke ober- und unterhalb.
                3. Schockpatienten warm lagern, Beine leicht erhöhen und Puls alle 10 Minuten kontrollieren.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "shelter_fire",
            title = "Notunterkunft & Feuertechnik im Gelände",
            body = """
                # 1. Platzwahl & Gefahr durch Totholz
                WARNING: Blicke vor dem Lagerbau immer nach oben—nie unter hängenden Totästen, Lawinenbahnen oder trockenen Sturzflutrinnen schlafen.
                1. Baue bei Nässe oder Wind zuerst einen Unterschlupf vor Einbruch der Dunkelheit.
                2. Wähle einen leicht erhöhten, gut drainierten, windgeschützten Platz nahe trockenem Feuerholz.
                3. Räume spitze Steine und feuchte Zweige bis auf den Rohboden weg.

                # 2. Isolierender Laub-A-Frame-Unterschlupf
                [figure:shelter_fire_plate|Laubhütten-Querschnitt, Firstplane & Feuerstahl]
                CHECKLIST: Stabiler 3-m-Firstbalken, zwei Astgabeln, 20+ Seitenrippen und mindestens 60 cm verdichtetes trockenes Laub.
                1. Stütze einen armstarken Firstbalken hüfthoch am Eingang bis zum Boden am Fußende ab.
                2. Polstere den schmalen Schlafboden zuerst mit 10–15 cm trockenen Blättern oder Nadelzweigen gegen Bodenkälte.
                3. Lehne kräftige Seitenrippen im 45°-Winkel dichter als handbreit an und flechte Querruten ein.
                4. Schichte trockenes Laub oder Moos mindestens 60 cm dick rundum auf; prüfe die Isolierung durch Hineingreifen.
                5. Verschließe den Eingang von innen mit einem Laubpacken gegen Zugluft.

                # 3. Straffe Firstplane & Wärmereflektor
                [figure:shelter_thermal_profile|Wärmespeicherung & Grünholz-Reflektorwand]
                1. Spanne 550-Paracord brusthoch straff zwischen zwei lebenden Bäumen.
                2. Hänge die Plane mit zwei verschiebbaren Prusik-Schlingen und Knebeln mittig ein.
                3. Verankere windseitige Ecken bodennah mit verstellbaren Taut-Line-Hitches.
                4. Staple grüne feuchte Stämme 1 m hinter dem Feuer gegenüber deinem Unterstand, um Strahlungswärme zurückzuwerfen.

                # 4. Trockener Zunder & Feuerstahl-Zündung
                TIP: Sammle abgestorbene dünne Zweige direkt von unteren Nadelbaumstämmen—Bodenholz zieht versteckte Feuchte.
                1. Lege VOR dem ersten Funken drei Stufen bereit: feinstes Zundernest, bleistiftstarkes Kleinholz und armstarkes Spaltholz.
                2. Zerfasere Birkenrinde, Kienspan oder Watte zu einem luftigen Nest auf trockener Rindenunterlage.
                3. Drücke die Spitze des Ferrocerium-Stabs in den Zunder, halte den Schaber im 45°-Winkel und ziehe den Stab ruhig zurück.
                4. Hebe das glimmende Nest leicht an und blase von unten sanft bis zur offenen Flamme.

                # 5. Regenfestes Spaltholz & Tipi-Feuerbau
                WARNING: Räume 2 m rund um die Feuerstelle bis auf Mineralboden frei und lösche Glut vor Verlassen kalt mit Wasser durch.
                1. Spalte bei Dauerregen abgestorbene Äste längs ("Batoning"), um an den trockenen Holzkern zu gelangen.
                2. Schneide feine Lockenspäne ("Feather Sticks") am Kernholz an.
                3. Baue dünne trockene Zweige kegelförmig (Tipi) über der Flamme auf.
                4. Lege stärkeres Holz schrittweise von der Windseite nach, ohne die Luftzufuhr am Glutbett zu ersticken.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "water_food",
            title = "Wasseraufbereitung & Sichere Wildnahrung",
            body = """
                # 1. Wassergewinnung & Mehrstufige Vorfilterung
                [figure:water_food_plate|Schichtfilter mit Holzkohle, Abkochen & Solarkondensationsbeutel]
                TIP: Klare Quellläufe weit oben im Einzugsgebiet enthalten weniger Keime als stehende Tümpel—dennoch MUSS jedes Oberflächenwasser aufbereitet werden.
                1. Entnimm Wasser stets oberhalb von Wegen, Lagern und Weideflächen.
                2. Lasse Schwebstoffe 20–30 Minuten absetzen und gieße durch Tuch oder Flaschenfilter (Kies -> Grobsand -> Feinsand -> zerkleinerte Holzkohle).
                3. Vorfilterung tötet KEINE Viren oder Bakterien, schützt aber Filter und verbessert die Desinfektion.

                # 2. Abkochen & Höhenregeln
                CHECKLIST: Metalltopf oder einwandige Stahlflasche (ohne Kunststoffbeschichtung), Deckel zum Energiesparen.
                1. Bringe vorgefiltertes Wasser zum kräftigen sprudelnden Kochen über die gesamte Fläche.
                2. Koche unter 2.000 m Höhe mindestens 1 volle Minute lang sprudelnd; über 2.000 m mindestens 3 volle Minuten.
                3. Zugedeckt abkühlen lassen und durch Umschütten in saubere Becher belüften.
                4. Niemals benutzte Rohwassergefäße in abgekochtes Wasser tauchen.

                # 3. Chemische Desinfektion & Solar (SODIS)
                WARNING: Alte Bleiche verliert Chlorwirkung und wirkt bei kaltem trübem Wasser langsam gegen Kryptosporidien—immer zuerst klären.
                1. Schütze Hohlfaserfilter (0,1–0,2 µm) vor Frost, da Eis die Membranfasern unsichtbar zerstört.
                2. Bei Chlordioxid-Tabletten Einwirkzeit von 30 Minuten (bis 4 Std. bei Eiswasser) strikt einhalten.
                3. Bei duftfreiem 5–8 % Natriumhypochlorit 2 Tropfen/Liter (4 bei Kälte/Trübung) zugeben, Gewinde spülen und 30–60 Min warten.
                4. Für SODIS klare PET-Flaschen (<2 L) waagrecht 6 Stunden in volle Sonne legen (oder 2 Tage bei Bewölkung).

                # 4. Solarkondensationsbeutel & Morgentau
                1. Binde einen klaren sauberen Plastikbeutel dicht um einen ungiftigen sonnenbeschienenen Laubzweig.
                2. Lege einen kleinen sauberen Stein in die untere Beutelecke als Sammelpunkt abseits der Blätter.
                3. Entleere das Destillat nach der Mittagssonne vorsichtig und wechsle danach den Zweig.
                4. Wische im Morgengrauen ein sauberes Tuch über unbelastetes Gras und koche das ausgewrungene Tauwasser ab.

                # 5. Universeller Pflanzentest (24 Stunden)
                [figure:water_edibility_flow|24-Stunden-Ablauf des Universellen Genießbarkeitstests]
                WARNING: Wende den Test NIEMALS auf Pilze an—tödliche Arten wie der Knollenblätterpilz schmecken angenehm und zerstören Leber/Nieren zeitverzögert.
                1. Teste stets nur EINE Pflanzenart gleichzeitig und trenne Blatt, Stängel, Wurzel und Blüte.
                2. Meide sofort Pflanzen mit Milchsaft, Brennhaaren, dreiteiligen Blättern, Doldenblüten (Wasserschierling) oder Bittermandelgeruch.
                3. Reibe eine Probe 15 Min am Innenhandgelenk; ohne Reaktion 3 Min an Lippe, dann 15 Min auf Zunge halten ohne zu schlucken.
                4. Kaue einen Teelöffel 15 Min; bei Seifen-, Bitter- oder Taubheitsgefühl ausspucken. Sonst schlucken und 8 Stunden nur reines Wasser trinken.
                5. Bei völliger Beschwerdefreiheit nach 8 Stunden eine Vierteltasse testen und nochmals 8 Stunden abwarten.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "knots_rope",
            title = "Wichtige Knoten & Seilrettung",
            body = """
                # 1. Seilauswahl & Sichere Anschlagpunkte
                CHECKLIST: 550-Paracord für Planen, 6–8-mm-Reepschnur für Prusik/Flaschenzug, genormtes Kletter-/Statikseil für Personensicherung.
                WARNING: Baumarktseile oder 550-Paracord sind NICHT für menschliche Stürze zugelassen—vertraue niemals Körpergewicht unzertifiziertem Seil an.
                1. Prüfe jeden Seilmeter vor Belastung auf Mantelrisse, weiche Kernstellen, Schmelzspuren oder Verhärtungen.
                2. Lasse mindestens 15 cm Restende hinter jedem Knoten und ziehe jeden Strang sauber fest.
                3. Halte V-Ankerwinkel unter 60 Grad, um Kraftspitzen auf die Punkte gering zu halten.

                # 2. Palstek (Feste Rettungsschlaufe)
                [figure:knots_rope_plate|Palstek, Gestochener Achterknoten, Mastwurf & Prusik]
                1. Lege ein kleines Auge im stehenden Seil mit dem Arbeitsende oben.
                2. Führe das Arbeitsende von UNTEN durch das Auge hinauf.
                3. Lege es HINTEN um das stehende Seil herum und stecke es parallel von OBEN wieder durch dasselbe Auge hinab.
                4. Halte Ende samt Bucht fest und ziehe am stehenden Part zu—klemmt auch nach Höchstlast nie und lässt sich über den Kragen leicht brechen.
                5. Sichern das freie Ende bei glattem Kunstseil mit doppeltem Überhandknoten.

                # 3. Gestochener Achterknoten
                WARNING: Zum kritischen Anseilen immer einen sauber gelegten gestochenen Achter verwenden—keinen ungesicherten Palstek.
                1. Miss eine Armlänge Seil (~1,2 m) ab und knote einen lockeren einfachen Achterknoten.
                2. Führe das Ende durch beide Einbindepunkte oder den Ankerpunkt.
                3. Verfolge den ursprünglichen Achter exakt rückwärts, bis fünf saubere Stränge parallel nebeneinander liegen.
                4. Ziehe jeden Einzelstrang fest und prüfe mindestens eine Faustbreite Restende.

                # 4. Mastwurf & Prusik-Klemmknoten
                TIP: Der Mastwurf lässt sich am Pfosten blitzschnell nachspannen; der dreifache Prusik gleitet lose frei und klemmt unter Last sofort.
                1. Für den Mastwurf einmal umschlagen, diagonal über den stehenden Part kreuzen, zweiten parallelen Schlag legen und drunter durchstecken.
                2. Auf glatten Nylonschnüren mit schlüpfendem halben Schlag sichern.
                3. Für den Prusik eine 6–7-mm-Schlinge mit doppeltem Spierenstich verbinden.
                4. Drei saubere parallele Wicklungen um das Hauptseil legen, ohne dass Schlingen überlappen.
                5. Durch Verschieben der Wicklungen bewegen; Zug an der Schlinge verriegelt sofort.

                # 5. Verstellbarer Taut-Line-Abspannknoten
                [figure:knots_tautline_rigging|Geometrie des verstellbaren Abspannknotens Taut-Line]
                1. Führe die Eckleine um den Hering mit ca. 35 cm Arbeitsende.
                2. Wickle innerhalb der Schlaufe ZWEI Windungen um die gespannte Leine Richtung Plane.
                3. Lege EINE abschließende Verriegelungswicklung AUSSERHALB unter sich selbst durch.
                4. Durch Verschieben weg vom Hering bleibt das Tarp trommelfest gespannt.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "solar_comms",
            title = "Off-Grid-Solar, Funk & SOS-Signale",
            body = """
                # 1. Mobiles Solarpanel & Laderegler-Anschluss
                [figure:solar_comms_plate|Autarke Solaranlage, Signalspiegel & Stein-SOS]
                WARNING: Klemme IMMER zuerst die Batterie an den Laderegler, bevor das Solarpanel gesteckt wird—falsche Reihenfolge oder Verpolung zerstört Regler.
                1. Richte das Panel schattenfrei im lokalen Breitengradwinkel nach Süden aus (Norden auf der Südhalbkugel); schon kleiner Blattschatten halbiert die Leistung.
                2. Schließe Plus/Minus der Batterie mit Sicherung an und wähle korrekte Zellchemie (LiFePO4 vs. AGM).
                3. Stecke den MC4/Anderson-Solareingang erst nach stabiler Spannungsanzeige an.
                4. Lade Geräte über geregelte USB/DC-Ausgänge statt direkter ungeregelter Modulbuchsen.

                # 2. Akkuschonung & Kälteschutz
                CHECKLIST: Flugmodus aktiv, Helligkeit <30 %, dunkles Theme, isolierte Akkutasche, Ersatzkabel.
                1. Schalte bei fehlendem Netz sofort in den Flugmodus—Funksuche leert Akkus 3–4x schneller.
                2. Trage Lithium-Powerbanks bei Frost innen am Körper; Laden unter 0°C schädigt Zellen dauerhaft.
                3. Lade zuerst GPS/PLB, medizinische Stirnlampe und Funkgerät vor Nebengeräten.

                # 3. Notfunkdisziplin FRS, PMR, GMRS & VHF
                TIP: VHF/UHF sendet auf Sichtlinie—schon 30 Höhenmeter auf einem freien Grat erhöhen die Reichweite oft von 2 km auf >35 km.
                1. Wichtige Notrufkanäle kennen: PMR446 Kanal 8 / FRS Kanal 1 & 20, NOAA-Wetterkanäle sowie Seefunk VHF Kanal 16 (156,800 MHz).
                2. Öffne die Rauschsperre (Monitor-Taste), um schwache Notsignale im Rauschen zu hören.
                3. Halte die Antenne senkrecht, drücke PTT 1 Sekunde vor dem Sprechen, halte 5 cm Abstand zum Mikrofon und lasse sauber los.
                4. Sende knapp und strukturiert: "MAYDAY / NOTRUF — Genaue Koordinaten — Verletztenzahl — Verletzungsart — Vorhandene Ausrüstung."

                # 4. Tageslicht-Signalspiegel mit V-Fingern
                1. Halte den Signalspiegel 10 cm vor das Gesicht und bilde mit der anderen Hand ein V Richtung Flugzeug, Boot oder Grat.
                2. Visiere das Ziel zwischen beiden Fingern an und neige den Spiegel, bis der helle Lichtfleck genau auf den V-Fingern liegt.
                3. Schwenke in klaren Dreier-SOS-Blitzen über das Ziel—bei Sonne auf 15–40+ km sichtbar.

                # 5. Morse-SOS-Takt & ICAO-Bodenzeichen
                [figure:comms_morse_sos|Internationaler Morse-SOS-Takt & ICAO-Boden-Luft-Symbole]
                1. Universalnotzeichen nutzt die Dreierregel: 3 Pfiffe, 3 Lichtblitze, 3 Rauchfeuer im Dreieck oder Morse S-O-S (• • •   — — —   • • •).
                2. Lege Bodenzeichen auf freien Flächen mindestens 3 m hoch (Seitenverhältnis 6:1) aus kontrastreichem Material.
                3. Standard-Symbole ICAO: "V" = Hilfe nötig; "X" = Medizinische Hilfe; "N" = Nein; "Y" = Ja; "→" Pfeil = Marschrichtung.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "map_weather_nav",
            title = "Kartenlesen, Wetter & Natürliche Navigation",
            body = """
                # 1. Topographische Höhenlinien & Geländeformen
                [figure:nav_topo_contours|Höhenlinien-Profile, Geländeformen & Deklination]
                1. Erkenne fünf Hauptformen: Kuppe (geschlossene Ringe), Grat (gestreckte Ausläufer), Tal (V/U bergauf weisend), Sattel (Einschnürung zwischen Gipfeln) und Senke.
                2. Prüfe die Äquidistanz in der Legende—eng liegende Linien bedeuten Steilhänge oder Felswände.
                3. Orientiere dich mit dem Daumen entlang klarer Leitlinien wie Bächen, Graten und Wegen.

                # 2. Missweisung (Deklination) & Kompasspeilung
                WARNING: Ignorierte magnetische Deklination erzeugt 15°+ Fehler—über 250 m Abweichung pro Kilometer Marschstrecke.
                1. Lege die Kompasskante auf Karte von Start zu Ziel mit dem Richtungspfeil nach vorn.
                2. Drehe die Kompassdose, bis die Nordlinien exakt parallel zum Karten-Gitter liegen.
                3. Lies die Kartenpeilung ab und korrigiere Deklination (Ost abziehen; West addieren).
                4. Halte den Kompass waagrecht fern von Metall, drehe deinen ganzen Körper bis die rote Nadel im Nordgehäuse steht und peile ein fernes Geländemerkmal an.
                5. Zähle Doppelschritte pro 100 m und sichere Wegpunkte offline als GPX.

                # 3. Wolkenzeichen & 30/30-Gewitterregel
                [figure:nav_weather_clouds|Wolken-Warnskala & Luftdrucktrend]
                TIP: Hohe Federwolken (Cirrus), die zu grauem Schichtschleier mit Sonnenring verdichten, kündigen binnen 12–24 h eine Regenfront an.
                1. Flache weiße Quellwolken bleiben meist stabil; rasch auftürmende dunkle Amboss-Wolken bringen Blitzschlag und Fallböen.
                2. Plötzliche Winddrehung bei fallendem Luftdruck signalisiert unmittelbare Sturmgefahr.
                3. 30/30-Regel bei Gewitter: Bei <=30 s zwischen Blitz und Donner (<10 km) sofort Grate, Einzelbäume und Metall verlassen; im niedrigen dichten Wald warten bis 30 Min nach letztem Donner.

                # 4. Schattenstab & Analoguhr-Navigation
                [figure:nav_solar_celestial|West-Ost-Schattenlinie & Polarstern-Peilung]
                1. Stecke einen geraden 1-m-Stab senkrecht in ebenen Boden und markiere die Schattenspitze mit einem Stein ("West").
                2. Markiere nach 15–20 Minuten die gewanderte Schattenspitze ("Ost").
                3. Die Linie von Stein 1 zu Stein 2 verläuft West nach Ost; mit West links blickst du genau nach Norden.
                4. Analoguhr (Nordhalbkugel, Sonnenzeit): Stundenzeiger zur Sonne richten—Winkelhalbierende zwischen Zeiger und 12 Uhr weist nach Süden.

                # 5. Sternenpeilung: Polarstern & Kreuz des Südens
                CHECKLIST: Klarer Nachthimmel, helle Leitsterne, Horizontkontrolle.
                1. Nordhalbkugel: Verlängere die hinteren beiden Kastensterne des Großen Wagens 5-mal geradeaus bis zum Polarstern (wahrer Norden ±1°).
                2. Bei Teilbewölkung nutze das W der Kassiopeia gegenüber—seine Mittelspitze deutet Richtung Polarstern.
                3. Südhalbkugel: Verlängere den Längsbalken des Kreuzes des Südens 4,5-mal zur Mittelsenkrechten der beiden hellen Zeigersterne und lote zum Horizont für wahren Süden.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "ai_model_guide",
            title = "Offline-KI-Modellguide & Benchmarks",
            body = """
                # 1. So Funktionieren Lokale KI-Modelle (GGUF)
                TIP: GGUF-Modelle laufen zu 100 % in RAM und CPU deines Smartphones ohne Internet—freier Speicher und Chip-Leistung bestimmen Tempo und Qualität.
                1. Jedes Modell hat eine Parameterzahl (360M, 0.6B, 1.7B, 3B) und Quantisierung (Q4_K_M, Q3_K_S), um Gewichte mobilkompatibel zu komprimieren.
                2. Mehr Parameter liefern breiteres Wissen, stabilere Anweisungsbefolgung und weniger Logikfehler.
                3. Zu große Modelle überlasten den freien RAM und werden von Android verlangsamt oder beendet.

                # 2. Wofür Kleine Modelle (~209 MB / 360M) Gedacht Sind
                WARNING: Sehr kleine Modelle (~150–300 MB wie SmolLM2-360M) haben ein kleines Kontextfenster und schwache Schlussfolgerung. Nutze sie niemals als alleinigen Medizin- oder Survival-Ratgeber; Wissensbasis-RAG ist bei Kleinmodellen deaktiviert.
                1. ~209-MB-Modelle bieten Sofortstart (<2 Sek.) auf knappen 3–4-GB-RAM-Geräten.
                2. Beste Einsätze: kurze Feldnotizen umformulieren, Checklisten entwerfen, Grammatik glätten, Stichwörter extrahieren und knappe Ein-Schritt-Fragen beantworten.
                3. Vermeide lange Dokumentanalysen oder komplexe Fehlersuche—prüfe kritische Schritte stets direkt in der Bibliothek.

                # 3. Passende Modellgröße Nach RAM Wählen
                CHECKLIST: Halte mindestens das 1,5- bis 2-Fache der GGUF-Dateigröße an freiem RAM für Kontextcache und System bereit.
                1. Ultra-Klein (~150–300 MB · 135M–360M): Maximales Tempo auf 4 GB RAM für Kurzentwürfe ohne RAG.
                2. Kompakt (~350–550 MB · 0.5B–0.6B, z. B. Qwen3-0.6B): Flüssige Ausgabe auf 4–6 GB für kurze Offline-Fragen.
                3. Ausgewogen (~700 MB–1,2 GB · 1B–1.7B, z. B. Llama-3.2-1B, Qwen3-1.7B): Optimal für 6–8 GB+; ab 1.5B–1.7B+ wird Wissensbasis-RAG mit Quellenangabe freigeschaltet.
                4. Standard (~1,8–2,6 GB+ · 3B+): Tiefstes Verständnis für 8–12-GB+-Geräte.

                # 4. Quantisierung & CPU-Tempo (Q3, Q4, Q8)
                1. Q4_K_M / Q4_0 bietet das beste Verhältnis aus Qualität und Größe.
                2. Q3_K_S / Q3_K_M senkt die Größe (~209 MB), erhöht jedoch Wiederholungsrisiko.
                3. Q8_0 benötigt doppelten RAM und eignet sich nur für 12-GB+-Geräte.
                4. Achte im Benchmark auf ARM dotprod / i8mm SIMD für 2x–3x schnellere Token-Ausgabe.

                # 5. Den Benchmark-Button Richtig Nutzen
                TIP: Tippe oben auf Benchmark, um freien RAM, CPU-SIMD und reale tok/s vor dem Download großer LLMs zu messen.
                1. Starte zuerst den Geräte-Benchmark für deine Hardware-Klasse (4GB, 8GB, 12GB+).
                2. Mit geladenem GGUF-Modell misst der Thread-Sweep (2 / 4 / 6) die schnellste Einstellung.
                3. Ziele auf >=8–12 tok/s; bei <4 tok/s wähle eine kleinere Modellstufe.
            """.trimIndent()
        )
    )

    val arabicGuides: List<LocalizedGuideEntry> = listOf(
        LocalizedGuideEntry(
            guideKey = "first_aid",
            title = "الإسعافات الأولية والإنعاش والسيطرة على النزيف",
            body = """
                # 1. أمان الموقع وفرز الإصابات MARCH
                [figure:firstaid_triage_plate|التثبيت الطارئ: الإنعاش القلبي والضغط المباشر والعاصبة]
                CHECKLIST: قفازات طبية، شاش معقم، ضمادة ضاغطة، عاصبة (تورنيكيه)، مقص طبي، بطانية حرارية.
                1. افحص الفروع المتدلية والمنحدرات أو التيارات المائية والكهرباء قبل الاقتراب من المصاب.
                2. اتبع أولوية MARCH: النزيف الغزير أولاً، مجرى الهواء، التنفس، الدورة الدموية والوقاية من انخفاض الحرارة.
                3. افحص الاستجابة بصوت واضح وهز الكتفين؛ إن لم يتنفس طبيعياً ابدأ الإنعاش فوراً.

                # 2. النزيف الحاد وتطبيق العاصبة
                WARNING: لا ترخِ أبداً عاصبة طارئة مربوطة بإحكام في البرية بعد توقف النزيف إلا بإشراف طبي مختص.
                1. اكشف الجرح بالكامل بقص أو إبعاد الملابس المبللة لتحديد مصدر النزف بدقة.
                2. احشُ الجروح العميقة بشاش معقم مباشرة على موضع النزيف واضغط بقوة متواصلة 3 دقائق كاملة على الأقل.
                3. عند النزيف الشرياني الغزير بالأطراف، لف العاصبة بارتفاع 5–8 سم فوق الجرح وليس فوق مفصل الركبة أو المرفق.
                4. شد الحزام وأدر عصا التدوير حتى يتوقف النزف الأحمر ويختفي النبض الطرفي ثم ثبت العصا بالمشبك.
                5. اكتب وقت ربط العاصبة بوضوح على الشريط أو جبهة المصاب.

                # 3. بروتوكول الإنعاش القلبي الرئوي (CPR)
                [figure:firstaid_cpr_rhythm|عمق الضغط الصدري ومعدل 100–120 ضغطة بالدقيقة]
                1. مدّد المصاب على سطح صلب وأمل الرأس للخلف برفق مع رفع الذقن لفتح مجرى الهواء.
                2. ضع كعب يد في منتصف عظم القص السفلي وشابك اليد الأخرى فوقها مع استقامة المرفقين.
                3. اضغط بقوة بعمق 5–6 سم بمعدل 100–120 ضغطة في الدقيقة مع السماح بارتداد الصدر كاملاً.
                4. إن كنت مدرباً، أعطِ نفسي إنقاذ بعد كل 30 ضغطة؛ وإلا استمر بالضغط المتواصل دون توقف.
                5. تبادل مع مسعف آخر كل دقيقتين لتجنب الإجهاد.

                # 4. تغليف انخفاض الحرارة وضربة الشمس
                [figure:firstaid_hypothermia_wrap|طبقات العزل البخاري لعلاج انخفاض الحرارة]
                WARNING: لا تفرك الأنسجة المتجمدة ولا تعطِ مشروبات دافئة لمصاب مشوش أو توقف عن الارتجاف.
                1. الحالات الخفيفة تظهر برعشة وتلعثم؛ الحالات الشديدة يتوقف فيها الارتجاف—تعامل برفق شديد عند النقل.
                2. انزع الملابس المبللة بعيداً عن الرياح وضع فراشاً عازلاً R-4+ ولف المصاب بطبقات جافة وحاجز بخار وكمادات دافئة على الصدر والعنق.
                3. لإجهاد الحرارة: انقل المصاب للظل وارفع الساقين وأعطِ سوائل أملاح برفق.
                4. لضربة الشمس (تشوش أو حرارة >40°م): برّد فوراً بالماء البارد والتهوية وكمادات باردة على الرقبة والإبطين.

                # 5. الحروق والجبائر والصدمة
                TIP: برّد الحروق الحرارية الطفيفة والمتوسطة بماء جارٍ معتدل البرودة 15–20 دقيقة قبل التغطية بضماد غير لاصق.
                1. انزع الخواتم والساعات قرب الإصابة فوراً قبل حدوث التورم.
                2. ثبّت الكسور المحتملة بوضعها بجبيرة مبطنة تشمل المفصلين أعلى الكسر وأسفله.
                3. أبقِ مصاب الصدمة دافئاً ومستلقياً مع رفع الساقين قليلاً وراقب النبض كل 10 دقائق.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "shelter_fire",
            title = "بناء المأوى الطارئ وإشعال النار",
            body = """
                # 1. اختيار الموقع وسلامة الأشجار
                WARNING: انظر للأعلى دائماً قبل التخييم—لا تنم أبداً تحت أغصان ميتة معلقة أو مجاري السيول الجافة.
                1. أعطِ الأولوية لبناء المأوى قبل الغروب عند المطر أو الرياح؛ البرد يستنزف الحرارة أسرع من العطش.
                2. اختر أرضاً مرتفعة قليلاً وجافة محمية من الرياح وقريبة من الحطب الجاف.
                3. أزل الحجارة الحادة والأغصان الرطبة قبل وضع الفرش العازل.

                # 2. مأوى A-Frame المعزول بأوراق الشجر
                [figure:shelter_fire_plate|مقطع مأوى A-Frame ومظلة الحبل المشدود وقداحة الفيروسيريوم]
                CHECKLIST: عارضة رئيسية بطول 3 أمتار، ركيزتان متشعبتان، 20+ فرعاً جانبياً، وطبقة أوراق جافة بسمك 60 سم على الأقل.
                1. ثبّت عارضة قوية بارتفاع الخصر عند المدخل مائلة نحو الأرض عند القدمين.
                2. افرش أرضية المأوى أولاً بسمك 10–15 سم من الأوراق الجافة أو إبر الصنوبر لمنع تسرب برد الأرض.
                3. اسند أغصاناً جانبية بزاوية 45 درجة متقاربة وأدخل فروعاً عرضية لتثبيت الحشوة.
                4. كدّس أوراقاً جافة وطحلب بسمك ذراع كامل (60+ سم) فوق السقف والجوانب.
                5. سد المدخل بحزمة أوراق عند الدخول للاحتفاظ بالدفء.

                # 3. المظلة المشدودة وعاكس الحرارة
                [figure:shelter_thermal_profile|توجيه حرارة النار بعاكس الجذوع الخضراء]
                1. شد حبل باراكورد 550 بارتفاع الصدر بين شجرتين سليمتين.
                2. علّق المظلة بعقدتي بروسيك منزلقين لضبط التمركز ومنع تجمع المطر.
                3. وتّد الزوايا المنخفضة جهة الريح بعقدة التشديد المتحرّكة.
                4. رص جذوعاً خضراء رطبة على بُعد متر خلف النار لتعكس الحرارة نحو المأوى.

                # 4. تحضير الصوف الجاف والقداحة المعدنية
                TIP: اجمع الأغصان اليابسة العالقة أسفل جذوع الصنوبر—أخشاب الأرض تحتفظ برطوبة خفية.
                1. جهّز ثلاث كومات قبل القدح: عش وقود رقيق كالخيط، عيدان بسمك القلم، وحطب مفلوق بسمك المعصم.
                2. نفّش لحاء البتولا أو نشارة الراتنج أو القطن فوق قطعة لحاء جافة.
                3. ثبّت طرف قداحة الفيروسيريوم داخل العش واسحب القداحة للخلف بثبات لتوجيه الشرر بدقة.
                4. ارفع العش المشتعل برفق وانفخ ببطء من الأسفل حتى تشتعل اللهب.

                # 5. إشعال النار في الطقس الرطب
                WARNING: نظّف محيط مترين حتى التراب المعدني وأطفئ الجمر تماماً بالماء والتقليب قبل المغادرة.
                1. في الغابات الرطبة افلق الفروع السميكة طولياً للوصول إلى القلب الجاف بالداخل.
                2. اكشط شرائط رقيقة متصلة على الخشب الجاف لتسهيل الاشتعال.
                3. رتب العيدان بشكل هرمي مخروطي (تيبي) ليسمح بمرور الهواء وتجفيف الطبقة الخارجية.
                4. أضف الحطب الأكبر تدريجياً دون خنق مجرى الهواء في القاعدة.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "water_food",
            title = "تنقية المياه وسلامة النباتات البرية",
            body = """
                # 1. جمع المياه والترشيح الأولي متعدد الطبقات
                [figure:water_food_plate|مرشح الرمل والفحم والغليان وكيس التقطير الشمسي]
                TIP: الينابيع الجارية في الأعالي أقل تلوثاً من البرك الراكدة، ومع ذلك يجب معالجة كل مياه السطح.
                1. اجمع الماء من أعلى المجرى بعيداً عن المسارات والمواشي والمخيمات.
                2. اترك الطين يترسب 20–30 دقيقة ثم رشّح عبر قماش نظيف أو زجاجة بطبقات (حصى -> رمل خشن -> رمل ناعم -> فحم نباتي مسحوق).
                3. الترشيح الأولي لا يقتل الفيروسات أو البكتيريا بل يزيل العكارة قبل الغليان أو التعقيم.

                # 2. معيار الغليان والارتفاع
                CHECKLIST: وعاء معدني أحادي الجدار دون بطانة بلاستيكية وغطاء لتقليل استهلاك الوقود.
                1. سخّن الماء المرشّح حتى الغليان القوي المتواصل عبر كامل السطح.
                2. استمر بالغليان دقيقة كاملة تحت ارتفاع 2000 متر، و3 دقائق كاملة فوق 2000 متر.
                3. غطِّ الإناء ليبرد طبيعياً ثم اسكبه بين كوبين نظيفين لتحسين الطعم والأكسجين.
                4. لا تستخدم أبداً أكواب الماء الملوث لغرف الماء المعقم.

                # 3. التعقيم الكيميائي والشمسي (SODIS)
                WARNING: الكلور القديم يفقد فاعليته وهو بطيء ضد الطفيليات في الماء العكر البارد—صفِّ الماء أولاً دائماً.
                1. احمِ مرشحات الألياف الدقيقة (0.1–0.2 ميكرون) من التجمد لأن الجليد يحطمها داخلياً.
                2. مع أقراص ثاني أكسيد الكلور انتظر 30 دقيقة كاملة (وحتى 4 ساعات في الماء البارد جداً).
                3. بمبيض منزلي غير معطر 5–8% أضف نقطتين لكل لتر (4 إذا كان بارداً أو عكراً) وانتظر 30–60 دقيقة.
                4. للتعقيم الشمسي ضع زجاجات PET شفافة (<2 لتر) أفقياً تحت شمس مباشرة 6 ساعات (أو يومين غائمين).

                # 4. كيس التقطير الشمسي وحصاد الندى
                1. اربط كيساً بلاستيكياً شفافاً ونظيفاً بإحكام حول غصن مورق سليم غير سام معرض للشمس.
                2. ضع حصاة صغيرة نظيفة بزاوية الكيس السفلية ليتجمع الماء المتكاثف بعيداً عن الأوراق.
                3. اجمع الماء المقطر بعد الظهيرة وانقل الكيس لغصن جديد.
                4. عند الفجر امسح قماشاً نظيفاً فوق العشب السليم واعصر الندى ثم اغله.

                # 5. اختبار صلاحية النباتات البرية الشامل
                [figure:water_edibility_flow|تسلسل اختبار صلاحية النباتات خلال 24 ساعة]
                WARNING: لا تطبّق هذا الاختبار أبداً على الفطر البري؛ فبعض الأنواع القاتلة لذيذة الطعم وتسبب فشلاً كبدياً متأخراً.
                1. اختبر نوعاً نباتياً واحداً فقط في كل مرة وافصل الأوراق عن السيقان والجذور.
                2. استبعد فوراً كل نبات بعصارة لبنية أو ملونة أو شعيرات لاذعة أو ثلاثية الأوراق أو رائحة لوز مر.
                3. افرك عينة على باطن المعصم 15 دقيقة؛ ثم المس الشفة 3 دقائق ثم ضعها على اللسان 15 دقيقة دون بلع.
                4. امضغ ملعقة صغيرة 15 دقيقة وابصق فوراً عند المرارة أو التنميل. إن سلمت فابلعها وانتظر 8 ساعات بشرب الماء النقي فقط.
                5. إن لم تظهر أعراض خلال 8 ساعات تناول ربع كوب وانتظر 8 ساعات أخرى قبل اعتماد الجزء آمناً.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "knots_rope",
            title = "العقد الأساسية والإنقاذ بالحبال",
            body = """
                # 1. اختيار الحبال وقواعد التثبيت الآمن
                CHECKLIST: باراكورد 550 للمظلات، حبل ثابت 6–8 مم لعقدة بروسيك، حبل تسلق معتمد لأوزان الأشخاص.
                WARNING: حبال المتاجر أو باراكورد 550 غير مخصصة لوقف السقوط البشري—لا تعلّق حياتك بحبل غير معتمد.
                1. افحص طول الحبل كاملاً بحثاً عن اهتراء الغلاف أو ليونة داخلية أو آثار احتراق احتكاكي.
                2. اترك ذيلاً بطول 15 سم على الأقل بعد كل عقدة وشد كل جديلة على حدة.
                3. حافظ على زاوية ارتكاز أقل من 60 درجة لتجنب مضاعفة الشد على نقاط التثبيت.

                # 2. عقدة البولاين (حلقة إنقاذ ثابتة)
                [figure:knots_rope_plate|عقدة البولاين والثمانية المزدوجة والوتدية والبروسيك]
                1. اصنع حلقة صغيرة على الحبل الرئيسي مع إبقاء الطرف العامل فوقه.
                2. أدخل الطرف العامل من الأسفل إلى الأعلى عبر الحلقة.
                3. لف الطرف خلف الحبل المشدود ثم أدخله نازلاً في نفس الحلقة بموازاة دخوله.
                4. أمسك الطرف والحلقة واسحب الحبل الرئيسي؛ لا تنغلق أبداً تحت الثقل ويسهل فكها بدفع طوقها.
                5. أضف عقدة أمان على الذيل في الحبال الصناعية الملساء.

                # 3. عقدة الثمانية المزدوجة المتتابعة
                WARNING: اربط أحزمة التسلق والإنقاذ دائماً بعقدة الثمانية المزدوجة المرتبة لا بالبولاين المنفردة.
                1. قس طول ذراع (~1.2 م) واعقد ثمانية بسيطة رخوة.
                2. مرر الطرف عبر حلقتي الأمان أو نقطة التثبيت.
                3. تتبع مسار الثمانية الأصلي بالعكس خطوة بخطوة حتى تصطف خمس أزواج متوازية دون تقاطع.
                4. شد كل خط منفرداً وتأكد من بقاء ذيل بعرض قبضة اليد.

                # 4. العقدة الوتدية وعقدة الاحتكاك بروسيك
                TIP: العقدة الوتدية سريعة التعديل على الأعمدة، بينما عقدة بروسيك تنزلق حرة دون حمل وتعض بقوة عند الشد.
                1. للعقدة الوتدية لف دورة حول العمود، اعبر قطرياً فوق الحبل، لف دورة موازية ثانية وادفع الطرف تحت التقاطع الثاني.
                2. أمّنها بنصف عقدة منزلقة على الحبال الناعمة في الرياح.
                3. لعقدة بروسيك اربط حلقة حبل 6–7 مم بعقدة صياد مزدوجة.
                4. لف الحلقة ثلاث دورات متوازية حول الحبل الرئيسي دون تداخل.
                5. حرّكها بدفع اللفات، وبسحب الحلقة تثبت فوراً لرفع الأحمال أو الصعود.

                # 5. عقدة الشد المتحرّكة للمظلات (Taut-Line)
                [figure:knots_tautline_rigging|هندسة عقدة الشد القابلة للضبط Taut-Line]
                1. لف حبل زاوية المظلة حول الوتد تاركاً نحو 35 سم.
                2. لف الطرف مرتين حول الحبل المشدود باتجاه المظلة داخل الحلقة.
                3. لف دورة أخيرة من الخارج لإغلاقها تحت نفسها.
                4. أزح العقدة بعيداً عن الوتد لشد المظلة بإحكام ضد الريح والمطر.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "solar_comms",
            title = "الطاقة الشمسية والراديو وإشارات الاستغاثة SOS",
            body = """
                # 1. توصيل الألواح الشمسية ومنظم الشحن
                [figure:solar_comms_plate|منظومة الشحن الشمسي ومرآة الإشارة وإشارات SOS الصخرية]
                WARNING: وصل البطارية بمنظم الشحن أولاً قبل توصيل اللوح الشمسي—عكس الترتيب أو القطبية يتلف المنظم.
                1. افتح اللوح في شمس خالية من الظلال بميل يعادل خط العرض؛ ظل ورقة شجر واحدة قد يخفض الإنتاج 70%+.
                2. اربط أقطاب البطارية (الأحمر موجب والأسود سالب) مع مصهر حماية ومطابقة نوع البطارية.
                3. وصل مدخل اللوح الشمسي فقط بعد ظهور قراءة الجهد.
                4. اشحن الهواتف والراديو من مخارج USB/DC المنظمة لا من اللوح مباشرة.

                # 2. حفظ البطارية في البرد الشديد
                CHECKLIST: وضع الطيران، سطوع أقل من 30%، الثيم الداكن، جيب عازل للبطاريات، كوابل احتياطية.
                1. فعّل وضع الطيران فور انقطاع الشبكة لأن البحث عن الأبراج يستنزف البطارية 3–4 أضعاف.
                2. احتفظ ببطاريات الليثيوم داخل الجيب الدافئ تحت الصفر المئوي؛ الشحن دون 0°م يتلف الخلايا.
                3. أعطِ أولوية الشحن لأجهزة الملاحة والمصباح الطبي والراديو.

                # 3. قواعد اتصال الطوارئ FRS وGMRS وVHF
                TIP: موجات VHF/UHF تنتقل على خط البصر—الصعود 30 متراً لقمة مكشوفة يمد المدى من 2 كم إلى أكثر من 35 كم.
                1. احفظ قنوات الطوارئ الشائعة: قناة 1 و20 FRS/GMRS، قنوات الطقس، والقناة 16 البحرية (156.800 ميجاهرتز).
                2. افتح كاتم الضجيج (Monitor) لسماع الإشارات الضعيفة البعيدة.
                3. أمسك الهوائي عمودياً واضغط زر الإرسال ثانية كاملة قبل التحدث بوضوح ثم أفلت الزر.
                4. أرسل رسالة موجزة: "MAYDAY / طوارئ — الإحداثيات الدقيقة — عدد المصابين — نوع الإصابة — الإمدادات المتوفرة."

                # 4. توجيه مرآة الإشارة بأصابع V
                1. أمسك المرآة على بعد 10 سم من وجهك ومد إصبعين بشكل V نحو الطائرة أو القارب أو الأفق.
                2. وجّه الهدف بين الإصبعين وأمل المرآة حتى تقع بقعة الشمس الساطعة فوق أصابع V تماماً.
                3. حرّك الوميض في مجموعات من 3 ومضات SOS—تُرى من مسافة 15–40+ كم.

                # 5. شفرة مورس SOS ورموز الإنقاذ الجوي ICAO
                [figure:comms_morse_sos|توقيت شفرة مورس SOS ورموز الإنقاذ الأرضية]
                1. الاستغاثة الدولية تتبع قاعدة الثلاثة: 3 صافرات، 3 ومضات ضوئية، 3 نيران دخانية، أو مورس S-O-S (• • •   — — —   • • •).
                2. شكّل رموزاً أرضية بارتفاع 3 أمتار على الأقل بنسبة طول إلى عرض 6:1 بمواد متباينة اللون.
                3. رموز ICAO القياسية: "V" = نحتاج مساعدة؛ "X" = نحتاج مساعدة طبية؛ "N" = لا؛ "Y" = نعم؛ "→" = نسير بهذا الاتجاه.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "map_weather_nav",
            title = "قراءة الخرائط والطقس والملاحة الطبيعية",
            body = """
                # 1. قراءة خطوط الكنتور وتضاريس الخريطة
                [figure:nav_topo_contours|خطوط الكنتور الطبوغرافية وأشكال التضاريس والانحراف المغناطيسي]
                1. ميّز الأشكال الخمسة: القمة (حلقات مغلقة)، السلسلة الجبلية (أصابع ممتدة)، الوادي (حرف V يتجه لأعلى)، الممر (سرج بين قمتين)، والمنخفض.
                2. راجع فاصل الكنتور في هامش الخريطة—تقارب الخطوط يعني جرفاً حاداً أو منحدراً شديداً.
                3. تتبّع معالم واضحة كالمجاري المائية والحواف مع تثبيت إبهامك على موقعك الفعلي.

                # 2. الانحراف المغناطيسي ونقل الاتجاه
                WARNING: تجاهل الانحراف المغناطيسي المحلي يسبب خطأ 15°+ أي انحراف أكثر من 250 متراً لكل كيلومتر سير.
                1. طابق حافة البوصلة من نقطة البداية إلى الهدف بحيث يشير سهم الاتجاه للأمام.
                2. أدر قرص البوصلة لتطابق خطوط الشمال الداخلية مع خطوط الخريطة الرأسية.
                3. اقرأ السمت الحقيقي وعدّله بالانحراف المحلي (الشرق يُطرح والغرب يُضاف).
                4. أمسك البوصلة مستوية بعيداً عن المعادن وأدر جسمك حتى تستقر الإبرة الحمراء داخل إطارها ثم سر نحو معلم بعيد.
                5. عاير خطواتك لكل 100 متر واحفظ نقاطك كملف GPX دون اتصال.

                # 3. مؤشرات السحب وسلامة العواصف
                [figure:nav_weather_clouds|تدرج سحب التحذير واتجاه البارومتر]
                TIP: السحب السمحاقية العالية التي تنخفض وتسمك إلى غطاء رمادي مع هالة حول الشمس تنذر بجبهة مطر خلال 12–24 ساعة.
                1. السحب الركامية المسطحة تدل على طقس مستقر؛ تكدّسها رأسياً كالسندان الداكن ينذر بعواصف رعدية ورياح هابطة.
                2. تغير اتجاه الريح فجأة مع هبوط الضغط الجوي ينذر بعاصفة وشيكة.
                3. قاعدة 30/30 للصواعق: إذا قل الزمن بين البرق والرعد عن 30 ثانية (<10 كم)، اهبط فوراً عن القمم والأشجار المنفردة وانتظر 30 دقيقة بعد آخر رعد.

                # 4. ملاحة عصا الظل وساعة العقارب
                [figure:nav_solar_celestial|خط غرب-شرق بعصا الظل ونجم الشمال بولاريس]
                1. اغرس عصا مستقيمة بطول متر عمودياً على أرض مستوية وضع حصاة عند طرف ظلها الأول ("الغرب").
                2. انتظر 15–20 دقيقة ثم ضع حصاة ثانية عند طرف الظل الجديد ("الشرق").
                3. الخط المستقيم بين الحصاتين يمتد من الغرب إلى الشرق؛ وعندما يكون الغرب يسارك فأنت تواجه الشمال الحقيقي.
                4. بساعة العقارب (نصف الكرة الشمالي): وجّه عقرب الساعات للشمس فيشير المنتصف بينه وبين رقم 12 إلى الجنوب.

                # 5. الملاحة بالنجوم: النجم القطبي وصليب الجنوب
                CHECKLIST: سماء صافية، نجمان دليلان واضحان، التحقق من خط الأفق.
                1. في نصف الكرة الشمالي: مدد المسافة بين نجمي طرف مغرفة الدب الأكبر 5 أضعاف لتجد نجم بولاريس (الشمال الحقيقي ±1°).
                2. إن حجب الغيم الدب الأكبر، ابحث عن كوكبة ذات الكرسي بشكل حرف W فذروتها الوسطى تشير للقطب.
                3. في نصف الكرة الجنوبي: مدد المحور الطويل لصليب الجنوب 4.5 مرات نحو العمودي بين النجمين الدليلين ثم انزل للأفق لتحديد الجنوب الحقيقي.
            """.trimIndent()
        ),
        LocalizedGuideEntry(
            guideKey = "ai_model_guide",
            title = "دليل نماذج الذكاء الاصطناعي واختبار الأداء",
            body = """
                # 1. كيف تعمل نماذج الذكاء الاصطناعي المحلية (GGUF)
                TIP: تعمل نماذج GGUF بالكامل داخل ذاكرة RAM ومعالج الهاتف دون إنترنت—تحدد الذاكرة المتاحة وسرعة المعالج جودة الإجابة وسرعتها.
                1. يتميز كل نموذج بعدد المعاملات (360M، 0.6B، 1.7B، 3B) ومستوى الضغط (Q4_K_M، Q3_K_S) لتقليص الحجم على الهاتف.
                2. زيادة المعاملات تمنح فهماً أوسع والتزاماً أدق بالتعليمات الطويلة.
                3. النماذج الكبيرة تتطلب ذاكرة RAM حرة أكبر، وإلا تبطئ الهاتف أو يغلقها النظام.

                # 2. وظيفة النماذج الصغيرة (~209 ميجابايت / 360M)
                WARNING: النماذج المصغرة جداً (~150–300 ميجابايت مثل SmolLM2-360M) ذات نافذة سياق ضيقة واستنتاج محدود. لا تعتمد عليها كمرجع طبي أو للبقاء، وقد تم تعطيل البحث المرجعي (RAG) فيها لتجنب تشتت النموذج.
                1. صُمم نموذج ~209 ميجابايت للإقلاع الفوري (<2 ثانية) والهواتف محدودة الذاكرة (3–4 جيجابايت RAM).
                2. أفضل استخداماته: إعادة صياغة الملاحظات القصيرة، كتابة قوائم ورسائل موجزة، تصحيح النصوص، واستخراج الكلمات المفتاحية.
                3. تجنب استخدامه لتحليل الملفات الطويلة أو الأسئلة المعقدة—راجع الأدلة مباشرة من المكتبة دائماً.

                # 3. اختيار الحجم المناسب لذاكرة هاتفك
                CHECKLIST: اترك دائماً 1.5 إلى 2 ضعف حجم ملف GGUF متاحاً في ذاكرة RAM لتشغيل السياق والنظام بسلاسة.
                1. مصغر جداً (~150–300 ميجابايت · 135M–360M): سرعة قصوى على 4 جيجابايت RAM للمسودات السريعة دون RAG.
                2. مدمج (~350–550 ميجابايت · 0.5B–0.6B مثل Qwen3-0.6B): أداء سريع على 4–6 جيجابايت للأسئلة القصيرة.
                3. متوازن (~700 ميجابايت–1.2 جيجابايت · 1B–1.7B مثل Llama-3.2-1B وQwen3-1.7B): الأنسب لهواتف 6–8+ جيجابايت؛ ومن 1.5B+ يتفعل RAG المرجعي الموثق.
                4. قياسي (~1.8–2.6+ جيجابايت · 3B+): أقوى استنتاج وتلخيص متعدد الوثائق لهواتف 8–12+ جيجابايت.

                # 4. الضغط وسرعة المعالج (Q3 وQ4 وQ8)
                1. Q4_K_M / Q4_0 هو التوازن الأفضل بين الدقة والحجم.
                2. Q3_K_S يقلص الحجم (~209 ميجابايت) للأجهزة الضعيفة مع احتمال أعلى للتكرار.
                3. Q8_0 يضاعف استهلاك RAM ويخصص لأجهزة 12+ جيجابايت.
                4. راقب دعم ARM dotprod / i8mm في نتائج الاختبار لتسريع القراءة 2–3 أضعاف.

                # 5. استخدام زر Benchmark لاختيار النموذج
                TIP: اضغط زر Benchmark أعلاه لقياس الذاكرة الحرة وقدرات المعالج وسرعة tok/s قبل تنزيل النماذج الكبيرة.
                1. شغّل اختبار الجهاز أولاً لمعرفة فئة هاتفك الفعلية.
                2. عند تحميل نموذج GGUF يمكنك اختبار المسارات (2 / 4 / 6 threads) لاكتشاف الأسرع.
                3. استهدف 8–12+ tok/s؛ وإن كانت السرعة أقل من 4 tok/s فاختر فئة نموذج أصغر.
            """.trimIndent()
        )
    )
}
