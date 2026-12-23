# WorkManager's database is created by reflection (pulled in by ML Kit).
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# ML Kit discovers its components by reflection; keep their no-arg constructors.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.mlkit.**.internal.*Registrar { <init>(); }
