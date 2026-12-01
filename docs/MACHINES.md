# Máquinas e sistemas — Eras I e II

Inventário técnico extraído do README em 8b9eccf. Os selos indicam estado conservador; consulte [VALIDATION.md](VALIDATION.md) para evidências. A Fase A tornou estudos, ensaios e relatórios opcionais para fabricação, operação e automação. Os identificadores de pesquisa permanecem como metadados científicos; os vínculos legados podem persistir nos saves, mas não devem ser exigidos para operar máquinas. Permanecem válidas as proteções normais do servidor. Valores são do mod, não unidades SI.

## Era I — Oficina mecânica

🧪 Serraria, rodas, eixos, volante: integrados; validação completa pendente.

- **Oficina mecânica:** Fabrique a Serraria Mecânica com os componentes
  indicados no livro de receitas. Uma tora
  rende seis tábuas da espécie correta em cinco segundos de movimento.
  Instale a manivela existente para começar sem eletricidade. A roda-d’água transmite movimento por eixos alinhados.
  A serraria compacta recebe toras pela frente e entrega tábuas pela traseira
  em uma linha de esteiras. A lâmina segue a rotação do QKS, e o avanço da
  madeira acompanha o progresso real do corte.
  Crafts e processos aparecem na mesma aba Receitas e Processos.
  [Montagem, controles, limite de carga e testes](ERA1_MECHANICAL.md).

Coloque o volante de inércia da Era I na segunda camada, com um bloco livre
abaixo para o suporte alcançar o piso. O eixo fica na mesma camada do volante
e sua ponta de 4×4 entra no rebaixo do cubo.

### Caixa de Transmissão Compacta (Era I)

🧪 Integrada, validação completa pendente.

`compact_gearbox` conecta dois eixos perpendiculares (quatro faces) em relação de módulo 1:1. O eixo indicado na colocação/chave é o eixo excluído; os outros dois são ligados por engrenagens cônicas internas. O QKS mantém um único rotor, com inversão de sinal entre eixos, inércia própria e eficiência de porta de 98% (aproximadamente 96% em uma passagem entre duas portas). Não fornece UM nem FE. Estudos relacionados: Transmissão Mecânica e Chapas Metálicas (opcionais). A carcaça aberta ocupa o bloco inteiro e deixa os dois conjuntos de bronze e aço visíveis, com encaixes embutidos nas faces. As engrenagens e eixos usam a fase sincronizada do QKS e os óculos mostram RPM por eixo e perda nominal.

### Esteira Mecânica (Era I)

🧪 Integrada, validação completa pendente.

`mechanical_conveyor` transporta uma unidade de item por segmento, movida pelo QKS. Ligue um eixo perpendicular à direção da esteira e alinhe segmentos horizontalmente; para vencer desnível de um bloco, clique com a **Chave de Configuração** na primeira esteira e depois na esteira adjacente superior/inferior para vinculá-las em rampa. A rotação define velocidade e sentido; uma saída obstruída retém a carga. Clique com o item para inserir e agache com a mão vazia para retirar. Baús, barris, funis e máquinas compatíveis podem servir de entrada/saída. A carga e sua posição são persistidas; o renderizador mostra o item em trânsito.

### Moagem manual e panificação (Era I)

🧪 Integrada, validação completa pendente.

A primeira cadeia de **Ciência Aplicada ao Cotidiano** é opcional: não constitui pré-requisito para a Era II nem altera a receita vanilla de pão.

- **Moedor Manual de Grãos**: estudo relacionado: `Observação dos Materiais`; receita disponível (usa madeira, pedra e ferro). Coloque trigo com clique direito; com a mão vazia clique para girar **quatro vezes** (intervalo mínimo de seis ticks). Segure a manivela do mod para girar da mesma forma; agache e clique sem item para retirar a farinha ou recuperar trigo ainda não moído. A máquina tem slots internos de entrada/saída persistentes e devolve os conteúdos ao ser quebrada.
- **Rendimento**: 1 trigo → 1 farinha; 2 farinhas + 1 balde de água → 1 massa (o balde deve retornar pelo comportamento vanilla de crafting); 1 massa assada na fornalha → 1 **Pão Rústico**.
- **Benefício**: 2 trigos por pão, em vez dos 3 da receita vanilla, mantendo **5 pontos de fome e saturação vanilla-equivalente**. O custo extra é a moagem, a água e o combustível do forno.
- **Sprites provisórios**: o moedor usa geometria voxel em madeira/pedra/ferro; os ícones de farinha, massa e pão referenciam texturas vanilla até os sprites finais em 32×32.
- **Validação a confirmar**: validação de compilação, interação no cliente, balde retornado pela receita, drops, saves e multiplayer. Fermento e pão de alta saturação serão uma próxima expansão.

Os tubos de vidro de fluidos e os tubos pneumáticos usam paredes translúcidas azuladas e conexões ocas de cobre. O tubo pneumático se distingue pelo reforço central e mantém a visualização dos itens em trânsito.

## Era I — Bancada de ensaios e beneficiamento

🧪 Bancadas científicas e de ensaio, integradas; validação completa pendente.

Com JEI instalado, os processos da serraria, britador, fornos de ligas, bancada de
conformação, prensa elétrica, trefiladora, braseiro, cuba de decantação e moedor
manual aparecem em categorias próprias, associadas às respectivas máquinas.
A consulta mostra insumos e produtos; operação e custos físicos são validados pelo servidor. Combustível, acionamento manual e energia continuam necessários
conforme as regras de cada equipamento.

