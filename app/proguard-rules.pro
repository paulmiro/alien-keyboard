# kotlinx.serialization (layout model)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class de.paulmiro.alienkeyboard.core.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
