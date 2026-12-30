package com.calondokter.jangkau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class PanggilanTest {
    private val p = Panggilan(kasusId = "1", nomor = 7, pemanggilUid = "faskes", dibuatPada = Date(1_000))

    @Test fun hanyaPanggilanBaruDariOrangLainYangBerdering() {
        assertEquals(p, berdering(listOf(p), "dokter", 30_000))
        assertNull("panggilan sendiri", berdering(listOf(p), "faskes", 30_000))
        assertNull("sudah dijawab", berdering(listOf(p.copy(jawaban = "x")), "dokter", 30_000))
        assertNull("sisa panggilan lama", berdering(listOf(p), "dokter", 500_000))
    }
}
