---
name: quantum-visual-design
description: Create or refine Quantum's textures, Blockbench models, HUDs, menus, and visual feedback while matching the game's established style.
---

# Quantum Visual Design

- Read the repository guidance and inspect nearby assets and screens before creating new visual conventions.
- Preserve the established visual language and named themes, including `ResearchTheme` and `CodexTheme` where applicable.
- For textures and models, verify dimensions, UV layout, pivots, scale, transparency, animation frames, and in-game readability against existing assets.
- For HUDs and menus, prioritize clear hierarchy, legible labels, consistent spacing, keyboard/controller flow where present, and feedback for loading, error, and disabled states.
- Keep gameplay state and decisions server-authoritative; visual elements should display validated state rather than invent it.
- Use the project's asset pipeline and naming rules. Preview the result in the target context when available and report any unverified rendering assumptions.

## Multiblocks and distant scenes

- Use `blockbench-model-architect` for voxel proportions and pivots, and `minecraft-resource-pack` for Java assets. Keep Bedrock add-on formats out of NeoForge resources.
- For a portal, verify the whole silhouette including thrusters and trails against the aperture. Compare launch, transfer, arrival and construction at both endpoints. A continuous path through a ring reads as flight.
- Anchor astronomical objects to a sky direction. Compare two translated camera positions at the same viewing angle and field of view. Use a separate zoomed shot to inspect construction details.
- For the Matrioshka preview, select `-PproductionPreview=stellar` with `tests/biofuel-preview.init.gradle` and a disposable preview directory. Inspect the native frames as well as the server assertions.
