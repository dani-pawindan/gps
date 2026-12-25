# ORIGIN GPS TRACKER v1.1 — Firebase satu akun

## Implementasi
- Firebase Email/Password: buat akun atau login.
- Semua HP login menggunakan email/password yang sama.
- Tiap instalasi memakai Android ID sebagai ID perangkat.
- Lokasi perangkat dikirim ke `users/{uid}/devices/{deviceId}`.
- Dashboard memakai Firebase Realtime Database listener untuk memperbarui marker.
- Mengirim koordinat, akurasi, baterai, nama perangkat, dan waktu update.

## Setup Firebase dari Android
1. Buka https://console.firebase.google.com/ dan buat project.
2. Tambahkan aplikasi Android dengan package `com.origin.gpstracker`.
3. Unduh `google-services.json`, letakkan tepat di folder `app/`.
4. Firebase Console > Authentication > Sign-in method > aktifkan Email/Password.
5. Buat Realtime Database.
6. Buka Rules, salin isi `database.rules.json`, lalu Publish.
7. Build APK dari Android Studio atau IDE Android yang mendukung Gradle.

## Cara uji dua HP
1. Install APK pada HP A dan HP B.
2. Buat akun pada HP A.
3. Login dengan email/password yang sama pada HP B.
4. Di masing-masing HP tekan "Aktifkan berbagi lokasi HP ini" dan izinkan lokasi.
5. Buka dashboard; marker akan diperbarui saat data GPS masuk.

## Batasan dan keamanan
- Ini starter v1.1, bukan aplikasi Find My siap produksi.
- Database rules membatasi setiap akun ke UID miliknya. Pengguna yang login dengan akun sama dapat membaca/mengubah semua data perangkat pada akun itu; jaga password.
- Rules validasi di atas adalah baseline. Sebelum rilis, tambahkan validasi schema lengkap, pembatasan jumlah perangkat maksimum 5, registrasi perangkat tepercaya, email verification, reset password, dan proteksi abuse.
- `ANDROID_ID` dipakai sebagai identitas instalasi, bukan bukti keamanan kuat. Tambahkan proses daftar/otorisasi perangkat.
- Pelacakan latar depan memerlukan izin lokasi. Android 10+ dapat memerlukan izin lokasi latar belakang tambahan untuk skenario tertentu; minta secara terpisah dan jelaskan alasannya. Android dapat menghentikan layanan karena force-stop, pembatasan baterai, reboot, atau kebijakan vendor.
- Untuk memulai ulang setelah reboot, perlu implementasi BootReceiver dan izin/aturan Android yang sesuai; belum termasuk.
- Tidak ada cara menjamin lokasi saat perangkat mati, offline, GPS dinonaktifkan, atau aplikasi dipaksa berhenti.
- Fitur Lost Mode, perintah bunyi, geofence, riwayat lokasi, dan hapus perangkat belum diimplementasikan di kode ini.
- Jangan membuka rules database untuk semua pengguna. Jangan memasukkan kredensial rahasia di source code.
- OpenStreetMap memerlukan atribusi dan pemakaian sesuai kebijakan tile server.
