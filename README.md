# ConsoleFilter

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Supported Versions](https://img.shields.io/badge/Minecraft-1.21.1%20--%2026.x+-brightgreen.svg)](https://minecraft.net/)
[![Fabric](https://img.shields.io/badge/Loader-Fabric-blue.svg)](https://fabricmc.net/)
[![NeoForge](https://img.shields.io/badge/Loader-NeoForge-orange.svg)](https://neoforged.net/)
[![Forge](https://img.shields.io/badge/Loader-Forge-red.svg)](https://files.minecraftforge.net/)

**ConsoleFilter** is a high-performance utility mod for Minecraft servers and clients that intercepts and suppresses unwanted console logs in real time. It features Log4j root-level filtering, in-game management via `/consolefilter`, and optional redirected audit logging to `logs/filtered.log`.

Full user documentation, setup guides, and detailed changelogs are available on our [CurseForge](https://www.curseforge.com/minecraft/mc-mods/consolefilter) and [Modrinth](https://modrinth.com/mod/consolefilter) pages.

---

## Compatibility

| Loader | Supported Minecraft Versions | Java Requirement |
| :--- | :--- | :--- |
| **Fabric** | `1.21.1` – `1.21.11` | Java 21+ |
| **Fabric (26.x)** | `26.1` – `26.x+` (Mojang mappings) | Java 25+ |
| **NeoForge** | `1.21.1` – `26.x+` | Java 21+ / Java 25+ |
| **Forge** | `1.21.1` – `26.x+` | Java 21+ / Java 25+ |

---

## Building from Source

Clone the repository and build the target loader subproject with Gradle:

```bash
git clone https://github.com/Sattik-Tarafder/ConsoleFilter.git
cd ConsoleFilter
```

### Build by Loader:

* **Fabric (1.21.1 – 1.21.11)**:
  ```bash
  cd Fabric && ./gradlew build
  ```
* **Fabric (26.x+)**:
  ```bash
  cd Fabric-26.x && ./gradlew build
  ```
* **NeoForge**:
  ```bash
  cd Neoforge && ./gradlew build
  ```
* **Forge**:
  ```bash
  cd Forge && ./gradlew build
  ```

Built `.jar` files are placed in each subproject's `build/libs/` directory.

---

## Downloads & Links

* **CurseForge**: [ConsoleFilter on CurseForge](https://www.curseforge.com/minecraft/mc-mods/consolefilter)
* **Modrinth**: [ConsoleFilter on Modrinth](https://modrinth.com/mod/consolefilter)
* **Issue Tracker**: [GitHub Issues](https://github.com/Sattik-Tarafder/ConsoleFilter/issues)

---

## License

This project is open source and licensed under the [MIT License](LICENSE).
