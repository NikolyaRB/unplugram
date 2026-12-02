package org.telegram.ui.Focus;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusStore;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;

/** A blocked navigation never constructs the original chat's message views. */
public final class FocusBlockedActivity extends FocusScreenActivity {
    private final long dialogId;
    private final Bundle originalArguments;
    private TextView state;
    private TextView usage;
    private boolean resumed;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (!resumed || state == null) return;
            FocusStore store = FocusStore.forAccount(currentAccount);
            state.setText(FocusViews.blockedText(state.getContext(), store, dialogId));
            usage.setText(FocusViews.usage(state.getContext(), store, dialogId));
            AndroidUtilities.runOnUIThread(this, 1000);
        }
    };

    public FocusBlockedActivity(int account, long dialogId, Bundle args) {
        setCurrentAccount(account);
        this.dialogId = dialogId;
        originalArguments = new Bundle(args);
    }

    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusTitle));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        FocusStore store = FocusStore.forAccount(currentAccount);
        LinearLayout column = FocusViews.column(context);
        FocusViews.label(column, R.string.FocusModeLabel);
        FocusViews.text(column, context.getString(R.string.FocusPauseTitle), 30, true);
        LinearLayout details = FocusViews.card(column);
        FocusViews.text(details, store.title(dialogId), 21, true);
        state = FocusViews.text(details, FocusViews.blockedText(context, store, dialogId), 17, false);
        usage = FocusViews.muted(details, FocusViews.usage(context, store, dialogId), 15);
        FocusViews.muted(column, context.getString(R.string.FocusCombinedHint), 14);
        FocusViews.primaryButton(column, R.string.FocusBack, this::finishFragment);
        FocusViews.button(column, R.string.FocusEmergency, () -> {
            store.openTemporarily(dialogId);
            openChat();
            Toast.makeText(context, R.string.FocusEmergencyGranted, Toast.LENGTH_LONG).show();
        });
        FocusViews.muted(column, context.getString(R.string.FocusEmergencyHint), 13);
        FocusViews.button(column, R.string.FocusShare,
                () -> presentFragment(new FocusFriendsActivity(currentAccount, true)));
        FocusViews.button(column, R.string.FocusRetry, () -> {
            if (store.reason(dialogId) != FocusPolicy.Reason.NONE) {
                Toast.makeText(context, FocusViews.blockedText(context, store, dialogId), Toast.LENGTH_LONG).show();
                return;
            }
            openChat();
        });
        FocusViews.button(column, R.string.FocusEdit,
                () -> presentFragment(store.reason(dialogId) == FocusPolicy.Reason.SCENARIO ? new FocusScenariosActivity(currentAccount) : new FocusSettingsActivity(currentAccount, dialogId, store.title(dialogId))));
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        scroll.addView(column);
        fragmentView = scroll;
        return finishScreen(scroll);
    }

    private void openChat() {
        ChatActivity chat = new ChatActivity(new Bundle(originalArguments));
        chat.setCurrentAccount(currentAccount);
        presentFragment(chat, true);
    }

    @Override public void onResume() {
        super.onResume();
        resumed = true;
        AndroidUtilities.cancelRunOnUIThread(refresh);
        refresh.run();
    }

    @Override public void onPause() {
        resumed = false;
        AndroidUtilities.cancelRunOnUIThread(refresh);
        super.onPause();
    }

    @Override public void onFragmentDestroy() {
        resumed = false;
        AndroidUtilities.cancelRunOnUIThread(refresh);
        super.onFragmentDestroy();
    }
}
