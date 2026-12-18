package com.peakcalendar.app

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos

/** Scout's welcome pose, drawn in the 1254-unit coordinates of the approved artwork. */
internal class ScoutWave {
    private val ink = 0xff2b2436.toInt()
    private val orange = 0xffff7c32.toInt()
    private val cream = 0xfffffcf4.toInt()
    private val lavender = 0xffcbbbff.toInt()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    // Alternating milliseconds and local angles or distances, eased between poses.
    private val paw = floatArrayOf(100f, 0f, 310f, 7f, 580f, -12f, 910f, 22f, 1230f, -11f,
        1560f, 16f, 1910f, -3f, 2250f, 2f, 2650f, 0f)
    private val nod = floatArrayOf(0f, 0f, 240f, -1.8f, 870f, 5.3f, 1430f, 2.4f,
        1900f, 3.7f, 2340f, -1.7f, 2920f, 0f)
    private val twitch = floatArrayOf(340f, 0f, 460f, -3f, 630f, .8f, 770f, 0f, 2130f, 0f,
        2260f, -3.2f, 2530f, 0f)
    private val flutter = floatArrayOf(0f, 0f, 660f, 4f, 1120f, -2f, 1670f, 2f, 2390f, -1f, 3000f, 0f)
    private val blink = floatArrayOf(2107f, 28f, 2186f, 6f, 2244f, 6f, 2360f, 28f)
    private val swish = floatArrayOf(0f, 0f, 320f, 4f, 1040f, -29f, 1840f, 8f, 2410f, -12f, 2910f, 0f)

    private fun FloatArray.at(ms: Float): Float {
        if (ms <= first()) return this[1]
        for (i in 2 until size step 2) {
            if (ms > this[i]) continue
            val t = (ms - this[i - 2]) / (this[i] - this[i - 2])
            return this[i - 1] + (this[i + 1] - this[i - 1]) * (.5f - .5f * cos(t * Math.PI).toFloat())
        }
        return last()
    }

    private fun Canvas.layer(path: Path, color: Int, stroke: Float = 0f) {
        if (color != 0) {
            fill.color = color
            drawPath(path, fill)
        }
        if (stroke > 0f) {
            line.strokeWidth = stroke
            drawPath(path, line)
        }
    }

    private fun Canvas.spot(x: Float, y: Float, w: Float, h: Float) {
        fill.color = ink
        drawOval(x - w, y - h, x + w, y + h, fill)
    }

    private val tail = Path()
    private val tip = Path()
    private fun Canvas.drawTail(d: Float) {
        // Decrease displacement towards the base so the seated fox stays grounded.
        tail.rewind()
        tail.moveTo(548f + .19f * d, 807f)
        tail.quadTo(338f + .32f * d, 738f, 353f + d, 510f - .2f * d)
        tail.cubicTo(231f + .82f * d, 561f, 147f + .37f * d, 717f, 163f + .11f * d, 867f)
        tail.cubicTo(178f, 1023f, 303f, 1136f, 529f, 1130f)
        tail.lineTo(626f, 950f)
        tail.close()
        layer(tail, orange, 27.5f)
        tip.rewind()
        tip.moveTo(338f + .91f * d, 534f - .18f * d)
        tip.cubicTo(244f + .7f * d, 596f, 199f + .47f * d, 676f, 184f + .25f * d, 775f)
        tip.lineTo(273f + .19f * d, 809f)
        tip.lineTo(265f + .33f * d, 735f)
        tip.lineTo(337f + .27f * d, 763f)
        tip.lineTo(334f + .41f * d, 701f)
        tip.quadTo(375f + .3f * d, 749f, 443f + .27f * d, 767f)
        tip.cubicTo(369f + .4f * d, 703f, 324f + .66f * d, 609f, 338f + .91f * d, 534f - .18f * d)
        tip.close()
        layer(tip, cream)
    }

    fun draw(canvas: Canvas, ms: Float) = with(canvas) {
        save()
        translate(76f, 63f)
        scale(130f / 1254f, 130f / 1254f)
        drawTail(swish.at(ms))
        save()
        rotate(paw.at(ms), 846f, 767f)
        layer(arm, orange, 27.5f)
        translate(1004f, 635f)
        rotate(28f)
        spot(0f, 15f, 29f, 23f)
        spot(-32f, -10f, 10f, 12f)
        spot(-8f, -28f, 11f, 13f)
        spot(20f, -27f, 11f, 13f)
        spot(38f, -4f, 9f, 12f)
        restore()
        layer(body, orange, 27.5f)
        layer(chest, cream)
        layer(leg, orange, 26f)
        layer(feet, 0, 24f)
        save()
        rotate(flutter.at(ms), 600f, 681f)
        layer(knot, lavender, 23f)
        restore()
        layer(scarf, lavender, 26f)
        layer(peaks, 0, 10f)
        save()
        rotate(nod.at(ms), 695f, 625f)
        save()
        rotate(twitch.at(ms), 527f, 426f)
        layer(ear, orange, 27.5f)
        layer(innerEar, ink)
        restore()
        layer(head, orange, 27.5f)
        layer(cheeks, cream)
        layer(rightEar, ink)
        val height = blink.at(ms)
        save()
        rotate(-15f, 645f, 446f)
        spot(645f, 446f, 28f, height)
        restore()
        save()
        rotate(-15f, 832f, 394f)
        spot(832f, 394f, 28f, height)
        restore()
        spot(776f, 455f, 36f, 25f)
        layer(mouth, ink)
        layer(tongue, orange)
        restore()
        restore()
    }

