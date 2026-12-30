package com.calondokter.jangkau

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.calondokter.jangkau.data.pesanGalat
import com.calondokter.jangkau.ui.DialogPanggilanMasuk
import com.calondokter.jangkau.ui.JangkauTheme
import com.calondokter.jangkau.ui.LayarAkunDokter
import com.calondokter.jangkau.ui.LayarAkunFaskes
import com.calondokter.jangkau.ui.LayarAntrean
import com.calondokter.jangkau.ui.LayarBerandaNakes
import com.calondokter.jangkau.ui.LayarDetailKasus
import com.calondokter.jangkau.ui.LayarJawabKasus
import com.calondokter.jangkau.ui.LayarKasusBaru
import com.calondokter.jangkau.ui.LayarMasukAkun
import com.calondokter.jangkau.ui.LayarPasien
import com.calondokter.jangkau.ui.LayarPilihPeran
import com.calondokter.jangkau.ui.LayarPilihPetugas
import com.calondokter.jangkau.ui.LayarTambahPetugas
import com.calondokter.jangkau.ui.LayarVerifikasi
import com.calondokter.jangkau.ui.LayarVideo
import kotlinx.coroutines.flow.catch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { JangkauTheme { JangkauApp() } }
    }
}

private fun NavHostController.keAwal(rute: String) = navigate(rute) { popUpTo(0) { inclusive = true } }

@Composable
fun JangkauApp(vm: JangkauViewModel = viewModel()) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.info) { vm.info?.let { snackbar.showSnackbar(it); vm.info = null } }
    val keluar = { vm.keluarAkun(); nav.keAwal("peran") }
    // Akun dinonaktifkan admin saat sedang dipakai: sesi hilang, kembali ke awal.
    val masuk = vm.sesi != null || vm.faskes != null
    var pernahMasuk by remember { mutableStateOf(false) }
    LaunchedEffect(masuk) {
        if (masuk) pernahMasuk = true else if (pernahMasuk) { pernahMasuk = false; nav.keAwal("peran") }
    }
    Box(Modifier.imePadding()) {
    NavHost(nav, startDestination = "peran") {
        composable("peran") { LayarPilihPeran({ nav.navigate("masuk-nakes") }, { nav.navigate("masuk-dokter") }, { nav.navigate("masuk-admin") }) }
        composable("masuk-nakes") {
            LayarMasukAkun(
                vm, Peran.FASKES, "Masuk Faskes", "Satu akun dipakai bersama oleh semua petugas di faskes Anda.",
                { nav.popBackStack() }, { nav.navigate("akun-faskes/baru") },
            ) { nav.navigate("petugas") { popUpTo("peran") } }
        }
        composable("petugas") {
            val f = vm.faskes ?: return@composable
            val petugas by remember(f.uid) { vm.awan.petugas(f.uid).catch { vm.info = pesanGalat(it) } }.collectAsState(initial = emptyList())
            LayarPilihPetugas(
                f.nama, "Pilih nama Anda lalu masukkan PIN.", petugas.map { it.nama to it.profesi }, { nav.keAwal("peran") }, keluar,
            ) { i, pin -> vm.masukPetugas(petugas[i], pin).also { if (it == null) nav.keAwal("beranda") } }
        }
        composable("petugas/baru") { LayarTambahPetugas(vm) { nav.popBackStack() } }
        composable("masuk-dokter") {
            LayarMasukAkun(
                vm, Peran.DOKTER, "Masuk Dokter Spesialis", "Masuk dengan akun yang sudah diverifikasi admin RS pengampu.",
                { nav.popBackStack() }, { nav.navigate("akun/baru") },
            ) { nav.keAwal("antrean") }
        }
        composable("masuk-admin") {
            LayarMasukAkun(
                vm, Peran.ADMIN, "Masuk Admin", "Untuk petugas RS pengampu yang memeriksa akun dokter dan faskes.",
                { nav.popBackStack() }, null,
            ) { nav.keAwal("verifikasi") }
        }
        composable("verifikasi") { LayarVerifikasi(vm, { nav.navigate(it) }, keluar) }
        composable("akun-faskes/{uid}") { e ->
            LayarAkunFaskes(vm, e.arguments?.getString("uid").takeIf { it != "baru" }, { nav.popBackStack() }) { nav.popBackStack() }
        }
        composable("akun/{uid}") { e ->
            LayarAkunDokter(vm, e.arguments?.getString("uid").takeIf { it != "baru" }, { nav.popBackStack() }) { nav.popBackStack() }
        }
        composable("beranda") {
            LayarBerandaNakes(vm, { nav.navigate("kasus/$it") }, { nav.navigate("pasien/$it") }, { nav.navigate("pasien/${it.ifEmpty { "baru" }}") }, { nav.navigate("petugas/baru") }) {
                nav.navigate("petugas") { popUpTo(0) { inclusive = true } }; vm.gantiPetugas()
            }
        }
        composable("pasien/{nik}") { e ->
            LayarPasien(vm, e.arguments?.getString("nik").orEmpty().takeIf { it != "baru" }.orEmpty(), { nav.popBackStack() },
                { nav.navigate("kasus-baru/$it") }, { nav.navigate("kasus/$it") })
        }
        composable("kasus-baru/{nik}") { e ->
            LayarKasusBaru(vm, e.arguments?.getString("nik").orEmpty(), { nav.popBackStack() }) { id ->
                nav.navigate("kasus/$id") { popUpTo("beranda") }
            }
        }
        composable("kasus/{id}") { e ->
            LayarDetailKasus(vm, e.arguments?.getString("id")!!.toLong(), { nav.popBackStack() }, { nav.navigate("jawab/$it") }) { nav.navigate("video/$it") }
        }
        composable("video/{id}") { e ->
            LayarVideo(vm, e.arguments?.getString("id")!!.toLong()) { nav.popBackStack("video/{id}", inclusive = true) }
        }
        composable("antrean") { LayarAntrean(vm, { nav.navigate("kasus/$it") }, keluar) }
        composable("jawab/{id}") { e ->
            LayarJawabKasus(vm, e.arguments?.getString("id")!!.toLong(), { nav.popBackStack() }) { nav.popBackStack() }
        }
    }
    vm.panggilanMasuk?.takeIf { vm.sesi != null && vm.video == null }?.let { p ->
        DialogPanggilanMasuk(p, { vm.tanggapiPanggilan(true); nav.navigate("video/${p.kasusId}") }) { vm.tanggapiPanggilan(false) }
    }
    vm.peringatan?.let {
        AlertDialog({ vm.peringatan = null }, { Button({ vm.peringatan = null }) { Text("Mengerti") } }, text = { Text(it) })
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}
