# Estilo novo e piloto da Fornalha Elétrica Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Definir o estilo novo das telas com o usuário e entregar a Fornalha Elétrica refeita (bloco, tela e óculos) como padrão para o resto do mod.

**Architecture:** O estilo sai de uma rodada de imagens aprovadas. A tela passa a usar uma base nova, `PanelScreen`, que desenha uma folha PNG e escreve por cima só os valores vivos, com as posições em uma única classe `Layout` lida pelo menu e pela tela. O bloco continua no fluxo atual: `.bbmodel` → `tools/export-workshop.py` → recursos do jogo.

**Tech Stack:** Java 25, Minecraft 26.1.2, NeoForge 26.1.2.125, Gradle 9.2.1, Python 3 com Pillow, Blockbench, Google AI Studio (Nano Banana 3).

**Spec:** [2026-12-25-redesign-visual-design.md](../specs/2026-12-25-redesign-visual-design.md)

## Global Constraints

- Função, receitas, IDs, NBT, custos e taxas da Fornalha não mudam. `ElectricFurnaceBlockEntity.java` não é editado.
- Ordem dos slots: `INPUT_SLOT` 0, `OUTPUT_SLOT` 1, `HEATER_SLOT` 2, 27 da mochila, 9 da barra.
- O painel com as abas laterais cabe em 320 × 240, o menor espaço que o Minecraft garante. Sem escala própria nem conversão do mouse.
- Até três leituras visíveis na página principal. Os outros números vão para a dica do mouse ou para a página de detalhes.
- Óculos: uma linha sem Shift.
- Modelo: caixas de 0 a 16 em cada eixo, peças de 0,5 ou mais, atlas 64 × 64, sem faces coplanares.
- Pixel art com alfa 0 ou 255. Nada copiado de outros mods.
- Textos em `pt_br.json` e `en_us.json`.
- Não reutilizar o estilo dos mockups recusados (o estilo "máquina em corte é a tela").
- Commits locais só na branch do piloto. Push, PR e merge dependem de pedido do usuário.

## Review Focus

1. Escala de GUI grande ou janela pequena: o painel e as abas continuam inteiros e clicáveis (Tarefa 4).
2. Shift + clique com a página de portas ou detalhes aberta: o item fica no inventário e não entra na máquina escondida (Tarefa 4).
3. Fornalha de um mundo antigo, no meio de uma fundição: abre com itens, progresso, temperatura e faces (Tarefa 4).
4. Texto longo em inglês ou português: não sai da caixa nem cobre um slot (Tarefa 5).
5. Cabo ou tubo ligado em qualquer uma das seis faces: encosta no modelo nas laterais, atrás e embaixo. Na frente e no topo, o vão não passa do atual (Tarefa 6).
6. Fundição contínua: a Fornalha oscila em volta de 180 °C e o estado do servidor alterna entre `PROCESSING` e `HEATING`. A tela e os óculos mostram um texto só enquanto `progress > 0` (Tarefas 5 e 7).

---

### Task 1: Ponto de partida e fotos de "antes"

Há 378 arquivos sem commit nesta pasta. `Stage` e `VisorScreen`, usados pelo piloto, ainda estão entre eles.

**Files:**
- Create: `tests/furnace-preview.init.gradle`
- Create: `tests/furnace-preview/br/com/quantumindustries/qa/FurnacePreview.java`

**Interfaces:**
- Produces: cenário `runClient` com `-PfurnaceDir=<pasta>`, `-PfurnaceLang=pt_br|en_us`, `-PfurnaceScale=<n>`, `-PfurnaceWidth`, `-PfurnaceHeight`. Grava `<pasta>/screenshots/<vista>.png` e `<pasta>/capture-complete.txt`.

- [ ] **Step 1: Pedir autorização e salvar o trabalho pendente**

Mostrar ao usuário `git status --short` resumido por pasta. Com o sim, criar um commit do trabalho atual em `feat/terminal-quantico-ae2` e depois a branch `visual/fornalha-piloto` a partir dele. Sem o sim, parar aqui.

