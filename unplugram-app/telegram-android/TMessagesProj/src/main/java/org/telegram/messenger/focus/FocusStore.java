package org.telegram.messenger.focus;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.json.JSONObject;
import org.json.JSONArray;
import org.telegram.messenger.AndroidUtilities;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Collections;
import java.util.Objects;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

import java.util.Calendar;
import java.util.Map;
import java.util.TimeZone;
import java.util.TreeMap;

/** Local preferences, isolated by Telegram user ID so reusing an account slot does not leak rules. */
public final class FocusStore {
    private final SharedPreferences preferences;
    private final int account;
    private final String identity;
    private final Pending pending;
    private final Map<Long, String> ruleSources = new HashMap<>();
    private final Map<Long, FocusRule> ruleCache = new HashMap<>();
    private String scenarioSource;
    private List<FocusScenario> scenarioCache = Collections.emptyList();
    private static final Map<String, Pending> PENDING = new HashMap<>();
    private static final class Pending {
        final SharedPreferences preferences;
        final Map<String, Long> delta = new HashMap<>();
        final Runnable write = this::flush;
        boolean queued;
        Pending(SharedPreferences preferences) { this.preferences = preferences; }
        synchronized long read(String key) { return preferences.getLong(key, 0) + delta.getOrDefault(key, 0L); }
        synchronized void add(String key, long millis) { delta.put(key, delta.getOrDefault(key, 0L) + millis); }
        synchronized void queue() {
            if (!queued) { queued = true; AndroidUtilities.runOnUIThread(write, 5000); }
        }
        synchronized void flush() {
            AndroidUtilities.cancelRunOnUIThread(write); queued = false;
            if (delta.isEmpty()) return;
            SharedPreferences.Editor editor = preferences.edit();
            for (Map.Entry<String, Long> e : delta.entrySet()) editor.putLong(e.getKey(), preferences.getLong(e.getKey(), 0) + e.getValue());
            delta.clear(); editor.apply();
        }
    }
    public void flushUsage() { pending.flush(); }


    private FocusStore(int account) {
        this.account = account;
        long userId = UserConfig.getInstance(account).getClientUserId();
        identity = "focus_v1_" + account + "_" + userId;
        preferences = ApplicationLoader.applicationContext.getSharedPreferences(identity, Context.MODE_PRIVATE);
        synchronized (PENDING) {
            Pending existing = PENDING.get(identity);
            if (existing == null) { existing = new Pending(preferences); PENDING.put(identity, existing); }
            pending = existing;
        }
    }

    public static FocusStore forAccount(int account) { return new FocusStore(account); }

    public boolean controlsEnabled() { return preferences.getBoolean("controls_enabled", true); }

    public boolean purposeEnabled() { return preferences.getBoolean("purpose_enabled", false); }

    public void setPurposeEnabled(boolean enabled) { preferences.edit().putBoolean("purpose_enabled", enabled).apply(); }

    public void setControlsEnabled(boolean enabled) {
        preferences.edit().putBoolean("controls_enabled", enabled).apply();
    }

    public int channelMinutes() { return preferences.getInt("channel_minutes", 0); }

    public void setChannelMinutes(int minutes) {
        if (minutes < 0 || minutes > 1440) throw new IllegalArgumentException("Invalid channel budget");
        preferences.edit().putInt("channel_minutes", minutes).apply();
    }

