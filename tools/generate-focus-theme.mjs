// Build a complete monochrome palette from Telegram's Night theme and default color table.
// Keep text contrast and alpha values; explicit overrides define the core visual hierarchy.
import fs from 'node:fs';
import path from 'node:path';
const root = path.resolve(import.meta.dirname, '../telegram-android/TMessagesProj/src/main');
const colorsSource = fs.readFileSync(path.join(root, 'java/org/telegram/ui/ActionBar/ThemeColors.java'), 'utf8');
const night = fs.readFileSync(path.join(root, 'assets/night.attheme'), 'utf8');
const defaults = new Map();
const constants = new Map([['TELEGRAM_COLOR', 0xff229af0], ['TELEGRAM_COLOR_TEXT', 0xff298acf],
  ['DEFAULT_BLACK_TEXT', 0xff1a1d21], ['Color.WHITE', 0xffffffff], ['Color.BLACK', 0xff000000], ['Color.TRANSPARENT', 0]]);
const serializedNames = new Map([...colorsSource.matchAll(/colorKeysMap\.put\(key_(\w+),\s*"([^"]+)"\)/g)]
  .map(([, key, name]) => [key, name]));
const internalNames = new Map([...serializedNames].map(([key, name]) => [name, key]));
const legacy = new Map([['dialogs_nameEncrypted','chats_secretName'], ['dialogs_messageName','chats_nameMessage'],
  ['dialogs_floatingButton','chats_actionBackground'], ['dialogs_floatingButtonIcon','chats_actionIcon'],
  ['dialogs_floatingButtonPressed','chats_actionPressedBackground'], ['dialogs_countText','chats_unreadCounterText']]);
function resolve(value) {
  value = value.trim();
  if (/^-?\d+$/.test(value) || /^0x[\da-f]+$/i.test(value)) return Number(value) >>> 0;
  if (constants.has(value)) return constants.get(value);
  const ref = value.match(/^defaultColors\[key_(\w+)\]$/);
  if (ref) return defaults.get(ref[1]);
  const alpha = value.match(/^ColorUtils\.setAlphaComponent\(defaultColors\[key_(\w+)\],\s*(\d+)\)$/);
  if (alpha && defaults.has(alpha[1])) return ((Number(alpha[2]) << 24) | (defaults.get(alpha[1]) & 0xffffff)) >>> 0;
}
const assignments = [...colorsSource.matchAll(/defaultColors\[key_(\w+)\]\s*=\s*([^;]+);/g)];
for (let pass = 0; pass < 3; pass++) for (const [, key, value] of assignments) {
  const color = resolve(value);
  if (color !== undefined) defaults.set(key, color);
}
const nightColors = new Map();
for (const line of night.split(/\r?\n/)) {
  const entry = line.match(/^(\w+)=(#?[\da-fA-F-]+)$/);
  if (!entry) continue;
  const value = entry[2].startsWith('#') ? parseInt(entry[2].slice(1), 16) : Number(entry[2]);
  const key = internalNames.get(entry[1]) ?? legacy.get(entry[1]) ?? entry[1].replace(/^dialogs_/, 'chats_');
  if (Number.isFinite(value) && serializedNames.has(key)) nightColors.set(key, value >>> 0);
}
const palette = { background: 0xff0f1114, surface: 0xff191b20, raised: 0xff24282e,
  border: 0xff3b4047, text: 0xfffafaf8, muted: 0xffb9bdc5, subtle: 0xff777d88,
  milk: 0xfff5f5f2, ink: 0xff090a0c, incoming: 0xff1f2227, outgoing: 0xff2f343b };
const result = new Map();
const luma = c => 0.2126 * ((c >>> 16) & 255) + 0.7152 * ((c >>> 8) & 255) + 0.0722 * (c & 255);
const withAlpha = (source, color) => ((source & 0xff000000) | (color & 0xffffff)) >>> 0;
function warm(color) {
  const y = Math.round(8 + luma(color) * 0.95);
  return ((color & 0xff000000) | (y<<16) | (y<<8) | y) >>> 0;
}
for (const key of new Set([...defaults.keys(), ...nightColors.keys()])) {
  const fromNight = nightColors.has(key);
  const color = fromNight ? nightColors.get(key) : defaults.get(key);
  if (key === 'wallpaperFileOffset') continue;
  if (/rotation$/i.test(key)) { result.set(key, color); continue; }
  if (color === 0) { result.set(key, 0); continue; }
  let mapped = warm(color);
  if (!fromNight && (color >>> 24) > 128) {
    if (/Text|Title|Subtitle|Hint|Icon|Link|Header|Description|Name|Value|Arrow|Check|Time|Label/i.test(key)
        && !/Background|Bubble|Gradient|Selector|Shadow/i.test(key)) {
      mapped = withAlpha(color, /Gray|Hint|Subtitle|Secondary|Time|Disabled/i.test(key) ? palette.muted : palette.text);
    } else if (/Background|Bubble|Gradient|Panel|Surface/i.test(key)) {
      mapped = withAlpha(color, palette.surface);
    }
  }
  if (/avatar_background/i.test(key)) mapped = withAlpha(color, 0xff44474d);
  if (/premiumGradient|stories_circle/i.test(key)) mapped = withAlpha(color, palette.muted);
  result.set(key, mapped);
}
function set(keys, color) { for (const key of keys.split(' ')) result.set(key, color); }
set('windowBackgroundWhite dialogBackground windowBackgroundUnchecked', palette.surface);
set('windowBackgroundGray chat_wallpaper actionBarDefault actionBarActionModeDefault', palette.background);
set('actionBarDefaultArchived actionBarDefaultSubmenuBackground chat_messagePanelBackground chat_emojiPanelBackground', palette.surface);
set('actionBarDefaultTitle actionBarDefaultIcon actionBarDefaultSearch actionBarDefaultSubmenuItem actionBarDefaultSubmenuItemIcon', palette.text);
set('windowBackgroundWhiteBlackText dialogTextBlack chat_messageTextIn chat_messageTextOut chat_messagePanelText chat_emojiPanelIconSelected', palette.text);
set('windowBackgroundWhiteGrayText windowBackgroundWhiteGrayText2 windowBackgroundWhiteGrayText3 windowBackgroundWhiteGrayIcon dialogTextGray dialogTextGray2 dialogTextGray3 dialogTextGray4 dialogTextHint', palette.muted);
set('windowBackgroundWhiteBlueText windowBackgroundWhiteBlueHeader windowBackgroundWhiteLinkText dialogTextLink dialogTextBlue dialogTextBlue2 dialogTextBlue4 dialogButton', palette.milk);
set('divider dialogGrayLine actionBarDefaultSubmenuSeparator', palette.border);
set('chat_inBubble chat_inMediaBubble', palette.incoming);
set('chat_outBubble chat_outMediaBubble', palette.outgoing);
set('chat_inBubbleSelected chat_inMediaBubbleSelected', 0xff2d3239);
set('chat_outBubbleSelected chat_outMediaBubbleSelected', 0xff3f454f);
set('chat_messageLinkIn chat_messageLinkOut chat_inReplyNameText chat_outReplyNameText chat_inReplyLine chat_outReplyLine', palette.milk);
set('chat_inTimeText chat_outTimeText chat_inSentClock chat_outSentClock chat_outSentCheck chat_outSentCheckRead', palette.muted);
set('chat_messagePanelIcons chat_messagePanelHint chat_emojiPanelIcon', palette.muted);
set('chat_messagePanelSend dialogs_floatingButton dialogs_unreadCounter checkboxSquareBackground switchTrackChecked switchTrackBlueChecked', palette.milk);
set('dialogs_floatingButtonIcon dialogs_unreadCounterText checkboxCheck checkboxSquareCheck', palette.ink);
set('dialogs_name dialogs_nameEncrypted dialogs_messageName dialogs_searchTitle', palette.text);
set('dialogs_message dialogs_date dialogs_actionMessage dialogs_countText', palette.muted);
set('dialogs_floatingButtonPressed', 0xffdededb);
set('chats_name chats_nameArchived chats_secretName chats_nameMessage chats_nameMessageArchived chats_menuName', palette.text);
set('chats_message chats_messageArchived chats_message_threeLines chats_nameMessage_threeLines chats_nameMessageArchived_threeLines chats_date chats_date_bold chats_actionMessage chats_attachMessage', palette.muted);
set('chats_unreadCounter chats_actionBackground chats_tabUnreadActiveBackground', palette.milk);
set('chats_unreadCounterText chats_actionIcon chats_verifiedCheck', palette.ink);
set('chats_actionPressedBackground', 0xffdededb);
set('chats_verifiedBackground', palette.milk);
set('chats_archiveBackground chats_archivePinBackground chats_menuBackground chats_menuTopBackgroundCats', palette.surface);
set('chats_archiveIcon chats_archiveText chats_menuItemText chats_menuItemIcon chats_menuPhone', palette.text);
set('switchThumbChecked switchTrackBlueThumbChecked', palette.milk);
set('switchTrack switchTrackBlue checkboxSquareUnchecked radioBackground', palette.border);
set('switchThumb switchTrackBlueThumb radioBackgroundChecked', palette.muted);
set('windowBackgroundWhiteInputField', palette.border);
set('windowBackgroundWhiteInputFieldActivated', palette.milk);
set('chat_outBubbleGradient1 chat_outBubbleGradient2 chat_outBubbleGradient3 chat_wallpaper_gradient_to1 chat_wallpaper_gradient_to2 chat_wallpaper_gradient_to3', 0);
set('chat_wallpaper_gradient_rotation', 0);
set('glass_defaultIcon glass_defaultText glass_tabUnselected', palette.muted);
set('glass_tabSelected glass_tabSelectedText', palette.text);
set('glass_targetMainTabs glass_targetMainTopPanel', palette.surface);
const mapped = [...result].filter(([key]) => serializedNames.has(key));
const output = mapped.sort(([a],[b])=>a.localeCompare(b)).map(([key,color]) => {
  const name = serializedNames.get(key);
  return /rotation$/i.test(key) ? `${name}=${color}` : `${name}=#${(color >>> 0).toString(16).padStart(8,'0')}`;
}).join('\n') + '\n';
fs.writeFileSync(path.join(root, 'assets/eclipse_v9.attheme'), output);
console.log(`Generated Focus theme: ${mapped.length} recognized colors (${nightColors.size} Night values, ${defaults.size} resolved defaults).`);
