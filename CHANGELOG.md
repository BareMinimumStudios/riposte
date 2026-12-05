# Changelog

Release notes follow [Keep a Changelog 1.1.0](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added

- Added NeoForge support with Curios equipment and shared Fzzy Config settings.
- Added a cooldown HUD on NeoForge and a visibility toggle on both loaders.
- Backported the rewrite to Minecraft 1.20.1 Fabric.
- Added Minecraft 26.3 builds for Fabric and NeoForge with Trinkets Updated.
- Added all five build targets to the publish workflow.

### Changed

- Rewrote Riposte in Kotlin and migrated the build to Kotlin DSL and Gradle 9.9.3.
- Ported parry, kick, and finisher visuals to Player Animation Library.
- Updated the project license for rewrite contributions to BML 1.1 and preserved upstream attribution.

### Fixed

- Restored custom parry and kick sounds on NeoForge 1.21.1 and matched finisher and cooldown sound pitch across loaders.
- Fixed NeoForge 1.21.1 arrows bouncing backward after a successful projectile parry.
- Fixed the lethal-parry outline sticking past its duration on older Minecraft versions.

- Made NeoForge finisher camera lock and parry particle settings affect gameplay.
- Made the NeoForge first-person animation toggle apply during PAL playback.

- Ported hitstop, successful-parry cooldown refunds, and additional accessory effects to NeoForge.
- Blocked parry input during Better Combat weapon swings on both loaders.

- Added NeoForge accessories to the creative and recipe-browser indexes and restored their chest loot.
- Localized the Curios Parry slot, restored its icon and item tooltips, and connected NeoForge’s Camera activation setting.

- Validated finisher requests on the server and fixed accessory recipes.
- Fixed lethal parry outline cleanup and aligned camera, held-item, and armor animation timing across loaders.
- Fixed repeated hits bypassing a successful parry for Spore's Spitter.
- Made Riposte's HUD and finisher prompt respect F1.
- Made the first-person parry pose follow your aim and added a client toggle for showing the arms during weapon parries.

### Removed

- Removed Better Combat, Cloth Config, and Tiny Config from the base Fabric build.
