package de.hendrik.brainrotblock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * Lokales "DNS-VPN": Nur DNS-Anfragen laufen durch den Tunnel, der restliche
 * Internetverkehr bleibt unberührt (kein Tempoverlust). Nichts verlässt das Handy
 * außer der normalen DNS-Anfrage an Cloudflare for Families (filtert zusätzlich Erwachseneninhalte).
 */
class DnsVpnService : VpnService() {

    companion object {
        @Volatile var running = false
        private const val ACTION_STOP = "de.hendrik.brainrotblock.STOP"
        private const val TUN_ADDR = "10.111.222.1"
        private const val TUN_DNS = "10.111.222.2"
        private val UPSTREAMS = listOf("1.1.1.3", "1.0.0.3")

        fun start(c: Context): Boolean = try {
            c.startForegroundService(Intent(c, DnsVpnService::class.java)); true
        } catch (e: Exception) {
            Notifs.alert(c, "Porn-Free ist aus", "Tippe hier, um den Schutz wieder zu starten."); false
        }

        fun stop(c: Context) {
            try { c.startService(Intent(c, DnsVpnService::class.java).setAction(ACTION_STOP)) } catch (_: Exception) { }
        }

        /** Startet neu, wenn Porn-Free an sein sollte, aber nicht läuft (z. B. nach "Trennen"). */
        fun healIfNeeded(c: Context) {
            if (Prefs.active(c, Prefs.PORN) && !running && prepare(c) == null) start(c)
        }
    }

    private var tun: ParcelFileDescriptor? = null
    private var pool: ExecutorService? = null
    @Volatile private var stopping = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopping = true
            shutdown()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        goForeground()
        if (tun == null && !establish()) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun goForeground() {
        val n = Notifs.vpn(this)
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startForeground(Notifs.ID_VPN, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
                return
            } catch (_: Exception) { }
            try {
                startForeground(Notifs.ID_VPN, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                return
            } catch (_: Exception) { }
        }
        try { startForeground(Notifs.ID_VPN, n) } catch (_: Exception) { }
    }

    private fun establish(): Boolean {
        val builder = Builder()
            .setSession("BrainrotBlock Porn-Free")
            .addAddress(TUN_ADDR, 24)
            .addDnsServer(TUN_DNS)
            .addRoute(TUN_DNS, 32)
            .setBlocking(true)
            .setMtu(1500)
            .setConfigureIntent(
                PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            )
        try { builder.addDisallowedApplication(packageName) } catch (_: Exception) { }
        val fd = try { builder.establish() } catch (e: Exception) { null } ?: return false
        tun = fd
        stopping = false
        running = true
        val p = Executors.newFixedThreadPool(8)
        pool = p
        Thread({ loop(fd, p) }, "brainrot-dns").start()
        return true
    }

    private fun loop(fd: ParcelFileDescriptor, p: ExecutorService) {
        Blocklist.load(this)
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        while (!stopping) {
            val n = try { input.read(buf) } catch (e: IOException) { break }
            if (n < 0) break
            if (n == 0) continue
            val pkt = Ip4Udp.parse(buf, n) ?: continue
            try {
                p.execute {
                    val reply = resolve(pkt.payload) ?: return@execute
                    val out = Ip4Udp.buildReply(pkt, reply)
                    synchronized(output) { try { output.write(out) } catch (_: IOException) { } }
                }
            } catch (_: Exception) { break }
        }
    }

    private fun resolve(query: ByteArray): ByteArray? {
        val q = DnsLogic.parseQuestion(query) ?: return forward(query)
        if (Blocklist.isBlocked(q.name)) {
            Prefs.inc(this, Prefs.COUNT_SITES)
            return DnsLogic.buildResponse(query, q, DnsLogic.RCODE_NXDOMAIN)
        }
        val target = DnsLogic.safeSearchTarget(q.name)
        if (target != null) {
            // Nur IPv4 der gefilterten Variante ausliefern, alles andere leer -> Browser nimmt IPv4
            if (q.type != DnsLogic.TYPE_A) return DnsLogic.buildResponse(query, q, DnsLogic.RCODE_OK)
            val r = forward(DnsLogic.buildQuery(target, Random.nextInt(0x10000)))
            val ips = if (r != null) DnsLogic.extractA(r) else emptyList()
            if (ips.isEmpty()) return forward(query) // lieber normale Suche als gar keine
            return DnsLogic.buildResponse(query, q, DnsLogic.RCODE_OK, ips)
        }
        return forward(query)
    }

    private fun forward(msg: ByteArray): ByteArray? {
        for (server in UPSTREAMS) {
            try {
                DatagramSocket().use { s ->
                    protect(s)
                    s.soTimeout = 4000
                    s.send(DatagramPacket(msg, msg.size, InetAddress.getByName(server), 53))
                    val rb = ByteArray(4096)
                    val pk = DatagramPacket(rb, rb.size)
                    s.receive(pk)
                    return rb.copyOf(pk.length)
                }
            } catch (_: Exception) { }
        }
        return null
    }

    private fun shutdown() {
        running = false
        stopping = true
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        pool?.shutdownNow()
        pool = null
    }

    override fun onRevoke() {
        shutdown()
        if (Prefs.active(this, Prefs.PORN)) {
            if (Prefs.get(this, Prefs.FRICTION)) {
                Notifs.alert(this, "Porn-Free wurde getrennt",
                    "Der Schutz startet automatisch neu. Zum Ausschalten bitte eine Abschalt-Anfrage in BrainrotBlock stellen.")
            } else {
                // Ohne Reibung: Trennen in den Einstellungen = bewusst ausgeschaltet
                Prefs.set(this, Prefs.PORN, false)
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }
}
