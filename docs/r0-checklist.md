# R0 — ফোন যাচাই checklist ও অবস্থা

তারিখ: ২০২৬-১২-২২ · কোড: `main` @ `468cf4f` · **অবস্থা: R0 শেষ হয়নি; ফোনে শুধু প্লেব্যাকের একটা অংশ চালানো হয়েছে**

R0 মানে: যা আগে থেকে তৈরি, তা বাস্তব ফোনে যাচাই। প্রতিটা কাজের আগের ইতিহাস [plan.md](plan.md)-তে।

## ফোন ছাড়া যা হয়েছে

| পরীক্ষা | ফল |
|---|---|
| `:app:assembleDebug`, `:app:lint` | পাস; lint ০ error, ২৯ warning (Gradle-এর আংশিক cache থেকে) |
| `:app:testDebugUnitTest --rerun` | ৮০টি টেস্ট, ০ ব্যর্থ |
| Android 17 (API 37.1) এমুলেটর: প্রথমবার "Allow limited access", ২টি ভিডিও | লাইব্রেরিতে ঠিক ওই ২টি |
| একই: অনুমতির অবস্থা | `READ_MEDIA_VIDEO` = `ONE_TIME`, `REVOKED_COMPAT` (সাময়িক) |
| একই: force-stop করে আবার খোলা | অনুমতি চলে যায়, প্রথম অনুমতি পর্দা ফেরে |

এমুলেটরের ফল ফোনের যাচাই নয়।

## ফোনে যা চালানো হয়েছে (আংশিক)

Realme RMX3395, Android 14। ইনস্টল থাকা release build-এর dex ও native library `main` @ `468cf4f`-এর build-এর সাথে মেলে। ফাইলগুলো লাইব্রেরি থেকে নয়, `VIEW` intent দিয়ে সরাসরি প্লেয়ারে খোলা হয়েছে। শব্দ কানে শোনা হয়নি।

| পরীক্ষা | ফল |
|---|---|
| `01`–`15`, `18` | ছবি দেখায় (স্ক্রিনশট); সাবটাইটেল ও ট্র্যাক যাচাই হয়নি |
| `16_truncated`, `17_garbage` | পরিষ্কার error বার্তা, "Try again" ও "Go back" |
| MP4 ফাইল | Media3; position এগোয়; Back-এ session যায় |
| MP4: Home চাপা | foreground service ও media notification আছে |
| MKV, WebM, WMV | libmpv-তে চলে; media session খালি, notification নেই |

বাকি checklist চালানোর আগেই ফোনের সংযোগ বিচ্ছিন্ন হয়। test ফাইলগুলো ফোনের `Movies/OmniPlayTest/`-এ রয়ে গেছে (সাথে `20_long.wmv`, `21_long_h264.mkv`)।

## ফোনে দ্বিতীয় দফা (২০২৬-১২-২৩)

