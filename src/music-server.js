const express = require('express');
const path = require('path');
const fs = require('fs');
const ytSearch = require('yt-search');
const { Ytdl } = require('@distube/ytdl-core');
const ytdl = new Ytdl();

const app = express();
const PORT = process.env.PORT || process.env.SERVER_PORT || process.env.MUSIC_API_PORT || 3000;

const searchCache = new Map();
const CACHE_TTL_MS = 10 * 60 * 1000;

function getCached(key) {
  const entry = searchCache.get(key);
  if (!entry) return null;
  if (Date.now() - entry.ts > CACHE_TTL_MS) {
    searchCache.delete(key);
    return null;
  }
  return entry.data;
}

function setCached(key, data) {
  searchCache.set(key, { data, ts: Date.now() });
}

app.get('/', (req, res) => {
  res.json({ status: 'ok', service: 'HaruMusic Online API' });
});

app.get('/api/version', (req, res) => {
  res.json({
    versionCode: 8,
    versionName: '0.7.1',
    apkUrl: '/download'
  });
});

app.get('/download', (req, res) => {
  const apkPath = path.join(__dirname, '..', 'releases', 'HaruMusic.apk');
  if (!fs.existsSync(apkPath)) {
    return res.status(404).json({ error: 'APK belum tersedia' });
  }
  res.download(apkPath, 'HaruMusic.apk');
});

