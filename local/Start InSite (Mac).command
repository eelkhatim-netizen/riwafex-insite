#!/bin/bash
# Riwafex InSite - local server for macOS / Linux (uses the built-in python3).
cd "$(dirname "$0")/../web" || exit 1
PORT=8080
while lsof -iTCP:$PORT -sTCP:LISTEN >/dev/null 2>&1; do PORT=$((PORT+1)); done
echo ""
echo "  Riwafex InSite is running at http://localhost:$PORT/"
echo "  Keep this window open while you work. Close it to stop."
echo ""
( sleep 1; open "http://localhost:$PORT/" 2>/dev/null || xdg-open "http://localhost:$PORT/" ) &
exec python3 -m http.server "$PORT" --bind 127.0.0.1
