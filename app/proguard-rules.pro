# Jetpack Glance ActionCallback zero-argument constructor keep rule
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
