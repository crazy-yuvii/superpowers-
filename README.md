# Superpowers SMP (Minecraft 26.3 — Fabric)

Stackable, tiered superpowers mod designed for private SMPs & content creation on **Minecraft 26.3 (Fabric / Java 25)**.

## Included Powers (Stackable up to Tier 3 "Awakened")
| Power | Primary (`R`) | Secondary (`V`) | Cross-Power Combos |
| :--- | :--- | :--- | :--- |
| **Super Flight** | Toggle Flight | Supersonic Boost | + Strength = **Meteor Drop** |
| **Super Speed** | Burst Dash | Toggle Speed Aura | + Elemental = **Blazing Dash** |
| **Telekinesis** | Grab / Release Entity | Launch Entity | + Elemental = **Storm Grip** |
| **Fire & Lightning** | Shoot Fireball | Smite Crosshair | Combos with Speed & Telekinesis |
| **Super Strength** | Leap & Ground Slam | Toggle Heavy Strength | + Invisibility = **Phantom Ambush** |
| **Invisibility & Phasing** | True Invisibility (hides armor & items) | Wall Phasing Burst | Anti-suffocation auto-eject |

## SMP Storytelling Features
- **2.5s 3rd-Person Orb Consume Ritual:** Levitation, spinning floating orb, inward particle spiral, shockwave, sky light pillar, and Blockbench pose via Player Animation Library.
- **PvP Orb Drops:** Defeated players drop 1 Tier of a random power as a physical Power Orb (toggleable).
- **Power Extractor:** Extract 1 Tier back into an Orb for trades, vaults, heists, or lending.
- **Nullifier Pulse Bomb:** Suppresses rival powers within 15 blocks for 15 seconds.
- **Power Tracker Compass:** Locates the most stacked player in the dimension.
- **Director Commands:** `/powers meteor`, `/powers give`, `/powers clear`, `/powers config pvpDrop|griefing|energyRegen`.
- **Cinematic Mode:** Press `H` to hide the dark glassmorphism power HUD for thumbnails/clips.

## How to Build the `.jar`
### Option A — Build Automatically on GitHub (No Local Setup Needed)
1. Upload this folder to a new GitHub repository.
2. Open the **Actions** tab → click **Build Superpowers SMP Mod (26.3 Fabric)** → click **Run workflow**.
3. Download the compiled `.jar` from **Artifacts**.

### Option B — Build Locally on Your PC
1. Install **Eclipse Temurin JDK 25** and **Gradle 9.9.2** (or open in IntelliJ IDEA 2025.3+).
2. In this folder, run:
   ```bash
   gradle build
   ```
3. Grab the compiled JAR from `build/libs/superpowers-smp-26.3-1.0.0+mc26.3.jar`.

## Required & Recommended Mods (Install on BOTH Client & Server)
Player Animation Library explicitly blocks jar-in-jar bundling, so put these alongside your mod JAR in `mods/`:
1. **Fabric API** (`0.167.0+26.3` or newer) — *Required*
2. **Player Animation Library** (`1.3.0+mc.26.x` or `1.2.10+26.3`) — *Recommended for full 3rd-person Blockbench awakening poses*

Run `scripts/download-deps.ps1` (Windows PowerShell) or `scripts/download-deps.sh` (Linux/VPS) to download both dependency JARs automatically from Modrinth!
