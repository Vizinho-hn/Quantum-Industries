# Especificação — Sala Criogênica Controlada do Computador Quântico

> **Status:** Aprovado pelo usuário para implementação (Fase 2 — **Claude Opus 5.6**).
>
> Este documento define o visual, os novos blocos, a arquitetura de detecção livre de ambiente selado, o modelo térmico, os contratos de compatibilidade e o plano de verificação para evoluir a câmara do Computador Quântico.

---

## 1. Índice de artes conceituais aprovadas (pendentes de revisão)

Todas as folhas seguem o layout voxel/pixel-art sobre fundo `#0f1522` (mesmo padrão de [`design/concept-art/stone_mill.jpg`](../../design/concept-art/stone_mill.jpg)), adaptadas à família **Avançada / Industrial Quântica** definida em [`nanobanana-prompts.md`](../../design/concept-prompts/nanobanana-prompts.md) (seção D) e [`docs/ART_DIRECTION.md`](../ART_DIRECTION.md).

| Asset | Folha de referência | Status | Papel na sala | Observações de adaptação para o Blockbench |
| :--- | :--- | :---: | :--- | :--- |
| `cryo_wall` | [`cryo_wall.jpg`](../../design/concept-art/cryo_wall.jpg) | **APROVADO** | Parede, piso e teto isolantes modulares (1×1×1) | 6 faces simétricas e ladrilháveis; evita o ruído visual de gaiola do `invar_frame`. |
| `cryo_glass` | [`cryo_glass.jpg`](../../design/concept-art/cryo_glass.jpg) | **APROVADO** | Janela dupla de vácuo (1×1×1, `noOcclusion`) | Usar moldura simétrica nas 6 faces conforme vistas isométrica/frontal/topo. *(Nota: a vista lateral da folha ilustra o vão de vidro duplo com corte estilizado; não copiar as duas fendas ovais na textura lateral final.)* |
| `cryo_door` | [`cryo_door.jpg`](../../design/concept-art/cryo_door.jpg) | **APROVADO** | Porta hermética industrial (1×2×1) | Moldura pesada com gaxeta pneumática, visor estreito embaçado, volante de latão, pinos de trava, cortina de ar no lintel superior e farol ciano/âmbar de intertravamento. |
| `cryo_heat_exchanger` | [`cryo_heat_exchanger.jpg`](../../design/concept-art/cryo_heat_exchanger.jpg) | **APROVADO** | Trocador de calor ativo parede/teto (1×1×1) | Face **externa** com aletas verticais de cobre/Invar, veneziana, ventoinha de 4 pás (`fan` bone animado), duas válvulas de latão e barra ciano no topo. Face **interna** com serpentina de cobre com geada, manifold de latão e calha de condensado. |
| `quantum_computer` | ~~[`quantum_computer.jpg`](../../design/concept-art/quantum_computer.jpg)~~ | **MANTIDO COMO ESTÁ (NÃO REMODELAR)** | **Bloco controlador / estação de interface** | O usuário definiu que o **verdadeiro Computador Quântico** é o criostato dourado suspenso (`dilution_refrigerator`). **NÃO usar `quantum_computer.jpg`** (conceito descartado — não apagar sem pedido, não modelar a partir dele). Manter `design/industrial/quantum_computer.bbmodel`, `models/block/quantum_computer.json`, `textures/block/quantum_computer.png` e `ProcessAssembly.QUANTUM_COMPUTER` (`supply`, `takeup`, `indicator`) **100% intactos**. |
| `cabinet_console` | [`cabinet_console.jpg`](../../design/concept-art/cabinet_console.jpg) | **APROVADO** | Console de operação na face externa (1×1×1) | Traseira plana com flange parafusado e contatos de cobre (encaixa rente em `cryo_wall`), tela ciano com gráfico de onda, bancada inclinada em ebonite com interruptores/teclas e volante de calibração em latão à direita (`drive` bone). |
| `memory_rack` | [`memory_rack.jpg`](../../design/concept-art/memory_rack.jpg) | **APROVADO** | Rack criogênico de memória (1×1×1) | 4 lâminas ópticas horizontais em ebonite com puxadores de latão e LEDs ciano discretos, barramentos horizontais de cobre com leve geada em cima/embaixo, venezianas laterais e portas de empilhamento no topo. |
| Conjunto | [`quantum_cryo_room_overview.jpg`](../../design/concept-art/quantum_cryo_room_overview.jpg) | **APROVADO** | Corte 3/4 da sala selada + eclusa dupla | Sala principal ~7×7×5 + eclusa 3×3×4 com duas `cryo_door`, janela `cryo_glass`, `cabinet_console` embutido, `cryo_heat_exchanger` na parede/teto, portas de serviço no perímetro, o criostato dourado suspenso (`dilution_refrigerator` — verdadeiro Computador Quântico) acima do bloco controlador `quantum_computer` (mantido no modelo atual) e fileiras de `memory_rack`. *(Nota: o cotovelo de cobre no corte superior esquerdo é apenas enquadramento conceitual; o `cryo_heat_exchanger` real cabe em 1×1×1.)* |

