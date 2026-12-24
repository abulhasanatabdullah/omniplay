# libmpv (Phase 4)

অ্যাপে একটা LGPL libmpv আছে, আর `MpvEngine` সেটা `PlaybackEngine`-এর পেছনে চালায়।

## engine কীভাবে বাছা হয়

`PlayerActivity` সরাসরি `FailoverEngine` ধরে। সে `Media3Engine` দিয়ে শুরু করে। Media3 `UnsupportedFormat` বা `DecoderFailed` জানালে একই queue, একই অবস্থানে `MpvEngine`-এ চলে যায় (`FailoverEngine.kt`)। UI কিছু টের পায় না: render view একটা `FrameLayout`-এর ভেতরে বদলে যায়। একবার libmpv-তে গেলে ওই স্ক্রিনের বাকি সময় সেখানেই থাকে।

debug build-এ জোর করে libmpv চালানো যায়: `adb shell am start -a android.intent.action.VIEW -d <uri> -t video/x-matroska --es engine mpv -n com.abdullah.omniplay/.player.PlayerActivity`।

## `MpvEngine` যা করে

queue (একবারে একটা ফাইল খোলে, তাই fd জমে না), seek, speed, next/previous, অডিও/সাবটাইটেল ট্র্যাক বাছা, সাইডকার সাবটাইটেল (cache-এ কপি করে `sub-add`), সাবটাইটেল delay (`sub-delay`), অডিও delay (`audio-delay`), সাবটাইটেল স্টাইল (আকার, রং, পটভূমি), resize মোড, A-B repeat, sleep timer, ভলিউম boost (`volume` ১০০–২০০), resume অবস্থান (`start=`)।

## Equaliser ([~], libmpv-তে কখনও চালানো হয়নি)

`Equalizer` effect বসে একটা audio session-এ, তাই mpv-কে session নম্বর জানাতে হয়। mpv 0.42.0-র `audio/out/ao_audiotrack.c` অনুযায়ী option-টার নাম `audiotrack-session-id` (পূর্ণসংখ্যা; ০ মানে Android নিজে বাছে), আর সেটা পড়া হয় শুধু অডিও আউটপুট খোলার সময়। তাই `MpvEngine.useAudioSession` property বসিয়ে `ao-reload` দেয় (manual-এ এটা "undocumented/internal" বলা, তাই mpv বদলালে আবার দেখতে হবে)। equaliser কখনও চালু না হলে mpv-কে কিছুই বলা হয় না। `opensles` আউটপুটে (audiotrack ব্যর্থ হলে) নম্বরটা কাজে লাগে না।

ফোনে দেখার আছে: libmpv-র গান চলার সময় চালু করলে শব্দ বদলায় কি না, আর তখন শব্দ কতটা কাটে।

## ব্যাকগ্রাউন্ড অডিও ([~], ফোনে যাচাই হয়নি)

