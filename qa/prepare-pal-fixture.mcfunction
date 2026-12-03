# Run once on the integrated server in each disposable flat PAL replay world.
gamerule doMobSpawning false
gamerule doDaylightCycle false
gamerule doWeatherCycle false
time set noon
weather clear
tp @a 0.5 -60 5.5 0 0
effect clear @a
gamerule doMobLoot false
gamerule doEntityDrops false
kill @e[type=!minecraft:player]
