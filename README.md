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

Let them swing first. Catch the hit, kick them back, or finish the fight with a takedown.

[Controls](#parry-kick-finish) · [Accessories](#accessories) · [Installation](#installation) · [Settings](#settings) · [Changelog](CHANGELOG.md)

## Parry, kick, finish

### Catch a hit. Kick back.

Tap **R** just before the hit lands. Hit that same mob right after the parry and you’ll kick it flying.

![A zombie rushes the player, gets parried, and is knocked back by a kick](docs/media/parry-and-kick.gif)

### Send projectiles back

Put an **Iron Guard** in your parry slot, aim at the pillager, and tap **R** just as the projectile reaches you. With projectile deflection on, it goes right back where you aimed.

![A pillager fires a projectile and the player parries it back toward the pillager](docs/media/projectile-parry.gif)

### Parry fall damage

Take the drop with **Leather Socks** in your parry slot. Tap **R** at the last second and roll out of the landing with your hearts intact.

![The player falls from a height and rolls through the landing without losing health](docs/media/fall-parry.gif)

### Yes, you can parry /kill

With **Void Guard** in your parry slot, even **/kill** can be parried. Watch the hearts in the 26.3 clip. Three commands, three parries, full health.

![Void Guard blocks a lethal command during a timed parry](docs/media/void-guard-parry.gif)

### Finish the fight

Turn on **Finishers** in the server config. Land parries or kick combos to build progress. When **H** pops up over a weakened mob, press it to go in for the finish.

![A weakened zombie attacks, is parried, and is taken down with a sword finisher](docs/media/sword-finisher.gif)

## Accessories

Equip a guard to deflect projectiles, or use Leather Socks or Copper Guard to parry fall damage. Other accessories adjust timing, recharge, or equipment slots.

![Eight accessories in the Riposte creative tab](docs/media/accessories.png)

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

On Windows, use `.\gradlew.bat buildAllReleases`. The JAR names follow `riposte-3.0.3+<minecraft>-<loader>.jar`.

## Credits

**pokesmells** leads development and maintenance at **Bare Minimum Studios**. **NelA470** created the original Riposte, inspired by the parry mechanic in Aurukel's [Terramity](https://www.curseforge.com/minecraft/mc-mods/terramity) and [Essence of PARRY](https://www.youtube.com/watch?v=9NPbOl0LGds). See [NOTICE.md](NOTICE.md) for attribution and [LICENSE](LICENSE) for the license.
