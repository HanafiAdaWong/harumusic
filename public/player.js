const DB_NAME = "harumusic-library";
const STORE_NAME = "tracks";
const audio = document.getElementById("audio");
const filePicker = document.getElementById("file-picker");
const coverPicker = document.getElementById("cover-picker");
const coverImage = document.getElementById("cover-image");
const trackList = document.getElementById("track-list");
const notice = document.getElementById("notice");
const playButton = document.getElementById("play-button");
const seek = document.getElementById("seek");
const volume = document.getElementById("volume");
const favoriteButton = document.getElementById("favorite-button");
const moreButton = document.getElementById("more-button");
const moreMenu = document.getElementById("more-menu");

let database;
let tracks = [];
let currentTrackId = null;
let currentObjectUrl = null;
let coverObjectUrl = null;
let shuffleEnabled = false;
let repeatMode = "off";
let installPrompt = null;

function openDatabase() {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, 1);
    request.onupgradeneeded = () => {
      if (!request.result.objectStoreNames.contains(STORE_NAME)) {
        request.result.createObjectStore(STORE_NAME, { keyPath: "id", autoIncrement: true });
      }
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error || new Error("Penyimpanan koleksi tidak dapat dibuka."));
    request.onblocked = () => reject(new Error("Penyimpanan koleksi sedang dipakai tab lain. Tutup tab HaruMusic lain lalu coba lagi."));
  });
}

function runTransaction(mode, operation) {
  return new Promise((resolve, reject) => {
    const transaction = database.transaction(STORE_NAME, mode);
    const store = transaction.objectStore(STORE_NAME);
    let result;
    try {
      result = operation(store);
    } catch (error) {
      transaction.abort();
      reject(error);
      return;
    }
    transaction.oncomplete = () => resolve(result);
    transaction.onerror = () => reject(transaction.error || new Error("Perubahan koleksi gagal disimpan."));
    transaction.onabort = () => reject(transaction.error || new Error("Perubahan koleksi dibatalkan."));
  });
}

function showNotice(message, kind = "") {
  notice.textContent = message;
  notice.className = `notice ${kind}`.trim();
}

function titleFor(track) {
  return track.name.replace(/\.[^.]+$/, "");
}

function formatTime(seconds) {
  if (!Number.isFinite(seconds) || seconds < 0) return "0:00";
  const minutes = Math.floor(seconds / 60);
  const remainder = Math.floor(seconds % 60);
  return `${minutes}:${String(remainder).padStart(2, "0")}`;
}

function getCurrentTrack() {
  return tracks.find((track) => track.id === currentTrackId) || null;
}

function updateFavoriteButton() {
  const liked = Boolean(getCurrentTrack()?.favorite);
  favoriteButton.textContent = liked ? "★" : "☆";
  favoriteButton.setAttribute("aria-pressed", String(liked));
  favoriteButton.setAttribute("aria-label", liked ? "Hapus dari lagu yang disukai" : "Sukai lagu");
}

function updateRangeFill(range, value, max) {
  const percent = max > 0 ? Math.min(100, Math.max(0, (value / max) * 100)) : 0;
  range.style.setProperty("--range-fill", `${percent}%`);
}

function updateArtwork(track) {
  if (coverObjectUrl) URL.revokeObjectURL(coverObjectUrl);
  coverObjectUrl = null;
  if (track?.cover) {
    coverObjectUrl = URL.createObjectURL(track.cover);
    coverImage.src = coverObjectUrl;
    coverImage.hidden = false;
    document.getElementById("artwork-mark").hidden = true;
    document.getElementById("artwork-caption").hidden = true;
    document.getElementById("artwork-button").setAttribute("aria-label", `Ganti sampul ${titleFor(track)}`);
  } else {
    coverImage.removeAttribute("src");
    coverImage.hidden = true;
    document.getElementById("artwork-mark").hidden = false;
    document.getElementById("artwork-caption").hidden = false;
    document.getElementById("artwork-button").setAttribute("aria-label", "Pilih sampul lagu");
  }
}

