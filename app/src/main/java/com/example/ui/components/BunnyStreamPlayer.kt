package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.appendBunnyStartTime
import java.util.Locale

/**
 * Controller wired to Bunny Stream's official Player.js iframe API inside WebView.
 */
class BunnyStreamController {
    private var webView: WebView? = null
    private var reloadHandler: (() -> Unit)? = null

    internal fun attach(view: WebView, onReload: () -> Unit) {
        webView = view
        reloadHandler = onReload
    }

    internal fun detach(view: WebView) {
        if (webView === view) {
            webView = null
            reloadHandler = null
        }
    }

    private fun eval(script: String) {
        val view = webView ?: return
        view.post {
            try {
                view.evaluateJavascript(script, null)
            } catch (_: Exception) {
                // Ignore if WebView was disposed during a rapid screen exit
            }
        }
    }

    fun play() = eval("window.flixoraPlayer && window.flixoraPlayer.play();")
    fun pause() = eval("window.flixoraPlayer && window.flixoraPlayer.pause();")
    fun togglePlay() = eval("window.flixoraPlayer && window.flixoraPlayer.togglePlay();")
    fun seekTo(seconds: Double) {
        val safe = seconds.coerceAtLeast(0.0)
        eval(String.format(Locale.US, "window.flixoraPlayer && window.flixoraPlayer.seekTo(%.3f);", safe))
    }

    fun seekBy(deltaSeconds: Double) {
        eval(String.format(Locale.US, "window.flixoraPlayer && window.flixoraPlayer.seekBy(%.3f);", deltaSeconds))
    }

    fun setVolume(percent: Int) {
        val safe = percent.coerceIn(0, 100)
        eval("window.flixoraPlayer && window.flixoraPlayer.setVolume($safe);")
    }

    fun setMuted(muted: Boolean) = eval("window.flixoraPlayer && window.flixoraPlayer.setMuted($muted);")
    fun setLoop(loop: Boolean) = eval("window.flixoraPlayer && window.flixoraPlayer.setLoop($loop);")
    fun setPlaybackRate(rate: Float) {
        val safe = rate.coerceIn(0.25f, 4.0f)
        eval(String.format(Locale.US, "window.flixoraPlayer && window.flixoraPlayer.setPlaybackRate(%.2f);", safe))
    }

    fun syncState() = eval("window.flixoraPlayer && window.flixoraPlayer.syncState();")
    fun reload() {
        reloadHandler?.invoke()
    }
}

