# OmniPlay — Product Blueprint (Stage A)

তারিখ: ২০২৬-১২-২২ · ভিত্তি: `main` @ `468cf4f` · অবস্থা: **D1–D7 অনুমোদিত (২০২৬-১২-২২), শর্তসহ (§১১)**

ভিজ্যুয়াল নকশা: [prototype/index.html](prototype/index.html) · রং ও কম্পোনেন্ট: [design-system.md](design-system.md)

এই নথি কিছু বাস্তবায়ন করে না। অনুমোদনের পর অনুমোদিত অংশ [../plan.md](../plan.md)-তে কাজ হিসেবে যাবে।

---

## ১. ভিশন ও অবস্থান

> **আপনার ফোনের ফাইল, নিশ্চিন্তে চলে।** বিজ্ঞাপন নেই, ইন্টারনেট অনুমতি নেই, সস্তা ফোনেও হালকা।

গুরুত্বের ক্রম (দ্বন্দ্ব হলে উপরেরটা জেতে):

1. ফাইলটা চলে, শব্দ ও সাবটাইটেল ঠিক থাকে।
2. সস্তা ফোনে দ্রুত ও স্থিতিশীল।
3. গোপনীয়তা: সব কিছু ডিভাইসে।
4. সহজ ব্যবহার, সুন্দর চেহারা।
5. ফিচারের সংখ্যা।

README বলছে লক্ষ্য "PLAYit-এর ফিচার সমান, downloader ছাড়া"। আমার প্রস্তাব: সংখ্যায় সমান হওয়ার চেয়ে উপরের ক্রমটা ধরুন। নেটওয়ার্ক বা vault-জাতীয় ফিচার ১ থেকে ৩ নম্বরের ক্ষতি করলে বাদ যাবে।

## ২. ব্যবহারকারী ও ব্যবহার

নিচেরগুলো **অনুমান**। কোনো ব্যবহারকারী-গবেষণা বা analytics নেই।

| ব্যবহারকারী | প্রধান কাজ | যা সবচেয়ে দরকার |
|---|---|---|
| সস্তা ফোনে ডাউনলোড করা মুভি দেখেন | dual-audio MKV, সাবটাইটেল | codec সমর্থন, অডিও ট্র্যাক, resume |
| ছাত্র, লেকচার দেখেন | গতি বদল, বারবার শোনা | speed মনে রাখা, A-B, ফোল্ডার ক্রমে চালানো |
| অফলাইনে গান শোনেন | ফোল্ডার ও প্লেলিস্ট | background, queue, sleep timer |
| শিশুকে ফোন দেন | ভিডিও চালিয়ে হাতে দেওয়া | lock |
| গোপনীয়তা-সচেতন | ট্র্যাকিং ছাড়া প্লেয়ার | অনুমতি কম, নেটওয়ার্ক নেই |

## ৩. প্রতিযোগী গবেষণা

"যাচাই" মানে ২০২৬-১২-২২-এ অফিসিয়াল পাতা থেকে পড়া। কোনো অ্যাপ ইনস্টল করে চালানো হয়নি।