- `MpvHolder` প্রক্রিয়ায় একটাই `MpvEngine` রাখে, ঠিক `PlayerHolder`-এর মতো। activity এটা ছাড়ে না, `PlaybackService.onDestroy` ছাড়ে (Back চাপলে `stopService` তাই libmpv-ও বন্ধ)।
- surface চলে গেলে (Home, অন্য অ্যাপ) ভিডিও আউটপুট ও ডিকোড বন্ধ (`vo=null`, `vid=no`), অডিও চলতে থাকে। surface ফিরলে `vid=auto`।
- `MpvSessionPlayer` (`SimpleBasePlayer`) engine-এর অবস্থা Media3-কে `Player` হিসেবে দেখায়। `PlaybackService` `MpvHolder.active` দেখে MediaSession-এর player ExoPlayer থেকে এটাতে বদলায়, তাই notification, lock screen আর হেডসেট বোতাম libmpv-তেও চলে। playlist শুধু বর্তমান ফাইল, next/previous seek কমান্ড দিয়ে।
- mpv নিজে audio focus বা "হেডফোন খুলে গেল" জানে না, তাই `MpvEngine` নিজে সামলায়: focus হারালে pause (সাময়িক হলে ফিরলে চালু), duck হলে ভলিউম ২০%, `ACTION_AUDIO_BECOMING_NOISY`-এ pause।
- notification থেকে activity খুললে `FailoverEngine` চলমান `MpvEngine` তুলে নেয়।
- **ফোনে যাচাই হয়েছে (WMV, Media3 যা পারে না):** Home চাপলে PiP-তে চলে; PiP বন্ধ করলে (X) ছবি যায় কিন্তু প্লেব্যাক চলতে থাকে (অবস্থান ৪২s→৪৮s এগোয়), service foreground ও media notification আছে (category transport, ২টি action), MediaSession `PLAYING`। `cmd media_session dispatch` দিয়ে pause/play কাজ করেছে (pause-এ অবস্থান থামে, play-তে এগোয়)। notification-এর মতো করে activity আবার খুললে চলমান ফাইলেই ফেরে (১:১২ থেকে, শুরু থেকে নয়) ও ছবি ফিরে আসে। Back চাপলে service, MediaSession, audio focus আর notification সব যায়, crash নেই।
- **যাচাই হয়নি:** notification-এর আসল বোতাম আঙুলে চেপে, lock screen-এর বোতাম, `next` (একটা ফাইলে তাই কিছু দেখার নেই), audio focus হারানো/duck (অন্য অ্যাপ চালিয়ে), হেডফোন খোলা, ব্যাকগ্রাউন্ডে কানে অডিও শোনা। Back-এর পরপর notification-এর রেকর্ড এক মুহূর্ত দেখা গিয়েছিল, `force-stop`-এর পর নেই; Back-এ নিজে থেকেই যায় কিনা আলাদা করে দেখা হয়নি।

## ফোনে যাচাই হয়েছে

সাবটাইটেল: embedded SRT-তে ইংরেজি লেখা দেখা গেছে, বাংলা (সঠিক যুক্তাক্ষরসহ) ও ইংরেজি মেশানো লাইনও। libass-এর ফন্ট লাগে বলে `fonts.conf` লিখে `FONTCONFIG_FILE` বসানো হয়; ওটা ছাড়া লেখা আসত না। সাবটাইটেল ট্র্যাক বাছলে মেনুতে টিক পড়ে। বিঃদ্রঃ mpv নিজে থেকে সাবটাইটেল বাছে না (default flag না থাকলে), ব্যবহারকারী মেনু থেকে বাছে।

