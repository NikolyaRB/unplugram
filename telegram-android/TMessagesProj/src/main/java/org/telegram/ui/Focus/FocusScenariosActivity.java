package org.telegram.ui.Focus;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Button;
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
        FocusViews.muted(column, c.getString(R.string.FocusScenariosHint), 15);
        FocusViews.primaryButton(column, R.string.FocusScenarioCreate, () -> presentFragment(new FocusScenarioEditActivity(currentAccount, null)));
        if (!store.controlsEnabled()) FocusViews.muted(column, c.getString(R.string.FocusGlobalPausedHint), 14);
        if (store.scenarios().isEmpty()) {
            LinearLayout empty = FocusViews.card(column);
            FocusViews.text(empty, c.getString(R.string.FocusScenariosEmpty), 21, true);
            FocusViews.muted(empty, c.getString(R.string.FocusScenariosEmptyHint), 15);
        }
        long now = System.currentTimeMillis(); TimeZone zone = TimeZone.getDefault();
        for (FocusScenario scenario : store.scenarios()) {
            LinearLayout card = FocusViews.card(column);
            boolean active = scenario.active(now, zone);
            String state = !store.controlsEnabled() ? c.getString(R.string.FocusPaused) : active
                ? c.getString(scenario.manualActive ? R.string.FocusScenarioManual : R.string.FocusScenarioScheduled)
                : c.getString(R.string.FocusScenarioInactive);
            FocusViews.text(card, scenario.name, 21, true);
            states.put(scenario, FocusViews.muted(card, state + " · " + scope(c, scenario), 14));
            if (scenario.scheduleEnabled) FocusViews.muted(card, days(c, scenario.weekdays) + " · " + FocusViews.time(scenario.startMinute) + " — " + FocusViews.time(scenario.endMinute), 14);
            Button toggle = FocusViews.primaryButton(card, active ? R.string.FocusScenarioStop : R.string.FocusScenarioStart, () -> {
                store.saveScenario(scenario.active(System.currentTimeMillis(), TimeZone.getDefault()) ? scenario.stop(System.currentTimeMillis(), TimeZone.getDefault()) : scenario.start()); render();
            });
            buttons.put(scenario, toggle);
            FocusViews.navigation(card, c.getString(R.string.FocusScenarioEdit), "", () -> presentFragment(new FocusScenarioEditActivity(currentAccount, scenario.id)));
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
            String label = state + " · " + scope(c, row);
            if (!label.contentEquals(entry.getValue().getText())) entry.getValue().setText(label);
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