### Paleta e contrato de materiais (sem misturar família artesanal)
Conforme [`docs/ERA2_VISUAL_STYLE_GUIDE.md`](../ERA2_VISUAL_STYLE_GUIDE.md) + acento avançado:
- **Gunmetal rebitado quase preto:** `#14161a` · `#1a1d24` · `#2a2f3a` · `#3e4656` · `#586378`
- **Liga Invar (nervuras estruturais):** `#4d5666` · `#6e7685` · `#8b95a5`
- **Ebonite fosca (painéis/lâminas):** `#121317` · `#202229` · `#323640`
- **Latão/Ouro usinado (travas, criostato, anéis):** `#5e4419` · `#8c6828` · `#bd9242` · `#e0ba67` · `#f2d68a`
- **Cobre industrial escovado (serpentinas, barramentos):** `#42180b` · `#6e2812` · `#a34322` · `#d4673b` · `#f09654`
- **Vidro borossilicato + geada discreta:** `#78c2bc` · `#9adbe0` · `#c4f0ec`
- **Acento ciano único (telas, LEDs, qubits, barra de carga):** `#2a8f94` · `#54fcd9` · `#63edff`
- **Âmbar (apenas aviso de intertravamento / calor alto):** `#e0a040` / `#ffaa56`

*Regras duras:* zero texto/letras/logotipos nas texturas, zero degradês suaves, zero peças flutuantes ou coplanares com *z-fighting*, micro-offset `0.02–0.04` se houver peças rotacionadas próximas.

---

## 2. Escopo e preservação dos blocos compartilhados

| Bloco | Situação no repo | Escopo nesta entrega |
| :--- | :--- | :--- |
| `cryo_wall` | **Novo** | Bloco dedicado para paredes, piso e teto isolados da sala criogênica. |
| `cryo_glass` | **Novo** | Bloco dedicado de vidro duplo de vácuo (substitui `minecraft:glass` nas novas construções). |
| `cryo_door` | **Novo** | Porta hermética 1×2 com intertravamento para eclusa dupla. |
| `cryo_heat_exchanger` | **Novo** | Trocador de calor ativo parede/teto com face externa ventilada e face interna fria. |
| `quantum_computer` | Existente (exclusivo) | **Manter modelo, textura e animação intactos** (atua como bloco controlador / estação de interface). Apenas permitir sua descoberta em qualquer posição dentro da sala livre selada (`CryoRoomScanner` / `Cabinet`). |
| `cabinet_console` | Existente (exclusivo) | Novo modelo `.bbmodel` + textura, preservando o bone `drive`. |
| `memory_rack` | Existente (`Cabinet` + `OrbitalStructure`) | Novo modelo `.bbmodel` + textura; validar leitura na Matriosca também. |
| `dilution_refrigerator` | Existente (modelo 3D dinâmico em `FacilityRenderer`) | **Verdadeiro Computador Quântico suspenso na sala:** atualizar [`dilution_refrigerator.png`](../../src/main/resources/assets/quantumindustries/textures/block/dilution_refrigerator.png) (`128×64`, 14 bones) de ruído procedural genérico para pixel art nítida em degraus (estágios dourados/latão, linhas coaxiais de cobre escovado, coroa em gunmetal escuro e grade qubit ciano brilhante) e adaptar `FacilityRenderer.refrigerator()` para pendurar o criostato no teto interno em escala proporcional sem distorção em `customRoom = true`. |
| `invar_frame`, `cooling_fin`, `fe_inlet`, `cryogenic_inlet`, `data_socket`, `data_bus` | Compartilhados com 12–14 usinas (`CrystalReactor`, `DispatchYard`, `FissionPlant`, `FusionPlant`, `Synchrotron`, `PositronTrap`, `Calibration`, etc.) | **Não alterar geometria/IDs nesta etapa.** Continuam aceitos como blocos válidos na casca/serviço da sala (com isolamento/resfriamento menor que os novos blocos dedicados). Um lote futuro separado pode refinar esses blocos compartilhados. |

