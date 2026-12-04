package org.telegram.ui.Focus;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.messenger.focus.FocusBudget;
import org.telegram.ui.ActionBar.ActionBar;

/** One daily budget for every broadcast channel, independent of per-dialog rules. */
public final class FocusBudgetActivity extends FocusScreenActivity {
    private Switch enabled;
    private EditText minutes;
    public FocusBudgetActivity(int account) { setCurrentAccount(account); }

    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusChannelTitle));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.createMenu().addItem(1, context.getString(R.string.FocusSave));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
                else if (id == 1) save();
            }
        });
        FocusStore store = FocusStore.forAccount(currentAccount);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        LinearLayout column = FocusViews.column(context);
        scroll.addView(column);
        LinearLayout usage = FocusViews.featureCard(column);
        FocusViews.label(usage, R.string.FocusChannelToday);
        TextView clock = FocusViews.text(usage, context.getString(R.string.FocusUsedClock,
                FocusBudget.usedClock(store.channelUsed(System.currentTimeMillis()))), 23, true);
        clock.setFontFeatureSettings("tnum");
        FocusViews.muted(usage, context.getString(R.string.FocusChannelHint), 14);
        LinearLayout card = FocusViews.card(column);
        enabled = FocusViews.toggle(card, R.string.FocusChannelEnabled, store.channelMinutes() > 0);
        FocusViews.text(card, context.getString(R.string.FocusDailyLabel), 16, true);
        minutes = FocusViews.input(card, Integer.toString(store.channelMinutes() > 0 ? store.channelMinutes() : 30),
                R.string.FocusBudgetInput, true);
        FocusViews.muted(column, context.getString(R.string.FocusChannelAccountingHint), 14);
        FocusViews.primaryButton(column, R.string.FocusSave, this::save);
        fragmentView = scroll;
        return finishScreen(scroll);
    }

    private void save() {
        if (minutes == null) return;
        try {
            int value = enabled.isChecked() ? Integer.parseInt(minutes.getText().toString().trim()) : 0;
            if (enabled.isChecked() && (value < 1 || value > 1440)) throw new IllegalArgumentException();
            FocusStore.forAccount(currentAccount).setChannelMinutes(value);
            finishFragment();
        } catch (IllegalArgumentException error) {
            minutes.setError(minutes.getContext().getString(R.string.FocusBudgetValidation));
            minutes.requestFocus();
        }
    }
}
