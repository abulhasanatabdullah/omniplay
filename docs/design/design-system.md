# OmniPlay ডিজাইন সিস্টেম — Cinematic Dark

দেখার জন্য: [prototype/index.html#system](prototype/index.html#system) · [শট](screens/10-design-system.png)

## ধারণা

অন্ধকার ঘরে প্রজেক্টরের আলো। পটভূমি শান্ত নীলচে-কালো, একটাই উষ্ণ রং (amber) বলে দেয় কোনটা চালু, কোনটা চাপবেন, কতদূর দেখেছেন। একমাত্র সাজসজ্জা: বড় Continue কার্ডের পেছনে থাম্বনেইলের রঙের আভা।

## রং

| Token | Dark | Light | Material 3 role |
|---|---|---|---|
| bg | `#0B0D12` | `#F7F5F1` | background, surface |
| surface | `#13161E` | `#FFFFFF` | surfaceContainer |
| surface2 | `#1C202B` | `#EEEAE3` | surfaceContainerHigh |
| line | `#2B3040` | `#D8D3C9` | outlineVariant |
| text | `#F2EFE9` | `#191B22` | onSurface |
| muted | `#A6AAB8` | `#575B68` | onSurfaceVariant |
| accent | `#F2B35A` | `#855000` | primary |
| on-accent | `#231500` | `#FFFFFF` | onPrimary |
| info | `#86BDD0` | `#1F5F74` | secondary |
| error | `#F28B82` | `#B3261E` | error |
| ok | `#86C9A2` | `#21663F` | — |

মাপা contrast (WCAG): dark text/bg 16.9, muted/surface2 7.0, accent/bg 10.5; light text/bg 15.8, muted/surface2 5.7, accent/bg 6.1। সব ৪.৫-এর উপরে। `line` শুধু সাজানোর বিভাজক; যে নিয়ন্ত্রণের সীমানা দেখা জরুরি সেখানে `muted` ব্যবহার হবে।

## থিম কৌশল

- **ডিফল্ট:** Cinematic dark। বিকল্প: Light, System।
- **প্লেয়ার সবসময় অন্ধকার** (এখনও তাই)।
- Dynamic colour (Android 12+) ঐচ্ছিক সুইচ। এখন লাইব্রেরিতে ডিফল্টে চালু, ফলে অ্যাপের নিজস্ব চেহারা থাকে না।
- True black (OLED) ঐচ্ছিক: `bg = #000000`।

## টাইপোগ্রাফি

সিস্টেম ফন্ট (Roboto, Noto Sans Bengali)। ফন্ট bundle করা হবে না: APK হালকা থাকে, বাংলা যুক্তাক্ষর সিস্টেমই সামলায়।

| স্তর | sp / line | ওজন |
|---|---|---|
| Headline | 28 / 36 | 700 |
| Title | 22 / 28 | 700 |
| Section | 16 / 24 | 600 |
| Body | 14 / 20 (বাংলায় 22) | 400 |
| Label | 12 / 16 | 500 |

সময় ও সংখ্যায় tabular figures। বাংলায় negative letter-spacing নয়।

## ফাঁকা জায়গা ও আকার

- ধাপ: 4, 8, 12, 16, 24, 32 dp
- পর্দার কিনারা: 16 dp; grid-এর ফাঁক 10 dp; কলাম ন্যূনতম 150 dp
- কোণা: 8 (ছোট থাম্ব), 14 (কার্ড), 22 (sheet, বড় কার্ড), পূর্ণ গোল (চিপ, বোতাম)
- স্পর্শ-লক্ষ্য ন্যূনতম 48 dp (প্রোটোটাইপে ৪৪ px; অ্যাপে 48)

## বিন্যাস

| প্রস্থ | নেভিগেশন | ভিডিও grid |
|---|---|---|
| < 600 dp | নিচের বার | 2 |
| 600–839 dp | rail | 3–4 |
| ≥ 840 dp | rail + list-detail | 4+ |

## কম্পোনেন্ট

| কম্পোনেন্ট | নিয়ম |
|---|---|
| Video card | 16:9, নিচে ডানে সময়, তলায় 3dp progress; নাম ২ লাইন |
| Continue hero | একটাই; আভা শুধু এখানে |
| Row | ন্যূনতম 58dp; চলমান আইটেমের নাম amber |
| Mini player | নেভিগেশনের ঠিক উপরে; উপরে চাপলে পূর্ণ পর্দা |
| Bottom sheet | লাইব্রেরির কাজ |
| Side panel | landscape প্লেয়ারের বাছাই (320dp); ভিডিও দেখা যায়। portrait-এ sheet |
| Dialog | শুধু নাম লেখা ও ফিরিয়ে আনা যায় না এমন কাজ |
| Buttons | Primary (এক পর্দায় একটা), Secondary (outline), Text |
| Empty/error state | আইকন, কী হয়েছে, এক লাইন কী করবেন, বোতাম |

## নিয়ন্ত্রণের অবস্থা

| অবস্থা | চেহারা |
|---|---|
| সাধারণ | text রং |
| সক্রিয় (sleep, A-B, shuffle, favourite) | accent; শুধু রং নয়, TalkBack-এ state বলা হবে |
| নিষ্ক্রিয় | ৩৫% স্বচ্ছ, চাপা যায় না |
| চাপা | Material ripple |
| Volume boost > 100% | accent meter |

## আইকন

Material Symbols **Rounded** (অ্যাপে এখন `material-icons-extended`-এর Rounded — সেটাই থাকবে)। 22–24dp; প্লেয়ারের মাঝের বোতাম 34dp। প্রোটোটাইপের আইকন হাতে আঁকা বিকল্প, চূড়ান্ত নয়।

## Motion

| কোথায় | সময় | ধরন |
|---|---|---|
| প্লেয়ারের নিয়ন্ত্রণ | 150ms | fade |
| Side panel / sheet | 250ms | slide, emphasized decelerate |
| কার্ড → প্লেয়ার | 300ms | fade-through (surface থাকায় shared element নয়) |
| Gesture HUD | সাথে সাথে, 700ms পরে মিলায় (এখনকার মতো) |
| নিয়ন্ত্রণ নিজে লুকায় | 3.5s (এখনকার মতো); TalkBack চালু থাকলে লুকাবে না |

"Remove animations" চালু থাকলে slide ও skeleton-এর ওঠানামা বন্ধ।

## লেখা

- বোতাম কাজের নাম বলে: "Allow access to videos", "Scan again"।
- error বার্তা: কী হলো, তারপর কী করা যায়।
- সব লেখা `strings.xml`-এ, ইংরেজি ও বাংলা দুটোই।
