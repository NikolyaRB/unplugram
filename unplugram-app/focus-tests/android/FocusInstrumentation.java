package org.focusgram.smoke;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ScrollView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.view.WindowManager;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Offline emulator checks against the actual APK. No account login and no send-button clicks. */
public final class FocusInstrumentation extends Instrumentation {
    private int checks;
    private Activity activity;
    private Object layout;
    private Context context;
    private boolean purposeCold;
    private boolean iconOnly;
    private boolean perfOnly;
    private boolean staticGlass;
    private boolean layerCards;
    private boolean flatSurfaces;
    private boolean chatPerf;
    private boolean splashFrames;
    private boolean regressionPerf;
    private String themeCheck;
    private int screenshots;
    private static final String ROOT = "org.telegram.";

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        purposeCold = args != null && "true".equals(args.getString("purposeCold"));
        iconOnly = args != null && "true".equals(args.getString("iconOnly"));
        perfOnly = args != null && "true".equals(args.getString("perfOnly"));
        staticGlass = args != null && "true".equals(args.getString("staticGlass"));
        layerCards = args != null && "true".equals(args.getString("layerCards"));
        flatSurfaces = args != null && "true".equals(args.getString("flatSurfaces"));
        chatPerf = args != null && "true".equals(args.getString("chatPerf"));
        splashFrames = args != null && "true".equals(args.getString("splashFrames"));
        regressionPerf = args != null && "true".equals(args.getString("regressionPerf"));
        themeCheck = args == null ? null : args.getString("themeCheck");
        start();
    }
    private Class<?> type(String name) throws Exception { return Class.forName(ROOT + name); }
    private static Class<?> boxed(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == boolean.class) return Boolean.class;
        return type;
    }
    private static boolean fits(Class<?>[] types, Object[] args) {
        if (types.length != args.length) return false;
        for (int i = 0; i < args.length; i++) {
            if (args[i] != null && !boxed(types[i]).isInstance(args[i])) return false;
        }
        return true;
    }
    private Object call(Object target, String name, Object... args) throws Exception {
        Class<?> type = target instanceof Class ? (Class<?>) target : target.getClass();
        for (Method method : type.getMethods()) {
            if (method.getName().equals(name) && fits(method.getParameterTypes(), args)) {
                return method.invoke(target instanceof Class ? null : target, args);
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }
    private Object make(String name, Object... args) throws Exception {
        for (Constructor<?> constructor : type(name).getConstructors()) {
            if (fits(constructor.getParameterTypes(), args)) return constructor.newInstance(args);
        }
        throw new NoSuchMethodException(name + " constructor");
    }
    private void equal(Object expected, Object actual) {
        checks++;
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private interface Action { void run() throws Exception; }
    private void ui(Action action) throws Exception {
        Throwable[] error = new Throwable[1];
        runOnMainSync(() -> { try { action.run(); } catch (Throwable e) { error[0] = e; } });
        if (error[0] != null) throw new RuntimeException(error[0]);
    }
    private Object store(int account) throws Exception { return call(type("messenger.focus.FocusStore"), "forAccount", account); }
    private void fixtureChat(Object controller, long id, boolean channel, String title) throws Exception {
        Object chat = make(channel ? "tgnet.TLRPC$TL_channel" : "tgnet.TLRPC$TL_chat");
        chat.getClass().getField("id").setLong(chat, id);
        chat.getClass().getField("title").set(chat, title);
        if (channel) chat.getClass().getField("broadcast").setBoolean(chat, true);
        call(controller, "putChat", chat, false);
    }
    private void storage() throws Exception {
        for (int account = 0; account < 2; account++) {
            Object config = call(type("messenger.UserConfig"), "getInstance", account);
            equal(false, call(config, "isClientActivated")); // refuse to modify a real signed-in account
            context.getSharedPreferences("focus_v1_" + account + "_0", 0).edit().clear().commit();
            Object history = history(account);
            call(history, "clearHistory");
            call(history, "close");
        }
        Object controller = call(type("messenger.MessagesController"), "getInstance", 0);
        fixtureChat(controller, 91001L, true, "Наука и новости");
        fixtureChat(controller, 91002L, true, "STANIZLAVSKY — ФОРМУЛА ДЛИННОГО ЗАГОЛОВКА");
        fixtureChat(controller, 91003L, false, "Учебная группа");
        Object store = store(0);
        call(store, "setChannelMinutes", 1);
        String day = (String) call(type("messenger.focus.FocusPolicy"), "dayKey", System.currentTimeMillis(), java.util.TimeZone.getDefault());
        call(store, "addUsage", -91001L, day, 35_000L);
        call(store, "addUsage", -91002L, day, 25_000L);
        call(store, "addUsage", -91003L, day, 90_000L);
        equal(60_000L, call(store, "channelUsed", System.currentTimeMillis()));
        equal("CHANNEL_BUDGET", call(store, "reason", -91002L).toString());
        equal("NONE", call(store, "reason", -91003L).toString());
        equal("NONE", call(store, "reason", 91004L).toString());
        call(store, "openTemporarily", -91001L);
        equal("NONE", call(store, "reason", -91001L).toString());
        equal("CHANNEL_BUDGET", call(store, "reason", -91002L).toString());
        context.getSharedPreferences("focus_v1_0_0", 0).edit()
                .putLong("temporary_wall_-91001", System.currentTimeMillis() - 300_001)
                .putLong("temporary_elapsed_-91001", SystemClock.elapsedRealtime() - 300_001).commit();
        equal("CHANNEL_BUDGET", call(store, "reason", -91001L).toString());
        call(store, "setControlsEnabled", false);
        equal("NONE", call(store, "reason", -91002L).toString());
        call(store, "setControlsEnabled", true);
        call(store, "setChannelMinutes", 0);
        call(store, "setChannelMinutes", 1);
        equal(60_000L, call(store(0), "channelUsed", System.currentTimeMillis()));
        equal(0, call(store(1), "channelMinutes"));
        for (long id = 92001; id <= 92002; id++) {
            Object user = make("tgnet.TLRPC$TL_user");
            user.getClass().getField("id").setLong(user, id);
            user.getClass().getField("first_name").set(user, id == 92001 ? "Анна" : "Дима");
            call(controller, "putUser", user, false);
            call(store, "addFriend", id, id == 92001 ? "Анна" : "Дима");
        }
        Map<Long, String> messages = new LinkedHashMap<>();
        messages.put(92001L, "Аня, сейчас отдыхаю от ленты. Если срочно — позвони.");
        messages.put(92002L, "");
        String oldText = "Сейчас у меня пауза. Отвечу позже.";
        context.getSharedPreferences("focus_v1_0_0", 0).edit().putString("share_message", oldText).commit();
        equal(java.util.Collections.singletonList(oldText), call(store, "messageTemplates", ""));
        call(store, "saveMessageTemplates", java.util.Arrays.asList(oldText, "Напиши, если срочно"), messages);
        equal(java.util.Arrays.asList(oldText, "Напиши, если срочно"), call(store, "messageTemplates", ""));
        equal(messages.get(92001L), call(store(0), "friendMessage", 92001L));
        equal("", call(store(0), "friendMessage", 92002L));
        equal(0, ((Map<?, ?>) call(store(1), "friends")).size());
    }
    private Object show(String name, Object... args) throws Exception {
        Object fragment = make("ui.Focus." + name, args);
        ui(() -> {
            Object params = make("ui.ActionBar.INavigationLayout$NavigationParams", fragment);
            call(params, "setNoAnimation", true);
            equal(true, call(layout, "presentFragment", params));
        });
        SystemClock.sleep(1000);
        return fragment;
    }
    private void screenshot(String name) throws Exception {
        SystemClock.sleep(350); // allow the rendered frame to catch up with main-thread edits
        Bitmap bitmap = getUiAutomation().takeScreenshot();
        if (bitmap == null) throw new AssertionError("No screenshot: " + name);
        File directory = new File(context.getExternalFilesDir(null), "focus-smoke");
        directory.mkdirs();
        try (FileOutputStream stream = new FileOutputStream(new File(directory, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
        bitmap.recycle();
        screenshots++;
    }

    private View purposeView(String tag) throws Exception {
        java.lang.reflect.Field singleton = type("ui.Focus.FocusEntryGate").getDeclaredField("instance");
        singleton.setAccessible(true);
        Object gate = singleton.get(null);
        java.lang.reflect.Field cover = gate.getClass().getDeclaredField("cover");
        cover.setAccessible(true);
        View root = (View) cover.get(gate);
        return root == null ? null : root.findViewWithTag(tag);
    }
    private Object history(int account) throws Exception {
        return call(type("messenger.focus.FocusHistory"), "forAccount", account);
    }
    private long historyCount(int account) throws Exception {
        Object history = history(account);
        try { return (Long) call(history, "count"); } finally { call(history, "close"); }
    }
    private void present(Object fragment) throws Exception {
        ui(() -> {
            Object params = make("ui.ActionBar.INavigationLayout$NavigationParams", fragment);
            call(params, "setNoAnimation", true);
            equal(true, call(layout, "presentFragment", params));
        });
        SystemClock.sleep(1200);
    }
    private ScrollView scrollOf(View view) {
        if (view instanceof ScrollView) return (ScrollView) view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            ScrollView found = scrollOf(((ViewGroup) view).getChildAt(i)); if (found != null) return found;
        }
        return null;
    }
    private void notificationIconChecks() throws Exception {
        if (android.os.Build.VERSION.SDK_INT < 28) return;
        File file = new File(context.getCacheDir(), "eclipse-test-notification-avatar.png");
        Class<?> builderClass = Class.forName("androidx.core.app.Person$Builder");
        for (int size : new int[] {32, 1024}) {
            Bitmap source = Bitmap.createBitmap(size, size * 3 / 4, Bitmap.Config.ARGB_8888);
            source.eraseColor(android.graphics.Color.WHITE);
            try (FileOutputStream stream = new FileOutputStream(file)) { source.compress(Bitmap.CompressFormat.PNG, 100, stream); }
            source.recycle();
            Object builder = builderClass.getConstructor().newInstance();
            equal(builder, call(type("messenger.NotificationsController"), "loadRoundAvatar", 92001L, file, builder));
            Bitmap icon = (Bitmap) call(call(call(builder, "build"), "getIcon"), "getBitmap");
            equal(false, icon.getConfig() == Bitmap.Config.HARDWARE);
            int limit = Math.max(1, (int) Math.ceil(64 * context.getResources().getDisplayMetrics().density));
            equal(true, icon.getWidth() <= limit && icon.getHeight() <= limit);
            equal(Math.min(size, limit), icon.getWidth());
            equal(true, Math.abs(icon.getHeight() - icon.getWidth() * .75f) <= 1);
            equal(0, android.graphics.Color.alpha(icon.getPixel(0, 0)));
            equal(255, android.graphics.Color.alpha(icon.getPixel(icon.getWidth() / 2, icon.getHeight() / 2)));
            icon.recycle();
        }
        Object empty = builderClass.getConstructor().newInstance();
        equal(empty, call(type("messenger.NotificationsController"), "loadRoundAvatar", 92001L, null, empty));
        equal(null, call(call(empty, "build"), "getIcon"));
        file.delete();
    }
    private void renderingChecks() throws Exception {
        ui(() -> {
            equal(false, (context.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0);
            Object lite = type("messenger.LiteMode");
            int blur = type("messenger.LiteMode").getField("FLAG_CHAT_BLUR").getInt(null);
            int liquid = type("messenger.LiteMode").getField("FLAG_LIQUID_GLASS").getInt(null);
            int autoplay = type("messenger.LiteMode").getField("FLAG_AUTOPLAY_VIDEOS").getInt(null);
            android.content.SharedPreferences prefs = (android.content.SharedPreferences) call(type("messenger.MessagesController"), "getGlobalMainSettings");
            // Restore the exact effects remembered before 0.7.1, preserving unrelated flags.
            prefs.edit().putBoolean("eclipse_scroll_migrated", true).putBoolean("eclipse_smooth_scroll", true)
                    .remove("eclipse_glass_restored").putInt("eclipse_saved_scroll_effects", blur | liquid)
                    .putInt("lite_mode6", autoplay).commit();
            call(lite, "loadPreference");
            equal(blur | liquid | autoplay, call(lite, "getValue", true));
            equal(true, prefs.getBoolean("eclipse_glass_restored", false));
            equal(false, prefs.getBoolean("eclipse_smooth_scroll", true));
            // Migration must never override a later explicit choice.
            call(lite, "setAllFlags", autoplay);
            call(lite, "loadPreference");
            equal(autoplay, call(lite, "getValue", true));
            // An effects choice made in 0.7.1 also takes priority over remembered flags.
            prefs.edit().remove("eclipse_glass_restored").putBoolean("eclipse_smooth_scroll", false)
                    .putInt("lite_mode6", blur | autoplay).commit();
            call(lite, "loadPreference");
            equal(blur | autoplay, call(lite, "getValue", true));
            // Fresh installations retain Telegram's effects settings without a forced reduction.
            prefs.edit().remove("eclipse_scroll_migrated").remove("eclipse_glass_restored")
                    .putInt("lite_mode6", blur | liquid | autoplay).commit();
            call(lite, "loadPreference");
            equal(blur | liquid | autoplay, call(lite, "getValue", true));
            call(lite, "setAllFlags", blur | autoplay);
        });
        for (int night : new int[] {android.content.res.Configuration.UI_MODE_NIGHT_NO, android.content.res.Configuration.UI_MODE_NIGHT_YES}) {
            android.content.res.Configuration configuration = new android.content.res.Configuration(context.getResources().getConfiguration());
            configuration.uiMode = (configuration.uiMode & ~android.content.res.Configuration.UI_MODE_NIGHT_MASK) | night;
            Context configured = context.createConfigurationContext(configuration);
            int start = context.getResources().getIdentifier("Theme.TMessages.Start", "style", context.getPackageName());
            Context themed = new android.view.ContextThemeWrapper(configured, start);
            int attr = android.os.Build.VERSION.SDK_INT >= 31 ? android.R.attr.windowSplashScreenAnimatedIcon : android.R.attr.windowBackground;
            android.content.res.TypedArray styles = themed.obtainStyledAttributes(new int[] {attr});
            android.graphics.drawable.Drawable drawable = styles.getDrawable(0); styles.recycle();
            equal(true, drawable != null);
            Bitmap bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888);
            drawable.setBounds(0, 0, 288, 288); drawable.draw(new android.graphics.Canvas(bitmap));
            boolean dark = night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            int backgroundColor = dark ? 0x191B20 : 0x0480B7;
            int background = 0, mark = 0, outline = 0;
            for (int y = 0; y < 288; y++) for (int x = 0; x < 288; x++) {
                int pixel = bitmap.getPixel(x, y);
                if (android.graphics.Color.alpha(pixel) < 200) continue;
                int rgb = pixel & 0x00FFFFFF;
                if (rgb == backgroundColor) background++;
                if (rgb == 0xF3ECDC) mark++;
                if (rgb == 0x55BCDF) outline++;
            }
            equal(true, background > 100);
            equal(true, mark > 100);
            if (dark) equal(true, outline > 50);
            try (FileOutputStream stream = new FileOutputStream(new File(context.getExternalFilesDir(null), "eclipse-start-" + night + ".png"))) { bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream); }
            bitmap.recycle();
        }
    }
    private Object scenario(String id, String scope, boolean manual, boolean scheduled, int start, int end, int mask, Map<Long, String> chosen) throws Exception {
        Object kind = Enum.valueOf((Class) type("messenger.focus.FocusScenario$Scope"), scope);
        return make("messenger.focus.FocusScenario", id, "Мой " + id, kind, true, manual, scheduled, start, end, mask, 0L, chosen);
    }
    private void scenarioChecks() throws Exception {
        Object store = store(0);
        equal(0, ((java.util.List<?>) call(store, "scenarios")).size());
        Object list = show("FocusScenariosActivity", 0);
        screenshot("21-scenarios-empty");
        Object editor = show("FocusScenarioEditActivity", 0, null);
        screenshot("22-scenario-new");
        ui(() -> {
            View root = (View) call(editor, "getFragmentView");
            EditText name = root.findViewWithTag("eclipse-scenario-name");
            equal("", name.getText().toString());
            name.setText("Мой вечер");
        });
        recreate();
        ui(() -> {
            View root = (View) call(editor, "getFragmentView");
            EditText name = root.findViewWithTag("eclipse-scenario-name");
            equal("Мой вечер", name.getText().toString());
            root.findViewWithTag("eclipse-scenario-save").performClick();
        });
        SystemClock.sleep(700);
        java.util.List<?> rows = (java.util.List<?>) call(store, "scenarios");
        equal(1, rows.size());
        Object created = rows.get(0);
        equal("Мой вечер", created.getClass().getField("name").get(created));
        equal(false, call(created, "active", System.currentTimeMillis(), java.util.TimeZone.getDefault()));
        Bundle liveArgs = new Bundle(); liveArgs.putLong("user_id", 92001L);
        present(make("ui.ChatActivity", liveArgs));
        ui(() -> call(store, "saveScenario", call(created, "start")));
        SystemClock.sleep(1400);
        ui(() -> equal(true, activity.getWindow().getDecorView().findViewWithTag("eclipse-focus-cover") != null));
        screenshot("26-live-scenario-block");
        ui(() -> call(store, "saveScenario", call(created, "stop", System.currentTimeMillis(), java.util.TimeZone.getDefault())));
        SystemClock.sleep(1400);
        ui(() -> equal(null, activity.getWindow().getDecorView().findViewWithTag("eclipse-focus-cover")));
        ui(() -> call(store, "saveScenario", call(created, "start")));
        equal("SCENARIO", call(store, "reason", 92001L).toString());
        equal("SCENARIO", call(store, "reason", -91003L).toString());
        equal("SCENARIO", call(store, "reason", -91001L).toString());
        equal(0, ((java.util.List<?>) call(store(1), "scenarios")).size());
        show("FocusScenariosActivity", 0); screenshot("23-scenario-active");
        android.os.Bundle chat = new android.os.Bundle(); chat.putLong("user_id", 92001L);
        show("FocusBlockedActivity", 0, 92001L, chat); screenshot("24-scenario-blocked");
        ui(() -> call(store, "openTemporarily", 92001L));
        equal("NONE", call(store, "reason", 92001L).toString());
        equal("SCENARIO", call(store, "reason", -91003L).toString());
        ui(() -> {
            context.getSharedPreferences("focus_v1_0_0", 0).edit().putLong("temporary_wall_92001", System.currentTimeMillis() - 300001)
                .putLong("temporary_elapsed_92001", SystemClock.elapsedRealtime() - 300001).commit();
            call(store, "setControlsEnabled", false);
        });
        equal("NONE", call(store, "reason", -91001L).toString());
        ui(() -> { call(store, "setControlsEnabled", true); call(store, "saveScenario", call(created, "stop", System.currentTimeMillis(), java.util.TimeZone.getDefault())); });
        equal("NONE", call(store, "reason", 92001L).toString());
        java.util.Calendar clock = java.util.Calendar.getInstance(); int minute = clock.get(java.util.Calendar.HOUR_OF_DAY) * 60 + clock.get(java.util.Calendar.MINUTE);
        Object channels = scenario("channels", "CHANNELS", false, true, (minute + 1439) % 1440, (minute + 10) % 1440, 127, new LinkedHashMap<>());
        ui(() -> call(store, "saveScenario", channels));
        equal("SCENARIO", call(store, "reason", -91001L).toString());
        equal("NONE", call(store, "reason", 92001L).toString());
        Map<Long, String> selection = new LinkedHashMap<>(); selection.put(92002L, "Дима");
        Object selected = scenario("selected", "SELECTED", true, false, 0, 0, 0, selection);
        ui(() -> call(store, "saveScenario", selected));
        equal("SCENARIO", call(store, "reason", 92002L).toString());
        equal("NONE", call(store, "reason", 92001L).toString());
        ui(() -> call(store, "saveScenario", call(channels, "stop", System.currentTimeMillis(), java.util.TimeZone.getDefault())));
        equal("CHANNEL_BUDGET", call(store, "reason", -91001L).toString());
        Object rename = show("FocusScenarioEditActivity", 0, "channels");
        ui(() -> scrollOf((View) call(rename, "getFragmentView")).smoothScrollTo(0, 450));
        SystemClock.sleep(500); screenshot("27-scenario-schedule");
        ui(() -> {
            View root = (View) call(rename, "getFragmentView");
            ((EditText) root.findViewWithTag("eclipse-scenario-name")).setText("Новое название");
            root.findViewWithTag("eclipse-scenario-save").performClick();
        });
        SystemClock.sleep(500);
        equal("CHANNEL_BUDGET", call(store, "reason", -91001L).toString());
        ui(() -> call(store, "saveScenario", call(created, "start")));
        ui(() -> call(store, "saveScenario", call(created, "stop", System.currentTimeMillis(), java.util.TimeZone.getDefault())));
        equal("SCENARIO", call(store, "reason", 92002L).toString());
        String createdId = (String) created.getClass().getField("id").get(created);
        ui(() -> { call(store, "deleteScenario", createdId); call(store, "deleteScenario", "channels"); call(store, "saveScenario", call(selected, "stop", System.currentTimeMillis(), java.util.TimeZone.getDefault())); });
        equal(1, ((java.util.List<?>) call(store(0), "scenarios")).size());
        equal("NONE", call(store, "reason", 92002L).toString());
        Object editSelected = show("FocusScenarioEditActivity", 0, "selected");
        screenshot("25-scenario-selected-editor");
        Object mixedEditor = show("FocusScenarioEditActivity", 0, null);
        ui(() -> {
            View root = (View) call(mixedEditor, "getFragmentView");
            ((EditText) root.findViewWithTag("eclipse-scenario-name")).setText("Каналы и важные чаты");
            ((android.widget.RadioGroup) field(mixedEditor, "scope")).check(4);
            Map<Long, String> extra = (Map<Long, String>) field(mixedEditor, "dialogs");
            extra.put(92002L, "Дима"); extra.put(-91003L, "Учебная группа");
            Method render = mixedEditor.getClass().getDeclaredMethod("renderSelected");
            render.setAccessible(true); render.invoke(mixedEditor);
            equal(View.VISIBLE, ((View) field(mixedEditor, "selected")).getVisibility());
        });
        screenshot("28-scenario-channels-chats");
        recreate();
        ui(() -> {
            equal(4, ((android.widget.RadioGroup) field(mixedEditor, "scope")).getCheckedRadioButtonId());
            equal(2, ((Map<?, ?>) field(mixedEditor, "dialogs")).size());
        });
        ui(() -> ((View) call(mixedEditor, "getFragmentView")).findViewWithTag("eclipse-scenario-save").performClick());
        SystemClock.sleep(500);
        Object mixed = null;
        for (Object row : (java.util.List<?>) call(store, "scenarios")) {
            if ("Каналы и важные чаты".equals(row.getClass().getField("name").get(row))) mixed = row;
        }
        equal(true, mixed != null);
        final Object mixedRow = mixed;
        equal("CHANNELS_AND_SELECTED", field(mixedRow, "scope").toString());
        equal(false, call(mixedRow, "active", System.currentTimeMillis(), java.util.TimeZone.getDefault()));
        ui(() -> call(store, "saveScenario", call(mixedRow, "start")));
        equal("SCENARIO", call(store, "reason", -91001L).toString());
        equal("SCENARIO", call(store, "reason", -91002L).toString());
        equal("SCENARIO", call(store, "reason", -91003L).toString());
        equal("SCENARIO", call(store, "reason", 92002L).toString());
        equal("NONE", call(store, "reason", 92001L).toString());
        ui(() -> fixtureChat(call(type("messenger.MessagesController"), "getInstance", 0), 91004L, true, "Новый канал"));
        equal("SCENARIO", call(store, "reason", -91004L).toString());
        equal("NONE", call(store(1), "reason", 92002L).toString());
        ui(() -> call(store, "openTemporarily", 92002L));
        equal("NONE", call(store, "reason", 92002L).toString());
        equal("SCENARIO", call(store, "reason", -91003L).toString());
        ui(() -> {
            call(store, "deleteScenario", "selected");
            call(store, "saveScenario", call(mixedRow, "stop", System.currentTimeMillis(), java.util.TimeZone.getDefault()));
        });
        equal("NONE", call(store, "reason", -91003L).toString());
        equal("CHANNEL_BUDGET", call(store, "reason", -91001L).toString());
        equal(1, ((java.util.List<?>) call(store, "scenarios")).size());
        Object mixedReopened = show("FocusScenarioEditActivity", 0, field(mixedRow, "id"));
        ui(() -> {
            equal(4, ((android.widget.RadioGroup) field(mixedReopened, "scope")).getCheckedRadioButtonId());
            equal(2, ((Map<?, ?>) field(mixedReopened, "dialogs")).size());
        });
        screenshot("29-scenario-channels-chats-saved");
        show("FocusScenariosActivity", 0);
    }
    private String shellText(String command) throws Exception {
        try (java.io.InputStream input = new android.os.ParcelFileDescriptor.AutoCloseInputStream(getUiAutomation().executeShellCommand(command));
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int n; while ((n = input.read(buffer)) != -1) bytes.write(buffer, 0, n);
            return bytes.toString("UTF-8");
        }
    }
    private String chatPerformance() throws Exception {
        StringBuilder report = new StringBuilder();
        Object lite = type("messenger.LiteMode");
        int previous = (Integer) call(lite, "getValue", true);
        int blur = type("messenger.LiteMode").getField("FLAG_CHAT_BLUR").getInt(null);
        int liquid = type("messenger.LiteMode").getField("FLAG_LIQUID_GLASS").getInt(null);
        int saver = (Integer) call(lite, "getPowerSaverLevel");
        ui(() -> { call(store(0), "setControlsEnabled", false); call(lite, "setPowerSaverLevel", 0); });
        try {
            for (boolean channel : new boolean[] {false, true}) for (int mode = 0; mode < (regressionPerf ? 4 : 2); mode++) {
                final int variant = mode;
                boolean glass = regressionPerf || mode == 0;
                final int flags = glass ? (previous | blur) & ~liquid : previous & ~blur & ~liquid;
                ui(() -> {
                    call(lite, "setAllFlags", flags); call(type("utils.glass.GlassEngine"), "getCurrentGlassSettings");
                    if (regressionPerf) {
                        Object theme = call(type("ui.ActionBar.Theme"), "getTheme", variant < 2 ? "Focus" : "Night");
                        call(type("ui.ActionBar.Theme"), "applyTheme", theme);
                        call(store(0), "setControlsEnabled", true); call(store(0), "setChannelMinutes", 0);
                        call(store(0), "save", channel ? -91002L : 92001L, "Тест прокрутки", make("messenger.focus.FocusRule", true, 60, false, 0, 0, 127));
                    }
                });
                Bundle args = new Bundle(); args.putLong(channel ? "chat_id" : "user_id", channel ? 91002L : 92001L);
                Object chat = make("ui.ChatActivity", args); present(chat);
                if (regressionPerf && variant % 2 == 0) ui(() -> call(field(chat, "focusSession"), "pause"));
                ui(() -> {
                    ArrayList<Object> messages = (ArrayList<Object>) chat.getClass().getField("messages").get(chat);
                    messages.clear();
                    for (int i = 0; i < 300; i++) {
                        Object message = make("tgnet.TLRPC$TL_message");
                        Object peer = make(channel ? "tgnet.TLRPC$TL_peerChannel" : "tgnet.TLRPC$TL_peerUser");
                        peer.getClass().getField(channel ? "channel_id" : "user_id").setLong(peer, channel ? 91002L : 92001L);
                        message.getClass().getField("id").setInt(message, 10000 - i);
                        message.getClass().getField("date").setInt(message, (int) (System.currentTimeMillis() / 1000) - i * 60);
                        message.getClass().getField("peer_id").set(message, peer);
                        message.getClass().getField("from_id").set(message, peer);
                        message.getClass().getField("dialog_id").setLong(message, channel ? -91002L : 92001L);
                        message.getClass().getField("flags").setInt(message, 256);
                        message.getClass().getField("post").setBoolean(message, channel);
                        message.getClass().getField("message").set(message, "Запись " + (i + 1) + ". Проверка прокрутки Eclipse.\nСпокойное чтение переписки: текст, переносы строк и разная длина сообщений. "
                            + (i % 3 == 0 ? "Дополнительный абзац для проверки переноса длинного текста на несколько строк без загрузки фотографий и видео." : "Короткое сообщение."));
                        Object item = make("messenger.MessageObject", 0, message, true, false);
                        java.lang.reflect.Field stable = item.getClass().getField("stableId");
                        if (stable.getType() == int.class) stable.setInt(item, 1000 + i); else stable.setLong(item, 1000 + i);
                        messages.add(item);
                    }
                    ((boolean[]) field(chat, "endReached"))[0] = true; ((boolean[]) field(chat, "endReached"))[1] = true;
                    ((boolean[]) field(chat, "cacheEndReached"))[0] = true;
                    java.lang.reflect.Field loading = chat.getClass().getDeclaredField("loading"); loading.setAccessible(true); loading.setBoolean(chat, false);
                    call(field(chat, "chatAdapter"), "notifyDataSetChanged");
                    call(field(chat, "chatListView"), "scrollToPosition", 0);
                });
                SystemClock.sleep(900);
                Object list = field(chat, "chatListView");
                String name = "chat-perf-" + (channel ? "channel" : "private") + (regressionPerf ? (variant < 2 ? "-focus" : "-night") + (variant % 2 == 0 ? "-paused" : "-active") : glass ? "-glass" : "-smooth");
                screenshot(name);
                ui(() -> equal(true, ((ViewGroup) list).getChildCount() > 0));
                shellText("dumpsys gfxinfo org.focusgram.messenger.web reset");
                boolean trace = false; // Measure identical rendering paths without the overhead of ART method tracing.
                if (trace) android.os.Debug.startMethodTracingSampling(new File(context.getExternalFilesDir(null), "focus-scroll-sampling.trace").getAbsolutePath(), 32 * 1024 * 1024, 1000);
                for (int i = 0; i < 36; i++) {
                    final int dy = i % 12 < 6 ? -220 : 220;
                    ui(() -> call(list, "smoothScrollBy", 0, dy)); SystemClock.sleep(90);
                }
                SystemClock.sleep(300);
                if (trace) android.os.Debug.stopMethodTracing();
                String stats = shellText("dumpsys gfxinfo org.focusgram.messenger.web framestats");
                try (FileOutputStream stream = new FileOutputStream(new File(context.getExternalFilesDir(null), name + ".txt"))) { stream.write(stats.getBytes("UTF-8")); }
                report.append(name).append(" messages=300 children=").append(((ViewGroup) list).getChildCount()).append('\n');
            }
        } finally {
            ui(() -> { call(lite, "setAllFlags", previous); call(lite, "setPowerSaverLevel", saver); });
        }
        return report.toString();
    }
    private String performance() throws Exception {
        Object store = store(0);
        ui(() -> call(store, "save", 92001L, "Анна", make("messenger.focus.FocusRule", true, 60, false, 1320, 480, 127)));
        Method ruleLookup = type("messenger.focus.FocusStore").getMethod("rule", long.class);
        for (int i = 0; i < 500; i++) ruleLookup.invoke(store, 92001L);
        final long[] nanos = new long[1];
        ui(() -> {
            long begin = System.nanoTime();
            for (int i = 0; i < 5000; i++) ruleLookup.invoke(store, 92001L);
            nanos[0] = System.nanoTime() - begin;
        });
        try { ui(() -> call(store, "flushUsage")); } catch (Exception absentInBaseline) { }
        java.util.concurrent.atomic.AtomicInteger writes = new java.util.concurrent.atomic.AtomicInteger();
        android.content.SharedPreferences prefs = context.getSharedPreferences("focus_v1_0_0", 0);
        android.content.SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> { if (key != null && key.startsWith("usage_")) writes.incrementAndGet(); };
        prefs.registerOnSharedPreferenceChangeListener(listener);
        String day = (String) call(type("messenger.focus.FocusPolicy"), "dayKey", System.currentTimeMillis(), java.util.TimeZone.getDefault());
        for (int i = 0; i < 20; i++) { ui(() -> call(store, "addUsage", 92001L, day, 1000L)); SystemClock.sleep(30); }
        int beforeFlush = writes.get();
        try { ui(() -> call(store, "flushUsage")); } catch (Exception absentInBaseline) { }
        SystemClock.sleep(400);
        int afterFlush = writes.get(); prefs.unregisterOnSharedPreferenceChangeListener(listener);
        Object dashboard = show("FocusDashboardActivity", 0);
        StringBuilder layerDiagnostic = new StringBuilder();
        ui(() -> {
            ScrollView scroll = scrollOf((View) call(dashboard, "getFragmentView"));
            layerDiagnostic.append(" hardware=").append(scroll.isHardwareAccelerated());
            ViewGroup column = (ViewGroup) scroll.getChildAt(0);
            for (int i = 0; i < column.getChildCount(); i++) {
                View child = column.getChildAt(i);
                layerDiagnostic.append(" card=").append(child.getWidth()).append('x').append(child.getHeight()).append(':').append(child.getLayerType());
            }
        });
        if (staticGlass) ui(() -> {
            java.lang.reflect.Field engine = type("ui.ActionBar.BaseFragment").getDeclaredField("glassEngine");
            engine.setAccessible(true);
            call(engine.get(dashboard), "setRoot", (Object) null);
        });
        if (layerCards) ui(() -> {
            ViewGroup column = (ViewGroup) scrollOf((View) call(dashboard, "getFragmentView")).getChildAt(0);
            for (int i = 0; i < column.getChildCount(); i++) column.getChildAt(i).setLayerType(View.LAYER_TYPE_HARDWARE, null);
        });
        if (flatSurfaces) ui(() -> {
            View root = (View) call(dashboard, "getFragmentView"); root.setBackgroundColor(0xff111720);
            ViewGroup column = (ViewGroup) scrollOf(root).getChildAt(0);
            float density = context.getResources().getDisplayMetrics().density;
            for (int i = 0; i < column.getChildCount(); i++) {
                View frame = column.getChildAt(i);
                if (frame instanceof ViewGroup && ((ViewGroup) frame).getChildCount() > 0) {
                    View child = ((ViewGroup) frame).getChildAt(0);
                    if (child.getBackground() instanceof android.graphics.drawable.GradientDrawable) {
                        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
                        background.setColor(0xff1d2735); background.setCornerRadius(22 * density); background.setStroke((int) density, 0x426e85a4);
                        child.setBackground(background);
                    }
                }
            }
        });
        shellText("dumpsys gfxinfo org.focusgram.messenger.web reset");
        // Same gesture count, same emulator, no login or network.
        for (int i = 0; i < 24; i++) {
            final int direction = i % 2 == 0 ? View.FOCUS_DOWN : View.FOCUS_UP;
            ui(() -> scrollOf((View) call(dashboard, "getFragmentView")).fullScroll(direction)); SystemClock.sleep(80);
        }
        String frames = shellText("dumpsys gfxinfo org.focusgram.messenger.web framestats");
        try (FileOutputStream stream = new FileOutputStream(new File(context.getExternalFilesDir(null), "focus-perf-gfx.txt"))) { stream.write(frames.getBytes("UTF-8")); }
        try {
            type("messenger.focus.FocusScenario");
            screenshot("01-dashboard");
            show("FocusScenariosActivity", 0); screenshot("21-scenarios-empty");
            show("FocusScenarioEditActivity", 0, null); screenshot("22-scenario-new");
        } catch (ClassNotFoundException baseline) { }
        Bundle args = new Bundle(); args.putLong("user_id", 92001L);
        present(make("ui.ChatActivity", args)); SystemClock.sleep(4000);
        Object rule = call(store, "rule", 92001L);
        return "PERF ruleLookups5000Ms=" + nanos[0] / 1000000.0 + " usagePreferenceNotificationsBeforeFlush=" + beforeFlush + " afterFlush=" + afterFlush
            + " debug=" + type("messenger.BuildVars").getField("DEBUG_VERSION").getBoolean(null) + layerDiagnostic + "\n";
    }
    private Object field(Object object, String name) throws Exception {
        java.lang.reflect.Field value = object.getClass().getDeclaredField(name);
        value.setAccessible(true);
        return value.get(object);
    }
    private View openTimeMenu(Object chat) throws Exception {
        ui(() -> {
            equal(null, activity.getWindow().getDecorView().findViewWithTag("eclipse-time-counter"));
        });
        ui(() -> ((View) field(chat, "headerItem")).performClick());
        SystemClock.sleep(600);
        View row = (View) call(field(chat, "focusCounterItem"), "getView");
        if (row == null) throw new AssertionError("Time row missing from overflow menu");
        screenshot("20-time-menu-diagnostic");
        ui(() -> {
            String text = ((TextView) call(row, "getTextView")).getText().toString();
            if (!text.contains("%") || !text.contains(":")) throw new AssertionError("Time menu text: " + text);
            checks++;
        });
        return row;
    }
    private void chatChecks() throws Exception {
        ui(() -> {
            call(store(0), "save", 92001L, "Анна", make("messenger.focus.FocusRule", true, 1, false, 1320, 480, 127));
            call(store(0), "setChannelMinutes", 2);
        });
        Bundle args = new Bundle(); args.putLong("user_id", 92001L);
        Object chat = make("ui.ChatActivity", args);
        present(chat);
        long before = (Long) call(store(0), "used", 92001L, System.currentTimeMillis());
        SystemClock.sleep(3200);
        equal(true, (Long) call(store(0), "used", 92001L, System.currentTimeMillis()) > before + 1000);
        View personalRow = openTimeMenu(chat);
        screenshot("18-personal-time-menu");
        ui(() -> personalRow.performClick());
        SystemClock.sleep(1200);
        screenshot("14-time-details");
        long paused = (Long) call(store(0), "used", 92001L, System.currentTimeMillis());
        SystemClock.sleep(2200);
        equal(paused, call(store(0), "used", 92001L, System.currentTimeMillis()));
        args = new Bundle(); args.putLong("chat_id", 91002L);
        chat = make("ui.ChatActivity", args);
        present(chat);
        SystemClock.sleep(2200);
        screenshot("15-channel-header");
        View channelRow = openTimeMenu(chat);
        screenshot("19-channel-time-menu");
        ui(() -> channelRow.performClick());
        SystemClock.sleep(700);
    }
    private void historyChecks(Intent intent) throws Exception {
        ui(() -> {
            ((EditText) purposeView("focus-purpose-input")).setText("Проверить журнал целей");
            purposeView("focus-purpose-continue").performClick();
            call(store(0), "setPurposeEnabled", false);
        });
        equal(3L, historyCount(0)); // rejected, cancelled and rotation drafts were never saved
        equal(0L, historyCount(1));
        Object journal = history(0);
        call(journal, "add", "=HYPERLINK(\"https://example.test\",\"текст\")");
        call(journal, "close");
        Object screen = show("FocusHistoryActivity", 0);
        screenshot("13-goal-history");
        // Exercise the real document picker, then the actual asynchronous content-URI callback.
        ui(() -> {
            Method choose = screen.getClass().getDeclaredMethod("chooseDestination");
            choose.setAccessible(true);
            choose.invoke(screen);
        });
        SystemClock.sleep(1800);
        screenshot("16-xlsx-document-picker");
        android.view.accessibility.AccessibilityNodeInfo root = getUiAutomation().getRootInActiveWindow();
        java.util.List<android.view.accessibility.AccessibilityNodeInfo> buttons = root.findAccessibilityNodeInfosByViewId("com.google.android.documentsui:id/button1");
        if (buttons.isEmpty()) buttons = root.findAccessibilityNodeInfosByViewId("android:id/button1");
        if (buttons.isEmpty()) buttons = root.findAccessibilityNodeInfosByText("SAVE");
        equal(true, !buttons.isEmpty());
        equal(true, buttons.get(0).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));
        SystemClock.sleep(2500);
        equal(true, activity.hasWindowFocus());
        // Also verify that an export snapshot excludes goals confirmed after opening the picker.
        journal = history(0);
        long cutoff = (Long) call(journal, "lastId");
        call(journal, "add", "Эта запись не входит в предыдущий снимок");
        File exported = new File(context.getExternalFilesDir(null), "focus-smoke/history-snapshot.xlsx");
        try (FileOutputStream output = new FileOutputStream(exported)) { call(journal, "export", output, cutoff); }
        call(journal, "close");
        equal(true, exported.length() > 1000);
        ui(() -> call(store(0), "setPurposeEnabled", true));
        backgroundAndReturn(intent);
        ui(() -> equal(true, gated()));
    }
    private boolean gated() throws Exception { return (Boolean) call(type("ui.Focus.FocusEntryGate"), "blocks", activity); }

    private void backgroundAndReturn(Intent intent) throws Exception {
        ui(() -> activity.moveTaskToBack(true));
        SystemClock.sleep(1200);
        context.startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        SystemClock.sleep(1200);
    }

    private long appUsageMillis() throws Exception {
        long[] millis = new long[1];
        ui(() -> millis[0] = (Long) call(type("messenger.focus.FocusAppUsage"), "todayMillis"));
        return millis[0];
    }

    private void preparedMessagesChecks() throws Exception {
        Map<Long, String> recipient = new LinkedHashMap<>();
        recipient.put(92001L, "Анна");
        Object scenario = scenario("prepared-message-test", "SELECTED", true, false, 0, 0, 0, recipient);
        ui(() -> call(store(0), "saveScenario", scenario));
        Bundle args = new Bundle();
        args.putLong("user_id", 92001L);
        present(make("ui.ChatActivity", args));
        Object blocked = call(layout, "getLastFragment");
        equal(type("ui.Focus.FocusBlockedActivity"), blocked.getClass());
        android.app.AlertDialog[] chooser = new android.app.AlertDialog[1];
        ui(() -> {
            View root = (View) call(blocked, "getFragmentView");
            int resource = context.getResources().getIdentifier("FocusShare", "string", context.getPackageName());
            ArrayList<View> buttons = new ArrayList<>();
            root.findViewsWithText(buttons, context.getString(resource), View.FIND_VIEWS_WITH_TEXT);
            equal(1, buttons.size());
            equal(true, buttons.get(0).performClick());
            chooser[0] = (android.app.AlertDialog) call(blocked, "getVisibleDialog");
            equal(3, chooser[0].getListView().getAdapter().getCount());
            equal("Аня, сейчас отдыхаю от ленты. Если срочно — позвони.", chooser[0].getListView().getAdapter().getItem(0));
        });
        screenshot("05-review-messages");
        ui(() -> {
            android.widget.ListView items = chooser[0].getListView();
            equal(true, items.performItemClick(items.getChildAt(0), 0, items.getAdapter().getItemId(0)));
        });
        screenshot("08-confirm-prepared-message");
        ui(() -> {
            android.app.AlertDialog confirmation = (android.app.AlertDialog) call(blocked, "getVisibleDialog");
            equal(true, confirmation != chooser[0]);
            equal(true, confirmation.getButton(android.app.AlertDialog.BUTTON_POSITIVE).isEnabled());
            confirmation.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();
            call(store(0), "deleteScenario", "prepared-message-test");
        });
    }

    private void appUsageChecks(Intent intent) throws Exception {
        equal("UnpluGram", context.getApplicationInfo().loadLabel(context.getPackageManager()).toString());
        long before = appUsageMillis();
        SystemClock.sleep(1000);
        equal(true, appUsageMillis() >= before + 900);
        ui(() -> activity.moveTaskToBack(true));
        SystemClock.sleep(800);
        long paused = appUsageMillis();
        SystemClock.sleep(1000);
        equal(paused, appUsageMillis());
        context.startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        SystemClock.sleep(1400);
        equal(true, appUsageMillis() > paused);
        equal(true, context.getSharedPreferences("focus_app_usage", 0).getLong("millis", 0) > paused);
    }

    private void recreate() throws Exception {
        ActivityMonitor monitor = addMonitor(ROOT + "ui.LaunchActivity", null, false);
        ui(() -> activity.recreate());
        Activity replacement = waitForMonitorWithTimeout(monitor, 15_000);
        removeMonitor(monitor);
        if (replacement == null) throw new AssertionError("Activity recreation timed out");
        activity = replacement;
        SystemClock.sleep(1200);
        layout = activity.getClass().getField("actionBarLayout").get(activity);
    }

    private void purposeChecks(Intent intent) throws Exception {
        FrameLayout[] mediaWindow = new FrameLayout[1];
        ui(() -> {
            equal(false, gated());
            equal(0L, historyCount(0));
            call(store(0), "setPurposeEnabled", true);
            equal(true, call(store(0), "purposeEnabled"));
            equal(false, call(store(1), "purposeEnabled"));
            equal(false, gated()); // enabling applies on the next actual foreground visit
            FrameLayout media = new FrameLayout(activity);
            media.setBackgroundColor(0xffff0000);
            TextView marker = new TextView(activity);
            marker.setText("Synthetic media window: must be covered by the purpose question");
            media.addView(marker);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams();
            params.width = -1;
            params.height = -1;
            params.type = WindowManager.LayoutParams.LAST_APPLICATION_WINDOW;
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            activity.getWindowManager().addView(media, params);
            mediaWindow[0] = media;
        });
        backgroundAndReturn(intent);
        ui(() -> {
            equal(true, gated());
            equal(true, purposeView("focus-purpose-gate").hasWindowFocus());
            EditText input = (EditText) purposeView("focus-purpose-input");
            Button next = (Button) purposeView("focus-purpose-continue");
            equal("", input.getText().toString());
            equal(false, next.isEnabled());
            input.setText(" \u00a0\u200b ");
            equal(false, next.isEnabled());
            input.setText("");
            equal(false, call(activity, "onBackPressed", false)); // predictive back must not uncover content
        });
        screenshot("09-purpose-empty");
        ui(() -> {
            ((EditText) purposeView("focus-purpose-input")).setText("Ответить по задаче 421");
            equal(true, purposeView("focus-purpose-continue").isEnabled());
        });
        SystemClock.sleep(500);
        ui(() -> {
            android.graphics.Rect visible = new android.graphics.Rect();
            purposeView("focus-purpose-gate").getWindowVisibleDisplayFrame(visible);
            for (String tag : new String[] {"focus-purpose-continue", "focus-purpose-leave"}) {
                View button = purposeView(tag);
                int[] location = new int[2];
                button.getLocationOnScreen(location);
                equal(true, location[1] >= visible.top && location[1] + button.getHeight() <= visible.bottom);
            }
        });
        screenshot("10-purpose-filled");
        ui(() -> {
            purposeView("focus-purpose-continue").performClick();
            activity.getWindowManager().removeView(mediaWindow[0]);
            equal(false, gated());
            for (Object value : context.getSharedPreferences("focus_v1_0_0", 0).getAll().values()) {
                if (value instanceof String && ((String) value).contains("задаче 421")) throw new AssertionError("Purpose was persisted");
            }
            checks++;
        });
        recreate();
        ui(() -> equal(false, gated())); // a rotation after answering does not ask again
        show("FocusDashboardActivity", 0);
        ui(() -> equal(false, gated())); // fragment navigation stays in the same visit
        backgroundAndReturn(intent);
        ui(() -> {
            equal(true, gated());
            equal("", ((EditText) purposeView("focus-purpose-input")).getText().toString());
            ((EditText) purposeView("focus-purpose-input")).setText("Уточнить план");
        });
        recreate();
        ui(() -> {
            equal(true, gated());
            equal("Уточнить план", ((EditText) purposeView("focus-purpose-input")).getText().toString());
        });
        screenshot("11-purpose-after-rotation");
        ui(() -> purposeView("focus-purpose-leave").performClick());
        SystemClock.sleep(1200);
        context.startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        SystemClock.sleep(1200);
        ui(() -> {
            equal(true, gated());
            equal("", ((EditText) purposeView("focus-purpose-input")).getText().toString());
            ((EditText) purposeView("focus-purpose-input")).setText("Ответить другу");
            purposeView("focus-purpose-continue").performClick();
            call(store(0), "setControlsEnabled", false);
        });
        backgroundAndReturn(intent);
        ui(() -> {
            equal(false, gated());
            call(store(0), "setControlsEnabled", true);
            call(store(0), "setPurposeEnabled", false);
        });
        backgroundAndReturn(intent);
        ui(() -> {
            equal(false, gated());
            call(store(0), "setPurposeEnabled", true); // retained for the separate cold-start check
        });
        // Exercise normal Android backgrounding so queued preference writes finish before killing the process.
        backgroundAndReturn(intent);
        ui(() -> equal(true, gated()));
    }
    private void collect(View view, ArrayList<CheckBox> checks) {
        if (view instanceof CheckBox) checks.add((CheckBox) view);
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) collect(((ViewGroup) view).getChildAt(i), checks);
    }

    private void themeLineEndingChecks() throws Exception {
        Class<?> theme = type("ui.ActionBar.Theme");
        int background = theme.getField("key_windowBackgroundWhite").getInt(null);
        int title = theme.getField("key_chats_name").getInt(null);
        int message = theme.getField("key_chats_message").getInt(null);
        int wallpaperOffset = theme.getField("key_wallpaperFileOffset").getInt(null);
        String url = "https://t.me/bg/sample?mode=blur";
        File file = File.createTempFile("theme-line-endings-", ".attheme", context.getCacheDir());
        try {
            for (String lineBreak : new String[] {"\n", "\r\n"}) {
                byte[] header = (String.join(lineBreak, "windowBackgroundWhite=#ff191b20",
                        "chats_name=#fffafaf8", "chats_message=#ffb9bdc5", "WLS=" + url, "WPS") + lineBreak)
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try (FileOutputStream stream = new FileOutputStream(file)) {
                    stream.write(header);
                    stream.write(new byte[] {3, 13, 10, 4});
                }
                String[] wallpaperLink = new String[1];
                android.util.SparseIntArray colors = (android.util.SparseIntArray)
                        call(theme, "getThemeFileValues", file, null, wallpaperLink);
                equal(0xff191b20, colors.get(background));
                equal(0xfffafaf8, colors.get(title));
                equal(0xffb9bdc5, colors.get(message));
                equal(url, wallpaperLink[0]);
                equal(header.length, colors.get(wallpaperOffset, -1));
            }
        } finally {
            file.delete();
        }
    }


    private void verifyEclipseTheme() throws Exception {
        Class<?> theme = type("ui.ActionBar.Theme");
        equal("Focus", call(call(theme, "getActiveTheme"), "getKey"));
        int background = theme.getField("key_windowBackgroundWhite").getInt(null);
        int wallpaper = theme.getField("key_chat_wallpaper").getInt(null);
        equal(0xff191b20, call(theme, "getColor", background));
        equal(0xff0f1114, call(theme, "getColor", wallpaper));
        equal("Focus", context.getSharedPreferences("themeconfig", Context.MODE_PRIVATE).getString("lastDarkTheme", null));
    }

    private void themeChecks() throws Exception {
        if ("startup".equals(themeCheck)) {
            ui(this::verifyEclipseTheme);
            return;
        }
        if (!"select".equals(themeCheck)) {
            throw new IllegalArgumentException("Unknown theme check");
        }
        ui(() -> equal("Night", call(call(type("ui.ActionBar.Theme"), "getActiveTheme"), "getKey")));
        Object dashboard = show("FocusDashboardActivity", 0);
        ui(() -> {
            View root = (View) call(dashboard, "getFragmentView");
            ArrayList<View> matches = new ArrayList<>();
            int title = context.getResources().getIdentifier("FocusPaletteName", "string", context.getPackageName());
            root.findViewsWithText(matches, context.getString(title), View.FIND_VIEWS_WITH_TEXT);
            equal(1, matches.size());
            View row = (View) matches.get(0).getParent().getParent();
            equal(true, row.performClick());
        });
        SystemClock.sleep(1200);
        ui(this::verifyEclipseTheme);
        android.content.SharedPreferences prefs = (android.content.SharedPreferences) call(
                type("messenger.MessagesController"), "getGlobalMainSettings");
        equal("Focus", prefs.getString("theme", null));
        equal("Focus", prefs.getString("nighttheme", null));
        equal(0, prefs.getInt("selectedAutoNightType", -1));
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            if (!"ranchu".equals(android.os.Build.HARDWARE) && !"goldfish".equals(android.os.Build.HARDWARE)) {
                throw new IllegalStateException("Run only on an isolated Android emulator");
            }
            context = getTargetContext();
            if (splashFrames) {
                android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever();
                try {
                    retriever.setDataSource(new File(context.getExternalFilesDir(null), "startup-cold.mp4").getAbsolutePath());
                    for (int i = 0; i < 20; i++) {
                        Bitmap frame = retriever.getFrameAtTime(i * 100000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST);
                        if (frame == null) continue;
                        try (FileOutputStream stream = new FileOutputStream(new File(context.getExternalFilesDir(null), "startup-frame-" + i + ".png"))) { frame.compress(Bitmap.CompressFormat.PNG, 100, stream); }
                        frame.recycle();
                    }
                } finally { retriever.release(); }
                result.putString("stream", "PASS: extracted real Android startup recording\n"); finish(Activity.RESULT_OK, result); return;
            }
            if (iconOnly) {
                android.graphics.drawable.Drawable icon = context.getPackageManager().getApplicationIcon(context.getPackageName());
                Bitmap bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
                icon.setBounds(0, 0, 512, 512);
                icon.draw(new android.graphics.Canvas(bitmap));
                File output = new File(context.getExternalFilesDir(null), "eclipse-icon.png");
                try (FileOutputStream stream = new FileOutputStream(output)) { bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream); }
                Bitmap preview = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888);
                android.graphics.Canvas canvas = new android.graphics.Canvas(preview);
                canvas.drawColor(0xff08090b);
                canvas.drawBitmap(bitmap, 64, 64, null);
                File previewFile = new File(context.getExternalFilesDir(null), "eclipse-icon-preview.png");
                try (FileOutputStream stream = new FileOutputStream(previewFile)) { preview.compress(Bitmap.CompressFormat.PNG, 100, stream); }
                preview.recycle();
                bitmap.recycle();
                result.putString("stream", "RENDERED: actual installed launcher icon, transparent PNG and preview on dark background\n");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if (!purposeCold && themeCheck == null) ui(this::storage);
            Intent intent = new Intent().setClassName(context.getPackageName(), ROOT + "ui.LaunchActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            // Telegram's animated intro never idles; use a bounded lifecycle monitor instead.
            ActivityMonitor monitor = addMonitor(ROOT + "ui.LaunchActivity", null, false);
            context.startActivity(intent);
            activity = waitForMonitorWithTimeout(monitor, 15_000);
            removeMonitor(monitor);
            if (activity == null) throw new AssertionError("LaunchActivity did not start");
            SystemClock.sleep(800);
            layout = activity.getClass().getField("actionBarLayout").get(activity);
            if (layout == null) throw new AssertionError("No navigation layout");
            if (themeCheck != null) {
                themeChecks();
                result.putString("stream", "PASS: " + checks + " theme checks (" + themeCheck + ")\n");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if (perfOnly) {
                result.putString("stream", performance()); finish(Activity.RESULT_OK, result); return;
            }
            if (chatPerf || regressionPerf) {
                result.putString("stream", chatPerformance()); finish(Activity.RESULT_OK, result); return;
            }
            if (purposeCold) {
                SystemClock.sleep(1200);
                ui(() -> {
                    equal(true, call(store(0), "purposeEnabled"));
                    equal(true, gated());
                    equal("", ((EditText) purposeView("focus-purpose-input")).getText().toString());
                    equal(false, purposeView("focus-purpose-continue").isEnabled());
                    equal(5L, historyCount(0));
                    equal(1, ((java.util.List<?>) call(store(0), "scenarios")).size());
                    Object mixed = ((java.util.List<?>) call(store(0), "scenarios")).get(0);
                    equal("CHANNELS_AND_SELECTED", field(mixed, "scope").toString());
                    equal(2, ((Map<?, ?>) field(mixed, "dialogs")).size());
                    int blur = type("messenger.LiteMode").getField("FLAG_CHAT_BLUR").getInt(null);
                    equal(true, (((Number) call(type("messenger.LiteMode"), "getValue", true)).intValue() & blur) != 0);
                    equal(false, (context.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0);
                });
                screenshot("12-purpose-cold-start");
                result.putString("stream", "PASS: " + checks + " cold-start checks; no messages sent\n");
                finish(Activity.RESULT_OK, result);
                return;
            }
            ui(() -> call(type("ui.ActionBar.Theme"), "applyTheme", call(type("ui.ActionBar.Theme"), "getTheme", "Focus")));
            ui(this::verifyEclipseTheme);
            themeLineEndingChecks();
            appUsageChecks(intent);
            screenshot("00-intro");
            renderingChecks();
            notificationIconChecks();
            FrameLayout[] tabsPreview = new FrameLayout[1];
            ui(() -> {
                FrameLayout background = new FrameLayout(activity);
                int backgroundKey = type("ui.ActionBar.Theme").getField("key_windowBackgroundWhite").getInt(null);
                background.setBackgroundColor((Integer) call(type("ui.ActionBar.Theme"), "getColor", backgroundKey));
                ViewGroup tabs = (ViewGroup) make("ui.MainTabsLayout", activity, null);
                String[] animations = {"CHATS", "CONTACTS", "SETTINGS"};
                String[] labels = {"MainTabsChats", "MainTabsContacts", "Settings"};
                for (int i = 0; i < animations.length; i++) {
                    Object animation = Enum.valueOf((Class) type("ui.Components.glass.GlassTabView$TabAnimation"), animations[i]);
                    int label = context.getResources().getIdentifier(labels[i], "string", context.getPackageName());
                    View tab = (View) call(type("ui.Components.glass.GlassTabView"), "createMainTab", activity, null, animation, label);
                    tabs.addView(tab);
                    call(tabs, "setViewVisible", tab, true, false);
                    if (i == 0) call(tabs, "setTabSelected", tab, false);
                }
                int height = (int) (88 * context.getResources().getDisplayMetrics().density);
                background.addView(tabs, new FrameLayout.LayoutParams(-1, height, android.view.Gravity.CENTER));
                ((ViewGroup) activity.getWindow().getDecorView()).addView(background, new ViewGroup.LayoutParams(-1, -1));
                tabsPreview[0] = background;
            });
            screenshot("17-bottom-tabs-components");
            ui(() -> ((ViewGroup) tabsPreview[0].getParent()).removeView(tabsPreview[0]));
            scenarioChecks();
            equal(false, type("messenger.BuildVars").getField("DEBUG_VERSION").getBoolean(null));
            equal(false, type("messenger.BuildConfig").getField("DEBUG_PRIVATE_VERSION").getBoolean(null));
            Object dashboard = show("FocusDashboardActivity", 0);
            screenshot("01-dashboard");
            ui(() -> scrollOf((View) call(dashboard, "getFragmentView")).fullScroll(View.FOCUS_DOWN));
            SystemClock.sleep(500);
            screenshot("02-dashboard-bottom");
            show("FocusBudgetActivity", 0);
            ui(() -> {
                ViewGroup column = (ViewGroup) scrollOf((View) call(dashboard, "getFragmentView")).getChildAt(0);
                for (int i = 0; i < column.getChildCount(); i++) equal(View.LAYER_TYPE_NONE, column.getChildAt(i).getLayerType());
            });
            screenshot("03-channel-budget");
            show("FocusFriendsActivity", 0);
            screenshot("04-friend-templates");
            preparedMessagesChecks();
            Bundle args = new Bundle(); args.putLong("chat_id", 91002L);
            show("FocusBlockedActivity", 0, -91002L, args);
            screenshot("06-blocked-channel");
            show("FocusSettingsActivity", 0, -91002L, "Ещё один канал");
            screenshot("07-personal-rule");
            chatChecks();
            purposeChecks(intent);
            historyChecks(intent);
            result.putString("stream", "PASS: " + checks + " actual-APK checks; " + screenshots + " screenshots; no messages sent\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            java.io.StringWriter trace = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(trace));
            result.putString("stream", "FAIL: " + trace);
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
