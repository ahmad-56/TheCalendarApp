package com.peakcalendar.app

import android.graphics.Path
import kotlin.math.hypot
import kotlin.math.min

private fun contour(vararg xy: Float) = Path().apply {
    // Trim both segments equally and round through the original corner.
    for (i in xy.indices step 2) {
        val prev = (i + xy.size - 2) % xy.size
        val next = (i + 2) % xy.size
        val x = xy[i]
        val y = xy[i + 1]
        val incoming = hypot(xy[prev] - x, xy[prev + 1] - y)
        val outgoing = hypot(xy[next] - x, xy[next + 1] - y)
        val trim = min(2.6f, .27f * min(incoming, outgoing))
        val beforeX = x + (xy[prev] - x) * trim / incoming
        val beforeY = y + (xy[prev + 1] - y) * trim / incoming
        if (i == 0) moveTo(beforeX, beforeY) else lineTo(beforeX, beforeY)
        quadTo(x, y, x + (xy[next] - x) * trim / outgoing, y + (xy[next + 1] - y) * trim / outgoing)
    }
    close()
}

// Paths live in local coordinates around the motif's anchor and are reused by every frame.
internal object SeasonShapes {
    val pine = Path().apply {
        moveTo(-1.4f, -26.5f)
        quadTo(0f, -30f, 1.7f, -26f)
        quadTo(3.7f, -20.5f, 6.8f, -16.7f)
        quadTo(8.3f, -14.5f, 4.8f, -14.8f)
        quadTo(6.9f, -11f, 9.7f, -8.7f)
        quadTo(12f, -6.1f, 7.4f, -6.4f)
        quadTo(9.1f, -4f, 12f, -2f)
        quadTo(15f, 1.5f, 0f, 1.2f)
        quadTo(-14.8f, 1.4f, -12f, -2f)
        quadTo(-9f, -4.4f, -7.3f, -6.4f)
        quadTo(-12f, -6f, -9.5f, -8.9f)
        quadTo(-6.4f, -11.5f, -4.8f, -14.8f)
        quadTo(-8f, -14.5f, -6.7f, -16.7f)
        quadTo(-3.4f, -21f, -1.4f, -26.5f)
        close()
    }
    val cabin = contour(-16f,0f,-16f,-17f,0f,-31f,16f,-17f,16f,0f)
    val roof = contour(-21f,-16f,0f,-35f,21f,-17f,17f,-14f,0f,-28f,-17f,-13f)
    val tent = contour(-23f,0f,-2f,-25f,10f,-25f,29f,0f)
    val tentDoor = contour(-12f,0f,-1f,-17f,6f,0f)
    val petal = Path().apply {
        moveTo(-6f,3f); cubicTo(-9f,-3f,-3f,-8f,0f,-4f); cubicTo(6f,-11f,11f,-2f,4f,2f)
        quadTo(1f,5f,-6f,3f); close()
    }
    val kite = contour(0f,-12f,11f,-1f,0f,15f,-9f,0f)
    val kiteFacet = contour(0f,-12f,11f,-1f,0f,15f)
    val balloon = Path().apply {
        moveTo(-4f,12f); cubicTo(-5f,8f,-13f,3f,-13f,-6f); cubicTo(-13f,-22f,13f,-22f,13f,-6f)
        cubicTo(13f,3f,5f,8f,4f,12f); close()
    }
    val stripe = Path().apply {
        moveTo(-2f,12f); cubicTo(-8f,-1f,-6f,-13f,0f,-18f); cubicTo(6f,-14f,8f,-2f,2f,12f); close()
    }
    val sail = contour(-14f,-2f,1f,-21f,1f,-2f)
    val jib = contour(4f,-17f,14f,-2f,4f,-2f)
    val hull = contour(-18f,0f,18f,0f,11f,6f,-12f,6f)
    val grain = Path().apply {
        moveTo(-7f,1f); quadTo(-2f,-6f,6f,-3f); quadTo(3f,3f,-7f,1f); close()
    }
    val fog = Path().apply {
        moveTo(-28f,2f); quadTo(-18f,-3f,-7f,-2f); cubicTo(1f,-10f,12f,-7f,15f,-3f)
        quadTo(27f,-4f,33f,1f); quadTo(9f,4f,-28f,2f); close()
    }
    val star = contour(0f,-6f,1.5f,-1.5f,6f,0f,1.5f,1.5f,0f,6f,-1.5f,1.5f,-6f,0f,-1.5f,-1.5f)
    val farHills = Path().apply {
        moveTo(-4f, 133f)
        quadTo(24f, 123f, 47f, 124f)
        quadTo(70f, 125f, 94f, 121f)
        quadTo(118f, 112f, 140f, 115f)
        quadTo(162f, 118f, 183f, 116f)
        cubicTo(198f, 115f, 213f, 111f, 225f, 105f)
        cubicTo(240f, 98f, 248f, 83f, 257f, 81f)
        quadTo(269f, 79f, 284f, 87f)
        quadTo(296f, 92f, 312f, 82f)
        cubicTo(324f, 74f, 334f, 62f, 343f, 65f)
        cubicTo(357f, 72f, 365f, 61f, 384f, 51f)
        lineTo(384f, 155f)
        lineTo(-4f, 155f)
        close()
    }
    val middleHills = Path().apply {
        moveTo(-4f, 140f)
        quadTo(24f, 133f, 54f, 133f)
        quadTo(84f, 133f, 109f, 127f)
        quadTo(139f, 118f, 161f, 121f)
        quadTo(183f, 124f, 202f, 119f)
        quadTo(228f, 113f, 252f, 102f)
        quadTo(276f, 91f, 296f, 92f)
        quadTo(314f, 94f, 336f, 83f)
        quadTo(358f, 72f, 384f, 70f)
        lineTo(384f, 155f)
        lineTo(-4f, 155f)
        close()
    }
    val bank = Path().apply {
        moveTo(-4f, 133f)
        quadTo(21f, 126f, 47f, 128f)
        quadTo(73f, 130f, 90f, 136f)
        quadTo(111f, 140f, 136f, 135f)
        quadTo(161f, 130f, 185f, 127f)
        quadTo(221f, 122f, 245f, 125f)
        quadTo(269f, 128f, 287f, 120f)
        quadTo(307f, 111f, 337f, 107f)
        quadTo(367f, 103f, 384f, 93f)
        lineTo(384f, 155f)
        lineTo(-4f, 155f)
        close()
    }
    val meadow = Path().apply {
        moveTo(-4f, 146f)
        quadTo(45f, 142f, 73f, 146f)
        quadTo(101f, 150f, 137f, 144f)
        quadTo(182f, 135f, 214f, 138f)
        quadTo(246f, 141f, 270f, 137f)
        quadTo(298f, 133f, 330f, 124f)
        quadTo(362f, 115f, 384f, 114f)
        lineTo(384f, 156f)
        lineTo(-4f, 156f)
        close()
    }
    val mapleCanopy = Path().apply {
        moveTo(-4f, -33f)
        cubicTo(-8f, -35f, -13f, -33f, -14f, -28f)
        cubicTo(-19f, -29f, -23f, -25f, -22f, -20f)
        cubicTo(-26f, -17f, -25f, -11f, -22f, -9f)
        cubicTo(-23f, -4f, -18f, -1f, -13f, -2f)
        cubicTo(-10f, 2f, -4f, 1f, -1f, -1f)
        cubicTo(3f, 2f, 8f, 1f, 10f, -3f)
        cubicTo(16f, -1f, 21f, -4f, 21f, -9f)
        cubicTo(26f, -12f, 25f, -18f, 21f, -20f)
        cubicTo(22f, -25f, 19f, -30f, 13f, -30f)
        cubicTo(10f, -35f, 4f, -36f, 0f, -33f)
        close()
    }
    val mapleLeaf = contour(.2f,8.8f, -6.1f,9f, -5.2f,6.6f, -11f,3.5f, -8.8f,2.7f,
        -12.2f,-1.5f, -7.1f,-.9f, -7.8f,-5.6f, -4.1f,-3.2f, -.3f,-11f, 2.5f,-5.4f,
        4.5f,-7.2f, 5.3f,-1.6f, 9.8f,-4f, 8.8f,0f, 12.3f,-.3f, 8.6f,3.8f, 10.1f,4.9f, 1.6f,8.6f)
    val mountains = Path().apply {
        moveTo(-3f, 133f)
        cubicTo(23f, 131f, 30f, 116f, 53f, 119f)
        cubicTo(75f, 124f, 89f, 105f, 103f, 108f)
        cubicTo(129f, 117f, 132f, 100f, 149f, 104f)
        cubicTo(170f, 111f, 181f, 100f, 198f, 103f)
        cubicTo(216f, 108f, 225f, 101f, 238f, 96f)
        cubicTo(250f, 91f, 255f, 78f, 261f, 77f)
        cubicTo(266f, 76f, 269f, 86f, 275f, 82f)
        cubicTo(285f, 76f, 296f, 54f, 304f, 51f)
        cubicTo(312f, 49f, 333f, 78f, 346f, 80f)
        cubicTo(360f, 83f, 371f, 69f, 387f, 65f)
        lineTo(387f, 158f); lineTo(-3f, 158f); close()
    }
    val cap = Path().apply {
        moveTo(287f, 69f)
        cubicTo(294f, 60f, 300f, 52f, 304f, 51f)
        cubicTo(309f, 50f, 316f, 59f, 322f, 65f)
        cubicTo(317f, 65f, 313f, 60f, 310f, 62f)
        quadTo(306f, 67f, 303f, 61f)
        quadTo(301f, 58f, 297f, 64f)
        quadTo(295f, 67f, 293f, 65f)
        quadTo(291f, 65f, 287f, 69f); close()
    }
    val headlands = Path().apply {
        moveTo(-3f, 128f)
        cubicTo(37f, 125f, 39f, 113f, 66f, 118f)
        cubicTo(94f, 124f, 116f, 105f, 136f, 109f)
        cubicTo(158f, 116f, 180f, 101f, 198f, 104f)
        cubicTo(223f, 110f, 229f, 94f, 253f, 91f)
        cubicTo(267f, 88f, 275f, 100f, 288f, 88f)
        cubicTo(312f, 69f, 316f, 64f, 334f, 70f)
        cubicTo(351f, 76f, 369f, 68f, 387f, 64f)
        lineTo(387f, 158f); lineTo(-3f, 158f); close()
    }
}
