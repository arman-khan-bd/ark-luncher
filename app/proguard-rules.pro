# Keep Room & Hilt generated classes intact when minifying
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep AndroidManifest-declared entry points, services, and receivers
-keep class com.ak.launcher.AkLauncherApp { *; }
-keep class com.ak.launcher.MainActivity { *; }
-keep class com.ak.launcher.feature.keyboard.ime.AkInputMethodService { *; }
-keep class com.ak.launcher.feature.notifications.AkNotificationListener { *; }
-keep class com.ak.launcher.core.system.AkAccessibilityService { *; }
-keep class com.ak.launcher.core.system.BootCompletedReceiver { *; }

# Keep Hilt EntryPoints accessed from Services and BroadcastReceivers
-keep @dagger.hilt.EntryPoint interface * { *; }

# Coroutines optimization safety
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
