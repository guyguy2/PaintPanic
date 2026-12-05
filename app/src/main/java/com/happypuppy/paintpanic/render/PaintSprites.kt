package com.happypuppy.paintpanic.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont

/**
 * Centralized texture & bitmap font loader with deterministic dispose().
 */
class PaintSprites {
    val font: BitmapFont = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
        region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        setUseIntegerPositions(false)
    }

    val happyPuppyLogo: Texture = loadTexture("images/happy_puppy_logo.png")

    val backdrops: Map<String, Texture> = listOf(
        "bg_street_morning",
        "bg_street_afternoon",
        "bg_street_sunset",
        "bg_street_midnight",
        "bg_street_autumn",
        "bg_street_storm",
    ).associateWith { loadTexture("sprites/$it.png") }

    // Pip (8)
    val pipIdle = loadTexture("sprites/pip_idle.png")
    val pipWalk1 = loadTexture("sprites/pip_walk_1.png")
    val pipWalk2 = loadTexture("sprites/pip_walk_2.png")
    val pipClimb1 = loadTexture("sprites/pip_climb_1.png")
    val pipClimb2 = loadTexture("sprites/pip_climb_2.png")
    val pipJump = loadTexture("sprites/pip_jump.png")
    val pipPaint = loadTexture("sprites/pip_paint.png")
    val pipStun = loadTexture("sprites/pip_stun.png")

    // Enemies (10)
    val zippyPint1 = loadTexture("sprites/zippy_pint_1.png")
    val zippyPint2 = loadTexture("sprites/zippy_pint_2.png")
    val snatchBucket1 = loadTexture("sprites/snatch_bucket_1.png")
    val snatchBucket2 = loadTexture("sprites/snatch_bucket_2.png")
    val betsyWalk1 = loadTexture("sprites/betsy_walk_1.png")
    val betsyWalk2 = loadTexture("sprites/betsy_walk_2.png")
    val betsyPacified = loadTexture("sprites/betsy_pacified.png")
    val bucketBoss1 = loadTexture("sprites/bucket_boss_1.png")
    val bucketBoss2 = loadTexture("sprites/bucket_boss_2.png")
    val bucketBossTrapped = loadTexture("sprites/bucket_boss_trapped.png")

    // Props & Pickups (9)
    val mixerIdle = loadTexture("sprites/prop_paint_mixer_idle.png")
    val mixerSpin1 = loadTexture("sprites/prop_paint_mixer_spin_1.png")
    val mixerSpin2 = loadTexture("sprites/prop_paint_mixer_spin_2.png")
    val pickupRoller = loadTexture("sprites/pickup_paint_roller.png")
    val pickupCane = loadTexture("sprites/pickup_peppermint_cane.png")
    val paintVat = loadTexture("sprites/prop_paint_vat.png")
    val steamPipeIdle = loadTexture("sprites/hazard_steam_pipe_idle.png")
    val steamPipeHiss = loadTexture("sprites/hazard_steam_pipe_hiss.png")
    val elevatorCab = loadTexture("sprites/prop_elevator_cab.png")

    // Architecture, Decals & FX (11)
    val ladderSeg = loadTexture("sprites/tile_ladder_seg.png")
    val windowFrame = loadTexture("sprites/prop_window_frame.png")
    val doorFrame = loadTexture("sprites/prop_door_frame.png")
    val handprint1 = loadTexture("sprites/decal_handprint_1.png")
    val handprint2 = loadTexture("sprites/decal_handprint_2.png")
    val splash1 = loadTexture("sprites/fx_paint_splash_1.png")
    val splash2 = loadTexture("sprites/fx_paint_splash_2.png")
    val steamPuff = loadTexture("sprites/fx_steam_puff.png")
    val sparkleStar = loadTexture("sprites/fx_sparkle_star.png")
    val hudBrushIcon = loadTexture("sprites/hud_brush_icon.png")
    val hudRollerBadge = loadTexture("sprites/hud_roller_badge.png")

    private fun loadTexture(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(TextureFilter.Linear, TextureFilter.Linear)
        }

    fun backdropFor(key: String): Texture =
        backdrops[key] ?: backdrops.values.first()

    fun dispose() {
        font.dispose()
        happyPuppyLogo.dispose()
        backdrops.values.forEach { it.dispose() }
        listOf(
            pipIdle, pipWalk1, pipWalk2, pipClimb1, pipClimb2, pipJump, pipPaint, pipStun,
            zippyPint1, zippyPint2, snatchBucket1, snatchBucket2,
            betsyWalk1, betsyWalk2, betsyPacified,
            bucketBoss1, bucketBoss2, bucketBossTrapped,
            mixerIdle, mixerSpin1, mixerSpin2,
            pickupRoller, pickupCane, paintVat, steamPipeIdle, steamPipeHiss, elevatorCab,
            ladderSeg, windowFrame, doorFrame, handprint1, handprint2,
            splash1, splash2, steamPuff, sparkleStar, hudBrushIcon, hudRollerBadge,
        ).forEach { it.dispose() }
    }
}
