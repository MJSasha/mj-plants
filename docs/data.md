# Откуда взяты рекомендации

В первом выпуске [локального каталога](../app/src/main/assets/plants.json) 16 карточек. Это самостоятельно написанные русские пояснения по материалам [NC State Extension Plant Toolbox](https://plants.ces.ncsu.edu/) и [University of Minnesota Extension о поливе домашних растений](https://extension.umn.edu/garden-and-home/yard-and-garden/gardening-in-minnesota/watering-houseplants). Первая база даёт требования конкретного вида, вторая объясняет, как проверять влажность и учитывать дренаж, состав смеси и освещение. Ссылки на каждую запись собраны ниже и указаны в поле source.

| Название | Исходная запись | Интервал проверки по умолчанию, дней |
| --- | --- | --- |
| Монстера | [Monstera deliciosa](https://plants.ces.ncsu.edu/plants/monstera-deliciosa/) | 7 |
| Фикус эластика | [Ficus elastica](https://plants.ces.ncsu.edu/plants/ficus-elastica/) | 6 |
| Эпипремнум | [Epipremnum aureum](https://plants.ces.ncsu.edu/plants/epipremnum-aureum/) | 5 |
| Сансевиерия | [Dracaena trifasciata](https://plants.ces.ncsu.edu/plants/dracaena-trifasciata/) | 10 |
| Замиокулькас | [Zamioculcas zamiifolia](https://plants.ces.ncsu.edu/plants/zamioculcas-zamiifolia/) | 10 |
| Алоэ вера | [Aloe vera](https://plants.ces.ncsu.edu/plants/aloe-vera/) | 10 |
| Толстянка | [Crassula ovata](https://plants.ces.ncsu.edu/plants/crassula-ovata/) | 9 |
| Хлорофитум | [Chlorophytum comosum](https://plants.ces.ncsu.edu/plants/chlorophytum-comosum/) | 4 |
| Спатифиллум | [Spathiphyllum](https://plants.ces.ncsu.edu/plants/spathiphyllum/) | 3 |
| Фаленопсис | [Phalaenopsis](https://plants.ces.ncsu.edu/plants/phalaenopsis/) | 5 |
| Пилея | [Pilea peperomioides](https://plants.ces.ncsu.edu/plants/pilea-peperomioides/) | 4 |
| Нефролепис | [Nephrolepis exaltata](https://plants.ces.ncsu.edu/plants/nephrolepis-exaltata/) | 2 |
| Фикус лирата | [Ficus lyrata](https://plants.ces.ncsu.edu/plants/ficus-lyrata/) | 5 |
| Маранта | [Maranta leuconeura](https://plants.ces.ncsu.edu/plants/maranta-leuconeura/) | 3 |
| Традесканция | [Tradescantia zebrina](https://plants.ces.ncsu.edu/plants/tradescantia-zebrina/) | 4 |
| Антуриум | [Anthurium andraeanum](https://plants.ces.ncsu.edu/plants/anthurium-andraeanum/) | 4 |

## Где заканчивается ботаника и начинается расписание

Интервалы в таблице выбраны для старта. Это частота проверки состояния, она не задаёт норму полива. Конкретному горшку могут потребоваться более частые проверки. Ориентиром служит состояние грунта, вид растения и наблюдения владельца. Например, в понедельник у монстеры обнаружили влажную землю. Проверка переносится на среду. Если в среду растение полили, следующее напоминание при интервале 7 дней придёт в следующую среду. Для подкормки используются отдельные события.

Справочник поставляется с APK. При добавлении растение получает привязку по стабильному id и собственные настройки. Обновление статьи не должно стирать личный график. Народные названия — подсказки для поиска. Spathiphyllum и Phalaenopsis приведены на уровне рода. Сорта и гибриды могут требовать другого ухода. Растение, которого нет в списке, можно вести вручную.

## Редакционный процесс

При добавлении записи проверить научное название, условия освещения, потребность во влаге и индивидуальную подсказку по ссылке. Проверить поисковые синонимы и соответствие портрета. Сохранять id при переименовании и не переиспользовать старые id. Затем выполнить проверку каталога и тесты приложения, выпустить новую версию. В рабочем режиме нет парсинга сайтов и зависимости от стороннего API растений.

Иллюстрации и общий баннер созданы для проекта с помощью генерации изображений. Изображения вуза не копировались. Портреты помогают ориентироваться в списке и не служат определителем вида. Пользователь может заменить портрет своим снимком. Для автоматического определения в будущем понадобятся отдельная проверка качества на реальных комнатных растениях, согласие на отправку снимка при облачной обработке и ручное подтверждение результата.
