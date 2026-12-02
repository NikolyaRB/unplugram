// Keep the test fork separate from installed Telegram, including Android's system account type.
import fs from 'node:fs';
import path from 'node:path';
const repo = path.resolve(import.meta.dirname, '../telegram-android');
const contacts = path.join(repo, 'TMessagesProj/src/main/java/org/telegram/messenger/ContactsController.java');
let source = fs.readFileSync(contacts, 'utf8');
source = source.replaceAll('"org.telegram.messenger"', '"org.focusgram.messenger"')
  .replaceAll('"org.telegram.account"', '"org.focusgram.account"');
fs.writeFileSync(contacts, source);
const configPath = path.join(repo, 'TMessagesProj_AppStandalone/google-services.json');
const config = JSON.parse(fs.readFileSync(configPath, 'utf8'));
const packageName = 'org.focusgram.messenger.web';
if (!config.client.some(client => client.client_info.android_client_info.package_name === packageName)) {
  const template = config.client.find(client => client.client_info.android_client_info.package_name === 'org.telegram.messenger.web');
  if (!template) throw Error('Upstream standalone test configuration is missing');
  const local = structuredClone(template);
  local.client_info.android_client_info.package_name = packageName;
  config.client.push(local);
  fs.writeFileSync(configPath, JSON.stringify(config, null, 2) + '\n');
}
console.log('Local application ID: ' + packageName + '; separate Android account type configured.');
console.log('The upstream sample API/service configuration remains for development testing.');
