package de.hendrik.brainrotblock

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Prefs {
    const val REELS = "reels"
    const val TIKTOK = "tiktok"
    const val PORN = "porn"
    const val SELF = "selfprotect"
    const val DIAG = "diag"
    /** Hauptschalter: AUS = alles pausiert, sofort. */
    const val MASTER = "master"
    /** Reibung an = Ausschalten nur mit Wartezeit. Standard: aus. */
    const val FRICTION = "friction"
    private const val WAIT = "wait_min"
    private const val PENDING_KEY = "pending_key"
    private const val PENDING_READY = "pending_ready"

    /** Nach Ablauf der Wartezeit hast du 10 Minuten zum Bestätigen, danach verfällt die Anfrage. */
    const val CONFIRM_WINDOW_MS = 10 * 60 * 1000L
    const val CONFIRM_PHRASE = "Ich wähle bewusst Brainrot"

    val WAIT_OPTIONS = listOf(1, 15, 30, 60, 240, 1440)

    fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("brainrot", Context.MODE_PRIVATE)

    private fun default(key: String) = key == REELS || key == MASTER

    fun get(c: Context, key: String): Boolean = sp(c).getBoolean(key, default(key))
    fun set(c: Context, key: String, v: Boolean) = sp(c).edit().putBoolean(key, v).apply()

    /** Ist eine Funktion gerade wirklich aktiv? (Hauptschalter AN + Funktion AN) */
    fun active(c: Context, key: String): Boolean = get(c, MASTER) && get(c, key)

    /** Selbstschutz greift nur, wenn Hauptschalter, Reibung UND Selbstschutz an sind. */
    fun selfProtectActive(c: Context): Boolean = get(c, MASTER) && get(c, FRICTION) && get(c, SELF)

    fun waitMinutes(c: Context): Int = sp(c).getInt(WAIT, 1)
    fun setWaitMinutes(c: Context, m: Int) = sp(c).edit().putInt(WAIT, m).apply()

    fun waitLabel(m: Int): String = when {
        m == 1 -> "1 Minute (Testmodus)"
        m < 60 -> "$m Minuten"
        m == 60 -> "1 Stunde"
        m < 1440 -> "${m / 60} Stunden"
        else -> "24 Stunden"
    }

    // ---------- Reibung: Abschalt-Anfragen ----------

    class Pending(val key: String, val readyAt: Long) {
        val isReady get() = System.currentTimeMillis() >= readyAt
    }

    fun pending(c: Context): Pending? {
        val key = sp(c).getString(PENDING_KEY, null) ?: return null
        val ready = sp(c).getLong(PENDING_READY, 0)
        if (System.currentTimeMillis() > ready + CONFIRM_WINDOW_MS) { clearPending(c); return null }
        return Pending(key, ready)
    }

    fun requestOff(c: Context, key: String) {
        val ready = System.currentTimeMillis() + waitMinutes(c) * 60_000L
        sp(c).edit().putString(PENDING_KEY, key).putLong(PENDING_READY, ready).apply()
    }

    fun clearPending(c: Context) = sp(c).edit().remove(PENDING_KEY).remove(PENDING_READY).apply()

    /** Wartezeit abgelaufen -> Einstellungen dürfen kurz angefasst werden. */
    fun isUnlockWindow(c: Context): Boolean = pending(c)?.isReady == true

    fun label(key: String): String = when {
        key == REELS -> "Reels- & Shorts-Blocker ausschalten"
        key == TIKTOK -> "TikTok-Sperre aufheben"
        key == PORN -> "Porn-Free-Modus ausschalten"
        key == SELF -> "Selbstschutz & Deinstallationsschutz ausschalten"
        key == MASTER -> "Kompletten Schutz ausschalten"
        key == FRICTION -> "Reibung ausschalten (danach geht alles sofort aus)"
        key.startsWith("wait:") -> "Wartezeit auf ${waitLabel(key.removePrefix("wait:").toInt())} verkürzen"
        else -> key
    }

    fun applyPending(c: Context, key: String) {
        when {
            key == PORN -> { set(c, PORN, false); DnsVpnService.stop(c) }
            key == MASTER -> { set(c, MASTER, false); DnsVpnService.stop(c) }
            key == SELF -> { set(c, SELF, false); removeAdmin(c) }
            key == FRICTION -> { set(c, FRICTION, false); set(c, SELF, false); removeAdmin(c) }
            key.startsWith("wait:") -> setWaitMinutes(c, key.removePrefix("wait:").toInt())
            else -> set(c, key, false)
        }
        clearPending(c)
    }

    fun removeAdmin(c: Context) {
        val dpm = c.getSystemService(DevicePolicyManager::class.java)
        val cn = ComponentName(c, AdminReceiver::class.java)
        if (dpm.isAdminActive(cn)) dpm.removeActiveAdmin(cn)
    }

    // ---------- Tageszähler ----------

    const val COUNT_REELS = "count_reels"
    const val COUNT_SITES = "count_sites"

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    @Synchronized
    fun count(c: Context, key: String): Int {
        val p = sp(c)
        if (p.getString("count_day", "") != today()) return 0
        return p.getInt(key, 0)
    }

    @Synchronized
    fun inc(c: Context, key: String) {
        val p = sp(c)
        val e = p.edit()
        if (p.getString("count_day", "") != today()) {
            e.putString("count_day", today()).putInt(COUNT_REELS, 0).putInt(COUNT_SITES, 0)
            e.putInt(key, 1)
        } else e.putInt(key, p.getInt(key, 0) + 1)
        e.putInt("total_$key", p.getInt("total_$key", 0) + 1)
        e.apply()
    }

    fun total(c: Context, key: String) = sp(c).getInt("total_$key", 0)

    // ---------- Diagnose: gesehene View-IDs ----------

    fun addDiagIds(c: Context, pkg: String, ids: Collection<String>) {
        val k = "diag_$pkg"
        val set = LinkedHashSet(sp(c).getString(k, "")!!.split('\n').filter { it.isNotBlank() })
        set.addAll(ids)
        sp(c).edit().putString(k, set.take(600).joinToString("\n")).apply()
    }

    fun diagText(c: Context, pkg: String) = sp(c).getString("diag_$pkg", "") ?: ""
    fun clearDiag(c: Context) = sp(c).edit()
        .remove("diag_${ReelsBlockerService.YT}").remove("diag_${ReelsBlockerService.IG}").apply()
}
