# OmniPlay — উন্নয়ন পরিকল্পনা ও কাজের তালিকা

তারিখ: ২০২৬-১২-০১ · ভিত্তি: [analysis.md](analysis.md)

কোন কাজ কেন আগে, তা [analysis.md](analysis.md)-তে আছে। মূল নীতি: **নতুন ফিচারের আগে "যা আছে তা নিখুঁতভাবে কাজ করুক"।**
তাই প্রথমে বাগ, তারপর ফাইল চালাতে পারা, তারপর ট্র্যাক/সাবটাইটেল, তারপর বাকি ফিচার।

---

## এই তালিকা কীভাবে ব্যবহার করবেন

**চিহ্ন:**
- `[ ]` বাকি
- `[~]` কোড হয়েছে, build সফল, **ফোনে যাচাই বাকি**
- `[x]` ফোনে যাচাই হয়েছে

**প্রতিটা কাজের নিয়ম:**
1. এক সময়ে একটা কাজ। নিচের ক্রম মেনে চলুন, যদি না কোনো কাজ আগের কাজের ওপর নির্ভর না করে।
2. কাজ শুরুর আগে README-র "Invariants that will bite you" অংশে সেই এলাকার নিয়ম পড়ে নিন।
3. **কখনো সরাসরি `main`-এ commit বা push নয়।** প্রতিটা কাজ আপডেট করা `main` থেকে নতুন ব্রাঞ্চে, যেমন `fix/b1-share-intent`।
   commit message ইংরেজিতে, CLAUDE.md-র নিয়ম মেনে।
4. push-এর আগে `:app:assembleDebug` আর `:app:lint` সফল হতে হবে।
5. ব্রাঞ্চ push করে `main`-এর জন্য PR খুলুন। merge-এর সিদ্ধান্ত মালিকের: মালিক স্পষ্টভাবে বললে, আর CI পাস করলে, তবেই merge। auto-merge নয়।
   কাজ শেষে এখানে চিহ্ন বদলান: `[~]`, পাশে PR-এর লিংক।
6. ফোনে যাচাই হলে `[x]` করুন। সাথে README-র Status অংশে ফিচারটা "verified" তালিকায় সরান।
   README-তে কখনো এমন কিছু "verified" লিখবেন না যা ফোনে চালানো হয়নি।
7. পরিকল্পনা বদলালে এই ফাইলেই বদলান, কারণসহ।

---

## সারণি

| ধাপ | বিষয় | কাজ |
|---|---|---|
| M1 | বাগ ফিক্স আর Phase 1 যাচাই | B1–B6, V1 |
| U | টুলচেইন আর লাইব্রেরি আপডেট | U1–U3 |
| M2 | ফাইল চালাতে পারা | P1–P3 |
| M3 | অডিও ট্র্যাক আর সাবটাইটেল | T1–T6 |
| M4 | প্লেয়ারের নিয়ন্ত্রণ | C1–C5 |
| M5 | লাইব্রেরি | L1–L5 |
| M6 | মান আর প্রকাশ | Q1–Q4 |
| পরে | README Roadmap-এর Phase 3, 4, 5 | — |

---

## M1 — বাগ ফিক্স আর Phase 1 যাচাই

