package com.calondokter.jangkau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DokterTest {
    private val d = Dokter(nama = "dr. Uji, Sp.A", spesialis = "Anak", nomorStr = "STR-1", nomorSip = "SIP-1", telepon = "081200000009")

    @Test fun hanyaAkunAktifYangBolehMasuk() = StatusAkun.SEMUA.forEach {
        if (it == StatusAkun.AKTIF) assertNull(alasanBelumAktif(it, "")) else assertNotNull(it, alasanBelumAktif(it, ""))
    }
    @Test fun alasanPenolakanDitampilkan() =
        assertEquals("Akun ditolak: STR kedaluwarsa", alasanBelumAktif(StatusAkun.DITOLAK, "STR kedaluwarsa"))

    @Test fun isian() {
        assertNull(periksaIsian(d))
        listOf(d.copy(nama = " "), d.copy(spesialis = ""), d.copy(nomorStr = ""), d.copy(nomorSip = ""), d.copy(telepon = "0812"))
            .forEach { assertNotNull(it.toString(), periksaIsian(it)) }
    }

    @Test fun login() {
        assertNull(periksaLogin("a@b.id", "12345678"))
        listOf("a@b" to "12345678", "ab.id" to "12345678", "" to "12345678", "a@b.id" to "1234567").forEach { (e, s) -> assertNotNull(periksaLogin(e, s)) }
    }
}