A Mesa de Pesquisa Tier 1 e o estudo **Observação dos Materiais** introduzem a ciência opcional. O **Analisador de Materiais** reutiliza o bloco da Bancada de Ensaio Empírico.

O analisador permite investigar **treze materiais** (cobre, ferro, ouro, carvão,
diamante, quartzo, redstone, lápis-lazúli, esmeralda, ametista, **estanho, zinco
e chumbo**) e quatro métodos, totalizando **52 descobertas individuais**.
Inspeção usa a lupa, aquecimento usa o fole manual e carvão, reação usa o frasco
de ensaio e o método mecânico usa a prensa. Cada ensaio dura 10 segundos. O
equipamento continua trabalhando quando a interface é fechada. As ferramentas e
os resultados pertencem ao sistema persistente da bancada e do jogador.

Os quatro métodos empíricos (inspeção, aquecimento, reação e prensa mecânica)
fornecem evidências científicas diretas e alternativas (`AnyOf`) para destravar
os estudos científicos das Eras I e II, sem bloquear sua progressão industrial. Descobertas persistem no
perfil individual e são reutilizadas sem consumo, enquanto cada pesquisa exige
seus materiais e conhecimentos anteriores.

[Regras científicas e compatibilidade](SCIENTIFIC_RESEARCH.md).
[Materiais, métodos e instrumentos](design/bancada-de-ensaio/README.md).

### Visual da Mesa de Pesquisa Tier 1

🧪 Integrada, validação completa pendente.

A Mesa de Pesquisa Tier 1 tem tampo inclinado, gavetas decorativas e um
caderno aberto com diagramas de engrenagem e roda-d’água. A prateleira reúne
livros, uma esfera armilar de latão, uma vela decorativa e um vaso. O modelo
cabe em um bloco e acompanha a orientação da mesa no mundo e no inventário.

[Modelo editável no Blockbench](../design/research_table_drafting_desk.bbmodel).

### Beneficiamento Mineral 2× e Britador de Mandíbulas (`jaw_crusher`)

🧪 Integrada, validação completa pendente.

O britador usa o **A compacto (1×1×1)** em novas colocações. Posicione o hopper diretamente acima da cuba. A saída aceita extração pela frente da calha ou por um hopper abaixo dela. Clique com matéria prima para inserir e agache com a mão vazia para recolher. Britadores já instalados, incluindo o B de teste, mantêm a montagem e o inventário ao carregar o mundo.

- O **Britador de Mandíbulas** (estudo opcional **Beneficiamento e Cominuição Mineral**, `mineral_beneficiation` — Era I) processa cada receita com **três giros da manivela** ou com **torque do QKS**. No compacto A, ligue um eixo horizontal na face oposta ao volante. Quando há material e espaço na saída, o britador solicita **6 UM** e avança de acordo com o trabalho mecânico entregue.
- **Duplicação de Minérios (1 Bruto → 2 Pós):** tritura `raw_copper`, `raw_iron`, `raw_gold`, `raw_tin`, `raw_zinc`, `raw_lead`, `raw_nickel` e `raw_silver` em **2× Pós Purificados (`*_dust`)**. Cada pó pode ser fundido 1:1 em lingote na fornalha/alto-forno, usado diretamente nos fornos de liga ou analisado na Bancada de Ensaio Empírico.
- **Moagem Mecanizada, Polpa Celulósica e Carvão:** também mói **1 Trigo → 2 Farinhas** (dobrando o rendimento do Moedor Manual), processa toras/tábuas/bambu em **Polpa de Madeira (`wood_pulp`)** para fabricação industrial de **Papel** (na Bancada de Conformação ou Prensa Eletromecânica) e tritura **Carvão ou Carvão Vegetal → Pó de Grafite (`graphite_dust`)** (também suportado no Moedor Manual), permitindo produzir **Corante Preto** industrialmente além de Tijolos Refratários. Carne Podre também pode ser curtida em **Couro** (`leather_from_tanning`), e receitas fundamentais/custos de pesquisa aceitam qualquer variante via tags (`#minecraft:planks`, `#minecraft:logs`, `#minecraft:stone_crafting_materials`, `#minecraft:coals`).

## Eras I e II — Metalurgia e conformação

### Fundição de Ligas (Era I & Era II)

🧪 Integrada, validação completa pendente.

O Forno a Fole exibe os ingredientes no cadinho e a liga pronta no molde. O fole lateral acompanha os acionamentos aceitos pelo servidor, e as brasas acompanham o calor interno.

- **Forno de Ligas a Fole (`bellows_alloy_kiln` — Era I):** estudo relacionado: Metalurgia de Ligas; fabricado com fogueira vanilla, tijolos, terracota, chapa, pedra lisa e fornalha. Produz bronze (3 cobre + 1 estanho → 4), latão (3 cobre + 1 zinco → 4), invar (2 ferro + 1 níquel → 3), electrum (1 ouro + 1 prata → 2), constantan (1 cobre + 1 níquel → 2) e aço (1 ferro + 2 carvão ou grafite → 1). Usa carvão/carvão vegetal e Fole Manual. Ligas complexas exigem calor relativo 160 (aço 240), o dobro do tempo elétrico e maior consumo durante a fusão. O britador pode ser fabricado somente com componentes mecânicos e vanilla.
- **Fundidora de Ligas Elétrica (`electric_alloy_smelter` — Era II):** estudo relacionado: **Fundição Eletrotérmica de Ligas**. Opera com energia elétrica (capacidade de 600 FE, consumo de 4 FE/t) e funde tanto as ligas da Era I quanto ligas refratárias e de precisão da Era II: **Invar** (`2 Ferro + 1 Níquel → 3 Invar`), **Electrum** (`1 Ouro + 1 Prata → 2 Electrum`), **Constantan** (`1 Cobre + 1 Níquel → 2 Constantan`) e **Aço** (`1 Ferro + 1 Pó de Grafite → 1 Aço`).
- **Chapas de Novos Metais e Ligas:** Chumbo, Estanho, Zinco e todas as seis ligas podem ser prensados em chapas na Bancada de Conformação Manual ou na Prensa Eletromecânica, com suporte a Common Tags (`#c:ingots/*`, `#c:nuggets/*`, `#c:plates/*`). Tanto o Forno a Fole quanto a Fundidora Elétrica aceitam **Lingotes** ou **Pós Minerais Purificados (`*_dust`)**.

