package org.telegram.ui.Focus;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusRule;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.messenger.focus.FocusBudget;
import org.telegram.messenger.focus.FocusHistory;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.DialogsActivity;

import java.util.Map;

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
        LinearLayout control = FocusViews.card(column);
        Switch master = FocusViews.toggle(control, R.string.FocusAllEnabled, store.controlsEnabled());
        FocusViews.muted(control, context.getString(R.string.FocusMeterHint), 13);
        master.setOnCheckedChangeListener((button, checked) -> { store.setControlsEnabled(checked); render(); });

        LinearLayout modes = FocusViews.card(column);
        FocusViews.label(modes, R.string.FocusMenu);
        int active = 0;
        for (org.telegram.messenger.focus.FocusScenario scenario : store.scenarios()) if (store.controlsEnabled() && scenario.active(System.currentTimeMillis(), java.util.TimeZone.getDefault())) active++;
        FocusViews.navigation(modes, context.getString(R.string.FocusScenariosTitle),
                context.getString(R.string.FocusScenariosSummary, store.scenarios().size(), active),
                () -> presentFragment(new FocusScenariosActivity(currentAccount)));
        FocusViews.navigation(modes, context.getString(R.string.FocusChannelTitle),
                store.channelMinutes() > 0 ? FocusBudget.remainingClock(FocusBudget.channels(store.channelMinutes(), store.channelUsed(System.currentTimeMillis())).remainingMillis) + " · " + store.channelMinutes() + " мин/день" : context.getString(R.string.FocusBudgetOff),
                () -> presentFragment(new FocusBudgetActivity(currentAccount)));

        LinearLayout rules = FocusViews.card(column);
        FocusViews.label(rules, R.string.FocusChatsSection);
        FocusViews.navigation(rules, context.getString(R.string.FocusAddChat), context.getString(R.string.FocusChooseScopeHint), this::chooseChat);
        for (Map.Entry<Long, String> entry : store.dialogs().entrySet()) {
            FocusViews.navigation(rules, entry.getValue(), FocusViews.usage(context, store, entry.getKey()),
                    () -> presentFragment(new FocusSettingsActivity(currentAccount, entry.getKey(), entry.getValue())));
        }
        LinearLayout habits = FocusViews.card(column);
        FocusViews.label(habits, R.string.FocusPurposeMode);
        Switch purposeSwitch = FocusViews.toggle(habits, R.string.FocusPurposeToggle, store.purposeEnabled());
        purposeSwitch.setOnCheckedChangeListener((button, checked) -> store.setPurposeEnabled(checked));
        FocusViews.navigation(habits, context.getString(R.string.FocusHistoryTitle), context.getString(R.string.FocusHistoryAction),
                () -> presentFragment(new FocusHistoryActivity(currentAccount)));
        FocusViews.navigation(habits, context.getString(R.string.FocusFriends), context.getString(R.string.FocusFriendsSummary, store.friends().size()),
                () -> presentFragment(new FocusFriendsActivity(currentAccount, false)));
        LinearLayout appearance = FocusViews.card(column);
        FocusViews.navigation(appearance, context.getString(R.string.FocusPaletteName),
                context.getString(R.string.FocusPaletteHint), Theme::selectEclipseTheme);
        FocusViews.label(column, R.string.FocusFooter);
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
