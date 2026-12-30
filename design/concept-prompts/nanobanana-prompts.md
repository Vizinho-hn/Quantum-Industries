# Prompts de arte conceitual — Nano Banana 3

Prompts para gerar a arte conceitual das máquinas que estão abaixo do padrão visual da Serraria Mecânica, do Forno de Ligas a Fole e da Roda-d'água.

## Como usar

1. **Anexe sempre 2 ou 3 prints de referência** junto com o prompt: Serraria Mecânica, Forno de Ligas a Fole e Roda-d'água no Códice (prévia 3D), mais a print do mod de referência da seção (veja "Direção visual" abaixo).
2. **Uma máquina por imagem.** Copie o bloco inteiro do prompt, que já inclui o estilo.
3. Se a arte sair boa mas com um detalhe errado, peça a correção na mesma conversa ("keep everything, but move the shaft socket to the back face").
4. Salve as imagens aprovadas em `design/concept-art/<id_da_maquina>.png` (ex.: `design/concept-art/stone_mill.png`) e me mande.
5. A arte é **referência, não planta**: no Blockbench eu adapto à grade de 16 px, às alturas de eixo e às conexões reais do mod.

**Regras fixas do mod (já embutidas nos prompts):**
- 1 bloco = 16×16×16 px de geometria. Eixos mecânicos entram centralizados na face (Y = 8).
- "Frente" = a face voltada para o jogador quando ele coloca o bloco.
- Nada de texto, logotipos, cenário, gradiente suave ou formas orgânicas arredondadas.

**Direção visual (decidida em 18/12/2026):**
- **Mecânica** (seção A): inspirada no **Create**. Mecanismos grandes e legíveis, eixos, engrenagens e manivelas à mostra, madeira, latão e carcaças de pedra e ferro.
- **Industrial** (seções B e C): acabamento no nível do **Oritech**. Carcaças em camadas, painéis chanfrados, peças móveis legíveis, com os materiais do `ERA2_VISUAL_STYLE_GUIDE.md` (ferro fundido, aço rebitado, cobre, latão, porcelana, ebonite, tijolo refratário, vidro).
- **Avançada** (seção D): metal quase preto com **uma única cor de destaque, ciano** (a identidade do Códice), e **tela ao vivo na frente** da máquina mostrando um gráfico simples de eficiência, ideia inspirada no **CelesTech**. O CelesTech é referência de ideia, não de acabamento: o autor declara que os modelos dele ainda são provisórios.
- Os prompts citam os mods só como referência de estilo e pedem para **não copiar nenhum bloco existente**. O modelo final é refeito do zero no Blockbench.

**Referências para anexar:** além das prints do seu mod, anexe uma print do Create para a seção A, uma do Oritech para as seções B e C, e uma do CelesTech (tela ao vivo) para a seção D.

---

## A. Mecânica (estilo Create)

