package org.telegram.ui.Focus;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusBudget;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

/** Explains the same remaining budget shown in the upper-right chat badge. */
public final class FocusStatusActivity extends FocusScreenActivity {
    private final long dialogId;
    private FocusMeter meter;
    private TextView state;
    private boolean resumed;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!resumed || meter == null) return;
            FocusStore store = FocusStore.forAccount(currentAccount);
            FocusBudget budget = store.budget(dialogId);
            meter.set(budget);
            String text = !budget.limited() ? state.getContext().getString(R.string.FocusNoDailyLimit)
                    : budget.scope == FocusBudget.Scope.CHANNELS
                    ? state.getContext().getString(R.string.FocusSharedCounter)
                    : state.getContext().getString(R.string.FocusPersonalCounter);
            org.telegram.messenger.focus.FocusScenario scenario = store.activeScenario(dialogId);
            if (scenario != null) text = state.getContext().getString(R.string.FocusScenarioBlocked, scenario.name);
            if (!store.controlsEnabled()) text = state.getContext().getString(R.string.FocusPaused);
            else if (store.temporary(dialogId)) text += "\n" + state.getContext().getString(
                    R.string.FocusTemporaryClock, FocusBudget.remainingClock(store.temporaryRemaining(dialogId)));
            state.setText(text);
            AndroidUtilities.runOnUIThread(this, 1000);
        }
    };
    public FocusStatusActivity(int account, long id) { setCurrentAccount(account); dialogId = id; }
    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusTimeDetails));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        FocusStore store = FocusStore.forAccount(currentAccount);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        LinearLayout column = FocusViews.column(context);
        scroll.addView(column);
        FocusViews.text(column, store.title(dialogId), 23, true);
        FocusViews.label(column, R.string.FocusRemainingLabel);
        meter = new FocusMeter(context);
        column.addView(meter);
        meter.set(store.budget(dialogId));
        state = FocusViews.muted(column, "", 15);
        FocusViews.muted(column, context.getString(R.string.FocusCounterExplain), 15);
        FocusViews.muted(column, FocusViews.usage(context, store, dialogId), 14);
        FocusViews.primaryButton(column, R.string.FocusMenu,
                () -> presentFragment(new FocusSettingsActivity(currentAccount, dialogId, store.title(dialogId))));
        if (store.channel(dialogId)) FocusViews.button(column, R.string.FocusEditBudget,
                () -> presentFragment(new FocusBudgetActivity(currentAccount)));
        fragmentView = scroll;
        return finishScreen(scroll);
    }
    @Override public void onResume() { super.onResume(); resumed = true; AndroidUtilities.cancelRunOnUIThread(tick); tick.run(); }
    @Override public void onPause() { resumed = false; AndroidUtilities.cancelRunOnUIThread(tick); super.onPause(); }
    @Override public void onFragmentDestroy() { resumed = false; AndroidUtilities.cancelRunOnUIThread(tick); super.onFragmentDestroy(); }
}
