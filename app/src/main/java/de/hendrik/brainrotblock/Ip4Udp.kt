package de.hendrik.brainrotblock

/** IPv4/UDP-Pakete aus dem VPN-Tunnel lesen und Antworten zurückbauen. */
object Ip4Udp {
    class Packet(val srcIp: ByteArray, val dstIp: ByteArray, val srcPort: Int, val dstPort: Int, val payload: ByteArray)

    fun parse(buf: ByteArray, len: Int): Packet? {
        if (len < 28) return null
        if ((buf[0].toInt() ushr 4) != 4) return null
        val ihl = (buf[0].toInt() and 0x0f) * 4
        if (buf[9].toInt() != 17 || len < ihl + 8) return null       // nur UDP
        val srcPort = DnsLogic.u16(buf, ihl)
        val dstPort = DnsLogic.u16(buf, ihl + 2)
        if (dstPort != 53) return null
        val udpLen = DnsLogic.u16(buf, ihl + 4)
        val end = minOf(len, ihl + udpLen)
        if (end <= ihl + 8) return null
        return Packet(
            buf.copyOfRange(12, 16), buf.copyOfRange(16, 20),
            srcPort, dstPort, buf.copyOfRange(ihl + 8, end)
        )
    }

    fun buildReply(req: Packet, payload: ByteArray): ByteArray {
        val total = 20 + 8 + payload.size
        val b = ByteArray(total)
        b[0] = 0x45; b[2] = (total ushr 8).toByte(); b[3] = total.toByte()
        b[6] = 0x40 // Don't fragment
        b[8] = 64; b[9] = 17
        System.arraycopy(req.dstIp, 0, b, 12, 4)   // Absender = DNS-Server (Tunnel)
        System.arraycopy(req.srcIp, 0, b, 16, 4)   // Empfänger = anfragende App
        val cs = checksum(b, 0, 20)
        b[10] = (cs ushr 8).toByte(); b[11] = cs.toByte()
        b[20] = (req.dstPort ushr 8).toByte(); b[21] = req.dstPort.toByte()
        b[22] = (req.srcPort ushr 8).toByte(); b[23] = req.srcPort.toByte()
        val ul = 8 + payload.size
        b[24] = (ul ushr 8).toByte(); b[25] = ul.toByte()
        // UDP-Checksumme 0 = "nicht berechnet", bei IPv4 erlaubt
        System.arraycopy(payload, 0, b, 28, payload.size)
        return b
    }

    fun checksum(b: ByteArray, off: Int, len: Int): Int {
        var sum = 0L
        var i = off
        while (i < off + len - 1) { sum += DnsLogic.u16(b, i); i += 2 }
        if (len % 2 == 1) sum += (b[off + len - 1].toInt() and 0xff) shl 8
        while (sum ushr 16 != 0L) sum = (sum and 0xffff) + (sum ushr 16)
        return (sum.inv() and 0xffff).toInt()
    }
}
