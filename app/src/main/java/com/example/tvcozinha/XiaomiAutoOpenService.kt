package com.example.tvcozinha

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

const val XIAOMI_PACKAGE = "com.xiaomi.smarthome.tv.global4"
private const val TAG = "XiaomiAutoOpen"

/** Indica ao serviço que acabámos de abrir a câmara pelo nosso menu. */
object AutoOpen {
    private const val WINDOW_MS = 20_000L

    @Volatile
    private var armedUntil = 0L

    fun arm() {
        armedUntil = SystemClock.elapsedRealtime() + WINDOW_MS
        XiaomiAutoOpenService.instance?.startPolling()
    }

    fun disarm() {
        armedUntil = 0L
    }

    fun isArmed() = SystemClock.elapsedRealtime() < armedUntil
}

/**
 * Serviço de acessibilidade limitado à app Xiaomi Home (ver xiaomi_auto_open_service.xml).
 * Quando a câmara é aberta pelo nosso menu, carrega sozinho no primeiro dispositivo da lista,
 * para os avós não terem de escolher. Não faz mais nada.
 */
class XiaomiAutoOpenService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val poll = object : Runnable {
        override fun run() {
            if (!AutoOpen.isArmed()) return
            tryOpenFirstDevice()
            if (AutoOpen.isArmed()) handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        handler.removeCallbacks(poll)
        return super.onUnbind(intent)
    }

    fun startPolling() {
        handler.removeCallbacks(poll)
        handler.postDelayed(poll, POLL_MS)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (AutoOpen.isArmed()) tryOpenFirstDevice()
    }

    private fun tryOpenFirstDevice() {
        val root = rootInActiveWindow ?: return
        if (root.packageName != XIAOMI_PACKAGE) return

        val card = root
            .findAccessibilityNodeInfosByViewId("$XIAOMI_PACKAGE:id/device_tab_view_content")
            .firstOrNull() ?: return

        // A app da Xiaomi só reage ao OK do comando, por isso simulamos essa tecla
        // quando o cartão do dispositivo já está selecionado.
        var target: AccessibilityNodeInfo? = card
        while (target != null && !target.isFocusable) target = target.parent
        if (target == null) return
        if (!target.isFocused) {
            target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            return
        }
        val pressed = Build.VERSION.SDK_INT >= 33 &&
            performGlobalAction(GLOBAL_ACTION_DPAD_CENTER)
        Log.d(TAG, "OK no primeiro dispositivo: $pressed")
        if (pressed) AutoOpen.disarm()
    }

    override fun onInterrupt() = Unit

    companion object {
        private const val POLL_MS = 500L

        @Volatile
        var instance: XiaomiAutoOpenService? = null
    }
}
