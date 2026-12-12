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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

/** L-01 Pilih peran */
@Composable
fun LayarPilihPeran(keNakes: () -> Unit, keDokter: () -> Unit) {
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
        }
    }
}

/** L-02 (petugas faskes, akun bersama + PIN) dan L-07 (dokter spesialis) memakai layar yang sama. */
@Composable
fun LayarMasuk(
    judul: String,
    keterangan: String,
    nama: List<Pair<String, String>>, // (nama, keterangan)
    kembali: () -> Unit,
    masuk: (index: Int, pin: String) -> Boolean,
) {
    var pilih by rememberSaveable { mutableStateOf(0) }
    var pin by rememberSaveable { mutableStateOf("") }
    var salah by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = { BarAtas(judul, kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4A5370))
            nama.forEachIndexed { i, (n, ket) ->
                Card(
                    Modifier.fillMaxWidth().selectable(selected = pilih == i, onClick = { pilih = i; salah = false }),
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
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; salah = false } },
                label = { Text("PIN") },
                isError = salah,
                supportingText = { if (salah) Text("PIN salah") else Text("4–6 digit angka") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { salah = !masuk(pilih, pin); if (salah) pin = "" },
                enabled = pin.length >= 4,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Masuk") }
        }
    }
}
