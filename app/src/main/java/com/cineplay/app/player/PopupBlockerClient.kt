package com.cineplay.app.player

import android.graphics.Bitmap
import android.os.Message
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient

class PopupBlockerWebViewClient(
    private val allowedHostProvider: () -> String?,
    private val onBlockedEvent: (String) -> Unit,
    private val onPageLoadingChanged: (Boolean) -> Unit
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return true
        val scheme = uri.scheme?.lowercase().orEmpty()

        if (scheme != "http" && scheme != "https") {
            if (request.isForMainFrame) onBlockedEvent("Skema navigasi diblokir")
            return true
        }

        if (AdBlockInterceptor.shouldBlock(uri)) {
            if (request.isForMainFrame) onBlockedEvent("Navigasi iklan diblokir")
            return true
        }

        // Subframe diperlukan oleh sebagian player. Filtering iklan di dalamnya
        // tetap dilakukan lewat shouldInterceptRequest().
        if (!request.isForMainFrame) return false

        val targetHost = uri.host?.lowercase().orEmpty()
        val activeHost = allowedHostProvider()?.lowercase().orEmpty()
        if (targetHost.isBlank()) return true

        if (activeHost.isNotEmpty() && !isSameOrSubdomain(targetHost, activeHost)) {
            onBlockedEvent("Navigasi eksternal diblokir: $targetHost")
            return true
        }

        return false
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val accept = request?.requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }
            ?.value
        val blocked = AdBlockInterceptor.shouldBlock(request?.url) ||
            (request?.isForMainFrame == false &&
                AdBlockInterceptor.isExternalImage(request.url, accept, allowedHostProvider()))
        RequestLog.add(request?.url?.host, blocked)
        if (blocked) {
            return AdBlockInterceptor.emptyResponse()
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onPageLoadingChanged(true)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onPageLoadingChanged(false)
        view?.let(AdShield::injectFallback)
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        super.onPageCommitVisible(view, url)
        view?.let(AdShield::injectFallback)
    }

    private fun isSameOrSubdomain(targetHost: String, baseHost: String): Boolean =
        targetHost == baseHost || targetHost.endsWith(".$baseHost")
}

class PopupBlockerChromeClient(
    private val onEnterFullscreen: (View, CustomViewCallback) -> Unit,
    private val onExitFullscreen: () -> Unit,
    private val onBlockedPopup: (String) -> Unit
) : WebChromeClient() {

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        onBlockedPopup("Window pop-up diblokir")
        return false
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) onEnterFullscreen(view, callback)
    }

    override fun onHideCustomView() {
        onExitFullscreen()
    }
}