**২০২৬-১২-২০ (Realme RMX3395, Android 14)**, `--es engine mpv` দিয়ে জোর করে libmpv-তে, নিজের বানানো ফাইলে (ffmpeg দিয়ে: ১২০ সেকেন্ডের `.mkv`, ভিডিওতে সময়ের কাউন্টার বসানো):
- **ASS শৈলী:** embedded ASS ট্র্যাকে Bold+Italic, হলুদ লেখা নীল outline-সহ ওপরে (`\an8`-র স্টাইল), আর সাদা সাধারণ লেখা নিচে ঠিক আঁকা হয়েছে। লাইনের ভেতরের override ট্যাগ (`{\an5\c&H0000FF&}` — মাঝখানে, লাল) ঠিক কাজ করেছে।
- **অডিও ট্র্যাক বদল:** দুই ট্র্যাকের ফাইলে মেনুতে দুটোই (নাম ও ভাষাসহ) দেখায়, টিক প্রথমটায়। দ্বিতীয়টা বাছলে mpv-র লগে `Track switched: --aid=2`, মেনু আবার খুললে টিক দ্বিতীয়টায়, ছবি আর অবস্থান লাফ না দিয়ে চলতে থাকে। **কানে ফারাক শোনা হয়নি** (দুই ট্র্যাকে ৪৪০/৮৮০ Hz সুর ছিল, কিন্তু শোনা যায়নি)।
- **A-B repeat:** তিন চাপ: A, B (লুপ শুরু), বন্ধ। লুপ চালু থাকতে ১২+ সেকেন্ডে ছয়টা নমুনায় ভিডিও-কাউন্টার ~১৯.৯–২৪.৩ সেকেন্ডের মধ্যেই ঘুরেছে। বন্ধ করলে অবস্থান আবার এগিয়েছে। **মাপা হয়নি:** B-তে ওভারশুট মিলিসেকেন্ডে।
- **Sleep timer ("End of this file"):** মেনুতে শুধু Off / ১৫ / ৩০ / ৬০ মিনিট / ফাইলের শেষ আছে, ১ মিনিটের অপশন নেই। "ফাইলের শেষ" বাছলে ফাইল শেষে (১:৫৯.৯) pause করে থেমে যায় (MediaSession `PAUSED`), পরের ফাইলে যায় না। একই ফাইল টাইমার ছাড়া শেষ হলে পরের ফাইলে চলে যেত, তাই pause টাইমারের কারণেই।
- **Speed:** ২.০× বাছলে mpv-তে `speed=2.0`, ভিডিও-কাউন্টার ~৪.৫ সেকেন্ডে ~৯.৪ সেকেন্ড এগিয়েছে।
- **Resize:** চাপে Crop, তারপর Stretch; HUD-এ নাম ভাসে আর ছবি সত্যিই পর্দা ভরে (Fit-এ দুই পাশে কালো পট্টি)।
- **সাবটাইটেল delay:** "+" চাপে প্রতি চাপে ০.১ সেকেন্ড: মেনুতে "Delay +0.4 s", mpv-তে `sub-delay=0.4`। delay দিলে লাইন সত্যিই পিছিয়ে আসে (কাউন্টার ২৫.৪ সেকেন্ডে তখনও ২০ সেকেন্ডের লাইন, delay ছাড়া সেখানে ২৫ সেকেন্ডের লাইন থাকত)।
- **Settings-এর সাবটাইটেল স্টাইল:** আকার ২০০%, হলুদ লেখা, কালো পটভূমি বসিয়ে libmpv-তে SRT লেখা সেভাবেই আঁকা হয়েছে (বড়, হলুদ, কালো বাক্সে)। পরীক্ষা শেষে "Reset to default"।
- ফাইল শেষে (টাইমার ছাড়া) পরের ফাইলে চলে যাওয়া দেখা গেছে।

## এখনও যাচাই হয়নি

- **ভলিউম boost (১০০% ছাড়িয়ে):** gesture সিস্টেম ভলিউম বদলায়, আর পরীক্ষার নিয়মে ফোনের ভলিউম বদলানো বারণ। তাই চালানো হয়নি।
- **Audio focus (অন্য অ্যাপের শব্দে pause/duck):** শব্দ বানানোর মতো ফোনে শুধু মালিকের অ্যাপই আছে (প্লেয়ার/মিউজিক), যেগুলো খুললে তাঁর লাইব্রেরি পর্দায় আসতে পারে। adb থেকে নিজে focus চাওয়ার নিরাপদ উপায় পাইনি।
- কানে শোনা: অডিও ট্র্যাকের সুর, boost, speed-এ শব্দ।
- Sleep timer-এর সময়ভিত্তিক অপশন (১৫/৩০/৬০ মিনিট), ব্যাকগ্রাউন্ডে ও স্ক্রিন বন্ধে।
- Speed-এর ২.০× ছাড়া অন্য ধাপ; সাবটাইটেল delay-র "−" আর লেখায় চেপে ০ করা; ASS ট্র্যাকে Settings-এর স্টাইলের প্রভাব; ASS-এর animation/`\pos`/ফন্ট ফিরে যাওয়া।

## আগের ধাপ: libmpv যোগ করা

অ্যাপে এখন একটা LGPL libmpv আছে।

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
| শুধু arm64 | ABI splits করা হবে না (মালিকের সিদ্ধান্ত); অন্য ABI-তে libmpv ছাড়া Media3 |
| `compileSdk` ৩৭ → ৩৬ | নইলে AAR অ্যাপকে compileSdk ৩৭ চাইতে বাধ্য করে |

workflow শেষে `.so` ফাইলে `--enable-gpl` বা `--enable-nonfree` পেলে build ফেল করায়।
upstream-এর বানানো AAR (`dev.jdtech.mpv:libmpv`) ব্যবহার করা যায় না: তার FFmpeg `--enable-gpl` দিয়ে বানানো, ফলে পুরো অ্যাপ GPL হয়ে যেত।