app.get('/api/trending', async (req, res) => {
  const cached = getCached('trending');
  if (cached) return res.json({ data: cached });
  try {
    const r = await ytSearch({ query: 'top hits 2026 official audio', pages: 1 });
    const videos = (r.videos || []).slice(0, 25).map(v => ({
      id: v.videoId,
      title: v.title,
      artist: v.author?.name || 'YouTube Music',
      album: 'YouTube',
      durationMs: (v.seconds || 0) * 1000,
      artworkUrl: v.thumbnail || null,
      streamUrl: `/api/stream/${v.videoId}`
    }));
    setCached('trending', videos);
    res.json({ data: videos });
  } catch (err) {
    console.error('import-playlist error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/search', async (req, res) => {
  const q = (req.query.q || '').trim();
  if (!q) {
    return res.json({ data: [] });
  }
  const cacheKey = `search:${q.toLowerCase()}`;
  const cached = getCached(cacheKey);
  if (cached) return res.json({ data: cached });
  try {
    const r = await ytSearch({ query: `${q} official audio`, pages: 1 });
    const videos = (r.videos || []).slice(0, 20).map(v => ({
      id: v.videoId,
      title: v.title,
      artist: v.author?.name || 'YouTube Music',
      album: 'YouTube',
      durationMs: (v.seconds || 0) * 1000,
      artworkUrl: v.thumbnail || null,
      streamUrl: `/api/stream/${v.videoId}`
    }));
    setCached(cacheKey, videos);
    res.json({ data: videos });
  } catch (err) {
    console.error('import-playlist error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/import-playlist', async (req, res) => {
  const rawUrl = (req.query.url || '').trim();
  if (!rawUrl) {
    return res.status(400).json({ error: 'URL playlist kosong' });
  }
  try {
    const ytListMatch = rawUrl.match(/[?&]list=([a-zA-Z0-9_-]+)/);
    if (ytListMatch) {
      const list = await ytdl.getPlaylist(ytListMatch[1]);
      const items = list.videos || list.items || [];
      const videos = items.slice(0, 500).map(v => ({
        id: v.id || v.videoId,
        title: v.title || 'Unknown Title',
        artist: v.author?.name || 'YouTube',
        album: list.title || 'YouTube Playlist',
        durationMs: (v.durationSec || v.seconds || 0) * 1000,
        artworkUrl: v.thumbnails?.[0]?.url || v.thumbnail || `https://i.ytimg.com/vi/${v.id || v.videoId}/hqdefault.jpg`,
        streamUrl: `/api/stream/${v.id || v.videoId}`
      })).filter(v => v.id);
      return res.json({ name: list.title || 'YouTube Playlist', data: videos });
    }

    const spMatch = rawUrl.match(/open\.spotify\.com\/playlist\/([a-zA-Z0-9]+)/);
    if (spMatch) {
      const embedResp = await fetch(`https://open.spotify.com/embed/playlist/${spMatch[1]}`, {
        headers: {
          'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36'
        }
      });
      const html = await embedResp.text();
      const nextDataMatch = html.match(/<script id="__NEXT_DATA__"[^>]*>(.*?)<\/script>/);
      let playlistName = 'Spotify Playlist';
      const queries = [];
      if (nextDataMatch) {
        const nextData = JSON.parse(nextDataMatch[1]);
        const entity = nextData?.props?.pageProps?.state?.data?.entity;
        if (entity?.name) playlistName = entity.name;
        const trackList = entity?.trackList || [];
        for (const t of trackList.slice(0, 500)) {
          if (t.title) {
            queries.push(`${t.title} ${t.subtitle || ''}`.trim());
          }
        }
      }
      if (queries.length === 0) {
        return res.status(400).json({ error: 'Tidak dapat membaca lagu dari playlist Spotify ini (pastikan playlist bersifat Public).' });
      }
      const resolved = [];
      for (let i = 0; i < queries.length; i += 5) {
        const batch = queries.slice(i, i + 5);
        const batchResults = await Promise.all(batch.map(async (q) => {
          try {
            const r = await ytSearch({ query: `${q} official audio`, pages: 1 });
            const v = r.videos?.[0];
            if (!v) return null;
            return {
              id: v.videoId,
              title: v.title,
              artist: v.author?.name || 'Spotify Import',
              album: playlistName,
              durationMs: (v.seconds || 0) * 1000,
              artworkUrl: v.thumbnail || null,
              streamUrl: `/api/stream/${v.videoId}`
            };
          } catch {
            return null;
          }
        }));
        resolved.push(...batchResults.filter(Boolean));
      }
      return res.json({ name: playlistName, data: resolved });
    }

    res.status(400).json({ error: 'Link harus berupa playlist YouTube atau Spotify' });
  } catch (err) {
    console.error('import-playlist error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/stream/:id', async (req, res) => {
  const videoId = req.params.id;
  try {
    res.setHeader('Content-Type', 'audio/mp4');
    const stream = ytdl.download(videoId, {
      filter: { hasAudio: true, hasVideo: false },
      quality: 'highestaudio'
    });
    stream.on('error', (err) => {
      if (!res.headersSent) {
        res.status(500).json({ error: err.message });
      } else {
        res.destroy(err);
      }
    });
    res.once('close', () => stream.destroy());
    stream.pipe(res);
  } catch (err) {
    if (!res.headersSent) {
      res.status(500).json({ error: err.message });
    }
  }
});

app.get('/api/autoplay', async (req, res) => {
  const videoId = (req.query.id || '').trim();
  const title = (req.query.title || '').trim();
  const artist = (req.query.artist || '').trim();
  try {
    let tracks = [];
    if (videoId) {
      const info = await ytdl.getInfo(videoId);
      const related = info?.related_videos || [];
      tracks = related
        .filter(v => v.id && v.title && v.id !== videoId)
        .slice(0, 15)
        .map(v => ({
          id: v.id,
          title: v.title,
          artist: v.author?.name || artist || 'YouTube Music',
          album: 'Autoplay',
          durationMs: (v.length_seconds || 0) * 1000,
          artworkUrl: v.thumbnails?.[0]?.url || `https://i.ytimg.com/vi/${v.id}/hqdefault.jpg`,
          streamUrl: `/api/stream/${v.id}`
        }));
    }
    if (tracks.length === 0 && (artist || title)) {
      const r = await ytSearch(`${artist || title} mix similar songs`);
      tracks = (r.videos || [])
        .filter(v => v.videoId && v.videoId !== videoId)
        .slice(0, 15)
        .map(v => ({
          id: v.videoId,
          title: v.title,
          artist: v.author?.name || 'YouTube Music',
          album: 'Autoplay',
          durationMs: (v.seconds || 0) * 1000,
          artworkUrl: v.thumbnail || null,
          streamUrl: `/api/stream/${v.videoId}`
        }));
    }
    res.json({ data: tracks });
  } catch (err) {
    res.json({ data: [] });
  }
});

app.get('/api/lyrics', async (req, res) => {
  const title = typeof req.query.title === 'string' ? req.query.title.trim() : '';
  const artist = typeof req.query.artist === 'string' ? req.query.artist.trim() : '';
  const duration = Number(req.query.duration);
  if (!title) {
    return res.json({ lyrics: null });
  }
  try {
    const cleanTitle = title
      .replace(/\(.*?\)|\[.*?\]/g, '')
      .replace(/official\s*(video|audio|lyric\s*video|mv)/gi, '')
      .trim();
    const q = encodeURIComponent(`${cleanTitle} ${artist}`.trim());
    const resp = await fetch(`https://lrclib.net/api/search?q=${q}`, { signal: AbortSignal.timeout(6500) });
    if (!resp.ok) {
      return res.json({ lyrics: null });
    }
    const items = await resp.json();
    const candidates = Array.isArray(items) ? items.filter(i => i?.plainLyrics || i?.syncedLyrics) : [];
    const nearby = duration > 0 ? candidates.filter(i => Math.abs(i.duration - duration) <= 4) : candidates;
    const match = nearby.find(i => i.syncedLyrics) || nearby[0] || candidates[0];
    const lyrics = match?.plainLyrics || match?.syncedLyrics?.replace(/\[\d+:\d+(?:[.:]\d+)?\][ \t]*/g, '') || null;
    const syncedLyrics = nearby.includes(match) ? match?.syncedLyrics || null : null;
    res.json({ lyrics, syncedLyrics });
  } catch (err) {
    res.json({ lyrics: null });
  }
});

app.listen(PORT, '0.0.0.0', () => {
  console.log(`HaruMusic Online API running on http://0.0.0.0:${PORT}`);
});
