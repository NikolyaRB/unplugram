package org.telegram.ui.Focus;

import android.os.Bundle;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;

/** Shared navigation gate: applies to list taps, search results, previews and notification routes. */
public final class FocusNavigation {
    private FocusNavigation() { }

    public static BaseFragment guard(BaseFragment candidate) {
        if (!(candidate instanceof ChatActivity)) return candidate;
        Bundle args = candidate.getArguments();
        if (args == null) return candidate;
        long id = dialogId(args);
        if (id == 0 || FocusStore.forAccount(candidate.getCurrentAccount()).reason(id) == FocusPolicy.Reason.NONE) {
            return candidate;
        }
        return new FocusBlockedActivity(candidate.getCurrentAccount(), id, args);
    }

    private static long dialogId(Bundle args) {
        long chat = args.getLong("chat_id", 0);
        if (chat != 0) return -chat;
        long user = args.getLong("user_id", 0);
        if (user != 0) return user;
        int encrypted = args.getInt("enc_id", 0);
        return encrypted == 0 ? 0 : DialogObject.makeEncryptedDialogId(encrypted);
    }
}
