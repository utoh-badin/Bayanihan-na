package com.example.game

import androidx.compose.ui.graphics.Color

object WorldBuilder {
    // Spacious expanded flat terrain playable bounds framed by the uniform Narra tree wall
    const val WORLD_MIN_X = -35.5f
    const val WORLD_MAX_X = 35.5f
    const val WORLD_MIN_Z = -16.2f // Invisible traffic guard: allows boarding parked jeepneys, blocks oncoming lanes!
    const val WORLD_MAX_Z = 26.8f
    const val ROAD_Z = -18.8f
    const val ROAD_GUARD_Z = -16.2f

    const val TERRAIN_WIDTH = 96f
    const val TERRAIN_DEPTH = 72f
    const val TERRAIN_CENTER_Z = 2.0f

    const val RIVER_MIN_Z = 12.6f
    const val RIVER_MAX_Z = 20.6f
    const val BRIDGE_X = 0.0f
    const val BRIDGE_Z = 16.6f
    const val BRIDGE_HALF_WIDTH = 2.8f

    private fun buildModularPlots(): List<TerrainPlot> {
        val list = mutableListOf<TerrainPlot>()
        for (gx in -3..3) {
            for (gz in -2..2) {
                val isOuterEdge = kotlin.math.abs(gx) == 3 || gz == 2
                list += TerrainPlot(
                    gridX = gx,
                    gridZ = gz,
                    size = 12f,
                    unlocked = !isOuterEdge,
                    zoneTag = when {
                        gz == -2 -> "highway"
                        gz == 1 -> "river"
                        gz == 2 -> "expansion_south"
                        gx == -3 -> "expansion_west"
                        gx == 3 -> "expansion_east"
                        gx == 0 && gz == 0 -> "plaza_core"
                        gx < 0 -> "purok_west"
                        else -> "purok_east"
                    },
                )
            }
        }
        return list
    }

    /**
     * Frames the entire expanded outer map horizon with ONE uniform Philippine tree silhouette
     * (rounded Narra/Acacia canopies only — zero mixed species, zero pines, zero blank edges).
     */
    private fun addPinoyPerimeterWall(trees: MutableList<WorldTree>) {
        // West & East dense uniform double-row Narra wall (leaves river channel cleanly framed)
        for (z in -24..28 step 4) {
            if (z in 12..21) continue
            val s = 1.08f + (kotlin.math.abs(z) % 2) * 0.05f
            trees += WorldTree(TreeKind.NARRA, -39.2f, z.toFloat(), scale = s)
            trees += WorldTree(TreeKind.NARRA, 39.2f, z.toFloat(), scale = s)
            trees += WorldTree(TreeKind.NARRA, -42.8f, z.toFloat() + 2.0f, scale = s + 0.14f)
            trees += WorldTree(TreeKind.NARRA, 42.8f, z.toFloat() + 2.0f, scale = s + 0.14f)
        }

        // Far North uniform Narra wall behind the widened coastal highway
        for (x in -40..40 step 4) {
            val s = 1.12f + (kotlin.math.abs(x) % 2) * 0.05f
            trees += WorldTree(TreeKind.NARRA, x.toFloat(), -25.8f, scale = s)
            if (kotlin.math.abs(x) % 8 == 0) {
                trees += WorldTree(TreeKind.NARRA, x.toFloat() + 2.0f, -29.2f, scale = s + 0.16f)
            }
        }

        // South uniform Narra wall beyond the wide river meadow
        for (x in -40..40 step 4) {
            val s = 1.10f + (kotlin.math.abs(x) % 2) * 0.05f
            trees += WorldTree(TreeKind.NARRA, x.toFloat(), 29.2f, scale = s)
            if (kotlin.math.abs(x) % 8 == 4) {
                trees += WorldTree(TreeKind.NARRA, x.toFloat() + 2.0f, 32.6f, scale = s + 0.14f)
            }
        }

        // Uniform Narra flank caps framing both ends of the wide river opening cleanly
        listOf(-39.2f to 11.2f, 39.2f to 11.2f, -39.2f to 22.0f, 39.2f to 22.0f).forEach { (tx, tz) ->
            trees += WorldTree(TreeKind.NARRA, tx, tz, scale = 1.14f)
        }
    }

