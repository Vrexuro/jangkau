// Uji firestore.rules di server lokal: npm install, lalu npm test (butuh Java).
import { before, after, beforeEach, test } from 'node:test'
import { readFileSync } from 'node:fs'
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing'
import { doc, getDoc, setDoc, updateDoc, deleteDoc, getDocs, collection, query, where, writeBatch, Bytes } from 'firebase/firestore'

let env
const NIK = '3404125507650002'
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore()
const dokter = (o = {}) => ({ nama: 'dr. A', spesialis: 'Anak', status: 'Aktif', catatan: '', diperiksaOleh: null, diperiksaPada: null, ketersediaan: 'Tersedia', ...o })
const faskes = (o = {}) => ({ nama: 'Klinik', kode: 'K1', status: 'Aktif', catatan: '', diperiksaOleh: null, diperiksaPada: null, ...o })
const pasien = (o = {}) => ({ nik: NIK, nama: 'P', setujuBerbagiData: true, versi: 1, ...o })
const kasus = (o = {}) => ({ id: 1, faskesUid: 'f1', faskes: 'Klinik', spesialis: 'Anak', status: 'Menunggu jawaban', dokter: null, diagnosis: null, prioritas: 'BIASA', pasien: pasien(), ...o })
const jawaban = { status: 'Dijawab', dokter: 'dr. A', diagnosis: 'x', saran: 'y', keputusan: 'z', dijawabPada: 1 }

before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-jangkau', firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') } })
})
after(() => env.cleanup())
beforeEach(async () => {
  await env.clearFirestore()
  await env.withSecurityRulesDisabled(async (c) => {
    const d = c.firestore()
    await setDoc(doc(d, 'admin/adm'), { nama: 'Admin' })
    await setDoc(doc(d, 'dokter/anak'), dokter())
    await setDoc(doc(d, 'dokter/saraf'), dokter({ nama: 'dr. S', spesialis: 'Saraf' }))
    await setDoc(doc(d, 'dokter/tunggu'), dokter({ status: 'Menunggu verifikasi' }))
    await setDoc(doc(d, 'faskes/f1'), faskes())
    await setDoc(doc(d, 'faskes/f2'), faskes({ nama: 'Lain' }))
    await setDoc(doc(d, 'faskes/ftunggu'), faskes({ status: 'Menunggu verifikasi' }))
    await setDoc(doc(d, 'faskes/f1/petugas/p1'), { nama: 'Wati', pin: '1234' })
    await setDoc(doc(d, `pasien/${NIK}`), pasien())
    await setDoc(doc(d, 'kasus/1'), kasus())
    await setDoc(doc(d, 'foto/1'), { faskesUid: 'f1', spesialis: 'Anak', isi: Bytes.fromUint8Array(new Uint8Array(3)) })
  })
})