- Produza as chapas na Bancada de Conformação com o martelo. A estrutura e o Núcleo Mecânico Primitivo possuem modelos 3D e se relacionam ao estudo Estrutura Eletromecânica. Projeto do Dínamo e Indução Eletromagnética documentam a linha elétrica; Indução pertence à Era II.

## Era I — Armazenamento mecânico e geração

🧪 Integrada, validação completa pendente.

O **Guincho Gravitacional** (`gravity_winch`) da Era I armazena trabalho do QKS. O carretel vem vazio. Instale um laço do Minecraft com clique direito para abastecê-lo com até 32 blocos de corda. Clique com pedra, bloco de ferro, bloco de chumbo, chapa de chumbo ou pesos de latão para instalar o contrapeso. Com a mão vazia, clique para alternar entre enrolar, travar e liberar. Agache e clique para retirar o peso e depois a corda. O carretel esvazia à medida que o peso desce e volta a encher na subida. Deixe um poço livre (até 32 blocos) e acople um eixo horizontal em qualquer ponta. A trava desacopla a transmissão e mantém o peso suspenso. Um sinal de redstone pode liberar a carga. A descida retorna trabalho à rede até o limite armazenado. O gancho mostra o modelo do material pendurado, em escala para caber no poço. Nove lingotes de chumbo formam um bloco, que pode ser desmontado nos mesmos nove lingotes. O **Tambor de Mola Helicoidal** (`mainspring_drum`) complementa o armazenamento cinético compacto sem exigir poço vertical, renderizando em tempo real a compressão da espiral interna e expondo o modo da mola, tensão percentual e energia potencial (`J`) nos Óculos de Inspeção.

- Fabrique a manivela separadamente, instale-a e gire. O dínamo armazena até
  240 FE, gera 12 FE por giro, aceita um giro a cada 8 ticks (`TURN_TICKS` no código da main auditada) e transfere energia
  para blocos elétricos adjacentes. Na Era II, o **Acumulador Galvânico** (bateria chumbo-ácido construída com **Chapas de Chumbo**, **Chapa de Cobre** e **Concentrado de Eletrólito Galvânico**) estoca
  até 2.400 FE e alimenta a **Prensa Eletromecânica**, que prensa lingotes em
  chapas consumindo 60 FE por ciclo sem gastar martelos. Os Óculos de Inspeção
  Energética exibem a carga e o estado ao mirar em qualquer bloco elétrico.

[Roteiro de sobrevivência e detalhes do dínamo](MANUAL_DYNAMO.md)

## Era II — Elétrica

🧪 Fornalha Elétrica, acumuladores e prensa: integrados, validação completa pendente. Fornalha registrada como `electric_furnace`; consulte também o [guia de estabilização](ERA2_STABILIZATION.md).

### Serraria Elétrica

🧪 Integrada, validação completa pendente.

`electric_sawmill`: quatro entradas e quatro saídas reais (2×2), uma câmara com seleção circular, **1 tora → 8 tábuas em 40 ticks**, consumindo **120 FE** (3 FE/t). Buffer de 1.200 FE, recebimento limitado a 64 FE por tick. Integra cabos, tubos, óculos, JEI e Códice. A pesquisa **Processamento Eletromecânico de Madeira** exige Transmissão Mecânica, Indução Eletromagnética, Conformação Eletromecânica e os ensaios indicados no caderno. A Serraria Mecânica permanece disponível.

Integrada à main; veja [arquitetura, reprodução e evidências](ELECTRIC_SAWMILL.md).

## Estabilização das Eras I e II

Veja [operação de máquinas, orçamento de cabos e análise instrumental Tier 2](ERA2_STABILIZATION.md), incluindo uso e testes pendentes.

### Distribuição elétrica inicial da Era II

🧪 Integrada, validação completa pendente.

Barramentos de Cobre Nu e Conduítes Isolados levam FE do dínamo e do acumulador até consumidores carregados por rede. O barramento admite até 32 FE/t e dissipa 1 FE por quatro segmentos nus no trajeto; o conduíte admite 64 FE/t, sem perda. A rede percorre somente chunks carregados, não cria FE e informa o fluxo nos Óculos de Inspeção. Os barramentos nus sob carga podem dar choque leve em entidades sem botas.

Ambos conectam-se a cabos e máquinas adjacentes nas seis direções, inclusive diretamente acima e abaixo. Modelo e hitbox acompanham cada conexão; vizinhos diagonais não se conectam. As conexões dos cabos salvos são recalculadas ao carregar. Verificação em servidor isolado: `bash tools/verify-cables.sh`.

