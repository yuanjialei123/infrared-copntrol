# Room
-keep class com.irremotelab.app.data.entity.** { *; }
-keep class com.irremotelab.app.data.dao.** { *; }
-keep class com.irremotelab.app.data.database.** { *; }

# Gson DTOs used by importers
-keep class com.irremotelab.app.importer.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

# ConsumerIrManager is a framework API
-dontwarn android.hardware.ConsumerIrManager
