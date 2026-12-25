# External architecture references and attribution

This file records candidate public schematics for the ancient sect architecture. These are references for the structure-template integration stage; no third-party schematic binary is currently bundled in this repository.

## Candidates

### Beisi Pagoda Suzhou
- Author: BuildSchem
- Source: https://www.schemcraft.com/schematics/beisi-pagoda-suzhou
- Format: Sponge v2 Java .schem
- Target version: Minecraft Java 1.16.5
- Dimensions: 144 x 120 x 144
- License: Creative Commons Attribution-NonCommercial 4.0 (CC BY-NC 4.0)
- Planned use: extract selected pagoda, gate, gallery, bridge and courtyard modules as visual foundations for the Jade Lotus and Azure Sword complexes.
- Attribution required: BuildSchem, Schemcraft source page, CC BY-NC 4.0. Commercial use is not permitted without separate permission.
- Page status checked: free access; page states no download credits required, but the CC license still requires attribution.

### Yingxian Wooden Pagoda
- Author: BuildSchem
- Source: https://www.schemcraft.com/schematics/yingxian-wooden-pagoda
- Format: Sponge v2 Java .schem
- Target version: Minecraft Java 1.16.5
- Dimensions: 96 x 92 x 96
- License: Creative Commons Attribution-NonCommercial 4.0 (CC BY-NC 4.0)
- Planned use: a standalone scripture-pavilion / ancestral tower module, not a complete sect compound.
- Attribution required: BuildSchem, Schemcraft source page, CC BY-NC 4.0. Commercial use is not permitted without separate permission.
- Page status checked: free access; page states no download credits required, but the CC license still requires attribution.

### White Horse Temple Luoyang
- Author: BuildSchem
- Source: https://www.schemcraft.com/schematics/white-horse-temple-luoyang-premium-minecraft-schematic
- Format: Sponge v2 Java .schem
- Target version: Minecraft Java 1.16.5
- Dimensions: 104 x 54 x 128
- License: Creative Commons Attribution-NonCommercial 4.0 (CC BY-NC 4.0)
- Planned use: reference for multi-courtyard organization, mountain gate, main hall, scripture library, bell/drum towers and connecting galleries. Individual pieces must be adapted to each sect rather than copied as a generic Buddhist temple.
- Attribution required: BuildSchem, Schemcraft source page, CC BY-NC 4.0. Commercial use is not permitted without separate permission.
- Page status checked: page lists free access and CC BY-NC 4.0; despite "Premium" in the page title, the access field says Free.

## Import gate

Before adding any schematic bytes to the mod:
1. Obtain the actual .schem file and retain its original source metadata.
2. Inspect palette and block entities; replace unsupported or modded blocks safely.
3. Convert to a Minecraft 1.16.5 structure template (.nbt) and validate every block state.
4. Create separate intact and damaged variants with safe access routes and no broken spawn/loot logic.
5. Include the required attribution and license text with the distributed assets.
6. Verify that every included structure template exists in the built JAR and can be loaded by the 1.16.5 structure system.

Do not claim these assets are included until the binary templates exist in the repository and are verified in the built JAR.
