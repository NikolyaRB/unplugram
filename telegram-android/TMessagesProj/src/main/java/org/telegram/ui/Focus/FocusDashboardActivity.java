package org.telegram.ui.Focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.messenger.focus.FocusBudget;
import org.telegram.messenger.focus.FocusScenario;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.DialogsActivity;

import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** The fork's control center: entry from the home screen, rules, global pause and appearance. */
public final class FocusDashboardActivity extends FocusScreenActivity {
    private LinearLayout column;
    public FocusDashboardActivity(int account) { setCurrentAccount(account); }

    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusTitle));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        column = FocusViews.column(context);
        scroll.addView(column);
        fragmentView = scroll;
        render();
        return finishScreen(scroll);
    }

    @Override public void onResume() { super.onResume(); render(); }

    private void render() {
        if (column == null) return;
        column.removeAllViews();
        Context context = column.getContext();
        FocusStore store = FocusStore.forAccount(currentAccount);
        long now = System.currentTimeMillis();
        int channelMinutes = store.channelMinutes();
        FocusBudget budget = FocusBudget.channels(channelMinutes, store.channelUsed(now));
        showBudget(context, budget, store.controlsEnabled());

        LinearLayout control = FocusViews.card(column);
        Switch master = FocusViews.toggle(control, R.string.FocusAllEnabled, store.controlsEnabled());
        TextView controlsHint = FocusViews.muted(control, context.getString(R.string.FocusAllHint), 13);
        master.setOnCheckedChangeListener((button, checked) -> {
            boolean focused = button.isFocused();
            store.setControlsEnabled(checked);
            render();
            if (focused) column.findViewWithTag("eclipse-controls-toggle").requestFocus();
        });
        master.setTag("eclipse-controls-toggle");
        ((LinearLayout.LayoutParams) controlsHint.getLayoutParams()).bottomMargin = 0;

        LinearLayout modes = FocusViews.card(column);
        FocusViews.label(modes, R.string.FocusRulesSection);
        List<FocusScenario> scenarios = store.scenarios();
        int active = 0;
        if (store.controlsEnabled()) {
            TimeZone zone = TimeZone.getDefault();
            for (FocusScenario scenario : scenarios) if (scenario.active(now, zone)) active++;
        }
        FocusViews.navigation(modes, R.drawable.msg_calendar, context.getString(R.string.FocusScenariosTitle),
                scenarios.isEmpty() ? context.getString(R.string.FocusScenariosEmpty)
                        : context.getString(R.string.FocusScenariosSummary, scenarios.size(), active),
                () -> presentFragment(new FocusScenariosActivity(currentAccount)));
        FocusViews.navigation(modes, R.drawable.msg_add, context.getString(R.string.FocusAddChatRule),
                context.getString(R.string.FocusChooseScopeHint), this::chooseChat);
        Map<Long, String> dialogs = store.dialogs();
        if (!dialogs.isEmpty()) {
            LinearLayout rules = FocusViews.card(column);
            FocusViews.label(rules, R.string.FocusChatsSection);
            for (Map.Entry<Long, String> entry : dialogs.entrySet()) {
                FocusViews.navigation(rules, entry.getValue(), FocusViews.usage(context, store, entry.getKey()),
                        () -> presentFragment(new FocusSettingsActivity(currentAccount, entry.getKey(), entry.getValue())));
            }
        }
        LinearLayout habits = FocusViews.card(column);
        FocusViews.label(habits, R.string.FocusPurposeTitle);
        Switch purposeSwitch = FocusViews.toggle(habits, R.string.FocusPurposeToggle, store.purposeEnabled());
        purposeSwitch.setOnCheckedChangeListener((button, checked) -> store.setPurposeEnabled(checked));
        FocusViews.navigation(habits, R.drawable.msg_recent, context.getString(R.string.FocusHistoryTitle), null,
                () -> presentFragment(new FocusHistoryActivity(currentAccount)));
        LinearLayout settings = FocusViews.card(column);
        FocusViews.label(settings, R.string.FocusExtrasSection);
        FocusViews.navigation(settings, R.drawable.msg_contacts, context.getString(R.string.FocusFriends),
                context.getString(R.string.FocusRecipientsCount, store.friends().size()),
                () -> presentFragment(new FocusFriendsActivity(currentAccount, false)));
        FocusViews.navigation(settings, R.drawable.msg_theme, context.getString(R.string.FocusPaletteName), null, Theme::selectEclipseTheme);
    }

    private void showBudget(Context context, FocusBudget budget, boolean controlsEnabled) {
        LinearLayout feature = FocusViews.featureCard(column);
        LinearLayout overview = new LinearLayout(context);
        overview.setGravity(Gravity.CENTER_VERTICAL);
        feature.addView(overview, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        overview.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        FocusViews.label(copy, R.string.FocusChannelToday);
        if (!budget.limited()) {
            FocusViews.text(copy, context.getString(R.string.FocusBudgetUnset), 26, true);
        } else {
            TextView time = FocusViews.text(copy, FocusBudget.remainingClock(budget.remainingMillis), 36, true);
            time.setFontFeatureSettings("tnum");
            time.setContentDescription(context.getString(R.string.FocusRemainingChannelTime, time.getText()));
            FocusViews.muted(copy, controlsEnabled
                    ? context.getString(R.string.FocusChannelUsedOfTotal, FocusBudget.usedClock(budget.usedMillis),
                            FocusBudget.usedClock(budget.limitMillis))
                    : context.getString(R.string.FocusPaused), 13);
        }
        if (context.getResources().getConfiguration().fontScale <= 1.3f) {
            int size = AndroidUtilities.dp(76);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginStart(AndroidUtilities.dp(8));
            overview.addView(new BudgetDial(context, budget, controlsEnabled), params);
        }
        FocusViews.primaryButton(feature, R.string.FocusEditBudget, () -> presentFragment(new FocusBudgetActivity(currentAccount)));
    }

    private static final class BudgetDial extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF ring = new RectF();
        private final float sweep;
        private final boolean trackOnly;

        BudgetDial(Context context, FocusBudget budget, boolean controlsEnabled) {
            super(context);
            sweep = budget.limited() ? 360f * budget.remainingMillis / budget.limitMillis : 0;
            trackOnly = !budget.limited() || !controlsEnabled;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float center = getWidth() / 2f;
            float radius = center - AndroidUtilities.dp(5);
            ring.set(center - radius, center - radius, center + radius, center + radius);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(AndroidUtilities.dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(FocusViews.BORDER);
            paint.setAlpha(96);
            canvas.drawCircle(center, center, radius, paint);
            if (!trackOnly && sweep > 0) {
                paint.setColor(FocusViews.MILK);
                canvas.drawArc(ring, -90, sweep, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(FocusViews.BORDER);
            canvas.drawCircle(center, center, center * .57f, paint);
            paint.setColor(FocusViews.SURFACE);
            canvas.drawCircle(center - center * .17f, center - center * .09f, center * .53f, paint);
        }
    }
    private void chooseChat() {
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", false);
        args.putBoolean("canSelectTopics", false);
        args.putBoolean("allowSwitchAccount", false);
        DialogsActivity picker = new DialogsActivity(args);
        picker.setCurrentAccount(currentAccount);
        picker.setDelegate((fragment, selected, message, param, notify, date, repeat, topics) -> {
            if (selected.isEmpty()) return false;
            long id = selected.get(0).dialogId;
            fragment.presentFragment(new FocusSettingsActivity(currentAccount, id, title(id)), true);
            return true;
        });
        presentFragment(picker);
    }

    private String title(long id) {
        if (DialogObject.isEncryptedDialog(id)) {
            TLRPC.EncryptedChat chat = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(id));
            TLRPC.User user = chat == null ? null : getMessagesController().getUser(chat.user_id);
            if (user != null) return UserObject.getUserName(user);
        } else if (id < 0) {
            TLRPC.Chat chat = getMessagesController().getChat(-id);
            if (chat != null) return chat.title;
        } else {
            TLRPC.User user = getMessagesController().getUser(id);
            if (user != null) return UserObject.getUserName(user);
        }
        return column.getContext().getString(R.string.FocusChat);
    }
}
