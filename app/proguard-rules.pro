# Targeted R8 rules for LinkPad.

# Optional compile-only annotation references from Jsoup / JVM libraries
-dontwarn org.jspecify.**
-dontwarn javax.annotation.**

# Preserve Room database implementation and schema entities against aggressive R8 full mode
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.linkpad.data.local.LinkPadDatabase_Impl { *; }
-keep class com.example.linkpad.data.local.LinkNoteEntity { *; }
-keep class com.example.linkpad.data.local.CollectionEntity { *; }

# Preserve kotlinx.serialization models, generated $serializer, and Companion classes
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature
-keep,includedescriptorclasses class com.example.linkpad.data.model.ChecklistItem** { *; }
-keep,includedescriptorclasses class com.example.linkpad.data.model.AttachmentMeta** { *; }
-keep,includedescriptorclasses class com.example.linkpad.data.backup.BackupPayload** { *; }
-keep,includedescriptorclasses class com.example.linkpad.data.backup.BackupCollection** { *; }
-keep,includedescriptorclasses class com.example.linkpad.data.backup.BackupLink** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
