# পরীক্ষার মিডিয়া সেট (P1)

কোনো টেস্ট source set নেই, তাই কোন ফাইল চলে আর কোনটা চলে না, তা এই সেট দিয়েই যাচাই হয়। P2 (error বার্তা), P3 (FFmpeg অডিও), M3 (সাবটাইটেল, অডিও ট্র্যাক) আর পরে libmpv — সবগুলো এই সেট ব্যবহার করবে।

## তৈরি করা

সেটটা repo-তে রাখা হয়নি (প্রায় ৩০ MB)। স্ক্রিপ্ট দিয়ে বানাতে হয়। সব ফাইল ১০ সেকেন্ডের, ৬৪০×৩৬০ (পোর্ট্রেটটা ৩৬০×৬৪০), শব্দ ৪৪০ Hz-এর সুর।

```bash
FFMPEG=/path/to/ffmpeg scripts/make-test-media.sh OUT_DIR
```

দরকার: libx264, libx265, libvpx-vp9, libsvtav1, libopus, ac3/eac3/dca/flac encoder আছে এমন "full" ffmpeg build।
এরপর `OUT_DIR`-এর সব ফাইল ফোনের `Movies/OmniPlayTest/`-এ কপি করতে হবে (`12_sidecar_srt.srt` একই ফোল্ডারে, একই নামে)।

## ফাইলের তালিকা আর আশা

"আশা" মানে চাওয়া আচরণ, ভবিষ্যতে যা হওয়া উচিত। "এমুলেটরে" আর "ফোনে" কলামে আছে আজ ২০২৬-১২-১২ তারিখে Android 17 (API 37) এমুলেটরে আর Realme RMX3395 (Android 14) ফোনে বর্তমান Media3 engine কী করেছে, শুধু session-এর অবস্থা দেখে। **PLAYING মানে error আসেনি; এটা প্রমাণ করে না যে ছবি আর শব্দ দুটোই আসছে।** শব্দ, সাবটাইটেল আর ট্র্যাক বদল ফোনে হাতে দেখতে হবে।

| ফাইল | কী আছে | আশা | এমুলেটরে | ফোনে |
|---|---|---|---|---|
| `01_h264_aac.mp4` | H.264 + AAC | ছবি ও শব্দ চলে | PLAYING | PLAYING |
| `02_hevc_aac.mp4` | HEVC (hvc1) + AAC | চলে (হার্ডওয়্যার ডিকোডার থাকলে) | PLAYING | PLAYING |
| `03_hevc_aac.mkv` | HEVC + AAC, MKV | চলে | PLAYING | PLAYING |
| `04_hevc_10bit.mkv` | HEVC 10-bit | চলে, না পারলে পরিষ্কার বার্তা | **ERROR** (MediaCodecVideoRenderer) | PLAYING |
| `05_vp9_opus.webm` | VP9 + Opus | চলে | PLAYING | PLAYING |
| `06_av1_opus.mkv` | AV1 + Opus | চলে, না পারলে পরিষ্কার বার্তা | PLAYING | PLAYING |
| `07_h264_ac3.mkv` | AC3 অডিও | শব্দ আসে (P3) | PLAYING; ffmpeg decoder যোগের পর AudioTrack আছে, কানে শোনা বাকি | PLAYING; ffmpeg decoder যোগের পর AudioTrack আছে, কানে শোনা বাকি |
| `08_h264_eac3.mkv` | E-AC3 অডিও | শব্দ আসে (P3) | PLAYING; ffmpeg decoder যোগের পর AudioTrack আছে, কানে শোনা বাকি | PLAYING; ffmpeg decoder যোগের পর AudioTrack আছে, কানে শোনা বাকি |
| `09_h264_dts.mkv` | DTS অডিও | শব্দ আসে (P3) | PLAYING; ffmpeg decoder যোগের পর AudioTrack আছে, কানে শোনা বাকি | PLAYING; ffmpeg decoder যোগের পর AudioTrack আছে, কানে শোনা বাকি |
| `10_h264_flac.mkv` | FLAC অডিও | শব্দ আসে | PLAYING | PLAYING |
| `11_dual_audio.mkv` | দুই অডিও ট্র্যাক (৪৪০ Hz, ৮৮০ Hz) | ট্র্যাক বদলালে সুর বদলায় (M3) | PLAYING, বদল অযাচাইকৃত | PLAYING, বদল অযাচাইকৃত |
| `12_sidecar_srt.mp4` + `.srt` | পাশের SRT ফাইল | সাবটাইটেল দেখায় (M3) | PLAYING, সাবটাইটেল অযাচাইকৃত | PLAYING, সাবটাইটেল অযাচাইকৃত |
| `13_embedded_srt.mkv` | ভেতরে SRT | সাবটাইটেল দেখায় (M3) | PLAYING, অযাচাইকৃত | PLAYING, অযাচাইকৃত |
| `14_embedded_ass.mkv` | ভেতরে ASS | সাবটাইটেল দেখায় (M3) | PLAYING, অযাচাইকৃত | PLAYING, অযাচাইকৃত |
| `15_mov_text.mp4` | ভেতরে mov_text | সাবটাইটেল দেখায় (M3) | PLAYING, অযাচাইকৃত | PLAYING, অযাচাইকৃত |
| `16_truncated.mp4` | কাটা MP4 (moov নেই) | পরিষ্কার error বার্তা (P2) | **ERROR** (Source error) | **ERROR** (Source error) |
| `17_garbage.mkv` | এলোমেলো বাইট | পরিষ্কার error বার্তা (P2) | **ERROR** (Source error) | **ERROR** (Source error) |
| `18_portrait.mp4` | পোর্ট্রেট ৩৬০×৬৪০ | ঠিক আকারে দেখায় | PLAYING | PLAYING |
| `19_audio_only.m4a` | শুধু অডিও | শব্দ চলে | PLAYING | **ERROR** (Source error)* |

\* `19_audio_only.m4a` ফোনে Source error দিয়েছে, কিন্তু কারণ কোডেক নয় বলে সন্দেহ: ফোনে অ্যাপের `READ_MEDIA_AUDIO` অনুমতি দেওয়া নেই (appops `ignore`), আর লাইব্রেরিতে অডিও ট্যাব এখনও placeholder। অনুমতি দিয়ে আবার চালিয়ে নিশ্চিত করা বাকি।

## পড়ার সময় সাবধানতা

- এমুলেটরের ফল ফোনের ফল নয়: ১০-bit HEVC এমুলেটরে ERROR, ফোনে PLAYING। হার্ডওয়্যার ডিকোডার ডিভাইসভেদে আলাদা।
- PLAYING শুধু "error আসেনি" বোঝায়। শব্দ, সাবটাইটেল আর ট্র্যাক বদল কানে/চোখে দেখা এখনও বাকি।
