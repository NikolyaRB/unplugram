# Сборка Android APK

Команды ниже выполняются из папки `unplugram-app`.

## Что уже сделано

Исходный код Telegram Android загружен в `telegram-android` с закреплённым HEAD `21f7d109da6ab3506c9e9577f98c6a38771ab335`. Добавлены модуль Focus, ресурсы и точки подключения в клиенте. Инструменты установлены локально внутри `.tooling`.

Готовый файл 0.7.5: `artifacts/Eclipse-arm64-v8a-v0.7.5-optimized.apk`; `Eclipse-arm64-v8a-optimized.apk` содержит ту же последнюю сборку. Используется `assembleAfatDebug` с оптимизацией R8. Нативные исходники после 0.4 не менялись; использованы библиотеки полной сборки 0.4 с проверкой совпадения содержимого. Результаты сборки и проверок записаны в `docs/VALIDATION.md`.

## Повторная сборка на этом компьютере

```powershell
.\tools\build-local.ps1
```

Для подробного журнала:

```powershell
.\tools\build-local.ps1 -Info *> .tooling\apk-build.log
```

Скрипт сам находит локальный JDK, использует SDK из `.tooling/android-sdk` и временную букву `T:` для пути без кириллицы. Результат после успешной сборки и проверки подписи копируется в `artifacts/Eclipse-arm64-v8a-optimized.apk`; рядом сохраняется SHA-256.

Локальные инструменты:

| Компонент | Расположение |
| --- | --- |
| Temurin JDK 17.0.21.1+2 | `.tooling/jdk17/jdk-17.0.21.1+2` |
| Gradle 8.13 | `.tooling/gradle-8.13` |
| Android SDK, NDK, CMake, adb | `.tooling/android-sdk` |
| Кэш Gradle | `.tooling/gradle-cache` |
| Служебные данные Android tools | `.tooling/android-user` |

## Инструменты

Согласно файлам README, Dockerfile и Gradle в закреплённом upstream:

- JDK 17 для Gradle 8.13.
- Android SDK Platform 36, Build Tools 35.0.0 и 36.0.0, Platform Tools. Версия 35 понадобилась медиамодулям и установлена Gradle автоматически.
- Android NDK 27.2.12479018.
- CMake 3.22.1.
- Git с доступом к GitHub для загрузки полного дерева и submodules.

Все перечисленные компоненты уже установлены в проекте. Android Studio для этой сборки не требуется. Первые проверки ядра выполнялись на JBR 25 от PyCharm; затем они повторно прошли на установленном JDK 17.

Если `sdkmanager` уже доступен, компоненты устанавливаются командой:

```powershell
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools" "ndk;27.2.12479018" "cmake;3.22.1"
```

## Команда сборки

Подставьте фактические пути к JDK и Android SDK.

```powershell
.\tools\build-mvp.ps1 `
  -JavaHome 'C:\Dev\jdk-17' `
  -AndroidSdk "$env:LOCALAPPDATA\Android\Sdk" `
  -PrepareSources
