package org.telegram.ui.Focus;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.focus.FocusMessagePlan;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.DialogsActivity;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Editable templates and an explicit, reviewed send action. Never sends on block or lifecycle events. */
public final class FocusFriendsActivity extends FocusScreenActivity {
    private final boolean compose;
    private EditText common;
    private LinearLayout recipients;
    private Button send;
    private final Map<Long, EditText> custom = new LinkedHashMap<>();
    private final Map<Long, CheckBox> selected = new LinkedHashMap<>();
    private final Set<Long> submitted = new HashSet<>();
    private boolean sending;

    public FocusFriendsActivity(int account, boolean compose) {
        setCurrentAccount(account);
        this.compose = compose;
    }

    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(compose ? R.string.FocusShare : R.string.FocusFriends));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        if (!compose) actionBar.createMenu().addItem(1, context.getString(R.string.FocusSave));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
                else if (id == 1 && save()) finishFragment();
            }
        });
        FocusStore store = FocusStore.forAccount(currentAccount);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        LinearLayout column = FocusViews.column(context);
        scroll.addView(column);
        FocusViews.text(column, context.getString(compose ? R.string.FocusShare : R.string.FocusFriends), 27, true);
        FocusViews.muted(column, context.getString(compose ? R.string.FocusSendReview : R.string.FocusFriendsHint), 15);
        LinearLayout template = FocusViews.card(column);
        FocusViews.text(template, context.getString(R.string.FocusCommonMessage), 18, true);
        common = FocusViews.input(template, store.commonMessage(context.getString(R.string.FocusDefaultMessage)),
                R.string.FocusMessageInput, false);
        FocusViews.muted(template, context.getString(R.string.FocusCommonMessageHint), 13);
        FocusViews.button(column, R.string.FocusAddFriend, this::chooseFriend);
        recipients = new LinearLayout(context);
        recipients.setOrientation(LinearLayout.VERTICAL);
        column.addView(recipients, new LinearLayout.LayoutParams(-1, -2));
        renderRecipients();
        if (compose) {
            send = FocusViews.primaryButton(column, R.string.FocusSendSelected, this::sendSelected);
            FocusViews.muted(column, context.getString(R.string.FocusSendQueueHint), 13);
        }
        FocusViews.button(column, R.string.FocusSaveMessages, () -> {
            if (save()) { Toast.makeText(context, R.string.FocusMessagesSaved, Toast.LENGTH_SHORT).show(); finishFragment(); }
        });
        fragmentView = scroll;
        return finishScreen(scroll);
    }

    private void renderRecipients() {
        Map<Long, Boolean> previous = new LinkedHashMap<>();
        for (Map.Entry<Long, CheckBox> entry : selected.entrySet()) previous.put(entry.getKey(), entry.getValue().isChecked());
        recipients.removeAllViews();
        custom.clear();
        selected.clear();
        FocusStore store = FocusStore.forAccount(currentAccount);
        if (store.friends().isEmpty()) {
            FocusViews.muted(FocusViews.card(recipients), recipients.getContext().getString(R.string.FocusFriendsEmpty), 15);
        }
        for (Map.Entry<Long, String> entry : store.friends().entrySet()) {
            long id = entry.getKey();
            LinearLayout card = FocusViews.card(recipients);
            if (compose) {
                CheckBox checkbox = new CheckBox(card.getContext());
                checkbox.setText(entry.getValue());
                checkbox.setTextColor(FocusViews.TEXT);
                checkbox.setTextSize(18);
                checkbox.setButtonTintList(FocusViews.checkedColors(FocusViews.MILK, FocusViews.MUTED));
                checkbox.setChecked(!submitted.contains(id) && (!previous.containsKey(id) || previous.get(id)));
                checkbox.setEnabled(!submitted.contains(id));
                card.addView(checkbox, new LinearLayout.LayoutParams(-1, -2));
                selected.put(id, checkbox);
            } else {
                FocusViews.text(card, entry.getValue(), 20, true);
            }
            EditText text = FocusViews.input(card, store.friendMessage(id), R.string.FocusPersonalMessageHint, false);
            custom.put(id, text);
            FocusViews.muted(card, card.getContext().getString(R.string.FocusPersonalMessageHelp), 13);
            if (submitted.contains(id)) FocusViews.text(card, card.getContext().getString(R.string.FocusSubmitted), 14, true);
            FocusViews.button(card, R.string.FocusRemoveFriend, () -> {
                if (!save()) return;
                store.removeFriend(id);
                renderRecipients();
            });
        }
    }

    private boolean save() {
        try {
            Map<Long, String> values = new LinkedHashMap<>();
            for (Map.Entry<Long, EditText> entry : custom.entrySet()) values.put(entry.getKey(), entry.getValue().getText().toString());
            FocusStore.forAccount(currentAccount).saveMessages(common.getText().toString(), values);
            return true;
        } catch (IllegalArgumentException error) {
            Toast.makeText(common.getContext(), R.string.FocusMessageValidation, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private boolean eligible(long id) {
        if (id <= 0 || DialogObject.isEncryptedDialog(id) || id == UserConfig.getInstance(currentAccount).getClientUserId()) return false;
        TLRPC.User user = getMessagesController().getUser(id);
        return user != null && !user.bot && !user.deleted && id != 777000;
    }

    private void chooseFriend() {
        if (!save()) return;
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", true);
        args.putBoolean("canSelectTopics", false);
        args.putBoolean("allowSwitchAccount", false);
        DialogsActivity picker = new DialogsActivity(args);
        picker.setCurrentAccount(currentAccount);
        picker.setDelegate((fragment, dialogs, message, param, notify, date, repeat, topics) -> {
            if (dialogs.isEmpty()) return false;
            long id = dialogs.get(0).dialogId;
            if (!eligible(id)) {
                Toast.makeText(common.getContext(), R.string.FocusPersonalOnly, Toast.LENGTH_LONG).show();
                return false;
            }
            try {
                FocusStore.forAccount(currentAccount).addFriend(id, UserObject.getUserName(getMessagesController().getUser(id)));
                renderRecipients();
                fragment.finishFragment();
            } catch (IllegalArgumentException error) {
                Toast.makeText(common.getContext(), R.string.FocusFriendLimit, Toast.LENGTH_LONG).show();
            }
            return true;
        });
        presentFragment(picker);
    }

    private void sendSelected() {
        if (sending) return;
        Map<Long, String> choices = new LinkedHashMap<>();
        for (Map.Entry<Long, CheckBox> entry : selected.entrySet()) {
            if (entry.getValue().isChecked() && !submitted.contains(entry.getKey())) {
                if (!eligible(entry.getKey())) {
                    Toast.makeText(common.getContext(), R.string.FocusRecipientUnavailable, Toast.LENGTH_LONG).show();
                    return;
                }
                choices.put(entry.getKey(), custom.get(entry.getKey()).getText().toString());
            }
        }
        final Map<Long, String> plan;
        try { plan = FocusMessagePlan.build(common.getText().toString(), choices); }
        catch (IllegalArgumentException error) {
            Toast.makeText(common.getContext(), R.string.FocusSendValidation, Toast.LENGTH_LONG).show();
            return;
        }
        if (!save()) return;
        sending = true;
        send.setEnabled(false);
        int queued = 0;
        for (Map.Entry<Long, String> entry : plan.entrySet()) {
            try {
                SendMessagesHelper.SendMessageParams params = SendMessagesHelper.SendMessageParams.of(entry.getValue(), entry.getKey());
                params.notify = true;
                params.searchLinks = false;
                SendMessagesHelper.getInstance(currentAccount).sendMessage(params);
                submitted.add(entry.getKey());
                queued++;
            } catch (Exception error) { FileLog.e(error); }
        }
        sending = false;
        Toast.makeText(common.getContext(), common.getContext().getString(R.string.FocusSendResult, queued, plan.size()), Toast.LENGTH_LONG).show();
        if (queued == plan.size()) finishFragment();
        else { renderRecipients(); send.setEnabled(true); }
    }
}
