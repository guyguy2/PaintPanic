package com.happypuppy.paintpanic.sim

import kotlin.math.abs

/**
 * Deterministic catalog of all 6 Skill Tiers x 8 Cutaway Houses (48 structures)
 * and the 6 hidden 8-word studio mottos.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object HouseCatalog {

    data class TierSpec(
        val tier: Int,
        val name: String,
        val twist: TwistType,
        val backdropKey: String,
        val mottoWords: List<String>,
    )

    private data class TemplateSpec(
        val houseIndex: Int,
        val name: String,
        val numFloors: Int,
        val panelsPerFloor: List<Int>,
        val floorBounds: List<Pair<Float, Float>>,
        val shaftXs: List<Float>,
        val ladderDefs: List<Triple<Float, Int, Int>>, // x, bottomFloor, topFloor
        val baseTimeSec: Float,
    )

    val TIERS: List<TierSpec> = listOf(
        TierSpec(
            tier = 1,
            name = "Primer Coat",
            twist = TwistType.STANDARD,
            backdropKey = "bg_street_morning",
            mottoWords = listOf("Measure", "Twice", "Paint", "Once", "Never", "Drop", "Your", "Brush"),
        ),
        TierSpec(
            tier = 2,
            name = "Clear Varnish",
            twist = TwistType.CLEAR_VARNISH,
            backdropKey = "bg_street_afternoon",
            mottoWords = listOf("Steady", "Feet", "Skip", "Every", "Open", "Elevator", "Shaft", "Safely"),
        ),
        TierSpec(
            tier = 3,
            name = "Quick-Dry Rush",
            twist = TwistType.DRY_BRUSH,
            backdropKey = "bg_street_sunset",
            mottoWords = listOf("A", "Fresh", "Dip", "Keeps", "Every", "Corner", "Bright", "Today"),
        ),
        TierSpec(
            tier = 4,
            name = "Dimmer Switch",
            twist = TwistType.DIMMER_SWITCH,
            backdropKey = "bg_street_midnight",
            mottoWords = listOf("Listen", "Close", "Follow", "Chimes", "Through", "Every", "Dark", "Room"),
        ),
        TierSpec(
            tier = 5,
            name = "Double Coat",
            twist = TwistType.DOUBLE_COAT,
            backdropKey = "bg_street_autumn",
            mottoWords = listOf("Sweet", "Peppermint", "Buys", "Time", "While", "Painting", "Clear", "Coats"),
        ),
        TierSpec(
            tier = 6,
            name = "Master Decorator",
            twist = TwistType.MASTER_DECORATOR,
            backdropKey = "bg_street_storm",
            mottoWords = listOf("True", "Craft", "Shines", "Brightest", "When", "Every", "Wall", "Gleams"),
        ),
    )

    // Vibrant 16-bit pastel/arcade wall paint colors (strictly no pink/magenta)
    private val ROOM_COAT_COLORS = intArrayOf(
        0x38BDF8, // Sky cyan
        0xFBBF24, // Warm butter yellow
        0x34D399, // Sage mint
        0xFB923C, // Coral terracotta
        0x60A5FA, // Periwinkle blue
        0xA3E635, // Spring lime
    )

    private val TEMPLATES: List<TemplateSpec> = listOf(
        // 1. Cottage: 3 floors, 36 panels (12 + 12 + 12)
        TemplateSpec(
            houseIndex = 1,
            name = "Cottage",
            numFloors = 3,
            panelsPerFloor = listOf(12, 12, 12),
            floorBounds = listOf(72f to 888f, 72f to 888f, 96f to 864f),
            shaftXs = listOf(480f),
            ladderDefs = listOf(
                Triple(190f, 0, 1),
                Triple(770f, 0, 1),
                Triple(290f, 1, 2),
                Triple(670f, 1, 2),
            ),
            baseTimeSec = 135f,
        ),
        // 2. Townhouse: 3 floors, 42 panels (14 + 14 + 14)
        TemplateSpec(
            houseIndex = 2,
            name = "Townhouse",
            numFloors = 3,
            panelsPerFloor = listOf(14, 14, 14),
            floorBounds = listOf(56f to 904f, 56f to 904f, 80f to 880f),
            shaftXs = listOf(480f),
            ladderDefs = listOf(
                Triple(165f, 0, 2),
                Triple(795f, 0, 2),
                Triple(330f, 0, 1),
                Triple(630f, 1, 2),
            ),
            baseTimeSec = 145f,
        ),
        // 3. Duplex: 4 floors, 48 panels (12 + 12 + 12 + 12)
        TemplateSpec(
            houseIndex = 3,
            name = "Duplex",
            numFloors = 4,
            panelsPerFloor = listOf(12, 12, 12, 12),
            floorBounds = listOf(64f to 896f, 64f to 896f, 80f to 880f, 108f to 852f),
            shaftXs = listOf(480f),
            ladderDefs = listOf(
                Triple(180f, 0, 2),
                Triple(780f, 0, 2),
                Triple(280f, 1, 3),
                Triple(680f, 1, 3),
            ),
            baseTimeSec = 160f,
        ),
        // 4. Manor: 4 floors, 54 panels (14 + 14 + 14 + 12)
        TemplateSpec(
            houseIndex = 4,
            name = "Manor",
            numFloors = 4,
            panelsPerFloor = listOf(14, 14, 14, 12),
            floorBounds = listOf(56f to 904f, 56f to 904f, 72f to 888f, 112f to 848f),
            shaftXs = listOf(340f, 620f),
            ladderDefs = listOf(
                Triple(150f, 0, 3),
                Triple(810f, 0, 3),
                Triple(480f, 0, 2),
                Triple(250f, 2, 3),
                Triple(710f, 2, 3),
            ),
            baseTimeSec = 175f,
        ),
        // 5. Apartment: 4 floors, 60 panels (15 + 15 + 15 + 15)
        TemplateSpec(
            houseIndex = 5,
            name = "Apartment",
            numFloors = 4,
            panelsPerFloor = listOf(15, 15, 15, 15),
            floorBounds = listOf(48f to 912f, 48f to 912f, 56f to 904f, 72f to 888f),
            shaftXs = listOf(330f, 630f),
            ladderDefs = listOf(
                Triple(140f, 0, 3),
                Triple(820f, 0, 3),
                Triple(480f, 0, 3),
                Triple(230f, 1, 2),
                Triple(730f, 1, 2),
            ),
            baseTimeSec = 185f,
        ),
        // 6. Hotel: 5 floors, 68 panels (14 + 14 + 14 + 14 + 12)
        TemplateSpec(
            houseIndex = 6,
            name = "Hotel",
            numFloors = 5,
            panelsPerFloor = listOf(14, 14, 14, 14, 12),
            floorBounds = listOf(56f to 904f, 56f to 904f, 64f to 896f, 80f to 880f, 112f to 848f),
            shaftXs = listOf(340f, 620f),
            ladderDefs = listOf(
                Triple(150f, 0, 4),
                Triple(810f, 0, 4),
                Triple(480f, 0, 3),
                Triple(245f, 1, 3),
                Triple(715f, 1, 3),
                Triple(480f, 3, 4),
            ),
            baseTimeSec = 205f,
        ),
        // 7. Clocktower Loft: 5 floors, 76 panels (16 + 16 + 16 + 14 + 14)
        TemplateSpec(
            houseIndex = 7,
            name = "Clocktower Loft",
            numFloors = 5,
            panelsPerFloor = listOf(16, 16, 16, 14, 14),
            floorBounds = listOf(44f to 916f, 44f to 916f, 56f to 904f, 80f to 880f, 88f to 872f),
            shaftXs = listOf(325f, 635f),
            ladderDefs = listOf(
                Triple(135f, 0, 4),
                Triple(825f, 0, 4),
                Triple(480f, 0, 4),
                Triple(230f, 1, 3),
                Triple(730f, 1, 3),
            ),
            baseTimeSec = 220f,
        ),
        // 8. Grand Mansion: 5 floors, 84 panels (18 + 18 + 16 + 16 + 16)
        TemplateSpec(
            houseIndex = 8,
            name = "Grand Mansion",
            numFloors = 5,
            panelsPerFloor = listOf(18, 18, 16, 16, 16),
            floorBounds = listOf(36f to 924f, 36f to 924f, 52f to 908f, 64f to 896f, 76f to 884f),
            shaftXs = listOf(320f, 640f),
            ladderDefs = listOf(
                Triple(125f, 0, 4),
                Triple(835f, 0, 4),
                Triple(480f, 0, 4),
                Triple(220f, 0, 2),
                Triple(740f, 0, 2),
                Triple(220f, 2, 4),
                Triple(740f, 2, 4),
            ),
            baseTimeSec = 240f,
        ),
    )

    val ALL_HOUSES: List<HouseSpec> by lazy {
        buildList(48) {
            for (tierSpec in TIERS) {
                for (tpl in TEMPLATES) {
                    add(buildHouse(tierSpec, tpl))
                }
            }
        }
    }

    fun getHouse(tier: Int, houseIndex: Int): HouseSpec {
        val t = tier.coerceIn(1, 6)
        val h = houseIndex.coerceIn(1, 8)
        return ALL_HOUSES[(t - 1) * 8 + (h - 1)]
    }

    fun tierSpec(tier: Int): TierSpec = TIERS[(tier - 1).coerceIn(0, TIERS.lastIndex)]

    private fun buildHouse(tierSpec: TierSpec, tpl: TemplateSpec): HouseSpec {
        val numFloors = tpl.numFloors
        val (baseY, floorSpacing, panelHeight) = when (numFloors) {
            3 -> Triple(32f, 130f, 90f)
            4 -> Triple(28f, 104f, 74f)
            else -> Triple(24f, 84f, 60f)
        }

        val floors = (0 until numFloors).map { f ->
            val (lx, rx) = tpl.floorBounds[f]
            val midX = (lx + rx) * 0.5f
            val breaks = if (tpl.shaftXs.size == 1) {
                listOf(tpl.shaftXs[0])
            } else {
                listOf(tpl.shaftXs[0], midX, tpl.shaftXs[1])
            }
            FloorDef(
                floorIndex = f,
                y = baseY + f * floorSpacing,
                leftX = lx,
                rightX = rx,
                roomBreaksX = breaks,
            )
        }

        val ladders = tpl.ladderDefs.mapIndexed { idx, (lx, bf, tf) ->
            LadderDef(id = idx + 1, x = lx, bottomFloor = bf, topFloor = tf)
        }

        val elevators = tpl.shaftXs.sorted().mapIndexed { idx, sx ->
            ElevatorShaftDef(
                id = idx + 1,
                x = sx,
                width = 48f,
                minFloor = 0,
                maxFloor = numFloors - 1,
                speed = 110f + (tierSpec.tier - 1) * 5f,
                dwellSec = 0.65f,
                initialPhaseOffset = idx * 1.4f + tpl.houseIndex * 0.35f,
            )
        }

        // Build WallPanels across walkable spans (outside shaft openings on upper floors)
        val panels = mutableListOf<WallPanelDef>()
        var panelId = 1
        var roomIdCounter = 1
        for (f in 0 until numFloors) {
            val floor = floors[f]
            val count = tpl.panelsPerFloor[f]
            val margin = 14f
            val walkableSpans = computeWalkableSegments(
                leftX = floor.leftX + margin,
                rightX = floor.rightX - margin,
                shaftXs = if (f == 0) emptyList() else tpl.shaftXs,
                shaftHalfGap = 28f,
            )
            val totalWalkableLen = walkableSpans.sumOf { (it.second - it.first).toDouble() }.toFloat()
            val spanCounts = distributeCounts(walkableSpans, count, totalWalkableLen)

            for ((segIdx, span) in walkableSpans.withIndex()) {
                val segCount = spanCounts[segIdx]
                if (segCount <= 0) continue
                val segLen = span.second - span.first
                val stepW = segLen / segCount.toFloat()
                val panelW = (stepW - 3f).coerceAtLeast(18f)
                val colorHex = ROOM_COAT_COLORS[(tierSpec.tier + f + segIdx) % ROOM_COAT_COLORS.size]
                val currentRoomId = roomIdCounter++
                for (i in 0 until segCount) {
                    val px = span.first + stepW * i + (stepW - panelW) * 0.5f
                    panels.add(
                        WallPanelDef(
                            id = panelId++,
                            floorIndex = f,
                            roomId = currentRoomId,
                            x = px,
                            width = panelW,
                            coatColorHex = colorHex,
                        )
                    )
                }
            }
        }

        // Steam pipes: placed on open floor spots clear of ladders and shafts
        val steamPipes = buildSteamPipes(tierSpec.tier, tpl, floors, ladders, elevators)

        // Paint vats: present on Dry Brush tiers (3, 5, 6)
        val paintVats = if (tierSpec.twist.usesDryBrush) {
            buildPaintVats(floors, ladders, elevators)
        } else {
            emptyList()
        }

        // Enemies + Paint Mixers
        val enemies = buildEnemies(tierSpec.tier, tpl.houseIndex, floors, elevators)
        val hasBoss = enemies.any { it.kind == EnemyKind.BUCKET_BOSS }
        val paintMixers = if (hasBoss) {
            buildPaintMixers(floors, ladders, elevators, paintVats)
        } else {
            emptyList()
        }

        // Decorative windows and doors
        val windows = mutableListOf<Pair<Int, Float>>()
        val doors = mutableListOf<Pair<Int, Float>>()
        for (f in 0 until numFloors) {
            val fl = floors[f]
            if (f == 0) {
                doors.add(0 to (fl.leftX + 52f))
                doors.add(0 to (fl.rightX - 52f))
            } else {
                val spanW = fl.rightX - fl.leftX
                windows.add(f to (fl.leftX + spanW * 0.22f))
                windows.add(f to (fl.leftX + spanW * 0.78f))
            }
        }

        val timeLimit = (tpl.baseTimeSec - (tierSpec.tier - 1) * 8f).coerceAtLeast(95f)
        val spawnX = floors[0].leftX + 56f

        return HouseSpec(
            tier = tierSpec.tier,
            houseIndex = tpl.houseIndex,
            templateName = tpl.name,
            tierName = tierSpec.name,
            backdropKey = tierSpec.backdropKey,
            twist = tierSpec.twist,
            mottoWord = tierSpec.mottoWords[tpl.houseIndex - 1],
            timeLimitSec = timeLimit,
            floorHeight = floorSpacing,
            panelHeight = panelHeight,
            spawnFloor = 0,
            spawnX = spawnX,
            floors = floors,
            panels = panels,
            ladders = ladders,
            elevators = elevators,
            steamPipes = steamPipes,
            paintVats = paintVats,
            paintMixers = paintMixers,
            enemies = enemies,
            windowPositions = windows,
            doorPositions = doors,
        )
    }

    private fun computeWalkableSegments(
        leftX: Float,
        rightX: Float,
        shaftXs: List<Float>,
        shaftHalfGap: Float,
    ): List<Pair<Float, Float>> {
        if (shaftXs.isEmpty()) return listOf(leftX to rightX)
        val sorted = shaftXs.sorted()
        val segments = mutableListOf<Pair<Float, Float>>()
        var cur = leftX
        for (sx in sorted) {
            val gapStart = (sx - shaftHalfGap).coerceIn(leftX, rightX)
            val gapEnd = (sx + shaftHalfGap).coerceIn(leftX, rightX)
            if (gapStart - cur > 24f) {
                segments.add(cur to gapStart)
            }
            cur = maxOf(cur, gapEnd)
        }
        if (rightX - cur > 24f) {
            segments.add(cur to rightX)
        }
        return segments
    }

    private fun distributeCounts(
        spans: List<Pair<Float, Float>>,
        total: Int,
        totalLen: Float,
    ): IntArray {
        val counts = IntArray(spans.size)
        if (spans.isEmpty() || totalLen <= 0f) return counts
        var assigned = 0
        for (i in spans.indices) {
            val len = spans[i].second - spans[i].first
            val c = kotlin.math.floor((len / totalLen) * total).toInt().coerceAtLeast(1)
            counts[i] = c
            assigned += c
        }
        var idx = 0
        while (assigned < total) {
            counts[idx % counts.size]++
            assigned++
            idx++
        }
        while (assigned > total) {
            var maxIdx = 0
            for (i in counts.indices) {
                if (counts[i] > counts[maxIdx]) maxIdx = i
            }
            if (counts[maxIdx] > 1) {
                counts[maxIdx]--
                assigned--
            } else {
                break
            }
        }
        return counts
    }

    private fun findSafeFloorX(
        floor: FloorDef,
        preferredX: Float,
        ladders: List<LadderDef>,
        elevators: List<ElevatorShaftDef>,
        occupiedXs: List<Float>,
    ): Float {
        val blocked = mutableListOf<Float>()
        for (l in ladders) {
            if (floor.floorIndex in l.bottomFloor..l.topFloor) blocked.add(l.x)
        }
        for (e in elevators) blocked.add(e.x)
        blocked.addAll(occupiedXs)

        val minX = floor.leftX + 42f
        val maxX = floor.rightX - 42f
        var bestX = preferredX.coerceIn(minX, maxX)
        var bestDist = -1f
        var x = minX
        while (x <= maxX) {
            val minGap = blocked.minOfOrNull { abs(x - it) } ?: 999f
            val prefPenalty = abs(x - preferredX) * 0.08f
            val score = minGap - prefPenalty
            if (minGap >= 38f && score > bestDist) {
                bestDist = score
                bestX = x
            }
            x += 14f
        }
        return bestX
    }

    private fun buildSteamPipes(
        tier: Int,
        tpl: TemplateSpec,
        floors: List<FloorDef>,
        ladders: List<LadderDef>,
        elevators: List<ElevatorShaftDef>,
    ): List<SteamPipeDef> {
        val desiredCount = ((tpl.houseIndex + 1) / 2 + (tier - 1) / 2).coerceIn(1, floors.size)
        val pipes = mutableListOf<SteamPipeDef>()
        val usedByFloor = mutableMapOf<Int, MutableList<Float>>()
        for (i in 0 until desiredCount) {
            val f = (i % (floors.size - 1)) + 1 // keep floor 0 spawn clean on start
            val floor = floors[f]
            val occ = usedByFloor.getOrPut(f) { mutableListOf() }
            val pref = if (i % 2 == 0) floor.leftX + (floor.rightX - floor.leftX) * 0.34f
            else floor.leftX + (floor.rightX - floor.leftX) * 0.66f
            val px = findSafeFloorX(floor, pref, ladders, elevators, occ)
            occ.add(px)
            pipes.add(
                SteamPipeDef(
                    id = i + 1,
                    floorIndex = f,
                    x = px,
                    side = if (i % 2 == 0) 1 else -1,
                    phaseOffset = i * 1.15f,
                )
            )
        }
        return pipes
    }

    private fun buildPaintVats(
        floors: List<FloorDef>,
        ladders: List<LadderDef>,
        elevators: List<ElevatorShaftDef>,
    ): List<PaintVatDef> {
        val vats = mutableListOf<PaintVatDef>()
        // Floor 0 vat + upper floor vat(s)
        val vatFloors = if (floors.size >= 4) listOf(0, 2, floors.lastIndex) else listOf(0, floors.lastIndex)
        for ((idx, f) in vatFloors.withIndex()) {
            val floor = floors[f]
            val pref = if (idx == 0) floor.leftX + 110f else (floor.leftX + floor.rightX) * 0.5f + if (idx % 2 == 0) -80f else 80f
            val vx = findSafeFloorX(floor, pref, ladders, elevators, emptyList())
            vats.add(PaintVatDef(id = idx + 1, floorIndex = f, x = vx))
        }
        return vats
    }

    private fun buildPaintMixers(
        floors: List<FloorDef>,
        ladders: List<LadderDef>,
        elevators: List<ElevatorShaftDef>,
        vats: List<PaintVatDef>,
    ): List<PaintMixerDef> {
        val f = if (floors.size >= 4) 1 else 0
        val floor = floors[f]
        val occ = vats.filter { it.floorIndex == f }.map { it.x }
        val mx = findSafeFloorX(floor, (floor.leftX + floor.rightX) * 0.5f + 75f, ladders, elevators, occ)
        val leverX = (mx - 28f).coerceAtLeast(floor.leftX + 28f)
        return listOf(PaintMixerDef(id = 1, floorIndex = f, x = mx, leverX = leverX))
    }

    private fun buildEnemies(
        tier: Int,
        houseIndex: Int,
        floors: List<FloorDef>,
        elevators: List<ElevatorShaftDef>,
    ): List<EnemySpawnDef> {
        val list = mutableListOf<EnemySpawnDef>()
        var nextId = 1
        val speedScale = when (tier) {
            4 -> 0.85f // Dimmer Switch slows enemies slightly for audio play
            3 -> 1.10f // Quick-Dry Rush has brisk Snatch Buckets
            5, 6 -> 1.12f
            else -> 1f
        }

        // Zippy Pints (airborne flyers)
        val pintCount = if (houseIndex >= 5) 2 else 1
        for (i in 0 until pintCount) {
            val f = (1 + i).coerceAtMost(floors.lastIndex)
            val fl = floors[f]
            list.add(
                EnemySpawnDef(
                    id = nextId++,
                    kind = EnemyKind.ZIPPY_PINT,
                    floorIndex = f,
                    x = if (i % 2 == 0) fl.rightX - 70f else fl.leftX + 70f,
                    speed = (128f + houseIndex * 4f) * speedScale,
                    initialDir = if (i % 2 == 0) -1 else 1,
                )
            )
        }

        // Snatch Buckets (ground/elevator patrollers)
        val bucketCount = when {
            tier >= 3 && houseIndex >= 4 -> 2
            houseIndex >= 2 || tier >= 2 -> 1
            else -> 1
        }
        for (i in 0 until bucketCount) {
            val f = if (i == 0) 1 else (floors.lastIndex - 1).coerceAtLeast(1)
            val fl = floors[f]
            list.add(
                EnemySpawnDef(
                    id = nextId++,
                    kind = EnemyKind.SNATCH_BUCKET,
                    floorIndex = f,
                    x = if (i % 2 == 0) fl.rightX - 90f else fl.leftX + 90f,
                    speed = (98f + tier * 5f) * speedScale,
                    initialDir = if (i % 2 == 0) -1 else 1,
                )
            )
        }

        // Betsy the Imp (smudges painted panels)
        val hasBetsy = when (tier) {
            1 -> houseIndex >= 4
            2 -> houseIndex >= 2
            else -> true
        }
        if (hasBetsy) {
            val f = floors.lastIndex
            val fl = floors[f]
            list.add(
                EnemySpawnDef(
                    id = nextId++,
                    kind = EnemyKind.BETSY_IMP,
                    floorIndex = f,
                    x = fl.rightX - 80f,
                    speed = (114f + tier * 4f) * speedScale,
                    initialDir = -1,
                )
            )
        }

        // Bucket Boss (relentless chaser, trappable in Paint Mixer)
        val hasBoss = when (tier) {
            1 -> houseIndex >= 6
            2, 3, 4 -> houseIndex >= 4
            else -> true
        }
        if (hasBoss) {
            val f = (floors.size / 2).coerceAtLeast(1)
            val fl = floors[f]
            val safeX = if (elevators.any { abs(it.x - (fl.rightX - 110f)) < 30f }) fl.rightX - 150f else fl.rightX - 110f
            list.add(
                EnemySpawnDef(
                    id = nextId++,
                    kind = EnemyKind.BUCKET_BOSS,
                    floorIndex = f,
                    x = safeX,
                    speed = (110f + tier * 5f) * speedScale,
                    initialDir = -1,
                )
            )
        }

        return list
    }
}