---

## 3. Arquitetura da sala criogênica de formato livre

Hoje [`Cabinet.java`](../../src/main/java/br/com/quantumindustries/facility/Cabinet.java) valida um molde fixo `Blueprint` (`5×5×5`, `7×7×6`, `9×9×7`, ou `3×3×3` legado com `legacySize = true`). A nova arquitetura introduz **`CryoRoomScanner.java`** (pacote `br.com.quantumindustries.facility`) mantendo `Cabinet.layout()` / `plan()` intacto.

### 3.1 Regras de geometria e detecção (server-authoritative)
- **Ponto de partida da busca (BFS 3D):** bloco imediatamente atrás do console (`worldPosition.relative(front().getOpposite())`).
- **Formato livre:** aceita salas retangulares, em "L", salas de servidores com vários corredores ou formatos arbitrários — basta estarem **totalmente seladas**.
- **Volume mínimo:** pelo menos **27 blocos internos** (`>= 3×3×3` interno, equivalente ao menor gabinete externo `5×5×5` atual). Exceção: saves com `legacySize = true` continuam aceitando o volume legado `1×1×1`–`3×3×3` caso o molde original esteja intacto.
- **Teto de segurança do servidor ("sem tamanho máximo" na prática):** `MAX_INTERIOR = 4096` blocos (ex.: ~16×16×16 ou corredor longo 32×16×8). Isso permite salas industriais enormes sem travar a thread do servidor em caso de flood-fill com uma parede quebrada. Se a BFS atingir `MAX_INTERIOR` ou uma borda de chunk não carregado (`!level.hasChunkAt(pos)`), encerra imediatamente retornando falha (`ROOM_TOO_LARGE` / `BREACH` / `UNLOADED`) com a posição da fuga quando identificável.
- **Modelo de desempenho:**
  - **BFS completa** apenas em: `Action.START`, `Action.FIND`, rescan manual, mudança de estado de porta ou varredura lenta de topologia (~40 ticks).
  - **Regime permanente (`RUNNING`):** o `Facility.tick()` roda a cada `interval() = 5` ticks; nesse ciclo valida **apenas as posições em cache** da casca (`shell`), portas (`doors`), dispositivos internos (`racks`, `exchangers`, `hatches`, `quantum_computer`) e integridade do dono (`canLink` / `accessible`).
- **Blocos aceitos na casca (shell):**
  - *Isolamento alto (novos):* `cryo_wall`, `cryo_glass`, `cryo_door` (fechada), `cryo_heat_exchanger`.
  - *Portas e console:* `cabinet_console` (o próprio), `fe_inlet`, `cryogenic_inlet`, `data_socket`, `material_inlet`/`material_outlet` (opcionais caso presentes).
  - *Legado aceito (compatibilidade 100%):* `invar_frame`, `minecraft:glass`, `cooling_fin`, `memory_rack` (quando encaixado na parede, igual aos gabinetes `5×5×5`/`7×7×6`/`9×9×7`).
- **Interior permitido:** ar, `quantum_computer` (descoberto em qualquer ponto do interior — fallback para `computerPos()` nos moldes legados), `memory_rack` (internos em fileiras ou na casca), `data_bus` (ligando o núcleo ao `data_socket`). Outros blocos opacos ou máquinas são tolerados ou ignorados no volume livre conforme regra de ocupação; o único requisito obrigatório dentro da sala é exatamente **um `quantum_computer`** acessível ao dono (evitar ambiguidade de 2+ núcleos na mesma câmara → condição `AMBIGUOUS`).

