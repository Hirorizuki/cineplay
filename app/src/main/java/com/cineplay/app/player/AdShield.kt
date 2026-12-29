package com.cineplay.app.player

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Pembersih overlay iklan di dalam halaman player, termasuk iframe cross-origin.
 */
object AdShield {
    private const val BRIDGE = "CinePlayShield"

    fun install(
        webView: WebView,
        onBlockedEvent: (String) -> Unit
    ) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(webView, BRIDGE, setOf("*")) { _, message, _, _, _ ->
                // Pesan bisa datang dari halaman pihak ketiga: jangan tampilkan isinya mentah.
                when (message.data) {
                    "overlay" -> onBlockedEvent("Overlay iklan disembunyikan")
                    "popup" -> onBlockedEvent("Window pop-up diblokir")
                    "click" -> onBlockedEvent("Klik iklan diblokir")
                }
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, setOf("*"))
        }
    }

    /** Untuk WebView lama: hanya menjangkau frame utama. */
    fun injectFallback(webView: WebView) {
        webView.evaluateJavascript(SCRIPT, null)
    }

    internal val SCRIPT = """
        (function () {
            if (window.__cineplayShieldV3) return;
            window.__cineplayShieldV3 = true;

            var AFFILIATE = /(^|\.)(shopee\.co\.id|shope\.ee|shp\.ee|susercontent\.com|lazada\.co\.id|invol\.co|atid\.me)/i;
            var PLAYER = /(^|[\s_-])(jw|jwplayer|vjs|video-js|plyr|artplayer|art|vds|shaka|dplayer)([\s_-]|$)/i;
            var reported = new WeakSet();

            function report(type) {
                try { window.CinePlayShield.postMessage(type); } catch (_) {}
            }

            try {
                // Kembalikan window palsu supaya player tidak menganggap popup-nya diblokir.
                window.open = function () {
                    report('popup');
                    return { closed: false, close: function () {}, focus: function () {}, blur: function () {}, location: {} };
                };
                window.alert = function () {};
                window.confirm = function () { return false; };
            } catch (_) {}

            function hostOf(url) {
                try {
                    var u = new URL(url, location.href);
                    return /^https?:/.test(u.protocol) ? u.hostname : '';
                } catch (_) { return ''; }
            }

            function isExternal(url) {
                var host = hostOf(url);
                return !!host && host !== location.hostname && !host.endsWith('.' + location.hostname);
            }

            document.addEventListener('click', function (event) {
                var a = event.target && event.target.closest ? event.target.closest('a[href]') : null;
                if (!a || !isExternal(a.href)) return;
                if (a.target === '_blank' || AFFILIATE.test(hostOf(a.href))) {
                    event.preventDefault();
                    event.stopImmediatePropagation();
                    report('click');
                }
            }, true);

            function classOf(el) {
                return typeof el.className === 'string' ? el.className : (el.getAttribute('class') || '');
            }

            // Elemen yang merupakan bagian player tidak boleh disentuh.
            function isProtected(el) {
                if (el === document.body || el === document.documentElement) return true;
                var text = el.textContent || '';
                if (text.indexOf('Subtitles') >= 0 && text.indexOf('Playback') >= 0) return true;
                if (el.tagName === 'VIDEO' || PLAYER.test(classOf(el))) return true;
                return !!el.querySelector('video, audio, input[type="range"], [role="slider"]');
            }

            function hasCloseButton(root) {
                var nodes = root.querySelectorAll('*');
                for (var i = 0; i < nodes.length && i < 200; i++) {
                    var n = nodes[i];
                    var label = (n.getAttribute('aria-label') || '') + ' ' + classOf(n) + ' ' + (n.id || '');
                    if (/close|dismiss|tutup/i.test(label)) return true;
                    if (!n.firstElementChild && /^\s*[x\u00d7\u2715\u2716\u2573]\s*$/i.test(n.textContent || '')) return true;
                }
                return false;
            }

            function linksOf(root) {
                var list = Array.prototype.slice.call(root.querySelectorAll('a[href], img[src], iframe[src]'));
                if (root.matches('a[href], img[src], iframe[src]')) list.push(root);
                return list;
            }

            function isAd(el) {
                var style = getComputedStyle(el);
                if (style.display === 'none') return false;
                if (style.position !== 'fixed' && style.position !== 'absolute') return false;

                var links = linksOf(el);
                var affiliate = links.some(function (n) { return AFFILIATE.test(hostOf(n.href || n.src)); });
                if (affiliate) return true;

                var z = parseInt(style.zIndex, 10) || 0;
                if (z < 100) return false;

                var externalLink = links.some(function (n) { return n.tagName === 'A' && isExternal(n.href); });
                var hasMedia = el.matches('img, iframe') || !!el.querySelector('img, iframe, canvas, svg') ||
                    style.backgroundImage !== 'none';

                if (externalLink) return true;
                return hasMedia && hasCloseButton(el);
            }

            function hide(el) {
                el.style.setProperty('display', 'none', 'important');
                el.style.setProperty('pointer-events', 'none', 'important');
                if (!reported.has(el)) {
                    reported.add(el);
                    report('overlay');
                }
            }

            // Paksa shadow root terbuka supaya iklan di dalamnya tetap bisa diperiksa.
            var shadowRoots = [];
            var attach = Element.prototype.attachShadow;
            if (attach) {
                Element.prototype.attachShadow = function (init) {
                    var root = attach.call(this, Object.assign({}, init, { mode: 'open' }));
                    shadowRoots.push(root);
                    root.addEventListener('error', onImageError, true);
                    new MutationObserver(schedule).observe(root, { childList: true, subtree: true });
                    return root;
                };
            }

            function positioned(el) {
                var p = getComputedStyle(el).position;
                return p === 'fixed' || p === 'absolute';
            }

            function parentOf(el) {
                return el.parentElement || (el.getRootNode && el.getRootNode().host) || null;
            }

            function holdsVideo(el, video) {
                for (var n = video; n; n = parentOf(n)) if (n === el) return true;
                return false;
            }

            // Gambar berukuran sedang yang menumpang di atas video, apa pun class dan z-index-nya.
            function cleanOverVideo(roots) {
                var video = document.querySelector('video');
                if (!video) return;
                var v = video.getBoundingClientRect();
                if (v.width < 200 || v.height < 100) return;

                roots.forEach(function (root) {
                    var media = root.querySelectorAll('img, iframe, canvas, [style*="background-image"]');
                    for (var i = 0; i < media.length; i++) {
                        var r = media[i].getBoundingClientRect();
                        var cx = r.left + r.width / 2, cy = r.top + r.height / 2;
                        if (r.width < v.width * 0.22 || r.width > v.width * 0.9 || r.height < v.height * 0.3) continue;
                        if (cx < v.left || cx > v.right || cy < v.top || cy > v.bottom) continue;

                        var target = null;
                        for (var n = media[i]; n && !holdsVideo(n, video) && !isProtected(n); n = parentOf(n)) {
                            if (positioned(n)) target = n;
                        }
                        if (target && getComputedStyle(target).display !== 'none') hide(target);
                    }
                });
            }

            // Kartu iklan interstitial dengan tombol teks "Tutup".
            function cleanCloseCards(roots) {
                roots.forEach(function (root) {
                    var nodes = root.querySelectorAll('a, button, div, span');
                    for (var i = 0; i < nodes.length && i < 3000; i++) {
                        var btn = nodes[i];
                        if (btn.firstElementChild || !/^\s*tutup\s*$/i.test(btn.textContent || '')) continue;
                        var target = null, hasMedia = false;
                        for (var n = btn; n && !isProtected(n); n = parentOf(n)) {
                            var media = n.querySelector('img, iframe, canvas, [style*="background-image"]');
                            if (media && media.getBoundingClientRect().width >= innerWidth * 0.3) hasMedia = true;
                            if (hasMedia) target = n;
                        }
                        if (target && getComputedStyle(target).display !== 'none') hide(target);
                    }
                });
            }

            // Gambar luar yang gagal dimuat (ditolak aplikasi) menandai kartu iklannya.
            function onImageError(event) {
                var img = event.target;
                if (!img || img.tagName !== 'IMG') return;
                var src = img.currentSrc || img.src;
                if (!isExternal(src) || /(^|\.)(tmdb\.org|themoviedb\.org|flagcdn\.com)/i.test(hostOf(src))) return;

                var target = null;
                for (var n = img; n && !isProtected(n); n = parentOf(n)) {
                    // Batas jumlah elemen mencegah seluruh layout player ikut tersembunyi.
                    if (n.getElementsByTagName('*').length > 60) break;
                    if (positioned(n)) target = n;
                }
                if (target) hide(target);
            }
            document.addEventListener('error', onImageError, true);

            // Iklan yang ditulis ke iframe kosong (about:blank/srcdoc) tidak selalu kena script ini.
            function cleanBlankFrames() {
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                    var f = frames[i];
                    var src = f.getAttribute('src') || '';
                    if (src && src !== 'about:blank' && !f.hasAttribute('srcdoc')) continue;
                    var doc = null;
                    try { doc = f.contentDocument; } catch (_) {}
                    if (!doc || !doc.body || doc.querySelector('video')) continue;
                    var nodes = doc.body.querySelectorAll('a, button, div, span');
                    for (var j = 0; j < nodes.length && j < 500; j++) {
                        if (!nodes[j].firstElementChild && /^\s*tutup\s*$/i.test(nodes[j].textContent || '')) {
                            if (f.style.display !== 'none') hide(f);
                            break;
                        }
                    }
                }
            }

            function clean() {
                if (!document.body) return;
                var all = document.body.getElementsByTagName('*');
                var found = [];
                for (var i = 0; i < all.length && i < 3000; i++) {
                    var el = all[i];
                    if (!isProtected(el) && isAd(el)) found.push(el);
                }
                found.forEach(hide);
                cleanOverVideo([document].concat(shadowRoots));
                cleanCloseCards([document].concat(shadowRoots));
                cleanBlankFrames();
            }

            var scheduled = false;
            function schedule() {
                if (scheduled) return;
                scheduled = true;
                setTimeout(function () { scheduled = false; clean(); }, 250);
            }

            new MutationObserver(schedule).observe(document, {
                childList: true, subtree: true, attributes: true,
                attributeFilter: ['class', 'style', 'src', 'href']
            });
            document.addEventListener('DOMContentLoaded', schedule);
            setInterval(schedule, 1500);
            schedule();
        })();
    """.trimIndent()
}
