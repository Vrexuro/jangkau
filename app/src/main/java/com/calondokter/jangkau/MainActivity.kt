package com.calondokter.jangkau

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.calondokter.jangkau.ui.JangkauTheme
import com.calondokter.jangkau.ui.LayarAntrean
import com.calondokter.jangkau.ui.LayarBerandaNakes
import com.calondokter.jangkau.ui.LayarDetailKasus
import com.calondokter.jangkau.ui.LayarJawabKasus
import com.calondokter.jangkau.ui.LayarKasusBaru
import com.calondokter.jangkau.ui.LayarMasuk
import com.calondokter.jangkau.ui.LayarPasien
import com.calondokter.jangkau.ui.LayarPilihPeran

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
    LaunchedEffect(vm.galat) { vm.galat?.let { snackbar.showSnackbar(it); vm.galat = null } }
    val keluar = { vm.keluar(); nav.keAwal("peran") }
    Box {
    NavHost(nav, startDestination = "peran") {
        composable("peran") { LayarPilihPeran({ nav.navigate("masuk-nakes") }, { nav.navigate("masuk-dokter") }) }
        composable("masuk-nakes") {
            LayarMasuk(
                "Masuk Petugas", "Akun faskes: $FASKES_DEMO. Pilih nama Anda lalu masukkan PIN.",
                PETUGAS.map { it.nama to it.profesi }, { nav.popBackStack() },
            ) { i, pin -> vm.masukNakes(PETUGAS[i], pin).also { if (it) nav.keAwal("beranda") } }
        }
        composable("masuk-dokter") {
            LayarMasuk(
                "Masuk Dokter Spesialis", "Pilih akun Anda lalu masukkan PIN.",
                DOKTER.map { it.nama to it.spesialis }, { nav.popBackStack() },
            ) { i, pin -> vm.masukDokter(DOKTER[i], pin).also { if (it) nav.keAwal("antrean") } }
        }
        composable("beranda") {
            LayarBerandaNakes(vm, { nav.navigate("kasus/$it") }, { nav.navigate("pasien/$it") }, { nav.navigate("pasien/${it.ifEmpty { "baru" }}") }, keluar)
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
            LayarDetailKasus(vm, e.arguments?.getString("id")!!.toLong(), { nav.popBackStack() }) { nav.navigate("jawab/$it") }
        }
        composable("antrean") { LayarAntrean(vm, { nav.navigate("kasus/$it") }, keluar) }
        composable("jawab/{id}") { e ->
            LayarJawabKasus(vm, e.arguments?.getString("id")!!.toLong(), { nav.popBackStack() }) { nav.popBackStack() }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}
