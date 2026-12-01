# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-sourcefileattribute SourceFile

# Opt-in obfuscation (doc/specs/r8-opt-in-obfuscation.md). R8 runs on release and play builds, but nothing is
# shrunk or optimized and every class keeps its name and members, EXCEPT classes in a package named `obfuscated`
# (any module may put code there to make it harder to read in a decompiled APK). Much of the app and its libraries
# use reflection (ObdMetrics codecs by class name, Jackson, @XmlPreference, Gson, Google APIs), so whole-app
# shrinking would need keep rules for each; this keeps the APK behaving exactly as an unminified one.
-dontshrink
-dontoptimize
-keep class !**.obfuscated.**, ** { *; }
-keepattributes *
# Libraries reference desktop/test JVM classes Android lacks (Swing/AWT, JUnit, javax.mail, java.beans: 211 on
# 2026-12-01). Nothing is removed, so those references are exactly as in an unminified APK.
-dontwarn **
