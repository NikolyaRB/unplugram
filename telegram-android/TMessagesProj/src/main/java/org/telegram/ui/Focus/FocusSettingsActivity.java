package org.telegram.ui.Focus;

import android.app.TimePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusRule;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

/** Small native editor, available from the chat menu and from a blocking screen. */
public final class FocusSettingsActivity extends FocusScreenActivity {
    private final long dialogId;
    private final String dialogTitle;
    private Switch enabled;
    private Switch scheduled;
    private EditText dailyMinutes;
    private final CheckBox[] days = new CheckBox[7];
    private int start;
    private int end;

    public FocusSettingsActivity(int account, long dialogId, String title) {
        setCurrentAccount(account);
        this.dialogId = dialogId;
        dialogTitle = title;
    }

    @Override
    public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusMenu));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.createMenu().addItem(1, context.getString(R.string.FocusSave));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
                else if (id == 1) save();
            }
        });

        FocusStore store = FocusStore.forAccount(currentAccount);
        FocusRule rule = store.rule(dialogId);
        start = rule.startMinute;
        end = rule.endMinute;
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        LinearLayout column = FocusViews.column(context);
        scroll.addView(column);
        FocusViews.text(column, dialogTitle, 24, true);
        FocusViews.muted(column, context.getString(R.string.FocusSettingsSubtitle), 15);
        FocusViews.muted(column, FocusViews.usage(context, store, dialogId), 15);
        if (!store.controlsEnabled()) {
            FocusViews.muted(FocusViews.card(column), context.getString(R.string.FocusGlobalPausedHint), 14);
        }
        LinearLayout limits = FocusViews.card(column);
        enabled = toggle(limits, R.string.FocusEnabled, rule.enabled);
        FocusViews.text(limits, context.getString(R.string.FocusDailyLabel), 16, true);
        dailyMinutes = new EditText(context);
        dailyMinutes.setSingleLine(true);
        dailyMinutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        dailyMinutes.setTextColor(FocusViews.TEXT);
        dailyMinutes.setHintTextColor(FocusViews.MUTED);
        dailyMinutes.setHighlightColor(0x44e7dfce);
        dailyMinutes.setSelectAllOnFocus(true);
        dailyMinutes.setTextSize(20);
        dailyMinutes.setBackground(FocusViews.rounded(FocusViews.RAISED, 12, true));
        int pad = org.telegram.messenger.AndroidUtilities.dp(14);
        dailyMinutes.setPadding(pad, pad, pad, pad);
        dailyMinutes.setHint(R.string.FocusDailyHint);
        dailyMinutes.setText(Integer.toString(rule.dailyLimitMinutes));
        dailyMinutes.setContentDescription(context.getString(R.string.FocusDailyLabel));
        limits.addView(dailyMinutes, new LinearLayout.LayoutParams(-1, -2));
        FocusViews.muted(limits, context.getString(R.string.FocusDailyHint), 13);
        LinearLayout schedule = FocusViews.card(column);
        scheduled = toggle(schedule, R.string.FocusScheduleEnabled, rule.scheduleEnabled);
        Button from = FocusViews.button(schedule, R.string.FocusFrom, () -> { });
        Button until = FocusViews.button(schedule, R.string.FocusUntil, () -> { });
        updateTime(from, R.string.FocusFrom, start);
        updateTime(until, R.string.FocusUntil, end);
        from.setOnClickListener(view -> new TimePickerDialog(context, R.style.FocusTimePickerTheme, (picker, hour, minute) -> {
            start = hour * 60 + minute;
            updateTime(from, R.string.FocusFrom, start);
        }, start / 60, start % 60, true).show());
        until.setOnClickListener(view -> new TimePickerDialog(context, R.style.FocusTimePickerTheme, (picker, hour, minute) -> {
            end = hour * 60 + minute;
            updateTime(until, R.string.FocusUntil, end);
        }, end / 60, end % 60, true).show());
        String[] labels = context.getString(R.string.FocusWeekdays).split(",");
        LinearLayout row = null;
        for (int i = 0; i < 7; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(context);
                schedule.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            days[i] = new CheckBox(context);
            days[i].setText(labels[i]);
            days[i].setTextColor(FocusViews.TEXT);
            days[i].setButtonTintList(FocusViews.checkedColors(FocusViews.MILK, FocusViews.BORDER));
            days[i].setChecked((rule.weekdays & (1 << i)) != 0);
            days[i].setMinHeight(org.telegram.messenger.AndroidUtilities.dp(48));
            row.addView(days[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        FocusViews.muted(schedule, context.getString(R.string.FocusScheduleHint), 13);
        FocusViews.primaryButton(column, R.string.FocusSave, this::save);
        FocusViews.button(column, R.string.FocusDashboard,
                () -> presentFragment(new FocusDashboardActivity(currentAccount)));
        FocusViews.muted(column, context.getString(R.string.FocusLocalHint), 13);
        fragmentView = scroll;
        return finishScreen(scroll);
    }

    private Switch toggle(LinearLayout parent, int title, boolean checked) {
        return FocusViews.toggle(parent, title, checked);
    }

    private void updateTime(Button button, int label, int value) {
        button.setText(button.getContext().getString(label) + "  " + FocusViews.time(value));
    }

    private void save() {
        try {
            int minutes = Integer.parseInt(dailyMinutes.getText().toString().trim());
            int mask = 0;
            for (int i = 0; i < days.length; i++) if (days[i].isChecked()) mask |= 1 << i;
            if (enabled.isChecked() && minutes == 0 && !scheduled.isChecked()) {
                throw new IllegalArgumentException("Select a restriction");
            }
            FocusRule rule = new FocusRule(enabled.isChecked(), minutes, scheduled.isChecked(), start, end, mask);
            FocusStore.forAccount(currentAccount).save(dialogId, dialogTitle, rule);
            finishFragment();
        } catch (IllegalArgumentException error) {
            Toast.makeText(dailyMinutes.getContext(), R.string.FocusValidation, Toast.LENGTH_LONG).show();
        }
    }
}
