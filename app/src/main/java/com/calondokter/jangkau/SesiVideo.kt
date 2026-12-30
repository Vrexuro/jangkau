package com.calondokter.jangkau

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.calondokter.jangkau.data.Awan
import com.calondokter.jangkau.data.Kasus
import com.calondokter.jangkau.data.Panggilan
import com.calondokter.jangkau.data.pesanGalat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.webrtc.AudioSource
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.io.IOException
import kotlin.random.Random

private const val BATAS_SAMBUNG = 45_000L

/**
 * Satu video call. Gambar dan suara mengalir langsung antar HP (WebRTC);
 * Firestore hanya mengantar satu tawaran dan satu jawaban.
 */
class SesiVideo(private val ctx: Context, private val awan: Awan, induk: CoroutineScope) {
    var status by mutableStateOf("Menyiapkan kamera…")
        private set
    /** Terisi saat panggilan berakhir: kalimat untuk pengguna, boleh kosong. */
    var selesai by mutableStateOf<String?>(null)
        private set
    var videoLawan by mutableStateOf<VideoTrack?>(null)
        private set
    var mikrofon by mutableStateOf(true)
        private set
    var kameraDepan by mutableStateOf(true)
        private set

    private val pekerjaan = Job(induk.coroutineContext[Job])
    private val lingkup = CoroutineScope(induk.coroutineContext + pekerjaan)
    private var ditutup = false
    private var tersambung = false
    private var panggilan: Panggilan? = null

