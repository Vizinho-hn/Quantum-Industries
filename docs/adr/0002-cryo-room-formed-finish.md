# ADR 0002 — Formed finish of the free cryogenic room

Status: implemented with phase 3 of `docs/design/quantum-cryo-room.md`.

Context: a sealed room of any outline has to read as one industrial multiblock instead of a grid of cubes. The shell is not a fixed plan, so the scaled bones used by the three ready-made cabinets do not fit it.

Decision: the server owns one visual flag. `Cabinet.plates` sets `CryoWallBlock.FORMED` on the walls listed by `CryoRoomScanner.Room.plates`, which adds edges, corners, sealed vestibules and walls behind racks to the faces found by the fill. The positions are saved with the console and removed from its update tag. The client derives the plinth, pylons, crown, lamps and window bezels in `CryoRoomTrim` from the loaded blocks and measures them again every 40 ticks. `CryoGlassBlock` keeps one boolean per side and a multipart state draws only the rim.

Rejected alternatives: sending trim segments in the update tag would grow every packet of a working console; a block entity per wall would cost thousands of entities in a large room; connected textures through a custom model loader would bypass `tools/export-workshop.py`; drawing edge blocks that the player left empty would show a surface without collision.

Consequences: Invar frames and common glass no longer seal a free room. The ready-made plans still use them. Trim can lag up to two seconds behind a block placed outside the room. Inner corners of an L-shaped window have no clamp, because a side only knows its direct neighbour.
