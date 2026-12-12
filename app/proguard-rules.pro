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

# Preserve source file & line numbers for Play Console stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Keep Firestore & app data models for reflection-based deserialization (toObject / @Keep)
-keep class com.example.data.** { *; }
-keep @androidx.annotation.Keep class * { *; }
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }

# Keep Jetpack Credential Manager & Google Identity Services entry points
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep MainActivity Razorpay PaymentResultWithDataListener callbacks
-keep class com.example.MainActivity {
    public void onPaymentSuccess(...);
    public void onPaymentError(...);
}

# Razorpay Android Standard Checkout SDK keep rules
-dontwarn com.razorpay.**
-keep class com.razorpay.** {*;}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclasseswithmembers class * {
    public void onPayment*(...);
}

# Suppress harmless warnings for optional JVM/server-side classes referenced by OkHttp/gRPC
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