    fun buildWorld(theme: BarangayKey, homeTheme: BarangayKey): BarangayWorld {
        val isVisitor = theme != homeTheme
        val homeName = homeTheme.displayName
        val curName = theme.displayName

        // Purposeful Filipino zoning (zero buildings crammed inside the central plaza!):
        // - Plaza (x: -6.2..6.2, z: -7.0..5.4): open cobblestone gathering circle + bench shade
        // - Kanto Corner (x: -12.5, z: -7.8): Aling Bebang's sari-sari store along main junction
        // - Civic East Lawn (x: 18.2, z: -7.8): Barangay Hall + flagpole off the main road
        // - West Residential Street: Player concrete house (-14.6, 4.2) beside Pinsan Miguel (-23.6, 2.6)
        // - Agricultural Edge near river: Taniman (-31.8, 6.2) beside Malaking Sapa for irrigation
        val mainSariX = -12.5f
        val mainSariZ = -7.8f
        val benchX = 5.6f
        val benchZ = 2.8f

        val buildings = mutableListOf<WorldBuilding>()
        val trees = mutableListOf<WorldTree>()
        val waterZones = mutableListOf<WaterZone>()
        val items = mutableListOf<WorldItem>()

        // Highway Paradahan Arch & Signpost (shared north entry!)
        buildings += WorldBuilding(BuildingKind.PARADAHAN_ARCH, 0f, -14.2f, 1.0f, Color(0xFF0EA5A5), Color(0xFFFBBF24), "PARADAHAN", collidable = false)
        buildings += WorldBuilding(BuildingKind.SIGNPOST, 4.8f, -12.6f, 1.0f, Color(0xFF2BB673), Color(0xFFFFFFFF), theme.shortLabel, radius = 0.6f)

        // Civic Landmark: Barangay Hall set back on its own spacious East Lawn off the main road
        buildings += WorldBuilding(
            BuildingKind.BARANGAY_HALL,
            18.2f,
            -7.8f,
            1.0f,
            primaryColor = Color(0xFFFFF8E7),
            accentColor = when (theme) {
                BarangayKey.BAYBAYIN -> Color(0xFF0E7C86)
                BarangayKey.BUNDOK -> Color(0xFF2B8A68)
                BarangayKey.KANTO -> Color(0xFFD96B43)
            },
            label = "BRGY. HALL",
            radius = 3.5f,
        )

        // Agricultural Landmark: Community Garden (taniman) near Malaking Sapa for natural irrigation
        buildings += WorldBuilding(
            BuildingKind.GARDEN_PLOT,
            -31.8f,
            6.2f,
            1.0f,
            primaryColor = Color(0xFF6B4423),
            accentColor = Color(0xFF4CAF50),
            label = "TANIMAN",
            radius = 3.2f,
            collidable = false,
        )

        // Lamp posts cleanly spaced along main road, civic walk, residential lane & riverside promenade
        listOf(-20.0f, -9.5f, -4.4f, 4.4f, 11.2f, 24.5f).forEach { lx ->
            buildings += WorldBuilding(BuildingKind.LAMP_POST, lx, -13.4f, 1f, radius = 0.35f)
        }
        listOf(
            -9.4f to -1.8f,
            -19.2f to 6.8f,
            11.8f to -2.2f,
            18.2f to -1.8f,
            -3.8f to 11.2f,
            3.8f to 11.2f,
        ).forEach { (lx, lz) ->
            buildings += WorldBuilding(BuildingKind.LAMP_POST, lx, lz, 1f, radius = 0.35f)
        }

        // Main Sari-Sari Store (Aling Bebang's!) positioned at the busy West Kanto junction outside the plaza
        buildings += WorldBuilding(
            BuildingKind.SARI_SARI,
            mainSariX,
            mainSariZ,
            1.05f,
            primaryColor = when (theme) {
                BarangayKey.BAYBAYIN -> Color(0xFF2A9D8F)
                BarangayKey.BUNDOK -> Color(0xFF2BB673)
                BarangayKey.KANTO -> Color(0xFFEE6C4D)
            },
            accentColor = Color(0xFFFBBF24),
            label = "SARI-SARI",
            radius = 2.4f,
        )

        // Shaded wooden bench on the south-east rim of the open central plaza
        buildings += WorldBuilding(BuildingKind.BENCH, benchX, benchZ, 1f, radius = 1.0f)

        // Wide flat-banked creek/river (Malaking Sapa) spanning east–west with clear center bridge crossing
        val waterHabitat = if (theme == BarangayKey.BAYBAYIN) "ocean" else "creek"
        waterZones += WaterZone(-44f, 44f, RIVER_MIN_Z, RIVER_MAX_Z, waterHabitat)
        buildings += WorldBuilding(BuildingKind.WOODEN_BRIDGE, BRIDGE_X, BRIDGE_Z, 1.0f, collidable = false)

        // Traditional Pinoy outrigger bangka boats moored along the wide waterway
        buildings += WorldBuilding(BuildingKind.BANGKA_BOAT, -11.5f, 16.4f, 1.0f, Color(0xFFE63946), Color(0xFFFBBF24), collidable = false)
        if (theme == BarangayKey.BAYBAYIN) {
            buildings += WorldBuilding(BuildingKind.BANGKA_BOAT, 13.8f, 16.8f, 0.94f, Color(0xFF0EA5A5), Color(0xFFFFFFFF), collidable = false)
        } else {
            buildings += WorldBuilding(BuildingKind.BANGKA_BOAT, 14.4f, 16.6f, 0.90f, Color(0xFF2BB673), Color(0xFFFACC15), collidable = false)
        }

        // Spacious residential lots & roadside market stalls (generous gap between every roof, porch & yard!)
        when (theme) {
            BarangayKey.BAYBAYIN -> {
                // West residential street (Miguel beside player's lot at -14.6, 4.2) + spacious corner lot
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, -23.6f, 2.6f, 1.04f, radius = 2.3f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, -24.8f, -7.8f, 0.98f, Color(0xFFFCE7C8), Color(0xFF0EA5A5), radius = 2.4f)
                // East mango grove homes
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, 24.2f, 3.8f, 1.02f, radius = 2.3f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, 32.0f, 5.2f, 1.0f, radius = 2.3f)
                // Roadside market entry stalls (outside plaza circle!)
                buildings += WorldBuilding(BuildingKind.FISHBALL_CART, -4.4f, -10.8f, 1f, Color(0xFFE63946), Color(0xFFFFD166), label = "FISHBALL", radius = 1.2f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, 6.8f, -10.6f, 1f, Color(0xFF38BDF8), Color(0xFFF4A261), label = "BUKO", radius = 1.6f)

                // Coastal coconuts along the wide river promenade & Timog Meadow
                listOf(
                    -22.0f to 10.6f, -14.5f to 10.6f, -7.5f to 10.6f,
                    7.2f to 10.6f, 14.8f to 10.6f, 22.8f to 10.6f, 30.8f to 10.6f,
                    -12.0f to 23.6f, 11.8f to 23.6f,
                ).forEachIndexed { idx, (tx, tz) ->
                    trees += WorldTree(TreeKind.COCONUT, tx, tz, 1.0f + (idx % 2) * 0.14f, lean = if (idx % 2 == 0) 0.24f else -0.22f)
                }
                listOf(15.2f to 5.4f, 28.6f to -2.2f, 33.4f to -8.0f, -32.2f to -4.6f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.MANGO, tx, tz, 1.06f, hasMangoes = true)
                }
                listOf(-35.2f to 10.2f, 34.8f to 10.0f, 20.5f to 24.4f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.BANANA, tx, tz, 1.02f)
                }
                listOf(-32.2f to -11.4f, 27.6f to -11.4f, 10.2f to 4.2f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.NARRA, tx, tz, 1.04f)
                }
            }

            BarangayKey.BUNDOK -> {
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, -23.6f, 2.6f, 1.06f, radius = 2.3f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, -24.8f, -7.8f, 0.98f, Color(0xFFFEF3C7), Color(0xFF2BB673), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 30.2f, -7.6f, 0.98f, Color(0xFFE0F2FE), Color(0xFFD97706), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, 24.2f, 3.8f, 1.02f, radius = 2.3f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, 6.8f, -10.6f, 1f, Color(0xFF16A374), Color(0xFFF4A261), label = "FRESH PRUTAS", radius = 1.6f)

                // Lush Narra shade trees, Mango orchard, Banana clumps & Bamboo (no pines!)
                listOf(
                    -32.4f to -10.2f, -33.4f to -2.4f, 32.8f to 3.4f, 25.0f to -11.4f,
                    -18.8f to 10.4f, 18.8f to 10.4f, -14.2f to 24.2f, 14.0f to 24.2f,
                ).forEachIndexed { idx, (tx, tz) ->
                    trees += WorldTree(TreeKind.NARRA, tx, tz, 1.0f + (idx % 3) * 0.12f)
                }
                listOf(14.8f to 5.4f, 28.6f to 1.0f, 11.4f to 7.8f, -7.6f to 8.6f, 30.8f to 7.6f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.MANGO, tx, tz, 1.06f, hasMangoes = true)
                }
                listOf(-18.6f to -3.6f, -19.2f to -11.2f, 34.4f to -2.0f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.BAMBOO, tx, tz, 1.0f)
                }
                listOf(-35.2f to 10.4f, 22.8f to 24.4f, -22.2f to 24.4f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.BANANA, tx, tz, 1.05f)
                }
            }

            BarangayKey.KANTO -> {
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, -24.8f, -7.8f, 1.0f, Color(0xFFFDE68A), Color(0xFFE63946), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 30.2f, -7.6f, 1.0f, Color(0xFFFCE7C8), Color(0xFF2B59C3), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 15.2f, 4.2f, 0.96f, Color(0xFFFFE4E6), Color(0xFFEE6C4D), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, -23.6f, 2.6f, 1.0f, radius = 2.3f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, 25.4f, 4.6f, 1.0f, radius = 2.3f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, -4.4f, -10.8f, 1f, Color(0xFF16A374), Color(0xFFF4A261), label = "FRESH PRUTAS", radius = 1.6f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, 6.4f, -10.6f, 1f, Color(0xFFE63946), Color(0xFFFFD166), label = "HALO-HALO", radius = 1.6f)
                buildings += WorldBuilding(BuildingKind.FISHBALL_CART, -6.8f, 7.6f, 1f, Color(0xFFE63946), Color(0xFFFFD166), label = "KWEK-KWEK", radius = 1.2f)

                listOf(19.6f to 8.4f, 32.8f to 2.2f, -32.6f to -3.6f, 10.6f to 8.8f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.MANGO, tx, tz, 1.04f, hasMangoes = true)
                }
                listOf(-31.8f to -11.4f, 34.4f to -11.4f, 22.8f to 10.6f, -18.5f to 10.6f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.COCONUT, tx, tz, 1.0f, lean = 0.18f)
                }
                listOf(-35.2f to 10.4f, 34.0f to 9.8f, 11.4f to 24.0f, -11.4f to 24.0f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.BANANA, tx, tz, 1.0f)
                }
                trees += WorldTree(TreeKind.NARRA, 24.8f, -11.2f, 1.08f)
            }
        }

        // Cute accent bushes & potted flowers framing Sari-Sari Store & Barangay Hall entrances cleanly
        trees += WorldTree(TreeKind.FLOWER_POT, mainSariX + 2.5f, mainSariZ + 1.8f, 1f, color = Color(0xFFFF5C8A))
        trees += WorldTree(TreeKind.FLOWER_POT, mainSariX - 2.5f, mainSariZ + 1.8f, 1f, color = Color(0xFFFACC15))
        trees += WorldTree(TreeKind.FLOWER_POT, 15.2f, -4.8f, 1f, color = Color(0xFFE63946))
        trees += WorldTree(TreeKind.FLOWER_POT, 21.2f, -4.8f, 1f, color = Color(0xFF38BDF8))
        trees += WorldTree(TreeKind.BUSH, -19.2f, 4.4f, 0.9f, color = Color(0xFF4CAF50))
        trees += WorldTree(TreeKind.BUSH, 9.2f, 2.2f, 0.92f, color = Color(0xFF52B788))

        // Add the dense uniform Narra perimeter tree wall framing the expanded horizon!
        addPinoyPerimeterWall(trees)

        // Fish spots swimming cleanly inside the wide Malaking Sapa waterway
        items += listOf(
            WorldItem("fish_1", ItemKind.FISH_SPOT, -18.5f, 15.6f, -18.5f, 15.6f, habitat = waterHabitat, swimPhase = 0.4f),
            WorldItem("fish_2", ItemKind.FISH_SPOT, -6.5f, 17.4f, -6.5f, 17.4f, habitat = waterHabitat, swimPhase = 1.8f),
            WorldItem("fish_3", ItemKind.FISH_SPOT, 8.8f, 15.4f, 8.8f, 15.4f, habitat = waterHabitat, swimPhase = 3.2f),
            WorldItem("fish_4", ItemKind.FISH_SPOT, 21.5f, 17.6f, 21.5f, 17.6f, habitat = waterHabitat, swimPhase = 4.6f),
        )

        // Gatherable mangoes near the spacious Mango Grove & Taniman road
        val mangoSpots = listOf(
            13.2f to 6.8f,
            21.2f to 7.4f,
            -27.8f to -3.6f,
            28.2f to -2.6f,
        )
        mangoSpots.forEachIndexed { idx, (mx, mz) ->
            items += WorldItem("mango_$idx", ItemKind.MANGO, mx, mz, mx, mz)
        }

        // Trash piles (kalat) neatly outside Aling Bebang's kanto sari-sari store & walkway
        val trashSpots = listOf(
            (mainSariX + 1.4f) to (mainSariZ + 4.4f),
            (mainSariX - 2.2f) to (mainSariZ + 4.0f),
            -8.2f to -4.2f,
            5.2f to -6.2f,
            -3.8f to -8.6f,
        )
        trashSpots.forEachIndexed { idx, (tx, tz) ->
            items += WorldItem("trash_$idx", ItemKind.TRASH, tx, tz, tx, tz)
        }

        // Parked Jeepneys at Paradahan (North Highway) for inter-barangay travel!
        val parkedJeeps = BarangayKey.entries.mapIndexed { idx, bk ->
            val jx = (idx - 1) * 7.6f
            ParkedJeepney(
                key = bk,
                label = bk.displayName,
                x = jx,
                z = -15.6f,
                primary = bk.jeepPrimary,
                accent = bk.jeepAccent,
                isCurrent = bk == theme,
            )
        }

        // NPCs positioned purposefully at their real barangay stations
        val npcs = listOf(
            NpcEntity(
                id = NpcId.CARDO,
                name = "Kapitan Cardo",
                role = "Tamaraw · Captain",
                badgeColor = Color(0xFFD97706),
                x = 1.8f,
                z = -1.8f,
                greet = if (isVisitor) {
                    "Aba, kapitbahay from $homeName! Welcome sa $curName! Chika at barter tayo—pero syempre lamang pa rin kami sa fiesta vibes, charot!"
                } else {
                    "Magandang araw, ka-barangay! Gusto mo bang silipin ang lagay ng $curName at ng ating Barangay Hall?"
                },
                introGreet = "Aba, bagong salta! Welcome sa $curName, 'nak! Ako si Kapitan Cardo—masaya kaming nandito ang pamilya ni Miguel.",
                introFollowup = "Feel at home dito sa barangay, 'nak! Balik ka lang sa akin kapag may kailangan ka.",
                visitorTease = "Haha, palaban ah! Sige na nga, bida-bida rin kayo sa $homeName—pero dito sa $curName, sariling pride pa rin! Apir sa friendly rivalry!",
                shareEmpty = "Ay salamat sa mabuting loob, 'nak! Kuha ka muna ng mangga sa Grove, bangus sa Sapa, o kalat sa daan.",
                selfishLine = "Hala ka, 'nak! Solo-solo lang? I-report ko 'yan kay Mareng Marites sa barangay GC, charot!",
            ),
            NpcEntity(
                id = NpcId.BEBANG,
                name = "Aling Bebang",
                role = "Chicken · Sari-Sari",
                badgeColor = Color(0xFFE63946),
                x = mainSariX + 0.2f,
                z = mainSariZ + 3.0f,
                greet = if (isVisitor) {
                    "Buk-buk-buk! Uy suki from $homeName, buti napadalaw! Bili-benta lang tayo rito ha—walang sulutan ng suki at meter, hehe!"
                } else {
                    "Buk-buk-buk! Welcome sa sari-sari store, suki! Tulungan mo muna ako maglinis ng tapat?"
                },
                introGreet = "Buk-buk-buk! Uy, pinsan ni Miguel! Ako si Aling Bebang, tindera rito sa kanto. Daan ka lang anytime, suki!",
                introFollowup = "Buk-buk-buk! Pahinga ka muna galing biyahe, suki!",
                visitorTease = "Ay grabe siya, buk-buk-buk! O sige, 1 point sa $homeName—pero patikimin kita ng secret halo-halo ng $curName next time!",
                shareEmpty = "Ay wala ka pa palang bitbit, suki! Punta ka sa Mango Grove o Taniman tapos balik ka!",
                selfishLine = "Ay wow, damot vibes! Naku, abangan mo ang trending chika mamaya sa kanto—pati sa Paradahan usap-usapan ka!",
            ),
            NpcEntity(
                id = NpcId.BOGART,
                name = "Kuya Bogart",
                role = "Askal · Farmer",
                badgeColor = Color(0xFF16A374),
                x = -27.2f,
                z = 6.2f,
                greet = if (isVisitor) {
                    "Arf! Oy, tropa from $homeName! Sariwa ang gulay dito sa Taniman—bili o swap snacks tayo!"
                } else {
                    "Arf! Yo, tropa! Busy ako sa pagdidilig ng pechay at kamatis dito sa Taniman."
                },
                introGreet = "Arf! Welcome sa $curName! Ako si Kuya Bogart, magsasaka rito sa Taniman. Basta pinsan ni Miguel, tropa na rin!",
                introFollowup = "Arf! Fresh ang ani namin dito—sariwa tulad ng simoy ng hapon!",
                visitorTease = "Woof! Boom panis, bro—laugh trip ka! Pero bawi kami sa $curName bukas, solid apir lang muna bago ka umuwi sa $homeName!",
                shareEmpty = "Arf! Chill lang, bro—kuha ka muna ng mangga sa east, bangus sa sapa, o magpulot ng kalat!",
                selfishLine = "Aray naman, bro! Pati gulay at buto ipinagdamot mo pa? Baka i-post kita ni Marites sa 'Barangay Gossip Alerts'!",
            ),
            NpcEntity(
                id = NpcId.MIGUEL,
                name = "Pinsan Miguel",
                role = "Cousin · Guide",
                badgeColor = Color(0xFF0EA5A5),
                x = 2.0f,
                z = -12.6f,
                greet = "Kumusta na, pinsan? Enjoy mo lang ang pag-ikot dito sa barangay!",
                introGreet = "Tara, samahan kita para ipakilala kita sa buong barangay!",
                introFollowup = "Nasa tabi mo lang ako—kausapin natin sina Kapitan Cardo, Aling Bebang, at Kuya Bogart!",
                visitorTease = "Tara balik sa home barangay natin kung gusto mo na mag-upgrade!",
                shareEmpty = "Salamat, pinsan! Ipunin mo lang muna yung gamit mo.",
                selfishLine = "Uy pinsan, share-share din pag may time!",
            ),
        )

        return BarangayWorld(
            key = theme,
            buildings = buildings,
            trees = trees,
            waterZones = waterZones,
            parkedJeeps = parkedJeeps,
            npcs = npcs,
            items = items,
            roadZ = ROAD_Z,
            plazaCenterZ = -0.8f,
            plots = buildModularPlots(),
        )
    }

    fun detectZoneName(theme: BarangayKey, x: Float, z: Float): String = when {
        z < -12.0f -> "Paradahan"
        z > 20.6f -> "Timog Meadow"
        z > 11.4f -> "Malaking Sapa"
        x > 11.5f && z < -3.0f -> "Barangay Hall"
        x < -27.2f && z in 1.0f..11.0f -> "Taniman"
        x > 11.0f -> "Mango Grove"
        x < -10.5f && z < -1.0f -> "Sari-Sari Kanto"
        x < -10.0f && z >= -1.0f -> "Purok Tirahan"
        z < -7.2f && x in -8.0f..11.0f -> if (theme == BarangayKey.KANTO) "Food Kanto" else "Purok North"
        x in -6.5f..7.5f && z in -7.2f..6.0f -> "Plaza"
        else -> "Kubo Village"
    }

    fun initialVehicles(): List<PassingVehicle> = listOf(
        PassingVehicle(1, false, -20f, -21.1f, 6.2f, Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFFFEF08A)),
        PassingVehicle(2, true, 12f, -17.9f, -4.4f, Color(0xFFEE6C4D), Color(0xFFFFD166), Color(0xFFFEF3C7)),
        PassingVehicle(3, false, 24f, -21.1f, 5.5f, Color(0xFF2BB673), Color(0xFFF59E0B), Color(0xFFE0F2FE)),
    )
}
