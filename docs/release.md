# Выпуск MJ Plants

**Версия** хранится в version.properties. Для новой публикации увеличьте versionCode, задайте versionName в формате X.Y.Z и опишите изменения в CHANGELOG.md. Поддерживается один стабильный канал. Идентификатор приложения — dev.mjplants.

## Проверки

1. Запустите `python3 scripts/check-catalog.py`, затем `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest` с подключённым тестовым устройством.
2. На телефоне и широком экране пройдите сценарии из [DESIGN.md](../DESIGN.md). Проверьте обновление поверх предыдущего выпуска с сохранением сада и журнала, когда предыдущая версия доступна.
3. Запустите `bash scripts/release-local.sh` с JDK 17 и ANDROID_HOME, указывающим на SDK с платформой 36 и Build Tools 35.0.0. Скрипт читает release.p12 и store.pass из папки MJPLANTS_SIGNING_DIR, по умолчанию из ~/.android/mjplants. Храните резервную копию обоих файлов в защищённом месте вне Git.
4. В dist/release должны появиться MJPlants.apk, SHA256SUMS.txt и update.json. Скрипт проверяет пакет, версию и SHA-256 сертификата до упаковки. Manifest генерирует закреплённая ревизия MJ Base.

## GitHub Actions

Как в MJ Bank, стабильная сборка выпускается при отправке новой версии в main. Обновите оба номера в version.properties и добавьте в CHANGELOG.md заголовок второго уровня с номером версии без префикса v. Публиковать тег вручную не нужно.

[Android workflow](https://github.com/MJSasha/mj-plants/actions/workflows/android.yml) запускает проверку каталога, lint, тесты JVM и тесты на эмуляторе. Для pull request и ручного запуска выполняются только проверки. После успешных тестов при push в main в основном репозитории новая версия без тега переходит в задачу подписи.

Для подписи нужны [два секрета Actions](https://github.com/MJSasha/mj-plants/settings/secrets/actions) — ANDROID_KEYSTORE_BASE64 (содержимое PKCS12 в Base64) и ANDROID_KEYSTORE_PASSWORD (пароль хранилища и ключа mjplants). Не передавайте значения в тексте команды, отчётах, issue и сообщениях. В авторизованном GitHub CLI на машине с ключом их можно установить через stdin.

```bash
base64 < ~/.android/mjplants/release.p12 | gh secret set ANDROID_KEYSTORE_BASE64 --repo MJSasha/mj-plants
gh secret set ANDROID_KEYSTORE_PASSWORD --repo MJSasha/mj-plants < ~/.android/mjplants/store.pass
gh secret list --repo MJSasha/mj-plants
```

Только задача публикации получает право записи. Она проверяет SHA-256, вершину main, отсутствие тега и рост обоих номеров относительно последнего стабильного выпуска. Команда `gh release create` создаёт тег vX.Y.Z на проверенном коммите и публикует MJPlants.apk, SHA256SUMS.txt и update.json с описанием из журнала. В случае сбоя откройте исходный запуск push и повторите неудавшиеся задачи после устранения причины. Не заменяйте APK выпущенного тега.

## Проверка обновления

MJ Base получает [манифест последнего выпуска](https://github.com/MJSasha/mj-plants/releases/latest/download/update.json). На устройстве со старой подписанной версией откройте «Настройки → Обновления». Проверьте номер новой версии, загрузите APK, подтвердите установку и убедитесь, что сад, журнал и напоминания сохранились. Отладочная сборка использует другую подпись.