Realme RMX3395, Android 14। `main`-এর debug build (#57 ও #58-সহ; আলাদা অ্যাপ "OmniPlay Debug", PR #59)। ২০টি test ফাইল `VIEW` intent দিয়ে খোলা, লাইব্রেরির অনুমতি ছাড়া। শব্দ কানে শোনা হয়নি, সাবটাইটেল ও ট্র্যাক বদল দেখা হয়নি।

| পরীক্ষা | ফল |
|---|---|
| `01`–`15`, `18`, `21` | Media3-তে চলে, position এগোয়, notification আছে, crash নেই; স্ক্রিনশটে ছবি ঠিক |
| `20_long.wmv` | libmpv-তে চলে, notification আছে |
| `16_truncated`, `17_garbage` | পরিষ্কার error বার্তা (`17` libmpv পর্যন্ত গিয়ে); error পর্দায় থাকা অবস্থায় notification থেকে যায় |
| `21` (Media3) ও `20` (libmpv): Home | PiP, চলতে থাকে |
| একই: media pause ও play key | কাজ করে |
| একই: Back | notification ও service দুটোই যায় |

F6 ঠিক হয়েছে (PR #57)। যে Matroska ফাইলের ভিডিও Media3 বাদ দেয় সেটা এখনো libmpv-তে যায় কিনা, সেই উল্টো পরীক্ষা বাকি। F7 ঠিক হয়েছে (PR #58); কারণ ছিল লাইব্রেরির বাইরের ফাইলের id -1। lock screen দেখা হয়নি।

## পাওয়া সমস্যা ও ঝুঁকি

| # | কী | প্রমাণ | গুরুত্ব |
|---|---|---|---|
| F1 | আংশিক অনুমতি অ্যাপ আলাদা করে ধরে না: কতটা দেখানো হচ্ছে বলে না, "আরও বাছুন" নেই, প্রতিবার বন্ধ করলে আবার পুরো অনুমতি পর্দা | এমুলেটরে দেখা | উচ্চ |
| F2 | অনুমতির পরিধি বদলালে লাইব্রেরি পুরনো থাকতে পারে: `MediaRepository.refresh()` MediaStore generation না বদলালে স্ক্যান বাদ দেয়, আর পরিধি বদলে generation বদলানোর কথা নয় | **শুধু কোড পড়ে; পুনরুৎপাদন হয়নি** | উচ্চ, যাচাই করুন (A3, A4) |
| F3 | ভিডিওর শব্দ পেছনে চললে লাইব্রেরিতে থামানোর নিয়ন্ত্রণ নেই | কোড | মাঝারি (R1) |
| F4 | `READ_MEDIA_AUDIO` manifest-এ আছে, ব্যবহার হয় না | কোড | নিচু (R1) |
| F5 | Android 17-এর পেছনের অডিওর কড়াকড়ি চালিয়ে দেখা হয়নি | [docs](https://developer.android.com/about/versions/17/behavior-changes-17) | মাঝারি |
| F6 | **[ঠিক হয়েছে, PR #57]** **সাধারণ MKV/WebM-ও libmpv-তে চলে যায়** (H.264 + AAC সহ), অথচ একই codec-এর MP4 Media3-তে থাকে। সম্ভাব্য কারণ: track আসার আগেই `ready` হয় (buffering অবস্থায়), তখন `videoTrackCount` = 0 দেখে `FailoverEngine` Matroska header পড়ে এবং engine বদলায়; বদলানোর আগে আর যাচাই করে না (T13) | আচরণ ফোনে দেখা; কারণ কোড পড়ে, প্রমাণিত নয় | উচ্চ |
| F7 | **[ঠিক হয়েছে, PR #58]** **libmpv প্লেব্যাকে notification ও lock screen নিয়ন্ত্রণ নেই**, service foreground-এ যায় না; WMV-তে Home চাপার পরও অডিও stream `started` ছিল। কারণ অজানা | ফোনে দেখা (MKV, WMV) | উচ্চ |

## Checklist

নিজের বানানো test ফাইল ব্যবহার করুন ([test-media.md](test-media.md)), ফোনের `Movies/OmniPlayTest/`-এ। ফোনের ভাষা, ভলিউম বা সেটিং বদলানো লাগে এমন ধাপে **[মালিক]** লেখা; বাকিগুলো USB debugging-এ সংযুক্ত করলে আমি চালাতে পারি। ফল: ✅ / ❌ / বাদ।

### A. অনুমতি (Android 14 আংশিক অনুমতি বাধ্যতামূলক)

এই ধাপে অ্যাপের অনুমতি বদলাতে হবে: **[মালিক]**

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| A1 | অনুমতি বন্ধ → খুলে "Select videos", ২টি test ফাইল | শুধু ২টি | |
| A2 | অ্যাপ বন্ধ করে খোলা | কী দেখায় লিখে রাখুন (প্রত্যাশা: অনুমতি পর্দা) | |
| A3 | আবার চেয়ে "Allow all" | সব ভিডিও; ২টিতে আটকে থাকলে F2 নিশ্চিত | |
| A4 | সব অনুমতি থাকা অবস্থায় সেটিংস থেকে "selected" করা, ফিরে আসা | শুধু বাছা ভিডিও; পুরো তালিকা থাকলে F2 নিশ্চিত | |
| A5 | দুইবার "Don't allow" | "Open settings" বোতাম, কাজ করে | |
| A6 | Notification অনুমতি না দিয়ে পেছনে চালানো | crash নেই; notification নেই | |

### B. লাইব্রেরি (V1, L1–L5)

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| B1 | force-stop করে খোলা, বড় লাইব্রেরি | cache থেকে সাথে সাথে তালিকা; সময় লিখুন | |
| B2 | নতুন ভিডিও যোগ / মোছা, অ্যাপে ফেরা | তালিকা হালনাগাদ | |
| B3 | Search (ইংরেজি ও বাংলা), ৪ রকম sort, grid/list, info | ঠিক | |
| B4 | অর্ধেক দেখে Back; শেষ পর্যন্ত দেখে Back | Continue watching ও দাগ আসে; শেষ হলে যায় | |
| B5 | Rename (Deny ও Allow), Delete, Share | ঠিক | |
| B6 | ফোল্ডার লুকানো ও Show | ঠিক | |

### C. প্লেব্যাক ও ফরম্যাট (B1–B6, P1–P3, libmpv)

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| C1 | ১৯টি test ফাইল | চলে বা পরিষ্কার বার্তা; "Next file" কাজ করে | |
| C2 | AC3, E-AC3, DTS | **কানে** শব্দ [মালিক] | |
| C3 | Files/Gallery থেকে Share ও Open with | চলে, resume, ফোল্ডার queue | |
| C4 | SD কার্ড বা লাইব্রেরির বাইরের ফাইল | চলে | |

### D. ট্র্যাক ও সাবটাইটেল (T1–T6)

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| D1 | dual audio বদল | সুর বদলায় [মালিক শুনবেন], অবস্থান থাকে | |
| D2 | ভেতরের SRT, ASS, mov_text; Off | দেখায় / যায় | |
| D3 | Files থেকে `.srt` লোড, অ্যাপ বন্ধ করে খোলা | সাবটাইটেল মনে থাকে | |
| D4 | Delay − / + / রিসেট; স্টাইল বদলে পুনরায় খোলা | প্রযোজ্য ও সেভ | |

### E. নিয়ন্ত্রণ (C1–C5)

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| E1 | উজ্জ্বলতা: কম ও বেশি অবস্থায় প্রথম swipe [মালিক] | লাফ নেই | |
| E2 | দুই আঙুলে pinch ও pan [মালিক] | zoom; seek/volume/2× চালু হয় না | |
| E3 | Volume ১০০%-এর বেশি [মালিক] | কানে জোরে | |
| E4 | Sleep ১৫ মিনিট (স্ক্রিন বন্ধ), "End of file" | pause হয় | |
| E5 | A-B, speed, resize, lock, rotate, বর্গাকার ভিডিও | ঠিক | |

### F. পেছনে চালানো ও সিস্টেম (Media3 ও libmpv দুটোতেই)

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| F1 | Home → PiP; PiP বন্ধ | শব্দ চলে | ✅ Media3 ও libmpv |
| F2 | Notification ও lock screen বোতাম আঙুলে | কাজ করে | |
| F3 | হেডফোন খোলা; অন্য অ্যাপে শব্দ [মালিক] | pause / duck | |
| F4 | স্ক্রিন বন্ধে ১০ মিনিট | থামে না | |
| F5 | Back | শব্দ, notification, service সব যায় | ✅ Media3 ও libmpv |

### G. ভাষা ও প্রবেশযোগ্যতা (বর্তমান UI-র baseline)

সেটিং বদলাতে হবে: **[মালিক]**

| # | ধাপ | আশা | ফল |
|---|---|---|---|
| G1 | ফোনের ভাষা বাংলা: সব পর্দা | কাটা লেখা নেই, যুক্তাক্ষর ঠিক | |
| G2 | সবচেয়ে বড় ফন্ট | ব্যবহারযোগ্য | |
| G3 | TalkBack: লাইব্রেরি ও প্লেয়ার | সব বোতামের নাম বলে | |
| G4 | Accessibility Scanner | ছোট touch target ও কম contrast-এর তালিকা | |

## R1-এর খসড়া পরিকল্পনা (R0 শেষ ও আপনার অনুমোদনের পর)

F6 ও F7 বিদ্যমান বাগ; R1-এর আগে আলাদা `fix/` PR-এ ঠিক করা উচিত।

প্রতিটা সারি একটা ব্রাঞ্চ ও PR। R0-এর ফলে ক্রম বা বিষয় বদলাতে পারে।

| PR | কাজ | বড় পরিবর্তন? |
|---|---|---|
| R1.1 | আংশিক অনুমতি: ধরা, banner, "Choose more", অনুমতি বদলালে পুনঃস্ক্যান (F1, F2) | manifest-এ একটা অনুমতি ঘোষণা |
| R1.2 | থিম token: Cinematic Dark ডিফল্ট, Light/System, dynamic colour ঐচ্ছিক | না |
| R1.3 | `LibraryScreen.kt` ভাগ করা, আচরণ অপরিবর্তিত | refactor |
| R1.4 | `PlayerScreen.kt` ভাগ করা, আচরণ অপরিবর্তিত; `GestureLayer`-এর তিন handler আলাদাই থাকবে | refactor |
| R1.5 | Music ট্যাব লুকানো, `READ_MEDIA_AUDIO` বাদ | manifest |
| R1.6 | অনুমতি, loading, empty পর্দা | না |
| R1.7 | ভিডিও কার্ড, list, Continue hero | না |
| R1.8 | Sort/view sheet ও পছন্দ সেভ | SharedPreferences |
| R1.9 | Video actions sheet | না |
| R1.10 | প্লেয়ারের নিয়ন্ত্রণ ও seek bar (buffered, A/B চিহ্ন) | না |
| R1.11 | প্লেয়ারের side panel, বর্তমান গতি চিহ্নিত | না |
| R1.12 | Video background audio mini player | **playback state ভাগ করা**; আগে আলাদা নকশা-নোট |
| R1.13 | সেটিংস বিভাগ: playback, gestures, appearance, privacy | SharedPreferences |

R1-এর বাকি ছোট জিনিস (ফিল্টার চিপ, একসাথে ফোল্ডার সার্চ, "Start over", buffering ও error details) সংশ্লিষ্ট PR-এর পরে আলাদা PR হবে। Room schema R1-এ বদলাবে না।