    public boolean channel(long id) {
        if (id >= 0 || DialogObject.isEncryptedDialog(id)) return false;
        TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-id);
        if (chat == null) return preferences.getBoolean("channel_" + id, false);
        boolean value = ChatObject.isChannelAndNotMegaGroup(chat);
        if (preferences.getBoolean("channel_" + id, false) != value) {
            preferences.edit().putBoolean("channel_" + id, value).apply();
        }
        return value;
    }

    public long channelUsed(long now) {
        return pending.read("usage_channels_" + FocusPolicy.dayKey(now, TimeZone.getDefault()));
    }

    public boolean tracked(long id) { return rule(id).enabled || channelMinutes() > 0 && channel(id); }

    public FocusBudget budget(long id) {
        long now = System.currentTimeMillis();
        return FocusBudget.choose(rule(id), used(id, now), channel(id), channelMinutes(), channelUsed(now));
    }

    public long temporaryRemaining(long id) {
        if (!temporary(id)) return 0;
        long wall = System.currentTimeMillis() - preferences.getLong("temporary_wall_" + id, 0);
        long elapsed = SystemClock.elapsedRealtime() - preferences.getLong("temporary_elapsed_" + id, 0);
        return Math.max(0, FocusAccess.EMERGENCY_MILLIS - Math.max(wall, elapsed));
    }

    public void openTemporarily(long id) {
        preferences.edit().putLong("temporary_wall_" + id, System.currentTimeMillis())
                .putLong("temporary_elapsed_" + id, SystemClock.elapsedRealtime()).apply();
    }

    public boolean temporary(long id) {
        return FocusAccess.temporaryActive(preferences.getLong("temporary_wall_" + id, 0),
                preferences.getLong("temporary_elapsed_" + id, -1), System.currentTimeMillis(), SystemClock.elapsedRealtime());
    }

    public Map<Long, String> friends() {
        Map<Long, String> result = new TreeMap<>();
        for (String key : preferences.getAll().keySet()) {
            if (!key.startsWith("friend_name_")) continue;
            try { result.put(Long.parseLong(key.substring(12)), preferences.getString(key, "")); }
            catch (NumberFormatException ignored) { }
        }
        return result;
    }

    public void addFriend(long id, String title) {
        if (id <= 0 || DialogObject.isEncryptedDialog(id)) throw new IllegalArgumentException("Personal chats only");
        if (!friends().containsKey(id) && friends().size() >= FocusMessagePlan.MAX_FRIENDS) {
            throw new IllegalArgumentException("Too many friends");
        }
        preferences.edit().putString("friend_name_" + id, title).apply();
    }

    public void removeFriend(long id) {
        preferences.edit().remove("friend_name_" + id).remove("friend_text_" + id).apply();
    }

    public List<String> messageTemplates(String fallback) {
        String saved = preferences.getString("message_templates", null);
        if (saved != null) {
            try {
                JSONArray array = new JSONArray(saved);
                List<String> drafts = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) drafts.add(array.getString(i));
                return FocusMessagePlan.templates(drafts);
            } catch (Exception error) {
                FileLog.e(error);
            }
        }
        String previous = preferences.getString("share_message", fallback);
        return FocusMessagePlan.templates(Collections.singletonList(previous));
    }

    public String friendMessage(long id) { return preferences.getString("friend_text_" + id, ""); }

    public void saveMessageTemplates(List<String> drafts, Map<Long, String> custom) {
        JSONArray templates = new JSONArray(FocusMessagePlan.templates(drafts));
        SharedPreferences.Editor editor = preferences.edit().putString("message_templates", templates.toString());
        for (Map.Entry<Long, String> entry : custom.entrySet()) {
            String text = entry.getValue().trim();
            if (!text.isEmpty()) FocusMessagePlan.checked(text);
            editor.putString("friend_text_" + entry.getKey(), text);
        }
        editor.apply();
    }

    public FocusRule rule(long dialogId) {
        String saved = preferences.getString("rule_" + dialogId, null);
        if (ruleCache.containsKey(dialogId) && Objects.equals(saved, ruleSources.get(dialogId))) return ruleCache.get(dialogId);
        FocusRule rule = FocusRule.disabled();
        if (saved != null) try {
            JSONObject json = new JSONObject(saved);
            rule = new FocusRule(json.getBoolean("enabled"), json.getInt("dailyMinutes"), json.getBoolean("schedule"), json.getInt("start"), json.getInt("end"), json.getInt("days"));
        } catch (Exception error) { FileLog.e(error); }
        ruleSources.put(dialogId, saved); ruleCache.put(dialogId, rule);
        return rule;
    }

    public List<FocusScenario> scenarios() {
        String source = preferences.getString("scenarios_v1", "[]");
        if (source.equals(scenarioSource)) return scenarioCache;
        List<FocusScenario> rows = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(source);
            for (int i = 0; i < Math.min(array.length(), 32); i++) try {
                JSONObject j = array.getJSONObject(i);
                Map<Long, String> chats = new LinkedHashMap<>();
                JSONArray selected = j.getJSONArray("dialogs");
                for (int n = 0; n < Math.min(selected.length(), 500); n++) {
                    JSONObject chat = selected.getJSONObject(n); chats.put(chat.getLong("id"), chat.getString("title"));
                }
                rows.add(new FocusScenario(j.getString("id"), j.getString("name"), FocusScenario.Scope.valueOf(j.getString("scope")),
                    j.getBoolean("enabled"), j.getBoolean("manual"), j.getBoolean("schedule"), j.getInt("start"), j.getInt("end"), j.getInt("days"), j.optLong("suppressed", 0), chats));
            } catch (Exception error) { FileLog.e(error); }
        } catch (Exception error) { FileLog.e(error); }
        scenarioSource = source; scenarioCache = Collections.unmodifiableList(rows); return scenarioCache;
    }
    public void saveScenario(FocusScenario scenario) {
        List<FocusScenario> rows = new ArrayList<>(scenarios());
        int found = -1; for (int i = 0; i < rows.size(); i++) if (rows.get(i).id.equals(scenario.id)) found = i;
        if (found >= 0) rows.set(found, scenario);
        else { if (rows.size() >= 32) throw new IllegalArgumentException("Maximum 32 scenarios"); rows.add(scenario); }
        writeScenarios(rows);
    }
    public void deleteScenario(String id) {
        List<FocusScenario> rows = new ArrayList<>(scenarios());
        rows.removeIf(row -> row.id.equals(id)); writeScenarios(rows);
    }
    private void writeScenarios(List<FocusScenario> rows) {
        try {
            JSONArray array = new JSONArray();
            for (FocusScenario row : rows) {
                JSONObject j = new JSONObject(); j.put("id", row.id); j.put("name", row.name); j.put("scope", row.scope.name());
                j.put("enabled", row.enabled); j.put("manual", row.manualActive); j.put("schedule", row.scheduleEnabled);
                j.put("start", row.startMinute); j.put("end", row.endMinute); j.put("days", row.weekdays); j.put("suppressed", row.suppressedUntil);
                JSONArray dialogs = new JSONArray();
                for (Map.Entry<Long, String> chat : row.dialogs.entrySet()) { JSONObject c = new JSONObject(); c.put("id", chat.getKey()); c.put("title", chat.getValue()); dialogs.put(c); }
                j.put("dialogs", dialogs); array.put(j);
            }
            preferences.edit().putString("scenarios_v1", array.toString()).apply();
        } catch (Exception error) { throw new IllegalStateException("Cannot save scenarios", error); }
    }
    public FocusScenario activeScenario(long dialogId) {
        if (!controlsEnabled()) return null;
        long now = System.currentTimeMillis(); TimeZone zone = TimeZone.getDefault();
        boolean channel = channel(dialogId);
        for (FocusScenario row : scenarios()) if (row.includes(dialogId, channel) && row.active(now, zone)) return row;
        return null;
    }

    public void save(long dialogId, String title, FocusRule rule) {
        try {
            JSONObject json = new JSONObject();
            json.put("enabled", rule.enabled);
            json.put("dailyMinutes", rule.dailyLimitMinutes);
            json.put("schedule", rule.scheduleEnabled);
            json.put("start", rule.startMinute);
            json.put("end", rule.endMinute);
            json.put("days", rule.weekdays);
            preferences.edit().putString("rule_" + dialogId, json.toString())
                    .putString("title_" + dialogId, title).apply();
        } catch (Exception error) {
            throw new IllegalStateException("Unable to encode focus rule", error);
        }
    }

    public String title(long dialogId) {
        String saved = preferences.getString("title_" + dialogId, null);
        if (saved != null) return saved;
        if (DialogObject.isEncryptedDialog(dialogId)) {
            TLRPC.EncryptedChat secret = MessagesController.getInstance(account).getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
            TLRPC.User user = secret == null ? null : MessagesController.getInstance(account).getUser(secret.user_id);
            if (user != null) return UserObject.getUserName(user);
        } else if (dialogId < 0) {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
            if (chat != null) return chat.title;
        } else {
            TLRPC.User user = MessagesController.getInstance(account).getUser(dialogId);
            if (user != null) return UserObject.getUserName(user);
        }
        return Long.toString(dialogId);
    }

    public Map<Long, String> dialogs() {
        Map<Long, String> result = new TreeMap<>();
        for (String key : preferences.getAll().keySet()) {
            if (key.startsWith("rule_")) {
                try {
                    long id = Long.parseLong(key.substring(5));
                    result.put(id, title(id));
                } catch (NumberFormatException ignored) { }
            }
        }
        return result;
    }

    public long used(long dialogId, long now) {
        return pending.read(usageKey(dialogId, FocusPolicy.dayKey(now, TimeZone.getDefault())));
    }

    public void addUsage(long dialogId, String day, long millis) {
        if (millis <= 0) return;
        pending.add(usageKey(dialogId, day), millis);
        if (channelMinutes() > 0 && channel(dialogId)) pending.add("usage_channels_" + day, millis);
        pending.queue();
    }

    public FocusPolicy.Reason reason(long dialogId) {
        long now = System.currentTimeMillis();
        if (controlsEnabled() && !temporary(dialogId) && activeScenario(dialogId) != null) return FocusPolicy.Reason.SCENARIO;
        return FocusAccess.evaluate(controlsEnabled(), temporary(dialogId), channel(dialogId), channelMinutes(),
                channelUsed(now), rule(dialogId), used(dialogId, now), now, TimeZone.getDefault());
    }

    public void prune() {
        String today = FocusPolicy.dayKey(System.currentTimeMillis(), TimeZone.getDefault());
        if (today.equals(preferences.getString("last_prune_day", ""))) return;
        flushUsage();
        Calendar cutoff = Calendar.getInstance();
        cutoff.add(Calendar.DAY_OF_MONTH, -7);
        String oldest = FocusPolicy.dayKey(cutoff.getTimeInMillis(), cutoff.getTimeZone());
        SharedPreferences.Editor editor = preferences.edit().putString("last_prune_day", today);
        for (String key : preferences.getAll().keySet()) {
            if (key.startsWith("usage_") && key.length() >= 10
                    && key.substring(key.length() - 10).compareTo(oldest) < 0) editor.remove(key);
        }
        editor.apply();
    }

    private String usageKey(long dialogId, String day) { return "usage_" + dialogId + "_" + day; }
}
