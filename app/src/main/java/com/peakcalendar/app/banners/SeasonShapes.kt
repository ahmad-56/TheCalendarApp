package com.peakcalendar.app

import java.time.Month

/** Backdrops fill the banner. Other pieces use the upper left of a 384 × 120 illustration. */
internal object SeasonShapes {
    enum class Motion { STILL, GLIDE, FLOAT, FALL, DRIFT, KITE, FLAME, SAIL, TURN, RIDE, PULSE }

    data class Piece(
        val drawable: Int, val x: Int, val y: Int, val scale: Float = 1f,
        val tilt: Int = 0, val motion: Motion = Motion.STILL, val backdrop: Boolean = false
    )

    data class Scene(val sky: Int, val duration: Long, val pieces: List<Piece>)

    private fun background(drawable: Int) = Piece(drawable, 0, 0, backdrop = true)

    fun scene(month: Month) = when (month) {
        Month.JANUARY -> Scene(0xFFA6DEF4.toInt(), 5400L, listOf(
            Piece(R.drawable.banner_sun, 214, 12, .88f),
            Piece(R.drawable.banner_cloud, 232, 30, .68f, motion = Motion.GLIDE),
            background(R.drawable.banner_peaks),
            Piece(R.drawable.banner_snowfir, 253, 50, .85f),
            Piece(R.drawable.banner_snowfir, 330, 58, .7f),
            Piece(R.drawable.banner_snowfir, 342, 40),
            Piece(R.drawable.banner_snowfir, 360, 27, 1.2f),
            background(R.drawable.banner_snow),
            Piece(R.drawable.banner_snowman, 267, 10, 1.05f),
            Piece(R.drawable.banner_tracks, 43, 93),
            Piece(R.drawable.banner_fox_sit, 78, 66),
            Piece(R.drawable.banner_flake, 206, 14, .63f, motion = Motion.FALL),
            Piece(R.drawable.banner_flake, 329, 23, .54f, motion = Motion.FALL),
            Piece(R.drawable.banner_flake, 65, 70, .44f, motion = Motion.FALL),
            Piece(R.drawable.banner_flake, 258, 5, .47f, motion = Motion.FALL),
            Piece(R.drawable.banner_glint, 125, 17, .84f)
        ))
        Month.FEBRUARY -> Scene(0xFFFFC8B9.toInt(), 5900L, listOf(
            Piece(R.drawable.banner_sun, 211, 18, 1.26f),
            background(R.drawable.banner_peaks),
            Piece(R.drawable.banner_snowfir, 331, 38),
            Piece(R.drawable.banner_snowfir, 354, 13, 1.36f),
            Piece(R.drawable.banner_snowfir, 234, 56, .76f),
            background(R.drawable.banner_snow),
            Piece(R.drawable.banner_chalet, 249, 32, 1.03f),
            Piece(R.drawable.banner_smoke, 294, 14, .75f, motion = Motion.FLOAT),
            Piece(R.drawable.banner_heart, 281, 4, .58f, tilt = -10, motion = Motion.FLOAT),
            Piece(R.drawable.banner_fox_nap, 69, 74, 1.03f),
            Piece(R.drawable.banner_heart, 120, 71, .78f, tilt = 8, motion = Motion.FLOAT),
            Piece(R.drawable.banner_glint, 185, 8, .77f),
            Piece(R.drawable.banner_glint, 346, 13, .72f)
        ))
        Month.MARCH -> Scene(0xFF9EE7E1.toInt(), 5100L, listOf(
            Piece(R.drawable.banner_sun, 229, 16, .96f),
            Piece(R.drawable.banner_cloud, 326, 23, .94f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_wind, 161, 67, .75f),
            background(R.drawable.banner_hills),
            Piece(R.drawable.banner_fir, 349, 36, 1.13f),
            Piece(R.drawable.banner_fir, 334, 59, .72f),
            background(R.drawable.banner_grass),
            Piece(R.drawable.banner_flowers, 19, 81, .75f),
            Piece(R.drawable.banner_flowers, 155, 91, .6f),
            Piece(R.drawable.banner_fox_run, 72, 74),
            Piece(R.drawable.banner_kite, 276, 7, .96f, motion = Motion.KITE),
            Piece(R.drawable.banner_glint, 199, 28, .72f),
            Piece(R.drawable.banner_glint, 356, 7, .7f)
        ))
        Month.APRIL -> Scene(0xFFB3D3F4.toInt(), 4000L, listOf(
            Piece(R.drawable.banner_rainbow, 189, 9, .89f),
            Piece(R.drawable.banner_cloud, 180, 39, .92f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_cloud, 317, 28, 1.34f, motion = Motion.GLIDE),
            background(R.drawable.banner_hills),
            background(R.drawable.banner_rainfield),
            Piece(R.drawable.banner_umbrella, 243, 26, 1.02f, tilt = -11),
            Piece(R.drawable.banner_fox_sit, 293, 68, .98f),
            Piece(R.drawable.banner_flowers, 10, 76, .76f),
            Piece(R.drawable.banner_flowers, 345, 86, .8f),
            Piece(R.drawable.banner_drop, 110, 69, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 167, 12, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 221, 60, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 341, 55, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 361, 6, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 240, 20, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 148, 79, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 197, 67, .8f, tilt = 10, motion = Motion.FALL),
            Piece(R.drawable.banner_drop, 27, 68, .8f, tilt = 10, motion = Motion.FALL)
        ))
        Month.MAY -> Scene(0xFFFFD9D9.toInt(), 6500L, listOf(
            Piece(R.drawable.banner_sun, 215, 17, 1.1f),
            Piece(R.drawable.banner_cloud, 192, 41, .69f, motion = Motion.GLIDE),
            background(R.drawable.banner_hills),
            Piece(R.drawable.banner_blossom, 325, 40, .68f),
            background(R.drawable.banner_grass),
            Piece(R.drawable.banner_flowers, 19, 81, .75f),
            Piece(R.drawable.banner_flowers, 155, 91, .6f),
            Piece(R.drawable.banner_blossom, 252, 8, 1.06f),
            Piece(R.drawable.banner_flowers, 281, 88, .8f),
            Piece(R.drawable.banner_flowers, 343, 83, .78f),
            Piece(R.drawable.banner_fox_sit, 71, 65),
            Piece(R.drawable.banner_butterfly, 119, 61, .69f, tilt = -16, motion = Motion.FLOAT),
            Piece(R.drawable.banner_petal, 214, 62, .9f, tilt = -15, motion = Motion.DRIFT),
            Piece(R.drawable.banner_petal, 250, 8, .9f, tilt = -15, motion = Motion.DRIFT),
            Piece(R.drawable.banner_petal, 357, 21, .9f, tilt = -15, motion = Motion.DRIFT),
            Piece(R.drawable.banner_petal, 332, 69, .9f, tilt = -15, motion = Motion.DRIFT),
            Piece(R.drawable.banner_petal, 55, 75, .9f, tilt = -15, motion = Motion.DRIFT)
        ))
        Month.JUNE -> Scene(0xFFA6E3FC.toInt(), 6800L, listOf(
            Piece(R.drawable.banner_sun, 207, 25, .87f),
            Piece(R.drawable.banner_cloud, 178, 42, .92f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_cloud, 307, 30, 1.32f, motion = Motion.GLIDE),
            background(R.drawable.banner_peaks),
            Piece(R.drawable.banner_fir, 343, 42, 1.04f),
            Piece(R.drawable.banner_fir, 361, 31, 1.2f),
            background(R.drawable.banner_grass),
            Piece(R.drawable.banner_flowers, 35, 80, .77f),
            Piece(R.drawable.banner_fox_sit, 95, 69, .97f),
            Piece(R.drawable.banner_balloon, 236, 25, .47f, motion = Motion.FLOAT),
            Piece(R.drawable.banner_balloon, 274, 9, .86f, motion = Motion.FLOAT),
            Piece(R.drawable.banner_bird, 194, 20, .63f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_bird, 210, 13, .48f, motion = Motion.GLIDE)
        ))
        Month.JULY -> Scene(0xFFFFC589.toInt(), 3600L, listOf(
            Piece(R.drawable.banner_sun, 214, 13, 1.5f),
            background(R.drawable.banner_valley),
            Piece(R.drawable.banner_fir, 235, 44, .96f),
            Piece(R.drawable.banner_fir, 321, 39, 1.03f),
            Piece(R.drawable.banner_fir, 343, 14, 1.5f),
            background(R.drawable.banner_grass),
            Piece(R.drawable.banner_tent, 250, 36),
            Piece(R.drawable.banner_fire, 204, 69, motion = Motion.FLAME),
            Piece(R.drawable.banner_fox_nap, 97, 73, 1.15f),
            Piece(R.drawable.banner_bird, 194, 20, .63f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_bird, 210, 13, .48f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_glint, 192, 66, .62f, motion = Motion.FLOAT),
            Piece(R.drawable.banner_glint, 240, 54, .62f, motion = Motion.FLOAT)
        ))
        Month.AUGUST -> Scene(0xFF9FDFF2.toInt(), 6400L, listOf(
            Piece(R.drawable.banner_sun, 233, 13, 1.18f),
            Piece(R.drawable.banner_cloud, 182, 31, .94f, motion = Motion.GLIDE),
            Piece(R.drawable.banner_cloud, 334, 31, motion = Motion.GLIDE),
            background(R.drawable.banner_coast),
            Piece(R.drawable.banner_beacon, 289, 3, 1.01f),
            Piece(R.drawable.banner_sail, 204, 43, .99f, motion = Motion.SAIL),
            Piece(R.drawable.banner_sail, 136, 65, .51f, motion = Motion.SAIL),
            Piece(R.drawable.banner_fox_run, 47, 74, 1.06f),
            Piece(R.drawable.banner_bird, 265, 37, .77f, tilt = -9, motion = Motion.GLIDE),
            Piece(R.drawable.banner_bird, 280, 21, .62f, motion = Motion.GLIDE)
        ))
        Month.SEPTEMBER -> Scene(0xFFFFE3A8.toInt(), 18000L, listOf(
            Piece(R.drawable.banner_sun, 226, 10, .9f),
            Piece(R.drawable.banner_cloud, 331, 14, 1.03f, motion = Motion.GLIDE),
            background(R.drawable.banner_hills),
            Piece(R.drawable.banner_mill, 268, 23),
            background(R.drawable.banner_wheatfield),
            Piece(R.drawable.banner_blades, 256, 2, motion = Motion.TURN),
            Piece(R.drawable.banner_wheat, 327, 66, 1.15f, tilt = -7),
            Piece(R.drawable.banner_wheat, 351, 60, 1.37f, tilt = 7),
            Piece(R.drawable.banner_wheat, 16, 68, .92f, tilt = -10),
            Piece(R.drawable.banner_wheat, 35, 65, 1.06f, tilt = 6),
            Piece(R.drawable.banner_fox_sit, 90, 64, 1.07f),
            Piece(R.drawable.banner_bird, 175, 14, .55f, tilt = -2, motion = Motion.GLIDE)
        ))
        Month.OCTOBER -> Scene(0xFFFFCA94.toInt(), 5400L, listOf(
            Piece(R.drawable.banner_sun, 224, 10, 1.16f),
            background(R.drawable.banner_valley),
            Piece(R.drawable.banner_maple, 326, 18, 1.02f),
            Piece(R.drawable.banner_maple, 240, 4, 1.19f),
            background(R.drawable.banner_wheatfield),
            Piece(R.drawable.banner_pumpkin, 256, 70, .89f),
            Piece(R.drawable.banner_pumpkin, 282, 52, 1.37f),
            Piece(R.drawable.banner_pumpkin, 332, 76, .75f),
            Piece(R.drawable.banner_fox_run, 67, 70, 1.1f),
            Piece(R.drawable.banner_leaf, 207, 25, .68f, tilt = 21, motion = Motion.DRIFT),
            Piece(R.drawable.banner_leaf, 147, 77, .65f, tilt = 50, motion = Motion.DRIFT),
            Piece(R.drawable.banner_leaf, 308, 18, .54f, tilt = -18, motion = Motion.DRIFT),
            Piece(R.drawable.banner_leaf, 38, 71, .81f, tilt = 32, motion = Motion.DRIFT)
        ))
        Month.NOVEMBER -> Scene(0xFFD1C7EB.toInt(), 6200L, listOf(
            Piece(R.drawable.banner_sun, 225, 17, .96f),
            background(R.drawable.banner_valley),
            Piece(R.drawable.banner_fir, 220, 44, .71f),
            Piece(R.drawable.banner_fir, 344, 17, 1.26f),
            Piece(R.drawable.banner_bridge, 200, 76, 1.06f),
            Piece(R.drawable.banner_engine, 237, 22, .97f),
            Piece(R.drawable.banner_smoke, 294, 6, .84f, motion = Motion.FLOAT),
            Piece(R.drawable.banner_smoke, 272, 0, .55f, motion = Motion.FLOAT),
            background(R.drawable.banner_wheatfield),
            Piece(R.drawable.banner_fox_sit, 61, 66, 1.03f),
            Piece(R.drawable.banner_leaf, 202, 8, .58f, tilt = 25, motion = Motion.DRIFT),
            Piece(R.drawable.banner_leaf, 147, 77, .65f, tilt = 50, motion = Motion.DRIFT),
            Piece(R.drawable.banner_leaf, 355, 17, .68f, tilt = 10, motion = Motion.DRIFT)
        ))
        Month.DECEMBER -> Scene(0xFF92B4FB.toInt(), 12600L, listOf(
            Piece(R.drawable.banner_sun, 229, 6, .92f),
            background(R.drawable.banner_peaks),
            Piece(R.drawable.banner_snowfir, 330, 58, .7f),
            Piece(R.drawable.banner_snowfir, 342, 40),
            Piece(R.drawable.banner_snowfir, 360, 27, 1.2f),
            background(R.drawable.banner_snow),
            Piece(R.drawable.banner_tracks, 52, 95),
            Piece(R.drawable.banner_fox_run, 77, 76),
            Piece(R.drawable.banner_gondola, 267, 14, motion = Motion.RIDE),
            Piece(R.drawable.banner_glint, 153, 9, .96f, motion = Motion.PULSE),
            Piece(R.drawable.banner_glint, 346, 12, .72f, motion = Motion.PULSE)
        ))
    }
}
