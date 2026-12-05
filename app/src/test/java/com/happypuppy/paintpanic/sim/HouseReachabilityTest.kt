package com.happypuppy.paintpanic.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HouseReachabilityTest {

    private data class Segment(
        val floorIndex: Int,
        val leftX: Float,
        val rightX: Float,
    ) {
        fun contains(x: Float): Boolean = x in leftX..rightX
    }

    private fun buildWalkableSegments(house: HouseSpec): List<Segment> {
        val result = mutableListOf<Segment>()
        for (floor in house.floors) {
            if (floor.floorIndex == 0 || house.elevators.isEmpty()) {
                result.add(Segment(floor.floorIndex, floor.leftX, floor.rightX))
            } else {
                val shafts = house.elevators.sortedBy { it.x }
                var cur = floor.leftX
                for (s in shafts) {
                    val gapL = (s.x - s.width * 0.42f).coerceIn(floor.leftX, floor.rightX)
                    val gapR = (s.x + s.width * 0.42f).coerceIn(floor.leftX, floor.rightX)
                    if (gapL > cur) result.add(Segment(floor.floorIndex, cur, gapL))
                    cur = maxOf(cur, gapR)
                }
                if (floor.rightX > cur) result.add(Segment(floor.floorIndex, cur, floor.rightX))
            }
        }
        return result
    }

    private fun reachableSegmentIndices(house: HouseSpec, segments: List<Segment>): Set<Int> {
        val adj = Array(segments.size) { mutableSetOf<Int>() }

        // Ladders connect segments across floors
        for (ladder in house.ladders) {
            val touched = segments.indices.filter { idx ->
                val seg = segments[idx]
                seg.floorIndex in ladder.bottomFloor..ladder.topFloor && seg.contains(ladder.x)
            }
            for (a in touched) {
                for (b in touched) {
                    if (a != b) {
                        adj[a].add(b)
                        adj[b].add(a)
                    }
                }
            }
        }

        // Elevators bridge across shafts on the same floor AND travel between floors
        for (shaft in house.elevators) {
            val touched = segments.indices.filter { idx ->
                val seg = segments[idx]
                if (seg.floorIndex !in shaft.minFloor..shaft.maxFloor) return@filter false
                // Cab aligns with adjacent floor segments at shaft edges
                abs(seg.rightX - (shaft.x - shaft.width * 0.42f)) <= 6f ||
                    abs(seg.leftX - (shaft.x + shaft.width * 0.42f)) <= 6f ||
                    seg.contains(shaft.x)
            }
            for (a in touched) {
                for (b in touched) {
                    if (a != b) {
                        adj[a].add(b)
                        adj[b].add(a)
                    }
                }
            }
        }

        // Jump over 48u shaft on same floor (player jump horizontal distance ~130u)
        for (shaft in house.elevators) {
            for (f in 1 until house.floors.size) {
                val leftSeg = segments.indexOfFirst {
                    it.floorIndex == f && abs(it.rightX - (shaft.x - shaft.width * 0.42f)) <= 4f
                }
                val rightSeg = segments.indexOfFirst {
                    it.floorIndex == f && abs(it.leftX - (shaft.x + shaft.width * 0.42f)) <= 4f
                }
                if (leftSeg >= 0 && rightSeg >= 0) {
                    adj[leftSeg].add(rightSeg)
                    adj[rightSeg].add(leftSeg)
                }
            }
        }

        val startSeg = segments.indexOfFirst { it.floorIndex == house.spawnFloor && it.contains(house.spawnX) }
        assertTrue("Spawn not inside any walkable segment for T${house.tier}-H${house.houseIndex}", startSeg >= 0)

        val visited = mutableSetOf(startSeg)
        val queue = ArrayDeque<Int>()
        queue.add(startSeg)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (nxt in adj[cur]) {
                if (visited.add(nxt)) queue.add(nxt)
            }
        }
        return visited
    }

    @Test
    fun catalogHasExact48HousesAcross6Tiers() {
        assertEquals(6, HouseCatalog.TIERS.size)
        assertEquals(48, HouseCatalog.ALL_HOUSES.size)
        val keys = HouseCatalog.ALL_HOUSES.map { it.tier to it.houseIndex }.toSet()
        assertEquals(48, keys.size)
    }

    @Test
    fun all48HousesAre100PercentConnectedAndAllPanelsReachable() {
        for (house in HouseCatalog.ALL_HOUSES) {
            val segments = buildWalkableSegments(house)
            val reached = reachableSegmentIndices(house, segments)
            assertEquals(
                "Unreachable floor segments in T${house.tier}-H${house.houseIndex} (${house.templateName})",
                segments.size,
                reached.size,
            )

            for (panel in house.panels) {
                val center = panel.x + panel.width * 0.5f
                val ok = reached.any { idx ->
                    val seg = segments[idx]
                    seg.floorIndex == panel.floorIndex && center in (seg.leftX - 18f)..(seg.rightX + 18f)
                }
                assertTrue("Panel ${panel.id} unreachable in T${house.tier}-H${house.houseIndex}", ok)
            }

            for (vat in house.paintVats) {
                val ok = reached.any { idx ->
                    val seg = segments[idx]
                    seg.floorIndex == vat.floorIndex && seg.contains(vat.x)
                }
                assertTrue("PaintVat ${vat.id} unreachable in T${house.tier}-H${house.houseIndex}", ok)
            }

            for (mixer in house.paintMixers) {
                val ok = reached.any { idx ->
                    val seg = segments[idx]
                    seg.floorIndex == mixer.floorIndex && seg.contains(mixer.x) && seg.contains(mixer.leverX)
                }
                assertTrue("PaintMixer ${mixer.id} unreachable in T${house.tier}-H${house.houseIndex}", ok)
            }
        }
    }

    @Test
    fun all48HousesStayWithinStageBounds() {
        for (house in HouseCatalog.ALL_HOUSES) {
            for (fl in house.floors) {
                assertTrue(fl.leftX >= PaintWorld.STAGE_X)
                assertTrue(fl.rightX <= PaintWorld.STAGE_RIGHT)
                assertTrue(fl.y >= PaintWorld.STAGE_Y)
                assertTrue(fl.y + house.panelHeight <= PaintWorld.STAGE_TOP)
            }
            for (ladder in house.ladders) {
                val bFloor = house.floors[ladder.bottomFloor]
                val tFloor = house.floors[ladder.topFloor]
                assertTrue(ladder.bottomFloor < ladder.topFloor)
                assertTrue(ladder.x >= bFloor.leftX + 16f && ladder.x <= bFloor.rightX - 16f)
                assertTrue(ladder.x >= tFloor.leftX + 16f && ladder.x <= tFloor.rightX - 16f)
                for (shaft in house.elevators) {
                    assertTrue(
                        "Ladder overlaps shaft in T${house.tier}-H${house.houseIndex}",
                        abs(ladder.x - shaft.x) >= 40f,
                    )
                }
            }
        }
    }

    @Test
    fun templatePanelCountsScaleFrom36To84() {
        val expectedCounts = listOf(36, 42, 48, 54, 60, 68, 76, 84)
        for (tier in 1..6) {
            for (h in 1..8) {
                val house = HouseCatalog.getHouse(tier, h)
                assertEquals(expectedCounts[h - 1], house.panels.size)
            }
        }
    }

    @Test
    fun hiddenMottosAssembleVerbatimAcrossAllSixTiers() {
        val expected = listOf(
            "Measure Twice Paint Once Never Drop Your Brush",
            "Steady Feet Skip Every Open Elevator Shaft Safely",
            "A Fresh Dip Keeps Every Corner Bright Today",
            "Listen Close Follow Chimes Through Every Dark Room",
            "Sweet Peppermint Buys Time While Painting Clear Coats",
            "True Craft Shines Brightest When Every Wall Gleams",
        )
        for (t in 1..6) {
            val assembled = (1..8).joinToString(" ") { HouseCatalog.getHouse(t, it).mottoWord }
            assertEquals(expected[t - 1], assembled)
        }
    }

    @Test
    fun dryBrushTiersIncludePaintVatsAndBossHousesIncludeMixers() {
        for (house in HouseCatalog.ALL_HOUSES) {
            if (house.twist.usesDryBrush) {
                assertTrue("Dry brush house T${house.tier}-H${house.houseIndex} missing paint vats", house.paintVats.isNotEmpty())
            } else {
                assertTrue(house.paintVats.isEmpty())
            }
            val hasBoss = house.enemies.any { it.kind == EnemyKind.BUCKET_BOSS }
            if (hasBoss) {
                assertTrue("Boss house T${house.tier}-H${house.houseIndex} missing PaintMixer", house.paintMixers.isNotEmpty())
            }
        }
    }

    @Test
    fun tierEnemyProgressionMatchesDesignPlan() {
        // Tier 1: Betsy appears H4+, Boss appears H6+
        assertFalse(HouseCatalog.getHouse(1, 3).enemies.any { it.kind == EnemyKind.BETSY_IMP })
        assertTrue(HouseCatalog.getHouse(1, 4).enemies.any { it.kind == EnemyKind.BETSY_IMP })
        assertFalse(HouseCatalog.getHouse(1, 5).enemies.any { it.kind == EnemyKind.BUCKET_BOSS })
        assertTrue(HouseCatalog.getHouse(1, 6).enemies.any { it.kind == EnemyKind.BUCKET_BOSS })

        // Tier 5 & 6: Betsy & Bucket Boss from House 1
        assertTrue(HouseCatalog.getHouse(5, 1).enemies.any { it.kind == EnemyKind.BETSY_IMP })
        assertTrue(HouseCatalog.getHouse(5, 1).enemies.any { it.kind == EnemyKind.BUCKET_BOSS })
        assertTrue(HouseCatalog.getHouse(6, 1).enemies.any { it.kind == EnemyKind.BETSY_IMP })
        assertTrue(HouseCatalog.getHouse(6, 1).enemies.any { it.kind == EnemyKind.BUCKET_BOSS })
    }

    @Test
    fun allPanelColorsAvoidPinkAndMagenta() {
        for (house in HouseCatalog.ALL_HOUSES) {
            for (panel in house.panels) {
                val r = (panel.coatColorHex ushr 16) and 0xFF
                val g = (panel.coatColorHex ushr 8) and 0xFF
                val b = panel.coatColorHex and 0xFF
                val isMagentaLike = r > 150 && b > 150 && g < minOf(r, b) * 0.65
                assertFalse("Panel color looked magenta: ${panel.coatColorHex.toString(16)}", isMagentaLike)
            }
        }
    }

    @Test
    fun allSixBackdropsAreAssignedAcrossTiers() {
        val backdrops = (1..6).map { HouseCatalog.getHouse(it, 1).backdropKey }.toSet()
        assertEquals(6, backdrops.size)
        assertTrue("bg_street_morning" in backdrops)
        assertTrue("bg_street_midnight" in backdrops)
        assertTrue("bg_street_storm" in backdrops)
    }

    @Test
    fun twistFlagsMatchTierDefinitions() {
        assertFalse(HouseCatalog.getHouse(1, 1).twist.usesClearVarnish)
        assertTrue(HouseCatalog.getHouse(2, 1).twist.usesClearVarnish)
        assertTrue(HouseCatalog.getHouse(3, 1).twist.usesDryBrush)
        assertTrue(HouseCatalog.getHouse(4, 1).twist.isDarkHouse)
        assertTrue(HouseCatalog.getHouse(5, 1).twist.usesClearVarnish)
        assertTrue(HouseCatalog.getHouse(5, 1).twist.usesDryBrush)
        assertTrue(HouseCatalog.getHouse(6, 1).twist.isDarkHouse)
        assertTrue(HouseCatalog.getHouse(6, 1).twist.usesDryBrush)
    }
}
