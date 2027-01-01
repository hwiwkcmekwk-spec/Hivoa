# Preserve debugging line numbers and metadata
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod

# sing-box / gomobile native JNI bridge (CRITICAL for both official SagerNet and temporary libbox)
-keep class go.** { *; }
-keep interface go.** { *; }
-keep class io.nekohasekai.libbox.** { *; }
-keep interface io.nekohasekai.libbox.** { *; }
-dontwarn io.nekohasekai.libbox.**
-dontwarn go.**

# Keep VPN service, config builder, state models, and data models
-keep class com.example.vpn.** { *; }
-keep class com.example.model.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.HivaVpnWidgetProvider { *; }

# Keep OkHttp / Okio rules clean under R8
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ZXing QR generator
-keep class com.google.zxing.qrcode.** { *; }
-keep class com.google.zxing.common.** { *; }
-keep class com.google.zxing.BarcodeFormat { *; }
-keep class com.google.zxing.EncodeHintType { *; }

# ProfileInstaller
-keep class androidx.profileinstaller.** { *; }
