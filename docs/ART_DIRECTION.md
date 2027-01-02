# Quantum Industries — Direção artística geral

A direção artística geral define a identidade do mod. Os guias específicos de [oficina artesanal e mecânica](ERA1_VISUAL_STYLE_GUIDE.md) e de [máquinas industriais e eletromecânicas](ERA2_VISUAL_STYLE_GUIDE.md) detalham materiais, paletas, proporções e contratos dos assets.

## 1. Visão: Minecraft industrial detalhado

O Quantum Industries deve parecer um mod **nativo do universo Minecraft**, mas com acabamento e sofisticação comparáveis aos bons mods tecnológicos. **Não** confundir coerência com o Minecraft com simplificação obrigatória: uma máquina pode ter múltiplas peças, profundidade, animação e detalhes mecânicos, desde que sua leitura continue clara.

Princípios:
- **Silhueta primeiro:** a função e o tipo de máquina devem ser reconhecíveis à distância de jogo, antes dos microdetalhes.
- **Detalhe com propósito:** roletes, eixos, mancais, correias, engrenagens, válvulas e suportes devem explicar o funcionamento; evitar ornamentos sem função aparente.
- **Materiais reconhecíveis:** madeira, ferro, bronze, cobre, vidro, cerâmica etc. precisam manter contraste e identidade próprios.
- **Pixel art deliberada:** bordas nítidas, blocos de cor controlados e sombras em degraus; evitar gradientes pintados, borrões, ruído uniforme e suavização que faça o asset parecer de outro jogo.
- **Geometria voxel:** respeitar proporções, interfaces e escala do Minecraft; complexidade útil é bem-vinda, superfícies orgânicas excessivamente arredondadas ou detalhes ilegíveis não.
- **Consistência de família:** máquinas da mesma família visual compartilham materiais, tipos de encaixe, densidade de detalhe e acabamento, sem precisar ser idênticas.

**Referências externas não são especificações de implementação.** Veja [MOD_REFERENCES.md](MOD_REFERENCES.md) para fontes e lições. Não copiar assets de terceiros.

## 2. Famílias visuais

Classifique cada asset pela função, pela construção e pelas referências de máquinas relacionadas. Confirme os encaixes e materiais na implementação e na documentação existente. A fonte de energia é uma das características da máquina. As famílias abaixo orientam a aparência, e a progressão industrial segue os recursos, processos e infraestrutura.

| Família | Direção visual | Referência |
|---|---|---|
| Oficina artesanal e mecânica | Madeira escura envelhecida, ferro forjado, bronze e cobre. Mecanismos legíveis, montagem manual e acabamento artesanal. | [Guia visual da oficina](ERA1_VISUAL_STYLE_GUIDE.md) |
| Industrial e eletromecânica | Ferro fundido, aço rebitado, cobre industrial, latão, porcelana, isolantes e materiais térmicos e químicos. | [Guia visual industrial](ERA2_VISUAL_STYLE_GUIDE.md) |

O **Dínamo Manual** permanece na família da oficina. A **Trefiladora** (`wire_drawing_bench`) segue o guia industrial e eletromecânico e oferece acionamento manual ou por FE.

A direção de instrumentação, eletrônica, controle e tecnologias avançadas ainda será detalhada. Use referências visuais já aprovadas e mantenha a leitura dos mecanismos e interfaces. Aguarde um guia aprovado para adotar uma nova paleta de família.

## 3. Texturas e materiais

1. Reutilizar, quando compatível, as paletas, rampas de cinco valores e atlas já definidos nos guias das duas famílias visuais.
2. Manter **pixels nítidos** e densidade de texel coerente entre faces e peças que ficam lado a lado. Evitar antialiasing ou escalonamento suave em pixel art.
3. **Não impor 16×16 a todas as texturas.** Há sprites de 16×16 e 32×32 e atlas de 128×128 documentados no projeto. A grade geométrica de 16 unidades por bloco **não** é a resolução obrigatória da textura.
4. Aumento de resolução só se justifica quando melhora leitura, UV ou acabamento; não usar mais pixels para introduzir ruído.
5. Fazer o material ser reconhecível sem depender de brilho emissivo. Reservar efeitos luminosos para tecnologias e funções que realmente os exijam.
6. Quando um atlas é compartilhado, auditar **todos os consumidores e UVs**, inclusive arquivos `.bbmodel`, modelos JSON e `.geo.json`, antes de alterar a imagem.
7. Minérios usam a cor do mineral. Cada metal refinado tem um tom próprio no lingote, na pepita e no pó, e só a prata é branca. Lingotes aquecidos mostram a cor do metal nas pontas. Esses sprites saem de `python tools/refine-sprites.py`. Os ícones do traje saem de `java tools/NanoWeave.java`.