- [ ] **Step 2: Rodar a base**

Run: `python -m unittest discover -s tests -p "test_*.py"`
Expected: `OK`, com 110 testes ou mais.

- [ ] **Step 3: Escrever o cenário de captura**

Seguir a estrutura de `tests/workshop-preview.init.gradle` e `WorkshopPreview.java`: mundo plano descartável, câmera que espera o servidor e um quadro do cliente. Vistas, nesta ordem:

| Vista | Cena |
| --- | --- |
| `front`, `right`, `back`, `left` | Fornalha apagada, uma por orientação |
| `lit` | Fundindo ferro bruto, com bobina de cobre |
| `family` | Prensa, Fornalha e Fundidora lado a lado, a 6 blocos |
| `cables` | Cabo de cobre em cada uma das seis faces |
| `item` | Inventário criativo com o ícone |
| `idle`, `no_energy`, `heating`, `processing`, `output_full` | Tela aberta pelo uso normal do bloco, em cada `OperatingState` |
| `ports`, `details` | Página de conexões e a de informações |
| `goggles`, `goggles_shift` | Óculos com e sem Shift, durante a fundição |

Em cada estado, conferir `menu.operatingState()` antes da foto e lançar `AssertionError` se for outro.

- [ ] **Step 4: Capturar o "antes"**

Run: `./gradlew --no-configuration-cache -I tests/furnace-preview.init.gradle -PfurnaceDir=build/furnace-antes runClient`
Expected: `BUILD SUCCESSFUL`, 17 imagens em `build/furnace-antes/screenshots`. Abrir as imagens e confirmar que mostram a máquina certa.

- [ ] **Step 5: Commit**

```bash
git add tests/furnace-preview tests/furnace-preview.init.gradle
git commit -m "test: captura a Fornalha Elétrica em todos os estados"
```

### Task 2: Rodada de estilos e aprovação

**Files:**
- Create: `design/concept-art/telas/estilo-a.png` a `estilo-d.png`
- Create: `design/concept-art/electric_furnace.png`
- Create: `docs/superpowers/specs/2026-12-25-fornalha-piloto-medidas.md`

**Interfaces:**
- Produces: imagem de tela aprovada, imagem de bloco aprovada e a folha de medidas com os nomes de `Layout` (Tarefa 4).

- [ ] **Step 1: Gerar quatro telas da mesma Fornalha**

No AI Studio, pelo Chrome do usuário, em uma conversa nova. Mesma cena (fundindo ferro, 180 °C, 45%, 8 FE/t), mesmos slots, só o estilo muda:

| Estilo | Ideia |
| --- | --- |
| A. Placa vanilla | Painel claro do Minecraft com slots grandes, seta de progresso e uma barra de energia. Quase nenhum texto. |
| B. Ficha de oficina | Papel e desenho técnico, com carimbo de estado e anotações curtas. |
| C. Instrumento | Placa escura lisa com um único mostrador grande e três slots. |
| D. Compacta flutuante | Sem moldura grande: três slots, um anel de progresso e o inventário, com o mundo visível em volta. |

Anexar `build/furnace-antes/screenshots/processing.png` como exemplo do que evitar. Repetir em cada prompt: até três leituras, área de 320 × 240, texto só em português, sem máquina em corte ocupando a tela.

- [ ] **Step 2: Mostrar as quatro lado a lado e esperar a escolha**

Perguntar o que agrada e o que incomoda. Se nenhuma servir, usar a resposta para uma nova rodada de quatro. Registrar o motivo da recusa na memória do projeto. Não seguir sem um sim explícito.

- [ ] **Step 3: Gerar o bloco**

Usar o prompt B4 de `design/concept-prompts/nanobanana-prompts.md` com três exigências a mais: silhueta diferente de um cubo, ventoinha visível sob a grade do topo e área central das laterais, da traseira e da base fechada para receber cabos. Mostrar `family.png` junto da arte e esperar o sim.

