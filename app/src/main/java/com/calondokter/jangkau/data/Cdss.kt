package com.calondokter.jangkau.data

enum class Prioritas(val label: String) { DARURAT("Darurat"), SEGERA("Perlu segera"), BIASA("Biasa") }

data class HasilCdss(val prioritas: Prioritas, val alasan: List<String>)

/**
 * Aturan prioritas kasus (CDSS berbasis aturan, unsolicited advice).
 * shortcut: ambang masih aturan contoh dari pedoman umum, divalidasi dokter sebelum dipakai nyata.
 */
fun nilaiPrioritas(
    sistolik: Int?, diastolik: Int?, suhu: Double?, gulaDarah: Int?,
    sesakNapas: Boolean, penurunanKesadaran: Boolean,
): HasilCdss {
    val darurat = buildList {
        if ((sistolik ?: 0) >= 180 || (diastolik ?: 0) >= 120) add("Tensi ≥ 180/120 (krisis hipertensi)")
        if (gulaDarah != null && gulaDarah < 54) add("Gula darah < 54 mg/dL (hipoglikemia berat)")
        if ((gulaDarah ?: 0) >= 400) add("Gula darah ≥ 400 mg/dL")
        if ((suhu ?: 0.0) >= 40.0) add("Suhu ≥ 40 °C")
        if (sesakNapas) add("Sesak napas")
        if (penurunanKesadaran) add("Penurunan kesadaran")
    }
    if (darurat.isNotEmpty()) return HasilCdss(Prioritas.DARURAT, darurat)
    val segera = buildList {
        if ((sistolik ?: 0) >= 160 || (diastolik ?: 0) >= 100) add("Tensi ≥ 160/100")
        if (gulaDarah != null && gulaDarah < 70) add("Gula darah < 70 mg/dL")
        if ((gulaDarah ?: 0) >= 250) add("Gula darah ≥ 250 mg/dL")
        if ((suhu ?: 0.0) >= 38.5) add("Suhu ≥ 38,5 °C")
    }
    if (segera.isNotEmpty()) return HasilCdss(Prioritas.SEGERA, segera)
    return HasilCdss(Prioritas.BIASA, listOf("Tanda vital tidak melewati ambang bahaya"))
}

/** NIK Indonesia: tepat 16 digit angka. */
fun nikValid(nik: String) = nik.length == 16 && nik.all { it.isDigit() }

/** Tampilkan NIK sebagian, mis. 3404********0001. */
fun samarkanNik(nik: String) = if (nik.length == 16) nik.take(4) + "********" + nik.takeLast(4) else nik