### 3.2 Compatibilidade total com saves e testes existentes
- Manter `Cabinet.layout()` e `Cabinet.plan()` gerando os três moldes (`5×5×5`, `7×7×6`, `9×9×7` + `legacySize` `3×3×3`) para que:
  - As abas **Planta**, **Materiais**, **Projetar** e **Montar** em [`FacilityScreen.java`](../../src/client/java/br/com/quantumindustries/client/gui/FacilityScreen.java) continuem funcionando para jogadores que querem um guia pronto.
  - Todos os testes existentes que montam o gabinete via `plan().build(...)` (`ChamberRig.java`, `CabinetPreview.java`, `Chamber.java`, `FacilityRestart.java` e demais ~35 referências em `tests/`) continuem passando sem reescrever o ecossistema de QA.
- Quando `Cabinet` roda com uma sala selada que **não** coincide com o molde padrão (`customRoom = true`), `complete()` e `permits(QuantumComputer)` aceitam o resultado validado pelo `CryoRoomScanner` e salvam a bounding box/flag no NBT para sincronização do renderer.
- Preservar `orbital_link`, `wireless`, `helium3`/`helium4`, `bath_primed`, `preparation` (`VACUUM = 8`, `COLD = 20`, `READY = 26`), `tripped` (`>= 850` / `<= 300`) e `permitUntil = gameTime + 5`.

---

## 4. Novos blocos dedicados (`ModBlocks.java` + `ModItems.java`)

Para cada bloco novo: registro em `core/ModBlocks.java`, item em `ModItems.java` (ou registro automático via `BLOCKS.registerBlock` + item definition 1.21.4+ em `assets/quantumindustries/items/`), `blockstates/`, `models/block/`, `textures/block/`, `loot_table/blocks/`, `recipe/`, chaves em `lang/pt_br.json` e `lang/en_us.json`, e entrada em `tools/export-workshop.py` + `tests/test_workshop_visuals.py`.

### 4.1 `cryo_wall` — Painel de Isolamento Criogênico (`Cryogenic Insulation Wall`)
- **Classe:** bloco sólido simples (`strength(5f)`, `SoundType.METAL`, oclusão total).
- **Função:** parede, piso e teto de isolamento térmico; menor ganho de calor ambiente por m² de superfície (ex.: `0.02` unidades/bloco vs `0.10` no `invar_frame` legado).
- **Propriedades:** sem facing obrigatório (6 faces idênticas e ladrilháveis).

### 4.2 `cryo_glass` — Vidro de Vácuo Criogênico (`Cryogenic Vacuum Glass`)
- **Classe:** bloco translúcido (`strength(3.5f)`, `SoundType.GLASS`, `noOcclusion()`, `isValidSpawn = false`, culling entre `cryo_glass` adjacentes para janelas grandes ficarem limpas).
- **Função:** janela reforçada de baixa condução térmica (ex.: `0.04` unidades/bloco vs `0.15` no `minecraft:glass` vanilla). Permite ver o `quantum_computer` e o criostato interno com nitidez.

### 4.3 `cryo_door` — Porta Hermética Criogênica (`Hermetic Cryogenic Airlock Door`)
- **Altura / Grid:** 1×2 blocos (`DoubleBlockHalf.LOWER`/`UPPER`).
- **Propriedades de BlockState:** `HALF`, `HORIZONTAL_FACING`, `OPEN`, `POWERED`, `INTERLOCK_LOCKED` (boolean sincronizado pelo servidor para o farol ciano/âmbar no lintel).
- **Comportamento de vedação (sem derramar líquido):**
  - **Fechada (`OPEN = false`):** sela perfeitamente o ambiente (vazamento = `0`).
  - **Porta única aberta (`OPEN = true` sem eclusa):** **não** derrama o banho de nitrogênio (ele fica contido no cárter do criostato) e **não** aborta imediatamente a fila de fabricação. Em vez disso, aplica **vazamento térmico controlado** (`+heat` proporcional ao diferencial térmico + pequena perda contínua de vapor no banho de N₂ enquanto aberta), toca aviso sonoro discreto/overlay no console e faz **fechamento automático após ~80–100 ticks** (4–5 s) quando não há entidade obstruindo o vão (`AABB` da porta livre).
  - **Eclusa dupla (Airlock / Vestíbulo):** durante a varredura, o `CryoRoomScanner` identifica quando uma `cryo_door` conecta a sala principal a um **vestíbulo auxiliar selado** (pequena câmara fechada, ex.: 1×2×1 até 6×6×4) que possui outra `cryo_door` voltada para o exterior.
    - **Intertravamento automático:** enquanto uma das duas portas da eclusa está aberta, a outra fica travada (`INTERLOCK_LOCKED = true`, beacon âmbar). Tentar abri-la mostra aviso em PT-BR/EN-US: *"Feche a outra porta da eclusa primeiro."*
    - **Override de emergência:** `Shift + clique` força a abertura mesmo com a outra porta aberta (útil se o jogador ficar preso ou quiser desmontar), disparando o vazamento térmico normal da porta única.
    - **Ciclo pela eclusa:** o jogador entra na eclusa (porta externa aberta, interna fechada), fecha a externa e abre a interna — a sala principal permanece isolada, recebendo apenas um **pulso térmico mínimo (~5–10% de uma abertura direta)**, sem interromper nenhum trabalho em andamento.

