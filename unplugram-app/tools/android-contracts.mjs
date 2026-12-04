// Compile-only Telegram contracts. Android UI types come from the real API 36 android.jar.
// These do not emulate Telegram or claim to replace an Android application build.
import fs from 'node:fs';
import path from 'node:path';
const root = path.resolve(import.meta.dirname, '..');
const output = path.join(root, 'focus-tests', 'android-contracts');
const write = (file, source) => {
  const target = path.join(output, file);
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.writeFileSync(target, source);
};
const strings = fs.readFileSync(path.join(root, 'telegram-android/TMessagesProj/src/main/res/values/focus_strings.xml'), 'utf8');
const names = [...strings.matchAll(/<string name="(\w+)"/g)].map(match => match[1]);
write('org/telegram/messenger/R.java', `package org.telegram.messenger;
public final class R {
  public static final class string { ${names.map((name, i) => `public static final int ${name}=${i + 1};`).join('\n')} }
  public static final class drawable { public static final int ic_ab_back=1; }
  public static final class style { public static final int FocusTimePickerTheme=1; }
}`);
write('org/telegram/messenger/ApplicationLoader.java', `package org.telegram.messenger;
public class ApplicationLoader { public static android.content.Context applicationContext; }`);
write('org/telegram/messenger/LiteMode.java', `package org.telegram.messenger;
public class LiteMode {
 public static boolean isEclipseSmoothScrolling() { return true; }
 public static void setEclipseSmoothScrolling(boolean enabled) {}
}`);
write('org/telegram/messenger/UserConfig.java', `package org.telegram.messenger;
public class UserConfig {
  public static int selectedAccount;
  public static UserConfig getInstance(int account) { return null; }
  public long getClientUserId() { return 0; }
}`);
write('org/telegram/messenger/FileLog.java', `package org.telegram.messenger;
public class FileLog { public static void e(Throwable error) {} }`);
write('org/telegram/messenger/DialogObject.java', `package org.telegram.messenger;
public class DialogObject {
  public static long makeEncryptedDialogId(long id) { return 0; }
  public static boolean isEncryptedDialog(long id) { return false; }
  public static int getEncryptedChatId(long id) { return 0; }
}`);
write('org/telegram/tgnet/TLRPC.java', `package org.telegram.tgnet;
public class TLRPC {
  public static class EncryptedChat { public long user_id; }
  public static class User { public boolean bot, deleted; }
  public static class Chat { public String title; }
}`);
write('org/telegram/messenger/UserObject.java', `package org.telegram.messenger;
public class UserObject { public static String getUserName(org.telegram.tgnet.TLRPC.User user) { return null; } }`);
write('org/telegram/messenger/MessagesController.java', `package org.telegram.messenger;
public class MessagesController {
  public static MessagesController getInstance(int account) { return null; }
  public org.telegram.tgnet.TLRPC.EncryptedChat getEncryptedChat(int id) { return null; }
  public org.telegram.tgnet.TLRPC.User getUser(long id) { return null; }
  public org.telegram.tgnet.TLRPC.Chat getChat(long id) { return null; }
}`);
write('org/telegram/messenger/ChatObject.java', `package org.telegram.messenger;
public class ChatObject { public static boolean isChannelAndNotMegaGroup(org.telegram.tgnet.TLRPC.Chat chat) { return false; } }`);
write('org/telegram/messenger/SendMessagesHelper.java', `package org.telegram.messenger;
public class SendMessagesHelper {
  public static SendMessagesHelper getInstance(int account) { return null; }
  public void sendMessage(SendMessageParams params) {}
  public static class SendMessageParams {
    public boolean notify, searchLinks;
    public static SendMessageParams of(String text, long id) { return null; }
  }
}`);
write('org/telegram/messenger/AndroidUtilities.java', `package org.telegram.messenger;
public class AndroidUtilities {
  public static int statusBarHeight, navigationBarHeight;
  public static int dp(float value) { return 0; }
  public static void runOnUIThread(Runnable action) {}
  public static void runOnUIThread(Runnable action, long delay) {}
  public static void cancelRunOnUIThread(Runnable action) {}
  public static void hideKeyboard(android.view.View view) {}
}`);
write('org/telegram/ui/ActionBar/Theme.java', `package org.telegram.ui.ActionBar;
public class Theme {
  public static final int key_windowBackgroundWhite=1, key_windowBackgroundGray=2,
      key_windowBackgroundWhiteBlackText=3, key_windowBackgroundWhiteBlueText=4,
      key_windowBackgroundWhiteGrayText=5;
  public static int getColor(int key) { return 0; }
  public static int selectedAutoNightType, AUTO_NIGHT_TYPE_NONE;
  public interface ResourcesProvider {}
  public static class ThemeInfo {}
  public static void selectEclipseTheme() {}
}`);
write('org/telegram/ui/ActionBar/ActionBar.java', `package org.telegram.ui.ActionBar;
public class ActionBar {
  public void setTitle(CharSequence text) {}
  public void setBackButtonImage(int id) {}
  public void setBackgroundColor(int color) {}
  public void setTitleColor(int color) {}
  public void setItemsColor(int color, boolean actionMode) {}
  public void setItemsBackgroundColor(int color, boolean actionMode) {}
  public ActionBarMenu createMenu() { return null; }
  public void setActionBarMenuOnItemClick(ActionBarMenuOnItemClick listener) {}
  public static class ActionBarMenuOnItemClick { public void onItemClick(int id) {} }
}`);
write('org/telegram/ui/ActionBar/ActionBarMenu.java', `package org.telegram.ui.ActionBar;
public class ActionBarMenu { public Object addItem(int id, CharSequence label) { return null; } }`);
write('org/telegram/ui/ActionBar/BaseFragment.java', `package org.telegram.ui.ActionBar;
public class BaseFragment {
  protected int currentAccount;
  protected ActionBar actionBar;
  protected Theme.ResourcesProvider resourceProvider;
  public boolean isSupportEdgeToEdge() { return false; }
  public void setHasOwnBackground(boolean own) {}
  protected org.telegram.ui.Components.SectionsScrollView getScrollViewForSimpleGlass() { return null; }
  protected android.view.View fragmentView;
  public void setCurrentAccount(int account) {}
  public int getCurrentAccount() { return 0; }
  public org.telegram.messenger.MessagesController getMessagesController() { return null; }
  public android.os.Bundle getArguments() { return null; }
  public android.app.Activity getParentActivity() { return null; }
  public android.view.View getFragmentView() { return null; }
  public android.view.View createView(android.content.Context context) { return null; }
  public boolean isLastFragment() { return true; }
  public boolean isInPreviewMode() { return false; }
  public boolean presentFragment(BaseFragment fragment) { return true; }
  public boolean presentFragment(BaseFragment fragment, boolean removeLast) { return true; }
  public void finishFragment() {}
  public void onResume() {}
  public void onPause() {}
  public void onFragmentDestroy() {}
  public void startActivityForResult(android.content.Intent intent, int code) {}
  public void onActivityResultFragment(int code, int result, android.content.Intent data) {}
}`);
write('org/telegram/ui/ChatActivity.java', `package org.telegram.ui;
public class ChatActivity extends org.telegram.ui.ActionBar.BaseFragment {
  public ChatActivity(android.os.Bundle args) {}
  public void updateFocusCounter(String label, String description) {}
}`);
write('org/telegram/ui/LaunchActivity.java', `package org.telegram.ui;
public class LaunchActivity extends android.app.Activity {}`);
write('org/telegram/messenger/MessagesStorage.java', `package org.telegram.messenger;
public class MessagesStorage { public static class TopicKey { public long dialogId; } }`);
write('org/telegram/ui/TopicsFragment.java', `package org.telegram.ui;
public class TopicsFragment extends org.telegram.ui.ActionBar.BaseFragment {}`);
write('org/telegram/ui/DialogsActivity.java', `package org.telegram.ui;
public class DialogsActivity extends org.telegram.ui.ActionBar.BaseFragment {
  public DialogsActivity(android.os.Bundle args) {}
  public void setDelegate(DialogsActivityDelegate delegate) {}
  public interface DialogsActivityDelegate {
    boolean didSelectDialogs(DialogsActivity fragment,
      java.util.ArrayList<org.telegram.messenger.MessagesStorage.TopicKey> selected,
      CharSequence message, boolean param, boolean notify, int date, int repeat, TopicsFragment topics);
  }
}`);
console.log(`Generated compile-only contracts and ${names.length} resource IDs`);
write('org/telegram/messenger/Utilities.java', 'package org.telegram.messenger; public class Utilities { public static DispatchQueue globalQueue; public static class DispatchQueue { public void postRunnable(Runnable action) {} } }');

write('org/telegram/ui/Components/SectionsScrollView.java', `package org.telegram.ui.Components;
public class SectionsScrollView extends android.widget.ScrollView {
 public SectionsScrollView(android.content.Context c, android.widget.LinearLayout content, org.telegram.ui.ActionBar.Theme.ResourcesProvider resources, boolean padding) { super(c); }
 public void onScroll(Runnable listener) {}
 public void setDrawBackground(boolean value) {}
}`);

write('org/telegram/ui/Components/RecyclerListView.java', `package org.telegram.ui.Components;
public class RecyclerListView { public static final String TAG_NOT_SECTION = "not_section"; }`);
