package com.calondokter.jangkau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calondokter.jangkau.JangkauViewModel
import com.calondokter.jangkau.Peran

/** L-01 Pilih peran */
@Composable
fun LayarPilihPeran(keNakes: () -> Unit, keDokter: () -> Unit, keAdmin: () -> Unit) {
    Scaffold { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Jangkau", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Navy)
            Text(
                "Dokter spesialis dalam jangkauan, di mana pun pasien Anda berada.",
                style = MaterialTheme.typography.bodyLarge, color = Color(0xFF4A5370),
            )
            Spacer(Modifier.height(40.dp))
            Text("Masuk sebagai", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Button(onClick = keNakes, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Tenaga Kesehatan Faskes")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = keDokter, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Dokter Spesialis")
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = keAdmin, modifier = Modifier.fillMaxWidth()) { Text("Admin RS Pengampu") }
        }
    }
}

/** Email dan kata sandi akun faskes (L-02), dokter (L-07), dan admin. */
@Composable
fun LayarMasukAkun(
    vm: JangkauViewModel, peran: Peran, judul: String, keterangan: String,
    kembali: () -> Unit, daftar: (() -> Unit)?, berhasil: () -> Unit,
) {
    var memeriksa by rememberSaveable { mutableStateOf(true) }
    var email by rememberSaveable { mutableStateOf("") }
    var sandi by remember { mutableStateOf("") }
    var salah by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(peran) { if (memeriksa) vm.lanjutkan(peran) { siap -> if (siap) berhasil() else memeriksa = false } }
    Scaffold(topBar = { BarAtas(judul, kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4A5370))
            if (memeriksa) LinearProgressIndicator(Modifier.fillMaxWidth())
            IsianLogin(email, { email = it; salah = null }, sandi, { sandi = it; salah = null }, !memeriksa)
            salah?.let { Text(it, color = Merah, fontWeight = FontWeight.Bold) }
            Button(
                onClick = {
                    memeriksa = true
                    vm.masuk(peran, email, sandi) { alasan -> memeriksa = false; salah = alasan; if (alasan == null) berhasil() else sandi = "" }
                },
                enabled = !memeriksa && email.isNotBlank() && sandi.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Masuk") }
            TextButton({ vm.lupaSandi(email) }, Modifier.fillMaxWidth(), enabled = !memeriksa && email.isNotBlank()) { Text("Lupa kata sandi") }
            if (daftar != null) TextButton(onClick = daftar, modifier = Modifier.fillMaxWidth()) { Text("Belum punya akun? Daftar") }
        }
    }
}

@Composable
fun IsianLogin(email: String, ubahEmail: (String) -> Unit, sandi: String, ubahSandi: (String) -> Unit, aktif: Boolean = true) {
    OutlinedTextField(
        email, ubahEmail, label = { Text("Email") }, enabled = aktif, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        sandi, ubahSandi, label = { Text("Kata sandi") }, enabled = aktif, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
    )
}

/** Pilih petugas dan PIN di dalam akun faskes yang sudah masuk. */
@Composable
fun LayarPilihPetugas(
    judul: String,
    keterangan: String,
    nama: List<Pair<String, String>>, // (nama, keterangan)
    kembali: () -> Unit,
    keluarAkun: () -> Unit,
    masuk: (index: Int, pin: String) -> String?, // alasan gagal, null = berhasil
) {
    var pilih by rememberSaveable { mutableStateOf(0) }
    var pin by rememberSaveable { mutableStateOf("") }
    var salah by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(topBar = { BarAtas(judul, kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4A5370))
            nama.forEachIndexed { i, (n, ket) ->
                Card(
                    Modifier.fillMaxWidth().selectable(selected = pilih == i, onClick = { pilih = i; salah = null }),
                    colors = CardDefaults.cardColors(containerColor = if (pilih == i) MaterialTheme.colorScheme.surfaceVariant else Color.White),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = pilih == i, onClick = null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(n, fontWeight = FontWeight.Bold)
                            Text(ket, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5370))
                        }
                    }
                }
            }
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; salah = null } },
                label = { Text("PIN") },
                isError = salah != null,
                supportingText = { Text(salah ?: "4–6 digit angka") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { salah = masuk(pilih, pin); if (salah != null) pin = "" },
                enabled = pin.length >= 4 && pilih in nama.indices,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Masuk") }
            TextButton(onClick = keluarAkun, modifier = Modifier.fillMaxWidth()) { Text("Keluar dari akun faskes") }
        }
    }
}
