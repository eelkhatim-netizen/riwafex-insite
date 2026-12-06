#!/bin/bash
# Riwafex InSite - builds "Riwafex InSite.app" on your Desktop with the app icon.
# Double-click the new app to open InSite in its own window. Run this again if you move the folder.
HERE="$(cd "$(dirname "$0")" && pwd)"
APP="$HOME/Desktop/Riwafex InSite.app"
rm -rf "$APP"; mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources"
# icon: build an .icns from insite.png
IS="$(mktemp -d)/insite.iconset"; mkdir -p "$IS"
for n in 16 32 128 256 512; do
  sips -z $n $n "$HERE/insite.png" --out "$IS/icon_${n}x${n}.png" >/dev/null
  d=$((n*2)); [ $d -le 512 ] && sips -z $d $d "$HERE/insite.png" --out "$IS/icon_${n}x${n}@2x.png" >/dev/null
done
iconutil -c icns "$IS" -o "$APP/Contents/Resources/insite.icns"
cat > "$APP/Contents/Info.plist" <<PL
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
<key>CFBundleName</key><string>Riwafex InSite</string>
<key>CFBundleIdentifier</key><string>com.riwafex.insite.local</string>
<key>CFBundleExecutable</key><string>insite</string>
<key>CFBundleIconFile</key><string>insite</string>
<key>CFBundlePackageType</key><string>APPL</string>
</dict></plist>
PL
cat > "$APP/Contents/MacOS/insite" <<SH
#!/bin/bash
WEB="$HERE/../web"
PORT=""
for p in \$(seq 8080 8099); do
  if curl -s -m 1 "http://localhost:\$p/manifest.json" | grep -q "Riwafex InSite"; then PORT=\$p; break; fi
done
if [ -z "\$PORT" ]; then
  PORT=8080; while lsof -iTCP:\$PORT -sTCP:LISTEN >/dev/null 2>&1; do PORT=\$((PORT+1)); done
  cd "\$WEB" && nohup python3 -m http.server "\$PORT" --bind 127.0.0.1 >/dev/null 2>&1 &
  sleep 1
fi
U="http://localhost:\$PORT/"
for b in "Google Chrome" "Microsoft Edge"; do
  [ -d "/Applications/\$b.app" ] && { open -na "\$b" --args --app="\$U"; exit 0; }
done
open "\$U"
SH
chmod +x "$APP/Contents/MacOS/insite"
touch "$APP"
echo ""; echo "  Done. 'Riwafex InSite' is now on your Desktop."; echo ""
