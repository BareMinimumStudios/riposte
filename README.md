# Riposte

<p align="center">
<img src="https://cdn.modrinth.com/data/cached_images/2a418daef632186f07359d654469604d994f7002.png" alt="Riposte" width="1080">
</p>

<p align="center">
<a href="https://modrinth.com/mod/riposte"><img src="https://img.shields.io/badge/Modrinth-242424?style=for-the-badge&amp;logo=modrinth&amp;logoColor=E6E6E6" alt="Riposte on Modrinth" height="28"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/riposte"><img src="https://img.shields.io/badge/CurseForge-242424?style=for-the-badge&amp;logo=curseforge&amp;logoColor=E6E6E6" alt="Riposte on CurseForge" height="28"></a>
<a href="https://github.com/BareMinimumStudios/riposte"><img src="https://img.shields.io/badge/Source-242424?style=for-the-badge&amp;logo=github&amp;logoColor=E6E6E6" alt="GitHub source" height="28"></a>
<a href="https://github.com/BareMinimumStudios/riposte/issues"><img src="https://img.shields.io/github/issues/BareMinimumStudios/riposte?style=for-the-badge&amp;labelColor=242424&amp;color=545454" alt="GitHub issues" height="28"></a>
<a href="https://github.com/BareMinimumStudios/riposte/forks"><img src="https://img.shields.io/github/forks/BareMinimumStudios/riposte?style=for-the-badge&amp;labelColor=242424&amp;color=545454" alt="GitHub forks" height="28"></a>
<a href="https://github.com/BareMinimumStudios/riposte/stargazers"><img src="https://img.shields.io/github/stars/BareMinimumStudios/riposte?style=for-the-badge&amp;labelColor=242424&amp;color=545454" alt="GitHub stars" height="28"></a>
</p>

<p align="center"><strong>Minecraft 1.20.1, 1.21.1 &amp; 26.3 · Client &amp; Server</strong></p>

Riposte adds active defense to Minecraft combat. Catch a sword swing just before it lands, then kick the attacker back to make room. With the right gear you can send an arrow back the way it came or time a parry as you hit the ground. Optional finishers let you execute weakened enemies after building an opening.


[Controls](#parry-kick-finish) · [Accessories](#accessories) · [Installation](#installation) · [Settings](#settings) · [Changelog](CHANGELOG.md)

## Parry, kick, finish

### Time your counter

Press **R** just before an incoming hit. A successful melee parry knocks the attacker back. Attack that same enemy during the follow-up window to trigger a kick combo and send them farther away.

![Timing a parry against a melee attack](https://cdn.modrinth.com/data/dMV6OgNj/images/e1454f244cadc5414bfbd0cebe1f298f08eb6b2e.gif)

![Following a parry with an attack to trigger the kick combo](https://cdn.modrinth.com/data/dMV6OgNj/images/f518f7715a516c3ad9eba5100f6d69f05bc1cac7.gif)

### Parry projectiles and fall damage

Equip an Iron Guard or Copper Guard to parry projectiles. With projectile deflection enabled, aim where you want the projectile to go. Leather Socks or a Copper Guard let you parry fall damage.

![Aiming a parry to deflect a projectile back at an attacker](https://cdn.modrinth.com/data/dMV6OgNj/images/28b1064934cd36dbca20d3b9e739ae58fc0a581e.gif)

![Parrying fall damage with an equipped accessory](https://cdn.modrinth.com/data/dMV6OgNj/images/cf0dd245d56323fab64deda882842e65cc35c6a2.gif)

### Execute a finisher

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
| Honorable Cape | Successful parries refund part of the cooldown. |

Some secondary effects vary by loader or server configuration. Iron Guard, Leather Socks, Bloodlustful Ring, Honorable Cape, and Neural Link have recipes. Look for other guards and the Shulker Head Plate in structure chests. On NeoForge, all eight accessories appear in the **Riposte** creative tab.

## Installation

Install the Riposte JAR that matches your Minecraft version and loader. All builds require [Fzzy Config](https://modrinth.com/mod/fzzy-config). Fabric builds also require [Fabric API](https://modrinth.com/mod/fabric-api) and [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin).

| Minecraft | Loader | Java | Additional dependencies |
| --- | --- | --- | --- |
| 1.20.1 | Fabric | 17 | [Trinkets](https://modrinth.com/mod/trinkets), [Player Animator](https://modrinth.com/mod/playeranimator) |
| 1.21.1 | Fabric | 21 | [Trinkets](https://modrinth.com/mod/trinkets), [Player Animation Library](https://modrinth.com/mod/player-animation-library) |
| 1.21.1 | NeoForge | 21 | [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge), [Curios](https://modrinth.com/mod/curios), [Player Animation Library](https://modrinth.com/mod/player-animation-library) |
| 26.3 | Fabric | 25 | [Trinkets Updated](https://modrinth.com/mod/trinkets-updated), [Player Animation Library](https://modrinth.com/mod/player-animation-library) |
| 26.3 | NeoForge | 25 | [KotlinLangForge](https://modrinth.com/mod/kotlin-lang-forge), [Trinkets Updated](https://modrinth.com/mod/trinkets-updated), [Player Animation Library](https://modrinth.com/mod/player-animation-library) |

Use matching Riposte builds on the client and server. [Mod Menu](https://modrinth.com/mod/modmenu) is optional on Fabric. [Better Combat](https://modrinth.com/mod/better-combat) is optional. Riposte waits for Better Combat’s weapon swing to finish before accepting parry input.

## Settings

- **Server** controls the parry window, cooldown, multi-parry, parrying while using an item, knockback, deflection, kick timing, and finisher eligibility. It also controls accessory effects that depend on server rules.
- **Client** controls key bindings in Minecraft’s Controls menu and visual preferences such as camera recoil, FOV changes, combat flash, and the cooldown HUD in Riposte’s config. Turn off **Show Cooldown HUD** to hide the meter. **F1** hides Riposte’s HUD and finisher prompt with the rest of Minecraft’s HUD.
- On 1.21.1 and 26.3, both loaders offer **Camera** parry activation as an alternative to the default keybind. It triggers when you right-click an entity in range. The 1.21.1 and 26.3 builds support hitstop and successful-parry cooldown refunds.

## Build from source

Install the Java 17, 21, and 25 toolchains, then build all five release JARs.

```sh
./gradlew buildAllReleases
```

On Windows, use `.\gradlew.bat buildAllReleases`. The JAR names follow `riposte-3.0.0+<minecraft>-<loader>.jar`.

## Credits

**pokesmells** leads development and maintenance at **Bare Minimum Studios**. **NelA470** created the original Riposte, inspired by the parry mechanic in Aurukel's [Terramity](https://www.curseforge.com/minecraft/mc-mods/terramity) and [Essence of PARRY](https://www.youtube.com/watch?v=9NPbOl0LGds). See [NOTICE.md](NOTICE.md) for attribution and [LICENSE](LICENSE) for the license.