| অ্যাপ | যা পাওয়া গেছে | উৎস ও নির্ভরযোগ্যতা | OmniPlay-র শিক্ষা |
|---|---|---|---|
| Just Player | Media3 + FFmpeg; swipe/double-tap gesture, pinch zoom, PiP, volume boost, touch lock; skip silence, auto PiP, decoder priority সেটিংস; বিজ্ঞাপন নেই | [README](https://github.com/moneytoo/Player) — **যাচাই** | ছোট, পরিষ্কার প্লেয়ারই আমাদের সবচেয়ে কাছের তুলনা। পছন্দের অডিও ভাষা সেটিং কাজে লাগে। |
| VLC for Android | অডিও ও ভিডিও লাইব্রেরি, search ও history, NAS/network stream, একাধিক ট্র্যাক, equaliser, বিজ্ঞাপন নেই | [videolan.org](https://www.videolan.org/vlc/download-android.html) — **যাচাই** | ফোল্ডার ব্রাউজ আর history প্রত্যাশিত। নেটওয়ার্ক তাদের শক্তি, আমাদের সেখানে না লড়াই ভালো। |
| MX Player | HW+ decoder, সাবটাইটেল, private folder, হেডসেট নিয়ন্ত্রণ | APKMirror changelog-এর সার্চ ফল — **দুর্বল**। Play Store পাতা পড়া যায়নি। gesture আর lock-এর কথা সাধারণ জানা থেকে | gesture-এর অভ্যাস MX থেকে তৈরি: বামে brightness, ডানে volume — আমরা তা-ই রাখছি। |
| Musicolet | একাধিক queue, ফোল্ডার ব্রাউজ, tag editor, lyrics, নেটওয়ার্ক অনুমতি নেই | সার্চে পাওয়া changelog — **মাঝারি**। Play Store পাতা পড়া যায়নি | অফলাইন মিউজিক প্লেয়ারে queue হলো মূল জিনিস। tag editor আমরা নেব না। |

কারও interface নকল করা হয়নি।

## ৪. ফিচার তালিকা ও বর্তমান অবস্থা

**অবস্থা:** ✅ ফোনে যাচাই · 🟡 তৈরি, যাচাই পুরো হয়নি · ◐ আংশিক · ❌ নেই
**শ্রেণি:** E = Essential, R = Recommended, O = Optional, X = Not recommended
**জটিলতা:** S / M / L · **ধাপ:** R0–R5 (§৯)

বিস্তারিত যাচাইয়ের অবস্থা `plan.md`-ই চূড়ান্ত।

### ভিডিও প্লেব্যাক

| ফিচার | অবস্থা | শ্রেণি | ব্যবহারকারীর লাভ | নির্ভরতা | জটিলতা | ধাপ |
|---|---|---|---|---|---|---|
| Media3 + libmpv failover, FFmpeg অডিও | 🟡 | E | "চলে না" কমে | ডিভাইস যাচাই | M | R0 |
| Resume | 🟡 | E | যেখানে ছিলেন | — | S | R0 |
| "Start over" বার্তা | ❌ | R | ভুল resume থেকে ফেরা | — | S | R1 |
| Error পর্দা; codec "details" | 🟡 / ❌ | E / R | কেন চলল না | `VideoProbe` | S | R1 |
| Buffering / opening অবস্থা | ❌ | E | কালো পর্দা নয় | engine state | S | R1 |
| Speed, resize, zoom | 🟡 (resize ✅) | E | — | — | — | R0 |
| Speed মনে রাখা | ❌ | R | লেকচার | settings store | S | R1 |
| Orientation, lock | ✅ / 🟡 | E | — | — | — | R0 |
| A-B repeat, sleep timer, volume boost | 🟡 | R | — | — | — | R0 |
| Seek bar-এ A/B চিহ্ন, buffered অংশ | ❌ | R | অবস্থা বোঝা | নিজস্ব seek bar | M | R1 |
| PiP | 🟡 | E | — | — | — | R0 |
| Frame step, screenshot | ❌ | O | পড়াশোনা | `PixelCopy` | M | R4 |
| Skip silence | ❌ | O | লেকচার | Media3 only | S | R4 |
| Floating window | ❌ | X | PiP-ই যথেষ্ট | overlay অনুমতি | L | — |

### অডিও ট্র্যাক ও সাবটাইটেল

| ফিচার | অবস্থা | শ্রেণি | লাভ | নির্ভরতা | জটিলতা | ধাপ |
|---|---|---|---|---|---|---|
| ট্র্যাক বাছাই, বাইরের সাবটাইটেল, delay, স্টাইল | 🟡 | E | মূল চাহিদা | — | — | R0 |
| পছন্দের অডিও/সাবটাইটেল ভাষা | ❌ | R | প্রতিবার বাছতে হয় না | settings store | S | R1 |
| অডিও delay | ❌ | R | sync ঠিক করা | libmpv; Media3-তে ব্যয়বহুল | M | R4 |
| একই নামের সাবটাইটেল নিজে লোড | ❌ | R | এক চাপ কমে | SAF ফোল্ডার-অনুমতি | M | R4 |
| অনলাইন সাবটাইটেল ডাউনলোড | ❌ | X | সুবিধা | INTERNET অনুমতি | M | — |

### লাইব্রেরি, ফোল্ডার, ফাইল

| ফিচার | অবস্থা | শ্রেণি | লাভ | নির্ভরতা | জটিলতা | ধাপ |
|---|---|---|---|---|---|---|
| Scan, Room cache, grid/list, info | 🟡 | E | — | — | — | R0 |
| Continue watching, progress দাগ | 🟡 | E | দ্রুত ফেরা | — | — | R0 |
| Search, sort | 🟡 | E | — | — | — | R0 |
| Sort/view পছন্দ সেভ | ❌ | E | অ্যাপ বন্ধ করলে হারায় না | SharedPreferences | S | R1 |
| ফিল্টার চিপ (unwatched, long, HD) | ❌ | R | বড় লাইব্রেরি | watch ডেটা | S | R1 |
| ফোল্ডার সার্চ (এক সাথে) | ❌ | R | — | — | S | R1 |
| Share / rename / delete | 🟡 | E | — | — | — | R0 |
| Multi-select | ❌ | R | একসাথে মোছা/শেয়ার | batch system request | M | R2 |
| ফোল্ডার লুকানো | 🟡 | R | — | — | — | R0 |
| ফোল্ডার tree, pin | ❌ | O | গভীর ফোল্ডার | path parsing | M | R2 |
| ফাইল move/copy | ❌ | X | ফাইল ম্যানেজারের কাজ | SAF | L | — |

### প্লেলিস্ট, favourites, history

| ফিচার | অবস্থা | শ্রেণি | লাভ | নির্ভরতা | জটিলতা | ধাপ |
|---|---|---|---|---|---|---|
| Playback queue (ভেতরে) | 🟡 | E | next/auto-advance | — | — | R0 |
| Queue পর্দা, reorder, play next | ❌ | E | নিয়ন্ত্রণ | engine interface-এ queue API | M | R2 |
| Favourites | ❌ | R | — | `userdata.db` | S | R2 |
| প্লেলিস্ট | ❌ | E | — | `userdata.db` | M | R2 |
| History (বন্ধ/মোছা যায়) | ◐ (অসমাপ্ত ভিডিও) | R | — | `userdata.db` | M | R2 |
| Queue পুনরুদ্ধার (process বন্ধ হলে) | ❌ | R | গান থেকে ফেরা | `userdata.db` | M | R3 |

### মিউজিক

| ফিচার | অবস্থা | শ্রেণি | লাভ | নির্ভরতা | জটিলতা | ধাপ |
|---|---|---|---|---|---|---|
| Music ট্যাব | ◐ placeholder | — | R1-এ লুকান, R3-এ ফেরান | — | S | R1 |
| অডিও স্ক্যান: songs, albums, artists, folders | ❌ | E | "media player" পূর্ণ হয় | অডিও অনুমতি, scanner, DB | L | R3 |
| Now playing, mini player, shuffle/repeat | ❌ | E | — | process-level playback controller | L | R3 |
| Embedded / `.lrc` lyrics | ❌ | R | — | tag পড়া | M | R3 |
| সিস্টেম equaliser | ❌ | R | শব্দ ঠিক করা | audio session id | S | R3 |
| নিজস্ব equaliser ও effect | ❌ | O | panel নেই এমন ফোনে | `AudioEffect`, mpv filter | M | R4 |
| Gapless / crossfade | ❌ | O | — | gapless Media3-এ মূলত আছে; crossfade কঠিন | L | R4+ |
| Tag editor | ❌ | X | আলাদা ধরনের অ্যাপ | ফাইল লেখা | L | — |

### Gesture, সেটিংস, সিস্টেম

| ফিচার | অবস্থা | শ্রেণি | লাভ | নির্ভরতা | জটিলতা | ধাপ |
|---|---|---|---|---|---|---|
| Seek, brightness, volume, 2×, double tap | 🟡 (কিছু ✅) | E | — | — | — | R0 |
| Gesture চালু/বন্ধ, seek ধাপ | ❌ | R | ভুল স্পর্শ কমে | `GestureLayer` invariant | S | R1 |
| অদলবদল, সংবেদনশীলতা | ❌ | O | — | — | M | R4 |
| Background audio, notification, lock screen | ✅ (Media3) / 🟡 (mpv) | E | — | — | — | R0 |
| অ্যাপের ভেতরে mini player (ভিডিওর শব্দ) | ❌ | E | পেছনে চলা শব্দ থামানো যায় | playback state ভাগ করা | M | R1 |
| Android 14 আংশিক অনুমতি | ❌ | E | "ভিডিও নেই" বিভ্রান্তি নেই | `READ_MEDIA_VISUAL_USER_SELECTED` | S | R1 |
| থিম সেটিং, per-app ভাষা | ❌ | R | — | `locales_config` | S | R1 |
| TalkBack, বড় ফন্ট, 48dp, reduce motion | ◐ | E | প্রবেশযোগ্যতা | নতুন UI | M | R1 |
| বাংলা | 🟡 (চোখে দেখা হয়নি) | E | — | ডিভাইস | S | R0 |
| Tablet / foldable বিন্যাস | ❌ | R | — | window size class | M | R4 |
| Home screen widget | ❌ | O | — | music আগে | M | R5 |
| Android TV | ❌ | X (এখন) | আলাদা UI | — | L | — |

### নেটওয়ার্ক, গোপনীয়তা, অন্যান্য

| ফিচার | শ্রেণি | কারণ |
|---|---|---|
| Privacy পর্দা, সব ডেটা মোছা | R (S, R1) | যে প্রতিশ্রুতি দিচ্ছি তা দেখানো |
| `READ_MEDIA_AUDIO` আপাতত বাদ | E (S, R1) | manifest-এ আছে, ব্যবহার হয় না (`plan.md` Q4) |
| Network stream / SMB / WebDAV | O, সুপারিশ: না | INTERNET অনুমতি লাগে; "অফলাইন" পরিচয় ভাঙে। Android 17-এ LAN-এর আলাদা অনুমতিও লাগে |
| Chromecast | X | নেটওয়ার্ক ও Google-নির্ভর SDK। সিস্টেমের screen cast থাকছে |
| Private vault | O (L, R5) | আনইনস্টলে ফাইল হারায়; সুরক্ষা ভুল হলে ক্ষতি বড় |
| MP4 → MP3 | X | প্লেয়ারের কাজ নয়; APK ও রক্ষণ বাড়ে |
| Downloader | X | README-র স্থির সিদ্ধান্ত |

## ৫. তথ্য-কাঠামো ও নেভিগেশন

```mermaid
flowchart TD
  Gate{অনুমতি আছে?} -- না --> Perm[অনুমতি পর্দা]
  Gate -- হ্যাঁ --> Lib[লাইব্রেরি]
  Lib --> V[Videos] & M[Music] & P[Playlists] & F[Folders]
  Lib --> S[Search] & Set[Settings]
  V --> Det[Actions / details]
  F --> FD[Folder] --> Player
  V --> Player[Video player]
  M --> Alb[Album / Artist] --> NP[Now playing]
  M --> NP
  P --> PD[Playlist / History / Favourites] --> Player
  PD --> NP
  Player --> Panels[Audio · Subtitles · Speed · Sleep · Up next]
  NP --> Q[Queue · Lyrics · Equaliser]
  Lib -. mini player .-> NP
  Ext[Share / Open with / Notification] --> Player
```

- **নিচের বার চারটা:** Videos, Music, Playlists, Folders। R1-এ শুধু Videos ও Folders (খালি ট্যাব দেখানো হবে না); R2-তে Playlists, R3-তে Music।
- আলাদা "Home" ট্যাব নেই। Continue watching Videos-এর মাথায়।
- **Back-এর নিয়ম:** ভিডিওতে Back = থামানো ও বের হওয়া (এখনকার invariant অপরিবর্তিত)। গানে Back = mini player (**নতুন নিয়ম, অনুমোদন লাগবে**)।

## ৬. পর্দার তালিকা

৬৫টি পর্দা ও অবস্থা প্রোটোটাইপে আছে, প্রতিটার সাথে "আছে / নতুন নকশা বা আংশিক / নতুন" চিহ্ন, ধাপ আর নোট।

| দল | পর্দা | শট |
|---|---|---|
| প্রথম চালু ও অবস্থা | first launch, denied, blocked, partial, loading, empty, all hidden | [01](screens/01-states.png) |
| ভিডিও লাইব্রেরি | home, list, sort, search, no results, multi-select, actions, rename, delete | [02](screens/02-videos.png) · [light](screens/11-light-theme.png) |
| ফোল্ডার | list, contents | [03](screens/03-folders.png) |
| মিউজিক | songs, albums, album, artists, now playing, queue, lyrics, equaliser | [04](screens/04-music.png) |
| প্লেলিস্ট ও ইতিহাস | list, detail, add to, new, history | [05](screens/05-playlists.png) |
| ভিডিও প্লেয়ার | controls, gesture HUD, lock, panel-গুলো, buffering, error, portrait | [06](screens/06-player.png) |
| সিস্টেম | PiP, notification, lock screen, mini player | [07](screens/07-system.png) |
| সেটিংস | root, playback, gestures, subtitles, library, appearance, privacy, about | [08](screens/08-settings.png) |
| প্রবেশযোগ্যতা ও বড় পর্দা | বাংলা বড় ফন্ট, tablet | [09](screens/09-large.png) |
| ঐচ্ছিক | network stream, private folder | প্রোটোটাইপে |

## ৭. গুরুত্বপূর্ণ যাত্রা

1. **প্রথম ব্যবহার:** খোলা → অনুমতির ব্যাখ্যা → Allow → skeleton → লাইব্রেরি। না বললে: ব্যাখ্যা, আবার চেষ্টা, বা একটা ফাইল খোলা।
2. **গতকালের মুভি:** খোলা → বড় Continue কার্ড → এক চাপে প্লেয়ার → "Resumed at 42:10 · Start over"।
3. **Dual-audio ভিডিও:** প্লেয়ার → Audio → ভাষা বাছা → পছন্দ মনে থাকে (R1)।
4. **সাবটাইটেল যোগ:** Subtitles → Load from file → delay ঠিক করা → Appearance।
5. **ফাইল ম্যানেজার থেকে:** Open with → প্লেয়ার → মিল থাকলে resume ও ফোল্ডার queue → Back-এ আগের অ্যাপে।
6. **চলে না এমন ফাইল:** Media3 ব্যর্থ → libmpv নিজে চেষ্টা → তাও না হলে বার্তা, Details, Next file।
7. **গান শুনতে শুনতে ভিডিও খোঁজা (R3):** Now playing → Back → mini player → Videos; ভিডিও চালালে গান থামে (দুটো একসাথে নয়)।

## ৮. প্রযুক্তিগত ঝুঁকি ও স্থাপত্য-নির্ভরতা

1. **ব্যবহারকারীর ডেটা আর cache আলাদা রাখতে হবে।** `omniplay.db` শুধু cache, তাই ভাঙলে ফেলে দেওয়া যায়। প্লেলিস্ট ও favourites হারানো চলবে না: আলাদা `userdata.db`, `exportSchema = true`, আসল migration, migration টেস্ট।
2. **MediaStore id স্থায়ী নয়।** ফাইল সরালে বা নতুন করে index হলে বদলায়। প্লেলিস্টে id-র সাথে নাম, সাইজ, দৈর্ঘ্য রাখা দরকার, যাতে আবার মেলানো যায়।
3. **Queue ও resume-এর হিসাব এখন `PlayerActivity`-তে।** মিউজিক activity ছাড়া চলবে, তাই এগুলো service-স্তরের controller-এ সরাতে হবে। এটা সবচেয়ে বড় refactor; README-র "Why there is no MediaController" ও invariant মেনে।
4. **libmpv শুধু একটা ফাইল করে চেনে** (`MpvSessionPlayer`-এর playlist-এ শুধু বর্তমান ফাইল)। queue পর্দা দুই engine-এ একই আচরণ করতে `PlaybackEngine`-এ queue API লাগবে।
5. **সিস্টেম equaliser libmpv-র শব্দে লাগবে কিনা জানা নেই।** আগে ছোট পরীক্ষা; অনেক ফোনে panel-ই নেই।
6. **Android 17 পেছনের অডিওতে কড়া** ([behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17)): সব অ্যাপের জন্য foreground service লাগে। আমাদের service আছে, কিন্তু Android 17-এ চালিয়ে দেখা হয়নি।
7. **বড় পর্দায় orientation অনুরোধ উপেক্ষা হয়** (targetSdk 36+)। ঘোরানোর বোতাম tablet-এ কাজ না-ও করতে পারে।
8. **Android 14 আংশিক অনুমতি** ([docs](https://developer.android.com/about/versions/14/changes/partial-photo-video-access)): এখন আলাদা সামলানো নেই; "Select videos" বাছলে অনুমতি সাময়িক থাকে।
9. **Performance:** থাম্বনেইলের রং থেকে আভা প্রতি কার্ডে নয়, শুধু বড় কার্ডে, একবার হিসাব করে cache। blur `RenderEffect` API 31+; পুরোনো ফোনে সাধারণ gradient।
10. **`LibraryScreen.kt` (~১১৮০ লাইন) আর `PlayerScreen.kt` (~৮৬০ লাইন):** নতুন নকশার আগে আচরণ না বদলে ভাগ করা।
11. **APK আকার:** release ৩৩.৬ MB (`plan.md` Q3)। ফন্ট বা ছবি যোগ করা হবে না।
12. **একটাই টেস্ট ফোন।** প্রতিটা ধাপের যাচাই সীমিত থাকবে।

## ৯. Roadmap

| ধাপ | বিষয় | মূল কাজ | শেষ হওয়ার শর্ত |
|---|---|---|---|
| **R0** | যা আছে তা যাচাই | `plan.md`-র `[~]` কাজ, V1, বাংলা ডিভাইসে দেখা | ফোনে যাচাই, README হালনাগাদ |
| **R1** | Cinematic নতুন রূপ | থিম ও কম্পোনেন্ট, ফাইল ভাগ, লাইব্রেরি ও প্লেয়ার, সব অবস্থা, আংশিক অনুমতি, mini player, সেটিংস বিভাগ, প্রবেশযোগ্যতা, placeholder ট্যাব সরানো | আগের কোনো আচরণ ভাঙেনি; TalkBack ও বড় ফন্টে ব্যবহারযোগ্য |
| **R2** | আপনার লাইব্রেরি | `userdata.db`, favourites, প্লেলিস্ট, history, queue পর্দা, multi-select | migration টেস্ট পাস |
| **R3** | মিউজিক | playback controller, অডিও স্ক্যান, now playing, lyrics, equaliser | activity ছাড়া queue ঠিক চলে |
| **R4** | গভীর প্লেব্যাক | অডিও delay, সাবটাইটেল auto-load, gesture সাজানো, tablet, Baseline Profile | — |
| **R5** | ঐচ্ছিক | vault, widget; নেটওয়ার্ক শুধু আলাদা সিদ্ধান্তে | — |

R1 আগে, কারণ পরে যোগ হওয়া প্রতিটা পর্দা একই কম্পোনেন্ট ব্যবহার করবে। R3 R2-র পরে, কারণ মিউজিকের queue ও প্লেলিস্ট ওই ভিত্তির ওপর।

## ১০. আপনার সিদ্ধান্ত দরকার

| # | প্রশ্ন | আমার সুপারিশ |
|---|---|---|
| D1 | নকশার দিক (রং, amber accent, বিন্যাস) ঠিক আছে? | অনুমোদন |
| D2 | কোন ধাপ পর্যন্ত বাস্তবায়ন? | আগে R0 + R1 |
| D3 | অ্যাপে কখনো INTERNET অনুমতি আসবে? | না |
| D4 | গানে Back = mini player (ভিডিওতে আগের মতো)? | হ্যাঁ |
| D5 | ডিফল্ট থিম Cinematic dark; wallpaper রং ঐচ্ছিক (এখন উল্টো: dynamic colour ডিফল্ট)? | হ্যাঁ |
| D6 | R3 পর্যন্ত Music ট্যাব লুকানো? | হ্যাঁ |
| D7 | Private vault আদৌ? | আপাতত না |

## ১১. মালিকের সিদ্ধান্ত ও শর্ত (২০২৬-১২-২২)

- **D1** Cinematic Dark ও amber অনুমোদিত; বাস্তব ডিভাইসে বাংলা typography, contrast, TalkBack, touch target যাচাই করতে হবে।
- **D2** R0 তারপর R1। R0-র ফোন-যাচাইয়ের ফল রিপোর্ট করে থামা; R1 শুরুর আগে আবার অনুমোদন। R1 ছোট ছোট PR-এ।
- **D3** INTERNET অনুমতি কখনো যোগ হবে না। তাই §৪-এর network stream আর প্রোটোটাইপের "Open network stream" পর্দা বাতিল।
- **D4** গানে Back = mini player, R3-তে। R1-এর ভিডিও-অডিও mini player আলাদা আচরণ।
- **D5** Cinematic Dark ডিফল্ট; Light ও System থাকবে; Dynamic colour ঐচ্ছিক, ডিফল্টে বন্ধ।
- **D6** Music ট্যাব R3 পর্যন্ত লুকানো; কোনো placeholder নয়।
- **D7** Private vault বাদ; কোনো কোড বা ডেটাবেস নয়।
- অনুমতি ছাড়া কোনো বিদ্যমান ফিচার বা আচরণ বাদ যাবে না। বড় structural পরিবর্তনের আগে কারণ, ঝুঁকি, migration/test পরিকল্পনা জানাতে হবে।