private class BunnyJsBridge(
    private val onReady: () -> Unit,
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onEnded: () -> Unit,
    private val onTimeUpdate: (seconds: Double, duration: Double) -> Unit,
    private val onProgress: (percent: Float) -> Unit,
    private val onVolumeChange: (volume: Int, muted: Boolean) -> Unit,
    private val onError: (message: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onReady() {
        mainHandler.post(onReady)
    }

    @JavascriptInterface
    fun onPlay() {
        mainHandler.post(onPlay)
    }

    @JavascriptInterface
    fun onPause() {
        mainHandler.post(onPause)
    }

    @JavascriptInterface
    fun onEnded() {
        mainHandler.post(onEnded)
    }

    @JavascriptInterface
    fun onTimeUpdate(seconds: Double, duration: Double) {
        mainHandler.post {
            val safeSec = if (seconds.isFinite() && seconds >= 0.0) seconds else 0.0
            val safeDur = if (duration.isFinite() && duration >= 0.0) duration else 0.0
            onTimeUpdate(safeSec, safeDur)
        }
    }

    @JavascriptInterface
    fun onProgress(percent: Double) {
        mainHandler.post {
            val safePct = if (percent.isFinite()) percent.toFloat().coerceIn(0f, 100f) else 0f
            onProgress(safePct)
        }
    }

    @JavascriptInterface
    fun onVolumeChange(volume: Double, muted: Boolean) {
        mainHandler.post {
            val normalized = when {
                !volume.isFinite() -> 100
                volume > 0.0 && volume < 1.0 -> (volume * 100.0).toInt()
                else -> volume.toInt()
            }.coerceIn(0, 100)
            onVolumeChange(normalized, muted)
        }
    }

    @JavascriptInterface
    fun onError(message: String?) {
        mainHandler.post {
            onError(message?.takeIf { it.isNotBlank() } ?: "Unable to play this Bunny Stream video.")
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BunnyStreamWebPlayer(
    embedUrl: String,
    startPositionMs: Long,
    reloadToken: Int,
    controller: BunnyStreamController,
    onStateUpdate: ((PlayerControlState) -> PlayerControlState) -> Unit,
    onLoadError: (String) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnStateUpdate by rememberUpdatedState(onStateUpdate)
    val currentOnLoadError by rememberUpdatedState(onLoadError)
    val currentOnShowCustomView by rememberUpdatedState(onShowCustomView)
    val currentOnHideCustomView by rememberUpdatedState(onHideCustomView)

    val finalUrl = remember(embedUrl, startPositionMs, reloadToken) {
        appendBunnyStartTime(embedUrl, startPositionMs)
    }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                allowFileAccess = false
                allowContentAccess = false
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            addJavascriptInterface(
                BunnyJsBridge(
                    onReady = {
                        currentOnStateUpdate { prev ->
                            prev.copy(isReady = true, isBuffering = false)
                        }
                    },
                    onPlay = {
                        currentOnStateUpdate { prev ->
                            prev.copy(isReady = true, isPlaying = true, isBuffering = false)
                        }
                    },
                    onPause = {
                        currentOnStateUpdate { prev ->
                            prev.copy(isPlaying = false, isBuffering = false)
                        }
                    },
                    onEnded = {
                        currentOnStateUpdate { prev ->
                            prev.copy(
                                isPlaying = false,
                                isBuffering = false,
                                currentTimeSec = if (prev.durationSec > 0.0) prev.durationSec else prev.currentTimeSec
                            )
                        }
                    },
                    onTimeUpdate = { sec, dur ->
                        currentOnStateUpdate { prev ->
                            prev.copy(
                                isReady = true,
                                isBuffering = false,
                                currentTimeSec = sec,
                                durationSec = if (dur > 0.0) dur else prev.durationSec
                            )
                        }
                    },
                    onProgress = { pct ->
                        currentOnStateUpdate { prev ->
                            prev.copy(bufferedPercent = pct)
                        }
                    },
                    onVolumeChange = { vol, muted ->
                        currentOnStateUpdate { prev ->
                            prev.copy(volume = vol, isMuted = muted)
                        }
                    },
                    onError = { msg ->
                        currentOnStateUpdate { prev -> prev.copy(isBuffering = false) }
                        currentOnLoadError(msg)
                    }
                ),
                "FlixoraPlayerBridge"
            )
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url ?: return true
                    val scheme = target.scheme?.lowercase(Locale.US) ?: ""
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                    currentOnStateUpdate { prev -> prev.copy(isBuffering = true) }
                }

                override fun onPageFinished(view: WebView?, pageUrl: String?) {
                    // Let player.js clear isReady; still trigger initialization retry if needed
                    view?.evaluateJavascript("window.flixoraInit && window.flixoraInit();", null)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        currentOnStateUpdate { prev -> prev.copy(isBuffering = false) }
                        currentOnLoadError("Could not load this Bunny Stream video. Please retry or check your connection.")
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        currentOnShowCustomView(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    currentOnHideCustomView()
                }
            }
        }
    }

    val loadStream: () -> Unit = remember(webView, finalUrl, context) {
        {
            currentOnStateUpdate {
                it.copy(
                    isReady = false,
                    isBuffering = true,
                    isPlaying = false,
                    bufferedPercent = 0f
                )
            }
            val safeSrc = sanitizeBunnyIframeUrl(finalUrl)
            if (safeSrc == null) {
                currentOnStateUpdate { it.copy(isBuffering = false) }
                currentOnLoadError("Invalid Bunny Stream URL.")
            } else {
                val appOrigin = "https://${context.packageName}"
                val html = buildBunnyStreamPlayerHtml(safeSrc)
                webView.loadDataWithBaseURL("$appOrigin/", html, "text/html", "UTF-8", null)
            }
        }
    }

    DisposableEffect(webView, controller, loadStream) {
        controller.attach(webView, loadStream)
        onDispose {
            controller.detach(webView)
        }
    }

    LaunchedEffect(webView, finalUrl) {
        loadStream()
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
            .fillMaxSize()
            .testTag("bunny_stream_player")
    )
}

private fun sanitizeBunnyIframeUrl(url: String): String? {
    return try {
        val parsed = Uri.parse(url.trim())
        val scheme = parsed.scheme?.lowercase(Locale.US) ?: return null
        val host = parsed.host?.lowercase(Locale.US) ?: return null
        if (scheme != "https" && scheme != "http") return null
        if (host != "player.mediadelivery.net" && host != "iframe.mediadelivery.net") return null
        url.trim()
    } catch (_: Exception) {
        null
    }
}

private fun escapeHtmlAttr(value: String): String {
    return value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}

/**
 * Loads Bunny Stream inside an iframe wrapped with Bunny's official Player.js SDK
 * (`https://assets.mediadelivery.net/playerjs/playerjs-latest.min.js`).
 */
private fun buildBunnyStreamPlayerHtml(embedUrl: String): String {
    val safeSrc = escapeHtmlAttr(embedUrl)
    return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
            html, body { width: 100%; height: 100%; background: #000; overflow: hidden; }
            iframe {
              position: fixed;
              inset: 0;
              width: 100%;
              height: 100%;
              border: 0;
              background: #000;
            }
          </style>
        </head>
        <body>
          <iframe
            id="bunny-stream-iframe"
            src="$safeSrc"
            loading="eager"
            referrerpolicy="strict-origin-when-cross-origin"
            allow="accelerometer; gyroscope; autoplay; encrypted-media; picture-in-picture; fullscreen"
            allowfullscreen>
          </iframe>
          <script>
            (function() {
              var bridge = window.FlixoraPlayerBridge;
              var iframe = document.getElementById('bunny-stream-iframe');
              var player = null;
              var ready = false;
              var initialized = false;
              var initAttempts = 0;
              var queue = [];
              var state = {
                paused: true,
                currentTime: 0,
                duration: 0,
                volume: 100,
                muted: false,
                rate: 1.0,
                loop: false
              };

              function safeCall(fn) {
                try { fn(); } catch (e) {}
              }

              function notifyTime() {
                if (bridge) safeCall(function() { bridge.onTimeUpdate(state.currentTime || 0, state.duration || 0); });
              }

              function notifyVolume() {
                if (bridge) safeCall(function() { bridge.onVolumeChange(state.volume, !!state.muted); });
              }

              function runOrQueue(fn) {
                if (player && ready) {
                  safeCall(fn);
                } else {
                  queue.push(fn);
                }
              }

              function flushQueue() {
                while (queue.length > 0) {
                  var fn = queue.shift();
                  safeCall(fn);
                }
              }

              function syncState() {
                if (!player || !ready) return;
                safeCall(function() {
                  player.getCurrentTime(function(v) {
                    if (typeof v === 'number' && isFinite(v) && v >= 0) {
                      state.currentTime = v;
                      notifyTime();
                    }
                  });
                });
                safeCall(function() {
                  player.getDuration(function(v) {
                    if (typeof v === 'number' && isFinite(v) && v > 0) {
                      state.duration = v;
                      notifyTime();
                    }
                  });
                });
                safeCall(function() {
                  player.getPaused(function(p) {
                    state.paused = !!p;
                    if (bridge) {
                      if (p) bridge.onPause(); else bridge.onPlay();
                    }
                  });
                });
                safeCall(function() {
                  player.getVolume(function(vol) {
                    if (typeof vol === 'number' && isFinite(vol)) {
                      state.volume = (vol > 0 && vol < 1) ? Math.round(vol * 100) : Math.round(vol);
                      notifyVolume();
                    }
                  });
                });
                safeCall(function() {
                  player.getMuted(function(m) {
                    state.muted = !!m;
                    notifyVolume();
                  });
                });
              }

              window.flixoraInit = function() {
                if (initialized) return;
                if (typeof window.playerjs === 'undefined' || !window.playerjs.Player) {
                  initAttempts++;
                  if (initAttempts < 40) {
                    setTimeout(window.flixoraInit, 250);
                  } else if (bridge) {
                    safeCall(function() { bridge.onReady(); });
                  }
                  return;
                }
                initialized = true;
                try {
                  player = new window.playerjs.Player(iframe);
                  player.on('ready', function() {
                    ready = true;
                    if (bridge) safeCall(function() { bridge.onReady(); });
                    flushQueue();
                    syncState();
                  });
                  player.on('play', function() {
                    state.paused = false;
                    if (bridge) safeCall(function() { bridge.onPlay(); });
                  });
                  player.on('pause', function() {
                    state.paused = true;
                    if (bridge) safeCall(function() { bridge.onPause(); });
                  });
                  player.on('ended', function() {
                    state.paused = true;
                    if (bridge) safeCall(function() { bridge.onEnded(); });
                  });
                  player.on('timeupdate', function(data) {
                    if (data) {
                      if (typeof data.seconds === 'number' && isFinite(data.seconds)) state.currentTime = data.seconds;
                      if (typeof data.duration === 'number' && isFinite(data.duration) && data.duration > 0) state.duration = data.duration;
                      notifyTime();
                    }
                  });
                  player.on('progress', function(data) {
                    if (data && bridge) {
                      var pct = typeof data.percent === 'number'
                        ? (data.percent <= 1 ? data.percent * 100 : data.percent)
                        : 0;
                      safeCall(function() { bridge.onProgress(pct); });
                    }
                  });
                  player.on('seeked', function() {
                    syncState();
                  });
                  player.on('error', function(err) {
                    if (bridge) {
                      var msg = (err && (err.message || err.msg)) ? (err.message || err.msg) : 'Playback error occurred.';
                      safeCall(function() { bridge.onError(String(msg)); });
                    }
                  });

                  // Fallback ready guard in case ready fired before listener attached
                  setTimeout(function() {
                    if (!ready && player) {
                      ready = true;
                      if (bridge) safeCall(function() { bridge.onReady(); });
                      flushQueue();
                      syncState();
                    }
                  }, 4500);
                } catch (e) {
                  if (bridge) safeCall(function() { bridge.onError('Failed to connect to Bunny Stream player.'); });
                }
              };

              window.flixoraOnScriptError = function() {
                if (bridge) safeCall(function() { bridge.onReady(); });
              };

              window.flixoraPlayer = {
                play: function() {
                  runOrQueue(function() { player.play(); state.paused = false; });
                },
                pause: function() {
                  runOrQueue(function() { player.pause(); state.paused = true; });
                },
                togglePlay: function() {
                  runOrQueue(function() {
                    player.getPaused(function(isPaused) {
                      if (isPaused) {
                        player.play();
                        state.paused = false;
                      } else {
                        player.pause();
                        state.paused = true;
                      }
                    });
                  });
                },
                seekTo: function(seconds) {
                  runOrQueue(function() {
                    var target = Math.max(0, Number(seconds) || 0);
                    if (state.duration > 0) target = Math.min(target, state.duration);
                    state.currentTime = target;
                    player.setCurrentTime(target);
                    notifyTime();
                  });
                },
                seekBy: function(delta) {
                  runOrQueue(function() {
                    var d = Number(delta) || 0;
                    player.getCurrentTime(function(curr) {
                      var base = (typeof curr === 'number' && isFinite(curr)) ? curr : state.currentTime;
                      var target = Math.max(0, base + d);
                      if (state.duration > 0) target = Math.min(target, state.duration);
                      state.currentTime = target;
                      player.setCurrentTime(target);
                      notifyTime();
                    });
                  });
                },
                setVolume: function(percent) {
                  runOrQueue(function() {
                    var v = Math.max(0, Math.min(100, Math.round(Number(percent) || 0)));
                    state.volume = v;
                    if (v === 0) {
                      state.muted = true;
                      player.mute();
                    } else {
                      state.muted = false;
                      player.unmute();
                      player.setVolume(v);
                    }
                    notifyVolume();
                  });
                },
                setMuted: function(muted) {
                  runOrQueue(function() {
                    state.muted = !!muted;
                    if (state.muted) player.mute(); else player.unmute();
                    notifyVolume();
                  });
                },
                setLoop: function(loop) {
                  runOrQueue(function() {
                    state.loop = !!loop;
                    if (typeof player.setLoop === 'function') {
                      player.setLoop(state.loop);
                    } else if (typeof player.send === 'function') {
                      player.send({ method: 'setLoop', value: state.loop });
                    }
                  });
                },
                setPlaybackRate: function(rate) {
                  runOrQueue(function() {
                    var r = Math.max(0.25, Math.min(4.0, Number(rate) || 1.0));
                    state.rate = r;
                    if (typeof player.setPlaybackRate === 'function') {
                      player.setPlaybackRate(r);
                    } else if (typeof player.send === 'function') {
                      player.send({ method: 'setPlaybackRate', value: r });
                    } else if (iframe && iframe.contentWindow) {
                      iframe.contentWindow.postMessage(JSON.stringify({
                        context: 'player.js',
                        version: '0.0.11',
                        method: 'setPlaybackRate',
                        value: r
                      }), '*');
                    }
                  });
                },
                syncState: syncState
              };

              // Periodic safety sync when timeupdate is throttled
              setInterval(function() {
                if (ready && !state.paused) syncState();
              }, 2000);
            })();
          </script>
          <script src="https://assets.mediadelivery.net/playerjs/playerjs-latest.min.js" onload="window.flixoraInit()" onerror="window.flixoraOnScriptError()"></script>
        </body>
        </html>
    """.trimIndent()
}
