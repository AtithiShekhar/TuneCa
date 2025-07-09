## Add project specific ProGuard rules here.
## You can control the set of applied configuration files using the
## proguardFiles setting in build.gradle.
##
## For more details, see
##   http://developer.android.com/guide/developing/tools/proguard.html
#
## If your project uses WebView with JS, uncomment the following
## and specify the fully qualified class name to the JavaScript interface
## class:
##-keepclassmembers class fqcn.of.javascript.interface.for.webview {
##   public *;
##}
#
## Uncomment this to preserve the line number information for
## debugging stack traces.
##-keepattributes SourceFile,LineNumberTable
#
## If you keep the line number information, uncomment this to
## hide the original source file name.
##-renamesourcefileattribute SourceFile
#
## ==================== KOTLIN & COROUTINES ====================
#-keep class kotlin.** { *; }
#-keep class kotlinx.coroutines.** { *; }
#-dontwarn kotlinx.coroutines.**
#
## ==================== ANDROIDX & COMPOSE ====================
#-keep class androidx.** { *; }
#-keep class androidx.compose.** { *; }
#-dontwarn androidx.compose.**
#
## Lifecycle
#-keep class * implements androidx.lifecycle.LifecycleObserver
#-keep class * extends androidx.lifecycle.ViewModel
#-keepclassmembers class * extends androidx.lifecycle.ViewModel {
#    <init>(...);
#}
#
## Navigation
#-keep class androidx.navigation.** { *; }
#-keep class androidx.navigation.compose.** { *; }
## ==================== FIREBASE ====================
#-keep class com.google.firebase.** { *; }
#-keep class com.google.android.gms.** { *; }
#-dontwarn com.google.firebase.**
#-dontwarn com.google.android.gms.**
#
## Firebase Auth
#-keep class com.google.firebase.auth.** { *; }
#-keep class com.google.android.gms.auth.** { *; }
#
## Firebase Database
#-keep class com.google.firebase.database.** { *; }
#-keep class * extends com.google.firebase.database.GenericTypeIndicator
#
## Firebase Firestore
#-keep class com.google.firebase.firestore.** { *; }
#-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
#
## ==================== NETWORKING ====================
## OkHttp
#-keep class okhttp3.** { *; }
#-keep interface okhttp3.** { *; }
#-dontwarn okhttp3.**
#-dontwarn okio.**
#
## Retrofit
#-keep class retrofit2.** { *; }
#-keepattributes Signature
#-keepattributes Exceptions
#-keepattributes *Annotation*
#-keepclasseswithmembers class * {
#    @retrofit2.http.* <methods>;
#}
#
## Gson
#-keep class com.google.gson.** { *; }
#-keep class * implements com.google.gson.TypeAdapterFactory
#-keep class * implements com.google.gson.JsonSerializer
#-keep class * implements com.google.gson.JsonDeserializer
#-keepattributes Signature
#-keepattributes *Annotation*
#
## ==================== JACKSON ====================
#-keep class com.fasterxml.jackson.** { *; }
#-keep class * extends com.fasterxml.jackson.databind.JsonDeserializer
#-keep class * extends com.fasterxml.jackson.databind.JsonSerializer
#-keepattributes *Annotation*,EnclosingMethod,Signature
#-keepnames class com.fasterxml.jackson.** { *; }
#
## ==================== MEDIA & EXOPLAYER ====================
## ExoPlayer (Media3)
#-keep class androidx.media3.** { *; }
#-keep class com.google.android.exoplayer2.** { *; }
#-dontwarn androidx.media3.**
#-dontwarn com.google.android.exoplayer2.**
#
## Media
#-keep class androidx.media.** { *; }
#-keep class android.support.v4.media.** { *; }
#
## ==================== NEWPIPE EXTRACTOR ====================
#-keep class org.schabi.newpipe.** { *; }
#-keep class org.mozilla.javascript.** { *; }
#-dontwarn org.schabi.newpipe.**
#-dontwarn org.mozilla.javascript.**
#
## ==================== JSOUP ====================
#-keep class org.jsoup.** { *; }
#-keeppackagenames org.jsoup.nodes
#
## ==================== COIL ====================
#-keep class coil.** { *; }
#-keep interface coil.** { *; }
#
## ==================== WORK MANAGER ====================
#-keep class androidx.work.** { *; }
#-keep class * extends androidx.work.Worker
#-keep class * extends androidx.work.InputMerger
#-keep class * extends androidx.work.ListenableWorker
#-keepclassmembers class * extends androidx.work.ListenableWorker {
#    public <init>(android.content.Context,androidx.work.WorkerParameters);
#}
#
## ==================== YOUR APP CLASSES ====================
## Keep your main application class
#-keep class com.datawaves.musicapp.** { *; }
#
## Keep data classes and model classes
#-keep class * {
#    @kotlinx.serialization.Serializable *;
#}
#
## Keep classes with @Keep annotation
#-keep @androidx.annotation.Keep class * {*;}
#-keepclassmembers class * {
#    @androidx.annotation.Keep *;
#}
#
## ==================== SERIALIZATION ====================
#-keepattributes *Annotation*, InnerClasses
#-dontnote kotlinx.serialization.AnnotationsKt
#-dontnote kotlinx.serialization.SerializationKt
#
#-keep,includedescriptorclasses class com.datawaves.musicapp.**$$serializer { *; }
#-keepclassmembers class com.datawaves.musicapp.** {
#    *** Companion;
#}
#-keepclasseswithmembers class com.datawaves.musicapp.** {
#    kotlinx.serialization.KSerializer serializer(...);
#}
#
## ==================== GENERAL RULES ====================
## Keep native methods
#-keepclasseswithmembernames class * {
#    native <methods>;
#}
#
## Keep enums
#-keepclassmembers enum * {
#    public static **[] values();
#    public static ** valueOf(java.lang.String);
#}
#
## Keep Parcelable classes
#-keep class * implements android.os.Parcelable {
#    public static final android.os.Parcelable$Creator *;
#}
#
## Keep Serializable classes
#-keepclassmembers class * implements java.io.Serializable {
#    static final long serialVersionUID;
#    private static final java.io.ObjectStreamField[] serialPersistentFields;
#    private void writeObject(java.io.ObjectOutputStream);
#    private void readObject(java.io.ObjectInputStream);
#    java.lang.Object writeReplace();
#    java.lang.Object readResolve();
#}
#
## Remove logging in release builds
#-assumenosideeffects class android.util.Log {
#    public static boolean isLoggable(java.lang.String, int);
#    public static int v(...);
#    public static int i(...);
#    public static int w(...);
#    public static int d(...);
#    public static int e(...);
#}
## Missing rules generated by R8
#-dontwarn java.beans.ConstructorProperties
#-dontwarn java.beans.Transient
#-dontwarn org.jspecify.annotations.NullMarked