# MJ Plants

Начни с [PRODUCT.md](PRODUCT.md), [DESIGN.md](DESIGN.md), [README](README.md) и [гайда MJ Base](vendor/mj-base/docs/AGENT-GUIDE.md). Если подмодуль пуст, выполни `git submodule update --init --recursive`. Инициализируй CodeGraph командой `codegraph init --local-only` при отсутствии индекса. Для поиска по коду начни с `codegraph explore "<символ>"`.

В [пакете приложения](app/src/main/java/dev/mjplants) MainActivity и GardenModel отвечают за навигацию и операции, Care и IntervalHint — за расписание, Storage — за локальные данные, Reminders — за уведомления. Экраны находятся в Dashboard, Catalog, Identify, Details, PlantEditor и Settings. За отправку снимков в Pl@ntNet отвечают PhotoScan и Recognition, за хранение ключа — PlantNetKey. Тема и общие элементы живут в Components. Проверяй [контракт](docs/catalog-contract.md) до изменения [каталога](app/src/main/java/dev/mjplants/PlantDirectory.kt).

Для интерфейса применяй impeccable и design-taste-frontend, для движения — animate. Проверяй реальный Android по [CONTRIBUTING](CONTRIBUTING.md). Общие изменения предлагай в MJ Base. Личные фото, локальные пути, ключи подписи и токены не публикуй. Следуй [правилам выпуска](docs/release.md).
