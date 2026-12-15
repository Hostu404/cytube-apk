package com.cytube.mobile.player

import android.content.Context
import android.net.wifi.WifiManager
import android.os.PowerManager
import android.os.SystemClock

/**
 * Keeps the phone awake (its processor, and its Wi-Fi at full speed) while an
 * embedded player plays, as ExoPlayer's network wake mode does for the app's
 * own player (see PlayerSurface): with the screen off, the page then keeps
 * getting its stream. The processor is held for at most HOLD_MS past the last
 * time playing was confirmed (the page reports once a second), so a page that
 * stops reporting can't keep the phone awake. Needs only the WAKE_LOCK
 * permission the app already has.
 */
internal class PlaybackLocks(context: Context) {
    private val wake = (context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager)
        ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CyTube:embed")
        ?.apply { setReferenceCounted(false) }

    // FULL_HIGH_PERF, as ExoPlayer's own: the newer LOW_LATENCY mode only
    // holds while the screen is on.
    @Suppress("DEPRECATION")
    private val wifi = (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
        ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "CyTube:embed")
        ?.apply { setReferenceCounted(false) }

    /** When the processor was last held, or 0 while it isn't. */
    private var heldAtMs = 0L

    /** Playing or not, as last heard: held (renewed at most once a
     *  RENEW_MS), or let go. */
    fun hold(playing: Boolean) {
        runCatching {
            if (!playing) {
                heldAtMs = 0L
                if (wake?.isHeld == true) wake.release()
                if (wifi?.isHeld == true) wifi.release()
                return
            }
            val now = SystemClock.elapsedRealtime()
            if (heldAtMs != 0L && now - heldAtMs < RENEW_MS) return
            heldAtMs = now
            wake?.acquire(HOLD_MS)
            if (wifi?.isHeld == false) wifi.acquire()
        }
    }

    private companion object {
        const val HOLD_MS = 10 * 60 * 1000L
        const val RENEW_MS = 60 * 1000L
    }
}
