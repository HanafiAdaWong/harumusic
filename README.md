# HaruMusic — Aplikasi Musik Android & Discord Music Bot

## 📱 Download Aplikasi Android

Unduh dan instal langsung aplikasi **HaruMusic** untuk Android:

👉 **[Download HaruMusic.apk](https://github.com/HanafiAdaWong/harumusic/raw/main/releases/HaruMusic.apk)**

---

# Ada Wong — Discord Music Bot

Bot musik Discord berbasis Node.js dengan antrean terpisah per server, kontrol slash command dan tombol, dashboard status lokal, pengaturan volume, loop, autoplay, serta mode 24/7 yang mencoba menyambung kembali setelah proses restart.

## Batasan sumber audio

Spotify API hanya menyediakan metadata, bukan stream audio. Playlist Spotify dapat memakai file/stream berizin yang dipetakan per track di `data/audio-catalog.json`, atau adapter REST milik Anda melalui `LICENSED_AUDIO_API_URL` untuk track yang belum dipetakan. Urutan playlist dipertahankan dan track tanpa sumber yang valid dilewati. File, stream, atau provider harus benar-benar mengizinkan pemutaran di Discord voice channel. Informasi lisensi adalah pernyataan pemilik katalog/provider, bukan verifikasi legal otomatis oleh bot.

Bot tidak memakai hasil pencarian YouTube atau metadata Spotify sebagai audio stream. Track playlist Spotify yang tidak memiliki pemetaan lokal atau hasil provider berizin tidak dimasukkan ke antrean. Playlist YouTube memakai pemetaan katalog audio. File lokal berizin dan stream HTTPS langsung yang host-nya tercantum di `ALLOWED_AUDIO_HOSTS` juga didukung.

## Persiapan

1. Instal Node.js 20.11 atau lebih baru.
2. Buat aplikasi dan bot di [Discord Developer Portal](https://discord.com/developers/applications), lalu salin token bot dan Application ID.
3. Undang bot memakai OAuth2 scope `bot` dan `applications.commands`, dengan izin minimum: View Channels, Send Messages, Embed Links, Read Message History, Connect, dan Speak.
4. Buat file `.env` di folder utama proyek, lalu isi:

   ```env
   DISCORD_TOKEN=token_bot_anda
   CLIENT_ID=application_id_anda
   ALLOWED_AUDIO_HOSTS=cdn.domain-anda.com,resolver.domain-anda.com
   SPOTIFY_CLIENT_ID=client_id_spotify
   SPOTIFY_CLIENT_SECRET=client_secret_spotify
   YOUTUBE_API_KEY=api_key_youtube
   LICENSED_AUDIO_API_URL=https://resolver.domain-anda.com/v1/resolve
   LICENSED_AUDIO_API_TOKEN=token_provider_opsional
   ```

   Nilai host di atas hanya contoh; ganti dengan hostname resolver/CDN yang benar-benar Anda gunakan. API provider bersifat opsional jika semua track yang dibutuhkan sudah dipetakan ke file lokal. `LICENSED_AUDIO_API_TOKEN` opsional dan dikirim sebagai Bearer token. Jangan bagikan token dan jangan masukkan `.env` ke repository.

   Spotify API hanya digunakan untuk metadata playlist, bukan audio. Endpoint Spotify [Get Playlist Items](https://developer.spotify.com/documentation/web-api/reference/get-playlists-items) saat ini menyatakan bahwa tracklist hanya dapat diakses untuk playlist milik pengguna yang terautentikasi atau playlist yang ia kolaborasikan. Karena itu playlist publik milik orang lain dapat ditolak Spotify (misalnya HTTP 403); Client Credentials tidak menjamin akses. Bot menampilkan error API tersebut dan tidak mengklaim playlist berhasil diimpor. Untuk YouTube, aktifkan YouTube Data API v3 pada Google Cloud project.
5. Jika memakai provider, implementasikan endpoint agar menerima satu track per request. Adapter mengirim `POST` JSON ke URL `LICENSED_AUDIO_API_URL` dengan bentuk:

   ```json
   {
     "spotifyTrackId": "SPOTIFY_TRACK_ID",
     "title": "Nama track",
     "artists": ["Nama artis"],
     "duration": 215,
     "spotifyUrl": "https://open.spotify.com/track/SPOTIFY_TRACK_ID",
     "playlistIndex": 0
   }
   ```

   `playlistIndex` dimulai dari `0`. Untuk track yang tidak tersedia, kembalikan:

   ```json
   {
     "status": "not_found",
     "reason": "Track tidak tersedia dengan hak Discord yang sesuai."
   }
   ```

   Untuk track yang cocok dan berizin, kembalikan:

   ```json
   {
     "status": "matched",
     "spotifyTrackId": "SPOTIFY_TRACK_ID",
     "audio": {
       "title": "Nama track yang ditemukan",
       "artist": "Nama artis",
       "streamUrl": "https://cdn.domain-anda.com/audio/track.mp3",
       "durationSeconds": 215
     },
     "rights": {
       "authorizedForDiscord": true,
       "licenseName": "Nama lisensi atau dasar izin",
       "licenseUrl": "https://domain-anda.com/licenses/track",
       "attribution": "Kredit yang harus ditampilkan, jika ada"
     }
   }
   ```

   `authorizedForDiscord` hanya boleh `true` jika pemegang hak/provider memang memberi izin untuk penggunaan tersebut. Bot memeriksa ID Spotify, format lisensi, HTTPS, dan host stream yang diizinkan, tetapi tidak dapat mengaudit kebenaran izin. Endpoint harus mengembalikan URL stream langsung, bukan halaman web atau URL Spotify.
6. Untuk playlist Spotify atau YouTube, siapkan `data/audio-catalog.json` dengan pasangan ID track/video dan file atau stream audio berizin. File contoh `audio-catalog.example.json` disalin otomatis saat playlist pertama kali diminta. Untuk file lokal, taruh audio di `data/audio/` dan gunakan path relatif terhadap folder tersebut:

   ```json
   {
     "spotify": {
       "SPOTIFY_TRACK_ID": {
         "file": "lagu-1.mp3",
         "rights": {
           "authorizedForDiscord": true,
           "licenseName": "Izin pemegang hak",
           "licenseUrl": "https://domain-anda.com/licenses/lagu-1"
         }
       }
     },
     "youtube": {
       "YOUTUBE_VIDEO_ID": { "url": "https://cdn.domain-anda.com/lagu-1.mp3" }
     }
   }
   ```

   `SPOTIFY_TRACK_ID` adalah ID track Spotify, bukan ID playlist. Setiap entri Spotify wajib menyatakan hak Discord dan informasi lisensinya; track tanpa pemetaan akan dicoba lewat API provider jika dikonfigurasi, atau dilewati. Untuk URL, alamat harus HTTPS, berupa stream langsung, dan host-nya harus cocok persis dengan `ALLOWED_AUDIO_HOSTS`. File lokal harus berada di `data/audio/`. `data/` tidak dimasukkan ke Git.

## Menjalankan di Windows

Di terminal pada folder proyek:

```powershell
npm install
npm run deploy
npm start
```

Slash command global mungkin perlu beberapa menit untuk muncul. Untuk pengujian lebih cepat, isi `GUILD_ID` di `.env` dengan ID server uji sebelum menjalankan `npm run deploy`; hapus lagi untuk mendaftarkan command global.

Dashboard status tersedia di `http://127.0.0.1:3000`. Untuk memakai panel pengaturan server (volume, autoplay, dan loop), isi `DASHBOARD_TOKEN` dengan nilai acak yang panjang di `.env`, lalu masukkan token tersebut pada dashboard. Token diperlukan untuk API pengaturan; saat `DASHBOARD_HOST` bukan alamat loopback, aplikasi menolak start jika token belum disetel. Jangan paparkan dashboard ke internet tanpa HTTPS dan perlindungan tambahan.

## Perintah bot

- `/play query:<judul, URL stream, atau playlist Spotify/YouTube>` — tambah lagu/playlist ke antrean. Playlist dibatasi 100 track per impor. Playlist Spotify memerlukan API provider berizin sesuai kontrak di atas; playlist YouTube memakai katalog audio.
- `/pause`, `/resume`, `/skip`, `/stop`
- `/queue`, `/nowplaying`, `/volume level:<0-100>`
- `/autoplay aktif:<true|false>` — mengulang lagu terakhir ketika antrean habis.
- `/loop mode:<off|track|queue>` — loop mati, satu lagu, atau seluruh antrean.
- `/247 aktif:<true|false>` — menyimpan voice channel untuk dicoba sambungkan kembali saat bot restart.

Pengguna harus berada di voice channel yang sama untuk memakai kontrol pemutaran. Antrean dibatasi 100 lagu per server.

## Hosting 24/7 dengan Docker

Pastikan `.env` sudah diisi (termasuk `DASHBOARD_TOKEN`, karena container bind ke `0.0.0.0`), lalu jalankan:

```powershell
docker compose up -d --build
docker compose logs -f
```

Restart policy `unless-stopped` akan menjalankan ulang container setelah proses/host restart; volume menyimpan konfigurasi mode 24/7 per server. Ketersediaan tetap bergantung pada hosting, koneksi internet, izin Discord, dan ketersediaan sumber audio.

## Pengembangan dan pengujian

```powershell
npm test
```

Dashboard menggunakan token bearer sederhana, bukan login Discord OAuth2. Untuk penggunaan publik, tambahkan OAuth2 Discord, HTTPS, dan kontrol akses yang sesuai sebelum mengekspos dashboard ke jaringan publik.

## Pemutar musik Android (PWA)

`public/player.html` adalah pemutar musik lokal yang dapat dipasang sebagai aplikasi web progresif (PWA) dari Chrome Android. Buka alamat HTTPS proyek di perangkat, pilih **Tambah lagu** untuk mengimpor file audio, lalu gunakan menu Chrome **Tambahkan ke layar utama** atau tombol **Pasang aplikasi**. Koleksi disimpan di penyimpanan browser perangkat dan dapat diputar offline.

Pemutar ini bukan APK native dan tidak menyediakan streaming katalog Spotify/YouTube. Pengguna harus memilih file audio miliknya sendiri; file tidak diunggah ke server. Agar dapat dibuka dari ponsel, host aplikasi di alamat HTTPS yang bisa diakses perangkat. Dashboard yang hanya bind ke `127.0.0.1` hanya tersedia di komputer host.

## Aplikasi Android native

Proyek Kotlin/Jetpack Compose terpisah dari bot Discord tersedia di [android/](./android/). Tahap awal mendukung pemutaran file lokal melalui Android Media3, antrean lokal, pencarian koleksi, favorit, serta kontrol media latar/notification. Build debug APK dari PowerShell:

```powershell
cd android
.\gradlew.bat assembleDebug
```

APK berada di `android/app/build/outputs/apk/debug/app-debug.apk`. Pencarian online dari aplikasi Android membuka hasil di aplikasi resmi Spotify atau YouTube Music; audio diputar di aplikasi tersebut, bukan di HaruMusic. Pemutaran katalog online di dalam HaruMusic masih memerlukan provider berlisensi dan API yang sesuai.
