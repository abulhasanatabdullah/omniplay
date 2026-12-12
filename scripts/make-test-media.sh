#!/usr/bin/env bash
# Generates the OmniPlay test media set described in docs/test-media.md.
# Usage: scripts/make-test-media.sh OUT_DIR   (needs a full ffmpeg build; set FFMPEG to override)
set -euo pipefail
FF="${FFMPEG:-ffmpeg}"
OUT="${1:?usage: make-test-media.sh OUT_DIR}"
mkdir -p "$OUT"
cd "$OUT"

D=10
V="-f lavfi -i testsrc2=size=640x360:rate=25:duration=$D"
V10="-f lavfi -i testsrc2=size=640x360:rate=25:duration=$D"
A440="-f lavfi -i sine=frequency=440:duration=$D"
A880="-f lavfi -i sine=frequency=880:duration=$D"
Q="-v error -y"

cat > subs.srt <<'SRT'
1
00:00:01,000 --> 00:00:04,000
First subtitle line

2
00:00:05,000 --> 00:00:08,000
Second subtitle line
SRT

# video codecs, AAC audio
$FF $Q $V $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest 01_h264_aac.mp4
$FF $Q $V $A440 -c:v libx265 -preset ultrafast -pix_fmt yuv420p -tag:v hvc1 -c:a aac -shortest 02_hevc_aac.mp4
$FF $Q $V $A440 -c:v libx265 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest 03_hevc_aac.mkv
$FF $Q $V10 $A440 -c:v libx265 -preset ultrafast -pix_fmt yuv420p10le -c:a aac -shortest 04_hevc_10bit.mkv
$FF $Q $V $A440 -c:v libvpx-vp9 -deadline realtime -cpu-used 8 -c:a libopus -shortest 05_vp9_opus.webm
$FF $Q $V $A440 -c:v libsvtav1 -preset 10 -c:a libopus -shortest 06_av1_opus.mkv

# audio codecs, H.264 video
$FF $Q $V $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a ac3 -shortest 07_h264_ac3.mkv
$FF $Q $V $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a eac3 -shortest 08_h264_eac3.mkv
$FF $Q $V $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -strict -2 -c:a dca -shortest 09_h264_dts.mkv
$FF $Q $V $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a flac -shortest 10_h264_flac.mkv

# two audio tracks (440 Hz and 880 Hz), so switching is audible
$FF $Q $V $A440 $A880 -map 0:v -map 1:a -map 2:a -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac \
  -metadata:s:a:0 language=eng -metadata:s:a:1 language=spa -shortest 11_dual_audio.mkv

# subtitles: external SRT sidecar, embedded SRT in MKV, embedded ASS in MKV, mov_text in MP4
$FF $Q $V $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest 12_sidecar_srt.mp4
cp subs.srt 12_sidecar_srt.srt
$FF $Q $V $A440 -i subs.srt -map 0:v -map 1:a -map 2:s -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -c:s srt -shortest 13_embedded_srt.mkv
$FF $Q -i subs.srt 14_subs.ass
$FF $Q $V $A440 -i 14_subs.ass -map 0:v -map 1:a -map 2:s -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -c:s ass -shortest 14_embedded_ass.mkv
$FF $Q $V $A440 -i subs.srt -map 0:v -map 1:a -map 2:s -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -c:s mov_text -shortest 15_mov_text.mp4
rm -f 14_subs.ass subs.srt

# corrupt files: truncated MP4 (moov missing), garbage with a video extension
head -c 60000 01_h264_aac.mp4 > 16_truncated.mp4
head -c 50000 /dev/urandom > 17_garbage.mkv

# odd shapes: portrait video and an audio-only file
$FF $Q -f lavfi -i testsrc2=size=360x640:rate=25:duration=$D $A440 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest 18_portrait.mp4
$FF $Q $A440 -c:a aac 19_audio_only.m4a

ls -l
