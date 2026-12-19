# RegionVision

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Paper 1.21.1](https://img.shields.io/badge/Paper-1.21.1-green.svg)](https://papermc.io/)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)

[English](README.md) | **Русский**

Модифицированная версия плагина [RegionVision — WorldGuard/WorldEdit Visualization](https://www.spigotmc.org/resources/regionvision-worldguard-worldedit-visualization.130649/) от [KrissaN](https://www.spigotmc.org/resources/authors/krissan.1714414/) для **Paper 1.21.1**. Показывает приваты WorldGuard: соседние территории, их владельцев и границы — чтобы приватить было удобно и не «вслепую».

## Зачем эта версия

Это доработанная версия оригинального RegionVision, в которой исправлены проблемы, мешавшие нормально пользоваться плагином при привате территории.

### Исправлено: невозможно было увидеть больше одного заприваченного региона

В оригинальном плагине `/rv near` сообщал, что нашёл несколько регионов, но на экране всегда оставался только один. Каждый вызов `showRegion()` отменял предыдущую задачу с частицами, поэтому после прохода по всем найденным регионам видимым оставался лишь последний — увидеть больше одного заприваченного участка одновременно было невозможно.

В этой версии все соседние приваты рисует единый рендерер: каждый приват в радиусе показывается сразу (до `near.max-regions`, по умолчанию 15), обновляется при движении и окрашивается по принадлежности — зелёным ваши, красным чужие. Вы видите границы соседей до того, как займёте участок, и больше не приватываете вслепую.

### Другие исправления и улучшения

- **Автоматический показ с палочкой WorldEdit** — достаточно держать палочку в руке, команда не нужна; убрали палочку — показ исчез.
- **Владелец в action bar** — показывает текущий приват и его хозяина или сообщает, что территория свободна.
- **Понятные имена владельцев** — UUID превращаются в ники игроков вместо `uuid:...` в списке соседних приватов.
- **Корректные данные о регионах** — `__global__` и другие нефизические регионы исключены, polygonal-приваты рисуются по реальному контуру, а не по описывающему прямоугольнику.
- **Рассчитано на серверы** — запросы к WorldGuard выполняются в главном потоке, геометрия частиц считается асинхронно и обрезается по радиусу игрока, поэтому большие и многочисленные приваты не создают лишней нагрузки.
- **Без двойной обводки выделения** — собственная обводка выделения WorldEdit в RegionVision отключена по умолчанию, чтобы не конфликтовать с WorldEditSelectionVisualizer.

## Возможности

- **Автопоказ соседних приватов с палочкой WorldEdit.** Пока в руке палочка (по умолчанию деревянный топор; предмет берётся из конфига WorldEdit), одновременно рисуются границы всех приватов в радиусе:
  - зелёным — ваши приваты (где вы владелец или участник);
  - красным — чужие приваты;
  - фиолетовым — текущее выделение WorldEdit (если включена собственная обводка RegionVision).
- **Action bar с текущим приватом.** Пока палочка в руке, над хотбаром показывается название привата и его владелец, а на свободной территории — «Территория свободна».
- **Список рядом находящихся приватов в чате.** При взятии палочки и при изменении набора приватов выводится список: название, владелец, расстояние.
- **`/rv near [радиус]`** — ручной показ всех соседних приватов на 15 секунд.
- **`/rv show`, `/rv info`, `/rv view`** — информация о привате и его визуализация.
- **Постоянные приваты** (`/rv perm ...`) — постоянно отображаемые регионы с настраиваемым цветом, плотностью частиц и уведомлениями при входе.
- **Своя обводка выделения WorldEdit** (опционально) — по умолчанию выключена, чтобы не дублировать [WorldEditSelectionVisualizer](https://modrinth.com/plugin/worldeditselectionvisualizer).

## Требования

- Paper **1.21.1** (Java 21)
- [WorldGuard](https://modrinth.com/plugin/worldguard) **7.0.12+**
- [WorldEdit](https://modrinth.com/plugin/worldedit) **7.3.6+**

## Установка

1. Скачайте `RegionVision-1.1.2.jar` из [Releases](https://github.com/HamonCoffee/RegionVision/releases) или из корня репозитория.
2. Положите jar в папку `plugins/` сервера.
3. Перезапустите сервер — создастся `plugins/RegionVision/config.yml`.
4. При необходимости отредактируйте конфиг и выполните `/rv reload`.

## Использование

Возьмите палочку WorldEdit — рядом с вами подсветятся все приваты, а в action bar появится информация о текущей территории.

### Команды

| Команда | Описание | Право |
| --- | --- | --- |
| `/rv show` | Показать приват, в котором вы стоите | `regionvision.use` |
| `/rv clear` | Убрать все визуализации | `regionvision.use` |
| `/rv near [радиус]` | Показать все соседние приваты на 15 секунд | `regionvision.near` |
| `/rv info [приват]` | Информация о привате | `regionvision.info` |
| `/rv view <приват>` | Показать приват удалённо | `regionvision.view.remote` |
| `/rv toggle selection` | Переключить свою обводку выделения WorldEdit (работает при `selection.enabled: true`) | `regionvision.toggle` |
| `/rv perm add\|remove\|color\|density\|distance\|message\|particles ...` | Настройка постоянных приватов | `regionvision.admin` |
| `/rv reload` | Перезагрузить конфиг | `regionvision.admin` |

Псевдонимы команды: `/regionvision`, `/rv`, `/wgv`.

### Права

| Право | По умолчанию | Назначение |
| --- | --- | --- |
| `regionvision.use` | все | `/rv show`, `/rv clear` |
| `regionvision.near` | все | Автопоказ соседних приватов с палочкой, action bar, `/rv near` |
| `regionvision.toggle` | все | `/rv toggle selection` |
| `regionvision.info` | op | `/rv info` |
| `regionvision.view.remote` | op | `/rv view` |
| `regionvision.admin` | op | `/rv perm`, `/rv reload` |

## Конфигурация

```yaml
# Своя обводка выделения WorldEdit.
# Выключена по умолчанию, чтобы не было двух обводок при установленном WorldEditSelectionVisualizer.
selection:
  enabled: false

visualizer:
  duration: 15              # длительность /rv show, /rv view и ручного /rv near (сек)
  particle-density: 0.25    # шаг частиц для /rv show, /rv view и постоянных приватов
  max-near-radius: 100      # максимальный радиус поиска приватов

near:
  auto-wand: true           # автопоказ соседних приватов с палочкой WorldEdit
  radius: 30                # радиус поиска по умолчанию (блоки)
  max-regions: 15           # максимум ближайших приватов, рисуемых одновременно
  particle-density: 0.75    # шаг частиц для соседних приватов
  vertical-range: 32        # докуда вверх/вниз рисовать вертикальные рёбра
  refresh-ticks: 20         # как часто обновлять список приватов (20 тиков = 1 сек)
  render-ticks: 10          # как часто отправлять частицы (10 тиков = 0.5 сек)
  action-bar: true          # action bar с текущим приватом/владельцем

colors:
  allowed: { r: 0, g: 255, b: 0 }      # свои приваты
  denied:  { r: 255, g: 0, b: 0 }      # чужие приваты
  selection: { r: 200, g: 0, b: 255 }  # выделение WorldEdit

messages:
  near-header: "<gray>[RegionVision] <green>Рядом приватов: <white>%count% <gray>(радиус %radius%)"
  near-line: "  <gray>-</gray> %name% <gray>| владелец: <yellow>%owners%</yellow> <gray>| ~%distance% м"
  near-none: "<gray>[RegionVision] <yellow>Рядом приватов не найдено."
  actionbar-free: "<gray>Территория <green>свободна</green>"
  actionbar-region: "<gray>Приват: <aqua>%region%</aqua> <dark_gray>|</dark_gray> <gray>Хозяин: <yellow>%owners%</yellow>"
  # остальные сообщения — см. src/main/resources/config.yml
```

Все сообщения поддерживают [MiniMessage](https://docs.advntr.dev/minimessage/format.html). Если в вашем старом `config.yml` нет новых ключей, плагин использует значения по умолчанию — конфиг можно не пересоздавать.

## Как это работает

- Приваты ищутся в главном потоке сервера через WorldGuard API; геометрия частиц считается асинхронно и обрезается по радиусу игрока, поэтому большие регионы не создают лишнюю нагрузку.
- `__global__` и другие нефизические регионы игнорируются.
- Для кубоидных приватов рисуется контур на уровне игрока и вертикальные рёбра; для polygonal-регионов — контур по вершинам полигона.
- В action bar показывается приоритетный физический регион в точке игрока.
- Имена владельцев берутся из профилей игроков; если имя ещё неизвестно серверу, показывается UUID.

## Сборка из исходников

Нужны **JDK 21** и **Maven 3.9+**:

```bash
mvn clean package
```

Готовый jar появится в `target/RegionVision-1.1.2.jar`. bStats подключается в shaded-jar с релокацией в `com.regionvision.bstats`.

В `src/test/java/com/regionvision/utils/GeometryUtilCheck.java` лежит assert-самопроверка обрезки геометрии по радиусу (запускается как обычный `main`-класс с classpath проекта).

Структура проекта:

```
src/main/java/com/regionvision/
├── RegionVisionPlugin.java          # точка входа
├── listeners/
│   ├── RegionEnterListener.java     # уведомления при входе в постоянный приват
│   └── WorldEditListener.java       # обводка выделения WorldEdit (опционально)
├── managers/
│   ├── CommandManager.java          # команды /rv
│   ├── PermanentRegionManager.java  # постоянные приваты
│   └── VisualizerManager.java       # частицы, nearby-режим, action bar
└── utils/
    ├── GeometryUtil.java            # построение и обрезка контуров
    └── WorldGuardUtil.java          # обёртка над WorldGuard API
```

## Авторы и благодарности

- **Оригинальный плагин:** [RegionVision — WorldGuard/WorldEdit Visualization](https://www.spigotmc.org/resources/regionvision-worldguard-worldedit-visualization.130649/) — автор [KrissaN](https://www.spigotmc.org/resources/authors/krissan.1714414/). Эта версия является модификацией оригинала.
- **Доработка и поддержка:** [HamonCoffee](https://github.com/HamonCoffee).

## Лицензия

Проект распространяется под лицензией [GNU General Public License v3.0](LICENSE).

Используемые сторонние компоненты:
- [bStats](https://github.com/bStats/bStats) (MIT) — включается в shaded-jar с релокацией пакета;
- WorldGuard и WorldEdit (GPLv3) — подключаются как отдельные плагины сервера и в этот jar не входят.
