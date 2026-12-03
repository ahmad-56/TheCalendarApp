package com.peakcalendar.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.time.Month
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sin

private data class Motif(val x: Int, val y: Int, val scale: Float = 1f, val angle: Int = 0)

private enum class Season(val sky: Int, val ridge: Int, val earth: Int, val accent: Int,
                          val duration: Long, val motifs: List<Motif>) {
    SNOW(0xC4E2EA, 0x8AABB9, 0xD3E5DA, 0xF8FCFF, 4700,
        listOf(Motif(52,112,.63f), Motif(143,104,.52f), Motif(213,23,.5f), Motif(234,81,.78f),
            Motif(254,48,.6f), Motif(286,90,.44f), Motif(300,22,.55f), Motif(342,58,.79f), Motif(368,85,.49f))),
    CABIN(0xF6CEBD, 0xAF9CA9, 0xD5CCC1, 0xC66549, 5200,
        listOf(Motif(300,74,.13f), Motif(293,67,.23f), Motif(279,59,.35f), Motif(259,53,.42f))),
    KITES(0xC6E3DF, 0x8AB9A6, 0xB6CD83, 0xED7153, 5200,
        listOf(Motif(253,48,.99f,13), Motif(343,58,.61f,-9))),
    RAIN(0xBFCEE3, 0x879AAF, 0x91B9A3, 0xEAC164, 3600,
        listOf(Motif(62,103), Motif(92,111), Motif(223,62), Motif(236,76), Motif(251,53),
            Motif(266,86), Motif(303,58), Motif(322,72), Motif(339,52), Motif(357,88))),
    BLOSSOM(0xFAE1D4, 0xABC396, 0x97B28A, 0xE8899F, 4900,
        listOf(Motif(138,108,.48f,16), Motif(245,56,.76f,-16), Motif(273,83,.6f,26), Motif(347,49,.5f,60))),
    BALLOONS(0xA9DFDF, 0x86B3B8, 0x87AC88, 0xEF8467, 5500,
        listOf(Motif(257,48,.95f), Motif(345,63,.58f))),
    SWALLOWS(0xF9D59D, 0xB4B583, 0x6A9D84, 0xE38450, 4400,
        listOf(Motif(229,53,.70f), Motif(256,44,.91f), Motif(281,56,.62f), Motif(305,46,.52f))),
    SAILS(0xAEDFDA, 0x8CB0B2, 0x75BEB8, 0xDF765A, 5200,
        listOf(Motif(178,125,.65f), Motif(288,132,.92f))),
    HARVEST(0xF6D89E, 0xC4AD75, 0xD9B96F, 0xA26439, 4600,
        listOf(Motif(128,113,.56f,15), Motif(242,61,.80f,-30), Motif(279,76,.67f,20), Motif(348,58,.72f,-18))),
    MAPLES(0xF4D2B1, 0xC3A8A5, 0xB49C78, 0xBD6648, 4800,
        listOf(Motif(156,108,.43f,-48), Motif(249,61,.82f,31), Motif(279,84,.56f,-41))),
    MIST(0xC7CDCC, 0x92A2A0, 0x748D88, 0xF0ECE0, 5500,
        listOf(Motif(142,112,.55f), Motif(251,77,.64f), Motif(309,93,.77f))),
    STARS(0xB4C8DE, 0x8394B0, 0x69958B, 0xF7D584, 4600,
        listOf(Motif(162,101,.46f), Motif(235,42,.75f), Motif(288,55,.55f), Motif(348,22,.48f)))
}

private fun rgb(value: Int) = value or Color.BLACK
private fun mix(first: Int, second: Int, amount: Float): Int {
    fun part(a: Int, b: Int) = (a + (b - a) * amount).toInt()
    return Color.rgb(part(Color.red(first), Color.red(second)), part(Color.green(first), Color.green(second)),
        part(Color.blue(first), Color.blue(second)))
}

