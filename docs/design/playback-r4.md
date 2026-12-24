# R4: গভীর প্লেব্যাক (নকশা-নোট)

অবস্থা: **অনুমোদিত** (২০২৬-১২-২৪)। G1–G7 ও G9 প্রস্তাবমতো; G8-এ মালিকের সিদ্ধান্ত: নিজস্ব equaliser বানানো হবে (R4.10)। ভিত্তি: [blueprint.md](blueprint.md) §৪, §৯, §১১। মকআপ: [06-player.png](screens/06-player.png), [08-settings.png](screens/08-settings.png), [09-large.png](screens/09-large.png)।

এটা কোড ও ডকুমেন্টেশন পড়ে লেখা (২০২৬-১২-২৪, `main` @ `e359fa0`)। কিছু চালিয়ে দেখা হয়নি; যেখানে আগে পরীক্ষা লাগবে, সেখানে তা বলা আছে।

## এক নজরে

| জিনিস | Media3 (বেশির ভাগ ফাইল) | libmpv (বাকি ফাইল) | সুপারিশ |
|---|---|---|---|
| অডিও delay | সম্ভব, আগে ছোট পরীক্ষা লাগবে | সরাসরি আছে | **করা** |
| ভিডিওর নামের সাবটাইটেল নিজে লোড | হয় | হয় | **করা** |
| Gesture সেটিংস | engine-এর ব্যাপার নয় | একই | **করা** |
| Tablet ও foldable | engine-এর ব্যাপার নয় | একই | **করা**, আধ-ভাঁজের বিশেষ বিন্যাস বাদে |
| Screenshot | হয় | হয়, একই পথে | **করা** (Android 10+) |
| Skip silence | আছে | নেই | **করা**, শুধু Media3-তে |
| Baseline Profile | অ্যাপের গতি, engine নয় | একই | **করা, সবার শেষে** |
| Frame step | সরাসরি নেই | আছে | **পিছিয়ে দেওয়া** |
| নিজস্ব equaliser | হয় | হয়, আগে পরীক্ষা লাগবে | **করা** (G8, মালিকের সিদ্ধান্ত) |

**থাকছে না:** crossfade, floating window, নেটওয়ার্ক, vault, widget (R5)। নতুন কোনো অনুমতি লাগবে না; INTERNET আসবে না।

**R1 থেকে বাকি:** blueprint-এ R1-এ ছিল, কিন্তু কোডে নেই: gesture চালু/বন্ধ ও seek ধাপ, speed মনে রাখা, পছন্দের অডিও/সাবটাইটেল ভাষা। প্রথমটা gesture কাজের ভেতরেই পড়ে; বাকি দুটো R4.8 হিসেবে রাখা হলো (G7)।

## প্রতিটা জিনিস

