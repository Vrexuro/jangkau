package com.calondokter.jangkau.ui

import android.Manifest
import android.media.RingtoneManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import com.calondokter.jangkau.JangkauViewModel
import com.calondokter.jangkau.SesiVideo
import com.calondokter.jangkau.data.Panggilan
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

private val IZIN = buildList {
    add(Manifest.permission.CAMERA)
    add(Manifest.permission.RECORD_AUDIO)
    // Android 17: tanpa izin ini, dua HP di Wi-Fi yang sama tidak bisa saling terhubung.
    if (Build.VERSION.SDK_INT >= 37) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
}.toTypedArray()

/** L-14 Video call. Berakhir saat layar ini ditutup. */
@Composable
fun LayarVideo(vm: JangkauViewModel, kasusId: Long, kembali: () -> Unit) {
    val video = vm.video
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { hasil ->
        if (hasil[Manifest.permission.CAMERA] == true && hasil[Manifest.permission.RECORD_AUDIO] == true) vm.mulaiVideo(kasusId, kembali)
        else { vm.info = "Video call butuh izin kamera dan mikrofon"; vm.akhiriVideo(); kembali() }
    }
    LaunchedEffect(Unit) { if (vm.video == null) izin.launch(IZIN) }
    LaunchedEffect(video?.selesai) {
        val alasan = video?.selesai ?: return@LaunchedEffect
        if (alasan.isNotEmpty()) vm.info = alasan
        vm.akhiriVideo()
        kembali()
    }
    BackHandler { video?.tutup() ?: kembali() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (video == null || video.selesai != null) return@Box
        LifecycleStartEffect(video) { video.nyalakanKamera(); onStopOrDispose { video.matikanKamera() } }
        video.videoLawan?.let { Gambar(video, it, Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Text(video.status, Modifier.background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White)
            Gambar(video, video.videoSaya, Modifier.align(Alignment.TopEnd).size(110.dp, 150.dp), cermin = video.kameraDepan, depan = true)
            Row(Modifier.align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ video.ubahMikrofon() }) { Text(if (video.mikrofon) "Bisukan" else "Suarakan") }
                Button({ video.gantiKamera() }) { Text("Ganti kamera") }
                Button({ video.tutup() }, colors = ButtonDefaults.buttonColors(containerColor = Merah)) { Text("Akhiri") }
            }
        }
    }
}

@Composable
private fun Gambar(video: SesiVideo, sumber: VideoTrack, modifier: Modifier, cermin: Boolean = false, depan: Boolean = false) = key(sumber) {
    AndroidView(
        factory = { c ->
            SurfaceViewRenderer(c).apply {
                init(video.egl.eglBaseContext, null)
                setZOrderMediaOverlay(depan)
                setScalingType(if (depan) RendererCommon.ScalingType.SCALE_ASPECT_FILL else RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                keepScreenOn = true
                sumber.addSink(this)
            }
        },
        update = { it.setMirror(cermin) },
        onRelease = {
            // Kalau panggilan sudah ditutup, WebRTC sudah melepas sumbernya sendiri.
            if (video.selesai == null) sumber.removeSink(it)
            it.release()
        },
        modifier = modifier,
    )
}

/** Muncul di layar mana pun selama aplikasi terbuka. */
@Composable
fun DialogPanggilanMasuk(p: Panggilan, terima: () -> Unit, abaikan: () -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(p.nomor) {
        val nada = RingtoneManager.getRingtone(ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
        nada?.play()
        onDispose { nada?.stop() }
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Panggilan video") },
        text = { Text("${p.pemanggil} ingin membahas satu kasus ${p.spesialis} dengan Anda.") },
        confirmButton = { Button(terima) { Text("Terima") } },
        dismissButton = { TextButton(abaikan) { Text("Abaikan") } },
    )
}
