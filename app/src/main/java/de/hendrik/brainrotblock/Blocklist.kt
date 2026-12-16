package de.hendrik.brainrotblock

import android.content.Context
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.util.Arrays

/**
 * ~1 Mio. Porno-Domains als sortierte 64-bit-Hashes (FNV-1a).
 * 8 MB statt ~100 MB als Strings. Subdomains werden mitgeblockt:
 * "cdn.beispiel-porno.com" ist blockiert, wenn "beispiel-porno.com" auf der Liste steht.
 */
object Blocklist {
    @Volatile
    private var hashes: LongArray? = null

    val size: Int get() = hashes?.size ?: 0

    fun load(context: Context) {
        if (hashes != null) return
        synchronized(this) {
            if (hashes != null) return
            context.assets.open("blocklist.bin").use { loadFrom(it) }
        }
    }

    fun loadFrom(input: InputStream) {
        DataInputStream(BufferedInputStream(input, 1 shl 16)).use { inp ->
            val n = inp.readInt()
            val arr = LongArray(n)
            for (i in 0 until n) arr[i] = inp.readLong()
            hashes = arr
        }
    }

    fun fnv1a(s: String): Long {
        var h = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
        for (b in s.toByteArray(Charsets.UTF_8)) {
            h = h xor (b.toLong() and 0xff)
            h *= 0x100000001b3L
        }
        return h
    }

    fun isBlocked(domain: String): Boolean {
        val arr = hashes ?: return false
        var d = domain.lowercase().trimEnd('.')
        while (d.contains('.')) {
            if (Arrays.binarySearch(arr, fnv1a(d)) >= 0) return true
            d = d.substring(d.indexOf('.') + 1)
        }
        return false
    }
}
