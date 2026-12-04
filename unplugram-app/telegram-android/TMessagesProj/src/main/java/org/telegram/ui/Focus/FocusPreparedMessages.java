package org.telegram.ui.Focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.focus.FocusMessagePlan;
import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.List;

final class FocusPreparedMessages {
    private FocusPreparedMessages() { }

    static TLRPC.User recipient(int account, long id) {
        if (id <= 0 || DialogObject.isEncryptedDialog(id) || id == 777000
                || id == UserConfig.getInstance(account).getClientUserId()) return null;
        TLRPC.User user = MessagesController.getInstance(account).getUser(id);
        return user == null || user.bot || user.deleted ? null : user;
    }

    static void choose(BaseFragment fragment, long id) {
        Activity activity = fragment.getParentActivity();
        if (activity == null) return;
        int account = fragment.getCurrentAccount();
        TLRPC.User recipient = recipient(account, id);
        if (recipient == null) return;
        FocusStore store = FocusStore.forAccount(account);
        List<String> choices = FocusMessagePlan.forRecipient(
                store.messageTemplates(activity.getString(R.string.FocusDefaultMessage)), store.friendMessage(id));
        if (choices.isEmpty()) {
            fragment.showDialog(new AlertDialog.Builder(activity, R.style.FocusTimePickerTheme)
                    .setTitle(R.string.FocusShare)
                    .setMessage(R.string.FocusNoTemplatesToSend)
                    .setNegativeButton(R.string.FocusCancel, null)
                    .setPositiveButton(R.string.FocusOpenTemplates, (dialog, which) ->
                            fragment.presentFragment(new FocusFriendsActivity(account))).create());
            return;
        }
        String title = activity.getString(R.string.FocusMessageTo, UserObject.getUserName(recipient));
        CharSequence[] previews = new CharSequence[choices.size()];
        for (int i = 0; i < previews.length; i++) {
            String text = choices.get(i).replace('\n', ' ');
            previews[i] = text.codePointCount(0, text.length()) > 100
                    ? text.substring(0, text.offsetByCodePoints(0, 100)) + "…" : text;
        }
        fragment.showDialog(new AlertDialog.Builder(activity, R.style.FocusTimePickerTheme)
                .setTitle(title)
                .setItems(previews, (dialog, which) -> confirm(fragment, activity, title, id, choices.get(which)))
                .setNegativeButton(R.string.FocusCancel, null).create());
    }

    private static void confirm(BaseFragment fragment, Activity activity, String title, long id, String text) {
        fragment.showDialog(new AlertDialog.Builder(activity, R.style.FocusTimePickerTheme)
                .setTitle(title)
                .setMessage(text)
                .setNegativeButton(R.string.FocusCancel, null)
                .setPositiveButton(R.string.Send, (dialog, which) -> {
                    int account = fragment.getCurrentAccount();
                    if (recipient(account, id) == null) {
                        Toast.makeText(activity, R.string.FocusRecipientUnavailable, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (FocusStore.forAccount(account).reason(id) == FocusPolicy.Reason.NONE) {
                        Toast.makeText(activity, R.string.FocusAvailable, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        SendMessagesHelper.SendMessageParams params = SendMessagesHelper.SendMessageParams.of(text, id);
                        params.notify = true;
                        params.searchLinks = false;
                        SendMessagesHelper.getInstance(account).sendMessage(params);
                        Toast.makeText(activity, R.string.FocusMessageQueued, Toast.LENGTH_SHORT).show();
                    } catch (RuntimeException error) {
                        FileLog.e(error);
                        Toast.makeText(activity, R.string.FocusSendFailed, Toast.LENGTH_SHORT).show();
                    }
                }).create());
    }
}
