# R8-Regeln für die Release-Version. Bibliotheken (Compose, Room, WorkManager, Firebase, UnifiedPush, kotlinx.serialization)
# bringen ihre eigenen Regeln mit; hier steht nur, was darüber hinaus nötig ist.

# Zeilennummern für lesbare Absturzberichte (mit mapping.txt zurückübersetzen), Dateinamen verbergen
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod

# kotlinx.serialization: Serializer der eigenen Datenklassen (Dto, Anfragen/Antworten) werden per Companion gesucht
-keepclassmembers class de.nicgeon.couplesapp.** {
    *** Companion;
}
-keepclasseswithmembers class de.nicgeon.couplesapp.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class de.nicgeon.couplesapp.**$$serializer { *; }

# Ktor / OkHttp / Coroutines: optionale Klassen, die es auf Android nicht gibt
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.naming.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepclassmembers class io.ktor.** { volatile <fields>; }
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# Room-Datenbank und WorkManager-Worker werden per Reflection erzeugt
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Glance: Schnelltasten der Widgets (ActionCallback) werden per Reflection über den Klassennamen erzeugt
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
