package com.example.data.player

import android.net.Uri
import com.example.data.model.SourceAddress

object AdBlockFilter {

    private val blockedHostFragments = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "trafficjunky.net",
        "juicyads.com",
        "clickadu.com",
        "adsterra.com",
        "hilltopads.com",
        "monetag.com",
        "onclkds.com",
        "admaven.com",
        "bet365",
        "kubet",
        "8xbet",
        "shbet",
        "hi88",
        "jun88",
        "fb88",
        "w88",
        "188bet",
        "m88",
        "f8bet",
        "new88",
        "789bet",
        "vn88",
        "qh88",
        "sodo66",
        "ee88",
        "lucky88",
        "may88",
        "sin88",
        "five88",
        "zo88",
        "hitclub",
        "sunwin",
        "go88",
        "b52",
        "rikvip",
        "histats.com",
        "pushwoosh.com",
        "onesignal.com",
        "mgid.com",
        "taboola.com",
        "outbrain.com",
        "revcontent.com",
        "yandex.ru/ads",
        "adnxs.com",
        "syndication.realsrv",
        "shorte.st",
        "adf.ly",
        "linkvertise",
        "acint.net",
        "betting",
        "excavatenearbywand",
        "shopee.vn",
        "s.shopee.vn",
        "shope.ee",
        "shp.ee",
        "shopee.co",
        "shopee.com",
        "vt.tiktok.com",
        "vm.tiktok.com",
        "shop.tiktok.com",
        "tiktokshop",
        "affiliate.tiktok",
        "www.tiktok.com",
        "m.tiktok.com",
        "lazada.vn",
        "s.lazada.vn",
        "c.lazada.vn",
        "lzd.co",
        "tiki.vn",
        "ti.ki",
        "accesstrade",
        "masoffer",
        "ecomobi",
        "adpia",
        "invol.co",
        "skimresources"
    )

    private val blockedSchemes = listOf(
        "intent://",
        "market://",
        "tel:",
        "sms:",
        "mailto:",
        "tg://",
        "shopee://",
        "lazada://",
        "snssdk",
        "tiktok://",
        "fb://",
        "zalo://"
    )

    private val blockedPathKeywords = listOf(
        "/popunder",
        "/popup",
        "/banner-ad",
        "/vast.xml",
        "/preroll",
        "advert",
        "sponsor-ad",
        "floating-ad",
        "catfish",
        "ad_script",
        "adblock-detect",
        "/on.js"
    )

    private val trustedPlayerHostHints = listOf(
        "hoathinh3d",
        "hh3d",
        "ok.ru",
        "vk.com",
        "dailymotion",
        "streamtape",
        "dood",
        "mixdrop",
        "filemoon",
        "hydrax",
        "abyss",
        "bunnycdn",
        "b-cdn.net",
        "cloudflare",
        "m3u8",
        "googlevideo",
        "tiktokcdn",
        "fbcdn",
        "jwplayer",
        "hls.js",
        "plyr",
        "vidplay",
        "player",
        "embed"
    )

    private val allowedAuthHosts = listOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "oauth2.googleapis.com",
        "myaccount.google.com",
        "www.google.com",
        "google.com",
        "gstatic.com",
        "googleusercontent.com",
        "gvt1.com",
        "googleapis.com"
    )

    // After the last verification step Google also signs in on the user's country address, such as
    // accounts.google.com.vn. Stopping that step leaves its page spinning forever.
    private val googleCountryAccounts = Regex("""https://accounts\.google\.(com?\.)?[a-z]{2}([/?#].*)?""")

    fun isAdRequest(url: String): Boolean {
        val lower = url.lowercase().trim()
        if (blockedSchemes.any { lower.startsWith(it) }) {
            return true
        }
        // Match only the part of the address a name belongs to. Video links carry random ids, and short
        // names like "b52" or "m88" turn up inside them by chance.
        val uri = runCatching { Uri.parse(lower) }.getOrNull() ?: return false
        val host = uri.host.orEmpty()
        val path = uri.path.orEmpty()
        if (blockedHostFragments.any { if (it.contains('/')) (host + path).contains(it) else host.contains(it) }) {
            return true
        }
        if (blockedPathKeywords.any { path.contains(it) }) {
            return true
        }
        return false
    }

    fun isBlockedAuthNavigation(targetUrl: String, activeOrigin: String): Boolean {
        val lower = targetUrl.lowercase().trim()
        if (lower == "about:blank" || lower.startsWith("blob:") || lower.startsWith("data:")) {
            return false
        }
        if (isAdRequest(targetUrl)) return true
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return true

        val targetHost = runCatching { Uri.parse(targetUrl).host?.lowercase().orEmpty() }.getOrDefault("")
        if (targetHost.isBlank()) return true

        val activeHost = runCatching { Uri.parse(activeOrigin).host?.lowercase().orEmpty() }.getOrDefault("")
        val isSource = activeHost.isNotBlank() &&
            (targetHost.endsWith(".$activeHost") || SourceAddress.isSameSite(targetUrl, activeOrigin))
        if (isSource) {
            return false
        }
        val isGoogleAuthHost = allowedAuthHosts.any { allowed ->
            targetHost == allowed || targetHost.endsWith(".$allowed")
        }
        return !isGoogleAuthHost && !googleCountryAccounts.matches(lower)
    }

    fun shouldBlockNavigation(targetUrl: String, sourceHost: String, extraAllowedHosts: Set<String>): Boolean {
        val lower = targetUrl.lowercase()
        if (lower == "about:blank" || lower.startsWith("blob:") || lower.startsWith("data:")) {
            return false
        }
        if (isAdRequest(targetUrl)) return true
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return true

        val targetHost = runCatching { Uri.parse(targetUrl).host?.lowercase().orEmpty() }.getOrDefault("")
        if (targetHost.isBlank()) return true
        if (sourceHost.isNotBlank() && (targetHost == sourceHost || targetHost.endsWith(".$sourceHost"))) {
            return false
        }
        if (extraAllowedHosts.any { allowed ->
                val a = allowed.lowercase()
                targetHost == a || targetHost.endsWith(".$a")
            }
        ) {
            return false
        }
        if (trustedPlayerHostHints.any { targetHost.contains(it) }) {
            return false
        }
        return true
    }

    const val COSMETIC_AD_BLOCK_JS: String = """
        (function() {
            try {
                window.open = function() { return null; };
                window.alert = function() {};
                window.confirm = function() { return false; };
                window.ojfgltnv = function() {};
                var blockedHints = ['shopee', 'shope.ee', 'shp.ee', 'tiktok', 'lazada', 'lzd.co', 'excavatenearbywand', 'accesstrade', 'masoffer', 'ecomobi'];
                function isBlockedHref(href) {
                    if (!href) return false;
                    var lower = ('' + href).toLowerCase();
                    for (var i = 0; i < blockedHints.length; i++) {
                        if (lower.indexOf(blockedHints[i]) !== -1) return true;
                    }
                    return false;
                }
                if (!window.__hh3dAdGuardInstalled) {
                    window.__hh3dAdGuardInstalled = true;
                    document.addEventListener('click', function(ev) {
                        var el = ev.target;
                        while (el && el.tagName && el.tagName.toLowerCase() !== 'a') {
                            el = el.parentElement;
                        }
                        if (el && isBlockedHref(el.getAttribute('href') || el.href)) {
                            ev.preventDefault();
                            ev.stopPropagation();
                            ev.stopImmediatePropagation();
                            return false;
                        }
                    }, true);
                }
                var selectors = [
                    '.catfish', '#catfish', '.ads', '.ad-banner', '.popup', '#popup',
                    '.banner-ads', '.ads-wrapper', '.floating-ad', '.ad-container',
                    '.adv', '.quang-cao', '[id*="ads"]', '[class*="catfish"]',
                    '[class*="popunder"]', 'a[target="_blank"][rel*="nofollow"]',
                    'a[href*="shopee"]', 'a[href*="shope.ee"]', 'a[href*="tiktok"]', 'a[href*="lazada"]',
                    'iframe[src*="ads"]', 'iframe[src*="doubleclick"]', 'script[src*="excavatenearbywand"]',
                    'div[style*="z-index: 99999"]', 'div[style*="z-index:99999"]',
                    'div[style*="z-index: 2147483647"]', 'div[style*="z-index:2147483647"]'
                ];
                var player = '#halim-player-wrapper, #ajax-player-hh3d';
                function hideAds() {
                    selectors.forEach(function(sel) {
                        document.querySelectorAll(sel).forEach(function(el) {
                            // The page raises the player with the same z-index that overlays use.
                            var isPlayer = el.matches(player) || el.querySelector(player);
                            if (!isPlayer && !el.querySelector('video') && el.tagName.toLowerCase() !== 'video') {
                                el.style.setProperty('display', 'none', 'important');
                                el.style.setProperty('visibility', 'hidden', 'important');
                                el.style.setProperty('pointer-events', 'none', 'important');
                            }
                        });
                    });
                }
                hideAds();
                if (!window.__hh3dAdInterval) {
                    window.__hh3dAdInterval = setInterval(hideAds, 1000);
                }
            } catch(e) {}
        })();
    """

    fun isWatchPageUrl(url: String, sourceOrigin: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        val isSource = host.contains("hoathinh3d") || host.contains("hh3d") || SourceAddress.isSameSite(url, sourceOrigin)
        val isDedicatedEmbed = path.contains("/embed/") || path.contains("/player/")
        return isSource && !isDedicatedEmbed
    }

    const val EMBED_FULLBLEED_CSS_JS: String = """
        (function() {
            try {
                var styleId = 'hh3d-embed-fullbleed-style';
                var css = 'html, body { background: #000000 !important; margin: 0 !important; padding: 0 !important; width: 100% !important; height: 100% !important; overflow: hidden !important; }' +
                          'video, iframe { max-width: 100vw !important; max-height: 100vh !important; border: 0 !important; }' +
                          'video { object-fit: contain !important; background: #000000 !important; }';
                var styleEl = document.getElementById(styleId);
                if (!styleEl) {
                    styleEl = document.createElement('style');
                    styleEl.id = styleId;
                    (document.head || document.documentElement).appendChild(styleEl);
                }
                styleEl.textContent = css;
            } catch(e) {}
        })();
    """

    const val PLAYER_ISOLATION_PREHIDE_JS: String = """
        (function() {
            try {
                var styleId = 'hh3d-player-isolation-style';
                var css =
                    'html, body { background: #000000 !important; margin: 0 !important; padding: 0 !important; width: 100vw !important; height: 100vh !important; overflow: hidden !important; }' +
                    'header, #header, .header, nav, .navbar, .halim-header, .site-header, .top-bar, .topbar, ' +
                    '.notice, .site-notice, .announcement, .alert, .marquee, .breadcrumb, .halim-breadcrumb, ' +
                    '#snow, .snow, .snowflake, .snowflakes, canvas.snow, ' +
                    '#sidebar, .sidebar, aside, footer, .footer, #footer, ' +
                    '.halim-list-eps, .list-episode, .episode-list, .halim-server, .nav-tabs, ' +
                    '.movie-info, .info-movie, .info-hero, .entry-content, .section-bar, ' +
                    '#halim-carousel-related, .related-movies, #comments, .comments-area, ' +
                    '.hh3d-floating-chat, .chat-widget, .halim-player-tools, .player-tools, ' +
                    '.halim-player-controls, .halim-controls-more-sheet, ' +
                    '.box-player-notice, .server-list, .halim-watch-info { ' +
                    '  display: none !important; visibility: hidden !important; height: 0 !important; max-height: 0 !important; opacity: 0 !important; pointer-events: none !important; ' +
                    '}' +
                    '#halim-player-wrapper, .halim-player-wrapper, .halim-player-box, #player-wrapper, #halim-player, .player-wrapper, .video-player { ' +
                    '  visibility: visible !important; opacity: 1 !important; ' +
                    '}';
                var styleEl = document.getElementById(styleId);
                if (!styleEl) {
                    styleEl = document.createElement('style');
                    styleEl.id = styleId;
                    (document.head || document.documentElement).appendChild(styleEl);
                }
                styleEl.textContent = css;
            } catch(e) {}
        })();
    """

    const val PLAYER_ISOLATION_JS: String = """
        (function() {
            try {
                function isBlockedMediaSrc(src) {
                    if (!src) return false;
                    // Without the query: embed links carry random tokens that can contain "ads".
                    var s = ('' + src).toLowerCase().split('?')[0];
                    var bad = ['doubleclick', 'googlesyndication', 'facebook', 'google.com/recaptcha', 'recaptcha', 'shopee', 'shope.ee', 'tiktok', 'lazada', 'histats', 'ads', 'adservice'];
                    for (var i = 0; i < bad.length; i++) {
                        if (s.indexOf(bad[i]) !== -1) return true;
                    }
                    return false;
                }

                function hasPlayableContent(el) {
                    if (!el) return false;
                    if (el.querySelector('video, .jwplayer, .artplayer-app, .plyr, .video-js')) return true;
                    var iframes = el.querySelectorAll('iframe');
                    for (var i = 0; i < iframes.length; i++) {
                        var src = iframes[i].getAttribute('src') || iframes[i].getAttribute('data-src') || '';
                        if (!isBlockedMediaSrc(src)) return true;
                    }
                    var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                    return rect && rect.height >= 120 && rect.width >= 200;
                }

                function findPlayerContainer() {
                    // The page empties this box while it changes server, so it stays the target even then.
                    var host = document.querySelector('#ajax-player-hh3d');
                    if (host) return host;
                    var selectors = [
                        '#halim-player-wrapper',
                        '.halim-player-wrapper',
                        '.halim-player-box',
                        '#player-wrapper',
                        '#halim-player',
                        '.player-wrapper',
                        '.video-player',
                        '#player',
                        '.embed-responsive'
                    ];
                    for (var i = 0; i < selectors.length; i++) {
                        var el = document.querySelector(selectors[i]);
                        if (el && hasPlayableContent(el)) {
                            return el;
                        }
                    }

                    var videos = document.querySelectorAll('video');
                    for (var v = 0; v < videos.length; v++) {
                        var vid = videos[v];
                        var p = vid.closest('#halim-player-wrapper, .halim-player-wrapper, #player-wrapper, .embed-responsive, .jwplayer, .artplayer-app, .plyr, .video-js, .player-wrapper') || vid;
                        return p;
                    }

                    var iframes = document.querySelectorAll('iframe');
                    for (var f = 0; f < iframes.length; f++) {
                        var ifr = iframes[f];
                        var src = ifr.getAttribute('src') || ifr.getAttribute('data-src') || '';
                        if (isBlockedMediaSrc(src)) continue;
                        var rect = ifr.getBoundingClientRect ? ifr.getBoundingClientRect() : null;
                        if (!rect || (rect.width >= 160 && rect.height >= 90) || src.length > 0) {
                            return ifr.closest('#halim-player-wrapper, .halim-player-wrapper, #player-wrapper, .embed-responsive') || ifr;
                        }
                    }
                    return null;
                }

                function isolateNow() {
                    var target = findPlayerContainer();
                    if (!target) return 'PENDING';

                    var keepSet = [];
                    var cur = target;
                    while (cur && cur !== document.documentElement) {
                        keepSet.push(cur);
                        if (cur !== target && cur !== document.body && cur.style) {
                            cur.style.setProperty('transform', 'none', 'important');
                            cur.style.setProperty('filter', 'none', 'important');
                            cur.style.setProperty('clip-path', 'none', 'important');
                            cur.style.setProperty('overflow', 'visible', 'important');
                            cur.style.setProperty('visibility', 'visible', 'important');
                            cur.style.setProperty('opacity', '1', 'important');
                            cur.style.setProperty('display', 'block', 'important');
                        }
                        cur = cur.parentElement;
                    }

                    for (var k = 0; k < keepSet.length; k++) {
                        var parent = keepSet[k].parentElement;
                        if (!parent || parent === document.documentElement) continue;
                        var children = parent.children;
                        for (var c = 0; c < children.length; c++) {
                            var ch = children[c];
                            if (keepSet.indexOf(ch) !== -1) continue;
                            var tag = (ch.tagName || '').toLowerCase();
                            if (tag === 'style' || tag === 'script' || tag === 'link') continue;
                            ch.style.setProperty('display', 'none', 'important');
                            ch.style.setProperty('visibility', 'hidden', 'important');
                            ch.style.setProperty('pointer-events', 'none', 'important');
                        }
                    }

                    var ts = target.style;
                    ts.setProperty('display', 'block', 'important');
                    ts.setProperty('visibility', 'visible', 'important');
                    ts.setProperty('opacity', '1', 'important');
                    ts.setProperty('position', 'fixed', 'important');
                    ts.setProperty('top', '0', 'important');
                    ts.setProperty('left', '0', 'important');
                    ts.setProperty('right', '0', 'important');
                    ts.setProperty('bottom', '0', 'important');
                    ts.setProperty('width', '100vw', 'important');
                    ts.setProperty('height', '100vh', 'important');
                    ts.setProperty('min-width', '100vw', 'important');
                    ts.setProperty('min-height', '100vh', 'important');
                    ts.setProperty('max-width', '100vw', 'important');
                    ts.setProperty('max-height', '100vh', 'important');
                    ts.setProperty('margin', '0', 'important');
                    ts.setProperty('padding', '0', 'important');
                    ts.setProperty('border', '0', 'important');
                    ts.setProperty('background', '#000000', 'important');
                    ts.setProperty('z-index', '2147483640', 'important');
                    ts.setProperty('overflow', 'hidden', 'important');

                    var mediaNodes = target.querySelectorAll('iframe, video, .jwplayer, .artplayer-app, .plyr, .video-js, .embed-responsive-item');
                    for (var m = 0; m < mediaNodes.length; m++) {
                        var mn = mediaNodes[m];
                        // Sized to the screen: the page's own box keeps 16:9 and would cut off the subtitles.
                        mn.style.setProperty('position', 'fixed', 'important');
                        mn.style.setProperty('width', '100vw', 'important');
                        mn.style.setProperty('height', '100vh', 'important');
                        mn.style.setProperty('max-width', '100vw', 'important');
                        mn.style.setProperty('max-height', '100vh', 'important');
                        mn.style.setProperty('top', '0', 'important');
                        mn.style.setProperty('left', '0', 'important');
                        mn.style.setProperty('margin', '0', 'important');
                        mn.style.setProperty('border', '0', 'important');
                        if ((mn.tagName || '').toLowerCase() === 'video') {
                            mn.style.setProperty('object-fit', 'contain', 'important');
                            mn.style.setProperty('background', '#000000', 'important');
                        }
                    }

                    if ((target.tagName || '').toLowerCase() === 'video') {
                        ts.setProperty('object-fit', 'contain', 'important');
                    }

                    if (document.documentElement) {
                        document.documentElement.style.setProperty('overflow', 'hidden', 'important');
                        document.documentElement.style.setProperty('background', '#000000', 'important');
                    }
                    if (document.body) {
                        document.body.style.setProperty('overflow', 'hidden', 'important');
                        document.body.style.setProperty('margin', '0', 'important');
                        document.body.style.setProperty('padding', '0', 'important');
                        document.body.style.setProperty('background', '#000000', 'important');
                    }
                    return 'ISOLATED';
                }

                if (!window.__hh3dIsolateObserver && typeof MutationObserver !== 'undefined' && document.documentElement) {
                    window.__hh3dIsolateObserver = new MutationObserver(function() {
                        isolateNow();
                    });
                    window.__hh3dIsolateObserver.observe(document.documentElement, { childList: true, subtree: true });
                }

                return isolateNow();
            } catch(e) {
                return 'ERROR';
            }
        })();
    """
}