internal class SeasonIllustration(private val style: CalendarStyle, month: Month) {
    private val season = Season.entries[month.ordinal]
    val duration = season.duration
    private val autumn = season == Season.MAPLES
    private val night = style.dark
    val sky = if (autumn && night) rgb(0x40384F) else mix(style.cover, season.sky, if (night) .12f else .76f)
    val titleInk = if (night) rgb(0xFFF1D8) else rgb(0x382E37)
    val yearInk = if (night) rgb(0xEBD9BF) else rgb(0x59414A)
    private val line = if (night) rgb(0x302A38) else rgb(0x483C42)
    private val far = if (autumn && night) rgb(0x83758D) else mix(style.mountain, season.ridge, if (night) .33f else .76f)
    private val middle = if (autumn && night) rgb(0x74687F) else mix(far, line, .19f)
    private val earth = if (autumn && night) rgb(0x52645E) else mix(if (night) style.tileOne else style.ridge, season.earth, if (night) .30f else .80f)
    private val meadow = if (autumn && night) rgb(0x697668) else mix(earth, style.sun, .19f)
    private val hatch = mix(earth, line, .41f)
    private val gold = if (night) rgb(0xF0C880) else rgb(0xEAB75D)
    private val accent = if (autumn && night) rgb(0xBF735B) else mix(season.accent, style.sun, .13f)
    private val rust = if (autumn && night) rgb(0xD28C68) else mix(accent, gold, .32f)
    private val paper = if (night) rgb(0xECE4D6) else rgb(0xFFF5E3)
    private val pale = mix(sky, paper, .75f)
    private val speck = mix(sky, if (night) paper else line, .40f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val stroke = Paint(paint).apply { this.style = Paint.Style.STROKE }
    private val wing = Path()
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spriteBounds = RectF()
    private var sprites: List<Bitmap> = emptyList()

    // Rigid motifs only translate or rotate. Cache their small antialiased silhouettes
    // at the display density so subpixel drift doesn't make their edges crawl.
    fun prepareMotifs(density: Float) {
        val extent = when (season) {
            Season.SNOW -> 7f
            Season.BLOSSOM, Season.HARVEST, Season.MAPLES -> 16f
            Season.BALLOONS -> 23f
            Season.SAILS -> 28f
            Season.CABIN, Season.MIST -> 35f
            else -> return
        }
        spriteBounds.set(-extent, -extent, extent, extent)
        val pixels = ceil(extent * 2f * density.coerceIn(1f, 4f)).toInt()
        sprites = season.motifs.indices.map { index ->
            Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888).also { bitmap ->
                Canvas(bitmap).apply {
                    translate(pixels / 2f, pixels / 2f)
                    scale(pixels / (2f * extent), pixels / (2f * extent))
                    drawMotif(index, 0f, 0f)
                }
            }
        }
    }

    private fun Canvas.cut(path: Path, fill: Int, edge: Float = 1.05f) {
        paint.color = fill
        drawPath(path, paint)
        if (edge > 0f) {
            stroke.color = mix(fill, line, .82f)
            stroke.strokeWidth = edge
            drawPath(path, stroke)
        }
    }

    private fun Canvas.mark(x: Float, y: Float, x2: Float, y2: Float, color: Int = line, weight: Float = 1f) {
        stroke.color = color
        stroke.strokeWidth = weight
        drawLine(x, y, x2, y2, stroke)
    }

    private fun Canvas.dot(x: Float, y: Float, r: Float, color: Int) {
        paint.color = color
        drawCircle(x, y, r, paint)
    }

    private fun Canvas.box(x: Float, y: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        drawRect(x, y, r, b, paint)
    }

    private inline fun Canvas.at(x: Float, y: Float, size: Float = 1f, angle: Float = 0f, draw: Canvas.() -> Unit) {
        save()
        translate(x, y)
        scale(size, size)
        rotate(angle)
        draw()
        restore()
    }

