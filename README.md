# Riposte

![Riposte](https://cdn.modrinth.com/data/cached_images/2a418daef632186f07359d654469604d994f7002.png)

Read the incoming hit, time your parry, and counter with a kick. Equip accessories to redirect projectiles, parry a fall, or shorten the wait before your next parry. Enable finishers to turn a fight you’ve controlled into an execution.

**Minecraft 1.21.1 · Fabric and NeoForge · Java 21**

[Modrinth](https://modrinth.com/mod/riposte) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/riposte) · [Changelog](CHANGELOG.md)

## How to play

### Parry and counter

Press **R** just before an incoming hit. A successful melee parry knocks the attacker back. Attack that same enemy during the follow-up window to trigger a kick combo and send them farther away.

![Timing a parry against a melee attack](https://cdn.modrinth.com/data/dMV6OgNj/images/e1454f244cadc5414bfbd0cebe1f298f08eb6b2e.gif)

![Following a parry with an attack to trigger the kick combo](https://cdn.modrinth.com/data/dMV6OgNj/images/f518f7715a516c3ad9eba5100f6d69f05bc1cac7.gif)

### Redirect projectiles and break your fall

Equip an Iron Guard or Copper Guard to parry projectiles. With projectile deflection enabled, aim where you want the projectile to go. Leather Socks or a Copper Guard let you parry fall damage.

![Aiming a parry to deflect a projectile back at an attacker](https://cdn.modrinth.com/data/dMV6OgNj/images/28b1064934cd36dbca20d3b9e739ae58fc0a581e.gif)

![Parrying fall damage with an equipped accessory](https://cdn.modrinth.com/data/dMV6OgNj/images/cf0dd245d56323fab64deda882842e65cc35c6a2.gif)

### Finish an enemy

Finishers are off by default. Enable **Finishers** in the server config, then build the gauge or meet the required parry count. The server can award progress for parries, kick combos, or both. When an eligible enemy displays a finisher prompt, press **H** by default.

## Accessories

Riposte uses **Trinkets** on Fabric and **Curios** on NeoForge. Equip accessories in their dedicated slots to change what you can parry and how often. The original Trinkets demo shows the Fabric interface.

![Equipping Riposte accessories in the Trinkets interface](https://cdn.modrinth.com/data/dMV6OgNj/images/b2278858ccca8dfd60198a2e6029f0ac012f9048.gif)

| Accessory | What it does |
| --- | --- |
| Iron Guard | Enables projectile parries and shortens the cooldown. |
| Leather Socks | Enable fall parries. |
| Copper Guard | Enables projectile and fall parries and shortens the cooldown. |
| Void Guard | Expands the types of damage you can parry and shortens the cooldown. |
| Bloodlustful Ring | Extends the active parry window. |
| Neural Link | Speeds up parry recharge. |
| Shulker Head Plate | Adds a head accessory slot. |
| Honorable Cape | On Fabric, successful parries refund part of the cooldown. |

Some secondary effects vary by loader or server configuration. Iron Guard, Leather Socks, Bloodlustful Ring, Honorable Cape, and Neural Link have recipes.

## Installation

Riposte supports Minecraft 1.21.1 and Java 21. Install the Riposte JAR for your loader.

- **Fabric:** [Fabric API](https://modrinth.com/mod/fabric-api), [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin), and [Trinkets](https://modrinth.com/mod/trinkets). [Mod Menu](https://modrinth.com/mod/modmenu) is optional.
- **NeoForge:** [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) and [Curios](https://modrinth.com/mod/curios).
- **Both loaders:** [Fzzy Config](https://modrinth.com/mod/fzzy-config) and [Player Animation Library](https://modrinth.com/mod/player-animation-library). On NeoForge dedicated servers, PAL is optional server-side.

Use matching Riposte builds on the client and server.

## Settings

- **Server** controls the parry window, cooldown, multi-parry, parrying while using an item, knockback, deflection, kick timing, and finisher eligibility. It also controls accessory effects that depend on server rules.
- **Client** controls key bindings in Minecraft’s Controls menu and visual preferences such as camera recoil, FOV changes, combat flash, and the cooldown HUD in Riposte’s config. Turn off **Show Cooldown HUD** to hide the meter. **F1** hides Riposte’s HUD and finisher prompt with the rest of Minecraft’s HUD.
- **Fabric** also offers Camera parry activation as an alternative to the default keybind. It triggers when you right-click an entity in range.

## Build from source

Use Java 21 and run `./gradlew :build :neoforge:build` (`.\gradlew.bat :build :neoforge:build` on Windows). Fabric artifacts are in `build/libs` and NeoForge artifacts are in `neoforge/build/libs`.

## Credits

Riposte was originally created by NelA470 and inspired by the parry mechanic in Aurukel's [Terramity](https://www.curseforge.com/minecraft/mc-mods/terramity) and [Essence of PARRY](https://www.youtube.com/watch?v=9NPbOl0LGds). See [NOTICE.md](NOTICE.md) for attribution and [LICENSE](LICENSE) for the license.
