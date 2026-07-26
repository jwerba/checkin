# Add project specific ProGuard rules here.
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep stack traces useful in crash reports from a minified release build.
-keepattributes SourceFile,LineNumberTable

# WorkManager's default WorkerFactory instantiates Workers reflectively by
# class name (read back from its persisted work database), so our Worker
# subclass and its (Context, WorkerParameters) constructor must survive
# shrinking/obfuscation. Room, Hilt/Dagger, AndroidX Preference, WorkManager
# itself, and the material-calendar-view custom view (kept automatically by
# AGP because it's referenced by tag name in a layout) all ship their own
# consumer ProGuard rules and don't need manual rules here.
-keep class com.jwerba.checkin.DetectionWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# SettingsActivity's category fragments are only referenced by fully
# qualified class name in pref_headers.xml (app:fragment="..."), resolved
# at runtime via FragmentFactory/Class.forName — R8 can't see that string as
# a class reference, so without this they get stripped (confirmed by an
# actual ClassNotFoundException crash when opening any settings category in
# a minified build).
-keep class com.jwerba.checkin.activities.SettingsActivity$*Fragment {
    public <init>();
}
