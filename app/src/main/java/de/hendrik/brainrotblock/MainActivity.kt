package de.hendrik.brainrotblock

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var ui: Ui
    private var countdownView: TextView? = null
    private var renderedReady: Boolean? = null

    companion object { private const val REQ_VPN = 42 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        Notifs.ensure(this)
    }

    override fun onResume() {
        super.onResume()
        DnsVpnService.healIfNeeded(this)
        render()
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    // Countdown jede Sekunde aktualisieren
    private val ticker = object : Runnable {
        override fun run() {
            val p = Prefs.pending(this@MainActivity)
            if (p == null && renderedReady != null || p != null && p.isReady != renderedReady) render()
            else if (p != null) countdownView?.text = countdownText(p)
            handler.postDelayed(this, 1000)
        }
    }

    private fun countdownText(p: Prefs.Pending): String {
        val ms = if (p.isReady) p.readyAt + Prefs.CONFIRM_WINDOW_MS - System.currentTimeMillis()
                 else p.readyAt - System.currentTimeMillis()
        val s = (ms / 1000).coerceAtLeast(0)
        val t = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
        return if (p.isReady) "Bestätigen möglich – Anfrage verfällt in $t" else "Wartezeit läuft noch: $t"
    }

    private fun accessibilityOn(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.contains("$packageName/") && (enabled.contains("ReelsBlockerService"))
    }

    private fun adminComponent() = ComponentName(this, AdminReceiver::class.java)
    private fun adminActive() = getSystemService(DevicePolicyManager::class.java).isAdminActive(adminComponent())
    private fun batteryFree() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(18), ui.dp(28), ui.dp(18), ui.dp(40))
        }
        val scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG); addView(root) }

        // ---- Kopf ----
        root.addView(TextView(this).apply {
            text = "BrainrotBlock"; textSize = 30f; setTextColor(Ui.ACCENT)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        root.addView(ui.body("Heute geblockt: ${Prefs.count(this, Prefs.COUNT_REELS)} Reels/Shorts · " +
            "${Prefs.count(this, Prefs.COUNT_SITES)} Porno-Anfragen\n" +
            "Insgesamt: ${Prefs.total(this, Prefs.COUNT_REELS)} · ${Prefs.total(this, Prefs.COUNT_SITES)}"))

        // ---- Hauptschalter ----
        val masterOn = Prefs.get(this, Prefs.MASTER)
        val mc = ui.card(if (masterOn) Ui.ACCENT else Ui.WARN)
        mc.addView(ui.heading(if (masterOn) "🟢 Schutz ist AN" else "⏸️ Schutz ist AUS"))
        mc.addView(ui.body(
            if (masterOn) "Alle eingeschalteten Funktionen unten sind aktiv."
            else "Gerade wird nichts geblockt. Deine Einstellungen bleiben gespeichert."))
        if (masterOn) {
            mc.addView(ui.button(
                if (Prefs.get(this, Prefs.FRICTION)) "Schutz ausschalten (mit Wartezeit)" else "Schutz AUSSCHALTEN",
                primary = false) { onToggle(Prefs.MASTER, false) })
        } else {
            mc.addView(ui.button("Schutz EINSCHALTEN") { onToggle(Prefs.MASTER, true) })
        }
        root.addView(mc)

        renderPending(root)

        // ---- Reels & Shorts ----
        val reels = ui.card()
        reels.addView(ui.heading("📵 Reels & Shorts"))
        if (accessibilityOn()) {
            reels.addView(ui.accent("Erkennungsdienst läuft"))
        } else {
            reels.addView(ui.accent("Erkennungsdienst ist AUS", Ui.WARN))
            reels.addView(ui.body("Ohne den Bedienungshilfen-Dienst kann BrainrotBlock Reels nicht erkennen.\n" +
                "Wichtig bei installierten APKs: Falls der Schalter ausgegraut ist → App-Info von BrainrotBlock → ⋮ oben rechts → „Eingeschränkte Einstellungen zulassen“."))
            reels.addView(ui.button("Dienst einrichten") { showAccessibilityDisclosure() })
        }
        reels.addView(ui.toggle("Instagram Reels & YouTube Shorts blocken",
            "Rest der Apps bleibt nutzbar (DMs, Feed, Videos)", Prefs.get(this, Prefs.REELS)) { onToggle(Prefs.REELS, it) })
        reels.addView(ui.toggle("TikTok komplett sperren", "TikTok ist nur Kurzvideo – also ganz zu",
            Prefs.get(this, Prefs.TIKTOK)) { onToggle(Prefs.TIKTOK, it) })
        root.addView(reels)

        // ---- Porn-Free ----
        val porn = ui.card()
        porn.addView(ui.heading("🛡️ Porn-Free-Modus"))
        val pornOn = Prefs.get(this, Prefs.PORN)
        porn.addView(ui.body("Blockt ~1 Mio. Porno-Domains in allen Apps und Browsern, erzwingt SafeSearch bei Google, Bing und DuckDuckGo " +
            "und nutzt zusätzlich den Familienfilter von Cloudflare. Nur DNS läuft durch das lokale VPN – dein Internet bleibt gleich schnell."))
        if (pornOn) porn.addView(
            if (DnsVpnService.running) ui.accent("Aktiv") else ui.accent("Sollte an sein, läuft aber nicht – App neu öffnen", Ui.WARN)
        )
        porn.addView(ui.toggle("Porn-Free-Modus", "", pornOn) { onToggle(Prefs.PORN, it) })
        if (pornOn) {
            porn.addView(ui.body("Für maximale Sicherheit: VPN-Einstellungen → BrainrotBlock ⚙️ → „Durchgehend aktives VPN“ und " +
                "„Verbindungen ohne VPN blockieren“ einschalten. Und „Privates DNS“ auf Aus/Automatisch stellen."))
            porn.addView(ui.button("VPN-Einstellungen öffnen", primary = false) { open(Intent(Settings.ACTION_VPN_SETTINGS)) })
        }
        root.addView(porn)

        // ---- Reibung ----
        val fr = ui.card()
        fr.addView(ui.heading("⏳ Reibung (optional)"))
        val frictionOn = Prefs.get(this, Prefs.FRICTION)
        fr.addView(ui.body(
            if (frictionOn) "Ausschalten geht nur mit Abschalt-Anfrage: Wartezeit abwarten, dann „${Prefs.CONFIRM_PHRASE}“ tippen."
            else "Aus: Du kannst alles jederzeit sofort ausschalten. Wenn du dir selbst nicht traust, schalte die Reibung an."))
        fr.addView(ui.toggle("Reibung beim Ausschalten", "", frictionOn) { onToggle(Prefs.FRICTION, it) })
        if (frictionOn) {
            fr.addView(ui.accent("Wartezeit: ${Prefs.waitLabel(Prefs.waitMinutes(this))}"))
            fr.addView(ui.button("Wartezeit ändern", primary = false) { chooseWait() })
            fr.addView(ui.toggle("Selbstschutz",
                "Blockt Einstellungs-Seiten, auf denen BrainrotBlock abgeschaltet oder gelöscht werden könnte.",
                Prefs.get(this, Prefs.SELF)) { onToggle(Prefs.SELF, it) })
            if (adminActive()) fr.addView(ui.accent("Deinstallationsschutz aktiv"))
            else fr.addView(ui.button("Deinstallationsschutz aktivieren", primary = false) { enableAdmin() })
        } else if (adminActive()) {
            fr.addView(ui.button("Deinstallationsschutz entfernen", primary = false) { Prefs.removeAdmin(this); render() })
        }
        root.addView(fr)

        // ---- Akku (Realme!) ----
        if (!batteryFree()) {
            val bat = ui.card(Ui.WARN)
            bat.addView(ui.heading("🔋 Akku-Optimierung"))
            bat.addView(ui.body("Realme beendet Hintergrund-Apps gerne. Erlaube BrainrotBlock, im Hintergrund zu laufen – " +
                "sonst schläft der Schutz nach ein paar Stunden ein. Zusätzlich in den Realme-Einstellungen unter Akku → App-Akkuverwaltung " +
                "BrainrotBlock auf „Hintergrundaktivität zulassen“ stellen."))
            bat.addView(ui.button("Im Hintergrund erlauben") {
                open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            })
            root.addView(bat)
        }

        // ---- Diagnose ----
        val dg = ui.card()
        dg.addView(ui.heading("🔧 Diagnose"))
        dg.addView(ui.body("Falls Reels/Shorts nach einem App-Update nicht mehr erkannt werden: Diagnose an, kurz Reels/Shorts öffnen, " +
            "dann die gefundenen IDs teilen – damit lässt sich die Erkennung schnell anpassen."))
        dg.addView(ui.toggle("Diagnose-Modus", "", Prefs.get(this, Prefs.DIAG)) { Prefs.set(this, Prefs.DIAG, it) })
        dg.addView(ui.button("Gefundene IDs teilen", primary = false) { shareDiag() })
        root.addView(dg)

        setContentView(scroll)
    }

    private fun renderPending(root: LinearLayout) {
        val p = Prefs.pending(this)
        renderedReady = p?.isReady
        countdownView = null
        if (p == null) return
        val card = ui.card(if (p.isReady) Ui.ACCENT else Ui.WARN)
        card.addView(ui.heading("Abschalt-Anfrage"))
        card.addView(ui.body(Prefs.label(p.key)))
        val cd = ui.accent(countdownText(p), if (p.isReady) Ui.ACCENT else Ui.WARN)
        countdownView = cd
        card.addView(cd)
        if (p.isReady) {
            card.addView(ui.body("Willst du das wirklich? Dann tippe genau:\n„${Prefs.CONFIRM_PHRASE}“"))
            val input = EditText(this).apply {
                setTextColor(Ui.TEXT); setHintTextColor(Ui.MUTED); hint = Prefs.CONFIRM_PHRASE
            }
            val confirm = ui.button("Bestätigen") {
                Prefs.applyPending(this, p.key)
                Toast.makeText(this, "Erledigt.", Toast.LENGTH_SHORT).show()
                render()
            }
            confirm.isEnabled = false
            confirm.alpha = 0.4f
            input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val ok = s.toString().trim() == Prefs.CONFIRM_PHRASE
                    confirm.isEnabled = ok; confirm.alpha = if (ok) 1f else 0.4f
                }
            })
            card.addView(input)
            card.addView(confirm)
        }
        card.addView(ui.button("Anfrage abbrechen – ich bleib stark", primary = false) {
            Prefs.clearPending(this); render()
        })
        root.addView(card)
    }

    private fun onToggle(key: String, on: Boolean) {
        if (on) {
            if (key == Prefs.PORN) {
                val i = VpnService.prepare(this)
                if (i != null) { startActivityForResult(i, REQ_VPN); render(); return }
                Prefs.set(this, Prefs.PORN, true)
                if (Prefs.get(this, Prefs.MASTER)) DnsVpnService.start(this)
                handler.postDelayed({ render() }, 800)
            } else {
                Prefs.set(this, key, true)
                if (key == Prefs.MASTER) {
                    DnsVpnService.healIfNeeded(this)
                    handler.postDelayed({ render() }, 800)
                }
            }
            if (Prefs.pending(this)?.key == key) Prefs.clearPending(this)
            render()
            return
        }
        // Ohne Reibung: sofort aus
        if (!Prefs.get(this, Prefs.FRICTION)) {
            Prefs.applyPending(this, key)
            Toast.makeText(this, "Ausgeschaltet.", Toast.LENGTH_SHORT).show()
            render()
            return
        }
        // Mit Reibung -> Abschalt-Anfrage
        render() // Schalter springt zurück auf "an"
        askOff(key)
    }

    private fun askOff(key: String) {
        val wait = Prefs.waitLabel(Prefs.waitMinutes(this))
        AlertDialog.Builder(this)
            .setTitle("Wirklich?")
            .setMessage("${Prefs.label(key)}\n\nDafür musst du $wait warten und danach bestätigen. " +
                "Meistens ist der Drang bis dahin weg.")
            .setPositiveButton("Anfrage starten") { _, _ -> Prefs.requestOff(this, key); render() }
            .setNegativeButton("Doch nicht", null)
            .show()
    }

    private fun chooseWait() {
        val current = Prefs.waitMinutes(this)
        val labels = Prefs.WAIT_OPTIONS.map { Prefs.waitLabel(it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Wartezeit fürs Ausschalten")
            .setSingleChoiceItems(labels, Prefs.WAIT_OPTIONS.indexOf(current)) { d, which ->
                d.dismiss()
                val m = Prefs.WAIT_OPTIONS[which]
                when {
                    m >= current -> { Prefs.setWaitMinutes(this, m); render() }  // länger: sofort
                    else -> askOff("wait:$m")                                       // kürzer: Reibung
                }
            }
            .show()
    }

    private fun showAccessibilityDisclosure() {
        AlertDialog.Builder(this)
            .setTitle("Bedienungshilfen-Zugriff")
            .setMessage("BrainrotBlock nutzt die Bedienungshilfen-Schnittstelle (AccessibilityService), um zu erkennen, " +
                "wann in Instagram Reels, in YouTube Shorts oder TikTok geöffnet werden, und schließt sie dann.\n\n" +
                "Mit Selbstschutz erkennt der Dienst außerdem Einstellungs-Seiten, auf denen BrainrotBlock abgeschaltet werden könnte.\n\n" +
                "Es werden keine Inhalte gespeichert oder gesendet. Alles bleibt auf deinem Handy.")
            .setPositiveButton("Zustimmen & einrichten") { _, _ ->
                Toast.makeText(this, "„Heruntergeladene Apps“ → BrainrotBlock → einschalten", Toast.LENGTH_LONG).show()
                open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun enableAdmin() {
        open(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent())
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Damit BrainrotBlock nicht im schwachen Moment gelöscht wird. Entfernen geht über eine Abschalt-Anfrage in der App."))
    }

    private fun shareDiag() {
        val text = "BrainrotBlock Diagnose\n\n[YouTube]\n" + Prefs.diagText(this, ReelsBlockerService.YT) +
            "\n\n[Instagram]\n" + Prefs.diagText(this, ReelsBlockerService.IG)
        open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "IDs teilen"))
    }

    private fun open(i: Intent) {
        try { startActivity(i) } catch (e: Exception) {
            Toast.makeText(this, "Konnte Einstellungen nicht öffnen", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_VPN && resultCode == RESULT_OK) {
            Prefs.set(this, Prefs.PORN, true)
            if (Prefs.get(this, Prefs.MASTER)) DnsVpnService.start(this)
            handler.postDelayed({ render() }, 800)
        }
    }
}
