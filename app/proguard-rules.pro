# WorkManager's Room WorkDatabase_Impl is instantiated reflectively via Class.forName().newInstance().
# Under R8 full mode, room-runtime 2.6.x's `-keep class * extends androidx.room.RoomDatabase`
# omits the constructor, stripping WorkDatabase_Impl.<init>() and crashing on startup.
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}

# Keep Glance ActionCallbacks instantiated via reflection by Glance AppWidget
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Keep Glance widget classes & receiver
-keep class com.currency.widget.widget.** { *; }

# Keep WorkManager CoroutineWorker instantiated via reflection
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