### A1. Moinho de Pedra — `stone_mill`
```text
Concept art of a Minecraft mod machine block called "Stone Mill", in a mechanical style inspired by the Create mod (chunky, readable mechanisms with visible shafts, gears and cranks; warm oak wood, brass fittings, grey stone-and-iron casings) and matching the attached reference images, without copying any existing block: blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A hand-cranked stone grain mill that fits in exactly 1×1×1 block and is about two-thirds of a block tall: two round millstones stacked inside a sturdy low wooden frame, a wooden funnel hopper on top where items are dropped in, a small iron spout on the front face where flour comes out, a short hand crank on the side, and a square mechanical shaft socket centered on the back face for rotation input.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### A2. Prensa Mecânica de Fuso — `screw_press`
```text
Concept art of a Minecraft mod machine block called "Screw Press", in a mechanical style inspired by the Create mod (chunky, readable mechanisms with visible shafts, gears and cranks; warm oak wood, brass fittings, grey stone-and-iron casings) and matching the attached reference images, without copying any existing block: blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A manual screw press that fits in exactly 1×1×1 block: a heavy wooden gantry frame, a thick vertical bronze threaded screw in the center with a horizontal iron capstan bar on top for turning, a flat iron pressing plate under the screw, a wooden pressing basket with slats, and a collecting tray with a small lip at the front where the extracted grease drips out. A square mechanical shaft socket is centered on the back face so a rotating shaft can also drive it.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### A3. Guincho Gravitacional — `gravity_winch`
```text
Concept art of a Minecraft mod machine block called "Gravity Winch", in a mechanical style inspired by the Create mod (chunky, readable mechanisms with visible shafts, gears and cranks; warm oak wood, brass fittings, grey stone-and-iron casings) and matching the attached reference images, without copying any existing block: blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A gravity energy-storage winch that fits in exactly 1×1×1 block and stands on top of an open shaft: a narrow wooden A-frame with iron brackets, a horizontal rope drum wound with thick rope in the middle, a ratchet wheel with an iron pawl for the lock mode, a brake lever on one side, and the rope dropping straight down through an opening in the bottom toward a hanging stone counterweight (show the counterweight separately below the block). A square mechanical shaft socket is centered on one side face, aligned with the drum axle.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

---

## B. Industrial e eletromecânica

> Todos os prompts desta seção e da seção C começam com o mesmo bloco de estilo industrial (acabamento Oritech).

### B1. Motor Elétrico — `electric_motor`
```text
Concept art of a Minecraft mod machine block called "Electric Motor", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: heavy sand-cast dark iron, riveted gunmetal steel, brushed copper windings, machined brass fittings, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An early industrial electric motor that fills a 1×1×1 block: a horizontal cylindrical cast-iron housing with cooling ribs, sitting on a heavy iron foot plinth bolted at the corners, a visible band of copper coil windings through a ventilation grille, a brass bearing cap on the front with a square output shaft socket centered on the front face, and a porcelain-insulated electrical terminal box on the back face where power cables connect. A small analog brass gauge on top.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B2. Alternador Eletromagnético — `electromagnetic_generator`
```text
Concept art of a Minecraft mod machine block called "Electromagnetic Alternator", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: heavy sand-cast dark iron, riveted gunmetal steel, brushed copper windings, machined brass fittings, white porcelain insulators, black ebonite panels. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A self-excited industrial alternator that fills a 1×1×1 block: a laminated iron stator ring with exposed copper field coils, a rotor visible through an open side window, a brass slip-ring and brush assembly, a small black ebonite rectifier panel with two porcelain bushings, and a thermal cut-out switch. The square mechanical input shaft socket is centered on the back face; the electrical output terminal is on the front face.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B3. Serraria Elétrica — `electric_sawmill`
```text
Concept art of a Minecraft mod machine block called "Electric Sawmill", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block; it is the electric successor of the attached wooden Mechanical Sawmill. Industrial materials: riveted gunmetal steel, dark oiled industrial oak, brushed copper, machined brass, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A low electric sawmill table about three-quarters of a block tall, filling a 1×1 footprint: a heavy oak-plank work table on a steel frame, a large circular saw blade protruding through a slot in the table, a steel blade guard, a small electric motor hung under the table driving the blade with a belt, a log feed guide on the input side, and a chute on the opposite side for planks and wood pulp. A porcelain-insulated power terminal on the back face.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B4. Fornalha Elétrica — `electric_furnace`

Aprovada em aço claro, com tijolo só na câmara e cobre nos seis lados. Referência: `design/concept-art/electric_furnace_steel.png`.