## 4. Geometria, animação e renderização

**Conexões e máquinas funcionais:** para cabos, tubos, fluidos, pacotes pneumáticos, redes de eixos, portas de máquinas e estados de funcionamento, consultar também o **[Atlas de Engenharia](ENGINEERING_REFERENCE_ATLAS.md)**. A aparência deve concordar com a topologia e as permissões reais, não apenas com uma imagem de referência.

Para qualquer modelo com transmissão mecânica, aplicar também o **[Padrão de Conexão Mecânica](MECHANICAL_CONNECTION_STANDARD.md)**, em todas as famílias de máquinas. A orientação e a altura do conector externo são contratos do modelo; adapte o mecanismo internamente.



- Inspecionar o caminho de renderização real antes de escolher ferramenta: **modelo JSON vanilla** quando basta geometria estática; **GeckoLib** quando a implementação necessita de bones/animação. Não converter indiscriminadamente.
- Separar peças móveis por função (rotor, manivela, carro, engrenagem) e preservar nomes de bones, pivôs, eixos de rotação, orientação, visibilidade condicional e animações existentes.
- Conferir conexões modulares, alturas de eixo, portas de entrada/saída, orientação de bloco e limites de colisão/seleção. Respeitar contratos específicos dos guias e testes automatizados.
- Evitar peças flutuantes, faces coplanares com *z-fighting*, UVs fora do atlas e microgeometria ilegível.
- Não copiar proporções de uma imagem conceitual cegamente: a imagem pode conter perspectiva impossível, ligações desconexas ou peças que não cabem na grade do Minecraft.

### Identidade de chassi (casings do mod)

A identidade visual do Quantum Industries vem de um **esqueleto de chassi compartilhado** (pilares de canto, vigas horizontais, rebites e painéis recuados) organizado por **função e material** — não por era. Assim, qualquer jogador reconhece na hora que os blocos são do mesmo mod, mesmo quando uma máquina térmica ou de fluido aparece em fases diferentes.

| Preset (`pecas.casing`) | Materiais no `mk.py` | Onde usar |
|---|---|---|
| `steel` *(padrão QI)* | `steel` + `iron` | Cara principal do mod (elétricas, processamento, gás/pressão, uso geral). |
| `wood` | `oak` + `iron` | Máquinas manuais e mecânicas artesanais. |
| `aluminum` | `zinc` + `steel` | Máquinas leves ou de alta precisão. |
| `invar` | `iron` + `dark` | Estruturas de alta carga ou grande porte. |

- **Acento pela função (sem trocar a base):** use `copper` para calor/energia, `brass` para gás/pressão/fluidos e ciano/roxo apenas em eletrônicos e quânticos.
- **Blocos já prontos:** ajuste somente a paleta quando destoar; não redesenhe modelos aprovados sem necessidade.
- **Crafting:** fora do escopo visual atual — as receitas serão reorganizadas depois em torno dessas casings.
- **Auxiliar de código:** `pecas.casing(m, preset="steel", open_sides=...)` em `scripts/pecas.py` monta o esqueleto sem faces sobrepostas.

### Padrão das máquinas elétricas

A [Fornalha Elétrica](../design/concept-art/electric_furnace_steel.png) é a referência aprovada para refazer os blocos elétricos. Cada máquina recebe um modelo próprio.