O **Dínamo** aceita manivela ou movimento da roda-d'água pelo Eixo de Transmissão Mecânica. Retire a manivela com Shift + botão direito e conecte o eixo ao encaixe lateral. A geração automática consome **6 UM** da rede e produz **12 FE a cada 8 ticks** (1,5 FE/t). A porta elétrica fica no lado oposto e alimenta cabos ou máquinas adjacentes. Eixo desconectado, água sem movimento ou sobrecarga interrompem a geração. O bloco mantém o ID `manual_dynamo` e a capacidade de 240 FE.

### Trefiladora de bancada

🧪 Integrada, validação completa pendente.

A Trefiladora pode ser fabricada sem pesquisa; o estudo opcional **Trefilação de Fios** inclui observações mecânicas de cobre e ouro. Uma chapa de **cobre, ouro, electrum ou constantan** rende 4 fios do respectivo metal (`copper_wire`, `gold_wire`, `electrum_wire`, `constantan_wire`). O equipamento funciona manualmente com a Manivela na mão ou alimentado por FE, consumindo 60 FE por operação automatizada. Fios de Constantan e Tijolos Refratários permitem fabricar a **Bobina Térmica de Constantan (`constantan_coil`)**, utilizada no aquecimento resistivo da Fundidora de Ligas Elétrica.

### Interruptor Elétrico Industrial (Era II)

🧪 Integrada, validação completa pendente.

O `industrial_circuit_switch` utiliza a rede de cabos existente, sem buffer de FE, com dois terminais horizontais e limite de 64 FE por tick. Clique com a mão vazia para abrir/fechar; Shift + clique alterna entre controle manual e redstone (sinal fecha o circuito). A chave gira o eixo horizontal. Rotas alternativas de cabos continuam independentes. Pilha Voltaica (2.400 FE) e Acumulador Chumbo-Ácido (50.000 FE) possuem orçamentos agregados de carga e descarga de 48 e 256 FE/t, respectivamente, compartilhados entre conexões diretas e cabos. Integração em validação; ainda não é uma entrega final da Era II.

### Dínamo e alternador industrial

🧪 Integrada, validação completa pendente.

O dínamo usa ímã permanente: 12 FE por acionamento manual válido, ou produção por eixo de até 1,5 FE/t a 12 RPM. O antigo `electromagnetic_generator` é agora o Alternador Eletromagnético, sem alteração de ID: requer 24 FE de excitação no terminal elétrico, usa 1 FE/t de geração bruta para autoexcitação e fornece até 8 FE/t líquidos entre 50–60 RPM. Carga QKS de 2–12 UM conforme produção; proteção térmica em sobrevelocidade. Rede FE preservada (retificação interna). Novas pesquisas: Excitação Eletromagnética, Corrente Alternada e Retificação, Geração Eletromagnética Industrial e Armazenamento de Energia Mecânica. Os sete componentes magnéticos e o alternador possuem receitas e capítulos no Códice. Guincho e tambor de mola têm receitas independentes da conclusão dos estudos. Validação de servidor/cliente pendente.

## Era II — Térmica e conversão energética

### Recozimento térmico

🧪 Integrada, validação completa pendente.

A Forja de Recozimento utiliza uma fonte térmica válida abaixo do bloco e recebe um lingote de **ferro, cobre, bronze, latão ou aço**, e utiliza o Fole Manual para sustentar o calor. Após 60 ticks quentes, o material fica trabalhável por até 600 ticks do mundo (`heated_*_ingot`). Se ainda quente, a Bancada de Conformação produz chapa com um golpe e a Prensa completa o ciclo em 10 ticks (30 FE), mantendo o rendimento de 1 chapa/lingote. O calor não cria itens nem energia elétrica.

### Conversão energética industrial (Era II)

🧪 Integrada, validação completa pendente.

- **Alternador Eletromagnético:** usa carga variável de 2–12 UM e produz até 8 FE/t líquidos após excitação (ver seção anterior); buffer de 1.200 FE. Eixo à direita e terminal elétrico à esquerda da face frontal.
- **Motor Elétrico:** recebe FE pelo terminal esquerdo e produz até 18 UM no eixo direito, pagando 24 FE/t antecipadamente. Shift + clique com mão vazia desativa ou reativa.
- **Caldeira a Vapor:** água (4.000 mB) por balde ou tubulação e carvão/carvão vegetal; converte 10 mB/t em 10 unidades de vapor, com buffer de 2.000 unidades e 160 ticks úteis por combustível. A saída frontal entrega vapor a um Transportador de Gases de Cobre ou diretamente a um motor adjacente.
- **Motor a Vapor:** entrada traseira conectada a um transportador de gases ou à saída da caldeira; consome 10 unidades de vapor/t antes de fornecer até 24 UM no eixo direito.
- **Gerador Termoelétrico:** fontes quente e fria em faces opostas nos três eixos; até 6 FE/t conforme gradiente, reserva de 480 FE e saída frontal. Lava direta excede o limite térmico de 250 °C; magma e fogo são alternativas. Refrigerantes finitos aquecem e podem ser consumidos; apenas o melhor par é utilizado. Taxas são valores de balanceamento, não medidas termodinâmicas reais. Clique direito abre o painel térmico; Shift + clique mantém a inspeção. Quatro slots aceitam dissipadores de cobre/alumínio e ventiladores (1 FE/t ativo), renderizados no chassi. A temperatura ambiente depende do bioma; a troca térmica tem sinal e pode aquecer o refrigerante em ambientes quentes. Água parada também pode congelar. O painel registra 60 amostras de temperatura, eficiência bruta e produção líquida, em segundos de simulação; o histórico reinicia ao descarregar a entidade. A conversão entre unidade térmica e FE é uma convenção de gameplay.

