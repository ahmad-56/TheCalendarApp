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
import android.webkit.WebMessage
import android.webkit.WebMessagePort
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
    private var mapChannel: WebMessagePort? = null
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
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.setGeolocationEnabled(false)
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.safeBrowsingEnabled = true
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val url = request.url
                    if (request.method == "GET" && !request.isForMainFrame && isMapTile(url)) return null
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
                    if (url != PAGE || view.url != PAGE || webView !== view || mapChannel != null) return
                    // Transfer one port to the bundled top-level document only. No Java object is
                    // exposed to frames and the port accepts only map position and tile status.
                    val ports = view.createWebMessageChannel()
                    mapChannel = ports[0]
                    ports[0].setWebMessageCallback(object : WebMessagePort.WebMessageCallback() {
                        override fun onMessage(port: WebMessagePort, message: WebMessage) {
                            if (mapChannel !== ports[0] || view.url != PAGE) return
                            val state = parseMapState(message.data) ?: return
                            center = state.pin
                            zoom = state.zoom
                            actions.primaryButton.isEnabled = state.available
                            actions.primaryButton.alpha = if (state.available) 1f else .45f
                            status.visibility = if (state.available) View.GONE else View.VISIBLE
                            if (!state.available) status.setText(R.string.journal_map_unavailable)
                        }
                    })
                    val setup = JSONObject().put("latitude", center.latitude).put("longitude", center.longitude)
                        .put("zoom", zoom).put("dark", style.dark).put("label", getString(R.string.journal_map_accessibility))
                    view.postWebMessage(WebMessage(setup.toString(), arrayOf(ports[1])), ORIGIN)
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
        mapChannel?.close()
        mapChannel = null
        webView?.let {
            (it.parent as? FrameLayout)?.removeView(it)
            it.destroy()
        }
        webView = null
        super.onDestroyView()
    }

    companion object {
        private val ORIGIN = Uri.parse("https://appassets.androidplatform.net")
        private const val BASE = "https://appassets.androidplatform.net/journal-map/"
        private const val PAGE = BASE + "map.html"
        private const val ATTRIBUTION = "https://www.openstreetmap.org/copyright"
        private val TILE = Regex("""https://tile[.]openstreetmap[.]org/[0-9]{1,2}/[0-9]{1,6}/[0-9]{1,6}[.]png""")
        internal fun isMapTile(uri: Uri) = TILE.matches(uri.toString())

        internal fun new(style: CalendarStyle, pin: JournalPin?) = JournalMapDialog().apply {
            arguments = Bundle().apply {
                putString("style", style.name)
                putJournalPin(pin)
            }
        }
    }
}

internal data class MapState(val pin: JournalPin, val zoom: Int, val available: Boolean)

internal fun parseMapState(text: String?): MapState? {
    if (text == null || text.length > 256) return null
    return try {
        val data = JSONObject(text)
        val lat = (data.opt("latitude") as? Number)?.toDouble() ?: return null
        val lon = (data.opt("longitude") as? Number)?.toDouble() ?: return null
        val zoom = data.opt("zoom") as? Int ?: return null
        val available = data.opt("available") as? Boolean ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0 || zoom !in 2..19) return null
        MapState(JournalPin(lat, lon), zoom, available)
    } catch (_: org.json.JSONException) {
        null
    }
}
