<div align="center">

<img width="1200" height="475" alt="GHBanner" src="https://github.com/user-attachments/assets/0aa67016-6eaf-458a-adb2-6e31a0763ed6" />

  <h1>Built with AI Studio</h2>

  <p>The fastest path from prompt to production with Gemini.</p>

  <a href="https://aistudio.google.com/apps">Start building</a>

</div>

# 🔐 Arzipku

**Brankas dokumen pribadi di Google Drive Anda.**

Arzipku adalah aplikasi Android open source untuk menyimpan dan mengelola dokumen penting seperti KTP, KK, ijazah, SIM, dan BPJS. Semua berkas disimpan di Google Drive milik Anda sendiri dan **tidak pernah dikirim ke server pengembang**.

> Aplikasi ini dibuat dengan bantuan Google AI Studio.

---

## ✨ Fitur

- 🔐 **Milik Anda sepenuhnya**: hanya mengakses berkas Arzipku di Drive Anda (izin terbatas `drive.file`)
- 🛡️ **Kunci aplikasi**: sidik jari atau PIN 6 digit
- 🗄️ **Cache lokal terenkripsi**: SQLCipher dan Android Keystore
- 🙈 **Nomor dokumen disamarkan** otomatis
- ⏰ **Pengingat masa berlaku** H-90, H-30, dan H-7
- 🔎 **Pencarian** berdasarkan judul, nomor, hingga isi teks dokumen
- 👨‍👩‍👧 **Dokumen keluarga**: kelompokkan per pemilik dan bagikan folder ke Gmail keluarga
- 📲 **Kirim via WhatsApp** langsung dari halaman dokumen
- 🗑️ **Sampah 30 hari**: dokumen terhapus bisa dipulihkan
- 🚫 **Blokir tangkapan layar** pada halaman detail dokumen (opsional)
- 🎨 **Tema warna** yang bisa dipilih
- 💾 **Ekspor cadangan indeks** dalam format JSON

## 📸 Tangkapan Layar

<!-- Ganti dengan screenshot Anda, contoh: -->
<!-- <img src="screenshots/beranda.jpg" width="240"> -->

## 📲 Unduh

Unduh APK terbaru di halaman [**Releases**](../../releases).

1. Unduh file `.apk` dari rilis terbaru
2. Izinkan pemasangan dari sumber ini di pengaturan Android
3. Pasang, lalu masuk dengan akun Google

> ⚠️ Unduh hanya dari halaman Releases resmi repositori ini.

## 🛠️ Membangun dari Kode Sumber

```bash
git clone https://github.com/<username>/arzipku.git
cd arzipku
# ikuti langkah build sesuai proyek Anda, misalnya:
# ./gradlew assembleRelease
```

> Anda perlu membuat kredensial OAuth Google Cloud sendiri untuk menjalankan Google Sign-In dan Drive API pada build Anda.

## 🔒 Privasi dan Keamanan

- Dokumen hanya disimpan di Google Drive pengguna
- Tidak ada server pengembang yang menerima dokumen
- Cache lokal dienkripsi, kunci disimpan di Android Keystore

Menemukan celah keamanan? Mohon laporkan lewat [Issues](../../issues) tanpa menyertakan data pribadi.

## 📄 Syarat dan Ketentuan

Dengan menggunakan Arzipku, Anda menyetujui [Syarat dan Ketentuan](TERMS.md). Ringkasnya:

- Aplikasi disediakan **"sebagaimana adanya" (as is)**, tanpa jaminan apa pun
- Pengguna bertanggung jawab atas akun, perangkat, PIN, dan cadangan datanya sendiri
- Pengembang tidak bertanggung jawab atas kehilangan atau kebocoran data
