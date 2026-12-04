# AURA release rules. Room, Hilt, Media3 and Coil ship their own consumer rules.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# Media3 session service is created by name from the manifest.
-keep class com.aura.player.player.PlaybackService { *; }

# Room entities / DAOs (reflection-free, but keep names stable for migrations).
-keep class com.aura.player.data.db.** { *; }

-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