- **Material com sentido:** o exterior segue a máquina real. A fornalha tem caixa de aço e tijolo refratário só na câmara.
- **Cobre só no lado aberto:** a máquina é colocada fechada. O lado que o jogador abre mostra um contato de cobre na área de 5,25 a 10,75 que o cabo cobre. No `.bbmodel`, cada contato fica em um grupo `port_<lado>`, e `lid_<lado>` ocupa o lugar enquanto o lado está fechado. O bloco implementa `PortedMachine`, e o nome entra em `PORTED` no `tools/export-workshop.py`, que gera o blockstate. A frente mostra o trabalho e nunca abre, regra que `PortedMachine.sealed` aplica a itens e energia. Desenhe os outros cinco contatos. Portas de posição fixa continuam sempre visíveis. Quando a boca mostra algo aceso, inclua a máquina em `GLOWING_PORTS` para gerar também a versão ligada.
- **Cor quente longe da fria no atlas:** separe por 1 pixel as áreas que acendem das áreas de aço. Sem essa folga, as quinas mostram pontos laranja.
- **Silhueta própria:** pés, vãos e partes recuadas afastam a máquina do cubo. A função precisa ser reconhecida ao lado das vizinhas.
- **Aço claro com cantos escuros:** use tons entre `#6C7780` e `#C3CCD2` nas chapas e entre `#31373F` e `#7D8790` nas colunas e molduras.
- **Atividade visível:** a luz fica na peça que trabalha. O restante mantém a cor.

`FurnaceVisuals`, em `tests/test_drawbench_visuals.py`, confere a silhueta, o contato de cada lado aberto, a máquina fechada sem cobre e o tijolo dentro da câmara. Peças não se atravessam, e o atlas continua em 64 × 64 com dois pixels por unidade.

## 5. Pipeline obrigatório para um asset

1. **Identificar:** localizar registro, função, família visual, modelos, texturas, atlas, renderizador, animações e arquivos de origem. Verificar se há mudanças paralelas no mesmo asset.
2. **Diagnosticar:** capturar ou examinar estado atual; separar defeitos de geometria, textura, UV, renderização, iluminação e escala. Não refazer o que já está bom.
3. **Projetar:** descrever silhueta, materiais, mecanismo, peças móveis, vistas frontal/lateral/superior e critérios de aceite. Conceitos gerados por imagem são **referências**, não instruções literais de cubos.
4. **Prototipar:** usar Blockbench/MCP quando disponível, preservar arquivos-fonte e contratos de exportação; modificar **um asset piloto** antes de qualquer padronização em lote.
5. **Integrar:** validar IDs, blockstates, modelos de item, traduções, recipes, recursos, bones, UVs e funcionamento relevante.
6. **Testar:** usar verificações proporcionais ao risco e o QA in-game descrito em [AGENTS.md](../AGENTS.md); comparar a máquina com blocos vanilla e com máquinas da mesma família visual, preferencialmente com imagens antes/depois.
7. **Aprovar:** só expandir o padrão após revisão visual. Não afirmar que houve teste in-game se apenas o Blockbench foi aberto.

## 6. Checklist de aprovação

- [ ] A máquina é reconhecível em escala normal de jogo, sem depender de close-up?
- [ ] O acabamento é elaborado quando necessário, mas as peças têm propósito visual ou mecânico?
- [ ] Madeira, metal, vidro e outros materiais são distinguíveis por textura, valor e geometria?
- [ ] O asset combina com Minecraft e com sua **família visual** no Quantum Industries?
- [ ] A densidade de pixels e as UVs são coerentes com assets vizinhos?
- [ ] Conexões, pivôs, bones, animações e orientação funcionam sem peças flutuantes ou *z-fighting*?
- [ ] Modelo no mundo, inventário/GUI e iluminação foram avaliados quando aplicável?
- [ ] Os testes realmente executados e suas limitações foram registrados?

## 7. Estratégia de adoção

Começar por **um protótipo representativo**. Para a oficina artesanal e mecânica, `mechanical_shaft_block` e sua conexão com roda-d'água/serraria são referências já documentadas; avaliar a qualidade atual antes de remodelar. Para a família industrial e eletromecânica, `wire_drawing_bench` é um candidato a piloto de acabamento industrial. Não promover alterações em lote sem aprovação e não substituir guias existentes por preferências de um único conceito visual.
