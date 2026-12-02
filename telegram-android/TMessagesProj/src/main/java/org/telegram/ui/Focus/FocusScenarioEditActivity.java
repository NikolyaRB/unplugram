package org.telegram.ui.Focus;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.focus.FocusScenario;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.DialogsActivity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Creation is a blank form, never a prebuilt scenario. Editing does not start it. */
public final class FocusScenarioEditActivity extends FocusScreenActivity {
    private final String scenarioId;
    private FocusScenario original;
    private EditText name;
    private Switch enabled, scheduled;
    private RadioGroup scope;
    private LinearLayout selected, schedule;
    private int start, end;
    private int shownLimit = 50;
    private final CheckBox[] days = new CheckBox[7];
    private final Map<Long, String> dialogs = new LinkedHashMap<>();
    public FocusScenarioEditActivity(int account, String id) { setCurrentAccount(account); scenarioId = id; }
    @Override public View createView(Context c) {
        FocusViews.actionBar(actionBar); actionBar.setTitle(c.getString(scenarioId == null ? R.string.FocusScenarioCreate : R.string.FocusScenarioEdit));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.createMenu().addItem(1, c.getString(R.string.FocusSave));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); else if (id == 1) save(); }
        });
        boolean draft = name != null;
        String draftName = draft ? name.getText().toString() : "";
        boolean draftEnabled = draft && enabled.isChecked(), draftScheduled = draft && scheduled.isChecked();
        int draftScope = draft ? scope.getCheckedRadioButtonId() : 1, draftDays = 0;
        if (draft) for (int i = 0; i < days.length; i++) if (days[i] != null && days[i].isChecked()) draftDays |= 1 << i;
        if (!draft) {
            for (FocusScenario row : FocusStore.forAccount(currentAccount).scenarios()) if (row.id.equals(scenarioId)) original = row;
            start = original == null ? 0 : original.startMinute; end = original == null ? 0 : original.endMinute;
            if (original != null) dialogs.putAll(original.dialogs);
        }
        ScrollView scroll = new ScrollView(c); LinearLayout column = FocusViews.column(c); scroll.addView(column);
        LinearLayout identity = FocusViews.card(column);
        name = FocusViews.input(identity, draft ? draftName : original == null ? "" : original.name, R.string.FocusScenarioName, false);
        name.setTag("eclipse-scenario-name"); name.setSingleLine(true); name.setMinLines(1); name.setMaxLines(1);
        name.setFilters(new InputFilter[] { new InputFilter.LengthFilter(60) });
        enabled = FocusViews.toggle(identity, R.string.FocusScenarioEnabled, draft ? draftEnabled : original == null || original.enabled);
        LinearLayout targets = FocusViews.card(column); FocusViews.label(targets, R.string.FocusScenarioTargets);
        scope = new RadioGroup(c); targets.addView(scope);
        int[] labels = {R.string.FocusScopeAll, R.string.FocusScopeChannels, R.string.FocusScopeChannelsAndSelected, R.string.FocusScopeSelected};
        int[] scopeIds = {1, 2, 4, 3}; // Keep saved enum identities and the existing selected-only radio ID stable.
        for (int i = 0; i < labels.length; i++) {
            RadioButton radio = new RadioButton(c); radio.setId(scopeIds[i]); radio.setText(labels[i]); radio.setTextColor(FocusViews.TEXT);
            radio.setButtonTintList(FocusViews.checkedColors(FocusViews.MILK, FocusViews.MUTED)); radio.setMinHeight(AndroidUtilities.dp(48)); scope.addView(radio);
        }
        selected = new LinearLayout(c); selected.setOrientation(LinearLayout.VERTICAL); targets.addView(selected);
        scope.check(draft ? draftScope : original == null ? 1 : original.scope.ordinal() + 1);
        scope.setOnCheckedChangeListener((group, id) -> {
            if (id == 4) dialogs.entrySet().removeIf(entry -> FocusStore.forAccount(currentAccount).channel(entry.getKey()));
            renderSelected(); selected.setVisibility(id == 3 || id == 4 ? View.VISIBLE : View.GONE);
        });
        renderSelected(); selected.setVisibility(scope.getCheckedRadioButtonId() == 3 || scope.getCheckedRadioButtonId() == 4 ? View.VISIBLE : View.GONE);
        LinearLayout timing = FocusViews.card(column);
        scheduled = FocusViews.toggle(timing, R.string.FocusScenarioSchedule, draft ? draftScheduled : original != null && original.scheduleEnabled);
        schedule = new LinearLayout(c); schedule.setOrientation(LinearLayout.VERTICAL); timing.addView(schedule);
        Button from = FocusViews.button(schedule, R.string.FocusFrom, () -> {});
        Button until = FocusViews.button(schedule, R.string.FocusUntil, () -> {});
        from.setText(c.getString(R.string.FocusFrom) + "  " + FocusViews.time(start)); until.setText(c.getString(R.string.FocusUntil) + "  " + FocusViews.time(end));
        from.setOnClickListener(v -> new TimePickerDialog(c, R.style.FocusTimePickerTheme, (picker, h, m) -> { start = h * 60 + m; from.setText(c.getString(R.string.FocusFrom) + "  " + FocusViews.time(start)); }, start / 60, start % 60, true).show());
        until.setOnClickListener(v -> new TimePickerDialog(c, R.style.FocusTimePickerTheme, (picker, h, m) -> { end = h * 60 + m; until.setText(c.getString(R.string.FocusUntil) + "  " + FocusViews.time(end)); }, end / 60, end % 60, true).show());
        String[] labelsDays = c.getString(R.string.FocusWeekdays).split(",");
        for (int i = 0; i < 7; i++) {
            days[i] = new CheckBox(c); days[i].setText(labelsDays[i]); days[i].setTextColor(FocusViews.TEXT);
            days[i].setButtonTintList(FocusViews.checkedColors(FocusViews.MILK, FocusViews.BORDER));
            days[i].setChecked(draft ? (draftDays & (1 << i)) != 0 : original == null || (original.weekdays & (1 << i)) != 0);
            days[i].setMinHeight(AndroidUtilities.dp(44)); schedule.addView(days[i]);
        }
        FocusViews.muted(schedule, c.getString(R.string.FocusScheduleHint), 13);
        schedule.setVisibility(scheduled.isChecked() ? View.VISIBLE : View.GONE);
        scheduled.setOnCheckedChangeListener((button, checked) -> schedule.setVisibility(checked ? View.VISIBLE : View.GONE));
        FocusViews.muted(column, c.getString(R.string.FocusScenarioManualHint), 14);
        Button save = FocusViews.primaryButton(column, R.string.FocusSave, this::save); save.setTag("eclipse-scenario-save");
        if (original != null) FocusViews.button(column, R.string.FocusScenarioDelete, () -> new AlertDialog.Builder(c, R.style.FocusTimePickerTheme)
            .setTitle(R.string.FocusScenarioDelete).setMessage(R.string.FocusScenarioDeleteConfirm)
            .setNegativeButton(R.string.FocusCancel, null).setPositiveButton(R.string.FocusDelete, (dialog, which) -> {
                FocusStore.forAccount(currentAccount).deleteScenario(original.id); finishFragment();
            }).show());
        return finishScreen(scroll);
    }
    private void renderSelected() {
        Context c = selected.getContext(); selected.removeAllViews();
        boolean withChannels = scope.getCheckedRadioButtonId() == 4;
        if (withChannels) FocusViews.muted(selected, c.getString(R.string.FocusScopeChannelsAndSelectedHint), 14);
        FocusViews.text(selected, c.getString(withChannels ? R.string.FocusScopeAdditionalCount : R.string.FocusScopeSelectedCount, dialogs.size()), 15, true);
        int shown = 0;
        for (Map.Entry<Long, String> entry : dialogs.entrySet()) {
            if (shown++ >= shownLimit) break;
            FocusViews.navigation(selected, entry.getValue(), c.getString(R.string.FocusScenarioRemoveChat), () -> { dialogs.remove(entry.getKey()); renderSelected(); });
        }
        if (dialogs.size() > shownLimit) FocusViews.button(selected, R.string.FocusScenarioShowMore, () -> { shownLimit += 50; renderSelected(); });
        FocusViews.button(selected, withChannels ? R.string.FocusScenarioChooseChats : R.string.FocusScenarioChoose, this::choose);
        if (!dialogs.isEmpty()) FocusViews.button(selected, R.string.FocusScenarioClearSelection, () -> { dialogs.clear(); renderSelected(); });
    }
    private void choose() {
        Bundle args = new Bundle(); args.putBoolean("onlySelect", true); args.putBoolean("checkCanWrite", false);
        args.putBoolean("canSelectTopics", false); args.putBoolean("allowSwitchAccount", false);
        if (scope.getCheckedRadioButtonId() == 4) args.putBoolean("allowChannels", false);
        DialogsActivity picker = new DialogsActivity(args); picker.setCurrentAccount(currentAccount);
        picker.setDelegate((fragment, choices, message, param, notify, date, repeat, topics) -> {
            if (choices.isEmpty()) return false;
            boolean changed = false;
            for (int i = 0; i < choices.size(); i++) {
                long id = choices.get(i).dialogId;
                if (scope.getCheckedRadioButtonId() == 4 && FocusStore.forAccount(currentAccount).channel(id)) continue;
                if (!dialogs.containsKey(id) && dialogs.size() >= 500) {
                    Toast.makeText(selected.getContext(), R.string.FocusScenarioSelectionMax, Toast.LENGTH_LONG).show();
                    if (!changed) return false;
                    break;
                }
                dialogs.put(id, title(id));
                changed = true;
            }
            if (!changed) {
                Toast.makeText(selected.getContext(), R.string.FocusScopeChannelsAutomatic, Toast.LENGTH_SHORT).show();
                return false;
            }
            renderSelected(); fragment.finishFragment();
            return true;
        });
        presentFragment(picker);
    }
    private String title(long id) {
        if (DialogObject.isEncryptedDialog(id)) {
            TLRPC.EncryptedChat secret = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(id));
            TLRPC.User user = secret == null ? null : getMessagesController().getUser(secret.user_id);
            if (user != null) return UserObject.getUserName(user);
        } else if (id < 0) { TLRPC.Chat chat = getMessagesController().getChat(-id); if (chat != null) return chat.title; }
        else { TLRPC.User user = getMessagesController().getUser(id); if (user != null) return UserObject.getUserName(user); }
        return Long.toString(id);
    }
    private void save() {
        try {
            int mask = 0; for (int i = 0; i < 7; i++) if (days[i].isChecked()) mask |= 1 << i;
            long suppressed = original != null && original.scheduleEnabled == scheduled.isChecked() && original.startMinute == start
                && original.endMinute == end && original.weekdays == mask ? original.suppressedUntil : 0;
            FocusScenario row = new FocusScenario(original == null ? UUID.randomUUID().toString() : original.id, name.getText().toString(),
                FocusScenario.Scope.values()[scope.getCheckedRadioButtonId() - 1], enabled.isChecked(), original != null && original.manualActive,
                scheduled.isChecked(), start, end, mask, suppressed, dialogs);
            FocusStore.forAccount(currentAccount).saveScenario(row); finishFragment();
        } catch (IllegalArgumentException error) { Toast.makeText(name.getContext(), R.string.FocusScenarioValidation, Toast.LENGTH_LONG).show(); name.requestFocus(); }
    }
}
