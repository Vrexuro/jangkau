package com.calondokter.jangkau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CdssTest {
    private fun p(sis: Int? = null, dia: Int? = null, suhu: Double? = null, gula: Int? = null, sesak: Boolean = false, sadar: Boolean = false) =
        nilaiPrioritas(sis, dia, suhu, gula, sesak, sadar).prioritas

    @Test fun krisisHipertensiDarurat() = assertEquals(Prioritas.DARURAT, p(185, 110))
    @Test fun diastolik120Darurat() = assertEquals(Prioritas.DARURAT, p(150, 120))
    @Test fun sesakNapasDarurat() = assertEquals(Prioritas.DARURAT, p(sesak = true))
    @Test fun hipoglikemiaBeratDarurat() = assertEquals(Prioritas.DARURAT, p(gula = 50))
    @Test fun hipertensiTahap2Segera() = assertEquals(Prioritas.SEGERA, p(165, 95))
    @Test fun demamTinggiSegera() = assertEquals(Prioritas.SEGERA, p(suhu = 38.5))
    @Test fun normalBiasa() = assertEquals(Prioritas.BIASA, p(120, 80, 36.8, 110))
    @Test fun dataKosongBiasa() = assertEquals(Prioritas.BIASA, p())

    @Test fun nik() {
        assertTrue(nikValid("3404123456780001"))
        assertFalse(nikValid("340412345678000"))
        assertFalse(nikValid("34041234567800a1"))
        assertEquals("3404********0001", samarkanNik("3404123456780001"))
    }
}
