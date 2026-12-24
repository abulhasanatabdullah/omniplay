# Baseline Profile (R4.9)

অ্যাপের যে কোড প্রায় সবসময় লাগে তার একটা তালিকা। ফোন এই তালিকা দেখে কোডটা আগেই তৈরি (compile) করে রাখে, তাই প্রথম দিকে অ্যাপ দ্রুত খোলে ও মসৃণ চলে। তালিকা দুটো, দুটোই repo-তে রাখা:

| ফাইল | কাজ |
|---|---|
| `app/src/release/generated/baselineProfiles/baseline-prof.txt` | কোন কোড আগে compile হবে |
| `app/src/release/generated/baselineProfiles/startup-prof.txt` | APK-র ভেতরে খোলার সময়ের কোড একসাথে সাজানো |

এগুলো হাতে লেখা বা বদলানো হয় না, নিচের কমান্ড বানায়। শুধু release build-এ লাগে; debug build-এ কোনো বদল নেই।

**কখন কাজে লাগে:** Play Store ছাড়া হাতে দেওয়া APK-তে তালিকাটা ইনস্টলের সাথে সাথেই কাজ করে না। সাধারণত ফোন রাতে চার্জে থাকা অবস্থায় নিজে অ্যাপ optimize করার পর লাভ আসে।

## কীভাবে তৈরি

- `:baselineprofile` module: তালিকা বানানো (`BaselineProfileGenerator`) ও মাপা (`ProfileBenchmark`)। এর কিছু APK-তে যায় না, CI-ও এটা build করে না।
- পথটা (journey): ঠান্ডা অবস্থা থেকে খোলা, ভিডিওর ঘর scroll, Folders ও Playlists, একটা ভিডিও চালানো, Music, একটা গান, Now playing।
- এর জন্য `app/build.gradle.kts`-এ দুটো build type: `nonMinifiedRelease` (তালিকা বানাতে) ও `benchmarkRelease` (মাপতে)। দুটোই debug চাবিতে সই হয় আর id `com.abdullah.omniplay.benchmark`, তাই মালিকের ইনস্টল করা অ্যাপ কখনো এতে বদলায় না।
- এই দুটো build type সাধারণত `androidx.baselineprofile` plugin নিজে বানায়। সংস্করণ 1.5.0-তে সেটা KSP 2.3.6-এর সাথে ভাঙে (`Illegal char <?> ... provider(?)`), তাই `:app`-এ শুধু plugin-টার `consumer` অংশ আছে, আর build type দুটো নিজেদের লেখা।

## আবার বানানো

**কখন:** পর্দা বড়ভাবে বদলালে (নতুন tab, খোলার পথ বা লাইব্রেরির ঘর নতুন করে লেখা), Compose বা Media3 বড় সংস্করণে গেলে, আর বিতরণের আগে যদি শেষবারের পর এমন কিছু হয়ে থাকে। ছোট PR-এ দরকার নেই। তালিকা পুরোনো হলে অ্যাপ ভাঙে না; যে নাম আর নেই সেটা বাদ যায়, শুধু লাভ কমে।

**কীভাবে:** Android 13+ (API 33+) এমুলেটর লাগে, ভাষা ইংরেজি (পরীক্ষা বোতামের লেখা ধরে চলে)। প্রায় ৮ মিনিট। **কমান্ডের আগে ফোন খুলে রাখুন, আর `ANDROID_SERIAL` দিন:** এটা না দিলে Gradle লাগানো সব ফোন ও এমুলেটরে পরীক্ষাটা চালাবে।

Git Bash-এ, repo-র মূল ফোল্ডার থেকে (`emulator-5596`-এর জায়গায় নিজের এমুলেটরের নাম):

```bash
scripts/make-profile-media.sh emulator-5596
```

```bash
ANDROID_SERIAL=emulator-5596 ./gradlew :app:generateReleaseBaselineProfile
```

প্রথমটা ৬০টা ছোট ভিডিও ও ৩০টা গান বানিয়ে এমুলেটরে রাখে (ffmpeg লাগে)। দ্বিতীয়টা ওপরের দুটো ফাইল নতুন করে লেখে; সেগুলো commit করুন। পরীক্ষা কোনো লেখা বা বোতাম না পেলে থেমে যায়, আর কোনটা পায়নি তা জানায়।

## মাপা

```bash
ANDROID_SERIAL=emulator-5596 ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

@@RESULTS@@
