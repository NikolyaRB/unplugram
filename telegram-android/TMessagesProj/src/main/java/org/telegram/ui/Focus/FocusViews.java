package org.telegram.ui.Focus;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.ui.Components.RecyclerListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.EditText;
import android.text.InputFilter;
import android.text.InputType;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusRule;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.messenger.focus.FocusBudget;
import org.telegram.ui.ActionBar.ActionBar;

import java.util.Locale;

final class FocusViews {
    static final int BACKGROUND = 0xff161b23;
    static final int SURFACE = 0xe9212a37;
    static final int RAISED = 0xcc2e3a4c;
    static final int BORDER = 0xff7185a0;
    static final int TEXT = 0xfff2f6fc;
    static final int MUTED = 0xffaebcce;
    static final int MILK = 0xffbad8ff;
    static final int INK = 0xff101b2c;

    private FocusViews() { }

    /** Each custom card owns its background; keep Telegram from repainting its inner controls as sections. */
    private static final class Column extends LinearLayout {
        Column(Context context) { super(context); }
        @Override public void addView(View child, int index, ViewGroup.LayoutParams params) {
            FrameLayout frame = new FrameLayout(getContext());
            frame.setTag(RecyclerListView.TAG_NOT_SECTION);
            frame.addView(child, new FrameLayout.LayoutParams(-1, params.height >= 0 ? params.height : -2));
            super.addView(frame, index, params);
        }
    }

    static void actionBar(ActionBar bar) {
        bar.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        bar.setTitleColor(TEXT);
        bar.setItemsColor(TEXT, false);
        bar.setItemsBackgroundColor(RAISED, false);
    }

    static LinearLayout column(Context context) {
        LinearLayout view = new Column(context);
        view.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        view.setPadding(pad, pad, pad, pad);
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        return view;
    }