    val egl: EglBase = EglBase.create()
    private val pabrik: PeerConnectionFactory
    private val kamera: CameraVideoCapturer?
    private val sumberVideo: VideoSource
    private val sumberSuara: AudioSource
    private val pembantu = SurfaceTextureHelper.create("kamera", egl.eglBaseContext)
    val videoSaya: VideoTrack
    private val koneksi: PeerConnection
    private val rutePenuh = CompletableDeferred<Unit>()
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx).createInitializationOptions())
        pabrik = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        val daftarKamera = Camera2Enumerator(ctx)
        val nama = daftarKamera.deviceNames.let { d -> d.firstOrNull(daftarKamera::isFrontFacing) ?: d.firstOrNull() }
        kameraDepan = nama != null && daftarKamera.isFrontFacing(nama)
        kamera = nama?.let { daftarKamera.createCapturer(it, null) }
        sumberVideo = pabrik.createVideoSource(false)
        kamera?.initialize(pembantu, ctx, sumberVideo.capturerObserver)
        videoSaya = pabrik.createVideoTrack("video", sumberVideo)
        sumberSuara = pabrik.createAudioSource(MediaConstraints())
        val suara = pabrik.createAudioTrack("suara", sumberSuara)

        // shortcut: hanya STUN, jadi sebagian jaringan seluler tidak bisa tersambung; tambah server TURN kalau itu sering terjadi.
        val server = mutableListOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        if (BuildConfig.SERVER_UJI.isNotEmpty())
            server += PeerConnection.IceServer.builder("turn:10.0.2.2:3478").setUsername("uji").setPassword("uji").createIceServer()
        koneksi = pabrik.createPeerConnection(PeerConnection.RTCConfiguration(server), Pengamat()) ?: throw IOException("Video call tidak didukung HP ini")
        koneksi.addTrack(videoSaya, listOf("jangkau"))
        koneksi.addTrack(suara, listOf("jangkau"))

        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= 31)
            audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }?.let(audio::setCommunicationDevice)
        else @Suppress("DEPRECATION") run { audio.isSpeakerphoneOn = true }
    }

    fun panggil(kasus: Kasus, nama: String) = jalankan {
        val tawaran = siapkan { koneksi.createOffer(it, MediaConstraints()) }
        val p = Panggilan(
            kasusId = kasus.id.toString(), nomor = Random.nextLong(1, Long.MAX_VALUE), faskesUid = kasus.faskesUid,
            spesialis = kasus.spesialis, pemanggilUid = awan.uid.orEmpty(), pemanggil = nama, tawaran = tawaran,
        )
        awan.mulaiPanggilan(p)
        panggilan = p
        status = "Memanggil…"
        ikuti(p)
    }

    fun jawab(p: Panggilan) = jalankan {
        status = "Menyambungkan…"
        terapkan(SessionDescription.Type.OFFER, p.tawaran)
        awan.jawabPanggilan(p, siapkan { koneksi.createAnswer(it, MediaConstraints()) })
        panggilan = p
        ikuti(p)
    }

    private suspend fun ikuti(p: Panggilan) {
        lingkup.launch {
            delay(BATAS_SAMBUNG)
            if (!tersambung) tutup(if (koneksi.remoteDescription == null) "Panggilan tidak dijawab" else GAGAL)
        }
        awan.pantauPanggilan(p.kasusId).collect { kini ->
            if (kini?.nomor != p.nomor) tutup("Panggilan berakhir")
            else if (kini.jawaban != null && koneksi.remoteDescription == null) {
                status = "Menyambungkan…"
                terapkan(SessionDescription.Type.ANSWER, kini.jawaban)
            }
        }
    }

    private fun jalankan(blok: suspend () -> Unit) {
        lingkup.launch {
            try { blok() } catch (e: Exception) { if (e is CancellationException) throw e; tutup(pesanGalat(e)) }
        }
    }

    /** Membuat deskripsi lokal, lalu menunggu semua alamat jaringan terkumpul supaya cukup satu kali kirim. */
    private suspend fun siapkan(buat: (SdpObserver) -> Unit): String {
        val hasil = CompletableDeferred<SessionDescription>()
        buat(object : PenungguSdp() {
            override fun onCreateSuccess(s: SessionDescription) { hasil.complete(s) }
            override fun onCreateFailure(e: String?) { hasil.completeExceptionally(IOException(e)) }
        })
        val lokal = hasil.await()
        pasang { koneksi.setLocalDescription(it, lokal) }
        withTimeoutOrNull(5_000) { rutePenuh.await() }
        return koneksi.localDescription.description
    }

    private suspend fun terapkan(jenis: SessionDescription.Type, isi: String) = pasang { koneksi.setRemoteDescription(it, SessionDescription(jenis, isi)) }

    private suspend fun pasang(atur: (SdpObserver) -> Unit) {
        val beres = CompletableDeferred<Unit>()
        atur(object : PenungguSdp() {
            override fun onSetSuccess() { beres.complete(Unit) }
            override fun onSetFailure(e: String?) { beres.completeExceptionally(IOException(e)) }
        })
        beres.await()
    }

    fun nyalakanKamera() { if (!ditutup) kamera?.startCapture(1280, 720, 24) }
    fun matikanKamera() { if (!ditutup) kamera?.stopCapture() }
    fun ubahMikrofon() {
        mikrofon = !mikrofon
        audio.isMicrophoneMute = !mikrofon
    }
    fun gantiKamera() {
        if (!ditutup) kamera?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(depan: Boolean) { kameraDepan = depan }
            override fun onCameraSwitchError(e: String?) = Unit
        })
    }

    /** Harus dipanggil dari thread utama. */
    fun tutup(alasan: String = "") {
        if (ditutup) return
        ditutup = true
        pekerjaan.cancel()
        panggilan?.let(awan::akhiriPanggilan)
        videoLawan = null
        kamera?.stopCapture()
        kamera?.dispose()
        koneksi.dispose()
        sumberVideo.dispose()
        sumberSuara.dispose()
        pembantu.dispose()
        pabrik.dispose()
        egl.release()
        audio.isMicrophoneMute = false
        if (Build.VERSION.SDK_INT >= 31) audio.clearCommunicationDevice()
        else @Suppress("DEPRECATION") run { audio.isSpeakerphoneOn = false }
        audio.mode = AudioManager.MODE_NORMAL
        selesai = alasan
    }

    /** Dipanggil dari thread WebRTC, jadi perubahan dipindah ke [lingkup] (thread utama). */
    private inner class Pengamat : PeerConnection.Observer {
        override fun onIceGatheringChange(s: PeerConnection.IceGatheringState) { if (s == PeerConnection.IceGatheringState.COMPLETE) rutePenuh.complete(Unit) }
        override fun onTrack(t: RtpTransceiver) { (t.receiver.track() as? VideoTrack)?.let { v -> lingkup.launch { videoLawan = v } } }
        override fun onConnectionChange(s: PeerConnection.PeerConnectionState) {
            lingkup.launch {
                when (s) {
                    PeerConnection.PeerConnectionState.CONNECTED -> { tersambung = true; status = "Tersambung" }
                    PeerConnection.PeerConnectionState.DISCONNECTED -> status = "Sinyal terputus, menunggu…"
                    PeerConnection.PeerConnectionState.FAILED -> tutup(if (tersambung) "Video call terputus. Lanjutkan lewat chat atau telepon." else GAGAL)
                    else -> Unit
                }
            }
        }
        override fun onSignalingChange(s: PeerConnection.SignalingState?) = Unit
        override fun onIceConnectionChange(s: PeerConnection.IceConnectionState?) = Unit
        override fun onIceConnectionReceivingChange(b: Boolean) = Unit
        override fun onIceCandidate(c: IceCandidate?) = Unit
        override fun onIceCandidatesRemoved(c: Array<out IceCandidate>?) = Unit
        override fun onAddStream(s: MediaStream?) = Unit
        override fun onRemoveStream(s: MediaStream?) = Unit
        override fun onDataChannel(d: DataChannel?) = Unit
        override fun onRenegotiationNeeded() = Unit
    }

    private companion object { const val GAGAL = "Video call tidak bisa tersambung di jaringan ini. Gunakan chat atau telepon." }
}

private open class PenungguSdp : SdpObserver {
    override fun onCreateSuccess(s: SessionDescription) = Unit
    override fun onCreateFailure(e: String?) = Unit
    override fun onSetSuccess() = Unit
    override fun onSetFailure(e: String?) = Unit
}
