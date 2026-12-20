package de.omaturbo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import kotlin.random.Random

class Sha256Test {
    @Test
    fun knownTestVector() {
        // FIPS 180-2 test vector for "abc"
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.hex("abc".toByteArray()),
        )
    }

    @Test
    fun streamingMatchesOneShotForLargeFiles() {
        val data = Random(1).nextBytes(500_000) // larger than the 64 KB read buffer
        assertEquals(Sha256.hex(data), Sha256.hex(ByteArrayInputStream(data)))
    }

    @Test
    fun oneChangedByteGivesDifferentHash() {
        val a = Random(2).nextBytes(10_000)
        val b = a.copyOf().also { it[5000] = (it[5000] + 1).toByte() }
        assertNotEquals(Sha256.hex(a), Sha256.hex(b))
    }
}