    static GradientDrawable rounded(int color, int radius, boolean stroke) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(color);
        result.setCornerRadius(AndroidUtilities.dp(radius));
        if (stroke) result.setStroke(AndroidUtilities.dp(1), BORDER);
        return result;
    }

    static LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(parent.getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        card.setPadding(pad, pad, pad, pad);
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0xff212b38);
        glass.setCornerRadius(AndroidUtilities.dp(22));
        glass.setStroke(AndroidUtilities.dp(1), 0x426e85a4);
        card.setBackground(glass);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = AndroidUtilities.dp(12);
        parent.addView(card, params);
        return card;
    }

    static TextView text(LinearLayout parent, CharSequence value, int size, boolean bold) {
        TextView text = new TextView(parent.getContext());
        text.setText(value);
        text.setTextSize(Math.min(size, 24));
        text.setTextColor(TEXT);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.setLineSpacing(AndroidUtilities.dp(3), 1);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = AndroidUtilities.dp(10);
        parent.addView(text, params);
        return text;
    }

    static TextView muted(LinearLayout parent, CharSequence value, int size) {
        TextView text = text(parent, value, size, false);
        text.setTextColor(MUTED);
        return text;
    }

    static TextView label(LinearLayout parent, int value) {
        TextView text = muted(parent, parent.getContext().getString(value), 11);
        text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.setLetterSpacing(0.06f);
        return text;
    }

    static Button button(LinearLayout parent, int label, Runnable action) {
        return button(parent, label, action, false);
    }

    static Button primaryButton(LinearLayout parent, int label, Runnable action) {
        return button(parent, label, action, true);
    }

    private static Button button(LinearLayout parent, int label, Runnable action, boolean primary) {
        Button button = new Button(parent.getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(primary ? INK : TEXT);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227daaff),
                rounded(primary ? MILK : RAISED, 24, !primary), rounded(0xffffffff, 24, false)));
        int padding = AndroidUtilities.dp(12);
        button.setPadding(padding, padding, padding, padding);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = AndroidUtilities.dp(10);
        button.setMinHeight(AndroidUtilities.dp(48));
        parent.addView(button, params);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    static ColorStateList checkedColors(int checked, int normal) {
        return new ColorStateList(new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {checked, normal});
    }

    static EditText input(LinearLayout parent, String value, int hint, boolean number) {
        EditText input = new EditText(parent.getContext());
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setTextSize(17);
        input.setHint(hint);
        input.setContentDescription(parent.getContext().getString(hint));
        input.setInputType(number ? InputType.TYPE_CLASS_NUMBER
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(number);
        if (number) input.setSelectAllOnFocus(true);
        input.setMinLines(number ? 1 : 3);
        input.setMaxLines(number ? 1 : 6);
        input.setFilters(new InputFilter[] { new InputFilter.LengthFilter(number ? 4 : 4000) });
        input.setBackground(rounded(RAISED, 12, true));
        int padding = AndroidUtilities.dp(12);
        input.setPadding(padding, padding, padding, padding);
        input.setText(value);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = AndroidUtilities.dp(10);
        parent.addView(input, params);
        return input;
    }

    static Switch toggle(LinearLayout parent, int title, boolean checked) {
        Switch view = new Switch(parent.getContext());
        view.setText(title);
        view.setTextSize(16);
        view.setTextColor(TEXT);
        view.setChecked(checked);
        view.setThumbTintList(checkedColors(MILK, MUTED));
        view.setTrackTintList(checkedColors(0xff466a96, 0xff354254));
        view.setSwitchPadding(AndroidUtilities.dp(12));
        view.setMinHeight(AndroidUtilities.dp(48));
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    static void clickableCard(LinearLayout card, Runnable action) {
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227daaff),
                rounded(SURFACE, 22, true), rounded(0xffffffff, 22, false)));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(view -> action.run());
    }

    static void navigation(LinearLayout parent, String title, String value, Runnable action) {
        LinearLayout row = new LinearLayout(parent.getContext()); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, AndroidUtilities.dp(7), 0, AndroidUtilities.dp(7));
        LinearLayout copy = new LinearLayout(parent.getContext()); copy.setOrientation(LinearLayout.VERTICAL);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        text(copy, title, 17, false);
        if (value != null && !value.isEmpty()) muted(copy, value, 13);
        TextView arrow = new TextView(parent.getContext()); arrow.setText("›"); arrow.setTextColor(MUTED); arrow.setTextSize(25);
        row.addView(arrow, new LinearLayout.LayoutParams(AndroidUtilities.dp(20), -2));
        row.setMinimumHeight(AndroidUtilities.dp(60));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227daaff), null, rounded(0xffffffff, 12, false)));
        row.setOnClickListener(v -> action.run()); row.setFocusable(true);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    static String time(int minute) {
        return String.format(Locale.getDefault(), "%02d:%02d", minute / 60, minute % 60);
    }

    static String usage(Context context, FocusStore store, long dialogId) {
        long seconds = store.used(dialogId, System.currentTimeMillis()) / 1000;
        String text = context.getString(R.string.FocusUsedClock, FocusBudget.usedClock(seconds * 1000));
        if (store.channelMinutes() > 0 && store.channel(dialogId)) {
            text += "\n" + context.getString(R.string.FocusChannelProgressClock,
                    FocusBudget.usedClock(store.channelUsed(System.currentTimeMillis())), FocusBudget.usedClock(store.channelMinutes() * 60_000L));
        }
        return text;
    }

    static String blockedText(Context context, FocusStore store, long dialogId) {
        FocusRule rule = store.rule(dialogId);
        FocusPolicy.Reason reason = store.reason(dialogId);
        if (reason == FocusPolicy.Reason.SCENARIO) {
            org.telegram.messenger.focus.FocusScenario scenario = store.activeScenario(dialogId);
            return context.getString(R.string.FocusScenarioBlocked, scenario == null ? "" : scenario.name);
        }
        if (reason == FocusPolicy.Reason.SCHEDULE) {
            return context.getString(R.string.FocusScheduleBlocked, time(rule.startMinute), time(rule.endMinute));
        }
        if (reason == FocusPolicy.Reason.CHANNEL_BUDGET) {
            return context.getString(R.string.FocusChannelBlocked, store.channelMinutes());
        }
        return context.getString(reason == FocusPolicy.Reason.DAILY_LIMIT
                ? R.string.FocusQuotaReached : R.string.FocusAvailable);
    }

    static LinearLayout blocking(Context context, FocusStore store, long dialogId,
                                  Runnable back, Runnable edit, Runnable temporary, Runnable share) {
        LinearLayout column = column(context);
        column.setGravity(Gravity.CENTER_VERTICAL);
        label(column, R.string.FocusModeLabel);
        text(column, context.getString(R.string.FocusPauseTitle), 30, true);
        LinearLayout details = card(column);
        text(details, store.title(dialogId), 21, true);
        text(details, blockedText(context, store, dialogId), 17, false);
        muted(details, usage(context, store, dialogId), 14);
        muted(column, context.getString(R.string.FocusCombinedHint), 14);
        primaryButton(column, R.string.FocusBack, back);
        button(column, R.string.FocusEmergency, temporary);
        muted(column, context.getString(R.string.FocusEmergencyHint), 13);
        button(column, R.string.FocusShare, share);
        button(column, R.string.FocusEdit, edit);
        return column;
    }
}
