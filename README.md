# XTermsSkyblock 0.3.0 (third stage)

Target: **Paper 26.3**, **Java 25**, built with Gradle 9.2.0. **Not yet compiled or tested in-game.**

## Build
Push the contents of this folder to the root of a GitHub repository. Open **Actions → Build**, then download
the `XTermsSkyblock` artifact (JAR, source zip, release zip). A `v*` tag also publishes a release.
Locally: install JDK 25 and Gradle 9.2.0, run `gradle build`. No Gradle wrapper is included;
run `gradle wrapper` once to generate `gradlew`.

## Install
Copy `XTermsSkyblock.jar` into `plugins/` and restart. SQLite is downloaded by the server on first start.

## Commands
| Command | Use |
|---|---|
| /sb | Menu |
| /is, /is open, /is close, /is visit <player> | Island |
| /hub, /spawn, /warp <hub\|island\|graveyard> | Travel (hub = main world spawn) |
| /bank [deposit\|withdraw <amount\|all>] | Bank |
| /skills, /profile | Progress |
| /collections, /quests, /pets, /minions | Progression |
| /ah, /ah search <text> | Auction House |
| /ah sell <price> [hours], /ah auction <start> [hours] | List the held item (1% fee) |
| /bz, /bz orders, /bz claim | Bazaar |
| /bz buy <item> <amount> <price>, /bz sell ... | Buy order / sell offer (1.25% seller tax) |
| /xterms reload, give, coins, setskill | Admin (`xterms.admin.<name>`) |

`xterms.admin.bypass` ignores build protection (off by default).

## Configure
`plugins/XTermsSkyblock/config.yml`: starting coins, island radius, mob cap, boss timer, mob stats.
Run `/xterms reload` after edits. Data is in `xterms.db`; back it up with the server stopped.

## Done
Profiles, SQLite, islands, graveyard with 5 mobs, 35 custom items (11 weapons, 24 armor pieces),
paged shop, 4 skills, personal bank, Auction House (buy now, bids, search, rarity filter, claim),
Bazaar (orders, instant trades, matching, tax, claim).

Also: collections, 3 daily quests, 4 pets, menu-based minions (not placed on the island;
offline production stops at storage capacity), and basic fishing XP and treasure.

## Not built yet
NPCs and story quests, dungeons and parties, enchanting, alchemy, crafting, reforging, co-op, island
upgrades/levels/missions, sea creatures, custom rods, minion fuel and skins, taming/carpentry/social,
shared bank and interest, events, mining areas, other dimensions, travel menu, MySQL, history views.
