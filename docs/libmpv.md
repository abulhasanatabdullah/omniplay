# libmpv (Phase 4, প্রথম ধাপ)

অ্যাপে এখন একটা LGPL libmpv আছে, কিন্তু **কোনো engine এখনও তা ব্যবহার করে না**। `PlaybackEngine`-এর libmpv implementation, Media3 ব্যর্থ হলে স্বয়ংক্রিয় failover, আর সাবটাইটেল/অডিও delay পরের কাজ।

## কী আছে

- `app/libs/libmpv-lgpl-arm64.aar` — mpv 0.42.0, FFmpeg 9.1, libass, libplacebo, dav1d ইত্যাদি। শুধু **arm64-v8a**।
- `app/libs/libmpv-lgpl-arm64.build-info.txt` — ঠিক কোন upstream commit, কী বদলানো হয়েছে, FFmpeg flag, dependency সংস্করণ।
- `app/src/debug/.../MpvSpikeActivity.kt` — শুধু debug build-এ। একটা ফাইল libmpv দিয়ে চালিয়ে দেখার জন্য:
  ```
  adb shell am start -n com.abdullah.omniplay/.MpvSpikeActivity --es path /sdcard/Movies/OmniPlayTest/ফাইল.mkv
  adb logcat -s MpvSpike
  ```
- Java API: `dev.jdtech.mpv.MPVLib`।

## কীভাবে বানানো

আলাদা private repo `omniplay-libmpv`-এর workflow (`build.yaml`, হাতে চালাতে হয়) upstream
`jarnedemeulemeester/libmpv-android`-কে একটা নির্দিষ্ট commit-এ নিয়ে বদলে বানায়:

| বদল | কেন |
|---|---|
| FFmpeg থেকে `--enable-gpl` বাদ (`--enable-version3` থাকে) | mbedtls Apache-2.0, তাই version3 লাগে। ফল LGPL-3.0-or-later, GPL নয় |
| mpv `-Dgpl=false` | GPL-only কোড বাদ |
| `libpostproc` link বাদ | শুধু GPL build-এ থাকে |
| শুধু arm64 | ABI splits আগে ঠিক হোক |
| `compileSdk` ৩৭ → ৩৬ | নইলে AAR অ্যাপকে compileSdk ৩৭ চাইতে বাধ্য করে |

workflow শেষে `.so` ফাইলে `--enable-gpl` বা `--enable-nonfree` পেলে build ফেল করায়।
upstream-এর বানানো AAR (`dev.jdtech.mpv:libmpv`) ব্যবহার করা যায় না: তার FFmpeg `--enable-gpl` দিয়ে বানানো, ফলে পুরো অ্যাপ GPL হয়ে যেত।

## minSdk ২৬

libmpv-র native অংশ API ২৬-এ বানানো, তাই অ্যাপের `minSdk` ২৪ থেকে ২৬ হয়েছে (API ২৪–২৫ ফোন আর সমর্থিত নয়)।

## যা এখনও বাকি

- **ABI**: AAR-এ শুধু arm64। অ্যাপের APK-তে x86/armv7-ও থাকে (Media3 FFmpeg AAR-এর জন্য), কিন্তু সেগুলোতে libmpv নেই। libmpv engine যোগ করার সময় runtime-এ ABI দেখে নিতে হবে; ABI splits আলাদা কাজ।
- **লাইসেন্স স্ক্রিন**: FFmpeg ও mpv LGPL, native লাইব্রেরি shared (`.so`) হিসেবে জোড়া। বিতরণের আগে অ্যাপের ভেতরে লাইসেন্স স্ক্রিন, আর সোর্স ও build recipe পাওয়ার ব্যবস্থা লাগবে (recipe: `omniplay-libmpv` repo + build-info)। `NOTICE` হালনাগাদ হয়েছে।
- এটা আইনি পরামর্শ নয়।

## যাচাই (২০২৬-১২-১৯)

ফোনে (Realme, arm64) debug `MpvSpikeActivity` দিয়ে (প্রথমবার spike AAR-এ, শেষবার এই চূড়ান্ত AAR ও minSdk ২৬ build-এ `09_h264_dts.mkv` আবার): `09_h264_dts.mkv` (DTS অডিও, Media3 FFmpeg decoder-এও যা শোনা যায়নি) আর `14_embedded_ass.mkv` চলেছে, `hwdec=mediacodec`, পজিশন এগিয়েছে। অডিও কানে শোনা হয়নি, ASS সাবটাইটেল দেখা হয়নি।
