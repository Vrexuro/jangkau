package com.calondokter.jangkau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FaskesTest {
    private val f = Faskes(kode = "K-1", nama = "Klinik Uji", jenis = "Klinik", telepon = "0274000000")
    private val p = Petugas(nama = "Ners Uji", profesi = "Perawat", pin = "1234")

    @Test fun isian() {
        assertNull(periksaIsian(f))
        assertNull(periksaIsian(p))
        listOf(f.copy(kode = ""), f.copy(nama = " "), f.copy(jenis = ""), f.copy(telepon = "02a4")).forEach { assertNotNull(periksaIsian(it)) }
        listOf(p.copy(nama = ""), p.copy(profesi = ""), p.copy(pin = "1")).forEach { assertNotNull(periksaIsian(it)) }
    }

    @Test fun ukuranFoto() {
        assertEquals(1, pembagiUkuran(1000, 800))
        assertEquals(2, pembagiUkuran(4000, 3000))
        assertEquals(4, pembagiUkuran(3000, 6000))
    }
}
