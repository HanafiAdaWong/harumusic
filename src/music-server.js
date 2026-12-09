const express = require('express');
const ytSearch = require('yt-search');
const { Ytdl } = require('@distube/ytdl-core');
const ytdl = new Ytdl();

const app = express();
const PORT = process.env.PORT || process.env.SERVER_PORT || process.env.MUSIC_API_PORT || 3000;

app.get('/', (req, res) => {
  res.json({ status: 'ok', service: 'HaruMusic Online API' });
});

app.get('/api/trending', async (req, res) => {
  try {
    const r = await ytSearch('top hits 2026 official audio');
    const videos = (r.videos || []).slice(0, 25).map(v => ({
      id: v.videoId,
      title: v.title,
      artist: v.author?.name || 'YouTube Music',
      album: 'YouTube',
      durationMs: (v.seconds || 0) * 1000,
      artworkUrl: v.thumbnail || null,
      streamUrl: `/api/stream/${v.videoId}`
    }));
    res.json({ data: videos });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/search', async (req, res) => {
  const q = (req.query.q || '').trim();
  if (!q) {
    return res.json({ data: [] });
  }
  try {
    const r = await ytSearch(`${q} official audio`);
    const videos = (r.videos || []).slice(0, 25).map(v => ({
      id: v.videoId,
      title: v.title,
      artist: v.author?.name || 'YouTube Music',
      album: 'YouTube',
      durationMs: (v.seconds || 0) * 1000,
      artworkUrl: v.thumbnail || null,
      streamUrl: `/api/stream/${v.videoId}`
    }));
    res.json({ data: videos });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/stream/:id', async (req, res) => {
  const videoId = req.params.id;
  try {
    res.setHeader('Content-Type', 'audio/mp4');
    res.setHeader('Accept-Ranges', 'bytes');
    const stream = ytdl.download(videoId, {
      filter: { hasAudio: true, hasVideo: false },
      quality: 'highestaudio'
    });
    stream.on('error', (err) => {
      if (!res.headersSent) {
        res.status(500).json({ error: err.message });
      }
    });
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
  const title = (req.query.title || '').trim();
  const artist = (req.query.artist || '').trim();
  if (!title) {
    return res.json({ lyrics: null });
  }
  try {
    const cleanTitle = title
      .replace(/\(.*?\)|\[.*?\]/g, '')
      .replace(/official\s*(video|audio|lyric\s*video|mv)/gi, '')
      .trim();
    const q = encodeURIComponent(`${cleanTitle} ${artist}`.trim());
    const resp = await fetch(`https://lrclib.net/api/search?q=${q}`);
    if (!resp.ok) {
      return res.json({ lyrics: null });
    }
    const items = await resp.json();
    const match = Array.isArray(items)
      ? items.find(i => i.plainLyrics || i.syncedLyrics)
      : null;
    const lyrics = match?.plainLyrics || match?.syncedLyrics?.replace(/\[\d+:\d+\.\d+\]\s*/g, '') || null;
    res.json({ lyrics });
  } catch (err) {
    res.json({ lyrics: null });
  }
});

app.listen(PORT, '0.0.0.0', () => {
  console.log(`HaruMusic Online API running on http://0.0.0.0:${PORT}`);
});
