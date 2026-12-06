// Keep the test fork separate from installed Telegram, including Android's system account type.
import fs from 'node:fs';
import path from 'node:path';
const repo = path.resolve(import.meta.dirname, '../telegram-android');
const contacts = path.join(repo, 'TMessagesProj/src/main/java/org/telegram/messenger/ContactsController.java');
let source = fs.readFileSync(contacts, 'utf8');
source = source.replaceAll('"org.telegram.messenger"', '"org.focusgram.messenger"')
  .replaceAll('"org.telegram.account"', '"org.focusgram.account"');
fs.writeFileSync(contacts, source);
const packageName = 'org.focusgram.messenger.web';
console.log('Local application ID: ' + packageName + '; separate Android account type configured.');