```

Параметр `-PrepareSources` нужен для подготовки новой сокращённой копии upstream: снимает sparse checkout основного дерева и загружает submodules. На текущем компьютере исходники уже подготовлены. У медиамодуля сохранён собственный sparse checkout, исключающий тестовые видео/аудио; производственные исходники и конфигурация находятся на точном закреплённом коммите.

Последующие запуски выполняются без `-PrepareSources`. Скрипт предпочитает установленный локальный Gradle; при его отсутствии использует Gradle wrapper через Java, поскольку upstream не содержит `gradlew.bat`. Кэш сохраняется внутри `.tooling/gradle-cache`.

Выбран вариант `:TMessagesProj_AppStandalone:assembleAfatDebug`. Ожидаемый файл:

```text
telegram-android/TMessagesProj_AppStandalone/build/outputs/apk/afat/debug/app.apk
```

Это путь из конфигурации upstream, а не подтверждение наличия APK. Если сборка прервётся из-за конфигурации сервисов, необходимо настроить соответствующие файлы по upstream README.

## Локальная проверка без телефона

В проект дополнительно установлены Android Emulator 37.3.10 и образ Android 11 / API 30 Google APIs x86_64. Проверка использует изолированный `focus_api30`, устройство `emulator-5556`. Для путей без кириллицы используйте созданную сборщиком букву `T:`; если её нет и она свободна, выполните `subst T: 'C:\Users\Nikolay\Desktop\курсовая'`.

```powershell
& T:\tools\start-focus-emulator.ps1
& T:\tools\build-smoke-tests.ps1
```

После завершения загрузки Android установите основной и тестовый APK. Все команды ниже адресованы только эмулятору. Для теста отключите сеть и не входите в аккаунт:

```powershell
$adb = 'T:\.tooling\android-sdk\platform-tools\adb.exe'
& $adb -s emulator-5556 shell svc wifi disable
& $adb -s emulator-5556 shell svc data disable
& $adb -s emulator-5556 install -r T:\artifacts\Eclipse-arm64-v8a-v0.7.1-optimized.apk
& $adb -s emulator-5556 install -r T:\.tooling\focus-smoke\FocusSmoke.apk
& $adb -s emulator-5556 shell am instrument -w org.focusgram.smoke/org.focusgram.smoke.FocusInstrumentation
```

Раннер отказывается работать на физическом устройстве и с активными аккаунтами в проверяемых слотах. Он создаёт тестовые метаданные, проверяет настоящее хранилище и открывает экраны. Кнопка отправки не нажимается. Отчёт — `docs/VALIDATION.md`; тестовый APK не входит в пользовательскую сборку.

## API и конфигурация

В исходниках сохранены демонстрационные настройки upstream. По документации Telegram они пригодны для тестирования, но для выпуска своего клиента необходимо получить собственные `api_id` и `api_hash` через [my.telegram.org](https://my.telegram.org), раздел API development tools.

Файлы конфигурации полного upstream:

- `TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java` — API-реквизиты и настройки клиента.
- `gradle.properties` — `APP_PACKAGE` и параметры подписи.
- `TMessagesProj/config` — манифесты, подпись и конфигурация сервисов.

Название тестового приложения — «Eclipse», пакет — `org.focusgram.messenger.web`. Назначены отдельная иконка и тип системного аккаунта Android, автообновления upstream отключены. Сохранены демонстрационные API/сервисные настройки; для публичного выпуска нужны собственные настройки. Промежуточный APK Gradle подписан тестовым ключом; выдаваемый APK 0.7.2 переподписывается собственным ключом Eclipse с цепочкой ротации.

Официальные инструкции: [сборка Telegram Android](https://github.com/TelegramMessenger/Telegram-Android#compilation-guide), [получение API ID](https://core.telegram.org/api/obtaining_api_id).

## Установка после успешной сборки

Подключите Android-телефон с USB debugging и выполните:

```powershell
adb install -r '.\telegram-android\TMessagesProj_AppStandalone\build\outputs\apk\afat\debug\app.apk'
```

Вариант standalone debug имеет суффикс пакета `.web`, а `APP_PACKAGE` изменён на `org.focusgram.messenger`. Это позволяет установить тестовый клиент рядом с обычным Telegram.

## Проверки сценариев и производительности 0.7

`tools/test-focus.ps1` запускает 102 проверки прежнего ядра, 44 проверки FocusScenario и проверку XLSX. `tools/check-android-module.ps1` проверяет Android-модуль с API 36 и синтаксис 35 производственных файлов.

После обычного прогона раннера холодный запуск проверяется отдельным вызовом `am force-stop org.focusgram.messenger.web`, затем `am instrument -w -e purposeCold true org.focusgram.smoke/org.focusgram.smoke.FocusInstrumentation`. Тесты создают только синтетические данные в эмуляторе.

Для сравнительного замера предусмотрен аргумент `-e perfOnly true`. Он измеряет 5000 чтений правила, уведомления SharedPreferences при 20 обновлениях использования и короткую прокрутку центра настроек. Отчёт gfxinfo сохраняется в external files приложения как focus-perf-gfx.txt. Экспериментальные аргументы staticGlass/layerCards/flatSurfaces служат только диагностике; итоговый APK проверяется без них. Не запускайте adb root во время теста: переподключение уничтожает UiAutomation.

Повторная Java-сборка 0.7 выполнена с исключением задачи `:TMessagesProj:buildCMakeDebug[arm64-v8a][tmessages.49,twidget]`; все четыре .so побайтно сверены с полной сборкой 0.4. При изменении JNI нужна полная сборка без исключения. Вариант focusAbi сохраняет debug-установку, но отключает внутренние DEBUG_VERSION/DEBUG_PRIVATE_VERSION в BuildConfig.

## Неотладочная сборка 0.7.1

build-local.ps1 теперь по умолчанию передаёт -Optimized в build-mvp.ps1, который добавляет -PfocusOptimized=true. В существующем варианте afatDebug это ставит debuggable=false и jniDebuggable=false у приложения. Для обычной отладки используйте build-local.ps1 -DebugBuild. Нативный library-вариант и его проверенные библиотеки не меняются; R8-минификация не включена. Название выходного файла по умолчанию — Eclipse-arm64-v8a-optimized.apk.

Современный эмулятор: tools/start-focus-emulator.ps1 -Api 35 -Port 5558. Установлен официальный Google APIs x86_64 revision 9, SHA-1 архива 0103e6dab21290c4b9d16550a3ce99476f884eef, есть libndk_translation для ARM64. До инструментальных тестов включите adb root для этого эмулятора: неотлаживаемый APK не позволяет обычному shell читать его external files. Не переподключайте adbd во время теста.

Режим harness -e chatPerf true заполняет только память ChatActivity синтетическими сообщениями и пишет chat-perf-*.txt. Режим -e splashFrames true извлекает кадры записанного startup-cold.mp4 через Android MediaMetadataRetriever; он не изменяет APK и не добавляет задержку запуска приложению.

## Оптимизация и подпись 0.7.2

`-PfocusOptimized=true` теперь включает R8 с исходными правилами Telegram и `TMessagesProj/focus-proguard-rules.pro`. Последний сохраняет имена API, нужных инструментальным проверкам, с разрешённой оптимизацией тела методов. `ChatMessageCell` и остальные основные ячейки не закреплены тестовыми правилами. Debuggable и jniDebuggable приложения выключены. Нативные библиотеки прежние; флаги их фактической компиляции — `-Os`/`-Oz`.

`build-local.ps1` подписывает итоговый файл собственным ключом после Gradle. Для установки используйте файл из `artifacts`, а не промежуточный `build/outputs/.../app.apk`: последний имеет прежнюю тестовую подпись. Хранение ключа и ограничения перехода описаны в [SIGNING.md](SIGNING.md). Для инструментального теста после смены подписи подпишите FocusSmoke тем же скриптом, затем установите оба файла через `adb install --no-incremental -r`.

Режим harness `-e regressionPerf true` сравнивает темы Focus/Night и активный/остановленный учёт времени в настоящем ChatActivity. Во всех восьми образцах одинаковые 300 сообщений, включено размытие, выключено преломление; это штатное сочетание эффектов выбранного профиля Telegram. Режим не отключает стекло ради улучшения результата. Для измерения остановите Gradle и используйте один и тот же GPU эмулятора; результаты SwiftShader нельзя напрямую сравнивать с `-gpu host`.

Официальная 13.3.1 получена для сравнения как FETCH_HEAD `5fc363df8fdccbe9bf636a4be1a958c2832f3cd5`. Рабочая основа остаётся на 13.2.2: новая upstream содержит изменения в 287 файлах, включая новые нативные зависимости, и не подменяет собой проверку причин регрессии Eclipse.

В 0.7.3 перенесены два небольших исправления DialogsActivity из этой upstream: getTop вместо анимированного getY при расчёте смещения шапки и получение ViewHolder по layout-позиции, когда adapter-позиции временно неизвестны после обновления списка. Палитра генерируется `node tools/generate-focus-theme.mjs` в `assets/eclipse_v8.attheme`; новое имя исключает использование кэшированного файла прежней темы. Предыдущий v7 сохранён для сравнения.

В 0.7.4 генератор пишет `eclipse_v9.attheme`: это промежуточная палитра между v7 и v8. Смешанный охват сценария хранится по имени `CHANNELS_AND_SELECTED`; прежние имена и порядковые значения трёх режимов сохранены. В тестах дополнены расписания, охват нового канала, выбранные группы/контакты и восстановление редактора.

Для локальной диагностики можно добавить `-PfocusProfileable=true`: это разрешает профилирование через доверенный ADB-компьютер без debuggable. По умолчанию параметр выключен. Доступ регулируется стандартным Android profileable, который предназначен для измерений релизных приложений; [документация Android](https://developer.android.com/guide/topics/manifest/profileable-element).