### অডিও delay
- **কাজ:** Audio প্যানেলে সাবটাইটেল delay-র মতো "− 0.0 s +"। শব্দ আগে বা পরে সরে, ০.০৫ সেকেন্ডের ধাপে। এখন একটা ট্র্যাক থাকলে Audio বোতাম লুকানো থাকে; তখনও দেখাতে হবে।
- **libmpv:** `audio-delay` property ([manual](https://mpv.io/manual/stable/#options-audio-delay))।
- **Media3:** এমন সেটিং নেই। ছবি অডিওর ঘড়ি ধরে চলে, আর সেই ঘড়ি আসে `AudioSink.getCurrentPositionUs` থেকে। `ForwardingAudioSink` দিয়ে ওই সংখ্যায় delay যোগ করলে ছবি সরে, শব্দ একই থাকে। [`SubtitleDelay.kt`](../../app/src/main/java/com/abdullah/omniplay/player/SubtitleDelay.kt)-এর মন্তব্যে লেখা এতে sync ভাঙে; কোড পড়ে মনে হচ্ছে এটাই sync সরানোর উপায়। ExoPlayer-এর একজন রক্ষক একই জায়গার কথা বলেছিলেন, তবে নিজেরা ফিচারটা নেননি ([#5766](https://github.com/google/ExoPlayer/pull/5766))। তাই **প্রথমে পরীক্ষা**; কাজ না করলে শুধু libmpv-র ফাইলে নিয়ন্ত্রণটা দেখানো হবে।
- **ফাইল:** `PlaybackEngine`, দুই engine, `FailoverEngine`, `SubtitleDelay.kt`-এর factory, `PlayerPanel`।
- **ঝুঁকি:** delay বদলালে বা seek-এর পর ছবি এক মুহূর্ত আটকাতে পারে; resume অবস্থান delay-র সমান সরে। প্রতিকার: সীমা ±৫ সেকেন্ড, নতুন ফাইল ও গানে ০, delay ০ হলে পথটা আগের মতোই।
- **সাথে ঠিক হবে:** libmpv-তে পরের ফাইলে গেলে পর্দায় সাবটাইটেল delay ০ দেখায়, কিন্তু `MpvEngine.load` mpv-কে সেটা জানায় না (কোড পড়ে পাওয়া, চালিয়ে দেখা হয়নি)।

### একই নামের সাবটাইটেল নিজে লোড
- **ভালো খবর:** blueprint ধরেছিল ফোল্ডারের আলাদা অনুমতি লাগবে। সম্ভবত লাগবে না: Android 11 থেকে ফোন `.srt`-কে সাবটাইটেল হিসেবে চেনে ([MEDIA_TYPE_SUBTITLE](https://developer.android.com/reference/android/provider/MediaStore.Files.FileColumns#MEDIA_TYPE_SUBTITLE)), আর Android-এর নিজের কোডে ভিডিওর অনুমতি থাকলেই তা পড়া যায় ([AccessChecker](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/refs/heads/main/src/com/android/providers/media/AccessChecker.java))। ফোনে **প্রথমেই পরীক্ষা**।
- **সীমা:** Android 8–10-এ আর "শুধু বাছাই করা ভিডিও" অনুমতিতে এটা ধরা হচ্ছে না। `.ass`/`.ssa` ওই তালিকায় নেই; `.vtt` পরীক্ষায় দেখা হবে। এসবে আগের মতো হাতে বাছা।
- **পরীক্ষা ব্যর্থ হলে:** বিকল্প হলো ফোল্ডার বেছে অনুমতি দেওয়া, কিন্তু Android 11+ এ Download ফোল্ডার বাছা যায় না ([docs](https://developer.android.com/training/data-storage/shared/documents-files#document-tree-access-restrictions))। তখন আবার আপনাকে জিজ্ঞেস করা হবে।
- **নিয়ম:** একই ফোল্ডারে `নাম.srt`, তারপর `নাম.bn.srt` ধরনের নাম (ফোনের ভাষা আগে)। আপনার হাতে বাছা ফাইল সবসময় জেতে।
- **ফাইল:** নতুন `SidecarSubtitles.kt`, `SubtitleStore`, `MediaRepository`। একবারে পুরো তালিকা পড়া, ভিডিওপ্রতি নয়।
- **ঝুঁকি:** ভুল ফাইল ধরা বা খোলার গতি কমা। প্রতিকার: নাম মেলানোর unit test; পড়া main thread-এর বাইরে; ফাইল না পড়া গেলে ভিডিও সাবটাইটেল ছাড়াই চলে।

### Gesture সেটিংস
- **কাজ:** Settings-এ নতুন Gestures পাতা: brightness, volume, টেনে seek, double tap, long press, pinch zoom আলাদা চালু/বন্ধ; double tap ধাপ ৫/১০/১৫/৩০ সেকেন্ড; বাম-ডান অদলবদল; সংবেদনশীলতা কম/স্বাভাবিক/বেশি।
- **ফাইল:** নতুন `GestureStore.kt`, `GestureLayer`, `PlayerZoom`, `SettingsActivity`।
- **ঝুঁকি:** gesture-এর সংঘাত। তিনটা আলাদা detector থাকবে, শুধু তাদের ফল চালু/বন্ধ হবে। ডিফল্টে সব এখনকার মতো, তাই সেটিং না ছুঁলে কিছু বদলাবে না।

### Tablet ও foldable
- **কাজ:** ৬০০dp বা বেশি চওড়ায় নিচের বার বাম পাশে (navigation rail); অ্যালবামের ঘর পর্দা অনুযায়ী বাড়ে (এখন সবসময় ২টা); তালিকা ও সেটিংস অতিরিক্ত চওড়া হয় না। ফোনের বিন্যাস বদলাবে না। Landscape ফোনও ৬০০dp-র বেশি হয়, তাই শর্তে ছোট দিকটাও ধরা হবে।
- **ঘোরানোর বোতাম:** Android 16+ এর বড় পর্দায় (sw600dp) সিস্টেম orientation অনুরোধ মানে না ([docs](https://developer.android.com/about/versions/16/behavior-changes-16#adaptive-layouts)), তাই শুধু সেখানে বোতামটা লুকানো।
- **ফাইল:** `MainActivity`, `AlbumsGrid`, লাইব্রেরির বিন্যাস, `PlayerActivity` (সেটিংসের চওড়া সীমা R4.4-এ)। নতুন library লাগবে না।
- **ঝুঁকি:** আসল tablet নেই, তাই শুধু এমুলেটরে দেখা যাবে, README-তে সেভাবেই লেখা হবে। মাপ বদলালে (ভাঁজ খোলা) খোলা ফোল্ডার ও চলা ভিডিও থাকে কিনা তালিকায় থাকবে।
- **পরে:** আধ-ভাঁজ অবস্থায় উপরে ভিডিও, নিচে বোতাম। বাড়তি library লাগে, যন্ত্র নেই।

### Screenshot ও frame step
- **Screenshot:** দুই engine-ই `SurfaceView`-তে আঁকে, তাই একই পথ: Android-এর [`PixelCopy`](https://developer.android.com/reference/android/view/PixelCopy)। libmpv-র নিজের screenshot-এর ওপর ভরসা করা যাবে না: আমাদের build-এ ছবি লেখার encoder বন্ধ। ছবি যাবে Pictures/OmniPlay-তে, সাবটাইটেলসহ, বোতাম ছাড়া।
- **সীমা:** Android 10+ এ নিজের বানানো ছবি রাখতে অনুমতি লাগে না ([docs](https://developer.android.com/training/data-storage/shared/media#access-own-media-files))। Android 8–9-এ লাগে, আর সেই অনুমতি না নেওয়া আপনার আগের সিদ্ধান্ত (L4), তাই সেখানে বোতাম থাকবে না। হার্ডওয়্যার-সুরক্ষিত ভিডিওর ছবি হয় না।
- **ফাইল:** নতুন `FrameGrabber.kt`, `PlayerControls`, `PlayerScreen`। **ঝুঁকি:** libmpv-তে পাশের কালো অংশ ছবিতে আসা (কেটে বাদ দেওয়া হবে), HDR ভিডিওর রং।
- **Frame step:** libmpv-তে `frame-step` আছে, পেছনে যাওয়া ধীর ([manual](https://mpv.io/manual/stable/#command-interface-frame-step))। Media3-তে এমন কিছু নেই; "এক ফ্রেম পরে seek" করে নকল করতে হয়, যা ধীর এবং অনেক ফাইলে একই ফ্রেম দুবার বা একটা বাদ দেখাবে। ব্যবহার কম, তাই এখন নয়।

### Skip silence
- **কাজ:** Speed প্যানেলে একটা সুইচ, লেকচারের জন্য। Media3-র [`setSkipSilenceEnabled`](https://developer.android.com/reference/androidx/media3/exoplayer/ExoPlayer#setSkipSilenceEnabled(boolean))। libmpv-তে সমতুল্য নেই, তাই সেখানে সুইচ দেখাবে না।
- **ফাইল:** অডিও delay-র একই engine ফাইল ও `PlayerPanel`, তাই তার **পরে**।
- **ঝুঁকি:** গানে চালু থেকে যাওয়া, বা সিনেমায় ছবি লাফানো। প্রতিকার: ডিফল্টে বন্ধ, গান শুরু হলে ও নতুন করে প্লেয়ার খুললে বন্ধ; delay, A-B ও speed-এর সাথে একত্রে যাচাই।

### নিজস্ব equaliser
- R3.8 মালিকের ফোনে (RMX3395) Dolby Atmos পর্দা খোলে, কিন্তু libmpv-র গানে চলে না। মালিক নিজস্ব equaliser চেয়েছেন।
- **কাজ:** Now playing-এর Equaliser বোতামে নিজস্ব পর্দা: চালু/বন্ধ, ফোন যে কটা band দেয় তার স্লাইডার, কয়েকটা preset, আর ফোনের নিজের equaliser খোলার একটা পথ (এখনকার সুবিধা হারাবে না)। শুরুতে বন্ধ, বাছাই মনে থাকে।
- পথ একটাই: Android-এর [`Equalizer`](https://developer.android.com/reference/android/media/audiofx/Equalizer), এখনকার `LoudnessBooster`-এর মতো। blueprint-এর "mpv filter" পথ বন্ধ: আমাদের libmpv build-এ equaliser filter নেই। তবে mpv-কে শব্দের নম্বর (`audiotrack-session-id`) বলে দেওয়া যায়, তাই একই `Equalizer` সেখানেও বসার কথা।
- **ঝুঁকি:** ফোনের Dolby-জাতীয় effect-এর সাথে টক্কর; band-এর সংখ্যা ফোনভেদে আলাদা।

### Baseline Profile
- **কী:** অ্যাপের কোন কোড আগে তৈরি রাখতে হবে তার তালিকা, যাতে প্রথম দিকে দ্রুত খোলে ও মসৃণ চলে।
- **কতটা লাভ:** Google প্রায় ৩০% দ্রুত কোডের কথা বলে, কিন্তু আমাদের APK হাতে দেওয়া হয়। Play-এর বাইরে লাভটা সাধারণত রাতে ফোন নিজে অ্যাপ optimize করার পর আসে ([docs](https://developer.android.com/topic/performance/baselineprofiles/overview))। Compose নিজের profile আগে থেকেই আনে।
- **কাজ:** শুধু মাপা ও তালিকা বানানোর একটা আলাদা Gradle module; APK-তে সেটা যায় না। তালিকাটা এমুলেটরে (API 33+) হাতে বানিয়ে repo-তে রাখা, CI-তে কিছু যোগ হবে না।
- **ঝুঁকি:** এক-module প্রকল্পে দ্বিতীয় module; plugin আমাদের AGP 9.5-এ চলে কিনা দেখতে হবে। আগে-পরে মাপা হবে; ফারাক না পেলে PR merge হবে না।

## পরীক্ষা

- **unit test:** সাবটাইটেলের নাম মেলানো, gesture সেটিং থেকে ফল, delay-র সীমা, rail কখন আসবে, screenshot-এর কাটার হিসাব।
- **ফোনে, দুই engine-এ:** প্রতিটা কাজের পর resume, Back, PiP, পেছনে চলা, গান থেকে ভিডিও ও উল্টো।
- **আপনাকে লাগবে:** ঠোঁট ও শব্দ মেলে কিনা চোখে-কানে দেখা (Bluetooth হেডফোনেও), skip silence শোনা।

## কাজের ভাগ (একটা কাজ, একটা ব্রাঞ্চ ও PR)

| নং | কাজ | প্রধান ফাইল | কখন |
|---|---|---|---|
| R4.1 | প্রস্তুতি: `PlayerScreen` থেকে প্যানেল ও gesture-এর অংশ আলাদা ফাইলে, দেখতে কোনো বদল নেই | `PlayerScreen`, `PlayerPanel`, `GestureLayer`, `PlayerControls` | আগে, একা |
| R4.2 | অডিও delay | engine ফাইলগুলো, `PlayerPanel` | **একসাথে** |
| R4.3 | সাবটাইটেল নিজে লোড | `SubtitleStore`, `MediaRepository`, নতুন ফাইল | **একসাথে** |
| R4.4 | Gesture সেটিংস | `GestureLayer` ও R4.1-এর gesture ফাইল, `PlayerZoom`, `SettingsActivity` | **একসাথে** |
| R4.5 | Tablet ও foldable | `MainActivity`, `PlayerActivity`, `ui/`-এর তালিকা ও ঘর | **একসাথে** |
| R4.6 | Screenshot | `PlayerControls`, `PlayerScreen`, নতুন ফাইল | **একসাথে** |
| R4.7 | Skip silence | R4.2-এর একই ফাইল | R4.2-এর পরে |
| R4.8 | পছন্দের ভাষা, speed মনে রাখা (G7) | engine ফাইল, `SettingsActivity` | R4.4 ও R4.7-এর পরে |
| R4.10 | নিজস্ব equaliser (G8) | নতুন ফাইল, `PlayerHolder`, `MpvEngine`, `EqualiserButton` | R4.7-এর পরে, R4.9-এর আগে |
| R4.9 | Baseline Profile | Gradle ফাইল, নতুন module | সবার শেষে, কারণ পর্দা বদলালে তালিকা পুরোনো হয় |

**R4.1-এর পর R4.2–R4.6 পাঁচটা session-এ একসাথে চলতে পারে।** R4.3 আর R4.5 `PlayerScreen` ছোঁয় না, তাই R4.1-এর আগেই শুরু হতে পারে (R4.5-এর ঘোরানোর বোতামের অংশটুকু বাদে)। সংঘাত এড়ানোর তিনটা নিয়ম:
1. নতুন লেখা (string) প্রতিটা কাজের নিজের ফাইলে, যেমন `strings_gestures.xml` (এখনকার `strings_queue.xml`-এর মতো), ইংরেজি ও বাংলা দুটোই।
2. সেটিংসের পর্দার চওড়া সীমা R4.5 নয়, R4.4 করবে; ঘোরানোর বোতাম লুকানোর ব্যবস্থা R4.1-এ থাকবে, R4.5 শুধু `PlayerActivity` থেকে চালু করবে।
3. `plan.md`-তে R4-এর প্রতিটা কাজ আগেই আলাদা শিরোনামে লেখা থাকবে, প্রতিটা PR শুধু নিজেরটা বদলাবে।

R4.1 শুরু হবে R3-এর PR-গুলো merge হওয়ার পর।

## সিদ্ধান্ত (২০২৬-১২-২৪)

| নং | প্রশ্ন | সিদ্ধান্ত |
|---|---|---|
| G1 | শব্দ আগে-পরে সরালে সেটা পরের ভিডিওতেও থাকবে? | না, প্রতিটা ভিডিও ০ থেকে শুরু; সাবটাইটেলের delay এখন এভাবেই চলে |
| G2 | ভিডিওর পাশে একই নামের সাবটাইটেল থাকলে নিজে থেকে দেখাবে? | হ্যাঁ; না চাইলে প্লেয়ারের মেনু থেকে বন্ধ করা যাবে |
| G3 | আঙুলের gesture ডিফল্টে কেমন থাকবে? | এখনকার মতোই; বদল শুধু যে সেটিংসে গিয়ে বদলাবে তার |
| G4 | Tablet-এর বিন্যাস শুধু কম্পিউটারের নকল tablet-এ দেখে ছাড়া যাবে? | হ্যাঁ, "আসল tablet-এ দেখা হয়নি" লিখে রেখে |
| G5 | ভিডিওর ছবি তোলার বোতাম নেব, এক-এক ফ্রেম এগোনো পরে? | হ্যাঁ; ছবি তোলা সহজ, ফ্রেম এগোনো বেশির ভাগ ফাইলে ভালো চলবে না |
| G6 | নীরব অংশ বাদ দেওয়ার সুইচ নেব, যদিও কিছু ফাইলে (libmpv) থাকবে না? | হ্যাঁ, ডিফল্টে বন্ধ |
| G7 | R1-এর বাকি দুটো (পছন্দের ভাষা, speed মনে রাখা) R4-এ করব? | হ্যাঁ; dual-audio মুভি ও লেকচারে রোজ কাজে লাগবে |
| G8 | নিজেদের equaliser এখন বানাব? | হ্যাঁ (প্রস্তাব ছিল না) |
| G9 | অ্যাপ দ্রুত খোলার কাজটা (Baseline Profile) করব? | হ্যাঁ, সবার শেষে; মেপে লাভ না পেলে বাদ |
