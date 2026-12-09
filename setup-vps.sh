#!/usr/bin/env bash
set -e

echo "=== Setup HaruMusic Backend di VPS ==="

# 1. Install curl, git, dan Node.js 22 jika belum ada
if ! command -v node >/dev/null 2>&1; then
  sudo apt-get update -y
  sudo apt-get install -y curl git
  curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
  sudo apt-get install -y nodejs
fi

# 2. Install PM2 secara global agar server jalan 24/7
if ! command -v pm2 >/dev/null 2>&1; then
  sudo npm install -g pm2
fi

# 3. Install dependencies project
npm install --omit=dev

# 4. Buka port 3000 jika UFW aktif
if command -v ufw >/dev/null 2>&1 && sudo ufw status | grep -q "Status: active"; then
  sudo ufw allow 3000/tcp
fi

# 5. Jalankan server dengan PM2
pm2 delete harumusic-api >/dev/null 2>&1 || true
PORT=3000 pm2 start src/music-server.js --name harumusic-api
pm2 save

echo "=== Selesai! HaruMusic API berjalan di port 3000 ==="