    fun landscape(canvas: Canvas, w: Float) = with(canvas) {
        drawColor(sky)
        val unit = min(1f, w / 384f)
        at(w * .834f, 26f, unit) {
            dot(0f, 0f, 11.5f, line)
            dot(0f, 0f, 10.5f, gold)
            if (night) dot(4.8f, -4.3f, 10.2f, sky)
        }
        for (i in 0..8) dot(w * (252f + i * 47 % 122) / 384f, 12f + i * 13 % 36, (.55f + i%3 * .12f)*unit, speck)
        save()
        scale(w / 384f, 1f)
        with(SeasonShapes) {
            when (season) {
                Season.SNOW, Season.CABIN, Season.BALLOONS, Season.STARS -> {
                    cut(mountains, far)
                    cut(cap, pale, .85f)
                    for (i in 0..1) mark(308f+i*4, 70f+i, 314f+i*4, 74f+i, middle, 1f)
                }
                Season.SAILS, Season.RAIN, Season.MIST -> cut(headlands, far)
                else -> cut(farHills, far)
            }
            cut(middleHills, middle)
            if (season == Season.SAILS) {
                box(-1f,105f,386f,157f,earth)
                mark(0f,105f,384f,105f)
                for (i in 0..17) {
                    val x = (i*47%367).toFloat()
                    val y = 111f + i*13%41
                    mark(x,y,x+7+i%6,y,if (i%3==0) pale else hatch,.9f)
                }
            } else {
                cut(bank, earth)
                cut(meadow, this@SeasonIllustration.meadow)
                for (i in 0..11) {
                    val x = (13+i*71%360).toFloat()
                    val y = 141f + i*13%12
                    mark(x,y,x+5+i%4,y-1.3f,hatch,.8f)
                }
            }
        }
        restore()

        fun pine(x: Int, y: Int, size: Float, snow: Boolean = false) = at(x*w/384f,y.toFloat(),size*unit) {
            mark(0f,2f,0f,-5f,line,1.5f)
            cut(SeasonShapes.pine, mix(earth, line, .33f))
            if (snow) { mark(-3f,-22f,0f,-28f,pale,1.7f); mark(0f,-28f,3f,-22f,pale,1.7f) }
        }
        fun tree(x: Int, y: Int, size: Float, color: Int) = at(w*x/384f,y.toFloat(),size*unit) {
            cut(SeasonShapes.mapleCanopy,color)
            mark(-1f,9f,-1f,-21f,line,1.35f)
            mark(-1f,-6f,-8f,-13f); mark(-1f,-10f,8f,-19f)
        }
        when (season) {
            Season.SNOW -> { pine(36,131,.65f,true); pine(55,131,.85f,true); pine(324,107,.77f,true) }
            Season.CABIN -> {
                pine(332,112,.66f,true); pine(351,109,.86f,true)
                at(w*293f/384f,106f,.87f*unit) {
                    box(7f,-32f,13f,-18f,line)
                    cut(SeasonShapes.cabin,rust); cut(SeasonShapes.roof,pale)
                    box(-9f,-15f,-2f,-8f,line); box(-8f,-14f,-3f,-9f,gold)
                    box(4f,-13f,10f,0f,line)
                }
            }
            Season.KITES -> at(w*.79f,112f,.70f*unit) {
                mark(0f,1f,0f,-24f,line,2f)
                mark(0f,-24f,-12f,-31f,pale,2.6f); mark(0f,-24f,12f,-30f,pale,2.6f)
                mark(0f,-24f,-1f,-11f,pale,2.6f)
            }
            Season.RAIN -> {
                at(w*.70f,39f,.82f*unit) { cut(SeasonShapes.fog,pale) }
                at(w*.91f,38f,.63f*unit) { cut(SeasonShapes.fog,pale) }
            }
            Season.BLOSSOM -> {
                tree(311,113,.85f,mix(accent,paper,.42f)); tree(336,110,.60f,accent)
                for (i in 0..5) at((52f+i*11f)*w/384f,136f+i%2*3f,.57f*unit) {
                    mark(0f,1f,1f,-13f)
                    for (j in 0..4) dot(1f+3f*cos(j*1.257f),-14f+3f*sin(j*1.257f),2.5f,accent)
                    dot(1f,-14f,1.9f,gold)
                }
            }
            Season.BALLOONS -> { pine(190,126,.52f); pine(205,126,.67f) }
            Season.SWALLOWS -> at(w*.80f,119f,.83f*unit) {
                cut(SeasonShapes.tent,rust); cut(SeasonShapes.tentDoor,line)
                mark(-2f,-25f,7f,0f)
            }
            Season.SAILS -> at(w*.89f,93f,.76f*unit) {
                box(-5f,-24f,5f,0f,line); box(-3.6f,-23f,3.6f,-1f,paper)
                box(-3.6f,-15f,3.6f,-10f,accent); box(-5f,-29f,5f,-24f,line)
                box(-2.4f,-28f,2.4f,-25f,gold)
                mark(-6f,-30f,0f,-35f); mark(0f,-35f,6f,-30f)
            }
            Season.HARVEST -> for (i in 0..6) at(w*(.68f+i*.036f),124f-i%3*3f,(.71f+i%3*.10f)*unit,-7f+i%4*6f) {
                mark(0f,3f,0f,-25f)
                for (j in 0..2) {
                    at(-3f,-12f-j*4,.68f,45f) { cut(SeasonShapes.grain,rust) }
                    at(3f,-15f-j*4,.68f,-40f) { cut(SeasonShapes.grain,gold) }
                }
            }
            Season.MAPLES -> { tree(255,117,.40f,mix(far,earth,.45f)); tree(337,106,.70f,gold); tree(308,112,.92f,rust) }
            Season.MIST -> for (i in 0..5) at(w*(.68f+i*.048f),122f-i%3*4f,(.70f+i%3*.15f)*unit) {
                mark(0f,0f,1f,-31f,pale,2.7f); mark(0f,-8f,-8f,-18f,hatch,1.4f)
                mark(1f,-14f,8f,-24f,hatch,1.5f); mark(1f,-21f,-5f,-29f,hatch,1.1f)
            }
            Season.STARS -> { pine(27,131,.57f,true); pine(47,133,.79f,true); pine(183,127,.67f,true)
                pine(280,118,.74f,true); pine(308,115,1.06f,true); pine(330,113,.68f,true); pine(349,110,.82f,true) }
        }
    }

