package org.telegram.ui.Focus;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.os.Build;
import android.widget.Button;
import android.widget.ImageView;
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
    static final int SURFACE = 0xff22262e;
    static final int RAISED = 0xff2e333d;
    static final int BORDER = 0xff858992;
    static final int TEXT = 0xfff7f5f0;
    static final int MUTED = 0xffb7bbc3;
    static final int MILK = 0xfff3ecdc;
    static final int INK = 0xff191b20;
    private static final int DISABLED_ACTION = 0xff373b44;
    private static final int HAIRLINE = 0x24ffffff;
    private static final int RIPPLE = 0x20ffffff;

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
        return card(parent, rounded(SURFACE, 24, false));
    }

    static LinearLayout featureCard(LinearLayout parent) {
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xff383a41, SURFACE, 0xff252830});
        surface.setCornerRadius(AndroidUtilities.dp(24));
        surface.setStroke(AndroidUtilities.dp(1), HAIRLINE);
        return card(parent, surface);
    }

    private static LinearLayout card(LinearLayout parent, GradientDrawable surface) {
        LinearLayout card = new LinearLayout(parent.getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(surface);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = AndroidUtilities.dp(16);
        parent.addView(card, params);
        return card;
    }

    static TextView text(LinearLayout parent, CharSequence value, int size, boolean bold) {
        TextView text = new TextView(parent.getContext());
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(TEXT);
        if (bold) text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (size >= 24) text.setLetterSpacing(-0.02f);
        text.setLineSpacing(0, size >= 20 ? 1.12f : 1.2f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = AndroidUtilities.dp(8);
        parent.addView(text, params);
        return text;
    }

    static void heading(TextView view) {
        if (Build.VERSION.SDK_INT >= 28) view.setAccessibilityHeading(true);
    }

    static TextView muted(LinearLayout parent, CharSequence value, int size) {
        TextView text = text(parent, value, size, false);
        text.setTextColor(MUTED);
        return text;
    }

    static TextView label(LinearLayout parent, int value) {
        TextView text = text(parent, parent.getContext().getString(value), 14, true);
        text.setTextColor(MUTED);
        heading(text);
        return text;
    }

    static ImageView icon(Context context, int resource, int color) {
        ImageView view = new ImageView(context);
        view.setImageResource(resource);
        view.setColorFilter(color);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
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
        button.setTextSize(15);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setTextColor(new ColorStateList(new int[][] {{-android.R.attr.state_enabled}, {}},
                new int[] {MUTED, primary ? INK : TEXT}));
        RippleDrawable background = new RippleDrawable(ColorStateList.valueOf(primary ? 0x22000000 : RIPPLE),
                rounded(primary ? MILK : RAISED, 16, false), rounded(Color.WHITE, 16, false));
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[] {-android.R.attr.state_enabled}, rounded(DISABLED_ACTION, 16, false));
        states.addState(new int[] {}, background);
        button.setBackground(states);
        button.setStateListAnimator(null);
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
        view.setTrackTintList(checkedColors(0xff6d675b, 0xff454b55));
        view.setSwitchPadding(AndroidUtilities.dp(12));
        view.setMinHeight(AndroidUtilities.dp(48));
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    static void navigation(LinearLayout parent, String title, String value, Runnable action) {
        navigation(parent, 0, title, value, action);
    }

    static void navigation(LinearLayout parent, int icon, String title, String value, Runnable action) {
        Context context = parent.getContext();
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(0, AndroidUtilities.dp(9), 0, AndroidUtilities.dp(9));
        if (icon != 0) {
            ImageView glyph = icon(context, icon, MILK);
            glyph.setBackground(rounded(RAISED, 12, false));
            int inset = AndroidUtilities.dp(9);
            glyph.setPadding(inset, inset, inset, inset);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(AndroidUtilities.dp(38), AndroidUtilities.dp(38));
            params.setMarginEnd(AndroidUtilities.dp(12));
            row.addView(glyph, params);
        }
        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView name = text(copy, title, 16, true);
        ((LinearLayout.LayoutParams) name.getLayoutParams()).bottomMargin = 0;
        if (value != null && !value.isEmpty()) {
            TextView subtitle = muted(copy, value, 13);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) subtitle.getLayoutParams();
            params.topMargin = AndroidUtilities.dp(2);
            params.bottomMargin = 0;
        }
        ImageView arrow = icon(context, R.drawable.msg_arrowright, MUTED);
        // The small disclosure points toward the next screen in the current layout direction.
        arrow.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                v.setScaleX(v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1));
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(AndroidUtilities.dp(16), AndroidUtilities.dp(16));
        arrowParams.setMarginStart(AndroidUtilities.dp(8));
        row.addView(arrow, arrowParams);
        row.setMinimumHeight(AndroidUtilities.dp(56));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, rounded(Color.WHITE, 12, false)));
        row.setOnClickListener(v -> action.run());
        row.setFocusable(true);
        if (Build.VERSION.SDK_INT >= 28) row.setScreenReaderFocusable(true);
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
        LinearLayout details = featureCard(column);
        heading(text(details, context.getString(R.string.FocusPauseTitle), 30, true));
        text(details, store.title(dialogId), 21, true);
        text(details, blockedText(context, store, dialogId), 17, false);
        muted(details, usage(context, store, dialogId), 14);
        primaryButton(details, R.string.FocusBack, back);
        button(column, R.string.FocusEmergency, temporary);
        muted(column, context.getString(R.string.FocusEmergencyHint), 13);
        button(column, R.string.FocusShare, share);
        button(column, R.string.FocusEdit, edit);
        return column;
    }
}
