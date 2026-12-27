package com.example.data.player

/** Runs at document start in every frame of the watch page and talks to [WebPlayerController]. */
object WebPlayerScript {

    const val CHANNEL = "hh3dPlayer"

    const val SOURCE: String = """
        (function() {
            if (window.__hh3dBridge || !window.$CHANNEL) return;
            window.__hh3dBridge = true;
            var frame = Math.random().toString(36).slice(2);
            var video = null, fresh = false, lastSent = 0, lastServers = '';
            // The app moves to the next episode itself, so its list and history stay in step.
            if (window === window.top) {
                try { localStorage.setItem('halim_auto_next_episode', 'false'); } catch (e) {}
            }

            function report(force) {
                if (!video) return;
                var now = Date.now();
                if (!force && now - lastSent < 450) return;
                lastSent = now;
                $CHANNEL.postMessage(JSON.stringify({
                    type: 'video', frame: frame, fresh: fresh, rate: video.playbackRate,
                    position: video.currentTime, duration: isFinite(video.duration) ? video.duration : 0,
                    paused: video.paused, ended: video.ended,
                    buffering: !video.paused && !video.ended && video.readyState < 3
                }));
                fresh = false;
            }
            function find() {
                var best = null, size = 0, all = document.querySelectorAll('video');
                for (var i = 0; i < all.length; i++) {
                    var area = all[i].clientWidth * all[i].clientHeight;
                    if (isFinite(all[i].duration) && all[i].duration > 0 && area >= size) { best = all[i]; size = area; }
                }
                if (best && best !== video) {
                    video = best;
                    fresh = true;
                    ['play', 'playing', 'pause', 'seeking', 'seeked', 'waiting', 'ended', 'durationchange'].forEach(function(name) {
                        best.addEventListener(name, function() { if (video === best) report(true); });
                    });
                    report(true);
                }
            }
            function servers() {
                if (window !== window.top) return;
                var items = [], all = document.querySelectorAll('#halim-ajax-list-server .get-eps, #halim-ajax-list-server .play-listsv');
                for (var i = 0; i < all.length; i++) {
                    if (all[i].id) items.push({ id: all[i].id, label: all[i].textContent });
                }
                var text = JSON.stringify(items);
                if (items.length && text !== lastServers) {
                    lastServers = text;
                    $CHANNEL.postMessage(JSON.stringify({ type: 'servers', items: items }));
                }
            }
            function takeOver() {
                video.controls = false;
                if (document.getElementById('hh3d-app-controls')) return;
                var style = document.createElement('style');
                style.id = 'hh3d-app-controls';
                style.textContent = '.jw-controls, .jw-title, .jw-nextup-container, .hh3d-topbar { display: none !important; }';
                (document.head || document.documentElement).appendChild(style);
            }
            $CHANNEL.onmessage = function(event) {
                var message = JSON.parse(event.data);
                if (message.cmd === 'server') {
                    var button = document.getElementById(message.value);
                    if (button) button.click();
                    return;
                }
                if (!video) return;
                if (message.cmd === 'takeover') takeOver();
                if (message.cmd === 'play') { var started = video.play(); if (started) started.catch(function() {}); }
                if (message.cmd === 'pause') video.pause();
                if (message.cmd === 'seek') video.currentTime = message.value;
                if (message.cmd === 'rate') video.playbackRate = message.value;
                report(true);
            };
            setInterval(function() { find(); servers(); report(false); }, 500);
        })();
    """
}
