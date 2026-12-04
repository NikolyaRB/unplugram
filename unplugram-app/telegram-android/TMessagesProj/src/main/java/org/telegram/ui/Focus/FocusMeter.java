package org.telegram.ui.Focus;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import org.telegram.messenger.R;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.focus.FocusBudget;

/** Shared, readable seconds/percentage meter for the dashboard and chat detail. */
final class FocusMeter extends LinearLayout {
    private final TextView time, percent, detail;
    private final ProgressBar progress;
    FocusMeter(Context context) {
        super(context);
        setOrientation(VERTICAL);
        LinearLayout row = new LinearLayout(context);
        addView(row, new LayoutParams(-1, -2));
        time = new TextView(context);
        time.setTextColor(FocusViews.TEXT);
        time.setTextSize(40);
        time.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        row.addView(time, new LayoutParams(0, -2, 1));
        percent = new TextView(context);
        percent.setTextSize(21);
        percent.setTextColor(FocusViews.MILK);
        percent.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.RIGHT);
        row.addView(percent, new LayoutParams(-2, -1));
        progress = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(FocusViews.MILK));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(FocusViews.BORDER));
        LayoutParams bar = new LayoutParams(-1, AndroidUtilities.dp(6));
        bar.topMargin = AndroidUtilities.dp(12);
        bar.bottomMargin = AndroidUtilities.dp(14);
        addView(progress, bar);
        detail = FocusViews.muted(this, "", 14);
    }
    void set(FocusBudget budget) {
        time.setText(budget.limited() ? FocusBudget.remainingClock(budget.remainingMillis) : "—:—");
        percent.setText(budget.limited() ? budget.percent + "%" : "");
        progress.setProgress(budget.percent);
        detail.setText(budget.limited() ? getContext().getString(R.string.FocusMeterDetail,
                FocusBudget.usedClock(budget.usedMillis), FocusBudget.usedClock(budget.limitMillis))
                : getContext().getString(R.string.FocusNoDailyLimit));
    }
}
