# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

Aplikasi baca-saja untuk memeriksa status pengisian daya Galaxy dan kontrol yang membatasi kecepatan pengisian. Aplikasi tidak mengubah pengaturan pengisian maupun perlindungan suhu.

## Persyaratan dan Pemasangan

Memerlukan Android 15 (API 35) atau lebih baru (`minSdk = 35`, `targetSdk = 37`).

1. Pasang APK bertanda tangan dari [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) atau [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases).
2. Buka aplikasi untuk melihat informasi baterai dasar dari Android tanpa akses root.
3. Untuk suhu terperinci, kontrol pengisian, dan tabel pengaturan, ketuk **Hubungkan dengan root** dan izinkan di pengelola root. Tidak perlu Xposed/Vector ataupun mulai ulang perangkat.

Pembacaan yang tersedia bergantung pada model dan firmware Galaxy; nilai yang tidak tersedia tidak pernah diisi dari perangkat lain.

## Yang Ditampilkan

- **Alasan kecepatan pengisian**: membedakan kontrol suhu yang dilaporkan driver, batas arus baterai yang cocok dengan pengisian bertahap, serta mode tegangan konstan (CV) pada direct charging, dengan label untuk perkiraan.
- **Baterai dan suhu**: daya bersih sisi baterai, tegangan, arus, level baterai, serta suhu baterai, LRP, IC pengisi daya, USB, dan sensor lainnya.
- **Kontrol pengisian**: status dan tahap direct charging, batas arus input (ICL), batas arus baterai (FCC), vote kontrol aktif, dan pilihan driver.
- **Pengaturan suhu**: ambang aktivasi dan pemulihan perangkat serta perbandingan layar menyala/mati pada tabel LRP seperti 45 W dan 60 W.
- **Pengaturan pengisian**: cari berdasarkan nama, deskripsi, satuan, atau nilai serta periksa byte aslinya.
- **Riwayat**: grafik hingga 360 sampel daya bersih dan suhu selama sesi berjalan, dapat disimpan lewat **Ekspor JSON**.

## Tampilan dan Lisensi

Menyediakan tema terang dan gelap Material 3 dengan **Material You** di tab **Info**, serta **Lisensi sumber terbuka** layar penuh dengan fitur pencarian dan salin teks.

## Bahasa yang Didukung

Aplikasi mendukung 10 bahasa berikut secara penuh. Pada Android 13 ke atas, bahasa aplikasi dapat dipilih terpisah dari bahasa sistem melalui **Pengaturan → Aplikasi → Galaxy Charge Monitor → Bahasa**.

- Inggris (`en`)
- Jepang (`ja`)
- Korea (`ko`)
- Tionghoa Sederhana (`zh-CN`)
- Tionghoa Tradisional (`zh-TW`)
- Rusia (`ru`)
- Portugis (Brasil) (`pt-BR`)
- Indonesia (`id`)
- Turki (`tr`)
- Spanyol (`es`)

## Makna Nilai, Daya, dan Data

- Tegangan × arus baterai adalah daya bersih masuk/keluar baterai, berbeda dari daya input USB atau wattmeter charger; ICL dan FCC adalah batas konfigurasi, bukan arus terukur.
- Pemantauan hanya berjalan saat aplikasi terbuka di latar depan tanpa layanan persisten atau WakeLock; saat tidak mengisi daya, interval minimal 10 detik.
- Tanpa izin jaringan; berkas sementara **Ekspor JSON** dihapus setelah disalin atau dibatalkan. Tidak pernah menulis ke kontrol pengisian atau pengaturan sistem.

## APK Rilis dan Dokumentasi Pengembang

APK rilis tetap ringkas berkat R8, kompresi DEX, penghapusan metadata yang tidak perlu, penyertaan hanya 10 bahasa yang didukung, dan penandatanganan V2/V3.

Untuk build, verifikasi, dan penandatanganan, lihat [panduan pengembang](DEVELOPMENT.md) dan [lingkungan build](build-environment.md). Laporkan kendala di [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues).

Dirilis di bawah [MIT License](../LICENSE). Ini bukan aplikasi resmi Samsung.

[Katalog aplikasi OneUI Mods](https://github.com/OneUI-Mods)

## Dukung pengembangan

Jika proyek ini bermanfaat bagi Anda, Anda bisa mendukung pengembangannya melalui [GitHub Sponsors](https://github.com/sponsors/ryuya0124).

[![Dukung pengembangan](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