```text
Concept art of a Minecraft mod machine block called "Electric Furnace", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: kilned refractory firebrick, riveted gunmetal steel, glowing constantan resistance coils, brushed copper, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A resistive electric furnace that fills a 1×1×1 block: a firebrick chamber wrapped in a riveted steel shell, a heavy iron door on the front with a small glass inspection window showing orange glowing coils inside, a vertical row of porcelain insulators holding copper bus leads on the back face (power input), a brass temperature dial, and a small exhaust vent on top. Provide one extra isometric view in the "lit" state with warm orange glow from the window.
Every part must have a visible mechanical purpose. Show 5 views on a plain dark-blue background: isometric 3/4 view, lit isometric view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B5. Fundidora de Ligas Elétrica — `electric_alloy_smelter`
```text
Concept art of a Minecraft mod machine block called "Electric Alloy Smelter", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block; it is the electric successor of the attached Bellows Alloy Kiln. Industrial materials: kilned refractory firebrick, riveted gunmetal steel, glowing constantan coils, brushed copper, machined brass, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An electric alloy smelter that fills a 1×1×1 block: two small top-loading crucible hatches side by side on top (two metal inputs), a firebrick heating chamber in a riveted steel jacket, a tilting pouring spout on the front leading into an ingot mold tray, porcelain-insulated copper terminals on the back face for power, and a brass pressure/temperature gauge. Provide one extra isometric view in the "lit" state with glowing molten metal in the spout.
Every part must have a visible mechanical purpose. Show 5 views on a plain dark-blue background: isometric 3/4 view, lit isometric view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B6. Prensa Eletromecânica — `electromechanical_press`
```text
Concept art of a Minecraft mod machine block called "Electromechanical Press", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: heavy sand-cast iron, riveted gunmetal steel, machined brass, brushed copper, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An electrically driven stamping press that fills a 1×1×1 block: a C-shaped cast-iron frame, a vertical ram with a flat die moving down onto an anvil bed at the front, a large flywheel on one side driven by a small electric motor through a belt, brass guide columns, and a porcelain-insulated power terminal on the back face. The workpiece area is open at the front.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B7. Trefiladora de Bancada — `wire_drawing_bench`
```text
Concept art of a Minecraft mod machine block called "Wire Drawing Bench", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: dark oiled industrial oak, riveted gunmetal steel, machined brass, brushed copper. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A wire drawing bench that fills a 1×1×1 block and can be driven by hand or by electric power: a long heavy oak bench top on iron legs, a steel die plate with a row of shrinking holes in the middle, a copper rod entering on one side and thin copper wire coming out the other side onto a brass take-up spool, a hand crank on the spool, and a small electric drive with porcelain terminals on the back. Provide one extra isometric view in the working state with a faint warm glow at the die.
Every part must have a visible mechanical purpose. Show 5 views on a plain dark-blue background: isometric 3/4 view, working isometric view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B8. Gerador Termoelétrico — `thermoelectric_generator`
```text
Concept art of a Minecraft mod machine block called "Thermoelectric Generator", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: riveted gunmetal steel, brushed copper, white porcelain insulators, black ebonite. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A Seebeck-effect generator about four-fifths of a block tall, filling a 1×1 footprint: a sandwich of alternating copper and dark-metal thermocouple plates in the middle, a hot-side heat-collector plate with dark red tint on the left face and a cold-side finned heat sink with pale blue tint on the right face (heat sources are placed against these faces), and a porcelain-insulated electrical output terminal on the front face. A small analog brass voltmeter on top.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B9. Gerador a Combustão — `combustion_generator`
```text
Concept art of a Minecraft mod machine block called "Combustion Generator", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: heavy sand-cast iron, kilned refractory firebrick, riveted gunmetal steel, borosilicate glass, brushed copper, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An industrial combustion generator that fills a 1×1×1 block: a firebrick firebox with a heavy iron coal door on the front, a vertical borosilicate glass lava tank on one side with brass bands, a small dynamo with copper windings on top, a short exhaust chimney, and porcelain-insulated copper output terminals on the back face. Provide one extra isometric view in the "lit" state with fire glow through the door and lava visible in the tank.
Every part must have a visible mechanical purpose. Show 5 views on a plain dark-blue background: isometric 3/4 view, lit isometric view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B10. Painel Solar — `solar_panel`
```text
Concept art of a Minecraft mod machine block called "Solar Panel", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: riveted gunmetal steel, deep blue photovoltaic cells, brushed copper, white porcelain insulators. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A low solar panel slab about one-third of a block tall, filling a 1×1 footprint: a flat grid of deep blue photovoltaic cells with thin silver bus lines under a glass cover, a riveted steel frame, short steel legs at the corners, and a small porcelain junction box with copper leads on one side.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B11. Analisador de Rede Elétrica MK1 — `electrical_network_analyzer`
```text
Concept art of a Minecraft mod machine block called "Electrical Network Analyzer MK1", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: black ebonite panels, riveted gunmetal steel, machined brass, brushed copper, white porcelain. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A wall-mounted instrument cabinet slightly smaller than a block: a black ebonite front panel with three round analog brass meters (injection, delivery, losses), a small rotary selector switch, an indicator lamp, and a copper probe connector protruding from the back face that clamps onto a cable.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B12. Interruptor Elétrico Industrial — `industrial_circuit_switch`
```text
Concept art of a Minecraft mod machine block called "Industrial Circuit Switch", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: black ebonite base, brushed copper blades, white porcelain insulators, machined brass. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A low knife switch block about two-thirds of a block tall, filling a 1×1 footprint: a black ebonite base plate, two copper knife blades on a hinge with an insulated handle, porcelain insulator posts, and copper cable terminals on the left and right faces. Show two states: open (blades raised) and closed (blades seated in the jaws).
Every part must have a visible mechanical purpose. Show 5 views on a plain dark-blue background: isometric view open, isometric view closed, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B13. Transdutor Piezoelétrico — `piezo_switch`
```text
Concept art of a Minecraft mod machine block called "Piezoelectric Transducer", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: riveted gunmetal steel, pale quartz crystal, brushed copper. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A very thin floor plate, only 2 pixels tall, slightly inset from the block edges: a riveted steel tread plate with a diamond anti-slip pattern, small pale quartz crystal elements visible at the corners through slots, and tiny copper contacts on the edges where cables connect.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### B14. Transportador de Itens de Vidro e Cobre — `pneumatic_tube`
```text
Concept art of a Minecraft mod pipe block called "Glass and Copper Item Tube", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: borosilicate glass and brushed copper. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A modular item transport tube: a square glass tube about 9 pixels wide with copper reinforcement rings every few pixels, and a copper junction core cube where several tubes meet. Show: a straight segment, a corner, a T-junction and a 6-way cross junction, so the connection pieces are clear.
Show the pieces in isometric view and from the top on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

---

## C. Química, gases e criogenia (industrial)

### C1. Torno de Precisão — `precision_lathe`
```text
Concept art of a Minecraft mod machine block called "Precision Lathe", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: heavy sand-cast iron, riveted gunmetal steel, machined brass, brushed copper. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A compact metal lathe about nine-tenths of a block tall, filling a 1×1×1 block: a cast-iron bed with ways, a headstock with a three-jaw chuck on the left, a tailstock on the right, a tool carriage with a cutting bit in the middle, a grease cup on the headstock, and a power terminal on the back face. Items enter on the left face and leave on the right face.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### C2. Célula Eletrolítica — `electrolytic_cell`
```text
Concept art of a Minecraft mod machine block called "Electrolytic Cell", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: acid-resistant lead, borosilicate chemical glass, brushed copper, white porcelain, black ebonite. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An electrolysis cell that fills a 1×1×1 block: a lead-lined tank with a glass front window showing pale teal electrolyte, two vertical electrodes (one copper, one dark graphite) hanging from an ebonite lid, porcelain insulators with copper bus bars on top, a small gas outlet pipe, and a drain spout at the front. Power terminals on the back face.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### C3. Coletor Atmosférico — `atmospheric_collector`
```text
Concept art of a Minecraft mod machine block called "Atmospheric Collector", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: riveted gunmetal steel, brushed copper, machined brass, borosilicate glass. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An air collector that fills a 1×1×1 block: a box housing with a horizontal intake fan (propeller) visible through a grille on the top face, layered fiber filter cartridges sliding in from the side, a vertical gas cylinder clamped on the front with a brass valve, and copper piping from the fan to the cylinder.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### C4. Compressor de Pistões — `air_compressor`
```text
Concept art of a Minecraft mod machine block called "Piston Air Compressor", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: heavy sand-cast iron, riveted gunmetal steel, machined brass, brushed copper. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A two-cylinder piston compressor that fills a 1×1×1 block: a cast-iron crankcase at the bottom, two vertical finned cylinders in a V or inline arrangement, a visible crankshaft and connecting rods through a side inspection opening, a pressure gauge, a brass outlet valve on the front face where the compressed cylinder exits, and a power terminal on the back.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### C5. Trocador de Calor — `heat_exchanger`
```text
Concept art of a Minecraft mod machine block called "Heat Exchanger", with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: riveted gunmetal steel, brushed copper coils, machined brass, borosilicate glass with frost. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A gas liquefaction heat exchanger that fills a 1×1×1 block and sits on top of water or ice: a vertical steel shell, tightly wound copper cooling coils visible through slots with light frost on them, an open bottom grate that touches the cooling source below, a brass inlet valve for the gas cylinder, and a small glass sight tube showing a pale blue liquid on the front.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### C6. Coluna Criogênica + Condensador de Refluxo — `cryogenic_column` + `reflux_head`
```text
Concept art of a two-block-tall Minecraft mod machine called "Cryogenic Column" with a "Reflux Condenser" on top, with the finish quality of the Oritech mod (chunky layered casings, beveled panels, readable moving parts) and the pixel-art density of the attached reference images, without copying any existing block. Industrial materials: riveted gunmetal steel, brushed copper, machined brass, frosted borosilicate glass, white insulation. Blocky voxel geometry on a 16×16×16 pixel grid per block, crisp pixel-art textures with stepped shading.
Bottom block (1×1×1): an insulated fractional distillation column base with frost, a glass sight window with pale blue liquid, and two separate output valves at the front (one for nitrogen, one for oxygen) with brass handwheels. Top block (slightly narrower, 12 pixels wide): a reflux condenser head with copper coil and cooling fins, connected to the column by a flanged joint.
Every part must have a visible mechanical purpose. Show the assembled 1×2 structure and each block separately: isometric 3/4 view, front, side and top orthographic views on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

---

## D. Matéria, dados e tecnologia avançada

> Metal quase preto, destaque ciano único e tela ao vivo com gráfico de eficiência na frente. Ainda sem guia visual escrito: se as artes ficarem boas, elas viram a base desse guia.

### D1. Gravadora de Circuitos — `circuit_engraver`
```text
Concept art of a Minecraft mod machine block called "Circuit Engraver", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, brushed copper, small cyan indicator lights. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A low engraving machine about two-thirds of a block tall, filling a 1×1 footprint: a flat work bed holding a thin silicon wafer, a gantry with an engraving head that travels in stripes over the wafer and emits a thin cyan beam, a cooling pipe to the head, and a data cable socket on the back face.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D2. Analisador de Materiais — `material_analyzer`
```text
Concept art of a Minecraft mod machine block called "Material Analyzer", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, polished lenses, small cyan screen. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An X-ray diffraction analyzer that fills a 1×1×1 block: a sample stage in the center, a rotating turret with three brass microscope objectives above it, a slot on the side where a strip of diffraction film is fed, a small cyan screen on the front showing a crystal lattice pattern, and a power terminal on the back.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D3. Banco Atômico (3 blocos) — `matter_decomposer` + `atomic_bank` + `matter_assembler`
```text
Concept art of a three-block-wide Minecraft mod multiblock called "Atomic Bank", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, brushed copper, small cyan indicator lights. Blocky voxel geometry on a 16×16×16 pixel grid per block, crisp pixel-art textures with stepped shading.
A row of three blocks facing the viewer. Left block "Matter Decomposer": a hopper on top feeding a pair of heavy recovery rollers and a rotating arm, slightly narrower than a full block in depth. Center block "Atomic Bank": a vault-like storage core with six small labeled-by-color gauge windows (one per element balance), slots for blueprint documents on the front and a power cable socket on the back. Right block "Matter Assembler": a compact assembly arm over a small build platform. Small green indicator lights on the touching sides confirm each arm is connected.
Every part must have a visible mechanical purpose. Show the assembled row and each block separately: isometric 3/4 view, front, side and top orthographic views on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D4. Computador Quântico — `quantum_computer`
```text
Concept art of a Minecraft mod machine block called "Quantum Computer", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, brushed copper, frosted glass, small cyan lights. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
An early-industrial take on a quantum computer that fills a 1×1×1 block: a central glass cylinder with a stacked brass "chandelier" of cooling stages and copper wires inside, glowing faint cyan, framed by a riveted steel cabinet, a small screen showing a queue of orders on the front, a storage hatch on top where materials are loaded, and an output hatch on the bottom.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D5. Gabinete de Computação — `cabinet_console` + `memory_rack`
```text
Concept art of two Minecraft mod blocks that form a modular computing cabinet around a quantum computer, in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, brushed copper, small cyan lights. Blocky voxel geometry on a 16×16×16 pixel grid per block, crisp pixel-art textures with stepped shading.
Block 1 "Computing Console" (1×1×1): an operator desk with a slanted ebonite control panel, rows of toggle switches, a small cyan screen, and a slot for a calibrated core. Block 2 "Memory Rack" (1×1×1): a tall steel rack with vertical slide-in memory modules, each with a small indicator lamp, and ventilation slots. Also show a 3×3×3 cabinet built from rack blocks with the quantum computer in the center, one block above the floor, to show how they combine.
Every part must have a visible mechanical purpose. Show isometric 3/4 views of each block, the assembled cabinet, plus front and side orthographic views of each block on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D6. Câmara de Calibração (multibloco 3×3) — `calibration_chamber` e peças
```text
Concept art of a 3×3 Minecraft mod multiblock called "Calibration Chamber", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, invar alloy (pale grey-green steel), brushed copper, machined brass, frosted glass, small cyan, green, orange and blue indicator arrows. Blocky voxel geometry on a 16×16×16 pixel grid per block, crisp pixel-art textures with stepped shading.
A flat 3×3 chamber built from distinct blocks: a central "Calibration Chamber" block with a frosted glass cell holding a crystal core on an "Optical Cradle"; edge blocks of "Invar Frame" (rigid lattice frame) and "Cryogenic Cooling Fin" (stacked frosty fins); and port blocks — "Power Inlet" (porcelain-insulated copper terminal), "Material Inlet" (green arrow hatch), "Product Outlet" (orange arrow hatch), "Cryogenic Inlet" (nitrogen cylinder clamp with blue arrow) and "Data Socket" (multi-pin connector). Each port block must be recognizable by its shape, not only by its color.
Show the assembled 3×3 chamber in isometric view, and each block type separately in isometric view, on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D7. Leitor de Estoque — `stock_reader`
```text
Concept art of a Minecraft mod machine block called "Stock Reader", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, small cyan screen. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A sensor block that fills a 1×1×1 block and is placed against a chest: the back face is a flat clamp plate with a scanning slot that touches the chest, the front face has a small cyan display showing item counts behind a brass bezel, and a data cable socket on the side.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D8. Farol de Origem + Pedestais de Ressonância — `origin_beacon` + `resonance_pylon`
```text
Concept art of a Minecraft mod ritual-observatory setup, in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, machined brass, polished lenses, black ebonite, faint cyan and starlight-white glow. Blocky voxel geometry on a 16×16×16 pixel grid per block, crisp pixel-art textures with stepped shading.
Center block "Origin Beacon": a half-block-tall brass and steel observation base with a circular socket on top where a star compass is placed, a small dial on the front, and a power terminal on the back. Four "Resonance Pylons" around it at the corners of a 5×5 square: slim pedestals about 12 pixels wide and 14 pixels tall, each with a small offering cradle on top holding a different item (bronze gear, polished lens, grey crystal, echo condensate). Faint light beams link the pylons to the beacon.
Show the whole 5×5 arrangement in isometric view, plus the beacon and one pylon separately in isometric, front and side views, on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D9. Estação de Retorno + Antena de Retorno — `return_station` + `return_antenna`
```text
Concept art of a two-block-tall Minecraft mod radio station, in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: riveted gunmetal steel, black ebonite, machined brass, brushed copper, polished lenses, small cyan lights. Blocky voxel geometry on a 16×16×16 pixel grid per block, crisp pixel-art textures with stepped shading.
Bottom block "Return Station" (1×1×1): a radio transceiver cabinet with a slanted ebonite panel, a tape reel recorder on the front, a TX/RX selector switch, and power and data cable sockets on the back. Top block "Return Antenna" (slightly smaller than a block): a small parabolic dish made of brass panels with a polished lens at its focus, mounted on a short lattice mast with a copper lightning rod on top. The dish points forward, toward a second station far away.
Show the assembled station in isometric view, each block separately, and front and side orthographic views, on a plain dark-blue background. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

