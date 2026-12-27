<p align="center"><img src="docs/images/banner.svg" width="100%" alt="MJ Plants — Уход за комнатными растениями"></p>

<p align="center">
  <a href="https://github.com/MJSasha/mj-plants/releases/latest/download/MJPlants.apk"><img src="https://img.shields.io/badge/Скачать_APK-Android_8.0%2B-C0F569?style=for-the-badge&amp;logo=android&amp;logoColor=131710" alt="Скачать MJ Plants для Android 8.0 и новее"></a>
</p>

<p align="center">Добавьте растение, укажите место и выберите день первой проверки. Если грунт ещё влажный, перенесите проверку одним нажатием.</p>

<p align="center">
  <img src="docs/images/today.webp" width="31%" alt="Сегодня — план ухода">
  <img src="docs/images/garden.webp" width="31%" alt="Мой сад — растения по комнатам">
  <img src="docs/images/guide.webp" width="31%" alt="Справочник — карточка TreeMax">
</p>

<p align="center"><a href="docs/images/tablet.webp">На планшете</a> · <a href="docs/data.md">Источники советов</a> · <a href="docs/verification.md">Результаты тестов</a> · <a href="CHANGELOG.md">Что нового</a> · <a href="https://github.com/MJSasha/mj-base">MJ Base</a></p>

## Как работает уход

- **Сегодня** собирает проверки грунта и подкормки. В дни с делами можно получать одну сводку. Android может доставить её позже выбранного времени.
- **[Календарь](docs/images/calendar.webp)** открывается нажатием на дату в карточке редактирования растения. Нажмите на название месяца, чтобы быстро перейти к нужному месяцу или году.
- **Мой сад** хранит растения, фотографии, места и журнал. На [проверке грунта](docs/images/check.webp) видно, когда растение поливали в последний раз. После [полива](docs/images/water.webp) отсчёт начинается заново. После двух похожих циклов приложение может предложить изменить интервал. Подсказку можно принять при редактировании.
- **[Определить по фото](docs/images/identify.webp)** работает через [Pl@ntNet](https://my.plantnet.org/). Откройте «Настройки → Pl@ntNet», нажмите [«Получить ключ Pl@ntNet»](https://my.plantnet.org/settings/api-key), вставьте личный API-ключ и сохраните его. Кнопка «Определить по фото» появится в справочнике и при добавлении растения. Удаление ключа скроет обе кнопки. После выбора снимка проверьте [предпросмотр](docs/images/confirm.webp). Только по нажатию «Отправить в Pl@ntNet» сервис получит уменьшенную копию без геометки. Выберите один из [вариантов названия](docs/images/identified.webp), чтобы найти советы или добавить растение вручную. В примере использован тестовый ответ.
- **Справочник** загружает растения из [TreeMax](https://treemax.app/developers). [Google Translate](https://cloud.google.com/translate) на устройстве переводит русский запрос на английский, названия и описания на русский. Приоритет у русских названий из iNaturalist по совпадению научного имени. Оригинал доступен в карточке. Для первой загрузки модели по умолчанию нужен Wi-Fi.

Нужен Android 8.0 или новее. Без регистрации и интернета работают сад, журнал, напоминания, ручное добавление и просмотр карточек из кэша. Для определения по фото, поиска новых видов и проверки обновлений нужен интернет. Сохранённые в саду фото остаются на устройстве. Удаление приложения удаляет сад и локальную копию ключа.

## Установка и обновления

Скачайте [MJPlants.apk из последнего выпуска](https://github.com/MJSasha/mj-plants/releases/latest/download/MJPlants.apk) и откройте его на устройстве. Для обновления выберите **Настройки → Обновления**. Приложение проверит версию на GitHub, скачает выбранное обновление и передаст проверенный APK установщику Android. Удалять приложение перед обновлением не нужно.

[Все выпуски](https://github.com/MJSasha/mj-plants/releases) · [Контрольная сумма APK](https://github.com/MJSasha/mj-plants/releases/latest/download/SHA256SUMS.txt)

## Сборка

Понадобятся JDK 17, Android SDK 36 и Build Tools 35.0.0. Задайте JAVA_HOME и ANDROID_HOME или укажите путь SDK в local.properties.

```sh
git clone --recurse-submodules https://github.com/MJSasha/mj-plants.git
cd mj-plants
./gradlew :app:assembleDebug
```

APK появится в `app/build/outputs/apk/debug/app-debug.apk`. Для уже клонированного проекта выполните `git submodule update --init --recursive`. Если вы распаковали архив исходников с каталогом `vendor/mj-base`, запустите сразу `./gradlew :app:assembleDebug` из корня проекта.

[Проверки и вклад](CONTRIBUTING.md) · [Подпись и выпуск](docs/release.md) · [Макеты и компоненты](DESIGN.md)