function renderTracks() {
  const query = document.getElementById("search").value.trim().toLocaleLowerCase();
  const visibleTracks = tracks.filter((track) => track.name.toLocaleLowerCase().includes(query));
  document.getElementById("track-count").textContent = `(${tracks.length})`;
  trackList.replaceChildren();

  if (tracks.length === 0) {
    const empty = document.createElement("div");
    empty.className = "empty";
    empty.textContent = "Koleksimu masih kosong. Tekan “Tambah lagu” untuk memilih file audio dari perangkat.";
    trackList.append(empty);
    return;
  }
  if (visibleTracks.length === 0) {
    const empty = document.createElement("div");
    empty.className = "empty";
    empty.textContent = "Tidak ada lagu yang cocok dengan pencarian.";
    trackList.append(empty);
    return;
  }

  for (const track of visibleTracks) {
    const row = document.createElement("article");
    row.className = `track${track.id === currentTrackId ? " active" : ""}`;

    const cover = document.createElement("div");
    cover.className = "track-art";
    cover.setAttribute("aria-hidden", "true");
    cover.textContent = track.id === currentTrackId && !audio.paused ? "♫" : "♪";

    const copy = document.createElement("div");
    copy.style.minWidth = "0";
    const title = document.createElement("div");
    title.className = "track-title";
    title.textContent = titleFor(track);
    const meta = document.createElement("div");
    meta.className = "track-meta";
    meta.textContent = `${track.type || "File audio"} · ${formatBytes(track.size)}`;
    copy.append(title, meta);

    const actions = document.createElement("div");
    actions.className = "track-actions";
    const play = document.createElement("button");
    play.className = "icon-button";
    play.type = "button";
    play.setAttribute("aria-label", track.id === currentTrackId && !audio.paused ? "Jeda lagu" : "Putar lagu");
    play.textContent = track.id === currentTrackId && !audio.paused ? "⏸" : "▶";
    play.addEventListener("click", () => {
      if (track.id === currentTrackId && !audio.paused) pauseAudio();
      else playTrack(track.id);
    });

    const remove = document.createElement("button");
    remove.className = "icon-button remove";
    remove.type = "button";
    remove.setAttribute("aria-label", `Hapus ${titleFor(track)} dari koleksi`);
    remove.textContent = "×";
    remove.addEventListener("click", () => deleteTrack(track.id));
    actions.append(play, remove);
    row.append(cover, copy, actions);
    trackList.append(row);
  }
}

function formatBytes(bytes) {
  if (!Number.isFinite(bytes) || bytes <= 0) return "Ukuran tidak diketahui";
  const units = ["B", "KB", "MB", "GB"];
  const index = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  const size = bytes / (1024 ** index);
  return `${size.toFixed(index === 0 ? 0 : 1)} ${units[index]}`;
}

async function refreshTracks() {
  return new Promise((resolve, reject) => {
    const transaction = database.transaction(STORE_NAME, "readonly");
    const request = transaction.objectStore(STORE_NAME).getAll();
    request.onsuccess = () => {
      tracks = request.result.sort((left, right) => left.name.localeCompare(right.name));
      renderTracks();
    };
    transaction.oncomplete = resolve;
    transaction.onerror = () => reject(transaction.error || new Error("Koleksi tidak bisa dibaca dari penyimpanan perangkat."));
  });
}

async function addFiles(files) {
  const audioFiles = Array.from(files).filter((file) => file.type.startsWith("audio/") || /\.(mp3|m4a|aac|wav|ogg|flac|opus)$/i.test(file.name));
  if (audioFiles.length === 0) {
    showNotice("Pilih file audio yang didukung, seperti MP3, M4A, WAV, OGG, atau FLAC.", "error");
    return;
  }
  try {
    await runTransaction("readwrite", (store) => {
      for (const file of audioFiles) {
        store.add({
          name: file.name,
          type: file.type || "audio/mpeg",
          size: file.size,
          lastModified: file.lastModified,
          file
        });
      }
    });
    await refreshTracks();
    showNotice(`${audioFiles.length} lagu ditambahkan dan disimpan di perangkat ini.`, "success");
  } catch (error) {
    showNotice(`Tidak bisa menyimpan lagu. Periksa ruang penyimpanan perangkat: ${error.message}`, "error");
  }
}

async function deleteTrack(id) {
  try {
    await runTransaction("readwrite", (store) => store.delete(id));
    if (id === currentTrackId) stopAudio();
    await refreshTracks();
    showNotice("Lagu dihapus dari koleksi perangkat.", "success");
  } catch (error) {
    showNotice(`Lagu tidak dapat dihapus: ${error.message}`, "error");
  }
}

async function playTrack(id) {
  const track = tracks.find((item) => item.id === id);
  if (!track) {
    showNotice("File lagu tidak ditemukan di koleksi.", "error");
    return;
  }
  if (currentObjectUrl) URL.revokeObjectURL(currentObjectUrl);
  currentObjectUrl = URL.createObjectURL(track.file);
  currentTrackId = track.id;
  updateArtwork(track);
  audio.src = currentObjectUrl;
  document.getElementById("now-title").textContent = titleFor(track);
  document.getElementById("now-artist").textContent = "Koleksi lokal";
  audio.load();
  updateMediaSession(track);
  updateFavoriteButton();
  renderTracks();
  try {
    await audio.play();
    showNotice("");
  } catch (error) {
    showNotice(`Lagu tidak dapat diputar: ${error.message}`, "error");
  }
}

function pauseAudio() {
  audio.pause();
}

