# Выпуск MJ Plants

**Версия** хранится в version.properties. Для новой публикации увеличьте versionCode, задайте versionName в формате X.Y.Z и опишите изменения в CHANGELOG.md. Поддерживается один стабильный канал. Идентификатор приложения — dev.mjplants.

## Проверки

1. Запустите `python3 scripts/check-catalog.py`, затем `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest` с подключённым тестовым устройством.
2. На телефоне и широком экране пройдите сценарии из [DESIGN.md](../DESIGN.md). Проверьте обновление поверх предыдущего выпуска с сохранением сада и журнала, когда предыдущая версия доступна.
3. Запустите `bash scripts/release-local.sh` с JDK 17 и ANDROID_HOME, указывающим на SDK с платформой 36 и Build Tools 35.0.0. Скрипт читает release.p12 и store.pass из папки MJPLANTS_SIGNING_DIR, по умолчанию из ~/.android/mjplants. Храните резервную копию обоих файлов в защищённом месте вне Git.
4. В dist/release должны появиться MJPlants.apk, SHA256SUMS.txt и update.json. Скрипт проверяет пакет, версию и SHA-256 сертификата до упаковки. Manifest генерирует закреплённая ревизия MJ Base.

## GitHub Actions

Процесс основан на [шаблоне MJ Base](../vendor/mj-base/templates/github-actions/android.yml) и [CI MJ Watch](https://github.com/MJSasha/mj-watch/blob/bb839a05d876e64c2d41337f9851508f327f61ff/.github/workflows/android.yml). Для локального подмодуля нужна загрузка исходников MJ Base, поэтому общая настройка Gradle, SDK и JDK вынесена в [действие проекта](../.github/actions/android/action.yml).

[Android](../.github/workflows/android.yml) запускает независимые задачи. Изменения только документации пропускаются, новый запуск заменяет незавершённый запуск той же ветки. Ручные проверки выполняются отдельно от автоматических.

- **build** сверяет контрольную сумму модели, проверяет отсутствие встроенного справочника, запускает lint, модульные тесты и сборку. В pull request собирается также неподписанный release.
- **[runtime](../.github/workflows/android-runtime.yml)** запускает тесты на Android 16. Повтор допускается один раз при ошибке запуска эмулятора или потере ADB. Падение теста блокирует публикацию.
- **prepare-release** собирает и проверяет APK, манифест MJ Base, контрольную сумму и описание из CHANGELOG.md. Артефакт привязан к SHA коммита. Ключ подписи передаётся только шагу выпуска в main. Pull request не получает ключ.
- **publish-release** ждёт успешного результата всех трёх задач. Только push в main может создать стабильный выпуск. Установка тега вручную не требуется.
- **verify-dry-run** при ручном запуске проверяет подготовленные файлы без публикации. В main применяется действующая подпись, в других ветках создаётся временный сертификат.

Для подписи нужны [два секрета Actions](https://github.com/MJSasha/mj-plants/settings/secrets/actions) — ANDROID_KEYSTORE_BASE64 (содержимое PKCS12 в Base64) и ANDROID_KEYSTORE_PASSWORD (пароль хранилища и ключа mjplants). Не передавайте значения в тексте команды, отчётах, issue и сообщениях. В авторизованном GitHub CLI на машине с ключом их можно установить через stdin.

```bash
base64 < ~/.android/mjplants/release.p12 | gh secret set ANDROID_KEYSTORE_BASE64 --repo MJSasha/mj-plants
gh secret set ANDROID_KEYSTORE_PASSWORD --repo MJSasha/mj-plants < ~/.android/mjplants/store.pass
gh secret list --repo MJSasha/mj-plants
```

Только задача публикации получает право записи. Она проверяет SHA-256, вершину main, отсутствие тега и рост обоих номеров относительно последнего стабильного выпуска. Команда `gh release create` создаёт тег vX.Y.Z на проверенном коммите и публикует MJPlants.apk, SHA256SUMS.txt и update.json с описанием из журнала. При существующем теге или более свежем коммите задача завершается без публикации. В случае сбоя откройте исходный запуск push и повторите неудавшиеся задачи после устранения причины. Не заменяйте APK выпущенного тега.

## Проверка обновления

MJ Base получает [манифест последнего выпуска](https://github.com/MJSasha/mj-plants/releases/latest/download/update.json). На устройстве со старой подписанной версией откройте «Настройки → Обновления». Проверьте номер новой версии, загрузите APK, подтвердите установку и убедитесь, что сад, журнал и напоминания сохранились. Отладочная сборка использует другую подпись.
