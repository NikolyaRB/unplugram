package org.telegram.ui.Focus;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.graphics.Rect;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.KeyEvent;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.focus.FocusEntrySession;
import org.telegram.messenger.focus.FocusAppUsage;
import org.telegram.messenger.focus.FocusPurpose;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.messenger.focus.FocusHistory;
import org.telegram.messenger.FileLog;
import android.widget.Toast;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.BubbleActivity;

/** Modal purpose gate. Confirmed purposes enter the local account-isolated journal. */
public final class FocusEntryGate implements Application.ActivityLifecycleCallbacks {
    private static FocusEntryGate instance;
    private final FocusEntrySession session = new FocusEntrySession();
    private Activity owner;
    private ScrollView cover;
    private Dialog dialog;
    private View content;
    private int previousAccessibility;
    private String draft = "";
    private ViewTreeObserver.OnGlobalLayoutListener keyboardLayout;

    private FocusEntryGate() { }

    public static void register(Application application) {
        if (instance != null) return;
        instance = new FocusEntryGate();
        application.registerActivityLifecycleCallbacks(instance);
    }

    public static boolean blocks(Activity activity) {
        return instance != null && instance.owner == activity && instance.cover != null && instance.session.required();
    }

    public static boolean handleBack(Activity activity, boolean invoked) {
        if (!blocks(activity)) return false;
        if (invoked) activity.moveTaskToBack(true);
        return true;
    }

    @Override public void onActivityStarted(Activity activity) {
        FocusStore store = FocusStore.forAccount(UserConfig.selectedAccount);
        if (session.start(store.controlsEnabled() && store.purposeEnabled())) draft = "";
        showIfNeeded(activity);
    }

    @Override public void onActivityResumed(Activity activity) {
        if (isClientWindow(activity)) FocusAppUsage.resume(activity);
        showIfNeeded(activity);
    }

    private boolean isClientWindow(Activity activity) {
        return activity instanceof LaunchActivity || activity instanceof BubbleActivity;
    }

