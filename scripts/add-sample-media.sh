#!/usr/bin/env bash
# Puts test photos, screenshots and videos of different sizes on a connected emulator or phone,
# so SwipeSpace has something to sort. Only for testing: run it against an emulator, not your
# real phone, unless you're happy to have these files in your gallery.
#
# Usage:  scripts/add-sample-media.sh [number-of-photos]   (default 12)
set -euo pipefail

ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
COUNT="${1:-12}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

"$ADB" get-state >/dev/null || { echo "No device connected. Start the emulator first."; exit 1; }

echo "Making $COUNT photos..."
# Random-noise pictures barely compress, so their size depends on their dimensions.
python3 -I - "$TMP" "$COUNT" <<'PY'
import os, struct, sys
out, count = sys.argv[1], int(sys.argv[2])
for i in range(count):
    w = 400 + (i * 3600) // max(count - 1, 1)  # 400 px wide up to 4000 px wide
    h = w * 3 // 4
    row = (w * 3 + 3) & ~3
    header = b"BM" + struct.pack("<IHHI", 54 + row * h, 0, 0, 54) + struct.pack("<IiiHHIIiiII", 40, w, h, 1, 24, 0, row * h, 2835, 2835, 0, 0)
    with open(os.path.join(out, f"IMG_SAMPLE_{i:03d}.bmp"), "wb") as f:
        f.write(header)
        for _ in range(h):
            f.write(os.urandom(row))
PY
for bmp in "$TMP"/*.bmp; do
  sips -s format jpeg -s formatOptions 90 "$bmp" --out "${bmp%.bmp}.jpg" >/dev/null
  rm "$bmp"
done
"$ADB" shell mkdir -p /sdcard/DCIM/Camera /sdcard/Pictures/Screenshots /sdcard/Movies
"$ADB" push "$TMP"/*.jpg /sdcard/DCIM/Camera/ >/dev/null 2>&1

echo "Taking 3 screenshots..."
for i in 1 2 3; do
  "$ADB" shell screencap -p "/sdcard/Pictures/Screenshots/Screenshot_sample_$i.png"
done

echo "Recording 3 short videos (about 10 seconds)..."
"$ADB" shell screenrecord --time-limit 5 --bit-rate 20000000 /sdcard/Movies/sample_video_big.mp4
"$ADB" shell screenrecord --time-limit 3 --bit-rate 8000000 /sdcard/Movies/sample_video_medium.mp4
"$ADB" shell screenrecord --time-limit 2 --bit-rate 2000000 /sdcard/Movies/sample_video_small.mp4

echo "Asking Android to index the new files..."
"$ADB" shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null

echo "Done. Open SwipeSpace and tap 'Show largest files'."
