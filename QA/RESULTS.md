# MyStationX Beta 0.6.0 • 14 Disember 2026

APK dibina dengan Android SDK 35, AAPT2 dan D8. Tandatangan v1, v2 dan v3 serta zipalign 16 KB lulus. Package dan sijil beta sepadan dengan 0.5.0. Ujian naik taraf pada peranti pengguna belum dibuat. Laporan versi lama berada di previous-0.5.

## Navigasi dan audio

Emulator Android API 28 x86 dengan konfigurasi TV 960×540. Instrumentation menggunakan requestFocus, focusSearch dan performClick. Lihat focus.txt dan screens. Fokus kekal selepas memilih Astro Radio, bergerak ke RTM, dan dari Pause ke Stop. Stop mengosongkan sesi. Tema Ocean digunakan dan AudioFX Equalizer aktif pada sesi ujian. Tiada pengukuran akustik. Emulator CPU mengalami kelewatan System UI semasa permulaan. Prestasi Mi Box, remote fizikal, Android Auto dan sesi berjam-jam belum diuji dalam versi ini.

Untuk ulang ujian instrumentation, bina setiap direktori *-instrument secara berasingan dengan kelas aplikasi pada classpath dan fail assets/radio.aac sendiri (AAC ADTS 60 saat di bawah 2 MB). Tandatangan APK ujian dan app dengan kunci sama. Jalankan adb shell am instrument -w my.station.qa/my.sonar.raya.Verify pada emulator bersih. Gunakan data ujian sahaja kerana ujian mengubah tetapan dan sejarah.

## Katalog

JobScheduler mendaftar satu tugas. Kitaran penuh 24 jam belum diperhatikan. Android boleh menunda tugas. Semakan direktori menjumpai 62 daripada 78 entri asal dengan sekurang-kurangnya satu calon alternatif termasuk variasi format. Ini tidak menjamin semua URL berfungsi. Ujian logik meliputi padanan identiti, urutan sumber, deduplikasi, ingatan URL berjaya dan pemetaan EQ. Lihat tests6.txt.

FFmpeg berjaya menyahkod sampel sumber alternatif ERA, Suria FM dan Perlis FM serta audio dan video DASH TV1, TV2, TV Okey dan Berita RTM. Ujian sampel rangkaian di luar app ini tidak mengesahkan semua saluran di Malaysia atau kestabilan sepanjang hari.

Ujian pemulihan radio pada emulator menggunakan fail AAC tempatan. Semakan pertama terlalu awal dan posisi masih sifar. Ujian ulangan dengan semakan berkala mengesahkan player bertukar daripada fail yang hilang kepada fail alternatif, isPlaying benar dan posisi mencapai 1017 ms selepas satu reconnect. Lihat recovery.txt. Ini menguji pertukaran sumber tanpa bergantung pada Internet.
