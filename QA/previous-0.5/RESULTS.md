# MyStationX 0.5.0 beta • 14 Disember 2026, MYT

## Skop dan keputusan

- 60 radio asas, termasuk radio Media Prima. 18 saluran TV terdiri daripada empat RTM, Astro AWANI dan 13 saluran filem, aksi atau anime. Tiada TV Media Prima atau tab Movies dan Music. Library ialah koleksi, senarai radio dan sejarah.
- QA/tests5.txt mengandungi semakan JVM dengan assertion untuk katalog, padanan carian suara, tapisan M3U, koordinat, data JAKIM dan RadioHealth. Masa radio 120 minit ialah simulasi logik. Tiada ujian mendengar 30 minit pada peranti fizikal.
- 31 hari bagi setiap PLS01, KDH01 dan WLY01 daripada e-Solat JAKIM, Disember 2026. Ketiga-tiga respons JSON sebenar disertakan sebagai fixture QA sahaja. Semakan padanan koordinat Kangar, Kuala Lumpur, Alor Setar, George Town dan Johor Bahru serta titik di luar Malaysia. Lokasi ialah anggaran mengikut daerah, 60 zon disediakan secara manual.
- QA/streams.tsv merekod hasil HTTP 200 untuk master, variant dan satu segmen setiap saluran. FFmpeg pada host menyahkod dua saat audio/video setiap sampel. QA/probe.py boleh menyemak semula. Nilai tertinggi master ialah 1080p. Enam master mengiklankan English CC/subtitle. Tiada label BM ditemui. Track yang diiklankan belum diuji sepanjang rancangan. Ujian tidak mengesahkan operasi 24 jam atau ketersediaan di setiap rangkaian.
- Tiada feed premium berlesen yang disahkan untuk HBO, HBO Family, FOX Movies, HITS Movies atau AXN. Sony One Hits Action ialah saluran berlainan. Tiada akses premium, lesen atau akaun disertakan.
- Gradle tidak dapat mendapatkan plugin Android dalam persekitaran ini. SDK Build Tools 35.0.0, javac JDK 21, Media3 1.5.1 dan D8 8.6.27 digunakan secara manual. Percubaan pertama mengasingkan DEX pustaka dan menyebabkan AbstractMethodError semasa panggilan AnalyticsListener. Semua kelas dan pustaka diproses bersama dalam pembetulan. APK menggunakan ID ujian berasingan, empat ABI dan tandatangan ujian v1/v2/v3. Semak build.txt, features.txt, signature.txt dan apk.sha256. Kunci tandatangan tidak dibekalkan.
- Ujian Android menggunakan emulator API 28 x86 tanpa pecutan CPU. Harness dalam instrument/ memainkan sampel Perlis FM dan HLS MovieSphere yang diambil daripada rangkaian dan dimainkan semula secara tempatan. Carian suara JVM dan MediaBrowser bukan pensijilan Android Auto atau ujian head unit. Sambungan internet live dari pemain pada telefon atau Mi Box belum disahkan.
- Pada emulator pertama, jadual PLS01 melalui cache JAKIM, tiga folder browser, 60 stesen, kemajuan audio, pause dan stop diperhatikan selepas pembetulan. Video AVC 848×480 menghasilkan first frame kemudian buffering pada 793 ms. Emulator tersebut juga mengalami masalah SystemUI. Rujuk run480.txt. Ujian ini sebelum pelarasan kontras logo dan ciri hardware pilihan pada manifest.

## Pengesahan peranti yang masih diperlukan

1. Semak audio selama 60 minit pada Wi-Fi dan data mudah alih, pertukaran stesen, audio focus ketika panggilan, radio selepas Pause dan Stop dari remote. Perhatikan underrun dan reconnect dalam About.
2. Semak pergerakan, warna dan kesinambungan saluran live pada telefon dan Mi Box, termasuk perubahan bitrate, CC dan audio. Uji decoder perisian dan RGB jika perlu.
3. Uji lokasi sebenar berhampiran sempadan, kebenaran lokasi ditolak, pertukaran zon automatik, hari dan bulan baharu, serta refresh tanpa cache.
4. Sambungkan Android Auto pada kereta yang diparkir. Semak launcher, favourites, recent, carian suara, kawalan stereng, sambung semula dan panggilan masuk. Uji aplikasi pada head unit sebenar sebelum membuat tuntutan keserasian.

## Ujian APK beta akhir

- Pemasangan APK dan harness berjaya pada emulator kedua. Log run240.txt merekod katalog, jadual cache Perlis, 3 folder MediaBrowser dan 60 radio. Ujian menggunakan sampel AAC Perlis FM, posisi audio meningkat hingga 7,643 ms. Pause dan Stop mengembalikan status yang dijangka.
- Varian 426×240 MovieSphere melalui HLS tempatan mencapai first frame dan STATE_ENDED pada 6,039 ms. Masa dinding lebih panjang daripada tempoh media dan Android System UI memaparkan amaran tidak responsif. Ini mengesahkan laluan player untuk sampel sahaja. Tiada pengesahan visual warna, bebas buffering atau playback live berpanjangan.
- APK beta ialah pemasangan berasingan. Jangan gunakan signature ini sebagai identiti pengeluaran. Nama pakej dan checksum direkodkan untuk pengesahan.