- [ ] **Step 4: Testar o estilo em outras duas máquinas**

Gerar a tela aprovada para a Prensa Eletromecânica e para a Caldeira a Vapor. O objetivo é descobrir agora se o estilo serve para processo e para fluido. Mostrar ao usuário e ajustar antes de seguir.

- [ ] **Step 5: Escrever a folha de medidas**

Converter a tela aprovada em uma tabela `nome | x | y | largura | altura`, com todos os nomes de `Layout` da Tarefa 4, e uma lista das cores usadas em hexadecimal. As medidas respeitam 320 × 240. Mostrar a folha desenhada sobre o mockup.

- [ ] **Step 6: Commit**

```bash
git add design/concept-art docs/superpowers/specs/2026-12-25-fornalha-piloto-medidas.md
git commit -m "docs: registra o estilo aprovado e as medidas da Fornalha"
```

### Task 3: Alternância de faces compartilhada

A tela nova precisa da mesma regra de faces que hoje fica privada em `QuiMachineScreen.changeFace`.

**Files:**
- Modify: `src/main/java/br/com/quantumindustries/logistics/MachineFaces.java`
- Modify: `src/client/java/br/com/quantumindustries/client/gui/QuiMachineScreen.java` (`changeFace`)
- Test: `tests/cable-runtime/br/com/quantumindustries/energy/CableRuntimeVerification.java`

**Interfaces:**
- Produces: `public static ConnectionMode next(BlockEntity machine, Medium medium, Direction face)` em `MachineFaces`.

- [ ] **Step 1: Escrever a verificação que falha**

Em `CableRuntimeVerification`, com a Fornalha já usada no teste e as faces no padrão:

```java
check(MachineFaces.next(furnace, Medium.ENERGY, Direction.NORTH) == ConnectionMode.NONE, "energy input switches off");
furnace.faces().modes(Medium.ENERGY).set(Direction.NORTH, ConnectionMode.NONE);
check(MachineFaces.next(furnace, Medium.ENERGY, Direction.NORTH) == ConnectionMode.PULL, "energy input switches back on");
furnace.faces().modes(Medium.ENERGY).set(Direction.NORTH, ConnectionMode.AUTO);
check(MachineFaces.next(furnace, Medium.ITEMS, Direction.NORTH) == ConnectionMode.AUTO.next(), "item face follows the full cycle");
```

- [ ] **Step 2: Rodar e ver falhar**

Run: `bash tools/verify-cables.sh`
Expected: erro de compilação, método `next` inexistente.

- [ ] **Step 3: Mover a regra**

`next` devolve `ConnectionMode.NONE` se a face física for `NONE`. Nos outros casos, repete a regra atual de `changeFace`, que passa a chamá-lo e continua sem enviar pacote quando a face física é `NONE`.

- [ ] **Step 4: Rodar de novo**