function stopAudio() {
  audio.pause();
  audio.removeAttribute("src");
  audio.load();
  if (currentObjectUrl) URL.revokeObjectURL(currentObjectUrl);
  currentObjectUrl = null;
  currentTrackId = null;
  updateArtwork(null);
  document.getElementById("now-title").textContent = "Pilih lagu untuk diputar";
  document.getElementById("now-artist").textContent = "Koleksi lokal";
  updateFavoriteButton();
  seek.value = "0";
  seek.max = "0";
  document.getElementById("elapsed").textContent = "0:00";
  document.getElementById("duration").textContent = "0:00";
  renderTracks();
}

function playNext(fromEnded = false) {
  if (repeatMode === "one" && fromEnded) {
    audio.currentTime = 0;
    audio.play().catch((error) => showNotice(`Lagu tidak dapat diputar: ${error.message}`, "error"));
    return;
  }
  if (tracks.length === 0) return;
  const currentIndex = tracks.findIndex((track) => track.id === currentTrackId);
  let nextIndex;
  if (shuffleEnabled && tracks.length > 1) {
    const candidates = tracks.filter((track) => track.id !== currentTrackId);
    nextIndex = tracks.findIndex((track) => track.id === candidates[Math.floor(Math.random() * candidates.length)].id);
  } else {
    nextIndex = currentIndex + 1;
    if (nextIndex >= tracks.length) {
      if (repeatMode !== "all") {
        if (fromEnded) pauseAudio();
        return;
      }
      nextIndex = 0;
    }
  }
  playTrack(tracks[nextIndex].id);
}

function playPrevious() {
  if (audio.currentTime > 3) {
    audio.currentTime = 0;
    return;
  }
  if (!tracks.length) return;
  const index = tracks.findIndex((track) => track.id === currentTrackId);
  const previousIndex = index <= 0 ? tracks.length - 1 : index - 1;
  playTrack(tracks[previousIndex].id);
}

function updatePlayButton() {
  const playing = !audio.paused && !audio.ended;
  playButton.textContent = playing ? "⏸" : "▶";
  playButton.setAttribute("aria-label", playing ? "Jeda" : "Putar");
  document.querySelector(".player").setAttribute("aria-label", playing ? "Kontrol pemutar, sedang diputar" : "Kontrol pemutar");
  renderTracks();
}

function updateMediaSession(track) {
  if (!("mediaSession" in navigator) || typeof MediaMetadata === "undefined") return;
  navigator.mediaSession.metadata = new MediaMetadata({
    title: titleFor(track),
    artist: "Koleksi lokal",
    album: "HaruMusic",
    artwork: [{ src: "./icons/harumusic-512.png", sizes: "512x512", type: "image/png" }]
  });
  navigator.mediaSession.setActionHandler("play", () => audio.play().catch((error) => showNotice(`Lagu tidak dapat diputar: ${error.message}`, "error")));
  navigator.mediaSession.setActionHandler("pause", pauseAudio);
  navigator.mediaSession.setActionHandler("previoustrack", playPrevious);
  navigator.mediaSession.setActionHandler("nexttrack", () => playNext());
  navigator.mediaSession.setActionHandler("seekto", (details) => {
    if (Number.isFinite(details.seekTime)) audio.currentTime = details.seekTime;
  });
}

