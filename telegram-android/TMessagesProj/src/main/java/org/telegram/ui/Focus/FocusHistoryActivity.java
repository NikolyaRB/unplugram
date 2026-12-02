package org.telegram.ui.Focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.focus.FocusHistory;
import org.telegram.messenger.focus.FocusVisit;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.SimpleTimeZone;

/** Local journal and Android document-picker XLSX export. Never shares to another person. */
public final class FocusHistoryActivity extends FocusScreenActivity {
    private static final int EXPORT = 5841;
    private LinearLayout column;
    private long throughId;
    private Button exportButton;
    private boolean exporting;
    public FocusHistoryActivity(int account) { setCurrentAccount(account); }
    @Override public View createView(Context context) {
        FocusViews.actionBar(actionBar);
        actionBar.setTitle(context.getString(R.string.FocusHistoryTitle));
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(FocusViews.BACKGROUND);
        column = FocusViews.column(context);
        scroll.addView(column);
        fragmentView = scroll;
        render();
        return finishScreen(scroll);
    }
    @Override public void onResume() { super.onResume(); if (column != null) render(); }
    private void render() {
        Context context = column.getContext();
        column.removeAllViews();
        FocusViews.text(column, context.getString(R.string.FocusHistoryTitle), 26, true);
        FocusViews.muted(column, context.getString(R.string.FocusHistoryHint), 14);
        try (FocusHistory history = FocusHistory.forAccount(currentAccount)) {
            long count = history.count();
            FocusViews.text(column, context.getString(R.string.FocusHistoryCount, count), 18, true);
            exportButton = FocusViews.primaryButton(column, R.string.FocusExportXlsx, this::chooseDestination);
            exportButton.setEnabled(count > 0 && !exporting);
            exportButton.setAlpha(exportButton.isEnabled() ? 1 : 0.45f);
            if (count == 0) FocusViews.muted(FocusViews.card(column), context.getString(R.string.FocusHistoryEmpty), 15);
            for (FocusVisit visit : history.recent()) {
                LinearLayout card = FocusViews.card(column);
                SimpleDateFormat format = new SimpleDateFormat("dd.MM.yyyy · HH:mm:ss", Locale.getDefault());
                format.setTimeZone(new SimpleTimeZone(visit.offsetMinutes * 60_000, visit.zone));
                FocusViews.muted(card, format.format(new Date(visit.timestamp)), 13);
                FocusViews.text(card, visit.purpose, 18, false);
            }
            if (count > 100) FocusViews.muted(column, context.getString(R.string.FocusHistoryRecentHint), 13);
            if (count > 0) FocusViews.button(column, R.string.FocusClearHistory, () ->
                    new AlertDialog.Builder(context, R.style.FocusTimePickerTheme)
                            .setTitle(R.string.FocusClearHistory)
                            .setMessage(R.string.FocusClearHistoryConfirm)
                            .setNegativeButton(R.string.FocusCancel, null)
                            .setPositiveButton(R.string.FocusDelete, (dialog, which) -> {
                                try (FocusHistory writable = FocusHistory.forAccount(currentAccount)) { writable.clearHistory(); }
                                catch (Exception error) { Toast.makeText(context, R.string.FocusHistoryBusy, Toast.LENGTH_LONG).show(); }
                                render();
                            }).show());
        } catch (Exception error) {
            FileLog.e(error);
            FocusViews.muted(column, context.getString(R.string.FocusHistoryReadError), 15);
        }
    }
    private void chooseDestination() {
        if (exporting) return;
        try (FocusHistory history = FocusHistory.forAccount(currentAccount)) { throughId = history.lastId(); }
        if (throughId == 0) return;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        intent.putExtra(Intent.EXTRA_TITLE, "Eclipse-goals-" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date()) + ".xlsx");
        try { startActivityForResult(intent, EXPORT); }
        catch (Exception error) { FileLog.e(error); Toast.makeText(column.getContext(), R.string.FocusExportError, Toast.LENGTH_LONG).show(); }
    }
    @Override public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode != EXPORT || resultCode != Activity.RESULT_OK || data == null || data.getData() == null || exporting) return;
        final Uri uri = data.getData();
        final Context context = column.getContext().getApplicationContext();
        final long cutoff = throughId;
        exporting = true;
        exportButton.setEnabled(false);
        Utilities.globalQueue.postRunnable(() -> {
            boolean success = false;
            try (FocusHistory history = FocusHistory.forAccount(currentAccount);
                 OutputStream stream = context.getContentResolver().openOutputStream(uri, "w")) {
                if (stream == null) throw new java.io.IOException("No writable document");
                history.export(stream, cutoff > 0 ? cutoff : history.lastId());
                success = true;
            } catch (Exception error) { FileLog.e(error); }
            final boolean done = success;
            AndroidUtilities.runOnUIThread(() -> {
                exporting = false;
                Toast.makeText(context, done ? R.string.FocusExportDone : R.string.FocusExportError, Toast.LENGTH_LONG).show();
                if (column != null && getParentActivity() != null) render();
            });
        });
    }
}
