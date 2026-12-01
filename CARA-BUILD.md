# Cara jadikan APK

## A. Android Studio (kalau ada laptop/PC)
1. Ekstrak zip, buka folder `PoulXTools-Android` di Android Studio, tunggu sinkronisasi.
2. Menu Build > Build APK(s).
3. APK ada di `app/build/outputs/apk/debug/app-debug.apk`.

## B. GitHub (gratis, tanpa Android Studio)
1. Buat repository baru di github.com.
2. Upload semua isi folder ini (isinya, bukan folder luarnya). Pakai browser mode desktop.
3. Folder `.github` tersembunyi. Kalau tidak ikut ter-upload: Add file > Create new file,
   beri nama `.github/workflows/build.yml`, tempel isinya, lalu Commit.
4. Buka tab Actions > Build APK > tunggu centang hijau.
5. Unduh `PoulXTools-APK` di bagian Artifacts, ekstrak, pasang `app-debug.apk`
   (izinkan "Instal dari sumber tidak dikenal").

Catatan: kalau memasang hasil build baru gagal, hapus dulu versi lama (kunci debug bisa berbeda).