Os equipamentos usam a rede elétrica e o QKS, independentemente de pesquisa e vínculo obrigatório de operador. Não introduzem um sistema de energia paralelo. Os modelos são editáveis no Blockbench; revisão visual, testes de servidor e balanceamento permanecem necessários.

## Era II — Fluidos, gases e química mineral

### Química Mineral Aplicada (Fluorita, Halita, Grafite e Apatita)

🧪 Integrada, validação completa pendente.

- A pesquisa **Reagentes Ácidos e Química Mineral** (`chemical_leaching` — Era II) e o beneficiamento mineral dão função prática aos minerais não-metálicos do mod:
  - **Sal Gema / Halita (`salt_rock`) → Ácido Clorídrico Diluído (abstração de gameplay) (`hydrochloric_acid`):** processado na **Cuba de Decantação** com 1.000 mB de água e frasco de vidro, gerando um reagente engarrafado e sedimento mineral. Essa receita é uma abstração de gameplay; dissolver halita em água não produz HCl.
  - **Fluorita (`fluorite_gem`) como Fluxo Metalúrgico:** no Forno a Fole, uma unidade opcional reduz em 40 o limiar de calor relativo de um lote complexo, sem adicionar combustível nem calor. O Braseiro usa fontes térmicas externas e não consome fluorita.
  - **Grafite (`graphite_dust`) → Tijolo Refratário (`refractory_brick`):** usado na construção da Fundidora de Ligas Elétrica e como núcleo isolante da **Bobina Térmica de Constantan**.
  - **Apatita (`apatite_gem`) + Enxofre (`sulfur_dust`) → Fertilizante Fosfatado (`phosphate_fertilizer`):** fertilizante químico de alta eficiência que acelera o crescimento de plantações ao clicar com o botão direito.

### Pneumática, hidráulica e decantação (protótipo Era II)

🧪 Integrada, validação completa pendente.

Coloque o ejetor apontado do baú/fornalha/prensa para um tubo; sopre com **Fole Manual** ou use **Manivela** (1 item, Shift = até 1 pilha) ou forneça **10 FE por pulso** (modo automático com 1 item). Os tubos guardam pacotes individuais por segmento e exibem os itens viajando dentro do vidro. Os tubos descarregam em baús, fornalhas ou na entrada da prensa. Um classificador pode encaminhar itens em linha reta ou para a direita, com peneira alternável por clique com barras de ferro; as categorias são discretas (pós vs lingotes), não densidade contínua. Os modelos 3D são protótipos voxel com texturas vanilla e podem ser refinados no Blockbench.

A rede transporta fluidos pela API NeoForge 26.1 `ResourceHandler<FluidResource>` sem usar `IFluidHandler` legado. Os dutos (250 mB de volume interno) escoam lateralmente/para baixo; a **Bomba Peristáltica** transfere até **50 mB/t** usando **2 FE por tick** ou uma manivela manual, e pressuriza trechos subsequentes para vencer desníveis. A entrada traseira tem prioridade; se não transferir fluido, a bomba tenta captar pela face inferior (fonte renovável 2×2, duto ou reservatório). A saída continua frontal; não soma vazões nem consome FE se não houver transferência. O modelo da bomba usa câmara industrial, tubulação de cobre, cintas de latão, textura própria da Era II e marcações de entrada e saída nas faces correspondentes.

Para lava, utilize tubos temperados (**Tubo Fechado Temperado** ou **Tubo de Vidro Temperado**, feitos revestindo cada variante com dois tijolos refratários).

A cuba tem 8.000 mB de capacidade. Com **1.000 mB de água + 1 pó de enxofre (ou lápis-lazúli) + 1 frasco de vidro**, após decantação controlada produz **1 Concentrado de Eletrólito Galvânico** (item engarrafado, usado na fabricação do Acumulador Galvânico chumbo-ácido) e **1 Sedimento de Pigmento**. Com **Sal Gema (`salt_rock`)**, produz **1 Ácido Clorídrico Diluído (`hydrochloric_acid`)** e **1 Sedimento de Pigmento**, por uma abstração de gameplay, não uma reação química real.

### Abastecimento automático da caldeira

🧪 Integrada, validação completa pendente.

Carvão ou carvão vegetal: baú → Transportador de Itens em Puxar → tubo em Empurrar na caldeira, ou esteira. O combustível incompatível ou excedente não é consumido. Água: Transportador de Líquidos vindo de tanque ou de fonte renovável (bloco-fonte com duas fontes adjacentes horizontais), com Puxar na captação e Empurrar na caldeira. Use bomba peristáltica para elevar água. As entradas ficam nas faces não frontais; a frente entrega vapor ao duto vedado ou diretamente ao motor. A água não pode ser extraída pelo porto de entrada. A operação exige combustível e água, não pesquisa ou vínculo de operador.

### Transportadores industriais

🧪 Integrada, validação completa pendente.

Itens, líquidos, gases e energia usam redes independentes. Ligue a saída frontal da caldeira à entrada traseira dos motores. Uma única caldeira produz 10 uV/t e cada motor ativo consome 10 uV/t. Ramificações dão acesso a mais motores, mas a produção limita o trabalho total sustentado.

Use os Óculos de Inspeção para conferir o conteúdo, a pressão, a temperatura e a vazão do duto e a Chave de Configuração para alterar a direção permitida por face. O [guia de transporte industrial](INDUSTRIAL_TRANSPORT.md) detalha as portas, os limites e a migração.