document.getElementById("add-button").addEventListener("click", () => filePicker.click());
document.getElementById("artwork-button").addEventListener("click", () => {
  if (!getCurrentTrack()) {
    showNotice("Pilih lagu sebelum menambahkan sampul.", "error");
    return;
  }
  coverPicker.click();
});
coverPicker.addEventListener("change", async () => {
  const image = coverPicker.files?.[0];
  const track = getCurrentTrack();
  coverPicker.value = "";
  if (!image || !track) return;
  if (!image.type.startsWith("image/")) {
    showNotice("Pilih file gambar untuk sampul lagu.", "error");
    return;
  }
  try {
    await runTransaction("readwrite", (store) => store.put({ ...track, cover: image }));
    await refreshTracks();
    const updatedTrack = getCurrentTrack();
    updateArtwork(updatedTrack);
    showNotice("Sampul lagu disimpan di perangkat.", "success");
  } catch (error) {
    showNotice(`Sampul lagu tidak dapat disimpan: ${error.message}`, "error");
  }
});
filePicker.addEventListener("change", async () => {
  await addFiles(filePicker.files || []);
  filePicker.value = "";
});
document.getElementById("search").addEventListener("input", renderTracks);
playButton.addEventListener("click", () => {
  if (!currentTrackId && tracks.length) {
    playTrack(tracks[0].id);
  } else if (audio.paused) {
    audio.play().catch((error) => showNotice(`Lagu tidak dapat diputar: ${error.message}`, "error"));
  } else {
    pauseAudio();
  }
});
document.getElementById("next-button").addEventListener("click", () => playNext());
document.getElementById("previous-button").addEventListener("click", playPrevious);
favoriteButton.addEventListener("click", async () => {
  const track = getCurrentTrack();
  if (!track) {
    showNotice("Pilih lagu sebelum menambahkan ke favorit.", "error");
    return;
  }
  try {
    await runTransaction("readwrite", (store) => store.put({ ...track, favorite: !track.favorite }));
    await refreshTracks();
    updateFavoriteButton();
    showNotice(track.favorite ? "Lagu dihapus dari favorit." : "Lagu ditambahkan ke favorit.", "success");
  } catch (error) {
    showNotice(`Status favorit tidak dapat disimpan: ${error.message}`, "error");
  }
});
moreButton.addEventListener("click", () => {
  moreMenu.hidden = !moreMenu.hidden;
  moreButton.setAttribute("aria-expanded", String(!moreMenu.hidden));
});
document.addEventListener("click", (event) => {
  if (!event.target.closest(".track-info") && !moreMenu.hidden) {
    moreMenu.hidden = true;
    moreButton.setAttribute("aria-expanded", "false");
  }
});
document.getElementById("shuffle-button").addEventListener("click", (event) => {
  shuffleEnabled = !shuffleEnabled;
  event.currentTarget.classList.toggle("selected", shuffleEnabled);
  event.currentTarget.setAttribute("aria-label", `Acak ${shuffleEnabled ? "aktif" : "mati"}`);
  event.currentTarget.setAttribute("aria-pressed", String(shuffleEnabled));
  document.getElementById("shuffle-state").textContent = shuffleEnabled ? "Aktif" : "Mati";
});
document.getElementById("repeat-button").addEventListener("click", (event) => {
  repeatMode = repeatMode === "off" ? "all" : repeatMode === "all" ? "one" : "off";
  event.currentTarget.classList.toggle("selected", repeatMode !== "off");
  event.currentTarget.setAttribute("aria-pressed", String(repeatMode !== "off"));
  event.currentTarget.setAttribute("aria-label", `Ulang ${repeatMode === "off" ? "mati" : repeatMode === "all" ? "semua lagu" : "satu lagu"}`);
  document.getElementById("repeat-state").textContent = repeatMode === "off" ? "Mati" : repeatMode === "all" ? "Semua lagu" : "Satu lagu";
});
seek.addEventListener("input", () => {
  if (Number.isFinite(audio.duration)) audio.currentTime = Number(seek.value);
});
audio.addEventListener("loadedmetadata", () => {
  seek.max = String(Math.floor(audio.duration) || 0);
  document.getElementById("duration").textContent = `-${formatTime(audio.duration)}`;
  updateRangeFill(seek, audio.currentTime, audio.duration);
});
audio.addEventListener("timeupdate", () => {
  seek.value = String(Math.floor(audio.currentTime) || 0);
  document.getElementById("elapsed").textContent = formatTime(audio.currentTime);
  document.getElementById("duration").textContent = `-${formatTime(Math.max(audio.duration - audio.currentTime, 0))}`;
  updateRangeFill(seek, audio.currentTime, audio.duration);
});
volume.addEventListener("input", () => {
  audio.volume = Number(volume.value) / 100;
  updateRangeFill(volume, Number(volume.value), 100);
});
document.getElementById("output-button").addEventListener("click", () => {
  showNotice("Audio diputar melalui perangkat ini. Pilihan speaker eksternal tersedia dari kontrol audio Android.", "");
});
audio.addEventListener("play", updatePlayButton);
audio.addEventListener("pause", updatePlayButton);
audio.addEventListener("ended", () => playNext(true));
audio.addEventListener("error", () => {
  if (currentTrackId !== null) showNotice("Format audio ini tidak didukung oleh browser perangkat.", "error");
});
window.addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  installPrompt = event;
  document.getElementById("install-button").hidden = false;
});
document.getElementById("install-button").addEventListener("click", async () => {
  if (!installPrompt) return;
  try {
    installPrompt.prompt();
    await installPrompt.userChoice;
    installPrompt = null;
    document.getElementById("install-button").hidden = true;
  } catch (error) {
    showNotice(`Aplikasi tidak dapat dipasang: ${error.message}`, "error");
  }
});

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./service-worker.js").catch((error) => {
    showNotice(`Mode offline tidak dapat disiapkan: ${error.message}`, "error");
  });
}

openDatabase()
  .then(async (openedDatabase) => {
    database = openedDatabase;
    audio.volume = Number(volume.value) / 100;
    updateRangeFill(volume, Number(volume.value), 100);
    await refreshTracks();
  })
  .catch((error) => {
    showNotice(`Penyimpanan lokal tidak tersedia: ${error.message}`, "error");
    document.getElementById("add-button").disabled = true;
  });