## minSdk ২৬

libmpv-র native অংশ API ২৬-এ বানানো, তাই অ্যাপের `minSdk` ২৪ থেকে ২৬ হয়েছে (API ২৪–২৫ ফোন আর সমর্থিত নয়)।

## যা এখনও বাকি

- **ABI** (মালিকের সিদ্ধান্ত, ২০২৬-১২-২১): AAR-এ শুধু arm64; অ্যাপের APK-তে x86/armv7-ও থাকে, কিন্তু সেগুলোতে libmpv নেই, তাই ওই ফোনে শুধু Media3 চলে। `abiFilters`/ABI splits **করা হবে না**, যাতে পুরোনো ফোনেও অ্যাপ চলে।
- **ABI guard** [~]: `MpvHolder.isAvailable()` (`FailoverEngine` ফেল-ওভারের আগে দেখে) শুধু তখনই সত্য যখন `Build.SUPPORTED_ABIS`-এর **প্রথম** ABI `arm64-v8a` (`libmpvSupported`, ইউনিট টেস্টসহ; প্রথমটাই ধরা হয় কারণ অ্যাপ সেই ABI-তেই চলে, তাই arm64-অনুবাদ-করা x86_64 এমুলেটর বাদ পড়ে) আর libmpv এই process-এ আগে চালু হতে ব্যর্থ হয়নি। `MpvHolder.get` এখন `Throwable` ধরে (`UnsatisfiedLinkError` একটা `Error`, `Exception` নয়), ব্যর্থ হলে process-এ মনে রাখে ও আর চেষ্টা করে না, আর ব্যবহারকারী Media3-র আসল "চালানো যাচ্ছে না" পর্দাই দেখেন। **যাচাই হয়েছে:** `libmpvSupported`-এর ইউনিট টেস্ট (arm64, armv7, x86, x86_64, অনুবাদসহ x86, খালি তালিকা); arm64 ফোনে (Realme, Android ১৪) ফোনে দেখা হয়েছে: Media3 যে WMV চালাতে পারে না সেটা libmpv-তে ফেল-ওভার হয়ে চলে (`libmpv.so` লোড, position এগোয়) আর `--es engine mpv` দিয়ে জোর করা পথও চলে, কোনো crash বা "could not start" নেই। **যাচাই হয়নি:** armv7/x86 ডিভাইস বা এমুলেটরে (এই ফোনে চালানো যায় না) — guard শুধু কোড পড়ে আর ইউনিট টেস্টে দেখা হয়েছে।
- **লাইসেন্স স্ক্রিন** [~]: Settings → "About and open-source licences" (`AboutActivity`): অ্যাপের সংস্করণ, `NOTICE`-এর প্রতিটা উপাদান (নাম, লাইসেন্স id, URL; ট্যাপে ব্রাউজারে খোলে) এক জায়গার তালিকা `ui/LicenceList.kt`-এ, আর LGPL বিজ্ঞপ্তি। সোর্স দেওয়া হয় **অনুরোধে** (মালিকের সিদ্ধান্ত, repo দুটো private থাকবে)। যোগাযোগ `licences_contact` স্ট্রিং-এ (`values` ও `values-bn`): `ahabdullah508@gmail.com`। পূর্ণ লাইসেন্স টেক্সট অ্যাপে নেই (ডাউনলোড করা হয়নি, মনে থেকে লেখাও হয়নি)। `NOTICE` হালনাগাদ হয়েছে।
- এটা আইনি পরামর্শ নয়।

## যাচাই (২০২৬-১২-১৯)

ফোনে (Realme, arm64) debug `MpvSpikeActivity` দিয়ে (প্রথমবার spike AAR-এ, শেষবার এই চূড়ান্ত AAR ও minSdk ২৬ build-এ `09_h264_dts.mkv` আবার): `09_h264_dts.mkv` (DTS অডিও, Media3 FFmpeg decoder-এও যা শোনা যায়নি) আর `14_embedded_ass.mkv` চলেছে, `hwdec=mediacodec`, পজিশন এগিয়েছে। অডিও কানে শোনা হয়নি, ASS সাবটাইটেল দেখা হয়নি।
