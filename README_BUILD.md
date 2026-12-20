# RoyalSMP Companion (Minecraft 26.1.2 — Fabric)

Lightweight, zero-trust client companion mod designed for **PC** and **Android ARM64 (MojoLauncher / PojavLauncher)**.

## Verified Versions (26.1.2 Unobfuscated)
- Minecraft: `26.1.2` (Official Mojang names, unobfuscated — no Yarn)
- Fabric Loader: `0.18.4`+
- Fabric API: `0.146.1+26.1.2`
- Fabric Loom: `1.15.4` (`net.fabricmc.fabric-loom`)
- Gradle: `9.4.0`
- Java: `25`

## Build `.jar` from Your Phone (No PC Needed)
1. Create a **Private** repository on GitHub (e.g. `royalsmp-companion`).
2. Upload this project folder (including `.github/workflows/build.yml`).
3. Open the **Actions** tab → select **Build RoyalSMP Companion (26.1.2)** → **Run workflow**.
4. Wait ~1–2 minutes, then download the `royalsmp-companion-26.1.2` artifact ZIP containing the `.jar`.

## Build Locally (PC)
```bash
gradle build --no-daemon
```
Output JAR: `build/libs/royalsmp-companion-1.0.0.jar`

## Install in MojoLauncher / PC
1. Make sure **Fabric Loader 0.18.4+** and **Fabric API (`0.146.1+26.1.2`)** are installed.
2. Put `royalsmp-companion-1.0.0.jar` into your `mods/` folder.
3. Put `CompanionBridge.kite.kts` into your server's `plugins/Kite/scripts/` folder and run `/kite reload`.
4. Join your server and run:
   - `/companion status` — verify your handshake and platform (`mobile` or `pc`).
   - `/companion test <your_name> tutorial_intro` — trigger the animated test overlay.
   - `/companion test <your_name> boss_alert` — trigger the red boss alert sequence.
   - `/companion stop <your_name>` — stop playback immediately.

## Security Rules (Keep Never-Break Guarantees)
- NEVER put a GitHub Private Repo token inside this client mod.
- Server-side `CompanionBridge.kite.kts` never accepts raw commands from clients.
- Client payloads are capped at `4096` bytes with strict whitelisted Action IDs.
