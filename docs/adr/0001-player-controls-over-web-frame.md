# Player controls sit on top of the isolated web frame

The source page builds its player in JavaScript, so playback stays inside an isolated WebView and the app draws its own controls over it (seek, resume, auto-next, skip intro, speed, lock). We rejected extracting the stream into ExoPlayer because it breaks whenever the site changes and would mean working around the site's stream protection. ExoPlayer remains only for direct links the page exposes openly.
