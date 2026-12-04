package org.telegram.ui.Focus;

import android.app.Activity;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.messenger.focus.FocusUsage;
import org.telegram.messenger.focus.FocusBudget;
import org.telegram.ui.ChatActivity;

import java.util.TimeZone;

/** Tracks a visible chat and covers it when a limit expires without requiring it to be reopened. */
public final class FocusChatSession {
    private static FocusChatSession active;
    private final ChatActivity chat;
    private final long dialogId;
    private final FocusStore store;
    private final FocusUsage usage;
    private boolean resumed;
    private ScrollView cover;
    private FocusPolicy.Reason coverReason;
    private String coverScenario = "";
    private int previousAccessibility;
    private String lastLabel, lastDescription;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!resumed) return;
            update();
            AndroidUtilities.runOnUIThread(this, 1000);
        }
    };

    public FocusChatSession(ChatActivity chat, long dialogId) {
        this.chat = chat;
        this.dialogId = dialogId;
        store = FocusStore.forAccount(chat.getCurrentAccount());
        usage = new FocusUsage((day, millis) -> store.addUsage(dialogId, day, millis));
    }

    public void resume() {
        if (active != null && active != this) active.pause();
        active = this;
        resumed = true;
        store.prune();
        AndroidUtilities.cancelRunOnUIThread(tick);
        tick.run();
    }

    public void pause() {
        resumed = false;
        AndroidUtilities.cancelRunOnUIThread(tick);
        usage.stop(SystemClock.elapsedRealtime(), System.currentTimeMillis(), TimeZone.getDefault());
        store.flushUsage();
        updateBadge();
        hideCover();
        if (active == this) active = null;
    }

    private void update() {
        long elapsed = SystemClock.elapsedRealtime();
        long now = System.currentTimeMillis();
        TimeZone zone = TimeZone.getDefault();
        Activity activity = chat.getParentActivity();
        if (dialogId == 0 || activity == null || !chat.isLastFragment() || chat.isInPreviewMode() || FocusEntryGate.blocks(activity)) {
            usage.stop(elapsed, now, zone);
            hideCover();
            return;
        }
        if (!store.controlsEnabled()) {
            usage.stop(elapsed, now, zone);
            hideCover();
            updateBadge();
            return;
        }
        usage.checkpoint(elapsed, now, zone);
        updateBadge();
        FocusPolicy.Reason reason = store.reason(dialogId);
        if (reason != FocusPolicy.Reason.NONE) {
            usage.stop(elapsed, now, zone);
            showCover(activity, reason);
        } else {
            hideCover();
            if (store.tracked(dialogId) && activity.hasWindowFocus()) usage.start(elapsed, now);
            else usage.stop(elapsed, now, zone);
        }
    }

    private void updateBadge() {
        FocusBudget budget = store.budget(dialogId);
        long temporary = store.temporaryRemaining(dialogId);
        String label = budget.limited() ? budget.percent + "%\n" + FocusBudget.remainingClock(budget.remainingMillis) : "∞";
        String description = chat.getParentActivity() == null ? "" : chat.getParentActivity().getString(R.string.FocusNoDailyLimit);
        if (budget.limited() && chat.getParentActivity() != null) {
            description = chat.getParentActivity().getString(R.string.FocusCounterDescription,
                    budget.percent, FocusBudget.remainingClock(budget.remainingMillis));
        }
        if (temporary > 0) {
            label = (budget.limited() ? budget.percent + "%" : "Срочно") + "\n+" + FocusBudget.remainingClock(temporary);
            if (chat.getParentActivity() != null) description += ". " + chat.getParentActivity().getString(
                    R.string.FocusTemporaryClock, FocusBudget.remainingClock(temporary));
        }
        if (!store.controlsEnabled()) {
            label = "Пауза";
            if (chat.getParentActivity() != null) description = chat.getParentActivity().getString(R.string.FocusPaused);
        }
        if (!label.equals(lastLabel) || !description.equals(lastDescription)) {
            chat.updateFocusCounter(label, description); lastLabel = label; lastDescription = description;
        }
    }

    private void showCover(Activity activity, FocusPolicy.Reason reason) {
        org.telegram.messenger.focus.FocusScenario scenario = reason == FocusPolicy.Reason.SCENARIO ? store.activeScenario(dialogId) : null;
        String scenarioKey = scenario == null ? "" : scenario.id + ":" + scenario.name;
        if (cover != null && coverReason == reason && coverScenario.equals(scenarioKey)) return;
        hideCover();
        coverReason = reason; coverScenario = scenarioKey;
        View fragmentView = chat.getFragmentView();
        if (fragmentView != null) {
            previousAccessibility = fragmentView.getImportantForAccessibility();
            fragmentView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            AndroidUtilities.hideKeyboard(fragmentView);
        }
        cover = new ScrollView(activity);
        cover.setTag("eclipse-focus-cover");
        cover.setFillViewport(true);
        cover.setClickable(true);
        cover.setFocusableInTouchMode(true);
        cover.setElevation(AndroidUtilities.dp(100));
        int padding = AndroidUtilities.statusBarHeight;
        cover.setPadding(0, padding, 0, AndroidUtilities.navigationBarHeight);
        cover.setBackgroundColor(FocusViews.BACKGROUND);
        cover.addView(FocusViews.blocking(activity, store, dialogId, chat::finishFragment,
                () -> chat.presentFragment(store.reason(dialogId) == FocusPolicy.Reason.SCENARIO ? new FocusScenariosActivity(chat.getCurrentAccount()) : new FocusSettingsActivity(chat.getCurrentAccount(), dialogId, store.title(dialogId))),
                () -> {
                    store.openTemporarily(dialogId);
                    hideCover(); update();
                    Toast.makeText(activity, R.string.FocusEmergencyGranted, Toast.LENGTH_LONG).show();
                },
                () -> chat.presentFragment(new FocusFriendsActivity(chat.getCurrentAccount(), true))));
        ((ViewGroup) activity.getWindow().getDecorView()).addView(cover, new ViewGroup.LayoutParams(-1, -1));
        cover.requestFocus();
    }

    private void hideCover() {
        if (cover == null) return;
        if (cover.getParent() instanceof ViewGroup) ((ViewGroup) cover.getParent()).removeView(cover);
        cover = null;
        coverReason = null;
        View fragmentView = chat.getFragmentView();
        if (fragmentView != null) fragmentView.setImportantForAccessibility(previousAccessibility);
    }
}
