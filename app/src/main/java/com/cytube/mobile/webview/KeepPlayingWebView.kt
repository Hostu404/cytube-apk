package com.cytube.mobile.webview

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.webkit.WebView

/**
 * A WebView whose page plays on while the app is out of sight (Home, another
 * app, the screen off), as the app's own player does: it's never told the
 * app went out of sight, so neither the WebView (which stops the media of a
 * page it's told is hidden) nor the provider's player (YouTube's pauses
 * itself) stops it. Like the app's own player, it carries on for as long as
 * Android lets the app run, with no foreground service or notification.
 * Used for the single-video embed (PlayerSurface's EmbedSurface); on TV the
 * app closes when it's left (MainActivity.onStop), so nothing changes there.
 */
class KeepPlayingWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : WebView(context, attrs) {
    init {
        // Its page's renderer keeps the priority of a page on screen too.
        setRendererPriorityPolicy(RENDERER_PRIORITY_IMPORTANT, false)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        // The window going (the app left, or the screen off) isn't passed
        // on; its being hidden is passed on as still showing.
        if (visibility != View.GONE) super.onWindowVisibilityChanged(View.VISIBLE)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        // The screen it's on hidden as the app is left: passed on as still
        // showing. This view's own visibility is passed on as it is.
        super.onVisibilityChanged(changedView, if (changedView === this) visibility else View.VISIBLE)
    }
}