### B1 — শেয়ার করে খোলা
- [~] অবস্থা: এমুলেটরে ও ফোনে (Realme RMX3395, Android 14) শেয়ার intent দিয়ে ভিডিও চলে। Gallery/Files অ্যাপ থেকে আসল Share এখনও বাকি — [PR #5](https://github.com/abulhasanatabdullah/omniplay/pull/5)
- **সমস্যা:** `ACTION_SEND`-এ ফাইল আসে `EXTRA_STREAM`-এ, কিন্তু `PlayerActivity.applyIntent` শুধু `intent.data` পড়ে, তাই activity বন্ধ হয়ে যায়।
- **করতে হবে:** `applyIntent`-এর শুরুতে URI বের করার একটা ছোট ফাংশন:
  - `ACTION_SEND` হলে `IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)`।
  - না পেলে `clipData`-র প্রথম item।
  - বাকি সব ক্ষেত্রে `intent.data`।
- **ফাইল:** `player/PlayerActivity.kt`
- **যাচাই:** Gallery আর Files অ্যাপ থেকে Share → OmniPlay করলে ভিডিও চলবে।

### B2 — ভলিউম gesture
- [x] অবস্থা: ফোনে যাচাই হয়েছে (২০২৬-১২-১২)। ১০০০px টানলে ১৬ ধাপের মধ্যে ৬ ধাপ নামে; ছোট ১০০px-এর ৬টা swipe-এ +৩ আর −৩, অর্থাৎ ধীরে আর দ্রুত একই হারে বাড়ে-কমে — [PR #7](https://github.com/abulhasanatabdullah/omniplay/pull/7)
- **সমস্যা:** প্রতিটা drag ইভেন্টে সিস্টেমের integer ভলিউম পড়ে ছোট delta যোগ করে `toInt()` করা হয়। ফলে ধীরে উপরে টানলে বাড়ে না, নিচে টানলে খুব দ্রুত কমে।
- **করতে হবে:** gesture শুরুতে সিস্টেম ভলিউম একবার পড়ে `PlayerScreen`-এ একটা float state-এ রাখা। প্রতিটা delta সেই float-এ যোগ করা।
  সিস্টেমে লেখার সময় `roundToInt()`, আর শুধু ধাপ বদলালে লেখা। HUD দেখাবে float মান।
- **ফাইল:** `player/PlayerScreen.kt`, `player/PlayerActivity.kt` (`volumeFraction` / `setVolumeFraction`)
- **যাচাই:** ধীরে আর দ্রুত — দুইভাবেই উপরে-নিচে টানলে ভলিউম সমানভাবে বাড়ে-কমে।

### B3 — উজ্জ্বলতার শুরুর মান
- [~] অবস্থা: এমুলেটরে দুই স্তরে লাফ নেই। ফোনে শুধু সিস্টেম উজ্জ্বলতা ১৫৮-এ দেখা হয়েছে (সেটিং বদলানোর অনুমতি shell-এর নেই): পরপর swipe-এ সমান ধাপে বাড়ে, প্রথম swipe-এ আলাদা লাফ নেই। কম আর বেশি দুই স্তর ফোনে হাতে দেখা বাকি — [PR #8](https://github.com/abulhasanatabdullah/omniplay/pull/8)
- **সমস্যা:** `brightness` শুরুতে সবসময় `0.5f`।
- **করতে হবে:** শুরুতে `window.attributes.screenBrightness` পড়া।
  সেটা `-1` (সিস্টেম ডিফল্ট) হলে `Settings.System.SCREEN_BRIGHTNESS / 255f` থেকে আনুমানিক মান নেওয়া।
- **ফাইল:** `player/PlayerScreen.kt`
- **যাচাই:** কম আর বেশি — দুই উজ্জ্বলতাতেই প্রথম swipe-এ কোনো লাফ নেই।

### B4 — ২× ছাড়ার পর আগের গতি
- [x] অবস্থা: ফোনে যাচাই হয়েছে (২০২৬-১২-১২)। ১.৫× সেট করে লম্বা চাপে ২.০×, ছাড়লে আবার ১.৫× — [PR #9](https://github.com/abulhasanatabdullah/omniplay/pull/9)
- **করতে হবে:** `onBoostStart`-এ তখনকার `state.speed` মনে রাখা, `onBoostEnd`-এ সেটাতেই ফেরা।
- **ফাইল:** `player/PlayerScreen.kt`
- **যাচাই:** ১.৫× সেট করে লম্বা চাপ দিন, ছাড়লে আবার ১.৫×।

### B5 — Resize মোড
- [x] অবস্থা: ফোনে যাচাই হয়েছে (২০২৬-১২-১২)। তিন মোড আলাদা দেখায়, HUD-এ নাম ভাসে (Crop, Stretch দেখা গেছে) — [PR #10](https://github.com/abulhasanatabdullah/omniplay/pull/10)
- **করতে হবে:**
  - মোডগুলো ঠিক করা: Fit (`FIT`), Crop (`ZOOM`), Stretch (`FILL`)।
  - এখনকার ভুল `STRETCH → FIXED_WIDTH` বাদ দেওয়া।
  - মোড বদলালে HUD-এ মোডের নাম দেখানো।
- **ফাইল:** `player/PlaybackEngine.kt` (`ResizeMode`), `player/Media3Engine.kt`, `player/PlayerScreen.kt`
- **যাচাই:** তিনটা মোড চোখে আলাদা দেখায়, নাম ভেসে ওঠে।

### B6 — বাইরে থেকে খোলা ফাইলের resume আর queue
- [~] অবস্থা: এমুলেটরে সব কেস চলেছে। ফোনে content:// ও file:// দুই URI-তে resume আর ফোল্ডার-queue (৩৮টি) কাজ করেছে। ফোনে বাকি: লাইব্রেরির বাইরের ফাইল, Next/Previous, একই নাম+সাইজের অস্পষ্টতা — [PR #11](https://github.com/abulhasanatabdullah/omniplay/pull/11)
- **সমস্যা:** ফাইল ম্যানেজার থেকে খুললে মিডিয়া ID `-1`, তাই resume নেই, queue-তে শুধু একটা ফাইল।
- **করতে হবে:** URI থেকে লাইব্রেরির `VideoItem` খুঁজে বের করা:
  - `content://media/...` হলে ID সরাসরি URI থেকে।
  - অন্য ক্ষেত্রে `OpenableColumns.DISPLAY_NAME` + `SIZE` query করে লাইব্রেরির সাথে মেলানো।
  - মিললে মিডিয়া ID দিয়ে resume চলবে, আর ওই ফোল্ডারের ভিডিওগুলো নিয়ে queue তৈরি হবে।
  - না মিললে এখনকার মতো এক-ফাইলের queue।
- **ঝুঁকি:** অ্যাপ cold start হলে লাইব্রেরি তখনো লোড না-ও হতে পারে। Room cache থেকে পড়া state যথেষ্ট কি না দেখতে হবে।
- **ফাইল:** `player/PlayerActivity.kt`
- **যাচাই:** Files অ্যাপ থেকে আধা-দেখা ভিডিও খুললে আগের জায়গা থেকে চলে, Next চাপলে একই ফোল্ডারের পরের ভিডিও আসে।

### V1 — Phase 1 ফোনে যাচাই (হাতে করার কাজ)
- [~] অবস্থা: এমুলেটরে যাচাই হয়েছে — Room cache-এ ২৬টি ভিডিও/৩ ফোল্ডার জমা, search (ফিল্টার ও "No matching videos"), চার sort, grid/list, info sheet ঠিক। **বাকি:** cold start-এ তাৎক্ষণিক রেন্ডার মাপা, SD কার্ড/permission সরানোয় লাইব্রেরি টিকে থাকা, আর সবকিছু বাস্তব ফোনে
- **যাচাইয়ের তালিকা:**
  - অ্যাপ বন্ধ করে আবার খুললে লাইব্রেরি তৎক্ষণাৎ দেখা যায় (Room cache)।
  - search, চার রকম sort, grid/list, info sheet ঠিকমতো কাজ করে।
  - airplane mode বা SD কার্ড খুলে রাখলে লাইব্রেরি মুছে যায় না।
- **শেষে:** README-র Status অংশে Phase 1-কে "verified" তালিকায় সরানো।

---

## U — টুলচেইন আর লাইব্রেরি আপডেট

**কেন এখানে, M1-এর পরে আর M2-এর আগে:** এটা জরুরি নয়, কারণ এখনকার সংস্করণে build আর CI ঠিকমতো চলছে।
কিন্তু P3-এ FFmpeg decoder যোগ হলে Media3-এর সংস্করণ ওই decoder-এর সাথে বাঁধা পড়বে, আর native কোডও ঢুকবে।
তাই আপডেট তার আগে করা সহজ।

**সাধারণ নিয়ম:**
- নিচের সংস্করণগুলো ২০২৬-১২-০১-এর lint রিপোর্ট থেকে নেওয়া। কাজ শুরুর সময় `:app:lint` চালিয়ে সর্বশেষ সংস্করণ আবার দেখে নিন।
- Android Studio-র "AGP Upgrade Assistant" ব্যবহার করা যায়, তবে **শুধু এই কাজের ব্রাঞ্চে**। এটা যে ব্রাঞ্চে আছেন সেখানেই ফাইল বদলায়, তাই `main`-এ থাকা অবস্থায় চালাবেন না।
- প্রতিটা কাজ আলাদা ব্রাঞ্চ আর PR। একসাথে সব বদলালে কোনটা ভাঙল, বোঝা যায় না।
- শেষে CLAUDE.md-র "Versions" অংশ আর README হালনাগাদ করতে হবে।

[~] অবস্থা: AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.6, Gradle 9.6.0 — build ও lint সফল; এমুলেটরে লাইব্রেরি খোলে, ভিডিও চলে, Back-এ session বন্ধ হয়। CI আর বাস্তব ফোনে বাকি। `gradle.properties`-এর `android.newDsl=false`/`builtInKotlin=false` রাখা হয়েছে; build সতর্কতা দিচ্ছে, AGP 10-এর আগে সরাতে হবে
- **বদলাবে:**
  - AGP `9.2.1 → 9.5.3`
  - Kotlin (`kotlin-android` + `kotlin-compose` plugin) `2.2.21 → 2.4.21`
  - KSP `2.3.2 → 2.3.6`। KSP-র সংস্করণ Kotlin-এর সাথে মিলতে হবে।
  - Gradle `9.4.1` থেকে AGP 9.5-এর ন্যূনতম চাহিদা পর্যন্ত, `gradle-wrapper.properties` আর wrapper jar দুটোই।
- **ঝুঁকি:**
  - `gradle.properties`-এ অনেক `android.*` সেটিং আছে (`android.builtInKotlin=false`, `android.newDsl=false` ইত্যাদি)। নতুন AGP-তে এর কিছু বাতিল বা অর্থ বদলাতে পারে।
  - AGP-র release notes দেখে প্রতিটা সেটিং যাচাই করতে হবে।
  - Room-এর KSP processor নতুন Kotlin-এ চলে কি না, দেখতে হবে।
- **ফাইল:** `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradle.properties`, `build.gradle.kts`, `app/build.gradle.kts`
- **যাচাই:**
  - CI সবুজ।
  - lint-এ নতুন কোনো error নেই।
  - ফোনে সংক্ষিপ্ত পরীক্ষা: লাইব্রেরি খোলে, ভিডিও চলে, notification থেকে নিয়ন্ত্রণ করা যায়, Back চাপলে সব বন্ধ হয়।

[~] অবস্থা: আংশিক। Media3 1.11.1, Room 2.8.5, activity-compose 1.13.0, coroutines 1.11.0, documentfile 1.1.0, palette 1.1.0 আপডেট হয়েছে; build ও lint সফল, এমুলেটরে চলা, Home-এ background audio + foreground notification, Back-এ session বন্ধ — সব ঠিক। **বাকি:** Compose BOM `2026.11.01`, core-ktx `1.19.1`, lifecycle `2.11.1` — এগুলো compileSdk 37.1 চায় (platform 37.1 এই পিসিতে নেই), তাই U3-এর compileSdk ধাপের সাথে যাবে। CI আর বাস্তব ফোনে বাকি
- **ছোট আপডেট (patch) — কম ঝুঁকি:**
  - Media3 `1.11.0 → 1.11.1`
  - Room `2.8.4 → 2.8.5`
- **মাঝারি আপডেট (minor) — release notes দেখে:**
  - Compose BOM `2026.06.01 → 2026.11.01`
  - core-ktx `1.13.1 → 1.19.1`
  - lifecycle `2.8.7 → 2.11.1`
  - activity-compose `1.9.3 → 1.13.0`
  - coroutines `1.9.0 → 1.11.0`
  - palette `1.0.0 → 1.1.0`
  - documentfile `1.0.1 → 1.1.0`
- **সতর্কতা:**
  - Media3-এর আচরণ বদলালে `player/`-এর invariant-গুলো আবার যাচাই করতে হবে: explicit `addSession()`, player release-এর মালিকানা, 200 ms polling।
  - Room আপডেটে database version বা migration-এ কোনো প্রভাব নেই, schema একই থাকে।
- **নির্ভরতা:** U1, কারণ নতুন লাইব্রেরি নতুন AGP বা Kotlin চাইতে পারে।
- **যাচাই:** CI সবুজ। ফোনে M1-এর পুরো যাচাই তালিকা আবার চালানো।

### U3 — compileSdk / targetSdk 37
- [ ] অবস্থা
- **দুটো আলাদা জিনিস:**
  - **compileSdk** বাড়ালে শুধু নতুন API ব্যবহার করা যায়, অ্যাপের আচরণ বদলায় না।
  - **targetSdk** বাড়ালে Android নতুন নিয়ম চাপায়: foreground service, permission, edge-to-edge ইত্যাদিতে আচরণ বদলাতে পারে।
- **করতে হবে:** Android 17-এর "behavior changes for apps targeting 37" পড়ে প্রভাব তালিকা করা। তারপর আগে compileSdk, পরে আলাদা PR-এ targetSdk।
- **সিদ্ধান্ত বাকি:** targetSdk কখন বাড়াবেন। Play Store-এর ন্যূনতম targetSdk-এর সময়সীমা দেখে ঠিক করতে হবে।
- **নির্ভরতা:** U1

---

## M2 — ফাইল চালাতে পারা

[~] অবস্থা: সেট বানানোর স্ক্রিপ্ট `scripts/make-test-media.sh` আর তালিকা `docs/test-media.md` হয়েছে, সেট ফোনের `Movies/OmniPlayTest/`-এ বসানো আছে; ১৯টি ফাইল এমুলেটরে আর ফোনে চালানো হয়েছে (শুধু error আছে কি না)। বাকি: শব্দ, সাবটাইটেল ও ট্র্যাক বদল হাতে দেখা, আর `19_audio_only.m4a`-এর error অনুমতির কারণে কি না নিশ্চিত করা
- **করতে হবে:** ফোনে একটা টেস্ট ফোল্ডার তৈরি করা, আর `docs/test-media.md`-তে তার তালিকা রাখা: কোন ফাইল, কী codec, কী আশা করা হচ্ছে। যেমন:
  - H.264/AAC MP4
  - HEVC MKV
  - AC3, E-AC3, DTS অডিও
  - ডুয়াল-অডিও MKV
  - ভেতরে SRT/ASS সাবটাইটেল
  - VP9/WebM, AV1
  - 10-bit HEVC
  - ভাঙা (corrupt) ফাইল
- **কেন:** P2, P3, M3 আর পরের libmpv — সবগুলো এই সেট দিয়ে যাচাই হবে। কোনো টেস্ট source set নেই, তাই এটাই regression-এর ভরসা।

[~] অবস্থা: কোড হয়েছে, build ও lint সফল। এমুলেটরে (API 37) ভাঙা/অসমর্থিত ফাইলে overlay আসে, "Next file" পরের ফাইলে যায় (আবার error হলে আবার overlay, চলার মতো ফাইলে overlay মুছে যায়)। বাস্তব ফোনে বাকি। ধরন-অনুযায়ী ফল: garbage MKV → `UnsupportedFormat`, এমুলেটরে ১০-bit HEVC → `DecoderFailed`, কাটা MP4 → `Unknown` (বার্তায় "ফাইল নষ্ট হতে পারে")
- **করতে হবে:**
  - `PlaybackState.error`-কে কাঁচা string থেকে একটা ছোট sealed type-এ বদলানো:
    অসমর্থিত ফরম্যাট, ফাইল পাওয়া যায়নি / অনুমতি নেই, decoder ব্যর্থ, অজানা।
  - `PlayerScreen`-এ overlay: সহজ ভাষায় বার্তা, সাথে বোতাম — "আবার চেষ্টা", "পরের ফাইল" (queue-তে থাকলে), "ফিরে যান"।
  - নতুন ফাইল শুরু হলে error মুছে ফেলা।
- **ফাইল:** `player/PlaybackEngine.kt`, `player/Media3Engine.kt`, `player/PlayerScreen.kt`, `res/values/strings.xml`
- **যাচাই:** P1-এর ভাঙা ফাইল আর অসমর্থিত ফাইলে সঠিক বার্তা আসে। "পরের ফাইল" কাজ করে।
- **পরে কাজে লাগবে:** libmpv-তে স্বয়ংক্রিয়ভাবে চলে যাওয়ার (failover) জন্য এই error-এর ধরনগুলোই লাগবে।

[~] অবস্থা: নিজে build (CI-তে, Media3 1.11.1 + FFmpeg 6.0, LGPL) করা AAR `app/libs/`-এ; এমুলেটর ও ফোনে DTS-এ AudioTrack আগে ছিল না, এখন আছে; এমুলেটরে AC3/E-AC3-ও। debug APK +৪.৭ MB। বিস্তারিত `docs/ffmpeg-decoder.md`। **বাকি:** কানে শুনে যাচাই, ABI split (সিদ্ধান্ত বাকি), অ্যাপের ভেতরে লাইসেন্স স্ক্রিন
- **লক্ষ্য:** AC3 / E-AC3 / DTS / TrueHD অডিও software-এ decode করা, যাতে শব্দ আসে।
- **প্রথমে গবেষণা (সিদ্ধান্ত বাকি):**
  - Media3 `decoder_ffmpeg` Maven-এ প্রকাশিত হয় না। দুটো পথ: নিজে NDK দিয়ে build করা, অথবা কোনো বিশ্বস্ত prebuilt (যেমন Jellyfin-এর)।
    Media3 1.11-এর সাথে ভার্সন মেলে কি না যাচাই করতে হবে।
  - লাইসেন্স: শুধু LGPL-উপযোগী build। কোন decoder চালু, তা নথিতে রাখা। NOTICE / লাইসেন্স স্ক্রিন লাগবে।
- **করতে হবে:**
  - dependency যোগ করা (`EXTENSION_RENDERER_MODE_PREFER` আগেই চালু আছে)।
  - **ABI splits এখানেই বাধ্যতামূলক** (README-তে এটা Phase 4-এর কাজ বলা আছে, এখন আগে চলে আসবে)।
  - APK-এর আকার আগে আর পরে মেপে রাখা।
- **ফাইল:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, README (Commands / ABI অংশ)
- **যাচাই:** P1-এর AC3/E-AC3/DTS ফাইলে শব্দ আসে। সস্তা ফোনে CPU ব্যবহার গ্রহণযোগ্য।

---

## M3 — অডিও ট্র্যাক আর সাবটাইটেল

**নকশার নিয়ম:** ট্র্যাকের তথ্য আর বেছে নেওয়ার কাজ যাবে `PlaybackEngine` interface দিয়ে।
UI সরাসরি Media3-এর `Tracks` ছোঁবে না, যাতে libmpv এলে UI না বদলায়।

### T1 — Engine-এ ট্র্যাক API
- [~] অবস্থা: `PlaybackState`-এ `audioTracks`/`textTracks` (`TrackInfo`), `selectAudioTrack`/`selectTextTrack`; Media3 `onTracksChanged` আর `TrackSelectionOverride` দিয়ে। টেক্সট ট্র্যাকের UI T3-তে
- **করতে হবে:**
  - `PlaybackState`-এ অডিও আর টেক্সট ট্র্যাকের তালিকা: id, ভাষা, label, codec, চ্যানেল, নির্বাচিত কি না।
  - interface-এ `selectAudioTrack(id)`, `selectTextTrack(id?)` (`null` = সাবটাইটেল বন্ধ)।
  - Media3-এ `onTracksChanged` থেকে তালিকা বানানো, `TrackSelectionOverride` দিয়ে বেছে নেওয়া।
- **ফাইল:** `player/PlaybackEngine.kt`, `player/Media3Engine.kt`

### T2 — অডিও ট্র্যাক মেনু
- [~] অবস্থা: অডিও বোতাম ২+ ট্র্যাক থাকলেই দেখায়; এমুলেটরে `11_dual_audio.mkv`-এ English/Spanish বদলানো ও টিক চিহ্ন যাচাই, বদলের পরেও অবস্থান ধরে থাকে। ফোনে আর শব্দ কানে শুনে যাচাই বাকি
- **করতে হবে:** কন্ট্রোলে একটা বোতাম, ট্র্যাকের তালিকা (ভাষা আর চ্যানেলসহ)। একটার বেশি অডিও ট্র্যাক থাকলে তবেই বোতাম দেখাবে।
- **নির্ভরতা:** T1
- **যাচাই:** P1-এর ডুয়াল-অডিও ফাইলে ভাষা বদলায়, অবস্থান হারায় না।

- [~] অবস্থা: সাবটাইটেল বোতাম (ট্র্যাক থাকলে) আর মেনু "Off" + ট্র্যাক। এমুলেটরে ভেতরের SRT, ASS ও mov_text তিনটিতেই লেখা দেখা গেছে, Off-এ বন্ধ হয়। ASS-এর স্টাইল Media3 দেখায় না (শুধু লেখা)। ফোনে যাচাই বাকি
- **করতে হবে:** সাবটাইটেল বোতাম: "বন্ধ" + ট্র্যাকের তালিকা।
- **নির্ভরতা:** T1

- [~] অবস্থা: সাবটাইটেল মেনুতে "Load from file…" (SAF `OpenDocument`, .srt/.vtt/.ass/.ssa), বাছা ফাইল চলতি ভিডিওতে যোগ হয়, অবস্থান থাকে; URI ভিডিও ID অনুযায়ী `SubtitleStore`-এ থাকে (persistable permission), পরে নিজে থেকে লোড হয়, ফাইল মুছলে ভুলে যায়। এমুলেটরে যাচাই। ফোনে ও সত্যিকারের Files/Drive provider-এ যাচাই বাকি
- **সীমাবদ্ধতা:** MediaStore `.srt` ফাইল index করে না, আর `MANAGE_EXTERNAL_STORAGE` নিষিদ্ধ। তাই একই নামের সাবটাইটেল নিজে খুঁজে নেওয়া সম্ভব নয়।
- **করতে হবে:**
  - SAF (`OpenDocument`) দিয়ে ফাইল বেছে নেওয়া।
  - `MediaItem.SubtitleConfiguration` যোগ করে একই অবস্থান থেকে item আবার set করা।
  - ভিডিও ID অনুযায়ী বেছে নেওয়া সাবটাইটেলের URI মনে রাখা (persistable permission নিয়ে)।
- **নোট:** ASS-এর পুরো স্টাইল (libass) Media3 দেখায় না। সেটা libmpv-এর কাজ।
- **নির্ভরতা:** T3

### T5 — সাবটাইটেলের স্টাইল
- [~] অবস্থা: লাইব্রেরির উপরের বারে সেটিংস (গিয়ার) বোতাম → আলাদা `SettingsActivity`-তে লাইভ প্রিভিউসহ আকার (৫০–২০০%), লেখার রং ও পেছনের রং। পছন্দ `SubtitleStyleStore`-এ (SharedPreferences `subtitle_style`) থাকে, `Media3Engine.createView` এটা `SubtitleView`-তে বসায়; ফাইলের নিজস্ব (ASS) স্টাইলের চেয়ে ব্যবহারকারীর পছন্দ প্রাধান্য পায়। এমুলেটরে যাচাই (প্রিভিউ আর এমবেডেড ASS ট্র্যাকে হলুদ লেখা কালো পেছনে বড় আকারে)। অ্যাপ বন্ধ করে খুলে সেভ থাকা এবং ফোনে যাচাই বাকি
- **করতে হবে:** আকার, রং, পেছনের রং — `SubtitleView` + `CaptionStyleCompat` দিয়ে। পছন্দ সেভ থাকবে।
- **নির্ভরতা:** T3

### T6 — সাবটাইটেল আর অডিওর সময় মেলানো (sync)
- [~] অবস্থা: **সাবটাইটেল delay হয়েছে, অডিও delay হয়নি (libmpv পর্যন্ত পিছিয়ে দেওয়া)।** সাবটাইটেল মেনুতে "Delay −/+" সারি (প্রতি চাপে ১০০ ms, ±৬০ সেকেন্ড পর্যন্ত, লেখায় চাপলে ০)। কাজের উপায়: `OmniRenderersFactory` টেক্সট রেন্ডারারকে `ForwardingRenderer` দিয়ে মুড়ে দেয়, আর সেটা আসল অবস্থানের চেয়ে delay পরিমাণ পিছিয়ে থাকা অবস্থান দেখে (`SubtitleDelay`)। নতুন ফাইল শুরু হলে delay ০ হয়। এমুলেটরে যাচাই: +২.৫ সেকেন্ডে প্রথম লাইন ৫.৮৮ সেকেন্ডেও দেখা গেছে (delay ছাড়া সেখানে দ্বিতীয় লাইন থাকত)। ফোনে যাচাই বাকি
- **গবেষণার ফল:** Media3 1.11.1-এ subtitle বা audio delay-র কোনো API নেই। `TextRenderer` `final`, তাই সাবক্লাস করা যায় না; মুড়ে দেওয়াই পথ। অডিও রেন্ডারার প্লেব্যাকের ঘড়ি (`MediaClock`), তাই তার অবস্থান সরালে A/V sync-ই ভেঙে যায়। অডিও delay-র জন্য কাস্টম `AudioProcessor` (নীরবতা জোড়া বা ফেলে দেওয়া) আর sink-এর অবস্থান হিসাব ঠিক রাখা লাগবে। খরচ বেশি আর ঝুঁকি আছে, তাই libmpv-তে।
- **জানা সীমা:** থেমে থাকা অবস্থায় delay বদলালে পর্দার সাবটাইটেল চালু করার আগে বদলায় না (চালালে ঠিক হয়)।
- **প্রথমে গবেষণা:** Media3-এ সরাসরি subtitle delay বা audio delay API আছে কি না জানা নেই। cue-এর সময় সরানো বা কাস্টম renderer লাগতে পারে।
  খরচ বেশি হলে libmpv পর্যন্ত পিছিয়ে দেওয়া।

---

## M4 — প্লেয়ারের নিয়ন্ত্রণ

### C1 — Orientation
- [x] অবস্থা: চওড়া ভিডিও → `SENSOR_LANDSCAPE`, খাড়া → `SENSOR_PORTRAIT`, বর্গাকার → সিস্টেমের নিয়ম। প্লেয়ারের উপরের বারে ঘোরানোর বোতাম; চাপলে সেই ফাইলের জন্য বাছা দিকটাই থাকে, নতুন ফাইলে আবার স্বয়ংক্রিয়। ফোনে (অটো-রোটেট বন্ধ) যাচাই: ল্যান্ডস্কেপ ফাইল আড়াআড়ি, পোর্ট্রেট ফাইল খাড়া, বোতাম দুই দিকেই ঘোরায়, পরের ফাইলে স্বয়ংক্রিয় নিয়ম ফেরে। বর্গাকার ভিডিও ও PiP-এর সাথে আচরণ যাচাই হয়নি
- **করতে হবে:**
  - ভিডিওর আকার জানা গেলে স্বয়ংক্রিয়ভাবে orientation: চওড়া ভিডিও → `SENSOR_LANDSCAPE`, খাড়া ভিডিও → `SENSOR_PORTRAIT`।
  - কন্ট্রোলে ঘোরানো / লক করার বোতাম।
- **ফাইল:** `player/PlayerActivity.kt`, `player/PlayerScreen.kt`
- **যাচাই:** অটো-রোটেট বন্ধ রাখা ফোনেও ল্যান্ডস্কেপ ভিডিও আড়াআড়ি চলে।

### C2 — Pinch zoom আর pan
- [~] অবস্থা: দুই আঙুলে zoom (১x–৫x) ও pan; zoom করা অবস্থায় এক আঙুলেও ছবি সরে। আলাদা `zoomGestures` handler (`PlayerZoom.kt`), অন্য handler-গুলোকে `ZoomState.gestureActive` দিয়ে থামায়, নিজে কিছু consume করে না (consume করলে long-press handler চাপা ধরে নিয়ে 2x boost চালু করত)। resize মোড বদলালে বা নতুন ফাইলে zoom রিসেট। বিল্ড ও lint পাস করেছে। ফোনে একটি অস্থায়ী বিল্ডে (zoom আগে থেকে ২x) দেখা গেছে `graphicsLayer`-এর scale/translation SurfaceView-এর ওপর ঠিকমতো কাজ করে। **আঙুলের ইশারা (pinch, pan, আর pinch-এ seek/ভলিউম/boost চালু না হওয়া) যাচাই হয়নি**: adb-র `input` এক আঙুলের, আর `sendevent`-এ shell-এর অনুমতি নেই, তাই দুই আঙুলের ইশারা হাতে চালিয়ে দেখতে হবে
- **সতর্কতা:** `GestureLayer`-এর invariant মানতে হবে। এটা হবে আলাদা একটা `pointerInput`, এখনকার detector-গুলোর সাথে মেশানো যাবে না।
  দুই আঙুলের সময় এক আঙুলের drag (seek / ভলিউম) যেন চালু না হয়, তা নিশ্চিত করতে হবে।
- **করতে হবে:** render view-তে scale/translation বসানো। resize মোড বদলালে zoom রিসেট।

### C3 — ১০০%-এর বেশি ভলিউম
- [~] অবস্থা: ভলিউম gesture-এর পরিসর ০–২০০%। ১০০% পর্যন্ত সিস্টেম ভলিউম, তার উপরে সিস্টেম ভলিউম সর্বোচ্চে রেখে `LoudnessEnhancer`-এ gain (২০০% = +৬ dB, `LoudnessBooster`)। `PlayerHolder` এটা player-এর সাথে বানায় ও ছাড়ে, আর `onAudioSessionIdChanged`-এ আবার বসায়। পর্দায় ১০০%-এর বেশি হলে কমলা বার ও শতাংশ দেখায়। প্লেয়ার পর্দা খুললে boost ০ থেকে শুরু। ফোনে যাচাই: gesture-এ ১৩৯% দেখায়, সিস্টেম ভলিউম ১৬/১৬-ই থাকে, audio_flinger-এ Loudness Enhancer effect চালু (`Enabled y`) দেখা গেছে, নিচে টানলে কমে। **সত্যিই জোরে শোনায় কিনা কানে শোনা হয়নি**, আর ব্যাকগ্রাউন্ডে (নোটিফিকেশন থেকে) boost যাচাই হয়নি
- **করতে হবে:**
  - player-এর audio session id-তে `LoudnessEnhancer` বসানো, ভলিউম gesture ১০০%-এর উপরে গেলে gain বাড়ানো (সর্বোচ্চ ~২০০%)।
  - session id বদলালে আবার বসানো।
  - **এটা player-এর সাথে বাঁধা, তাই এর lifetime-ও `PlaybackService`-এর সাথে মেলাতে হবে।**
- **নির্ভরতা:** B2

### C4 — Sleep timer
- [~] অবস্থা: কন্ট্রোল বারে চাঁদের আইকন, মেনুতে Off / ১৫ / ৩০ / ৬০ মিনিট / এই ফাইলের শেষে। timer `SleepTimer`-এ, `PlayerHolder`-এ player-এর পাশে থাকে (স্ক্রিন বা প্লেয়ার পর্দা বন্ধ থাকলেও চলে)। শেষ হলে **pause** করে (stop নয়), তাই অবস্থান থাকে। সক্রিয় থাকলে আইকন কমলা, মেনুতে বাকি সময় দেখায়। ফোনে যাচাই: মেনু খোলে, আইটেম বেছে নিলে আইকন কমলা হয়। **যাচাই হয়নি:** সময় শেষে সত্যিই pause হয় কিনা, ব্যাকগ্রাউন্ডে ও স্ক্রিন বন্ধে চলে কিনা, "এই ফাইলের শেষে" (পরীক্ষার মাঝে ফোনে অন্য কাজ চলে আসায় থামিয়েছি)। Back চাপলে service বন্ধ হয়ে timer-ও যায়
- **করতে হবে:** ১৫ / ৩০ / ৬০ মিনিট / এই ফাইলের শেষে। timer চলবে service-এ, যাতে স্ক্রিন বন্ধ থাকলেও কাজ করে।

### C5 — A-B repeat
- [~] অবস্থা: নিচের বারে repeat বোতাম। প্রথম চাপে A (বর্তমান অবস্থান), দ্বিতীয় চাপে B ও A→B লুপ শুরু, তৃতীয় চাপে বন্ধ। ০.৫ সেকেন্ডের কম ফাঁক হলে A বাতিল। লুপ চালু থাকলে polling ৫০ ms (নইলে ২০০ ms)। ফাইল বদলালে লুপ মুছে যায়। "A" / "A-B" লেখা আইকনের উপরে বসে, যাতে পাশের বোতাম সরে না যায়। ফোনে যাচাই: A→B→বন্ধ তিন চাপই কাজ করে, ১ মিনিটের ফাইলে ~৪২ সেকেন্ড থেকে ~৬১ সেকেন্ড লুপ বারবার ঘুরেছে (ভিডিওতে বসানো সেকেন্ড-কাউন্টার দেখে)। **মাপা হয়নি:** B-তে ওভারশুট মিলিসেকেন্ডে কত (কাউন্টার সেকেন্ডের), seekbar-এ A/B চিহ্ন নেই, চালু লুপে হাতে seek করলে আচরণ
- **করতে হবে:** A আর B বিন্দু ঠিক করা, B-তে পৌঁছালে A-তে ফেরা। ২০০ ms polling যথেষ্ট সূক্ষ্ম কি না দেখতে হবে।

---

## M5 — লাইব্রেরি

### L1 — অপ্রয়োজনীয় স্ক্যান বন্ধ
- [~] অবস্থা: API 30+-এ `MediaStore.getGeneration(VOLUME_EXTERNAL)` স্ক্যানের **আগে** পড়া হয়, আর Room-এ সফল লেখার পরেই SharedPreferences (`library_scan`)-এ রাখা হয়; পরের `refresh()`-এ একই হলে (এবং লাইব্রেরি খালি না হলে) স্ক্যান বাদ। পুরোনো API-তে আগের মতোই স্ক্যান। `syncLibrary` এখন শুধু নতুন/বদলানো row লেখে, আর মোছা row id ধরে ৫০০ করে মোছে (পুরো লাইব্রেরির `NOT IN (...)` পুরোনো SQLite-এর ৯৯৯ variable সীমায় ঠেকত)। ফোনে (Android 14, ~১১৫ ভিডিও) যাচাই: প্রথম খোলায় স্ক্যান, একই generation-এ পরের refresh-এ বাদ; ভিডিও যোগ করলে generation বাড়ে, স্ক্যান চলে, নতুন ফোল্ডার দেখা যায়; মুছলে স্ক্যান চলে, ফোল্ডার চলে যায়। **যাচাই হয়নি:** ৭৫০ ফাইলের লাইব্রেরি, API ২৪–২৯ (স্ক্যান আগের মতোই চলার কথা), Android 14-এর আংশিক মিডিয়া অনুমতিতে (ব্যবহারকারী অনুমতির সেট বদলালে generation না-ও বদলাতে পারে) আচরণ।
- **করতে হবে:**
  - API 30+-এ `MediaStore.getGeneration` মনে রাখা, না বদলালে স্ক্যান বাদ।
  - পুরোনো API-তে আগের মতোই স্ক্যান।
  - `syncLibrary`-তে সব row `REPLACE` না করে শুধু বদলানোগুলো লেখা।
- **ফাইল:** `data/MediaRepository.kt`, `data/db/VideoDao.kt`
- **যাচাই:** ৭৫০ ফাইলের ফোনে অ্যাপে ফেরার সময় স্ক্যান হয় না। নতুন ভিডিও যোগ করলে ঠিকই দেখায়।

### L2 — Continue watching / সম্প্রতি দেখা
- [~] অবস্থা: সিদ্ধান্ত হয়েছে `ResumeStore`-এ (Room নয়, তাই migration নেই)। প্রতিটি সংরক্ষিত অবস্থানের সাথে সেভের সময় আলাদা prefs (`resume_times`)-এ থাকে; `ResumeStore.inProgress()` সবচেয়ে সাম্প্রতিক আগে সাজায় (সময়হীন পুরোনো এন্ট্রি শেষে), `changes` flow সেভ/মোছায় বাড়ে। Videos ট্যাবে (সার্চ ফাঁকা থাকলে, ফোল্ডারের ভেতরে নয়) গ্রিড/লিস্টের মাথায় "Continue watching" সারি: সর্বোচ্চ ১০টি, থাম্বনেইলের নিচে progress দাগ, চাপলে resume হয়। লাইব্রেরিতে না থাকা ভিডিও বাদ। ফোনে যাচাই (Android 14, landscape): ফাইল ২৫ সেকেন্ডের বেশি দেখে Back করার পর সারি আসে, নতুনটা প্রথমে, চাপলে মাঝখান থেকে চলে। **যাচাই হয়নি:** portrait গ্রিড/লিস্ট দুই চেহারায় সারির বিন্যাস, শেষ করে ফেলা ভিডিও সারি থেকে সরে যাওয়া, অনেক ভিডিও, পুরোনো (সময়হীন) এন্ট্রির ক্রম। সীমা: "সম্প্রতি দেখা শেষ ভিডিও" ইতিহাস রাখা হয়নি, শুধু অসমাপ্ত ভিডিও।
- **করতে হবে:** দেখার ইতিহাস (মিডিয়া ID, শেষ দেখার সময়)। লাইব্রেরির উপরে "চালিয়ে যান" সারি।
- **সিদ্ধান্ত বাকি:** নতুন Room টেবিল, নাকি `ResumeStore`-এ সময় যোগ।
  Room-এ গেলে **database version 2 আর migration বাধ্যতামূলক** (CLAUDE.md / README invariant)।
  `ResumeStore`-কে Room-এ সরালে পুরোনো SharedPreferences-এর ডেটাও সরাতে হবে।

### L3 — থাম্বনেইলে দেখার অগ্রগতি
- [~] অবস্থা: L2-এর মতোই `ResumeStore` থেকে। `ResumeStore.changes`-এর প্রতি টিকে একবার `ResumeStore.positions()` (id → অবস্থান) পড়া হয়, আইটেম-প্রতি SharedPreferences পড়া হয় না। Videos ট্যাব আর ফোল্ডারের ভেতরের গ্রিড ও লিস্টে থাম্বনেইলের নিচে ৩dp দাগ (অবস্থান / দৈর্ঘ্য); দৈর্ঘ্য ০ হলে দাগ নেই। "Continue watching" সারি একই দাগের কোড ব্যবহার করে, চেহারা বদলায়নি। গ্রিডের থাম্বনেইল Box-ও এখন গোল কোণায় কাটা, যাতে দাগ কোণ মেনে চলে। ফোনে যাচাই (Android 14, নিজের ৯০ সেকেন্ডের test ভিডিও): ৩১ সেকেন্ড দেখে Back করার পর ফোল্ডারের গ্রিড ও লিস্টে (landscape ও portrait) আর Videos ট্যাবের গ্রিড ও লিস্টে (portrait) ~৩৫% দাগ; কখনো না চালানো অবস্থায় দাগ নেই; শেষ পর্যন্ত দেখে Back করলে দাগ চলে যায়। **যাচাই হয়নি:** Videos ট্যাবের গ্রিড/লিস্ট landscape-এ, দৈর্ঘ্য ০ এমন ফাইল, অনেক ভিডিওতে স্ক্রলের মসৃণতা।
- **করতে হবে:** resume অবস্থান থাকলে থাম্বনেইলের নিচে পাতলা progress দাগ।
- **নির্ভরতা:** L2-এর সিদ্ধান্ত (resume-এর ডেটা কোথা থেকে পড়া হবে)

### L4 — ফাইলের কাজ
- [~] অবস্থা: কোড হয়েছে, `:app:assembleDebug` আর `:app:lint` পাস, Android 14 ফোনে নিজের test ফাইলে যাচাই (নিচে)। লাইব্রেরিতে ভিডিওর "details" শিটে এখন Share / Rename / Delete বোতাম (`media/VideoFileActions.kt`, UI `LibraryScreen.kt`)। সিদ্ধান্ত (মালিকের, চূড়ান্ত): `WRITE_EXTERNAL_STORAGE` নেওয়া হবে না, কোনো নতুন অনুমতি নেই।
  - Share (সব API): `ACTION_SEND` + MediaStore `content://` Uri, chooser দিয়ে।
  - API 30+: Rename = `createWriteRequest`-এর সিস্টেম প্রম্পট, তারপর `DISPLAY_NAME` update; Delete = `createDeleteRequest` (সিস্টেম ডায়ালগই নিশ্চিতকরণ, আলাদা ডায়ালগ নেই)।
  - API 29: সরাসরি চেষ্টা, `RecoverableSecurityException` এলে সিস্টেম প্রম্পট, তারপর আবার চেষ্টা; Delete-এর আগে অ্যাপের নিজের নিশ্চিতকরণ ডায়ালগ।
  - API 26–28: Rename/Delete দেখানো হয় না, শুধু Share।
  - Rename ডায়ালগে এক্সটেনশন ছাড়া নাম, এক্সটেনশন আগেরটাই থাকে; খালি নাম আর `/ \ : * ? " < > |` বাতিল; একই ফোল্ডারে একই নাম থাকলে ত্রুটির লেখা। শেষে `MediaRepository.refresh()`; Delete-এ `ResumeStore.clear`। Room বদলায়নি।
  - **ফোনে যাচাই হয়েছে (Android 14, API 34 পথ, ২০২৬-১২-২০, নিজের test ফাইলে):** Share চাপলে সিস্টেমের chooser আসে, আর তার intent-এ ঠিক ওই ভিডিওর `content://media/external/video/media/<id>` (শেষ করিনি, Back দিয়ে বাতিল)। Rename ডায়ালগ এক্সটেনশন ছাড়া নাম দেখায়; খালি নামে "Enter a name"; `1/2` নামে অক্ষরের ত্রুটি; একই ফোল্ডারে থাকা নামে "A video with this name already exists…" (সিস্টেম প্রম্পট ছাড়াই); বৈধ নামে সিস্টেমের "Allow OmniPlay to modify this video?" প্রম্পট, Allow-এর পর MediaStore-এ নাম বদলায় (id একই), লাইব্রেরি ও Continue watching-এ নতুন নাম, resume এন্ট্রি (১১১২৬ ms) অক্ষত। Delete চাপলে সিস্টেমের "Allow OmniPlay to delete this video?" ডায়ালগই একমাত্র নিশ্চিতকরণ; Deny-তে ফাইল থাকে; Allow-তে ফাইল, MediaStore row আর লাইব্রেরির আইটেম যায়; resume থাকা ভিডিও মুছলে resume এন্ট্রি আর Continue watching-এর সারিও যায়।
  - **যাচাই হয়নি:** প্রম্পট চলার সময় স্ক্রিন ঘোরানো, ব্যাকগ্রাউন্ড queue-র ফাইল মুছলে প্লেয়ারের আচরণ, Rename-এর প্রম্পটে Deny, এক্সটেনশনহীন ফাইলের নাম, landscape-এ chooser, API 29 আর API 26–28 পথ (এই ফোনে চালানো যাবে না)।
  - **লক্ষ্য করা:** portrait-এ details শিট প্রথমে অর্ধেক খোলা থাকে, তাই Play/Share/Rename/Delete বোতাম নিচে ঢাকা পড়ে; উপরে টেনে শিট পুরো খুললে দেখা যায়।

### L5 — ফোল্ডার লুকানো
- [~] অবস্থা: লুকানো ফোল্ডারের key আর নাম `HiddenFolders`-এ (SharedPreferences `hidden_folders`, সাথে `StateFlow`)। Room ছোঁয়া হয়নি: স্ক্যান আর cache পুরো লাইব্রেরিই রাখে, ছাঁকা হয় শুধু `MainActivity`-তে এক জায়গায় (`LibraryState.visibleWith`), তাই Videos, Folders, সার্চ, ফোল্ডারের cover/গণনা আর Continue watching সব একই ছাঁকা ডেটা পায়। Folders ট্যাবে প্রতিটা ফোল্ডারের তিন-বিন্দু মেনুতে "Hide folder"; Settings-এ "Hidden folders" অংশে নাম আর "Show", কিছু না থাকলে খালি-অবস্থার লেখা। সব ফোল্ডার লুকানো থাকলে Folders/Videos ট্যাবে Settings দেখানো ইঙ্গিত। যে ফোল্ডারের সব ভিডিও মুছে গেছে সেটা Settings-এর তালিকায় থেকে যায়, যতক্ষণ না ব্যবহারকারী Show করেন। Hide শুধু ফোল্ডার তালিকা থেকে করা যায়; খোলা ফোল্ডারটাই লুকালে খোলা অবস্থা মুছে যায়। প্লেয়ার বা queue-তে কোনো বদল নেই। ফোনে যাচাই (Android 14, নিজের `OmniPlayL5` ফোল্ডার): portrait ও landscape-এ লুকালে ফোল্ডার Folders থেকে, আর তার ভিডিও Videos ট্যাবের পুরো তালিকা থেকে সরে যায়; Continue watching-এর ভিডিওও সরে যায়, Show করলে ফেরে; force-stop করে আবার খুললেও লুকানো থাকে; Settings-এ নাম আর Show দেখায় (portrait ও landscape), Show করলে সব ফেরে আর খালি-অবস্থার লেখা আসে; ফোল্ডারের ভিডিও background-এ চলার সময় লুকালে crash নেই। **যাচাই হয়নি:** সার্চ আলাদা করে (ফোনের Bangla keyboard-এ ইংরেজি লেখা যায়নি; সার্চ একই ছাঁকা তালিকা থেকে চলে), সব ফোল্ডার লুকানোর ইঙ্গিত (মালিকের ফোল্ডার লুকানো যাবে না), সব ভিডিও মুছে যাওয়া লুকানো ফোল্ডার, বাইরে থেকে খোলা ফাইল, API ২৪–২৯। সীমা: Show করার পর Folders তালিকা আগের স্ক্রল অবস্থানে থাকে, তাই ফিরে আসা ফোল্ডার উপরে থাকলে স্ক্রল না করলে চোখে পড়ে না।
- **করতে হবে:** লুকানো ফোল্ডারের key-এর তালিকা সেভ রাখা, লাইব্রেরি থেকে বাদ দেওয়া। সেটিংসে আবার দেখানোর উপায়।

---

## M6 — মান আর প্রকাশ

### Q1 — বাংলা ভাষা
- [~] অবস্থা: সিদ্ধান্ত (মালিকের, চূড়ান্ত): ডিফল্ট ভাষা ইংরেজি (`res/values/strings.xml`), বাংলা অনুবাদ `res/values-bn/strings.xml`-এ, ফোনের ভাষা বাংলা হলে প্রযোজ্য; অ্যাপের ভেতরে ভাষা বদলের সুইচ নেই। **ধাপ ১:** প্লেয়ার (সব contentDescription, মেনুর লেখা, সাবটাইটেল-ফাইল নয় এমন ফাইলের Toast, sleep timer-এর লেখা, ট্র্যাকের নাম) আর লাইব্রেরির ("Search", "Clear", "Play Video", ফোল্ডারের ভিডিও-গণনা, "Unknown") বসানো লেখা resource-এ সরানো হয়েছে; সংখ্যার জন্য `plurals` (মিনিট, ভিডিও)। চিহ্ন ও কোডেক নাম (A-B, 2x, AAC, MB) আগের মতোই কোডে। **ধাপ ২:** `values-bn/strings.xml`-এ সব ১০৪টি string/plurals, একই নাম ও একই placeholder। `:app:assembleDebug` ও `:app:lint` পাস, lint-এ `MissingTranslation`/`ExtraTranslation`/`HardcodedText` নেই। ফোনে (Android 14, ইংরেজি) যাচাই: লাইব্রেরির উপরের বার ও ট্যাব, details শিট, Rename ডায়ালগ, সেটিংস, ফোল্ডার তালিকা ("1 video" একবচন), প্লেয়ারের সব বোতামের নাম, audio/subtitle/sleep/speed মেনু ("15 minutes", "Off (14:52 left)", "Delay +0.0 s", "Load from file…") আগের মতোই এসেছে। যাচাই হয়নি: সাবটাইটেল-নয় ফাইলের Toast, প্লেয়ারের error পর্দা, permission পর্দা, খালি-তালিকার লেখা, নোটিফিকেশন ও MediaSession-এর লেখা। **বাংলা দেখা হয়নি:** ফোনের ভাষা বদলানো নিষেধ (সেটিং), অ্যাপে ভাষা-সুইচও নেই, তাই বাংলা লেখা শুধু পড়ে ও lint দিয়ে দেখা, কোনো ডিভাইসে চোখে দেখা হয়নি। বাংলা সংখ্যা (Java-র locale অনুযায়ী ১২৩) ও যুক্তাক্ষরের রেন্ডারও দেখা হয়নি।
- **মালিকের দেখার জন্য (অনুবাদে নিশ্চিত নই, চালু রীতি বেছেছি):** "পিকচার ইন পিকচার", "স্লিপ টাইমার", "A-B পুনরাবৃত্তি", "ফিট/ক্রপ/স্ট্রেচ", "রেজোলিউশন", "কোডেক", "পরিষ্কার" (Clear), "যেভাবে সাজাবেন" (Sort by), "বিলম্ব ... সে." (Delay)।
- **নোট:** নতুন কাজগুলোতে শুরু থেকেই `strings.xml` ব্যবহার করলে `values-bn`-এ শুধু তার অনুবাদ যোগ করতে হবে (lint নইলে `MissingTranslation` দেখাবে)।

### Q2 — Unit test
- [~] অবস্থা: `app/src/test` তৈরি (local JVM, শুধু JUnit 4; Robolectric বা mocking library নেই), `./gradlew :app:testDebugUnitTest`-এ ৪৯টা টেস্ট পাস। যা ঢাকা পড়েছে: resume-এর নিয়ম (৫ s / ১৫ s সীমা, অজানা দৈর্ঘ্য, ১৫ s-এর চেয়ে ছোট ফাইল — `ResumeStore.shouldKeep` আলাদা করে বের করা), `sortAndFilterVideos` (চার রকম সাজানো, সার্চ, ফাঁকা query, সমান মান, বাংলা নাম — শুধু `private` থেকে `internal` করা), `MediaStoreScanner.foldersOf` (গ্রুপ, গণনা, cover, ক্রম), API 26–28-এর parent path parsing (`MediaStoreScanner.folderOfPath` আলাদা করা; root, ফাঁকা path, ফাঁকা জায়গা, বাংলা নাম), `VideoFileActions.splitName`/`checkName` (extension, একাধিক ডট, নিষিদ্ধ অক্ষর, ফাঁকা নাম, `..`), আর `LibraryState.visibleWith` (লুকানো ফোল্ডার)। `main` কোডে বদল শুধু এই দুটো আলাদা করা আর একটা visibility বদল, আচরণ একই। **যা ঢাকা পড়েনি:** `Context`, `Uri`, cursor বা প্লেয়ার লাগে এমন সব (`MediaRepository`, `ResumeStore`-এর SharedPreferences অংশ, `HiddenFolders`-এর সংরক্ষণ, `VideoFileActions`-এর MediaStore অংশ)। CI এখন `:app:testDebugUnitTest`-ও চালায় (মালিকের সম্মতিতে, `chore/ci-unit-tests`)। সীমা: local টেস্টে `Uri` পাওয়া যায় না, তাই `VideoItem` constructor না চালিয়ে reflection-এ বানানো হয় (`TestVideos.kt`)।
- **করতে হবে (বাকি):** আরও pure logic পেলে টেস্ট যোগ করা।
- **শেষে:** CLAUDE.md-র "no test source set" অংশ হালনাগাদ হয়েছে।

### Q3 — Release build
- [~] অবস্থা: Play Store ছাড়া **একটা সই করা APK** (মালিক ও যাদের দেন তাদের জন্য)। `release` build type-এ R8 minify ও resource shrinking চালু। **বাড়তি keep rule লাগেনি:** libmpv AAR নিজে `-keep class dev.jdtech.mpv.MPVLib { *; }` (JNI native ও native থেকে ডাকা `event`, `eventProperty`, `eventEndFile`, `logMessage`) আনে, FFmpeg decoder AAR নিজের native আর `growOutputBuffer` রাখে, Room/Media3/Compose-এর consumer rule আছে; `app/proguard-rules.pro`-তে শুধু এই কারণটা লেখা। সই: `app/build.gradle.kts` মূল ফোল্ডারের `keystore.properties` (gitignored; `storeFile`, `storePassword`, `keyAlias`, `keyPassword`) থাকলেই সই করে, না থাকলে `app-release-unsigned.apk` হয় (CI আর অন্য মেশিনে ভাঙে না); কোনো চাবি বা পাসওয়ার্ড repository-তে নেই, আর কোনো চাবি বানানো হয়নি। শুধু স্থানীয় পরীক্ষার জন্য `-PsignReleaseWithDebugKey=true` (ডিফল্টে বন্ধ, debug চাবিতে সই; বিতরণের APK-তে কখনো নয়)। `docs/release.md`-তে `keystore.properties`-এর ফরম্যাট (placeholder), মালিকের একবারের `keytool -genkeypair` কমান্ড, আর সংস্করণের নিয়ম (`versionName` সেমান্টিক, `versionCode` প্রতিটা বিতরণ করা APK-তে একটা করে বাড়ে; এখন কিছু বাড়ানো হয়নি)। APK-র আকার: debug ৫৩.২ MB, release ৩৩.৬ MB। **ফোনে যাচাই (Realme, Android ১৪, arm64; debug চাবিতে সই করা release, `adb install -r` দিয়ে debug অ্যাপের ওপর, নিজের বানানো test ফাইলে):** বিদ্যমান ডেটাবেসসহ cold start-এ crash বা Room error নেই (logcat); লাইব্রেরি খোলে; MP4 চলে (Media3) আর আবার খুললে resume হয় (~১৪ s থেকে); Media3-র extractor নেই এমন WMV (ASF) থেকে libmpv-তে ফেল-ওভার হয় — ছবি আসে, position এগোয়, `libmpv.so` লোড হয়; `UnsatisfiedLinkError`, `NoSuchMethodError`, `ClassNotFoundException`, `FATAL` নেই; FFmpeg decoder-এর JNI চলে (`FfmpegLibrary` লগ আসে); ব্যাকগ্রাউন্ড অডিও — Home-এর পরেও session `PLAYING` (৪৪ s→৪৭ s), `PlaybackService` foreground, transport নোটিফিকেশন (বিষয়বস্তু পড়া হয়নি); ফোল্ডার লুকানো, Settings-এর "Hidden folders", Show; details sheet-এ Share (chooser আসে, বাতিল), Rename (সিস্টেম প্রম্পট, Allow-এর পর নাম বদলায়, id একই) ও Delete (সিস্টেম প্রম্পট, Allow-এর পর ফাইল, MediaStore row ও লাইব্রেরির সারি যায়); Settings খোলে; প্লেয়ারের speed মেনু খোলে। **যাচাই হয়নি:** libmpv-তে embedded SRT সাবটাইটেল release build-এ (debug-only `--es engine mpv` release-এ কাজ করে না, আর যে MKV/AVI-তে অসমর্থিত ভিডিও কোডেক থাকে সেখানে Media3 ফেল না করে শুধু অডিও চালায়, তাই libmpv-তে যায়নি); FFmpeg-এ AC3/DTS অডিও শোনা; নোটিফিকেশনের বোতামে আঙুল; লক স্ক্রিন; পুরোনো (API ২৬–২৯) ফোন; ১০০০+ ভিডিওর বড় লাইব্রেরি। **বাকি (এই কাজের বাইরে):** Baseline Profile; `abiFilters` (arm64-only করলে APK অনেক ছোট, কিন্তু অন্য ABI-র ফোন আর চলবে না — মালিকের সিদ্ধান্ত); বিতরণের আগে অ্যাপের ভেতরে লাইসেন্স স্ক্রিন (`docs/libmpv.md`); মালিকের নিজের keystore বানানো।
- **করতে হবে (বাকি):**
  - Baseline Profile (cold start)।
  - চাবি বানিয়ে সই করা APK বানানো (মালিক)।

### Q4 — Play Store
- [ ] অবস্থা
- **করতে হবে:** privacy policy, Data safety ফর্ম ("কোনো ডেটা সংগ্রহ করা হয় না"), store listing, স্ক্রিনশট।
  ব্যবহার না হওয়া অনুমতি বাদ দেওয়া — যেমন Music আসার আগ পর্যন্ত `READ_MEDIA_AUDIO`।

---

## R1 — নতুন নকশা (Cinematic Dark)

নকশা: [design/](design/README.md)। মালিক ২০২৬-১২-২৩-এ ধাপের প্ল্যান দেখে ধাপ ০ শুরু করতে বলেছেন। R0-র ফল জানানোর পর R1 শুরু।

**নিয়ম:** প্রতিটা কাজ আলাদা ব্রাঞ্চ ও PR; চোখে পড়ে এমন বদলে ফোনের স্ক্রিনশট নকশার পাশে দেখিয়ে মালিকের পছন্দ হলে merge; কোনো বিদ্যমান ফিচার বাদ নয়; R1-এ Room schema বদলাবে না।

- [~] R1.1 Cinematic Dark রং ও টাইপোগ্রাফি; Light/System; dynamic colour ঐচ্ছিক, ডিফল্টে বন্ধ
- [~] R1.2 `LibraryScreen.kt` ও `PlayerScreen.kt` ভাগ করা, আচরণ অপরিবর্তিত (`GestureLayer`-এর তিন handler আলাদাই থাকবে)
- [~] R1.3 Music ট্যাব লুকানো, `READ_MEDIA_AUDIO` বাদ
- [~] R1.4 Continue hero, ভিডিও কার্ড ও তালিকা
- [~] R1.5 Sort/view শিট (পছন্দ সেভ) ও ভিডিওর কাজের শিট
- [~] R1.6 অনুমতি, আংশিক অনুমতি, loading ও খালি পর্দা
- [~] R1.7 প্লেয়ারের নিয়ন্ত্রণ, seek bar, পাশের প্যানেল
- [~] R1.8 ফিল্টার চিপ, সার্চ, "Start over", buffering ও error details
- [~] R1.9 সেটিংস বিভাগ
- [~] R1.10 পেছনের ভিডিও-অডিওর mini player (আগে আলাদা নকশা-নোট)
  - নকশা-নোট: [design/mini-player.md](design/mini-player.md)

R2-র নকশা-নোট: [design/library-r2.md](design/library-r2.md)।

## R2 — আপনার লাইব্রেরি

- [x] R2.1 `userdata.db`, ফাইল আবার চেনা, favourites ও চিপ
- [x] R2.2 Playlists ট্যাব ও প্লেলিস্ট
- [x] R2.3 History
- [x] R2.4 Queue / Up next, Play next
- [x] R2.5 Multi-select
  - ফোনে যাচাই (২০২৬-১২-২৩, RMX3395, debug বিল্ড, নিজের test ফাইলে): favourite যোগ; ফাইল অন্য ফোল্ডারে সরানোর পরও favourite ও প্লেলিস্টে থাকা; প্লেলিস্ট বানানো, যোগ, টেনে ক্রম বদল, Play (শেষে পরেরটা), Shuffle চালু হওয়া, মোছা; history-তে ওঠা, একটা বাদ, বন্ধ রাখলে না ওঠা; libmpv ও Media3-এ queue ও Play next; দুটো বেছে প্লেলিস্টে যোগ, শেয়ার শিট, মোছা; বাছা অবস্থায় স্ক্রিন ঘোরানো।
  - ফোনে দেখা হয়নি: অ্যাপ থেকে rename-এর পর মিল, লুকানো ফোল্ডার, আংশিক অনুমতি, প্লেলিস্টের নাম বদল ও একটা বাদ, history-র সব মোছা ও ৩০ দিন পার হওয়া, অনেক ভিডিও একসাথে, বাংলা UI, TalkBack।
  - পরে ধরা পড়া বাগ (`fix/multi-select`): দুটোর বেশি বাছা যেত না। ঠিক করা হয়েছে, আর সার্চ ফলাফলেও বাছাই যোগ হয়েছে। এমুলেটরে (API 30) যাচাই: গ্রিড, তালিকা ও সার্চে ৫টার বেশি বাছা ও বাদ দেওয়া, ঘোরানো, শেয়ার ও মোছা ঠিক বাছা ফাইলগুলোতেই। ফোনে দেখা হয়নি।

R3-র নকশা-নোট: [design/music-r3.md](design/music-r3.md)।

## R3 — গান

- [x] R3.1 Playback controller (দেখতে কোনো বদল নেই)।
  ফোনে (RMX3395, Android 14) দেখা: পর্দা ছাড়া Next-এ libmpv-তে যাওয়া, resume ও history লেখা,
  পর্দায় ফেরা, Back। দেখা হয়নি: পর্দা ছাড়া A-B repeat।
- [x] R3.2 গান স্ক্যান, অনুমতি, Music ট্যাব ও Songs তালিকা।
  ফোনে (RMX3395, Android 14) দেখা: তালিকা, পেছনে চালানো, libmpv-র গান, গান ও ভিডিও বদল, PiP।
  দেখা হয়নি: Android 12 ও পুরনো; libmpv-র গানে notification-এ শিল্পীর নাম আসে না (R3.3)।
- [~] R3.3 Now playing, mini player, Back-এর নিয়ম, notification
  - এমুলেটরে যাচাই: Now playing, shuffle, এক গান পুনরাবৃত্তি, Back, notification থেকে ফেরা, landscape, গানের পর ভিডিও, mini player থেকে বন্ধ। ফোনে (RMX3395) libmpv গানে play/pause, পরের/আগের, শেষে পরের গান, এক গান পুনরাবৃত্তি, shuffle, Back, media session কমান্ড, বন্ধ করা যাচাই হয়েছে; notification-এর বোতাম হাতে চাপা হয়নি।
  - favourite, queue, lyrics, equaliser বোতাম নিজ নিজ ধাপে (R3.5, R3.7, R3.8) যোগ হবে।
  - কোড হয়েছে, ডিভাইসে যাচাই বাকি: Now playing খোলা থাকলে পেছনের পর্দা Back ধরে না (ফোন ঘোরানোর পরও); গান লোড থাকলে ভিডিওতে "Play next" দেখায় না।
- [~] R3.4 Albums, Artists, Folders, সার্চ ও সাজানো
- [~] R3.5 গানের favourites ও প্লেলিস্ট, queue পর্দা
  - queue-তে সারি টেনে কিনারায় ধরলে তালিকা scroll হয়; শেষ পর্যন্ত বেজে থেমে যাওয়া queue-তে "Play next" বা "Add to queue" দিলে গানটা বাজতে শুরু করে। এমুলেটরে দুটোই যাচাই হয়েছে। ফোনে (RMX3395, ২০২৬-১২-২৪): সারি টেনে সরানো, বাদ দেওয়া, চাপ দিয়ে চালানো, নতুন ক্রমে পরের গান, libmpv-তে শেষ হওয়ার পর "Play next"। ফোনে লম্বা queue-র কিনারায় scroll দেখা হয়নি।
- [~] R3.6 queue ফিরিয়ে আনা
- [~] R3 রিভিউয়ের প্লেব্যাক ঠিক করা (`fix/r3-engine-bugs`)
  - না-চলা গান বাদ দিয়ে পরেরটায় যাওয়া, থামা বা error-এর পর play, libmpv-তে ফেরানো queue নিজে না বাজা, engine বদলে sleep timer ও ভিডিওর speed থাকা, audio focus, হারানো ফাইল, file descriptor। গান লোড থাকলে mini player থাকে, শেষ হয়ে গেলেও।
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৪) যাচাই: ফেরানো WMA queue নিঃশব্দে থামা থাকে ও audio focus নেয় না; WMA থেকে WMA-তে focus থাকে; হারানো WMA বাদ দিয়ে পরেরটা চলে; "ফাইলের শেষে" timer দুই দিকেই ও ১৫ মিনিটের timer Media3 থেকে libmpv-তে টেকে; ভিডিওর ১.৫× পরের ভিডিওতে থাকে, গানে ১×; ১২ বার গান বদলে file descriptor বাড়েনি; Home-এ থাকা অবস্থায় গান বদলালে service foreground থাকে।
  - এমুলেটরে (Media3) যাচাই: stop-এর পর play, না-চলা গান বাদ দেওয়া, সব গান হারালে থেমে যাওয়া।
  - বাকি: অন্য অ্যাপ বা কল audio focus নিলে থামা, পর্দা নেভানো অবস্থায় engine বদল।
- [x] R3.7 lyrics
  - ফোনে (RMX3395, ২০২৬-১২-২৪) যাচাই: m4a-র ভেতরের বাংলা lyrics সময় ধরে এগোয়, লাইনে চাপলে গান সেখানে যায়, WMA গানে `.lrc` বেছে নেওয়া ও সরানো। libmpv-র গানে পর্দা ফাঁকা থেকে যেত, সেটা এখানেই ধরা পড়ে ঠিক হয়েছে। mp3/flac-এর ভেতরের lyrics শুধু এমুলেটরে দেখা।
  - সীমাবদ্ধতা: libmpv queue ধরলে পরের সব গানও libmpv-তেই চলে, তাই সেগুলোর ভেতরের lyrics ও ফোনের equaliser পাওয়া যায় না।
- [~] R3.8 equaliser
  - ফোনে (RMX3395, ২০২৬-১২-২৪) যাচাই: mp3-তে ফোনের Dolby Atmos পর্দা খোলে ও Back-এ ফেরা যায়; libmpv-র গানে বার্তা দেখায় (লম্বা বার্তা কেটে যেত, ছোট করা হয়েছে)। বাকি: শব্দ সত্যিই বদলায় কি না কানে শোনা।

**R4: গভীর প্লেব্যাক** ([design/playback-r4.md](design/playback-r4.md))। প্রতিটা PR শুধু নিজের লাইন বদলাবে।

- [~] R4.1 প্রস্তুতি: `PlayerScreen` ভাগ করা (দেখতে কোনো বদল নেই) — [PR #94](https://github.com/abulhasanatabdullah/omniplay/pull/94)

- [~] R4.2 অডিও delay
  - এমুলেটরে (Android 11, Media3) মেপে যাচাই: শব্দ আর ছবির ব্যবধান দুই দিকেই চাওয়া মানের ±৪০ ms-এর মধ্যে (±০.৫ সে., AC3-তে +১ সে.), seek, pause আর queue-র পরের ফাইলের পরেও; পরের ভিডিও ০ থেকে শুরু; ০-তে আগের মতোই। PiP, পর্দা বন্ধ অবস্থায় চলা, Back, resume, লেখায় চাপ দিয়ে ০ করা, সাবটাইটেল বাছলে delay থাকা।
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: ফোনের ভেতরের রেকর্ডিং থেকে মেপে, Media3-তে +০.৫ ও -০.৫ সেকেন্ডে শব্দ ঠিক ততটাই পেছায়/এগোয়; libmpv-তে +০.৫ সেকেন্ডও কাজ করে (১.২৫× speed-এ মাপা)। পরের ফাইলে delay ০ থেকে শুরু।
  - বাকি: Bluetooth হেডফোনে কানে ও চোখে দেখা।

- [~] R4.3 একই নামের সাবটাইটেল নিজে লোড
  - এমুলেটরে (Android 17, Media3, শুধু ভিডিওর অনুমতি; নাম মিলিয়ে লোড হওয়াটা Android 11-তেও) যাচাই: `নাম.srt`, `নাম.bn.srt` ধরনের নামে ফোনের ভাষা আগে, না মিললে কিছু নয়, বাংলা লেখা ও বাংলা ফাইলনাম, হাতে বাছা ফাইল জেতে (Off থাকলেও), মেনু থেকে Off, queue-র পরের ভিডিও, মুছে ফেলা ফাইলে ভিডিও চলতে থাকা, ৪০০ ভিডিওর queue; অ্যাপ বন্ধ থাকা অবস্থায় অন্য অ্যাপ থেকে ভিডিও খোলা (৪৪৩ ভিডিও ও ৪০০ `.srt`-এ খুলতে প্রায় ০.১–০.২ সেকেন্ড বাড়ে)।
  - সীমাবদ্ধতা: `.vtt`/`.ass` MediaStore-এর তালিকায় থাকে না। Off পরের বার খুললে মনে থাকে না।
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: একই নামের `.srt` Media3 ও libmpv দুটোতেই নিজে লোড হয়। libmpv-তে মেনুতে একই ফাইল দুবার ("srt" নামে) আসত, ঠিক করা হয়েছে।

- [~] R4.4 Gesture সেটিংস — [PR #99](https://github.com/abulhasanatabdullah/omniplay/pull/99)
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: long press বন্ধ ও চালু দুই অবস্থা। বাতিল হওয়া ছোঁয়ায় (সিস্টেম প্যানেল বা swipe) speed ২×-এ আটকে যেত, ঠিক করা হয়েছে। বাকি: double tap।

- [~] R4.5 Tablet ও foldable
  - কোড হয়েছে; শুধু এমুলেটরে (API 30) tablet ও foldable-এর মাপে দেখা, আসল যন্ত্রে নয়। Android 16+ বড় পর্দায় (sw600dp) ঘোরানোর বোতাম লুকানো, Android 17 এমুলেটরে যাচাই।

- [~] R4.6 Screenshot
  - এমুলেটরে (Android 11, Media3) যাচাই: থামানো ও চলা অবস্থায়, সাবটাইটেলসহ (বাংলাও), খাড়া ও আড়াআড়ি, তিনটা resize mode, zoom, লম্বা/চওড়া/4K/ঘোরানো ভিডিও; রাখা ছবি পর্দার সাথে মিলিয়ে দেখা, কালো অংশ ও বোতাম নেই। জায়গা না থাকলে বার্তা আসে, আধা ফাইল পড়ে থাকে না। ৩৬০dp ও ৩২০dp চওড়ায় সব বোতাম ধরে (জায়গা না হলে সময়ের নিচের লাইনে নামে)।
  - ছবিটা পর্দায় যা দেখা যায় তা-ই: zoom বা crop করা থাকলে শুধু সেই অংশ, stretch করা থাকলে টানা ছবি।
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: Media3 ও libmpv দুটোতেই ছবি ১৯২০×১০৮০, বাংলা সাবটাইটেলসহ, কালো অংশ ছাড়া `Pictures/OmniPlay`-তে রাখা হয়।
  - বাকি: সুরক্ষিত ভিডিওর বার্তা, HDR-এর রং, Android 8–9-এ বোতাম না থাকা।

- [~] R4.7 Skip silence
  - এমুলেটরে (Android 11, Media3) পর্দা ও শব্দ রেকর্ড করে মাপা, ০.৪, ২.৪ ও ৮.৪ সেকেন্ডের বিরতিতে: কথার মাঝখানে শব্দ আর ছবি একসাথে (বেশিরভাগ ৫০ ms-এর মধ্যে), কথার শেষে বেশিরভাগ ১০০ ms-এর মধ্যে; বিরতির পরের কথার শুরুতে ছবি এক মুহূর্ত (০.৪ সে. পর্যন্ত) পিছিয়ে থেকে ধরে ফেলে। AC3, ১.৫× speed, seek, মাঝপথে বন্ধ করা, A-B, ফাইল শেষের sleep timer, resume, queue-র পরের ফাইলে চালু থাকা, নতুন ভিডিও ও গানে বন্ধ হওয়া দেখা। Repeat-one-এ অডিও delay আর হাতে বাছা অডিও ট্র্যাক থাকে (পছন্দের ভাষা দেওয়া থাকলেও)। মনে রাখা speed-এর (১.৫×) সাথে মিলিয়েও দেখা।
  - সীমাবদ্ধতা: অডিও delay-ও দিলে বিরতির আশেপাশে ব্যবধানটা ঠিক থাকে না (±০.৫ সে.-এ কয়েকশ ms এদিক-ওদিক)।
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: Media3-তে পরীক্ষার ফাইলের বিরতি ছোট হয়, আর শব্দ-ছবি বেশিরভাগ ~১০০ ms-এর মধ্যে থাকে (প্রথম কয়েকটা বিরতিতে ৩০০ ms পর্যন্ত)। libmpv-র ফাইলে সুইচ দেখায় না।
  - বাকি: আসল লেকচারে দেখা; libmpv-র ফাইলে repeat-one-এ delay থাকা।

- [x] R4.8 পছন্দের ভাষা, speed মনে রাখা — [PR #102](https://github.com/abulhasanatabdullah/omniplay/pull/102)
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: বাংলা অডিও ও সাবটাইটেল Media3 ও libmpv দুটোতেই নিজে বাছা হয়; মনে রাখা speed (১.২৫×) পরে খোলা ভিডিওতে থাকে।

- [~] R4.10 নিজস্ব equaliser
  - এমুলেটরে (Android 11, Media3) যাচাই, `dumpsys media.audio_flinger` আর আলাদা একটা প্রক্রিয়া থেকে band-এর মান পড়ে: চালু করলে effect বসে ও মান ঠিক থাকে; পরের গানে, ভিডিওতে, পর্দা বন্ধ ও পেছনে চলার সময়, অ্যাপ বন্ধ করে খুললে, আর session নম্বর বদলালে (পরীক্ষার জন্য জোর করে) টেকে। বন্ধ করলে বা Back-এ effect থাকে না। ফোন effect না দিলে (নকল করে) বার্তা আসে, গান চলতে থাকে। ৩২০dp, বড় লেখা, আড়াআড়ি, tablet-এর মাপ ও বাংলায় পর্দা দেখা।
  - গান ও ভিডিও দুটোতেই লাগে। একসাথে একটাই: আমাদেরটা চালু থাকলে ফোনের equaliser সরে যায়, বন্ধ করলে ফেরে (এমুলেটরের MusicFX-এ যাচাই); ফোনেরটা খুললে আমাদেরটা বন্ধ হয়। Dolby-র মতো পুরো ফোনের effect আলাদা, সেটা সাথে চলতে পারে।
  - ফোনে (RMX3395, Android 14, ২০২৬-১২-২৬) যাচাই: ফোনের ভেতরের রেকর্ডিং থেকে প্রতিটা band মেপে, "More bass" ও "More treble" Media3 ও libmpv দুটোতে একইভাবে শব্দ বদলায়, বন্ধ করলে আগের শব্দ ফেরে। তবে পুরো আওয়াজ নেমে যায়: "More bass"-এ ৬০ Hz -২ dB, ৯১০ Hz থেকে উপরে -৮ dB।
  - বাকি: কানে শোনা (Dolby চালু ও বন্ধ রেখে), TalkBack দিয়ে চালানো।

- [~] R4.9 Baseline Profile — [PR #104](https://github.com/abulhasanatabdullah/omniplay/pull/104), [docs/baseline-profile.md](baseline-profile.md)। এমুলেটরে ঠান্ডা থেকে খোলা প্রায় ১২% দ্রুত, scroll-এ লাভ দেখা যায়নি; ফোনে মাপা বাকি

আগের তালিকা: R2 (favourites, প্লেলিস্ট, history, queue), R3 (Music), R4 (tablet, গভীর প্লেব্যাক)। বিবরণ [design/blueprint.md](design/blueprint.md)।

---

## পরের বড় ধাপ (README Roadmap)

এগুলোর বিবরণ README-তে আছে। উপরের ধাপগুলো শেষ হলে এখানে বিস্তারিত পরিকল্পনা যোগ করা হবে।

- **Phase 3:** Music mode (লাইব্রেরি, lyrics, sleep timer), সিস্টেম equalizer। সাবটাইটেলের অংশ M3-এ আগেই চলে এসেছে।
- **Phase 4:** libmpv engine, Media3 ব্যর্থ হলে স্বয়ংক্রিয়ভাবে libmpv-তে চলে যাওয়া (P2-এর error ধরন ব্যবহার করে)।
  **হয়েছে** ([~]): LGPL libmpv AAR (arm64), minSdk ২৬, `MpvEngine` আর `FailoverEngine` (Media3 ব্যর্থ হলে স্ক্রিনের ভেতরেই libmpv)। ফোনে যাচাই: WMV ফাইল Media3 না পেরে libmpv-তে চলে ছবিসহ চলেছে, পজিশন এগিয়েছে। সাবটাইটেল (SRT, বাংলাসহ) ফোনে দেখা গেছে। **ফোনে যাচাই (২০২৬-১২-২০, নিজের ফাইলে):** embedded ASS শৈলী, অডিও ট্র্যাক বদল (টিক ও mpv লগ), A-B, sleep timer "ফাইলের শেষ", speed ২×, resize, সাবটাইটেল delay (+), Settings-এর সাবটাইটেল স্টাইল। **যাচাই বাকি:** ভলিউম boost, audio focus, কানে শোনা, সময়ভিত্তিক sleep timer (বিবরণ `docs/libmpv.md`-এ)। ব্যাকগ্রাউন্ড অডিও ও notification (`MpvHolder`, `MpvSessionPlayer`) `[~]`: ফোনে WMV-তে PiP বন্ধের পর প্লেব্যাক, notification, pause/play, ফিরে আসা, Back-এ বন্ধ দেখা গেছে; focus, হেডফোন, lock screen, কানে শোনা বাকি। বিবরণ `docs/libmpv.md`-এ।
  ABI splits আগেই P3-তে চালু হবে।
- **Phase 5:** Private vault, MP4 → MP3, theme, নেটওয়ার্ক stream (SMB/FTP/WebDAV)।

---

## সিদ্ধান্ত বাকি (মালিকের)

| কাজ | প্রশ্ন |
|---|---|
| U3 | targetSdk 37 কখন? (Play Store-এর সময়সীমা দেখে) |
| P3 | FFmpeg decoder নিজে build করা, নাকি prebuilt? কোন decoder চালু থাকবে (লাইসেন্স)? |
| L2 | দেখার ইতিহাস Room-এ (migration লাগবে), নাকি `ResumeStore`-এ? |
| L4 | **সিদ্ধান্ত হয়েছে:** `WRITE_EXTERNAL_STORAGE` নেওয়া হবে না; API 26–28-এ শুধু Share, Rename/Delete নেই |
| Q1 | **সিদ্ধান্ত হয়েছে:** ডিফল্ট ইংরেজি, বাংলা `values-bn`-এ যোগ (ফোনের ভাষা অনুযায়ী) |