    private void showIfNeeded(Activity activity) {
        if (!isClientWindow(activity) || !session.required() || blocks(activity)) return;
        hide();
        owner = activity;
        content = activity.findViewById(android.R.id.content);
        if (content != null) {
            previousAccessibility = content.getImportantForAccessibility();
            content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        ScrollView gate = new ScrollView(activity);
        gate.setTag("focus-purpose-gate");
        gate.setFillViewport(true);
        gate.setBackgroundColor(FocusViews.BACKGROUND);
        gate.setClickable(true);
        gate.setFocusableInTouchMode(true);
        gate.setElevation(AndroidUtilities.dp(200));
        gate.setPadding(0, 0, 0, AndroidUtilities.navigationBarHeight);
        LinearLayout column = FocusViews.column(activity);
        column.setPadding(AndroidUtilities.dp(20), AndroidUtilities.statusBarHeight + AndroidUtilities.dp(46), AndroidUtilities.dp(20), AndroidUtilities.dp(20));
        LinearLayout form = FocusViews.featureCard(column);
        ImageView mark = new ImageView(activity);
        mark.setImageResource(R.drawable.focus_app_icon);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int markSize = AndroidUtilities.dp(42);
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(markSize, markSize);
        markParams.bottomMargin = AndroidUtilities.dp(16);
        form.addView(mark, markParams);
        FocusViews.heading(FocusViews.text(form, activity.getString(R.string.FocusPurposeQuestion), 32, true));
        FocusViews.muted(form, activity.getString(R.string.FocusPurposePrompt), 15);
        EditText input = FocusViews.input(form, draft, R.string.FocusPurposeExample, false);
        input.setTag("focus-purpose-input");
        input.setMinLines(2);
        input.setSaveEnabled(false);
        input.setFreezesText(false);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(FocusPurpose.MAX_LENGTH)});
        Button next = FocusViews.primaryButton(form, R.string.FocusPurposeContinue, () -> {
            try {
                String purpose = FocusPurpose.checked(input.getText().toString());
                try (FocusHistory history = FocusHistory.forAccount(UserConfig.selectedAccount)) {
                    history.add(purpose);
                } catch (Exception error) {
                    FileLog.e(error);
                    Toast.makeText(activity, R.string.FocusHistorySaveError, Toast.LENGTH_LONG).show();
                }
                session.acknowledge(purpose);
                AndroidUtilities.hideKeyboard(input);
                draft = "";
                input.setText("");
                hide();
            } catch (IllegalArgumentException error) {
                input.setError(activity.getString(R.string.FocusPurposeValidation));
            }
        });
        next.setTag("focus-purpose-continue");
        next.setEnabled(FocusPurpose.valid(draft));
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                draft = text.toString();
                next.setEnabled(FocusPurpose.valid(draft));
            }
            @Override public void afterTextChanged(Editable text) { }
        });
        FocusViews.button(column, R.string.FocusPurposeLeave, () -> {
            AndroidUtilities.hideKeyboard(input);
            activity.moveTaskToBack(true);
        }).setTag("focus-purpose-leave");
        FocusViews.muted(column, activity.getString(R.string.FocusPurposePrivacy), 13);
        gate.addView(column);
        cover = gate;
        Dialog modal = new Dialog(activity, android.R.style.Theme_Material_NoActionBar);
        modal.setCancelable(false);
        modal.setCanceledOnTouchOutside(false);
        modal.setContentView(gate);
        modal.setOnKeyListener((source, key, event) -> {
            if (key != KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) {
                AndroidUtilities.hideKeyboard(input);
                activity.moveTaskToBack(true);
            }
            return true;
        });
        Window window = modal.getWindow();
        window.setType(WindowManager.LayoutParams.LAST_APPLICATION_WINDOW);
        window.setBackgroundDrawable(new ColorDrawable(FocusViews.BACKGROUND));
        window.setStatusBarColor(FocusViews.BACKGROUND);
        window.setNavigationBarColor(FocusViews.BACKGROUND);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        window.setWindowAnimations(0);
        dialog = modal;
        modal.show();
        window.setLayout(-1, -1);
        keyboardLayout = () -> {
            if (cover != gate) return;
            Rect visible = new Rect();
            gate.getWindowVisibleDisplayFrame(visible);
            int[] location = new int[2];
            gate.getLocationOnScreen(location);
            int obscured = Math.max(0, location[1] + gate.getHeight() - visible.bottom);
            int bottom = obscured > AndroidUtilities.dp(150) ? obscured : AndroidUtilities.navigationBarHeight;
            if (gate.getPaddingBottom() != bottom) gate.setPadding(0, 0, 0, bottom);
        };
        gate.getViewTreeObserver().addOnGlobalLayoutListener(keyboardLayout);
        input.requestFocus();
        input.postDelayed(() -> {
            if (cover != gate || !session.required() || !gate.hasWindowFocus()) return;
            InputMethodManager keyboard = (InputMethodManager) activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }, 200);
    }

    private void hide() {
        if (cover != null && keyboardLayout != null && cover.getViewTreeObserver().isAlive()) {
            cover.getViewTreeObserver().removeOnGlobalLayoutListener(keyboardLayout);
        }
        keyboardLayout = null;
        if (dialog != null) dialog.dismiss();
        dialog = null;
        if (content != null) content.setImportantForAccessibility(previousAccessibility);
        content = null;
        cover = null;
        owner = null;
    }

    @Override public void onActivityStopped(Activity activity) {
        session.stop(activity.isChangingConfigurations());
        if (owner == activity) hide();
        if (session.background() && !activity.isChangingConfigurations()) draft = "";
    }
    @Override public void onActivityDestroyed(Activity activity) { if (owner == activity) hide(); }
    @Override public void onActivityCreated(Activity activity, Bundle state) { }
    @Override public void onActivityPaused(Activity activity) { FocusAppUsage.pause(activity); }
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
}