### 4.4 `cryo_heat_exchanger` — Trocador de Calor Criogênico (`Cryogenic Heat Exchanger`)
- **Classe:** bloco direcional (`FACING` — idealmente horizontal ou 6 direções se suportar teto, conferindo contrato de `Blueprint.turn()` caso usado em `layout()`; se for 6 direções, usar `BlockStateProperties.FACING` com a face **externa** apontando para fora da sala e a face **interna** voltada para dentro).
- **Ventilação externa real (troca de calor com o ambiente):**
  - Verifica o bloco imediatamente adjacente na direção externa (`pos.relative(facing)`).
  - **Obstruído** (bloco sólido opaco bloqueando a exaustão): resfriamento = **`0`**, ventoinha parada/lenta e alerta diagnóstico no console (`exchanger_blocked`).
  - **Ar livre:** resfriamento base alto (**`12` unidades**, contra `4` do `cooling_fin`).
  - **Bônus ambiental do mundo real:**
    - Bioma frio (`temperature <= 0.15f`): `+3` (total `15`).
    - Bioma quente/Nether (`temperature >= 1.5f` ou `ultraWarm`): `-3` (mínimo `6`).
    - Bloco externo `water`: `+4` (total `16`).
    - Bloco externo `packed_ice` / `ice`: `+4` (total `16`); `blue_ice`: `+6` (total `18`).
- **Animação:** bone `fan` rotacionando em torno do eixo local frontal conforme a carga térmica ativa (quando a sala está `ready()` ou `running()` e o lado externo está desobstruído).

---

## 5. Termodinâmica, escalonamento e equilíbrio

A ideia é tornar **construir uma sala real** recompensador sem quebrar o balanceamento existente:

- **Resfriamento total (`cooling`):**
  ```text
  cooling = (4 × cooling_fins) + Σ(exchanger_cooling) + (4 se helium3+helium4) - ambient_heat_gain - door_leak
  ```
  - `ambient_heat_gain`: soma discreta da área da casca ponderada pelo material (`cryo_wall` ≈ muito baixo, `cryo_glass` ≈ baixo, `invar_frame`/`minecraft:glass` ≈ mais alto) e pelo bioma externo — arredondado para manter números inteiros legíveis no painel do `Cabinet`.
  - **Garantia de retrocompatibilidade:** nos moldes pequenos legados (`5×5×5`, `7×7×6`, `9×9×7`) com `cooling_fin`, `ambient_heat_gain` deve ser compensado ou aplicado apenas acima de um piso de área (`customRoom`) ou com valor mínimo (`0` para os moldes `Blueprint` exatos) para que `FacilityRestart` e `CabinetPreview` não alterem o equilíbrio validado!
- **Capacidade de `memory_rack`:** salas maiores comportam mais racks.
  - Em moldes padrão (`customRoom = false`), manter `limit() = tier + 2` e `fee()` atuais.
  - Em salas livres (`customRoom = true`), escalar gradualmente canais extras e/ou desconto na taxa de despacho conforme a contagem real de `memory_rack` válidos (com teto seguro respeitando `QuantumComputer.LOCAL_GROUPS = 16` e limites de FE/heat).
- **Tempo de preparação proporcional ao volume:** salas muito grandes levam ligeiramente mais tempo/FE para evacuar e resfriar na fase `VACUUM`/`CHILLING` (ou mantêm `VACUUM = 8, COLD = 20, READY = 26` em salas até o volume do `9×9×7` e escalam suavemente acima disso).
- **Proteção térmica:** manter o limiar existente (`heat >= 850` dispara `tripped = true` / `Condition.TEMP`, reabilita quando `heat <= 300`). Se a temperatura subir por porta aberta, o jogador vê a barra subir antes de atingir 850 e pode fechar a porta/eclusa ou adicionar mais trocadores de calor.

