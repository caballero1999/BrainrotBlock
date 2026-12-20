package de.hendrik.brainrotblock

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Erkennt Reels (Instagram), Shorts (YouTube) und TikTok anhand der View-IDs
 * und schließt sie sofort. Der Rest der Apps (DMs, Feed, normale Videos) bleibt nutzbar.
 */
class ReelsBlockerService : AccessibilityService() {

    companion object {
        const val YT = "com.google.android.youtube"
        const val IG = "com.instagram.android"
        val TIKTOK = setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme")

        // Falls Instagram/YouTube per Update IDs ändern: Diagnose-Modus an, IDs teilen, hier ergänzen.
        val YT_IDS = listOf(
            "reel_recycler", "reel_player_page_container", "reel_watch_player",
            "reel_player_overlay_container", "shorts_container"
        ).map { "$YT:id/$it" }
        val IG_IDS = listOf(
            "clips_viewer_view_pager", "clips_viewer_container", "clips_video_container", "root_clips_layout"
        ).map { "$IG:id/$it" }

        private val DANGER = listOf(
            "deinstallieren", "uninstall", "stopp erzwingen", "beenden erzwingen", "force stop",
            "deaktivieren", "deactivate", "ausschalten", "turn off", "trennen", "disconnect",
            "vergessen", "forget", "löschen", "delete", "entfernen", "remove"
        )

        @Volatile var connected = false
    }

    private var lastBlock = 0L
    private var lastCheck = 0L
    private var lastDiag = 0L
    private var lastHeal = 0L

    override fun onServiceConnected() { connected = true }
    override fun onDestroy() { connected = false; super.onDestroy() }
    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        e ?: return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        val now = SystemClock.uptimeMillis()

        if (now - lastHeal > 30_000) { lastHeal = now; DnsVpnService.healIfNeeded(this) }
        if (!Prefs.get(this, Prefs.MASTER)) return   // Hauptschalter AUS -> nichts blocken
        if (now - lastBlock < 1200) return
        val stateChange = e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (!stateChange && now - lastCheck < 300) return
        lastCheck = now

        when {
            pkg in TIKTOK -> if (Prefs.get(this, Prefs.TIKTOK))
                block(home = true, "TikTok ist gesperrt", "Kurzvideo-Dopamin gibt's hier nicht mehr.")

            pkg == YT || pkg == IG -> {
                if (Prefs.get(this, Prefs.DIAG) && now - lastDiag > 1500) { lastDiag = now; collectIds(pkg) }
                if (Prefs.get(this, Prefs.REELS) && isReels(pkg)) {
                    val what = if (pkg == YT) "Shorts" else "Reels"
                    block(home = false, "$what geblockt", "Kein Brainrot. Hol dir dein Dopamin im echten Leben.")
                }
            }

            pkg.contains("settings") || pkg.contains("packageinstaller") ||
                pkg.contains("securitypermission") || pkg == "com.android.systemui" -> {
                if (Prefs.selfProtectActive(this) && !Prefs.isUnlockWindow(this) && isDangerous(pkg)) {
                    block(home = false, "Selbstschutz aktiv",
                        "Zum Ausschalten in BrainrotBlock eine Abschalt-Anfrage stellen und die Wartezeit abwarten.", count = false)
                }
            }
        }
    }

    /** Aktives Fenster – aber nur, wenn es wirklich zur Ereignis-App gehört (nie BrainrotBlock selbst). */
    private fun rootOf(pkg: String): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        val rp = root.packageName?.toString() ?: return null
        if (rp == packageName || rp != pkg) return null
        return root
    }

    private fun isReels(pkg: String): Boolean {
        val root = rootOf(pkg) ?: return false
        val ids = if (pkg == YT) YT_IDS else IG_IDS
        for (id in ids) {
            val nodes = try { root.findAccessibilityNodeInfosByViewId(id) } catch (_: Exception) { null } ?: continue
            if (nodes.any { it.isVisibleToUser }) return true
        }
        return false
    }

    /** Bildschirm zeigt BrainrotBlock + einen Schalter/Abschalt-Button -> zurück. */
    private fun isDangerous(pkg: String): Boolean {
        val root = rootOf(pkg) ?: return false
        val named = try { root.findAccessibilityNodeInfosByText("BrainrotBlock") } catch (_: Exception) { null }
        if (named.isNullOrEmpty()) return false
        var hasSwitch = false
        val texts = StringBuilder()
        walk(root) { n ->
            n.text?.let { texts.append(it).append(' ') }
            n.contentDescription?.let { texts.append(it).append(' ') }
            if (n.className?.toString()?.contains("Switch") == true) hasSwitch = true
        }
        val t = texts.toString().lowercase()
        if (DANGER.any { t.contains(it) }) return true
        // Schalter (z. B. Bedienungshilfen-Toggle) nur in den Einstellungen, nicht in den Schnelleinstellungen
        return hasSwitch && pkg != "com.android.systemui"
    }

    private fun collectIds(pkg: String) {
        val root = rootOf(pkg) ?: return
        val ids = LinkedHashSet<String>()
        walk(root) { n -> n.viewIdResourceName?.let { ids.add(it) } }
        if (ids.isNotEmpty()) Prefs.addDiagIds(this, pkg, ids)
    }

    private fun walk(root: AccessibilityNodeInfo, limit: Int = 500, f: (AccessibilityNodeInfo) -> Unit) {
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(root)
        var seen = 0
        while (stack.isNotEmpty() && seen < limit) {
            val n = stack.removeLast()
            seen++
            f(n)
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.addLast(it) }
        }
    }

    private fun block(home: Boolean, title: String, msg: String, count: Boolean = true) {
        lastBlock = SystemClock.uptimeMillis()
        performGlobalAction(if (home) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
        if (count) Prefs.inc(this, Prefs.COUNT_REELS)
        try {
            startActivity(
                Intent(this, BlockedActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra("title", title).putExtra("msg", msg)
            )
        } catch (_: Exception) { }
    }
}
