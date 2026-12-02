package org.telegram.ui.Focus;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Button;
import android.widget.ImageView;
import java.util.LinkedHashMap;
import java.util.Map;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusScenario;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.ui.ActionBar.ActionBar;
import java.util.TimeZone;

/** Empty by default. User-created scenarios only. */
public final class FocusScenariosActivity extends FocusScreenActivity {
    private LinearLayout column;
    private boolean resumed;
    private final Map<FocusScenario, TextView> states = new LinkedHashMap<>();
    private final Map<FocusScenario, Button> buttons = new LinkedHashMap<>();
    private final Runnable tick = new Runnable() {
        @Override public void run() { if (resumed) { updateStates(); AndroidUtilities.runOnUIThread(this, 1000); } }
    };
    public FocusScenariosActivity(int account) { setCurrentAccount(account); }
    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar); actionBar.setTitle(context.getString(R.string.FocusScenariosTitle));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        ScrollView scroll = new ScrollView(context); column = FocusViews.column(context); scroll.addView(column);
        render(); return finishScreen(scroll);
    }
    private void render() {
        if (column == null) return;
        Context c = column.getContext(); column.removeAllViews(); states.clear(); buttons.clear();
        FocusStore store = FocusStore.forAccount(currentAccount);
        if (!store.controlsEnabled()) FocusViews.muted(column, c.getString(R.string.FocusGlobalPausedHint), 14);
        java.util.List<FocusScenario> scenarios = store.scenarios();
        if (scenarios.isEmpty()) {
            LinearLayout empty = FocusViews.featureCard(column);
            ImageView calendar = FocusViews.icon(c, R.drawable.msg_calendar, FocusViews.MILK);
            calendar.setBackground(FocusViews.rounded(FocusViews.RAISED, 16, false));
            int inset = AndroidUtilities.dp(13);
            calendar.setPadding(inset, inset, inset, inset);
            int size = AndroidUtilities.dp(50);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(size, size);
            iconParams.bottomMargin = AndroidUtilities.dp(16);
            empty.addView(calendar, iconParams);
            FocusViews.heading(FocusViews.text(empty, c.getString(R.string.FocusScenariosEmpty), 26, true));
            FocusViews.muted(empty, c.getString(R.string.FocusScenariosEmptyHint), 15);
            FocusViews.primaryButton(empty, R.string.FocusScenarioCreate,
                    () -> presentFragment(new FocusScenarioEditActivity(currentAccount, null)));
            return;
        }
        FocusViews.primaryButton(column, R.string.FocusScenarioCreate,
                () -> presentFragment(new FocusScenarioEditActivity(currentAccount, null)));
        long now = System.currentTimeMillis(); TimeZone zone = TimeZone.getDefault();
        for (FocusScenario scenario : scenarios) {
            LinearLayout card = FocusViews.card(column);
            boolean active = scenario.active(now, zone);
            String state = !store.controlsEnabled() ? c.getString(R.string.FocusPaused) : active
                ? c.getString(scenario.manualActive ? R.string.FocusScenarioManual : R.string.FocusScenarioScheduled)
                : c.getString(R.string.FocusScenarioInactive);
            FocusViews.heading(FocusViews.text(card, scenario.name, 21, true));
            states.put(scenario, FocusViews.text(card, state, 14, true));
            FocusViews.muted(card, scope(c, scenario), 14);
            if (scenario.scheduleEnabled) FocusViews.muted(card, days(c, scenario.weekdays) + " · " + FocusViews.time(scenario.startMinute) + " — " + FocusViews.time(scenario.endMinute), 14);
            Button toggle = FocusViews.button(card, active ? R.string.FocusScenarioStop : R.string.FocusScenarioStart, () -> {
                store.saveScenario(scenario.active(System.currentTimeMillis(), TimeZone.getDefault()) ? scenario.stop(System.currentTimeMillis(), TimeZone.getDefault()) : scenario.start()); render();
            });
            buttons.put(scenario, toggle);
            FocusViews.navigation(card, R.drawable.msg_settings, c.getString(R.string.FocusScenarioEdit),
                    null, () -> presentFragment(new FocusScenarioEditActivity(currentAccount, scenario.id)));
        }
        FocusViews.muted(column, c.getString(R.string.FocusScenarioUnionHint), 13);
    }
    private void updateStates() {
        if (column == null) return;
        Context c = column.getContext(); boolean controls = FocusStore.forAccount(currentAccount).controlsEnabled();
        long now = System.currentTimeMillis(); TimeZone zone = TimeZone.getDefault();
        for (Map.Entry<FocusScenario, TextView> entry : states.entrySet()) {
            FocusScenario row = entry.getKey(); boolean active = row.active(now, zone);
            String state = !controls ? c.getString(R.string.FocusPaused) : active
                ? c.getString(row.manualActive ? R.string.FocusScenarioManual : R.string.FocusScenarioScheduled)
                : c.getString(R.string.FocusScenarioInactive);
            if (!state.contentEquals(entry.getValue().getText())) entry.getValue().setText(state);
            Button button = buttons.get(row); String action = c.getString(active ? R.string.FocusScenarioStop : R.string.FocusScenarioStart);
            if (button != null && !action.contentEquals(button.getText())) button.setText(action);
        }
    }
    static String scope(Context c, FocusScenario scenario) {
        return scenario.scope == FocusScenario.Scope.ALL ? c.getString(R.string.FocusScopeAll)
            : scenario.scope == FocusScenario.Scope.CHANNELS ? c.getString(R.string.FocusScopeChannels)
            : scenario.scope == FocusScenario.Scope.CHANNELS_AND_SELECTED ? c.getString(R.string.FocusScopeChannelsAndSelectedCount, scenario.dialogs.size())
            : c.getString(R.string.FocusScopeSelectedCount, scenario.dialogs.size());
    }
    static String days(Context c, int mask) {
        String[] names = c.getString(R.string.FocusWeekdays).split(","); StringBuilder s = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((mask & (1 << i)) != 0) { if (s.length() > 0) s.append(" · "); s.append(names[i]); }
        return s.toString();
    }
    @Override public void onResume() { super.onResume(); render(); resumed = true; AndroidUtilities.cancelRunOnUIThread(tick); tick.run(); }
    @Override public void onPause() { resumed = false; AndroidUtilities.cancelRunOnUIThread(tick); super.onPause(); }
    @Override public void onFragmentDestroy() { resumed = false; AndroidUtilities.cancelRunOnUIThread(tick); super.onFragmentDestroy(); }
}
