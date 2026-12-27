package com.sona.assistant

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Optional screen agent for the direct build only.
 * It acts only after the user turns on consent in Settings and says yes to a question.
 * It shows a notice with a Stop button while it acts and refuses banking,
 * payment, password and OTP screens. Every action goes into the local log.
 */
class ScreenAgentService : AccessibilityService() {

    private var acting = false

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_STOP) hideNotice()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        try {
            ContextCompat.registerReceiver(
                this, stopReceiver, IntentFilter(ACTION_STOP), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        hideNotice()
        try {
            unregisterReceiver(stopReceiver)
        } catch (_: Exception) {
        }
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // The service reads the screen only when the user asks for an action.
    }

    override fun onInterrupt() {
        hideNotice()
    }

    private fun showNotice() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "Screen control", NotificationManager.IMPORTANCE_LOW)
            manager.createNotificationChannel(channel)
        }
        val stopIntent = PendingIntent.getBroadcast(
            this,
            0,
            Intent(ACTION_STOP).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notice = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_sona)
            .setContentTitle("Sona is using screen control")
            .setContentText("Tap Stop to cancel.")
            .setOngoing(true)
            .addAction(0, "Stop", stopIntent)
            .build()
        try {
            manager.notify(NOTICE_ID, notice)
        } catch (_: Exception) {
        }
    }

    private fun hideNotice() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        try {
            manager.cancel(NOTICE_ID)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL = "sona_screen_agent"
        private const val NOTICE_ID = 7331
        const val ACTION_STOP = "com.sona.assistant.action.STOP_SCREEN_AGENT"

        @Volatile
        private var instance: ScreenAgentService? = null

        /** Called by [ScreenAgent] after the user confirmed the action. */
        @JvmStatic
        fun runCommand(c: Context, raw: String): String {
            val service = instance ?: return "Turn on Sona screen control in Accessibility settings first."
            return service.act(raw)
        }

        /** Taps the red End call button on the call screen. Null when it is not there. */
        @JvmStatic
        fun hangUpCall(c: Context): String? {
            val service = instance ?: return null
            return service.tapEndCall()
        }
    }

    private fun act(raw: String): String {
        val cmd = ScreenText.parse(raw) ?: return "I can tap a button, scroll, go back, or go home."
        val root = rootInActiveWindow ?: return "I cannot see the screen now."
        val pkg = root.packageName?.toString().orEmpty()
        val nodes = ArrayList<AccessibilityNodeInfo>()
        collectNodes(root, nodes)
        val screen = nodes.joinToString(" ") { node ->
            node.text?.toString().orEmpty() + " " + node.contentDescription?.toString().orEmpty()
        }.take(4000)
        // A masked password field is refused even when its words look harmless.
        val refusal = ScreenGuard.refusal(pkg, screen)
            ?: if (nodes.any { it.isPassword }) {
                "I will not act on a banking, payment, password or OTP screen."
            } else null
        if (refusal != null) {
            ScreenAgent.log(this, ScreenText.describe(cmd) + " (" + NotifyRules.appName(pkg) + ")", false)
            return refusal
        }

        if (acting) return "I am already doing something on the screen."
        acting = true
        showNotice()
        val result = try {
            when (cmd) {
                is ScreenCmd.Tap -> tapLabel(nodes, cmd.label)
                ScreenCmd.ScrollDown -> scroll(root, AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, "Scrolled down.")
                ScreenCmd.ScrollUp -> scroll(root, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, "Scrolled up.")
                ScreenCmd.Back -> {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    "Went back."
                }
                ScreenCmd.Home -> {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    "Went to the home screen."
                }
            }
        } catch (e: Exception) {
            "I could not do that on the screen."
        } finally {
            acting = false
            hideNotice()
        }
        ScreenAgent.log(
            this,
            ScreenText.describe(cmd) + " (" + NotifyRules.appName(pkg) + ")",
            result != "I could not find that button." && !result.startsWith("I could not")
        )
        return result
    }

    /** Finds the End call button on the phone or WhatsApp call screen and taps it. */
    private fun tapEndCall(): String? {
        if (acting) return null
        val roots = ArrayList<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { roots.add(it) }
        try {
            for (w in windows) {
                val root = w.root ?: continue
                if (roots.none { it == root }) roots.add(root)
            }
        } catch (_: Exception) {
        }
        val nodes = ArrayList<AccessibilityNodeInfo>()
        val screenText = StringBuilder()
        for (root in roots) {
            val pkg = root.packageName?.toString().orEmpty()
            // Skip Sona, the status bar, and banking apps. The call app must own the button.
            if (pkg.isBlank() || pkg == packageName || pkg == "com.android.systemui") continue
            if (ScreenGuard.isForbiddenPackage(pkg)) continue
            val part = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, part)
            for (node in part) {
                screenText.append(node.text?.toString().orEmpty()).append(' ')
                    .append(node.contentDescription?.toString().orEmpty()).append(' ')
            }
            nodes.addAll(part)
        }
        if (nodes.isEmpty()) return null
        // Never tap End on an emergency call screen.
        if (EndCallMatch.isEmergency(screenText.toString())) return null
        val labels = nodes.map { node ->
            node.text?.toString().orEmpty() + " " + node.contentDescription?.toString().orEmpty()
        }
        val ids = nodes.map { it.viewIdResourceName.orEmpty() }
        val index = EndCallMatch.bestIndex(labels, ids) ?: return null
        var target: AccessibilityNodeInfo? = nodes[index]
        var guard = 0
        while (target != null && !target.isClickable && guard < 8) {
            target = target.parent
            guard++
        }
        if (target == null) return null
        return try {
            if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) "Call ended." else null
        } catch (_: Exception) {
            null
        }
    }

    private fun tapLabel(nodes: List<AccessibilityNodeInfo>, label: String): String {
        val want = ContactMatch.norm(label)
        if (want.isBlank()) return "Which button should I tap?"
        val exact = nodes.firstOrNull { node ->
            ContactMatch.norm(node.text?.toString().orEmpty()) == want ||
                ContactMatch.norm(node.contentDescription?.toString().orEmpty()) == want
        }
        val near = exact ?: nodes.firstOrNull { node ->
            val text = ContactMatch.norm(
                (node.text?.toString().orEmpty()) + " " + (node.contentDescription?.toString().orEmpty())
            )
            text.contains(want)
        }
        if (near == null) return "I could not find that button."
        var target: AccessibilityNodeInfo? = near
        var guard = 0
        while (target != null && !target.isClickable && guard < 6) {
            target = target.parent
            guard++
        }
        if (target == null) return "I could not tap that."
        return if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) "Tapped $label."
        else "I could not tap that."
    }

    private fun scroll(root: AccessibilityNodeInfo, action: Int, ok: String): String =
        if (root.performAction(action)) ok else "I could not scroll."

    private fun collectNodes(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        if (out.size > 300) return
        out.add(node)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, out)
        }
    }
}
