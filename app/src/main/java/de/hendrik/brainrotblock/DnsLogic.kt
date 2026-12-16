package de.hendrik.brainrotblock

import java.io.ByteArrayOutputStream

/** Minimaler DNS-Parser/-Builder – genug für Filter und SafeSearch-Umleitung. */
object DnsLogic {
    const val TYPE_A = 1
    const val RCODE_OK = 0
    const val RCODE_NXDOMAIN = 3

    class Question(val name: String, val type: Int, val endOffset: Int)

    private val googleRegex = Regex("^(www\\.)?google\\.[a-z]{2,3}(\\.[a-z]{2})?$")

    /** SafeSearch erzwingen: Suchmaschine -> gefilterte Variante. */
    fun safeSearchTarget(name: String): String? {
        if (googleRegex.matches(name)) return "forcesafesearch.google.com"
        return when (name) {
            "bing.com", "www.bing.com" -> "strict.bing.com"
            "duckduckgo.com", "www.duckduckgo.com", "start.duckduckgo.com",
            "html.duckduckgo.com", "links.duckduckgo.com" -> "safe.duckduckgo.com"
            else -> null
        }
    }

    fun u16(b: ByteArray, o: Int): Int = ((b[o].toInt() and 0xff) shl 8) or (b[o + 1].toInt() and 0xff)

    fun parseQuestion(msg: ByteArray): Question? {
        if (msg.size < 12) return null
        if (msg[2].toInt() and 0x80 != 0) return null // ist eine Antwort, keine Anfrage
        if (u16(msg, 4) < 1) return null
        var p = 12
        val sb = StringBuilder()
        while (true) {
            if (p >= msg.size) return null
            val len = msg[p].toInt() and 0xff
            if (len == 0) { p++; break }
            if (len and 0xC0 != 0) return null
            p++
            if (p + len > msg.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 0 until len) sb.append((msg[p + i].toInt() and 0xff).toChar())
            p += len
        }
        if (p + 4 > msg.size) return null
        val type = u16(msg, p)
        return Question(sb.toString().lowercase(), type, p + 4)
    }

    private fun w16(o: ByteArrayOutputStream, v: Int) { o.write((v ushr 8) and 0xff); o.write(v and 0xff) }
    private fun w32(o: ByteArrayOutputStream, v: Int) { w16(o, v ushr 16); w16(o, v and 0xffff) }

    fun buildResponse(query: ByteArray, q: Question, rcode: Int, aRecords: List<ByteArray> = emptyList(), ttl: Int = 300): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(query, 0, 2)                                   // ID
        out.write(0x80 or (query[2].toInt() and 0x79))           // QR=1, Opcode, RD
        out.write(0x80 or (rcode and 0x0f))                      // RA=1, RCODE
        w16(out, 1); w16(out, aRecords.size); w16(out, 0); w16(out, 0)
        out.write(query, 12, q.endOffset - 12)                   // Frage zurückspiegeln
        for (ip in aRecords) {
            w16(out, 0xC00C); w16(out, TYPE_A); w16(out, 1); w32(out, ttl); w16(out, 4); out.write(ip)
        }
        return out.toByteArray()
    }

    fun buildQuery(name: String, id: Int): ByteArray {
        val out = ByteArrayOutputStream()
        w16(out, id and 0xffff); w16(out, 0x0100); w16(out, 1); w16(out, 0); w16(out, 0); w16(out, 0)
        for (label in name.split('.')) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size); out.write(bytes)
        }
        out.write(0); w16(out, TYPE_A); w16(out, 1)
        return out.toByteArray()
    }

    private fun skipName(b: ByteArray, start: Int): Int {
        var i = start
        while (true) {
            if (i >= b.size) return -1
            val l = b[i].toInt() and 0xff
            if (l == 0) return i + 1
            if (l and 0xC0 == 0xC0) return i + 2
            i += l + 1
        }
    }

    /** Alle IPv4-Adressen aus einer Antwort ziehen (CNAME-Ketten werden einfach übersprungen). */
    fun extractA(resp: ByteArray): List<ByteArray> {
        if (resp.size < 12) return emptyList()
        val qd = u16(resp, 4); val an = u16(resp, 6)
        var p = 12
        repeat(qd) { p = skipName(resp, p); if (p < 0) return emptyList(); p += 4 }
        val ips = ArrayList<ByteArray>()
        repeat(an) {
            p = skipName(resp, p); if (p < 0 || p + 10 > resp.size) return ips
            val type = u16(resp, p); val rdLen = u16(resp, p + 8)
            p += 10
            if (p + rdLen > resp.size) return ips
            if (type == TYPE_A && rdLen == 4) ips.add(resp.copyOfRange(p, p + 4))
            p += rdLen
        }
        return ips
    }
}