## Eras I e II — Logística, instrumentação e interfaces

### Instrumentação da Era II

🧪 Integrada, validação completa pendente.

- **Analisador de Rede Elétrica MK1 (`electrical_network_analyzer`):** coloque em uma face de um cabo e abra o painel com clique direito (estudo relacionado: Controle de Carga). Instrumento passivo, sem buffer, limitado a 16 blocos e 128 nós conectados carregados. Mostra injeção/entrega FE/t, perdas, reserva real dos equipamentos, histórico de 60 segundos de simulação, mapa XZ e seis maiores picos de utilização dos cabos. Escopos incompletos são sinalizados; os fluxos medidos são transferências da rede de cabos, não produção/consumo interno de cada máquina. Veja [telemetria elétrica](ELECTRICAL_NETWORK_ANALYZER.md).

O **Transdutor Piezoelétrico** transforma impactos discretos em pulsos de 40 FE, com intervalo mínimo por entidade e proteção contra geração AFK imóvel. Ele mantém um buffer interno de 200 FE e pode carregar máquinas adjacentes ou pelos cabos. O contato inicial e o deslocamento real dos pés sobre a placa são detectados no servidor, inclusive quando a velocidade informada pelo jogador é zero. Uma entidade parada não gera pulsos repetidos; a saída total por placa é limitada a 40 FE/t.

O **Relé de Carga** acompanha um acumulador galvânico diretamente adjacente. Abaixo de 10% ele interrompe o fornecimento a máquinas; acima de 80% emite sinal de redstone de intensidade 15. O relé armazena até 96 FE para encaminhamento, sem geração própria.

### Serraria automática e reserva elétrica nos óculos

🧪 Integrada, validação completa pendente.

A Serraria Mecânica recebe toras e entrega tábuas pelos tubos de itens. Um tubo
com a ponta voltada à máquina em **Empurrar** alimenta a entrada; outro em
**Puxar** recolhe somente os produtos. A automação independe de pesquisa ou vínculo inicial de jogador. Os dados legados continuam preservados.

Os óculos mostram entrada, corte, saída, toras armazenadas, tábuas prontas e
progresso em painel industrial. **Shift** mantém o diagnóstico QKS abaixo.
Nos cabos, o painel distingue **fluxo/limite de transmissão**, perdas e a
**reserva dos equipamentos conectados** no trecho inspecionado. Cabos não
armazenam FE; fluxo não é exibido como carga de bateria.
[Funcionamento e testes](SAWMILL_LOGISTICS.md).

### Visualização hidráulica dos óculos

🧪 Integrada, validação completa pendente.

Mire a roda-d'água com os Óculos de Inspeção e segure **Shift**: setas azuis
mostram o fluxo real; setas duplas verdes/vermelhas indicam torque favorável ou
contrário à rotação. Em repouso, âmbar identifica a referência positiva do eixo.
O HUD mostra parcelas positivas, negativas e soma hidráulica local, RPM e
aceleração em unidades QKS, preservando a inspeção de rede. Funciona nas rodas
1×1, 3×3 e 5×5. O capítulo opcional **Como a Água Movimenta as Rodas** usa a
pesquisa hidráulica existente. [Arquitetura, limites e QA](HYDRAULIC_INSPECTION.md).

### Interfaces de processamento

🧪 Integrada, validação completa pendente.

Abra a **Fundidora de Ligas Elétrica** com botão direito para acessar as duas
entradas, saída e inventário. A tela tem câmara de fusão, carga em FE, progresso
e o nome da liga produzida, como **Fundindo Bronze**. O consumo mostrado segue
a receita real. Entradas, saída e progresso pertencem à máquina e ficam
guardados ao fechar a interface.

O **Britador de Mandíbulas** usa a mesma organização, com uma entrada, saída,
mandíbulas ilustradas, progresso e nome do material em britagem. O botão
**Acionar manivela** usa a manivela presente no inventário, respeitando o intervalo entre giros. O acionamento com a ferramenta na mão
também continua disponível. Shift + clique transfere itens entre os slots e
o inventário, e o servidor valida os ingredientes e a operação.

### Chave de Configuração e pontas dos tubos

🧪 Integrada, validação completa pendente.

A **Chave de Configuração** (estudo relacionado: Mecânica Fundamental) aparece no
caderno e na aba criativa. Sua receita usa dois lingotes de ferro nos cantos
superiores, uma engrenagem de ferro no centro e um graveto abaixo dela.

Clique na ponta de um tubo de itens, duto de cobre/vidro ou cabo elétrico para
alternar **Entrada e saída → Puxar → Empurrar → Nenhum**. Os modos são relativos ao segmento
selecionado: Puxar é entrada e Empurrar é saída. Cada uma das seis direções
tem configuração própria. **Shift + clique** seleciona **Entrada e saída**, o padrão
dos tubos novos e dos saves anteriores. Nenhum bloqueia a passagem nessa ponta.
Nos cabos elétricos, Entrada e saída permite que uma bateria receba energia e
depois alimente consumidores usando a mesma conexão.