Run: `bash tools/verify-cables.sh`
Expected: `PASS:` no fim.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/br/com/quantumindustries/logistics/MachineFaces.java src/client/java/br/com/quantumindustries/client/gui/QuiMachineScreen.java tests/cable-runtime
git commit -m "refactor: compartilha a alternância de modo das faces"
```

### Task 4: Menu com posições novas

**Files:**
- Modify: `src/main/java/br/com/quantumindustries/menu/ElectricFurnaceMenu.java`
- Create: `tests/test_panel_layout.py`
- Test: `tests/cable-runtime/br/com/quantumindustries/energy/CableRuntimeVerification.java`

**Interfaces:**
- Consumes: folha de medidas da Tarefa 2.
- Produces: `ElectricFurnaceMenu.Layout`, classe `public static final` só com constantes `public static final int`:
  - `WIDTH`, `HEIGHT`, `TAB_WIDTH`
  - `INPUT_X`, `INPUT_Y`, `OUTPUT_X`, `OUTPUT_Y`, `HEATER_X`, `HEATER_Y`
  - `INVENTORY_X`, `INVENTORY_Y`, `HOTBAR_Y`
  - `TITLE_X`, `TITLE_Y`, `TITLE_W`
  - `STATUS_X`, `STATUS_Y`, `STATUS_W`
  - `PROGRESS_X`, `PROGRESS_Y`, `PROGRESS_W`, `PROGRESS_H`
  - `TEMPERATURE_X`, `TEMPERATURE_Y`, `TEMPERATURE_W`
  - `ENERGY_X`, `ENERGY_Y`, `ENERGY_W`, `ENERGY_H`

- [ ] **Step 1: Escrever o teste de medidas**

`tests/test_panel_layout.py` lê as constantes de `Layout` por expressão regular. Assim, as próximas máquinas entram só com o nome do menu em `PANELS = ("ElectricFurnaceMenu",)`.

```python
def test_panel_fits_the_smallest_screen(self):
    self.assertLessEqual(c["WIDTH"] + c["TAB_WIDTH"], 320)
    self.assertLessEqual(c["HEIGHT"], 240)

def test_slots_stay_inside_and_apart(self):
    for (ax, ay), (bx, by) in itertools.combinations(slots, 2):
        self.assertTrue(abs(ax - bx) >= 18 or abs(ay - by) >= 18)
    for x, y in slots:
        self.assertTrue(1 <= x <= c["WIDTH"] - 17 and 1 <= y <= c["HEIGHT"] - 17)

def test_readings_do_not_cover_slots(self):
    for name in ("TITLE", "STATUS", "TEMPERATURE", "PROGRESS", "ENERGY"):
        for slot in slots:
            self.assertFalse(overlaps(area(name), slot_area(slot)), (name, slot))
```

`slots` reúne os três da máquina, os 27 da mochila e os 9 da barra, com passo 18. Áreas sem `_H` têm 9 de altura.

- [ ] **Step 2: Rodar e ver falhar**

Run: `python -m unittest tests.test_panel_layout -v`
Expected: FAIL, `Layout` não encontrado.

- [ ] **Step 3: Criar `Layout` e usá-lo nos `addSlot`**

Copiar os números da folha de medidas. O slot da bobina também passa a usar `isActive() { return !showingFaces; }`, porque agora ele some com as páginas internas.

- [ ] **Step 4: Cobrir a página escondida e o mundo antigo**

Em `CableRuntimeVerification`, com um jogador e a Fornalha vazia:

```java
menu.showingFaces = true;
player.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 4));
menu.quickMoveStack(player, ElectricFurnaceBlockEntity.SLOT_COUNT + 27);
check(menu.getSlot(ElectricFurnaceBlockEntity.INPUT_SLOT).getItem().isEmpty(), "hidden input receives nothing");
menu.showingFaces = false;
```

Para o mundo antigo, gravar com o código do commit da Tarefa 1 o NBT de uma Fornalha com 3 ferros brutos, bobina de cobre, progresso 40, temperatura acima de 200 °C e a face norte de energia em `NONE`. Salvar em `tests/cable-runtime/furnace-2026-12-25.snbt`. O teste carrega o arquivo e confere os cinco valores com `check`.

- [ ] **Step 5: Rodar os dois testes**

Run: `python -m unittest tests.test_panel_layout -v` e `bash tools/verify-cables.sh`
Expected: `OK` e `PASS:`.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/br/com/quantumindustries/menu/ElectricFurnaceMenu.java tests/test_panel_layout.py tests/cable-runtime
git commit -m "feat: aplica as medidas aprovadas ao menu da Fornalha"
```

### Task 5: Tela nova