test('tanpa login semua ditolak', async () => {
  for (const p of ['admin/adm', 'dokter/anak', 'faskes/f1', `pasien/${NIK}`, 'kasus/1', 'foto/1']) await assertFails(getDoc(doc(db(), p)))
})
test('pendaftar tidak bisa mengaktifkan diri sendiri atau menjadi admin', async () => {
  await assertSucceeds(setDoc(doc(db('baru'), 'dokter/baru'), dokter({ status: 'Menunggu verifikasi' })))
  await assertFails(setDoc(doc(db('baru2'), 'dokter/baru2'), dokter()))
  await assertFails(updateDoc(doc(db('tunggu'), 'dokter/tunggu'), { status: 'Aktif' }))
  await assertFails(updateDoc(doc(db('ftunggu'), 'faskes/ftunggu'), { status: 'Aktif' }))
  await assertFails(setDoc(doc(db('baru'), 'admin/baru'), { nama: 'x' }))
  await assertFails(setDoc(doc(db('baru'), 'dokter/oranglain'), dokter({ status: 'Menunggu verifikasi' })))
})
test('pendaftaran faskes beserta petugas pertama', async () => {
  const d = db('fb'); const b = writeBatch(d)
  b.set(doc(d, 'faskes/fb'), faskes({ status: 'Menunggu verifikasi' })); b.set(doc(d, 'faskes/fb/petugas/x'), { nama: 'N', pin: '1234' })
  await assertSucceeds(b.commit())
})
test('admin mengelola akun, tetapi tidak membaca data pasien', async () => {
  await assertSucceeds(getDocs(collection(db('adm'), 'dokter')))
  await assertSucceeds(updateDoc(doc(db('adm'), 'dokter/tunggu'), { status: 'Aktif' }))
  await assertSucceeds(updateDoc(doc(db('adm'), 'faskes/ftunggu'), { status: 'Aktif' }))
  await assertFails(getDoc(doc(db('adm'), `pasien/${NIK}`)))
  await assertFails(getDoc(doc(db('adm'), 'kasus/1')))
})
test('dokter hanya mengubah ketersediaannya sendiri', async () => {
  await assertSucceeds(updateDoc(doc(db('anak'), 'dokter/anak'), { ketersediaan: 'Sibuk' }))
  await assertFails(updateDoc(doc(db('anak'), 'dokter/anak'), { spesialis: 'Saraf' }))
  await assertFails(updateDoc(doc(db('anak'), 'dokter/saraf'), { ketersediaan: 'Sibuk' }))
})
test('faskes hanya melihat dokter aktif dan petugasnya sendiri', async () => {
  await assertSucceeds(getDocs(query(collection(db('f1'), 'dokter'), where('status', '==', 'Aktif'))))
  await assertFails(getDocs(collection(db('f1'), 'dokter')))
  await assertSucceeds(getDocs(collection(db('f1'), 'faskes/f1/petugas')))
  await assertFails(getDocs(collection(db('f2'), 'faskes/f1/petugas')))
})
test('pasien: hanya lewat NIK, hanya faskes aktif, versi harus berurutan', async () => {
  await assertSucceeds(getDoc(doc(db('f2'), `pasien/${NIK}`)))
  await assertFails(getDocs(collection(db('f2'), 'pasien')))
  await assertFails(getDoc(doc(db('ftunggu'), `pasien/${NIK}`)))
  await assertFails(getDoc(doc(db('anak'), `pasien/${NIK}`)))
  await assertSucceeds(setDoc(doc(db('f2'), `pasien/${NIK}`), pasien({ versi: 2 })))
  await assertFails(setDoc(doc(db('f1'), `pasien/${NIK}`), pasien({ versi: 2 })))
  await assertFails(setDoc(doc(db('f1'), `pasien/${NIK}`), pasien({ versi: 3, setujuBerbagiData: false })))
  await assertFails(setDoc(doc(db('f1'), 'pasien/123'), pasien({ nik: '123' })))
})
test('kasus: dibaca faskes pengirim dan spesialisasi tujuan saja', async () => {
  await assertSucceeds(getDocs(query(collection(db('f1'), 'kasus'), where('faskesUid', '==', 'f1'))))
  await assertSucceeds(getDocs(query(collection(db('anak'), 'kasus'), where('spesialis', '==', 'Anak'))))
  await assertFails(getDocs(query(collection(db('saraf'), 'kasus'), where('spesialis', '==', 'Anak'))))
  await assertFails(getDocs(query(collection(db('f2'), 'kasus'), where('faskesUid', '==', 'f1'))))
  await assertFails(getDocs(collection(db('anak'), 'kasus')))
  await assertFails(getDoc(doc(db('tunggu'), 'kasus/1')))
})
test('kasus: pengiriman beserta foto', async () => {
  const d = db('f1'); const b = writeBatch(d)
  b.set(doc(d, 'kasus/2'), kasus({ id: 2 })); b.set(doc(d, 'foto/2'), { faskesUid: 'f1', spesialis: 'Anak', isi: Bytes.fromUint8Array(new Uint8Array(9)) })
  await assertSucceeds(b.commit())
  await assertFails(setDoc(doc(d, 'kasus/3'), kasus({ faskesUid: 'f2' })))
  await assertFails(setDoc(doc(d, 'kasus/3'), kasus({ faskes: 'Nama palsu' })))
  await assertFails(setDoc(doc(d, 'kasus/3'), kasus({ status: 'Dijawab' })))
  await assertFails(setDoc(doc(db('ftunggu'), 'kasus/3'), kasus({ faskesUid: 'ftunggu' })))
})
test('kasus: jawaban dokter lalu selesai oleh faskes', async () => {
  await assertFails(updateDoc(doc(db('f1'), 'kasus/1'), { status: 'Selesai' }))
  await assertFails(updateDoc(doc(db('saraf'), 'kasus/1'), { ...jawaban, dokter: 'dr. S' }))
  await assertFails(updateDoc(doc(db('anak'), 'kasus/1'), { ...jawaban, dokter: 'dr. Lain' }))
  await assertFails(updateDoc(doc(db('anak'), 'kasus/1'), { ...jawaban, keluhan: 'diubah' }))
  await assertSucceeds(updateDoc(doc(db('anak'), 'kasus/1'), jawaban))
  await assertFails(updateDoc(doc(db('anak'), 'kasus/1'), { ...jawaban, diagnosis: 'diganti' }))
  await assertFails(updateDoc(doc(db('f1'), 'kasus/1'), { diagnosis: 'diganti' }))
  await assertSucceeds(updateDoc(doc(db('f1'), 'kasus/1'), { status: 'Selesai' }))
})
test('panggilan video hanya antar pihak dalam kasus', async () => {
  const p = (o = {}) => ({ nomor: 1, faskesUid: 'f1', spesialis: 'Anak', pemanggilUid: 'f1', pemanggil: 'Wati', tawaran: 'x', penjawabUid: null, jawaban: null, ...o })
  await assertFails(setDoc(doc(db('f2'), 'panggilan/1'), p({ pemanggilUid: 'f2', faskesUid: 'f2' })))
  await assertFails(setDoc(doc(db('saraf'), 'panggilan/1'), p({ pemanggilUid: 'saraf', spesialis: 'Saraf' })))
  await assertFails(setDoc(doc(db('f1'), 'panggilan/1'), p({ pemanggilUid: 'anak' })))
  await assertSucceeds(setDoc(doc(db('f1'), 'panggilan/1'), p()))
  await assertSucceeds(getDocs(query(collection(db('anak'), 'panggilan'), where('spesialis', '==', 'Anak'))))
  await assertFails(getDoc(doc(db('saraf'), 'panggilan/1')))
  await assertFails(updateDoc(doc(db('saraf'), 'panggilan/1'), { jawaban: 'y', penjawabUid: 'saraf' }))
  await assertFails(updateDoc(doc(db('f1'), 'panggilan/1'), { jawaban: 'y', penjawabUid: 'f1' }))
  await assertSucceeds(updateDoc(doc(db('anak'), 'panggilan/1'), { jawaban: 'y', penjawabUid: 'anak' }))
  await assertFails(deleteDoc(doc(db('f2'), 'panggilan/1')))
  await assertSucceeds(deleteDoc(doc(db('anak'), 'panggilan/1')))
  await assertSucceeds(getDoc(doc(db('f1'), 'panggilan/1')))
})
test('chat dan foto hanya untuk pihak dalam kasus', async () => {
  const m = (uid) => ({ pengirimUid: uid, isi: 'halo' })
  await assertSucceeds(setDoc(doc(db('f1'), 'kasus/1/pesan/1'), m('f1')))
  await assertSucceeds(setDoc(doc(db('anak'), 'kasus/1/pesan/2'), m('anak')))
  await assertFails(setDoc(doc(db('anak'), 'kasus/1/pesan/3'), m('f1')))
  await assertFails(setDoc(doc(db('f2'), 'kasus/1/pesan/3'), m('f2')))
  await assertSucceeds(getDocs(collection(db('anak'), 'kasus/1/pesan')))
  await assertFails(getDocs(collection(db('saraf'), 'kasus/1/pesan')))
  await assertSucceeds(getDoc(doc(db('anak'), 'foto/1')))
  await assertFails(getDoc(doc(db('f2'), 'foto/1')))
})