Tubos de itens em Puxar retiram um item por vez de inventários e saídas de
máquinas adjacentes; as pontas de saída encaminham o pacote até o destino.
Ao alimentar uma Fundidora Elétrica, o tubo percorre os slots do inventário de
origem e pula materiais que a máquina não aceita no momento (por exemplo, cobre
cheio antes do estanho). Cada metal ocupa apenas uma entrada da fundidora,
tanto pela interface quanto por automação. Pacotes excedentes já em trânsito
podem voltar ao inventário de origem pela conexão de extração, sem descarte;
se não houver espaço, permanecem no tubo. A busca respeita as conexões e limita-se
a 256 estados por tentativa, sem carregar chunks.
Dutos em Puxar recebem fluidos dos reservatórios adjacentes e Empurrar dirige
a saída. Trechos ascendentes continuam usando pressão da bomba. Nos cabos,
Puxar recebe FE da fonte e Empurrar libera FE para o destino, com os limites
e perdas do tipo de cabo. Configurações e conteúdo ficam salvos ao reiniciar.

Equipe os **Óculos de Inspeção Energética** e mire na ponta desejada. O painel
mostra a direção e o modo da mesma ponta que a chave seleciona, além da leitura
de energia ou fluido do segmento. Os quatro estados são traduzidos em PT-BR
e EN-US. Testes dedicados: `bash tools/verify-connections.sh`, em dois
carregamentos de um mundo isolado, incluindo conservação, bloqueios e retomada.

## Imagens do protótipo

![Bancada com amostra e ferramentas armazenadas](design/bancada-de-ensaio/images/bancada-ferro.png)

![HUD da bancada de ensaio](design/bancada-de-ensaio/images/hud-inicial.png)

Mais imagens, receitas e regras estão no
[guia da Bancada de Ensaio](design/bancada-de-ensaio/README.md).
Cada componente tem sua documentação no [índice de componentes](design/README.md).

## Eras I e II — Ciência, Códice e ferramentas

- Os Analisadores Científicos Tier 1 e Tier 2 dão acesso à árvore de pesquisa,
  à Base de Conhecimento, às Receitas e Processos e aos Relatórios. Os
  ícones na árvore identificam os itens relacionados a cada estudo.
- As receitas aparecem no caderno e no livro da bancada de trabalho do
  Minecraft desde o início. No livro do Minecraft, clicar
  na receita posiciona os ingredientes disponíveis. Desligue o filtro de
  fabricação para ver também as receitas para as quais faltam materiais.

## Sistema de conhecimento

O projeto distingue:

- **Descoberta:** conhecimento obtido por observação, análise ou experimento.
- **Pesquisa:** desenvolvimento de uma aplicação ou tecnologia que utiliza conhecimentos e recursos.
- **Relatório:** registro individual opcional que pode ser compartilhado.

O conhecimento é individual e persistente. Na aba **Relatório de pesquisa**,
guarde tinta preta, pena e papel no analisador. Selecione uma pesquisa concluída
e clique em **Escrever relatório** para gastar uma unidade de cada material.
Os insumos guardados permanecem no bloco. Outro jogador pode usar o relatório
com o botão direito para aprender a pesquisa se já tiver os conhecimentos
anteriores e as evidências científicas exigidas.

Para compartilhar as quatro observações de um material, conclua os ensaios 4/4, segure uma pena na mão principal e uma amostra do material na mão secundária, leve um papel no inventário e clique com o botão direito no Analisador Científico. Isso gera uma Ficha de Observação, que outro jogador pode consumir para adquirir somente aquelas quatro descobertas, sem desbloquear pesquisas automaticamente.

Em multiplayer, os estudos são individuais, inclusive em bancadas compartilhadas.

### Comandos administrativos

Com permissão de operador, o jogador pode usar
`/quantum:desbloquear_pesquisas` para liberar as pesquisas e
`/quantum:clear_conhecimento` para limpar o próprio progresso de pesquisa.
O desbloqueio administrativo
concede as pesquisas diretamente. A limpeza de pesquisas mantém as descobertas
experimentais registradas no perfil do jogador.

### Códice Quantum Industries

🧪 Integrado, validação completa pendente.

O **Códice Quantum Industries** (`quantum_guidebook`, obtido no **Quantum Vault**) apresenta interface tática reconstruída com busca textual, filtro por eras, abas de **Visão geral**, **Construção**, **Como usar** e **Experimentos**, **prévia 3D interativa** das máquinas/blocos (arrastável com o mouse) e integração direta com o **JEI** pelo botão *Ver receita*.

O Códice inclui capítulos próprios para Caixa de Transmissão Compacta, Esteira Mecânica, Interruptor Elétrico Industrial, Gerador Eletromagnético, Motor Elétrico, Caldeira, Motor a Vapor, Gerador Termoelétrico, Guincho de Contrapeso Gravitacional e Tambor de Mola Helicoidal. Os capítulos são consultáveis desde o início; Chapas Metálicas e Recozimento Térmico são estudos relacionados, não permissões. Textos PT-BR/EN-US descrevem a operação, os limites e as portas; receitas continuam na mesa de pesquisa/JEI. Não altera pesquisas já concluídas nem dados de saves.

### Engenharia Pessoal

🧪 Integrada, validação completa pendente.

Comece pela Bancada Portátil, pela Bolsa de Minérios e pelas ferramentas de ferro. A oficina industrial fornece chapas, engrenagens, eixos e aço para construção de equipamentos mecânicos. As novas receitas e a operação desses itens não consultam pesquisas. O Códice oferece instruções e acesso às receitas via JEI, quando instalado. A remoção dos bloqueios científicos industriais foi integrada nos PRs #78 e #79.

