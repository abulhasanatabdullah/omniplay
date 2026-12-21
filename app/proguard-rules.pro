# R8 is on for release builds (minify + resource shrinking). No extra keep rules are needed:
#  - libmpv: its AAR ships `-keep class dev.jdtech.mpv.MPVLib { *; }`, which covers the JNI natives
#    and the methods the native code calls back (event, eventProperty, eventEndFile, logMessage).
#  - Media3 FFmpeg decoder: its AAR keeps the native methods and the growOutputBuffer callback.
#  - Room, Media3, Compose and Kotlin coroutines ship their own consumer rules.
# Add a rule here only after a release build is seen to break, with a comment saying why.
