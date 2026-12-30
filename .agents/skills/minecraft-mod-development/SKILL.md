---
name: minecraft-mod-development
description: Develop or debug Minecraft mod features in Quantum, especially blocks, entities, recipes, energy, inventories, and client-server synchronization.
---

# Minecraft Mod Development

- In Quantum, read the root `AGENTS.md` and route to the installed `quantum-mod-development` and `minecraft-modding-framework` skills for deeper project or platform guidance.
- Inspect the mod loader and Minecraft version from the current build files; do not assume APIs from a different version.
- Keep gameplay state authoritative on the server. Validate packets, permissions, and player-specific data; synchronize only the state needed by clients.
- Follow existing registry, block entity, menu, capability/component, recipe, and data-generation patterns instead of creating a parallel framework.
- Check persistence and lifecycle behavior: world save/load, chunk unload, dimension changes, restart, and duplicate registration where relevant.
- Keep UI and rendering code from becoming a source of authoritative state. Handle null, unloaded, and stale client state safely.
- Make the smallest complete change and report the relevant build or checks that were actually run.

- Use `minecraft-modding` for loader guidance and `minecraft-testing` to choose tests. Verify signatures against the installed 26.1.2 artifacts. Keep optional tool defaults separate from the project's pinned versions.
- For a simulated drone fleet, maintain one identity per drone across both endpoints. Test that a drone in transit is absent from both, and verify restoration using the persisted operation clock.