- **Mineração:** Martelo de Mineração e Escavadeira Mecânica alternam entre bloco único e 3×3. A Picareta de Impacto usa uma reserva de mola armada manualmente. O Martelo Geológico indica intensidade de amostras próximas sem marcar coordenadas.
- **Exploração:** Bolsa de Minérios com coleta opcional e nove espaços, Mochila Modular com 18 espaços expansíveis para 27, Capacete de Mineração e Gancho Retrátil. O capacete clareia a visão de quem o equipa. O gancho lança a partir do chão e tem alcance de 20 blocos.
- **Produção:** a Bancada Portátil usa a fabricação 3×3 normal. A Foice Mecânica colhe culturas maduras e pode replantar com sementes do inventário. A Serra Portátil corta troncos ou árvores reconhecidas e tem limite configurável no servidor.

Veja o [manual de Engenharia Pessoal](PERSONAL_ENGINEERING.md) para controles e limites.

O refinamento acrescenta prévias de área, prospecção por famílias, controles configuráveis para mochila e capacete, remoção segura da expansão e recarga da picareta pelo Tambor de Mola.

A Serra Portátil agora tem corrente e transmissão animadas durante o corte. O Capacete de Mineração tem casco amarelo e lente que indica o estado da lâmpada.

A **Bússola de Prospecção** usa uma bússola vanilla, quatro lingotes de cobre e um ferro bruto. Ela aponta para reservas naturais em chunks carregados. Veja [prospecção mineral](MINERAL_PROSPECTING.md) para os controles e a geração.

## Galeria

O Quantum Industries conta com um catálogo visual completo com ilustrações em pixel art de alta definição e modelos dos componentes e máquinas industriais.

> 👉 **[Consulte o Catálogo Completo com Todos os Itens e Máquinas Detalhados (docs/ITEMS.md)](ITEMS.md)**

### Destaques das Eras I & II

| Instrumentos Científicos | Metalurgia & Conformação | Oficina & Transmissão | Geração & Eletricidade | Hidráulica & Fluidos |
| :---: | :---: | :---: | :---: | :---: |
| <img src="images/items/magnifying_glass.png" width="48" height="48" /><br><sub>**Lupa de Vidro**</sub> | <img src="images/items/manual_hammer.png" width="48" height="48" /><br><sub>**Martelo Manual**</sub> | <img src="images/blocks/mechanical_sawmill.png" width="48" height="48" /><br><sub>**Serraria Mecânica**</sub> | <img src="images/blocks/manual_dynamo.png" width="48" height="48" /><br><sub>**Dínamo Manual**</sub> | <img src="images/blocks/settling_vat.png" width="48" height="48" /><br><sub>**Cuba Decantação**</sub> |
| <img src="images/items/assay_flask.png" width="48" height="48" /><br><sub>**Frasco de Ensaio**</sub> | <img src="images/items/iron_sheet.png" width="48" height="48" /><br><sub>**Chapa de Ferro**</sub> | <img src="images/blocks/primitive_water_wheel.png" width="48" height="48" /><br><sub>**Roda-d'Água**</sub> | <img src="images/blocks/galvanic_accumulator.png" width="48" height="48" /><br><sub>**Acumulador (2.4k)**</sub> | <img src="images/blocks/peristaltic_pump.png" width="48" height="48" /><br><sub>**Bomba Peristáltica**</sub> |
| <img src="images/items/flame_test_kit.png" width="48" height="48" /><br><sub>**Kit de Chama**</sub> | <img src="images/items/copper_coil.png" width="48" height="48" /><br><sub>**Bobina de Cobre**</sub> | <img src="images/blocks/forming_bench.png" width="48" height="48" /><br><sub>**Bancada Conformação**</sub> | <img src="images/blocks/electromechanical_press.png" width="48" height="48" /><br><sub>**Prensa (FE)**</sub> | <img src="images/items/galvanic_electrolyte.png" width="48" height="48" /><br><sub>**Eletrólito**</sub> |
| <img src="images/items/energy_inspection_goggles.png" width="48" height="48" /><br><sub>**Óculos Inspeção**</sub> | <img src="images/items/primitive_mechanical_core.png" width="48" height="48" /><br><sub>**Núcleo Mecânico**</sub> | <img src="images/blocks/empirical_assay_bench.png" width="48" height="48" /><br><sub>**Analisador Materiais**</sub> | <img src="images/blocks/wire_drawing_bench.png" width="48" height="48" /><br><sub>**Trefiladora**</sub> | <img src="images/items/pigment_sediment.png" width="48" height="48" /><br><sub>**Sedimento**</sub> |

---


## Quantum Kinetic System

O QKS reúne núcleo de dinâmica angular, solver por componente, sincronização de chunks,
transmissões por engrenagens 8:16/16:8, volante de ferro, polias/correias e rodas-d'água
1×1/3×3/5×5. O renderer nativo preserva a geometria existente. Os Óculos de Inspeção
recebem RPM, aceleração, torques, inércia, potência, razão e motivo de parada do servidor;
os capítulos de física do Códice são opcionais e não bloqueiam pesquisas.

## Rastreabilidade e estados

✅ Integrada e validada: exige evidência referente ao escopo e commit pertinentes. 🧪 Integrada, validação pendente: presença confirmada nos registros/código ou documentação integrada, mas aceite atual não certificado. 🚧 Só em branch/PR: registrar no [ROADMAP](../ROADMAP.md), não apresentar como máquina disponível. Nenhuma aprovação integral da main auditada foi presumida. Consulte [VALIDATION.md](VALIDATION.md). A documentação histórica preserva os textos anteriores, incluindo requisitos ultrapassados: [README histórico](README_HISTORY.md).