**Files:**
- Create: `src/client/java/br/com/quantumindustries/client/gui/PanelScreen.java`
- Rewrite: `src/client/java/br/com/quantumindustries/client/gui/ElectricFurnaceScreen.java`
- Create: `src/main/resources/assets/quantumindustries/textures/gui/panel/electric_furnace.png`
- Modify: `src/client/java/br/com/quantumindustries/client/jei/QuantumJeiPlugin.java`
- Modify: `src/main/resources/assets/quantumindustries/lang/pt_br.json`, `en_us.json`
- Test: `tests/test_panel_layout.py`, `tests/furnace-preview`

**Interfaces:**
- Consumes: `ElectricFurnaceMenu.Layout` e `MachineFaces.next`.
- Produces, para as próximas máquinas:

```java
abstract class PanelScreen<M extends PortConfigurationMenu> extends AbstractContainerScreen<M> {
    enum Page { MAIN, PORTS, DETAILS }
    PanelScreen(M menu, Inventory inventory, Component title, Identifier sheet, int width, int height);
    protected final Page page();
    protected abstract void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial);
    protected abstract void drawDetails(GuiGraphicsExtractor g, int mx, int my);
    protected final void label(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color);
    public final List<Rect2i> tabArea();
}
```

- [ ] **Step 1: Testar a folha**

Em `tests/test_panel_layout.py`:

```python
def test_sheet_is_pixel_art(self):
    image = Image.open(SHEETS / "electric_furnace.png").convert("RGBA")
    self.assertEqual(image.size, (256, 256))
    self.assertEqual({a for *_, a in image.getdata()} - {0, 255}, set())
    self.assertLessEqual(len(image.getcolors(65536)), 48)
```

Run: `python -m unittest tests.test_panel_layout -v`
Expected: FAIL, arquivo inexistente.

- [ ] **Step 2: Desenhar a folha**

Redesenhar o mockup aprovado na grade real, com as cores da folha de medidas. O painel vazio começa em (0, 0). Abaixo dele ficam os preenchimentos de progresso e de energia e os ícones das abas. Se o painel não deixar espaço, a folha passa a 512 × 512 e o teste acompanha. Reduzir a imagem do AI Studio diretamente não serve, porque gera borrão.

- [ ] **Step 3: Implementar `PanelScreen`**

Abas: principal, portas, detalhes, receitas (só com JEI) e Códice. Contratos:
- Sair de `MAIN` envia `HIDE_MACHINE_SLOTS`, voltar envia `SHOW_MACHINE_SLOTS`.
- A página de portas alterna energia e itens, mostra as seis faces e o vizinho e envia `MachineFaces.button(medium, face, next, sync)`. Os rótulos atuais são mantidos.
- `label` reduz o texto até 70% para caber. Se ainda sobrar, corta com `…` e mostra o texto inteiro na dica.
- Clique em uma aba não derruba o item do cursor. Usar a solução de `VisorScreen.hasClickedOutside`.

- [ ] **Step 4: Implementar a Fornalha**

`drawMain` mostra o estado, a temperatura e o progresso. A energia aparece só como barra. Dicas do mouse:
- progresso: porcentagem e segundos restantes;
- energia: `energy() / 1600 FE` e o consumo `debitedFe()` em FE/t;
- estado bloqueado: o que falta, em uma frase por estado de `NO_ENERGY`, `OUTPUT_FULL` e `LOCKED`.

`drawDetails` reúne todos os números que hoje ficam em Melhorias e Informações: resistência, tensão, corrente, potência, temperatura exigida, energia térmica e fluxo térmico.

- [ ] **Step 5: Registrar no JEI**

Registrar `PanelScreen.class` com `addGenericGuiContainerHandler`, devolvendo `tabArea()`, como já é feito com `VisorScreen`.

- [ ] **Step 6: Capturar em quatro combinações**

Run, trocando pasta, idioma, escala e tamanho:

```bash
./gradlew --no-configuration-cache -I tests/furnace-preview.init.gradle -PfurnaceDir=build/furnace-pt -PfurnaceLang=pt_br -PfurnaceScale=2 runClient
./gradlew --no-configuration-cache -I tests/furnace-preview.init.gradle -PfurnaceDir=build/furnace-en -PfurnaceLang=en_us -PfurnaceScale=3 runClient
./gradlew --no-configuration-cache -I tests/furnace-preview.init.gradle -PfurnaceDir=build/furnace-min -PfurnaceScale=2 -PfurnaceWidth=640 -PfurnaceHeight=480 runClient
./gradlew --no-configuration-cache -I tests/furnace-preview.init.gradle -PfurnaceDir=build/furnace-max -PfurnaceScale=4 -PfurnaceWidth=1920 -PfurnaceHeight=1080 runClient
```

Expected: `BUILD SUCCESSFUL` nas quatro. Abrir as imagens e confirmar que nenhum texto sai da caixa e que o JEI não cobre as abas. Uma por vez, pois cada execução abre um cliente.

- [ ] **Step 7: Mostrar mockup e jogo lado a lado e esperar o sim**

- [ ] **Step 8: Commit**

```bash
git add src/client src/main/resources tests/test_panel_layout.py
git commit -m "feat: refaz a tela da Fornalha Elétrica no estilo aprovado"
```

### Task 6: Bloco novo

**Files:**
- Modify: `design/mechanical/electric_furnace.bbmodel`
- Generated: `models/block/electric_furnace.json`, `models/item/electric_furnace.json`, `geckolib/models/block/electric_furnace.geo.json`, `textures/block/electric_furnace.png`
- Modify: `textures/block/electric_furnace_running.png`
- Test: `tests/test_drawbench_visuals.py` (`FurnaceVisuals`)

**Interfaces:**
- Consumes: arte aprovada na Tarefa 2.
- Produces: o mesmo grupo móvel `fan`, girando no eixo Y. Por isso o renderer e a lista `PROJECTS` não mudam.

- [ ] **Step 1: Escrever os testes da silhueta e das faces**

Em `FurnaceVisuals`:

```python
def test_silhouette_is_not_a_cube(self):
    filled = sum(any(all(b["from"][i] <= p[i] < b["to"][i] for i in range(3)) for b in self.model["elements"])
                 for p in itertools.product([n + .5 for n in range(16)], repeat=3) if 0 in map(int, p) or 15 in map(int, p))
    self.assertLess(filled / 1352, .55)

def test_cable_touches_the_closed_sides(self):
    for axis, end in ((0, 0), (0, 16), (1, 0), (2, 16)):
        others = [i for i in range(3) if i != axis]
        self.assertTrue(any((b["from"][axis] == 0 if end == 0 else b["to"][axis] == 16)
                            and all(b["from"][i] <= 5.25 and b["to"][i] >= 10.75 for i in others)
                            for b in self.model["elements"]), (axis, end))
```

1352 é o número de células da casca de um cubo 16³. O modelo atual preenche 70% delas. A Prensa preenche 72% e a Fundidora, 64%. Laterais, base e traseira já encostam nos cabos hoje; a frente e o topo ficam recuados.

- [ ] **Step 2: Rodar no modelo atual**

Run: `python -m unittest tests.test_drawbench_visuals.FurnaceVisuals -v`
Expected: `test_silhouette_is_not_a_cube` falha com cerca de 0,70. O teste dos cabos passa e protege o encaixe atual.

- [ ] **Step 3: Volumes primeiro**

No Blockbench, só caixas lisas: carcaça, porta frontal com visor, terminal traseiro, grade do topo e `fan`. Exportar com `python tools/export-workshop.py` e tirar as fotos `front`, `lit` e `family`. Mostrar ao usuário antes de texturizar.

- [ ] **Step 4: Textura e estado aceso**

Atlas 64 × 64 com as rampas de `docs/ERA2_VISUAL_STYLE_GUIDE.md`. `electric_furnace_running.png` tem 64 × 512, oito quadros, e só a resistência, o visor e o reflexo mudam entre eles.