    fun motifs(canvas: Canvas, w: Float, phase: Float, burst: Float) {
        val unit = min(1f, w / 384f)
        for (index in season.motifs.indices) {
            val motif = season.motifs[index]
            val angle = (phase + index * .31f) * (2 * PI).toFloat()
            val sway = sin(angle)
            val bob = cos(angle)
            val direction = when (season) { Season.CABIN, Season.RAIN, Season.MIST, Season.SWALLOWS, Season.STARS -> -1f; else -> 1f }
            val reach = when (season) {
                Season.CABIN -> 6f + 6f * index
                Season.RAIN, Season.SNOW -> 10f
                Season.MAPLES -> if (index == 1) 32f else if (index == 0) 16f else 23f
                else -> 19f + 3f * (index % 3)
            }
            val lift = when (season) {
                Season.RAIN, Season.SNOW -> 15f
                Season.STARS -> 8f
                Season.SAILS -> -1.5f
                else -> -reach * .33f
            }
            // Reserve the title's sky for the entire trajectory, including a full tap.
            val radius = when (season) {
                Season.CABIN, Season.MIST -> 34f
                Season.KITES -> 16f
                Season.BALLOONS, Season.MAPLES, Season.SWALLOWS -> 15f
                Season.STARS -> 8f
                else -> 12f
            } * motif.scale
            val low = motif.y >= 100
            val leftLimit = MonthCover.LABEL_END * w + (12f + radius + 5f + if (direction < 0) reach else 0f) * unit
            val anchorX = if (low) w*motif.x/384f else maxOf(w*motif.x/384f, leftLimit)
            val anchorY = if (low) maxOf(motif.y.toFloat(), 100f + (radius + 2f - min(lift, 0f))*unit) else motif.y.toFloat()
            val x = anchorX + (sway*(3f+index%3) + direction*reach*burst)*unit
            val y = anchorY + (bob*1.7f + lift*burst)*unit
            val turn = when (season) {
                Season.MAPLES, Season.BLOSSOM, Season.HARVEST, Season.KITES -> 4f*sway + (if (index%2==0) -17f else 25f)*burst
                Season.SAILS, Season.BALLOONS -> 1.6f*sway + 4f*burst
                else -> 0f
            }
            canvas.at(x,y,motif.scale*unit,motif.angle+turn) {
                if (sprites.isEmpty()) drawMotif(index, sway, burst)
                else drawBitmap(sprites[index], null, spriteBounds, spritePaint)
            }
        }
    }

