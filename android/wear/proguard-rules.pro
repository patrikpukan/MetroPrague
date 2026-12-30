# GlanceWearWidgetManager reads this annotation at runtime and tracks widgets by class name.
-keepattributes RuntimeVisibleAnnotations
-keep @interface androidx.glance.wear.AssociateWithGlanceWearWidget { *; }
-keep @androidx.glance.wear.AssociateWithGlanceWearWidget class *
-keep class * extends androidx.glance.wear.GlanceWearWidget { <init>(...); }