- [ ] **Step 5: Rodar as verificações**

Run: `python tools/export-workshop.py --check` e `python -m unittest discover -s tests -p "test_*.py"`
Expected: sem diferenças e `OK`.

- [ ] **Step 6: Capturar e conferir**

Run: `./gradlew --no-configuration-cache -I tests/furnace-preview.init.gradle -PfurnaceDir=build/furnace-bloco runClient`
Conferir as quatro orientações, o ícone, os cabos nas seis faces e a ventoinha girando só com a máquina acesa. Comparar `family.png` com a versão de "antes".

- [ ] **Step 7: Commit**

```bash
git add design/mechanical/electric_furnace.bbmodel src/main/resources tests/test_drawbench_visuals.py
git commit -m "feat: dá silhueta própria à Fornalha Elétrica"
```

### Task 7: Óculos

**Files:**
- Modify: `src/client/java/br/com/quantumindustries/client/render/GogglesReadings.java` (`machine`)
- Test: `tests/furnace-preview`

**Interfaces:**
- Produces: ramo `case ElectricFurnaceBlockEntity furnace` em `machine`.

- [ ] **Step 1: Escrever a verificação**

No cenário de captura, chamar `GogglesReadings.read` por reflexão nas vistas `goggles` e `goggles_shift`. Exigir 1 linha sem Shift e de 3 a 5 com Shift. Rodar e ver falhar, pois hoje aparecem 2 linhas sem Shift.

- [ ] **Step 2: Implementar**

Sem Shift: o texto de `statusDetail()` com a cor do estado e a barra de progresso quando estiver fundindo. Com Shift: a mesma linha, mais temperatura, energia, fluxo térmico e limite de entrada. As outras máquinas continuam como estão.

- [ ] **Step 3: Rodar e conferir**

Run: o comando da Tarefa 6, com `-PfurnaceDir=build/furnace-oculos`
Expected: `BUILD SUCCESSFUL` e o cartão com uma linha em `goggles.png`.

- [ ] **Step 4: Commit**

```bash
git add src/client/java/br/com/quantumindustries/client/render/GogglesReadings.java tests/furnace-preview
git commit -m "feat: reduz a leitura da Fornalha nos óculos a uma linha"
```

### Task 8: Aprovação final e guia para as próximas

**Files:**
- Modify: `docs/QUANTUM_UI_DESIGN_SYSTEM.md`, `docs/ART_DIRECTION.md`, `docs/QUANTUM_UI_AUDIT.md`, `AGENTS.md`
- Modify: `README.md` (imagem da Fornalha), `docs/images/blocks/electric_furnace.png`

- [ ] **Step 1: Verificação completa**

Run: `python -m unittest discover -s tests -p "test_*.py"`, `bash tools/verify-cables.sh`, `bash tools/verify-qks.sh`, `./gradlew --no-daemon build`
Expected: `OK`, `PASS:`, `PASS:` e `BUILD SUCCESSFUL`.

- [ ] **Step 2: Mostrar o antes e depois ao usuário**

Montar uma imagem com `front`, `family`, `processing` e `goggles` das pastas `build/furnace-antes` e `build/furnace-oculos`. Pedir a aprovação do conjunto, usando os quatro itens de aceite da especificação.

- [ ] **Step 3: Registrar o padrão aprovado**

Em `QUANTUM_UI_DESIGN_SYSTEM.md`: `PanelScreen` como base das telas novas, o limite de 320 × 240, as três leituras e como criar `Layout` e a folha. Em `ART_DIRECTION.md`: os testes de silhueta e de contato. Em `AGENTS.md`: uma linha com o link e o cenário `furnace-preview`.

- [ ] **Step 4: Commit e próximo plano**

```bash
git add docs AGENTS.md README.md
git commit -m "docs: registra o padrão visual aprovado na Fornalha"
```

Escrever o plano do conjunto 2 da especificação (Processo elétrico) com as medidas reais deste piloto.
