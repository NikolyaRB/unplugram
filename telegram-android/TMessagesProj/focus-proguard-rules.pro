# Keep the offline regression runner's reflective entry points, while allowing
# R8 to optimize their bodies and the rest of the rendering pipeline.
-keep,allowoptimization class org.telegram.messenger.focus.** { *; }
-keep,allowoptimization class org.telegram.ui.Focus.** { *; }
-keep,allowoptimization class org.telegram.ui.ActionBar.** { *; }
-keep,allowoptimization class org.telegram.ui.LaunchActivity { *; }
-keep,allowoptimization class org.telegram.ui.ChatActivity { *; }
-keep,allowoptimization class org.telegram.ui.ChatActivity$ChatActivityAdapter { *; }
-keep,allowoptimization class org.telegram.ui.MainTabsLayout { *; }
-keep,allowoptimization class org.telegram.ui.Components.glass.GlassTabView { *; }
-keep,allowoptimization class org.telegram.ui.Components.glass.GlassTabView$* { *; }
-keep,allowoptimization class org.telegram.messenger.UserConfig { *; }
-keep,allowoptimization class org.telegram.messenger.MessagesController { *; }
-keep,allowoptimization class org.telegram.messenger.MessageObject { *; }
-keep,allowoptimization class org.telegram.messenger.LiteMode { *; }
-keep,allowoptimization class org.telegram.messenger.BuildVars { *; }
-keep,allowoptimization class org.telegram.messenger.BuildConfig { *; }
-keep,allowoptimization class org.telegram.messenger.NotificationsController {
    public static androidx.core.app.Person$Builder loadRoundAvatar(long, java.io.File, androidx.core.app.Person$Builder);
}
-keep,allowoptimization class androidx.core.app.Person { *; }
-keep,allowoptimization class androidx.core.app.Person$Builder { *; }
-keepclassmembers,allowoptimization class androidx.core.graphics.drawable.IconCompat {
    public android.graphics.Bitmap getBitmap();
}
-keep,allowoptimization class org.telegram.utils.glass.GlassEngine { *; }
-keep,allowoptimization class org.telegram.utils.glass.GlassSettings { *; }
-keepclassmembers,allowoptimization class androidx.recyclerview.widget.RecyclerView {
    public void scrollToPosition(int);
    public void smoothScrollBy(int, int);
}
