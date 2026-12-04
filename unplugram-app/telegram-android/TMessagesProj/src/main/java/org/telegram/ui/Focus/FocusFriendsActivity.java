package org.telegram.ui.Focus;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.focus.FocusMessagePlan;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.DialogsActivity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FocusFriendsActivity extends FocusScreenActivity {
    private final List<EditText> templates = new ArrayList<>();
    private final Map<Long, EditText> personal = new LinkedHashMap<>();
    private LinearLayout templateRows;
    private LinearLayout recipients;

    public FocusFriendsActivity(int account) {
        setCurrentAccount(account);
    }

    @Override public View createView(Context context) {
        FocusStore store = FocusStore.forAccount(currentAccount);
        List<String> initial = templateRows == null
                ? store.messageTemplates(context.getString(R.string.FocusDefaultMessage)) : templateTexts();
        Map<Long, String> drafts = personalTexts();
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusFriends));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.createMenu().addItem(1, context.getString(R.string.FocusSave));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
                else if (id == 1) saveAndClose();
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        LinearLayout column = FocusViews.column(context);
        scroll.addView(column);
        FocusViews.muted(column, context.getString(R.string.FocusFriendsHint), 15);
        FocusViews.label(column, R.string.FocusCommonMessage);
        templateRows = new LinearLayout(context);
        templateRows.setOrientation(LinearLayout.VERTICAL);
        column.addView(templateRows);
        templates.clear();
        for (String text : initial) addTemplate(text);
        FocusViews.button(column, R.string.FocusAddTemplate, () -> {
            if (templates.size() == FocusMessagePlan.MAX_TEMPLATES) {
                Toast.makeText(context, R.string.FocusTemplateLimit, Toast.LENGTH_SHORT).show();
            } else {
                addTemplate("");
            }
        });

        FocusViews.label(column, R.string.FocusPersonalTemplates);
        FocusViews.muted(column, context.getString(R.string.FocusPersonalMessageHelp), 13);
        FocusViews.button(column, R.string.FocusAddFriend, this::chooseFriend);
        recipients = new LinearLayout(context);
        recipients.setOrientation(LinearLayout.VERTICAL);
        column.addView(recipients);
        renderRecipients(drafts);
        FocusViews.primaryButton(column, R.string.FocusSave, this::saveAndClose);
        return finishScreen(scroll);
    }

    private void addTemplate(String text) {
        LinearLayout card = FocusViews.card(templateRows);
        EditText input = FocusViews.input(card, text, R.string.FocusMessageInput, false);
        templates.add(input);
        FocusViews.button(card, R.string.FocusRemoveTemplate, () -> {
            templates.remove(input);
            templateRows.removeView(card);
        });
    }

    private void renderRecipients(Map<Long, String> drafts) {
        recipients.removeAllViews();
        personal.clear();
        FocusStore store = FocusStore.forAccount(currentAccount);
        for (Map.Entry<Long, String> entry : store.friends().entrySet()) {
            long id = entry.getKey();
            LinearLayout card = FocusViews.card(recipients);
            FocusViews.text(card, entry.getValue(), 20, true);
            personal.put(id, FocusViews.input(card, drafts.getOrDefault(id, store.friendMessage(id)),
                    R.string.FocusPersonalMessageHint, false));
            FocusViews.button(card, R.string.FocusRemoveFriend, () -> {
                Map<Long, String> currentDrafts = personalTexts();
                store.removeFriend(id);
                renderRecipients(currentDrafts);
            });
        }
    }

    private List<String> templateTexts() {
        List<String> texts = new ArrayList<>(templates.size());
        for (EditText template : templates) texts.add(template.getText().toString());
        return texts;
    }

    private Map<Long, String> personalTexts() {
        Map<Long, String> texts = new LinkedHashMap<>();
        for (Map.Entry<Long, EditText> entry : personal.entrySet()) {
            texts.put(entry.getKey(), entry.getValue().getText().toString());
        }
        return texts;
    }

    private boolean save() {
        try {
            FocusStore.forAccount(currentAccount).saveMessageTemplates(templateTexts(), personalTexts());
            return true;
        } catch (IllegalArgumentException error) {
            Toast.makeText(getParentActivity(), R.string.FocusMessageValidation, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void saveAndClose() {
        if (save()) finishFragment();
    }

    private void chooseFriend() {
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
            TLRPC.User user = FocusPreparedMessages.recipient(currentAccount, id);
            if (user == null) {
                Toast.makeText(getParentActivity(), R.string.FocusPersonalOnly, Toast.LENGTH_LONG).show();
                return false;
            }
            try {
                Map<Long, String> drafts = personalTexts();
                FocusStore.forAccount(currentAccount).addFriend(id, UserObject.getUserName(user));
                renderRecipients(drafts);
                fragment.finishFragment();
                return true;
            } catch (IllegalArgumentException error) {
                Toast.makeText(getParentActivity(), R.string.FocusFriendLimit, Toast.LENGTH_LONG).show();
                return false;
            }
        });
        presentFragment(picker);
    }
}
