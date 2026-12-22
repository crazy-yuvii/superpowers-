#!/usr/bin/env bash
set -euo pipefail

OUT_DIR="$(cd "$(dirname "$0")/.." && pwd)/mods-deps"
mkdir -p "$OUT_DIR"

fetch_modrinth() {
  local slug="$1"
  echo "Fetching $slug for Minecraft 26.3 (Fabric)..."
  local json
  json=$(curl -fsSL "https://api.modrinth.com/v2/project/${slug}/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%2226.3%22%5D")
  local url filename
  url=$(echo "$json" | python3 -c "import sys,json; d=json.load(sys.stdin)[0]['files']; f=[x for x in d if x.get('primary')][0]; print(f['url'])")
  filename=$(echo "$json" | python3 -c "import sys,json; d=json.load(sys.stdin)[0]['files']; f=[x for x in d if x.get('primary')][0]; print(f['filename'])")
  curl -fsSL "$url" -o "$OUT_DIR/$filename"
  echo "Downloaded $filename"
}

fetch_modrinth "fabric-api"
fetch_modrinth "player-animation-library"

echo "Done! Copy all JARs from $OUT_DIR + your compiled mod JAR into your client & server mods/ folders."
