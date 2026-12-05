package com.peakcalendar.app

import android.annotation.SuppressLint
import android.app.Dialog
import android.app.DialogFragment
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import org.json.JSONObject
import java.io.ByteArrayInputStream

@Suppress("DEPRECATION")
class JournalMapDialog : DialogFragment() {
    private var webView: WebView? = null
    private var center = JournalPin(20.0, 0.0)
    private var zoom = 2

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreateDialog(saved: Bundle?): Dialog {
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        val ctx = ContextThemeWrapper(activity, if (style.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight)
        val initial = (saved ?: arguments).journalPin()
        center = initial ?: center
        zoom = saved?.getInt("zoom") ?: if (initial == null) 2 else 14
        val status = ctx.label(getString(R.string.journal_map_loading), 13, style.muted).apply {
            setPadding(0, ctx.dp(7), 0, 0)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val actions = PopupActions(ctx, style, R.string.journal_use_location, android.R.string.cancel, ::dismiss) {
            (parentFragment as JournalEditorDialog).pickedPin(center)
            dismiss()
        }
        actions.primaryButton.isEnabled = false
        actions.primaryButton.alpha = .45f
        val map = WebView(ctx).apply {
            id = R.id.journal_map_view
            setBackgroundColor(style.paper)
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.userAgentString = "PeakCalendar/com.peakcalendar.app"
            // The only executable content is shipped with the app. The tile server supplies images.
            addJavascriptInterface(object {
                @JavascriptInterface
                fun move(latitude: Double, longitude: Double, level: Int) {
                    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || level !in 2..19) return
                    post {
                        center = JournalPin(latitude, longitude)
                        zoom = level
                    }
                }

                @JavascriptInterface
                fun tilesAvailable(available: Boolean) {
                    post {
                        actions.primaryButton.isEnabled = available
                        actions.primaryButton.alpha = if (available) 1f else .45f
                        status.visibility = if (available) View.GONE else View.VISIBLE
                        if (!available) status.setText(R.string.journal_map_unavailable)
                    }
                }
            }, "JournalMap")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val url = request.url
                    if (!request.isForMainFrame && url.scheme == "https" && url.host == "tile.openstreetmap.org" &&
                        url.path?.matches(TILE_PATH) == true) return null
                    val asset = when (url.toString()) {
                        PAGE -> "map.html" to "text/html"
                        BASE + "map.js" -> "map.js" to "application/javascript"
                        BASE + "map.css" -> "map.css" to "text/css"
                        BASE + "leaflet.js" -> "leaflet.js" to "application/javascript"
                        BASE + "leaflet.css" -> "leaflet.css" to "text/css"
                        else -> return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(),
                            ByteArrayInputStream(ByteArray(0)))
                    }
                    return WebResourceResponse(asset.second, "UTF-8", ctx.assets.open("journal-map/${asset.first}"))
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (request.isForMainFrame && request.url.toString() == ATTRIBUTION) {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ATTRIBUTION)))
                        } catch (_: ActivityNotFoundException) { }
                    }
                    return true
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (url != PAGE) return
                    val label = JSONObject.quote(getString(R.string.journal_map_accessibility))
                    view.evaluateJavascript("openMap(${center.latitude}, ${center.longitude}, $zoom, ${style.dark}, $label)", null)
                }
            }
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> view.parent.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.parent.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
        webView = map
        val mapHeight = (resources.configuration.screenHeightDp / 2).coerceIn(156, 328)
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, ctx.dp(10), 0, 0)
            addView(ctx.label(getString(R.string.journal_map_instructions), 14, style.muted).apply {
                setPadding(0, 0, 0, ctx.dp(8))
            })
            addView(FrameLayout(ctx).apply {
                background = ctx.shape(style.edge, style.controlRadius)
                clipToOutline = true
                setPadding(ctx.dp(2), ctx.dp(2), ctx.dp(2), ctx.dp(2))
                addView(map, FrameLayout.LayoutParams(-1, -1))
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.journal_pin)
                    translationY = -ctx.dp(14).toFloat()
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, FrameLayout.LayoutParams(ctx.dp(30), ctx.dp(30), Gravity.CENTER))
            }, -1, ctx.dp(mapHeight))
            addView(status)
        }
        map.loadUrl(PAGE)
        return calendarPopup(ctx, style, getString(R.string.journal_location), content, actions)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putJournalPin(center)
        out.putInt("zoom", zoom)
    }

    override fun onDestroyView() {
        webView?.let {
            (it.parent as? FrameLayout)?.removeView(it)
            it.destroy()
        }
        webView = null
        super.onDestroyView()
    }

    companion object {
        private const val BASE = "https://appassets.androidplatform.net/journal-map/"
        private const val PAGE = BASE + "map.html"
        private const val ATTRIBUTION = "https://www.openstreetmap.org/copyright"
        private val TILE_PATH = Regex("/\\d{1,2}/\\d{1,6}/\\d{1,6}\\.png")

        internal fun new(style: CalendarStyle, pin: JournalPin?) = JournalMapDialog().apply {
            arguments = Bundle().apply {
                putString("style", style.name)
                putJournalPin(pin)
            }
        }
    }
}