### D10. Cofre Quântico — `quantum_vault`
```text
Concept art of a Minecraft mod storage block called "Quantum Vault", in an advanced dark-metal style: near-black gunmetal casings with a single cyan accent color for lights and screens, Oritech-level finish quality and the pixel-art density of the attached reference images, without copying any existing block. Where the machine has a front display, it is a live in-world screen showing a simple efficiency graph (a curve with a marker at the current operating point). Materials: heavy riveted gunmetal steel, machined brass, black ebonite, small cyan lights. Blocky voxel geometry on a 16×16×16 pixel grid, crisp pixel-art textures with stepped shading.
A heavy safe that fills a 1×1×1 block: a thick round vault door on the front with a brass locking wheel and bolts, reinforced riveted corners, a small cyan status lamp above the door, and hinge blocks on one side.
Every part must have a visible mechanical purpose. Show 4 views on a plain dark-blue background: isometric 3/4 view, front, side and top orthographic views. No text, no scenery, no smooth gradients, no rounded organic shapes.
```

---

## Fora desta lista (de propósito)

- **Dínamo Manual:** o guia da oficina manda manter o modelo e, no máximo, polir a textura.
- **Serraria Mecânica, Forno de Ligas a Fole, Rodas-d'água, eixos, engrenagens:** já são a referência.
- **Minérios, blocos de metal, tubos de fluido, dutos refratários, barramentos e esteiras:** são infraestrutura modular. Se quiser revisar depois, é um lote à parte.

## Pontos para conferir

Algumas máquinas não têm descrição no Códice e foram descritas a partir do nome: `memory_rack`, `optical_cradle`, `data_socket`, `cooling_fin`, `invar_frame`, `fe_inlet`, `material_inlet`, `material_outlet`, `cryogenic_inlet`, `quantum_vault`, `electric_alloy_smelter`, `electromechanical_press`, `wire_drawing_bench` e `solar_panel`. Se alguma faz outra coisa, ajuste o prompt antes de gerar.
