# Riposte

![Riposte](https://cdn.modrinth.com/data/cached_images/2a418daef632186f07359d654469604d994f7002.png)

Read the incoming hit, time your parry, and counter with a kick. Equip accessories to redirect projectiles, parry a fall, or shorten the wait before your next parry. Enable finishers to turn a fight you’ve controlled into an execution.

**Minecraft 1.21.1 · Fabric and NeoForge · Java 21**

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

## Choose your accessories

**Iron Guard** helps against projectile attacks. **Leather Socks** give you a way to recover from a fall. **Copper Guard** covers both, while **Void Guard** handles a wider range of hits. **Bloodlustful Ring** gives you a longer window to parry, **Neural Link** speeds up recharge, and **Shulker Head Plate** adds a head slot. On Fabric, **Honorable Cape** refunds part of your cooldown after a successful parry.

![Equipping Riposte accessories in the Trinkets interface](https://cdn.modrinth.com/data/dMV6OgNj/images/b2278858ccca8dfd60198a2e6029f0ac012f9048.gif)

## Install

Riposte supports Minecraft 1.21.1 and Java 21. Install the Riposte JAR for your loader.

- **Fabric:** [Fabric API](https://modrinth.com/mod/fabric-api), [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin), and [Trinkets](https://modrinth.com/mod/trinkets). [Mod Menu](https://modrinth.com/mod/modmenu) is optional.
- **NeoForge:** [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) and [Curios](https://modrinth.com/mod/curios).
- **Both loaders:** [Fzzy Config](https://modrinth.com/mod/fzzy-config) and [Player Animation Library](https://modrinth.com/mod/player-animation-library). On NeoForge dedicated servers, PAL is optional server-side.

Use matching Riposte builds on the client and server.

## Make it your own

Tune your parry window, cooldown, kick timing, knockback, and finisher rules on the server. On the client, adjust the camera and flash effects or turn off **Show Cooldown HUD**. **F1** hides the meter and finisher prompt along with Minecraft’s HUD.

## Credits

Riposte was originally created by NelA470 and inspired by the parry mechanic in Aurukel's [Terramity](https://www.curseforge.com/minecraft/mc-mods/terramity) and [Essence of PARRY](https://www.youtube.com/watch?v=9NPbOl0LGds). See [NOTICE.md](https://github.com/BareMinimumStudios/riposte/blob/main/NOTICE.md) for attribution and [LICENSE](https://github.com/BareMinimumStudios/riposte/blob/main/LICENSE) for the license.

[Source and changelog](https://github.com/BareMinimumStudios/riposte)