---

## 6. Contratos de renderização e testes (`FacilityRenderer`, `ProcessAssembly`, `export-workshop.py`)

### 6.1 `FacilityRenderer.java`
- Hoje [`FacilityRenderer.refrigerator()`](../../src/client/java/br/com/quantumindustries/client/facility/FacilityRenderer.java#L276-L318) assume que o centro da câmara é sempre `radius()` e que o criostato ocupa `(0.5, 1, radius * 0.5)`.
- **Ajuste necessário:**
  - Sincronizar no update tag do `Cabinet` o deslocamento local relativo do `quantum_computer` descoberto (`coreOffset`) e a altura/largura útil do interior (`roomMin`, `roomMax` / `aperture`).
  - Centralizar o bone `cryostat` e `qubits` exatamente acima do `quantum_computer` encontrado (e ajustar o banho translúcido `bath()` ao AABB do interior ou a uma cuba ao redor do núcleo quando o formato não for retangular).
  - Substituir [`dilution_refrigerator.png`](../../src/main/resources/assets/quantumindustries/textures/block/dilution_refrigerator.png) (`128×64`, 14 bones: `cryostat`, `qubits`, `bezel`, `lamps`, `crown`, `pylons`, `plinth`, `liner`, `banks`, `bank_leds`, `ports`, `canopy`, `console`, `scope`) por pixel art nítida preservando os mesmos nomes de bones e UVs esperados (ou atualizando `.bbmodel` → `.geo.json` juntos).
  - Remover/suprimir os bones de casca/forro falso (`liner`, `crown`, `pylons`, `plinth`, `canopy`, `banks`, `bank_leds`, `ports`, `console`, `scope`, `bezel`) quando `customRoom = true`, para não encobrir as paredes reais `cryo_wall`, janelas `cryo_glass` e fileiras reais de `memory_rack` do jogador.
  - Em `customRoom = true`, pendurar o criostato (`cryostat` + `qubits`) diretamente a partir do teto interno em escala proporcional sem esticar excessivamente em salas gigantes.
  - Atualizar `getRenderBoundingBox(Facility)` para cobrir o AABB real da sala sincronizada.

### 6.2 `ProcessAssembly.java`
- **`CABINET_CONSOLE`:** preservar o bone `drive` (eixo `ZP`) alinhado ao volante de calibração em latão da arte [`cabinet_console.jpg`](../../design/concept-art/cabinet_console.jpg).
- **`QUANTUM_COMPUTER`:** **preservar `ProcessAssembly.QUANTUM_COMPUTER` intacto** (`supply`, `takeup`, `indicator` sem alteração), pois o bloco é mantido como controlador/estação de interface.
- **`CRYO_HEAT_EXCHANGER`:** novo entry/renderer (ou `BlockEntityRenderer` leve / `ProcessAssembly`) girando o bone `fan` na face externa quando ativo e ventilado.

### 6.3 `tools/export-workshop.py` e `tests/test_workshop_visuals.py`
- Todos os novos e remodelados `.bbmodel` em `design/industrial/` devem respeitar:
  - Resolução **`64×64`** (`2 texels/unidade` — todas as UVs inteiras, `abs(U-u) == 2 * size[i]`).
  - `min(size) >= 0.5` unidade (sem fatias sub-pixel).
  - **Igualdade byte-a-byte** entre export gerado por `python tools/export-workshop.py` e arquivos commitados em `src/main/resources/assets/quantumindustries/`.
  - `test_inventory_contains_all_idle_parts` (modelo de item inclui todas as peças não-escondidas em repouso).
  - `test_motion_clearance` (varredura de rotação sem colisão entre peças móveis e estáticas, e dentro de `[0, 16]` — atenção especial aos anéis coaxiais do `quantum_computer` e à pá `fan` do `cryo_heat_exchanger`).
  - `cryo_door` tem altura `32` (2 blocos); decidir se fica fora de `ROTATIONS` de bloco único 16×16×16 (como multipart/door vanilla com estados `open`/`hinge`/`half` em `blockstates/`) ou se recebe teste próprio de folga.

---

## 7. Checklist de verificação para o Claude Opus 5.6 (Fase 2)

1. **Blockbench & contratos Python:**
   - `check_model` sem erros nos `.bbmodel` criados/alterados.
   - `python tools/export-workshop.py --check` (ou exportar e confirmar `0` diff).
   - `python -m unittest tests/test_workshop_visuals.py`.
   - Verificar paridade de chaves em `lang/pt_br.json` e `lang/en_us.json`, receitas, loot tables e `items/*.json`.
   - Confirmar por `git diff` que os assets do bloco controlador `quantum_computer` (`design/industrial/quantum_computer.bbmodel`, `src/main/resources/assets/quantumindustries/models/block/quantum_computer.json` e `src/main/resources/assets/quantumindustries/textures/block/quantum_computer.png`) permanecem **intactos / sem diff**.
2. **Testes de servidor e regressão:**
   - `bash tools/verify-expansion.sh facility` (garantindo que os moldes `5×5×5`, `7×7×6`, `9×9×7` e persistência legada continuam passando).
   - Novo cenário de servidor para a sala criogênica livre:
     - Sala em "L" (`>= 27` internos) selada com `cryo_wall` + `cryo_glass` + `quantum_computer` deslocado + `memory_rack` internos.
     - Parede aberta e sala `> 4096` blocos rejeitadas rapidamente sem travar e reportando causa (`BREACH` / `ROOM_TOO_LARGE`).
     - Porta única aberta: banho de N₂ não zera/derrama, `heat` sobe gradualmente, trabalho não aborta de imediato, fecha sozinha quando desobstruída após ~80–100 ticks.
     - Eclusa dupla (`cryo_door` externa + vestíbulo + `cryo_door` interna): intertravamento bloqueia abrir a segunda com a primeira aberta; `Shift + clique` faz override; ciclo normal gera pulso mínimo.
     - `cryo_heat_exchanger`: face externa desobstruída (`12`), obstruída (`0` + alerta), bônus de bioma frio/gelo/água.
     - Save/reload preservando estado da sala, portas e vínculos.
3. **QA visual in-game (cliente isolado):**
   - `-PproductionPreview=cabinet` com `hideGui = true`, capturando:
     - Close-up de cada bloco novo e remodelado em contexto (comparado lado a lado com as folhas de `design/concept-art/`).
     - Sala livre montada com janela `cryo_glass`, `cabinet_console` embutido, `cryo_door` aberta e fechada na eclusa dupla, `cryo_heat_exchanger` face externa (ventoinha) e face interna (serpentina com geada).
     - Criostato `dilution_refrigerator` alinhado sobre o `quantum_computer` sem ruído procedural na textura.
   - Embutir as colagens finais antes/depois na entrega.

---

## 8. Fase 3 — Transformação de Multibloco Formado, Vidro Conectado e Remoção do `invar_frame`

> **Feedback do usuário sobre `build/cryoPreview/screenshots/exterior.png`:** o primeiro protótipo ficou parecendo uma casa/bunker quadriculado. O usuário pediu que: (1) apenas o novo bloco `cryo_wall` componha a casca estrutural da sala livre (`invar_frame` **não** entra mais na sala livre — fica preservado apenas para as outras 12 usinas e moldes/saves legados), (2) `cryo_glass` seja **100% opcional** (uma sala feita só de `cryo_wall` deve selar e funcionar normalmente), e (3) ao fechar a sala, os blocos se conectem e formem um **multibloco industrial liso e imponente** no espírito do gabinete formado anterior.

### 8.1 Regras de composição (`CryoRoomScanner.java` + `CryoRoomRestart.java`)
- **Remover `ModBlocks.INVAR_FRAME.get()` e `Blocks.GLASS`** de `CryoRoomScanner.shell()` e de `gain()`.
- Blocos válidos na casca de salas livres: `cryo_wall` (obrigatório como estrutura base), `cryo_glass` (**opcional** — aceita `0` janelas), `cryo_door`, `cryo_heat_exchanger`, `cooling_fin`, `memory_rack`, `cabinet_console`, `fe_inlet`, `cryogenic_inlet`, `data_socket`.
- `Cabinet.layout()` / `plan()` e `FacilityRestart` permanecem intactos para compatibilidade com saves legados e testes existentes.
- `CryoRoomRestart.java` deve validar explicitamente:
  1. `invar_frame` em uma parede da sala livre é rejeitado como `BREACH`.
  2. Uma sala inteira de `cryo_wall` com **zero** blocos `cryo_glass` sela e opera normalmente.

### 8.2 Vidro de vácuo conectado (`cryo_glass`)
- Blocos `cryo_glass` adjacentes conectam-se perfeitamente entre faces (estado por vizinho / multipart ou equivalente compatível com `export-workshop.py` e `test_workshop_visuals.py`).
- Bordas metálicas em gunmetal + gaxeta ciano aparecem **apenas** nos lados encostados em blocos não-vidro.
- Cantoneiras/grampos de latão aparecem **apenas** nos cantos externos reais da janela inteira — eliminar grades douradas 2×2 repetidas no meio de janelas grandes.

### 8.3 Parede formada (`cryo_wall`) + acabamento 3D dinâmico (`FacilityRenderer.java`)
- **`CryoWallBlock` com propriedade booleana `FORMED`:**
  - Gerenciada pelo servidor em `Cabinet` (igual a `Cabinet.fans()` gerencia `CryoHeatExchangerBlock.LIT`): `FORMED = true` em todos os `cryo_wall` de `room.shell()` quando selada; volta para `FORMED = false` em `leaveRoom()`, `BREACH` ou `preRemoveSideEffects()`.
  - `FORMED = false`: bloco modular individual de construção.
  - `FORMED = true`: painéis internos da parede se fundem em **chapas lisas contínuas de blindagem gunmetal escura** (emendas mínimas discretas, **sem** borda cinza grossa e parafusos repetindo em cada cubo 1×1).
- **Acabamento 3D externo dinâmico em `FacilityRenderer.java` (qualquer tamanho/formato de sala):**
  - Remover o `return` prematuro que escondia toda a arquitetura formada em `f.freeRoom == true`.
  - No `extractRenderState()`, inspecionar os blocos carregados em `roomMin.offset(-1, -1, -1)` .. `roomMax.offset(1, 1, 1)` (sem inflar pacotes de rede) e computar/cachear segmentos de acabamento no perímetro externo real (incluindo salas em "L"):
    - **Rodapé escalonado pesado (`plinth`)** nas arestas inferiores externas (`y = roomMin.y - 1`), pulando vãos de `cryo_door`, `cabinet_console` e faces de `HatchBlock`.
    - **Pilares verticais blindados (`pylons`)** nos cantos externos verticais reais onde duas faces externas horizontais de `cryo_wall` se encontram.
    - **Coroa / cornija superior (`crown`) + faixas emissivas de status (`lamps`)** nas arestas superiores externas (`y = roomMax.y + 1`: verde-azulado apagado em repouso → ciano brilhante quando `ready()`/`running()` → âmbar quente em `venting` ou `heat > 700`), deixando livres `cryo_heat_exchanger` e `cooling_fin` no teto.
    - **Moldura rebaixada (`bezel`)** contornando conjuntos contínuos de janelas `cryo_glass`.
  - Manter o criostato dourado suspenso (`dilution_refrigerator`) pendurado do teto interno sobre o bloco controlador `quantum_computer` **intacto**.
  - Garantir que `getRenderBoundingBox(Facility)` cubra todo o acabamento externo sem *frustum culling*.

### 8.4 Capturas e verificação obrigatórias da Fase 3
- `CryoRoomPreview.java`: destacar moldura de `cryo_wall` com janelas grandes conectadas de `cryo_glass`, incluir captura **`UNFORMED`** (1 bloco faltando) logo antes de **`EXTERIOR`** (multibloco formado) para comparação lado a lado e atualizar `PANEL` mostrando `"Livre • volume"`. Gerar nova colagem `build/cryo/game.png`.
- Rodar também `-PproductionPreview=cabinet` (salvando em `build/cabinetPreview/`) para inspecionar os moldes legados sem as peças decorativas `console`/`scope` removidas.
- Rodar `git diff` vazio em `quantum_computer.*` e nos 6 blocos compartilhados, `python tools/export-workshop.py --check`, `python -m unittest discover -s tests -p "test_*.py"`, `bash tools/verify-expansion.sh cryoroom` e `bash tools/verify-expansion.sh facility`.
