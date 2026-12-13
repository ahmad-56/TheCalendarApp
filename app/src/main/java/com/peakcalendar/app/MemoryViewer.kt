package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.view.*
import android.widget.*
import java.time.LocalDate
import kotlin.math.abs

internal fun MainActivity.viewMemory(day: LocalDate) {
    if (fragmentManager.findFragmentByTag("photo") == null)
        MemoryViewer().apply { arguments = Bundle().apply { putString("day", day.toString()) } }
            .show(fragmentManager, "photo")
}

internal fun MainActivity.fullPage(style: CalendarStyle, page: View): Dialog =
    Dialog(this, if (style.dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        .apply {
            val container = FrameLayout(this@fullPage).apply {
                fitsSystemWindows = true
                setBackgroundColor(style.paper)
                addView(page, -1, -1)
            }
            setContentView(container)
            window?.setLayout(-1, -1)
            container.post { window?.applyCalendarBars(style) }
        }

@Suppress("DEPRECATION")
class MemoryViewer : DialogFragment() {
    private lateinit var day: LocalDate
    private lateinit var page: LinearLayout
    private val host get() = activity as MainActivity
    @Volatile private var request = 0

    override fun onCreateDialog(saved: Bundle?): Dialog {
        day = LocalDate.parse((saved ?: arguments).getString("day"))
        page = host.stack(16)
        page.addView(host.label(getString(R.string.journal_loading), 16, host.currentCalendarStyle().ink).apply {
            gravity = Gravity.CENTER
        }, -1, -1)
        val dialog = host.fullPage(host.currentCalendarStyle(), page)
        reload()
        return dialog
    }

    internal fun reload() {
        val token = ++request
        host.journalStore.memories { photos ->
            if (!isAdded || token != request) return@memories
            val index = photos?.indexOfFirst { it.day == day } ?: -1
            if (photos == null || index < 0) dismissAllowingStateLoss()
            else {
                val current = photos[index]
                host.journalStore.image(current, false, { token == request }) { image ->
                    if (!isAdded || token != request) return@image
                    render(photos, index, image)
                    if (image == null) host.showError(R.string.photo_error)
                }
            }
        }
    }

    private fun render(items: List<Memory>, index: Int, image: android.graphics.Bitmap?) = with(host) {
        val current = items[index]
        day = current.day
        val style = currentCalendarStyle()
        page.removeAllViews()
        fun move(step: Int) {
            val target = items.getOrNull(index + step) ?: return
            page.calendarHaptic()
            day = target.day
            reload()
        }
        page.addView(line().apply {
            addView(peakButton(style, "‹") { dismiss() }.apply {
                contentDescription = getString(R.string.back_peak)
            }, dp(48), dp(48))
            grow(label(calendarDate(day, false, true), 21, style.ink, true), 10)
            addView(trashAction(style) {
                calendarPopup(host, style, getString(R.string.photo_remove), stack(14).apply {
                    addView(label(getString(R.string.photo_confirm), 16, style.ink))
                }, R.string.photo_remove) {
                    updatePhoto(current.day, null, null)
                }.show()
            }.apply { contentDescription = getString(R.string.photo_remove) }, dp(48), dp(48))
        })
        val picture = ImageView(host).apply {
            setImageBitmap(image)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.photo_label, calendarDate(day, false, true))
            adjustViewBounds = true
            background = shape(style.surface, 16, style.edge)
            clipToOutline = true
            var x = 0f
            var y = 0f
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { x = e.x; y = e.y }
                    MotionEvent.ACTION_UP -> {
                        if (abs(e.x - x) > dp(42) && abs(e.x - x) > abs(e.y - y)) {
                            move(if ((e.x < x) == (layoutDirection == View.LAYOUT_DIRECTION_LTR)) 1 else -1)
                        } else v.performClick()
                    }
                }
                true
            }
        }
        val frame = FrameLayout(host).apply {
            addView(picture, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        page.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(16) })
        val captions = line().apply {
            addView(peakButton(style, "‹") { move(-1) }.apply {
                contentDescription = getString(R.string.photo_prev)
                isEnabled = index > 0
                alpha = if (isEnabled) 1f else .4f
            }, dp(48), dp(48))
            grow(ScrollView(host).apply {
                addView(label(current.caption.ifBlank { getString(R.string.photo_hint) }, 16, style.ink))
            }, 10)
            addView(peakButton(style, "›") { move(1) }.apply {
                contentDescription = getString(R.string.photo_next)
                isEnabled = index < items.lastIndex
                alpha = if (isEnabled) 1f else .4f
            }, dp(48), dp(48))
        }
        page.addView(captions, LinearLayout.LayoutParams(-1, dp(64)).apply { topMargin = dp(8) })
        page.below(line().apply {
            grow(peakButton(style, getString(R.string.photo_replace)) { pickPhoto(current.day) })
            grow(peakButton(style, getString(R.string.photo_caption), true) {
                val edit = peakInput(style, R.string.photo_hint, current.caption).apply {
                    setSingleLine(false)
                    maxLines = 6
                    filters = arrayOf(android.text.InputFilter.LengthFilter(500))
                }
                calendarPopup(host, style, getString(R.string.photo_caption), edit, R.string.save) {
                    updatePhoto(current.day, null, edit.text.toString().trim())
                }.show()
            }, 8)
        })
    }

    override fun onDestroyView() {
        request++
        super.onDestroyView()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("day", day.toString())
    }
}