    private fun Canvas.drawMotif(i: Int, sway: Float, burst: Float) {
        with(SeasonShapes) {
            when (season) {
                Season.SNOW -> if (i%3==0) {
                    repeat(3) { rotate(60f); mark(-5f,0f,5f,0f,paper,1.6f); mark(2f,0f,3.6f,-1.6f,paper) }
                } else dot(0f,0f,2.1f,paper)
                Season.CABIN -> cut(fog,mix(pale,sky,i*.12f),0f)
                Season.KITES -> {
                    cut(kite,if (i==0) accent else gold); cut(kiteFacet,paper,.8f)
                    mark(0f,15f,-4f+sway,22f); mark(-4f+sway,22f,-3f,26f); mark(-3f,26f,-10f,32f)
                }
                Season.RAIN -> mark(0f,0f,-2.6f-burst,5f+2f*burst,if(i%3==0) paper else pale,1.45f)
                Season.BLOSSOM -> cut(petal,if(i%3==0) paper else accent)
                Season.BALLOONS -> {
                    cut(balloon,if(i==0) accent else gold); cut(stripe,paper,.85f)
                    mark(-4f,12f,-2.7f,17f); mark(4f,12f,2.7f,17f)
                    box(-3.4f,16f,3.4f,21f,line); box(-2f,17.3f,2f,19.8f,gold)
                }
                Season.SWALLOWS -> {
                    val wingY = -4f - 2f*sway - 3f*burst
                    wing.rewind(); wing.moveTo(-13f,wingY); wing.quadTo(-5f,wingY-1.5f,0f,0f)
                    wing.quadTo(6f,wingY-2f,12f,wingY+1f); wing.quadTo(5f,wingY+1f,1f,3f)
                    wing.lineTo(-1f,3f); wing.quadTo(-7f,wingY+1f,-13f,wingY); wing.close()
                    cut(wing,if(night) paper else line,0f)
                }
                Season.SAILS -> {
                    mark(-25f,7.5f,-11f,7.5f,pale,1.2f); mark(-22f,10f,-16f,10f,pale)
                    cut(sail,paper); cut(jib,if(i==0) gold else accent); cut(hull,if(i==0) far else accent)
                }
                Season.HARVEST -> { cut(grain,if(i%2==0) gold else accent); mark(-6f,1f,-11f,4f,line,.9f) }
                Season.MAPLES -> {
                    cut(mapleLeaf,when(i){0->rust;1->gold;else->accent})
                    mark(-.7f,12.8f,.6f,6.7f,line,.85f); mark(.6f,6.7f,-.4f,-5.8f,line,.85f)
                    mark(.6f,5.1f,6.5f,1.7f,line,.85f); mark(.1f,2.9f,-4.9f,.3f,line,.85f)
                }
                Season.MIST -> { cut(fog,pale,0f); mark(-16f,6f,13f,6f,pale,.8f) }
                Season.STARS -> { mark(2f,-.3f,17f+5f*burst,-3f,gold,1.3f); cut(star,gold,.75f) }
            }
        }
    }
}
