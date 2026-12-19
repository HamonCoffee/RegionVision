# RegionVision

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Paper 1.21.1](https://img.shields.io/badge/Paper-1.21.1-green.svg)](https://papermc.io/)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)

**English** | [Русский](README.ru.md)

A modified version of [RegionVision — WorldGuard/WorldEdit Visualization](https://www.spigotmc.org/resources/regionvision-worldguard-worldedit-visualization.130649/) by [KrissaN](https://www.spigotmc.org/resources/authors/krissan.1714414/) for **Paper 1.21.1**. It visualizes WorldGuard regions — nearby claims, their owners and borders — so claiming land is convenient instead of blind.

## Why this version

This is a maintained fork of the original RegionVision with the issues that made claiming land frustrating fixed.

### Fixed: it was impossible to see more than one claimed region

In the original plugin `/rv near` announced that several regions were found, but only one of them ever remained visible. Every `showRegion()` call cancelled the previous particle task, so after looping over the results only the last region stayed on screen — seeing more than one claimed region at a time was impossible.

This version renders the whole nearby set with a single renderer: every claim within radius is shown at once (up to `near.max-regions`, 15 by default), refreshed while you move and colored by ownership — green for your regions, red for other players' regions. You see your neighbours' borders before you claim, so you no longer have to claim blind.

### Other fixes and improvements

- **Automatic overlay with the WorldEdit wand** — just hold the wand; no command needed. The overlay disappears when you put it away.
- **Owner in the action bar** — shows the current region and its owner, or reports that the territory is free.
- **Human-readable owner names** — UUIDs are resolved to player names instead of printing `uuid:...` in the nearby list.
- **Correct region data** — `__global__` and other non-physical regions are excluded, and polygonal regions are drawn as their actual outline instead of a bounding box.
- **Built for servers** — region lookups run on the main thread; particle geometry is computed asynchronously and clipped to the player's radius, so large or numerous regions do not add unnecessary load.
- **No double selection outline** — RegionVision's own WorldEdit selection outline is disabled by default, so it does not clash with WorldEditSelectionVisualizer.

## Features

- **Automatic nearby region overlay with the WorldEdit wand.** While you hold the wand (a wooden axe by default; the item is read from the WorldEdit config), borders of every region within radius are drawn at once:
  - green — your regions (where you are an owner or member);
  - red — other players' regions;
  - purple — the current WorldEdit selection (if RegionVision's own selection outline is enabled).
- **Action bar with the current region.** While the wand is in your hand, the action bar above the hotbar shows the region name and its owner, or "Territory is free" when you are outside any region.
- **Chat list of nearby regions.** When you take the wand and whenever the set of nearby regions changes, a list is printed: name, owner, distance.
- **`/rv near [radius]`** — manually show all nearby regions for 15 seconds.
- **`/rv show`, `/rv info`, `/rv view`** — inspect and visualize a region.
- **Permanent regions** (`/rv perm ...`) — regions that are always displayed, with configurable color, particle density and entry notifications.
- **Own WorldEdit selection outline** (optional) — disabled by default to avoid duplicating [WorldEditSelectionVisualizer](https://modrinth.com/plugin/worldeditselectionvisualizer).

## Requirements

- Paper **1.21.1** (Java 21)
- [WorldGuard](https://modrinth.com/plugin/worldguard) **7.0.12+**
- [WorldEdit](https://modrinth.com/plugin/worldedit) **7.3.6+**

## Installation

1. Download `RegionVision-1.1.2.jar` from [Releases](https://github.com/HamonCoffee/RegionVision/releases) or from the repository root.
2. Put the jar into the server's `plugins/` folder.
3. Restart the server — `plugins/RegionVision/config.yml` will be generated.
4. Optionally edit the config and run `/rv reload`.

## Usage

Take the WorldEdit wand — all regions around you are highlighted, and the action bar shows information about your current territory.

### Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/rv show` | Show the region you are standing in | `regionvision.use` |
| `/rv clear` | Clear all visualizations | `regionvision.use` |
| `/rv near [radius]` | Show all nearby regions for 15 seconds | `regionvision.near` |
| `/rv info [region]` | Region information | `regionvision.info` |
| `/rv view <region>` | Show a region remotely | `regionvision.view.remote` |
| `/rv toggle selection` | Toggle RegionVision's own WorldEdit selection outline (requires `selection.enabled: true`) | `regionvision.toggle` |
| `/rv perm add\|remove\|color\|density\|distance\|message\|particles ...` | Configure permanent regions | `regionvision.admin` |
| `/rv reload` | Reload the configuration | `regionvision.admin` |

Command aliases: `/regionvision`, `/rv`, `/wgv`.

### Permissions

| Permission | Default | Purpose |
| --- | --- | --- |
| `regionvision.use` | everyone | `/rv show`, `/rv clear` |
| `regionvision.near` | everyone | Automatic nearby overlay with the wand, action bar, `/rv near` |
| `regionvision.toggle` | everyone | `/rv toggle selection` |
| `regionvision.info` | op | `/rv info` |
| `regionvision.view.remote` | op | `/rv view` |
| `regionvision.admin` | op | `/rv perm`, `/rv reload` |

## Configuration

```yaml
# RegionVision's own WorldEdit selection outline.
# Disabled by default to avoid two outlines when WorldEditSelectionVisualizer is installed.
selection:
  enabled: false

visualizer:
  duration: 15              # duration of /rv show, /rv view and manual /rv near (seconds)
  particle-density: 0.25    # particle step for /rv show, /rv view and permanent regions
  max-near-radius: 100      # maximum region search radius

near:
  auto-wand: true           # automatic nearby overlay while holding the WorldEdit wand
  radius: 30                # default search radius (blocks)
  max-regions: 15           # maximum number of nearest regions drawn at once
  particle-density: 0.75    # particle step for the nearby overlay
  vertical-range: 32        # how far up/down vertical edges are drawn
  refresh-ticks: 20         # how often the region list is refreshed (20 ticks = 1 second)
  render-ticks: 10          # how often particles are sent (10 ticks = 0.5 seconds)
  action-bar: true          # action bar with the current region/owner

colors:
  allowed: { r: 0, g: 255, b: 0 }      # your regions
  denied:  { r: 255, g: 0, b: 0 }      # other players' regions
  selection: { r: 200, g: 0, b: 255 }  # WorldEdit selection

messages:
  near-header: "<gray>[RegionVision] <green>Рядом приватов: <white>%count% <gray>(радиус %radius%)"
  near-line: "  <gray>-</gray> %name% <gray>| владелец: <yellow>%owners%</yellow> <gray>| ~%distance% м"
  near-none: "<gray>[RegionVision] <yellow>Рядом приватов не найдено."
  actionbar-free: "<gray>Территория <green>свободна</green>"
  actionbar-region: "<gray>Приват: <aqua>%region%</aqua> <dark_gray>|</dark_gray> <gray>Хозяин: <yellow>%owners%</yellow>"
  # other messages — see src/main/resources/config.yml
```

All messages support [MiniMessage](https://docs.advntr.dev/minimessage/format.html). If your existing `config.yml` is missing new keys, the plugin falls back to the defaults, so you do not have to regenerate the config.

## How it works

- Regions are queried on the server's main thread through the WorldGuard API; particle geometry is computed asynchronously and clipped to the player's radius, so large regions do not add unnecessary load.
- `__global__` and other non-physical regions are ignored.
- For cuboid regions the outline is drawn at the player's Y level plus vertical edges; for polygonal regions the actual polygon outline is drawn.
- The action bar shows the highest-priority physical region at the player's position.
- Owner names are resolved from player profiles; if the server does not know a name yet, the UUID is shown.

## Building from source

You need **JDK 21** and **Maven 3.9+**:

```bash
mvn clean package
```

The resulting jar is placed at `target/RegionVision-1.1.2.jar`. bStats is bundled into the shaded jar and relocated to `com.regionvision.bstats`.

`src/test/java/com/regionvision/utils/GeometryUtilCheck.java` contains an assert-based self-check for radius geometry clipping (run it as a regular `main` class with the project classpath).

Project structure:

```
src/main/java/com/regionvision/
├── RegionVisionPlugin.java          # entry point
├── listeners/
│   ├── RegionEnterListener.java     # entry notifications for permanent regions
│   └── WorldEditListener.java       # WorldEdit selection outline (optional)
├── managers/
│   ├── CommandManager.java          # /rv commands
│   ├── PermanentRegionManager.java  # permanent regions
│   └── VisualizerManager.java       # particles, nearby mode, action bar
└── utils/
    ├── GeometryUtil.java            # outline generation and clipping
    └── WorldGuardUtil.java          # WorldGuard API wrapper
```

## Credits

- **Original plugin:** [RegionVision — WorldGuard/WorldEdit Visualization](https://www.spigotmc.org/resources/regionvision-worldguard-worldedit-visualization.130649/) by [KrissaN](https://www.spigotmc.org/resources/authors/krissan.1714414/). This version is a modification of the original.
- **Modification and maintenance:** [HamonCoffee](https://github.com/HamonCoffee).

## License

This project is licensed under the [GNU General Public License v3.0](LICENSE).

Third-party components:
- [bStats](https://github.com/bStats/bStats) (MIT) — bundled into the shaded jar with package relocation;
- WorldGuard and WorldEdit (GPLv3) — separate server plugins, not included in this jar.