    private val arm = Path().apply {
        moveTo(772f, 692f)
        cubicTo(853f, 691f, 900f, 644f, 958f, 584f)
        cubicTo(1009f, 533f, 1100f, 584f, 1072f, 661f)
        quadTo(1012f, 791f, 832f, 838f)
        lineTo(750f, 800f)
        close()
    }

    private val body = Path().apply {
        moveTo(579f, 692f)
        quadTo(468f, 725f, 424f, 857f)
        cubicTo(374f, 1007f, 435f, 1124f, 572f, 1130f)
        lineTo(909f, 1130f)
        cubicTo(959f, 1130f, 951f, 1064f, 870f, 1047f)
        lineTo(870f, 668f)
        lineTo(724f, 564f)
        close()
    }

    private val chest = Path().apply {
        moveTo(660f, 734f)
        quadTo(790f, 829f, 726f, 1116f)
        lineTo(857f, 1116f)
        lineTo(857f, 751f)
        lineTo(810f, 748f)
        close()
    }

    private val leg = Path().apply {
        moveTo(683f, 890f)
        cubicTo(720f, 923f, 755f, 982f, 712f, 1031f)
        cubicTo(772f, 1021f, 807f, 1077f, 784f, 1130f)
        lineTo(623f, 1130f)
    }

    private val feet = Path().apply {
        moveTo(824f, 923f)
        quadTo(842f, 1027f, 825f, 1131f)
        moveTo(868f, 1034f)
        quadTo(893f, 1038f, 908f, 1059f)
    }

    private val knot = Path().apply {
        moveTo(614f, 674f)
        quadTo(543f, 579f, 432f, 661f)
        quadTo(488f, 755f, 612f, 679f)
        quadTo(494f, 705f, 485f, 782f)
        quadTo(590f, 829f, 614f, 674f)
        close()
    }

    private val scarf = Path().apply {
        moveTo(574f, 610f)
        quadTo(599f, 744f, 799f, 842f)
        quadTo(864f, 730f, 889f, 626f)
        lineTo(850f, 548f)
        close()
    }

    private val peaks = Path().apply {
        moveTo(724f, 746f)
        lineTo(753f, 691f)
        lineTo(770f, 714f)
        lineTo(794f, 684f)
        lineTo(828f, 725f)
        lineTo(724f, 746f)
        moveTo(770f, 714f)
        lineTo(788f, 734f)
    }

    private val ear = Path().apply {
        moveTo(464f, 490f)
        cubicTo(388f, 399f, 365f, 310f, 388f, 214f)
        quadTo(420f, 189f, 625f, 288f)
        lineTo(551f, 454f)
        close()
    }

    private val innerEar = Path().apply {
        moveTo(429f, 273f)
        lineTo(543f, 322f)
        lineTo(476f, 401f)
        close()
    }

    private val head = Path().apply {
        moveTo(456f, 452f)
        lineTo(410f, 544f)
        quadTo(465f, 588f, 579f, 620f)
        quadTo(781f, 689f, 929f, 524f)
        quadTo(979f, 469f, 1014f, 377f)
        lineTo(910f, 347f)
        quadTo(839f, 171f, 758f, 107f)
        quadTo(711f, 117f, 607f, 284f)
        quadTo(576f, 274f, 549f, 267f)
    }

    private val cheeks = Path().apply {
        moveTo(429f, 539f)
        quadTo(478f, 484f, 566f, 482f)
        quadTo(672f, 483f, 745f, 446f)
        quadTo(890f, 374f, 997f, 386f)
        quadTo(951f, 478f, 889f, 536f)
        quadTo(704f, 723f, 429f, 539f)
        close()
    }

    private val rightEar = Path().apply {
        moveTo(731f, 276f)
        lineTo(770f, 190f)
        lineTo(824f, 297f)
        close()
    }

    private val mouth = Path().apply {
        moveTo(711f, 499f)
        quadTo(767f, 523f, 808f, 491f)
        quadTo(828f, 478f, 815f, 528f)
        cubicTo(792f, 589f, 738f, 586f, 716f, 530f)
        quadTo(702f, 501f, 711f, 499f)
        close()
    }

    private val tongue = Path().apply {
        moveTo(733f, 552f)
        quadTo(768f, 505f, 805f, 549f)
        quadTo(773f, 600f, 733f, 552f)
        close()
    }
}
