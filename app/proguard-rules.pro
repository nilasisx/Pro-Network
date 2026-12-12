# ProGuard / R8 rules for Pro Network
-keepattributes Signature
-keepattributes *Annotation*

# Keep Parcelable / Service classes referenced by Android system
-keep class com.theastramind.pronetwork.service.** { *; }
