# FFmpeg অডিও decoder (P3)

অ্যাপ Media3-এর FFmpeg extension ব্যবহার করে, যাতে MediaCodec যে অডিও decode করতে পারে না (ফোনভেদে AC3, E-AC3, DTS, TrueHD) তা software-এ চলে। শুধু অডিও; ভিডিও decoder এতে নেই।

## কী আছে

- `app/libs/media3-decoder-ffmpeg.aar` — Media3 `1.11.1`-এর `decoder_ffmpeg`, FFmpeg `release/6.0`, NDK `26.1.10909125`, API 24।
- `app/libs/media3-decoder-ffmpeg.build-info.txt` — ঠিক কোন commit, decoder তালিকা আর flag দিয়ে তৈরি।
- চালু decoder: `ac3 eac3 dca truehd`।
- `--enable-gpl` আর `--enable-nonfree` ছাড়া build, অর্থাৎ FFmpeg-এর LGPL রূপ।
- ABI: arm64-v8a, armeabi-v7a, x86, x86_64। 64-bit দুটো ১৬ KB পেজে সাজানো, 32-bit দুটো ৪ KB।
- `PlayerHolder` আগে থেকেই `EXTENSION_RENDERER_MODE_PREFER` দেয়, তাই AAR classpath-এ থাকলেই `FfmpegAudioRenderer` নিজে থেকে চালু হয়। কোনো কোড বদলায়নি।

## আবার বানানো

Media3-এর সংস্করণ (`gradle/libs.versions.toml`-এর `media3`) বদলালে বা decoder তালিকা বদলাতে হলে। Media3-এর স্ক্রিপ্ট Windows-এ সমর্থিত নয়, তাই Linux-এ চলে।

1. GitHub-এ Actions → "Build FFmpeg decoder" → Run workflow (Media3 tag আর FFmpeg branch দেওয়া যায়)। এটা শুধু হাতে চালানো যায়।
2. শেষ হলে artifact `media3-decoder-ffmpeg` নামিয়ে `app/libs/`-এ AAR আর build-info বদলে দিন, এবং PR খুলুন।

workflow: `.github/workflows/ffmpeg-decoder.yml`।

## লাইসেন্স

- FFmpeg LGPL-2.1-or-later। Media3 কোড Apache-2.0।
- FFmpeg native লাইব্রেরিতে static ভাবে জোড়া (`libffmpegJNI.so`)। LGPL মানতে অ্যাপ বিতরণের আগে এগুলো করতে হবে: ব্যবহারকারীকে LGPL উল্লেখসহ নোটিশ দেখানো (অ্যাপের ভেতরে লাইসেন্স স্ক্রিন), আর FFmpeg-এর সোর্স ও build recipe পাওয়ার ব্যবস্থা রাখা। build recipe এই repo-তেই আছে (workflow + build-info), FFmpeg commit নির্দিষ্ট।
- এই কাজে `NOTICE` ফাইল যোগ হয়েছে, কিন্তু অ্যাপের ভেতরের লাইসেন্স স্ক্রিন এখনও নেই; বিতরণের আগে লাগবে।
- এটা আইনি পরামর্শ নয়। বিতরণের আগে একবার যাচাই করে নেওয়া ভালো।

## যাচাই (২০২৬-১২-১২)

যাচাইয়ের পদ্ধতি: ফাইল চালানোর সময় `dumpsys audio`-তে অ্যাপের AudioTrack `started` আছে কি না। decoder না থাকলে track-ই তৈরি হয় না, মানে নিঃশব্দ।

| ফাইল | এমুলেটর: আগে → পরে | ফোন (Realme): আগে → পরে |
|---|---|---|
| `07_h264_ac3.mkv` | নেই → আছে | আছে → আছে |
| `08_h264_eac3.mkv` | নেই → আছে | আছে → আছে |
| `09_h264_dts.mkv` | নেই → আছে | নেই → আছে |
| `10_h264_flac.mkv` (নিয়ন্ত্রণ) | আছে → আছে | আছে → আছে |

এতে প্রমাণ হয় অডিও সিস্টেমে পাঠানো হচ্ছে; কানে শব্দ ঠিক শোনা যাচ্ছে কি না, সুরের গুণ বা A/V sync হাতে শুনে দেখা বাকি। TrueHD-র কোনো পরীক্ষার ফাইল নেই।

## আকার

debug APK, চার ABI-সহ: ২৩,১৪৭,৭৫৭ → ২৭,৮৬৭,৫৫৪ বাইট (**+৪.৭ MB**)। ABI split এখনও নেই (নিচে দেখুন)।
