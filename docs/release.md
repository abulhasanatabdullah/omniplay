# Release APK (Play Store ছাড়া)

এখন release মানে **একটাই সই করা APK**, মালিকের নিজের জন্য আর যাদের হাতে তিনি দেন। Play Store নয় (AAB, privacy policy, Data safety ইত্যাদি এই ধাপে নেই)। এই ফাইলে আছে কীভাবে বানাতে হয়, সই করার চাবি কীভাবে রাখতে হয়, আর সংস্করণ-সংখ্যার নিয়ম।

## বানানো

```powershell
.\gradlew.bat :app:assembleRelease
```

ফল: `app/build/outputs/apk/release/`। R8 (minify) ও resource shrinking চালু। `keystore.properties` না থাকলে ফল `app-release-unsigned.apk` — এটা ফোনে ইনস্টল হয় না, কিন্তু CI আর অন্য মেশিনে build ভাঙে না।

## সই করার চাবি (keystore): এটা শুধু মালিক বানাবেন

চাবি নিজের মেশিনে একবারই বানাতে হয়। **চাবি আর তার পাসওয়ার্ড কখনো repository-তে, chat-এ বা কোনো AI-কে দেবেন না, আর হারাবেন না:** হারালে একই অ্যাপের আপডেট আর আগের APK-র ওপর ইনস্টল হবে না।

একবার চালানোর কমান্ড (নিজের নাম/জায়গা বসিয়ে; পাসওয়ার্ড কমান্ড নিজেই চাইবে):

```powershell
keytool -genkeypair -v -keystore "$HOME\omniplay-release.jks" -alias omniplay -keyalg RSA -keysize 4096 -validity 10000
```

`.jks` ফাইলটা repository-র **বাইরে** রাখাই ভালো (যেমন `C:\Users\<আপনি>\omniplay-release.jks`) আর একটা নিরাপদ জায়গায় ব্যাকআপ রাখুন।

তারপর repository-র মূল ফোল্ডারে `keystore.properties` নামে একটা ফাইল বানান। এটা `.gitignore`-এ আছে, commit হয় না:

```properties
# placeholder — নিজের মান বসান
storeFile=C:/Users/YOUR_NAME/omniplay-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=omniplay
keyPassword=YOUR_KEY_PASSWORD
```

`storeFile` পূর্ণ পথ হতে পারে, বা repository-র মূল ফোল্ডার থেকে আপেক্ষিক পথ। চারটা key-ই লাগে, একটা বাদ গেলে build পরিষ্কার বার্তা দিয়ে থামে। ফাইলটা থাকলে `assembleRelease` নিজে থেকেই সই করে (`app-release.apk`)।

## শুধু নিজের পরীক্ষার জন্য: debug চাবিতে সই

`-PsignReleaseWithDebugKey=true` দিলে release build debug চাবিতে সই হয়, ফলে `adb install -r` দিয়ে বিদ্যমান debug অ্যাপের ওপর ইনস্টল করে minify-করা build ফোনে দেখা যায়:

```powershell
.\gradlew.bat :app:assembleRelease -PsignReleaseWithDebugKey=true
```

এটা ডিফল্টে বন্ধ, আর **এই APK কাউকে দেওয়া যাবে না**। `keystore.properties` থাকলে ওটাই জেতে।

## সংস্করণের নিয়ম

- `versionName` = সেমান্টিক সংস্করণ (`MAJOR.MINOR.PATCH`, যেমন `0.1.0`): নতুন সুবিধা এলে MINOR, শুধু ভুল ঠিক হলে PATCH।
- `versionCode` = পূর্ণসংখ্যা, **প্রতিটা বিতরণ করা APK-র জন্য একটা করে বাড়ে**, কখনো কমে না, আর একই সংখ্যা দুবার ব্যবহার হয় না। ছোট সংখ্যার APK বড় সংখ্যার ওপর ইনস্টল হয় না।
- দুটোই `app/build.gradle.kts`-এ। বিতরণের আগে বাড়ান; সাধারণ কাজের PR-এ বদলাবেন না।
- অ্যাপের Settings → "Check for updates" ব্রাউজারে [omniplay-releases-এর সর্বশেষ release](https://github.com/abulhasanatabdullah/omniplay-releases/releases/latest) খোলে। তাই বিতরণ করা প্রতিটা APK সেখানে সাধারণ release হিসেবে দিন; draft বা pre-release ওই ঠিকানায় দেখা যায় না। অ্যাপ নিজে কিছু যাচাই বা ডাউনলোড করে না (`INTERNET` অনুমতি নেই)।

## বিতরণের আগে যা এখনো বাকি

- [x] `licences_contact` স্ট্রিং: সোর্স চাওয়ার যোগাযোগ `ahabdullah508@gmail.com` (`res/values/strings.xml` ও `res/values-bn/strings.xml`)।
- [ ] keystore বানানো ও সই করা APK (ওপরে)।
- [x] অ্যাপের ভেতরে লাইসেন্স স্ক্রিন (Settings → About); সোর্স অনুরোধে দেওয়া হয় (FFmpeg ও mpv LGPL; দেখুন `docs/libmpv.md` "যা এখনও বাকি")।
- [x] ABI সিদ্ধান্ত (মালিক, ২০২৬-১২-২১): `abiFilters` **ব্যবহার হবে না**। APK-তে সব ABI থাকে, যাতে পুরোনো 32-bit ফোনেও অ্যাপ ইনস্টল হয়। libmpv শুধু arm64-তে আছে, তাই অন্য ABI-র ফোনে শুধু Media3 চলে (যে ফাইল Media3 চালাতে পারে না, যেমন WMV, সেখানে চলবে না)।
