# Kebijakan Privasi Arzipku

*Terakhir diperbarui: 13 Desember 2026*

Kebijakan ini menjelaskan bagaimana aplikasi Arzipku ("Aplikasi") menangani data Anda. Pengembang berkomitmen menjaga privasi pengguna: dokumen Anda adalah milik Anda.

## 1. Ringkasan
- Dokumen disimpan di **Google Drive milik Anda sendiri**
- Pengembang **tidak memiliki server** yang menerima, menyimpan, atau memproses dokumen Anda
- Pengembang tidak menjual atau membagikan data pengguna kepada pihak mana pun

## 2. Data yang Diakses Aplikasi

**a. Informasi akun Google**
Saat Anda masuk dengan Google, Aplikasi menerima nama, alamat email, dan foto profil untuk ditampilkan di dalam Aplikasi. Data ini tidak dikirim ke server pengembang.

**b. Berkas di Google Drive**
Aplikasi menggunakan izin terbatas `drive.file`, sehingga hanya dapat mengakses berkas dan folder yang dibuat oleh Arzipku. Aplikasi tidak dapat membaca berkas lain di Drive Anda.

**c. Dokumen yang Anda tambahkan**
Berkas yang Anda pilih (PDF, gambar, dan sejenisnya) diunggah langsung dari perangkat ke Google Drive Anda. Aplikasi hanya mengakses berkas yang Anda pilih sendiri.

**d. Data di perangkat**
Aplikasi menyimpan indeks dokumen (judul, kategori, pemilik, masa berlaku, dan sejenisnya) pada basis data lokal yang dienkripsi dengan SQLCipher. Kunci enkripsi disimpan di Android Keystore. Data ini tetap berada di perangkat Anda.

## 3. Izin yang Digunakan
- **Internet**: sinkronisasi dengan Google Drive
- **Biometrik/PIN**: membuka kunci aplikasi (data biometrik dikelola sistem Android dan tidak dapat diakses Aplikasi)
- **Notifikasi**: pengingat masa berlaku dokumen
- **Akses berkas/kamera**: hanya saat Anda menambahkan dokumen

## 4. Penggunaan Data
Data hanya digunakan untuk menjalankan fitur Aplikasi: menampilkan, mencari, menyinkronkan, mengingatkan masa berlaku, dan membagikan dokumen sesuai perintah Anda.

## 5. Berbagi Data
- **Fitur berbagi** (folder ke Gmail keluarga, WhatsApp, dan lainnya) hanya berjalan atas perintah Anda. Setelah dibagikan, dokumen berada dalam pengelolaan penerima dan layanan terkait.
- Aplikasi bergantung pada layanan pihak ketiga seperti Google (Sign-In dan Drive) dan WhatsApp, yang tunduk pada kebijakan privasi masing-masing.

## 6. Keamanan
- Cache lokal terenkripsi (SQLCipher dan Android Keystore)
- Kunci aplikasi dengan sidik jari atau PIN 6 digit
- Nomor dokumen disamarkan otomatis
- Opsi blokir tangkapan layar pada halaman detail dokumen

Tidak ada sistem yang sepenuhnya kebal risiko. Keamanan perangkat, akun Google, dan PIN Anda tetap menjadi tanggung jawab Anda.

## 7. Penyimpanan dan Penghapusan Data
- Dokumen yang dihapus dari Aplikasi masuk ke Sampah dan dihapus permanen setelah 30 hari
- Anda dapat menghapus semua data lokal dengan mencopot pemasangan Aplikasi
- Anda dapat menghapus berkas Arzipku langsung dari Google Drive Anda
- Anda dapat mencabut akses Aplikasi kapan saja di [pengaturan akun Google](https://myaccount.google.com/permissions)

## 8. Privasi Anak
Aplikasi tidak ditujukan khusus untuk anak-anak dan tidak secara sengaja mengumpulkan data anak. Dokumen anak (misalnya KIA atau akta) yang Anda simpan menjadi tanggung jawab Anda sebagai orang tua atau wali.

## 9. Perubahan Kebijakan
Kebijakan ini dapat diperbarui sewaktu-waktu. Tanggal pembaruan terbaru tercantum di bagian atas. Penggunaan Aplikasi setelah perubahan berarti Anda menyetujui kebijakan yang baru.

## 10. Kontak
Pertanyaan tentang privasi: silakan buka [Issues](../../issues) di repositori ini tanpa menyertakan data pribadi atau dokumen Anda.

Lihat juga: [Syarat dan Ketentuan](TERMS.md)
