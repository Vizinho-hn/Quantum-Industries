# Roadmap — Quantum Industries

Este roadmap acompanha entregas por sistema. [x] registra trabalho integrado ou documentado, não validação final. [ ] marca pendências. Produção e operação seguem requisitos de fabricação, recursos e condições físicas; pesquisa científica não forma bloqueio global de produção.

A Bancada de Ensaio Empírico (`empirical_assay_bench`) é a versão antiga do Analisador de Materiais, ainda presente como legado nesta build com 13 materiais, quatro métodos e 52 descobertas individuais. Ela permanece fora da rota inicial. O novo Analisador de Materiais da Era III tem ID próprio e grava cinco tipos de filme sem substituir os registros antigos. O piloto instrumental de quartzo é distinto e está integrado às estações de engenharia: MK1 nas duas; MK2 e MK3 na Estação de Engenharia Industrial. MK3 e emissão de Blueprint exigem `atomic_characterization`.

`scientific_analyzer_tier_1` é a Bancada de Engenharia Mecânica e `scientific_analyzer` é a Estação de Engenharia Industrial. Ambas abrem em Projetos; registros científicos ficam em Documentos. O Códice abre com filtros legados de pesquisa, que não representam etapas de fabricação.

Consulte o [Sistema de pesquisa científica](docs/RESEARCH_SYSTEM.md), a [arquitetura dos sistemas físicos](docs/PHYSICS_SYSTEMS_ARCHITECTURE.md) e [caracterização e blueprints](docs/MATERIAL_BLUEPRINTS.md).

### Computação em paralelo

- [x] Câmara de Calibração, dez leituras, planta por camada, montagem com peças do jogador e projeção no terreno.
- [x] Computador independente e gabinetes em três tamanhos com uma fila persistente, dois a quatro canais, custo de despacho variável e limite térmico. [Construção e vídeo](docs/DO_GRAO_AS_ESTRELAS.md#computação-em-paralelo).
- [x] Sala criogênica de formato livre, com painéis, vidro de vácuo conectado, portas com intertravamento, trocador de calor e acabamento externo de multibloco. [Construção](docs/DO_GRAO_AS_ESTRELAS.md#sala-criogênica-de-formato-livre).

### Gestão da fábrica

- [x] [Central da Fábrica](docs/DO_GRAO_AS_ESTRELAS.md#central-da-fábrica) com consulta por item e local, saldos por elemento e por banco, mapa de cabos por nível, energia, refrigeração, fila e avisos. O Leitor de Estoque incorpora contêineres compatíveis sem retirar nada.

- [x] [Pátio de Expedição](docs/DO_GRAO_AS_ESTRELAS.md#pátio-de-expedição) com carro de içamento, metas independentes, reposição automática, leitura pelo comparador e acionamento por redstone.

## Entregas integradas de referência

- [x] Gerador Térmico com carvão/carvão vegetal, lava, calor residual, buffer FE, saída por cabos, automação, HUD QUI, Códice, mapa tecnológico e categoria JEI.
- [ ] Comparar capturas in-game atualizadas do Gerador Térmico com as duas referências aprovadas e validar cliente, multiplayer e servidor dedicado.
- [x] Bússola calibrada e prospecção mineral inicial. Reservas finitas de carvão, cobre, ferro, estanho e zinco; rumo e intensidade sem pré-requisito científico. Consulte [prospecção mineral](docs/MINERAL_PROSPECTING.md).
- [x] Issue #72, Fase A: fabricação, operação, automação, receitas e Códice independentes da ciência.

## Base técnica

- [x] Fixar Minecraft 26.1.2, NeoForge 26.1.2.125, Java 25 e Gradle 9.2.1.
- [x] Configurar build, cliente, servidor dedicado e estrutura de recursos.
- [x] Configurar CI para testes de contrato, migração de pesquisas via Gradle (com as dependências do jogo) e compilação.

## Pesquisa, registros e análise

- [x] Preservar nesta build a versão antiga do Analisador de Materiais como Bancada de Ensaio Empírico (`empirical_assay_bench`), com 13 materiais, quatro métodos e 52 descobertas individuais. Não usar esse fluxo como especificação da remodelação.
- [x] Implementar Bancada de Engenharia Mecânica (`scientific_analyzer_tier_1`) e Estação de Engenharia Industrial (`scientific_analyzer`), Projetos por padrão e ciência em Documentos.
- [x] Localizar códice, caderno, pesquisas, relatórios e descrições dos itens em PT-BR/EN-US, acompanhando o idioma do jogo.
- [x] Dar à Bancada de Engenharia Mecânica um modelo artesanal próprio, com caderno e instrumentos manuais, textura pixel art e arquivo Blockbench.
- [x] Persistir conhecimentos por jogador e validar pesquisas, relatórios e crafts no servidor.
- [x] Compartilhar os limites de FE por tick entre cabos, vizinhos e portas NeoForge da prensa, fundidora, trefiladora, bomba, ejetor, dínamo e relé. Testar cancelamento, corte de bateria e débito real das bobinas.
- [x] Priorizar destinos pneumáticos compatíveis, alternar saídas equivalentes e indicar bloqueios nos óculos. Testar bifurcações, anel fechado, recusa, inserção parcial e reinício.
- [x] Configurar seis pontas de tubos de itens, fluidos e cabos elétricos com chave (Puxar/Empurrar/Nenhum), leitura nos óculos, modo automático compatível e persistência.
- [x] Exibir Entrada e saída no ciclo da chave, permitindo carregar e descarregar baterias pela mesma ponta.
- [x] Serraria Elétrica integrada aos tubos. A Serraria Mecânica conserva o UUID do operador e aceita toras conforme a receita e o espaço na entrada; os óculos mostram estoques, progresso e atividade reais.
- [x] Serraria Mecânica compacta com eixo coaxial à lâmina, leito alinhado às esteiras e animação de entrada, corte e saída sincronizada pelo servidor.
- [ ] Analisador de Rede Elétrica: validar topologia local, telemetria e painel em cliente/servidor; avaliar comunicação sem fio e controle remoto em trabalhos futuros.
- [x] Corrigir leitura elétrica dos cabos: fluxo, limite e perdas separados da reserva conectada, sem inventar armazenamento no condutor.
- [x] Inspeção hidráulica 3D sob demanda: fluxo, parcelas reais de torque e diagnóstico das rodas 1×1/3×3/5×5, com capítulo opcional no Códice.
- [x] Alimentação inteligente da Fundidora Elétrica: seleção de materiais aceitos no baú, um metal por entrada e devolução segura de excedentes em trânsito.
- [x] Adicionar interfaces nativas à Fundidora Elétrica e ao Britador, com inventário, slots persistentes, progresso, nome do material, indicador de energia na fundidora e botão de manivela no britador validado no servidor.
- [ ] Remodelar e reposicionar o Analisador de Materiais no planejamento da Era 3. Definir função, receita e aparência em etapa de design; preservar IDs e saves até tratar a migração. Não usar os 52 ensaios legados como especificação da remodelação nem exigir o analisador para fabricar.
- [x] Manter as evidências científicas e relatórios existentes compatíveis com saves, sem definir a futura experiência do Analisador de Materiais.
- [x] Integrar as receitas desbloqueadas ao livro de receitas do Minecraft.
- [x] Adicionar comandos administrativos de desbloqueio e limpeza de pesquisas.
- [ ] Avaliar usos opcionais dos registros científicos sem transformar estudos em requisitos de produção.
- [x] Preservar como legado o compartilhamento de observações empíricas e relatórios concluídos, paginados em grade 2×3.
- [x] Abrir capítulos do Códice ao agachar e clicar em máquinas documentadas com o tablet.
- [x] Reconstruir a interface do **Códice Quantum Industries** com abas temáticas, busca, filtros legados de pesquisa, prévia 3D interativa das máquinas e integração direta de receitas com JEI.
- [x] Adicionar ao Códice o piloto nativo de tutorial 3D da transmissão mecânica: canvas azul em tela cheia, roda-d'água média e eixo QI sobre piso quadriculado 3D, canal animado, quatro etapas, RPM/sentido ajustáveis, câmera arrastável e cena isolada do mundo. A composição segue a referência visual; a serraria fica para uma cena posterior.

- [ ] Validar em servidor dedicado a automação persistente do britador/forno/fundidora, o orçamento de cabos com perdas e o piloto instrumental de quartzo (ver `docs/ERA2_STABILIZATION.md`).

## Oficina, energia e processamento

- [ ] Validar a Fornalha Elétrica com aquecimento resistivo, transferência de FE para a reserva térmica, consumo de calor por receita e verificação de persistência.

- [x] Oficina mecânica: serraria manual, eixos funcionais e roda-d'água.
- [x] Receitas JSON de processamento, sincronização nativa e prévias automáticas no caderno.
- [x] Testes automatizados da cadeia em survival com suprimentos preparados, reinício real, carga compartilhada, inventários e chunks.
- [x] [Registro 01 e Estação de Retorno](docs/DO_GRAO_AS_ESTRELAS.md#a-segunda-transmissão), transmissão em duas pontas e Planta Orbital registrada no mundo.
- [x] [Farol de Origem](docs/DO_GRAO_AS_ESTRELAS.md#o-eco-da-cratera) com quatro pedestais, observação noturna, música e conversão da bússola em estrela.
- [x] [Processamento entre dimensões](docs/DO_GRAO_AS_ESTRELAS.md#processamento-entre-dimensões) com Planta Orbital, até quatro despachos extras por pulso da Matriosca e operação local na perda de sinal.
- [x] [Terminal do Computador Quântico](docs/QUANTUM_UI_DESIGN_SYSTEM.md#terminal-do-computador-quântico) com estoque manipulável, fabricação pelo botão do meio, cascata ao vivo, criação por átomos, controle da rede, análise medida e integração opcional com o AE2 via Interface ME.
- [x] Câmara obrigatória com vácuo, banho fechado de nitrogênio, estabilização e circuito opcional de diluição com hélio-3 e hélio-4.
- [x] Wi-Fi industrial para estações do operador e consulta de painéis, com partida e parada dos reatores.
- [x] Protótipo de reposição automática via ME, canais ilimitados na rede ou em um cabo e até 64 CPUs virtuais de 4 KiB com consumo de FE e carga térmica.
- [x] Modo Quantum ×16 na fabricação, com até 16 lotes iguais por estação, 16 estações por envio, taxa por lote e refrigeração.
- Direção: o Quantum ×16 é forte por escolha de design. O custo está em construir e manter a câmara. A Matriosca amplia esse poder.
- [x] Usar os nós da Matriosca para montagens paralelas de bancada com o Quantum ×16.
- [x] Ajustar a velocidade de máquinas compatíveis do Oritech, Mekanism e Occultism pelo terminal e acelerar pedidos do Quantum no Energized Power e Thaumaturge.
- [x] Abrir painéis de máquinas compatíveis e instalar upgrades físicos no Mekanism e Energized Power pelo terminal.
- [x] Reunir barris QI e racks com SSDs removíveis no estoque e na fabricação sem depender de uma rede ME.
- [x] Usar itens do [Refined Storage](docs/QUANTUM_UI_DESIGN_SYSTEM.md#refined-storage) no estoque e na fabricação, com ou sem o AE2.
- [x] Detectar máquinas externas e barris **QI** próximos, com receptor instalado diretamente para ampliar o alcance do Wi-Fi.
- [x] [Fabricar em cadeia sem rede ME](docs/DO_GRAO_AS_ESTRELAS.md#linha-de-fabricação-sem-rede-me) com estoque físico, fornalhas, Iron Furnaces, Extended Crafting, Energized Power (incluindo ligas, compressão e energização) e Thaumaturge.
- [x] Agrupar no Quantum ×16 as etapas intermediárias feitas em estações, com divisão entre máquinas iguais livres.
- [x] Agrupar e acelerar no Quantum ×16 os trabalhos do Banco Atômico, com o mesmo FE por átomo.
- [x] Manter a área do Computador Quântico e da Matriosca carregada enquanto estiverem ligados.
- [x] Conectar a armadura ao Computador Quântico para retirar itens e pedir fabricação à distância.
- [x] Controlar a velocidade de rotação das máquinas pelo Computador Quântico com o [Regulador de Rotação](docs/DO_GRAO_AS_ESTRELAS.md#regulador-de-rotação).
- [x] Converter FE em torque para acionar máquinas, com 8× pelo poder da Matriosca.
- [ ] Avaliar balanceamento, interrupções durante pedidos longos e múltiplos operadores em redes ME grandes.
- [x] [Computador Quântico e primeira encomenda](docs/DO_GRAO_AS_ESTRELAS.md#a-primeira-encomenda), cabo, cadinho, gravadora, biblioteca do banco, fila persistente, prioridade e reposição de peças na oficina.
- [x] [Banco Atômico de três blocos](docs/DO_GRAO_AS_ESTRELAS.md#arquivo-de-matéria), Analisador de Materiais, cápsulas, seis blueprints e recuperação de matérias-primas.
- [x] Torno de Precisão, Célula Eletrolítica e [linha de ar em três dimensões](docs/DO_GRAO_AS_ESTRELAS.md#a-linha-de-ar) com 21 lotes iniciais, seis painéis, coluna de dois blocos e categorias no JEI.
- [x] Moinho de Pedra e Prensa Mecânica de Fuso com operação manual, entrada QKS, tubos, receitas no JEI e [produção de graxa e filtros](docs/DO_GRAO_AS_ESTRELAS.md).
- [x] [Automação da oficina da Era I](docs/ERA1_MECHANICAL.md#do-moinho-à-prensa) com Mesa Desviadora, Balança de Lotes, Elevador de Carga, Guia de Elevação, Tenaz e Gabarito de Oficina.
- [ ] Conferir no cliente local as animações da linha do moinho à prensa, o encaixe das guias e a leitura das ferramentas em primeira pessoa.
- [x] [Guincho de Mineração](docs/ERA1_MECHANICAL.md#mina-mecânica) com montagem por peças, torres 3×3, 5×5 e 7×7, corte, caçamba e saída para a oficina.
- [ ] Validar no jogo a mina com proteções, troca de ferramenta, recarga de chunks, saída cheia e esteira em rampa.
- [ ] Bomba Mecânica.
- [ ] Ciência aplicada ao cotidiano: validar Moedor Manual de Grãos, farinha, massa e Pão Rústico em survival; modelo 3D provisório e ícones temporários.
- [ ] Testar processo manual (4 giros), 2 trigos + água → pão, devolução de balde, drops no break, save/reload, som/UI e interação multiplayer.
- [ ] Próxima expansão opcional: fermento/cultura-mãe reutilizável, Pão Fermentado com maior saturação e Moedor Elétrico como upgrade; sem criar bloqueios globais de produção.
- [ ] Refinar visual no Blockbench e criar sprites 32×32 originais antes de declarar asset final.
- [x] Criar núcleo matemático isolado para aceleração angular/inércia e capítulo **opcional** de física rotacional no Códice, sem bloquear pesquisas existentes.
- [x] **QKS PR 1 — Core / Network / Chunk Sync:** integrate component dynamics, shared network solving and server-client chunk synchronization, preserving UM and progression; see `docs/KINETIC_ENGINE_ARCHITECTURE.md`.
- [x] **QKS PR 1 — Native Renderer:** migrate shafts, water wheels, sawmills and dynamos off the GeckoLib API while preserving geometry; client preview and server regression suites completed.
- [x] **QKS PR 2 — Stage D:** `small_cogwheel` (Z=8), `large_cogwheel` (Z=16), `iron_flywheel`, `mechanical_pulley` + `drive_belt`, `medium_water_wheel` (3×3) and `large_water_wheel` (5×5).
- [x] **QKS PR 3 — Stage E (implementação):** telemetria cinética nos Óculos de Inspeção, capítulos opcionais de física no Códice e suíte dedicada `tools/verify-qks.sh` com reinício write/read.
- [x] **Aceitação QKS PR 3:** `bash tools/verify-qks.sh` e suíte dedicada aprovados nas fases write/read, com persistência após reinício e isolamento de classes nas duas JVMs; preview cliente do HUD normal, diagnósticos com Shift e paginação do Códice verificado.
- [x] Serraria Elétrica: entradas/saídas 2×2, 8 tábuas por tora, FE, tubos, interface, inspeção, Códice e JEI (ver `docs/ELECTRIC_SAWMILL.md`).
- [ ] Continuar as transmissões avançadas e a evolução elétrica das máquinas.

- [x] Implementar estudos e preservar IDs e migrações, mantendo-os separados dos requisitos de fabricação.
- [x] Integrar o Núcleo Mecânico Primitivo à fabricação da estrutura eletromecânica, sem desbloqueio por pesquisa.
- [x] Registrar o Dínamo Manual no Projeto do Dínamo; a receita não exige pesquisa. Preservar Indução Eletromagnética como registro individual da primeira geração real.
- [x] Acionar o Dínamo manualmente por 12 FE por giro aceito ou por eixos, com carga de 6 UM e geração de até 1,5 FE/t conforme a rotação e o trabalho recebido.
- [x] Manter filtros legados do Códice sem tratá-los como progressão global de fabricação; estudos continuam registros individuais.
- [x] Desacoplar os ramos de Hidrostática, Pressão Pneumática, Recozimento Térmico e Trefilação de pesquisas elétricas que não são necessárias ao processo.
- [ ] Validar em cliente/servidor a persistência dos estudos e dos saves, confirmando que a ciência opcional não bloqueia receitas ou operação.
- [ ] Evoluir com **invenções opcionais de rendimento** (Moedor Manual → Farinha → Pão melhorado, moedor elétrico depois), sem transformá-las em pré-requisito de fabricação.
- [ ] Adicionar interface contextual para diferenciar **descoberta fundamental**, **aplicação opcional** e **melhoria de rendimento**, sem tornar a árvore visualmente pesada.
- [x] Implementar manivela separada, geração manual, armazenamento de FE e leitura com óculos.
- [x] Expansão mineralógica e geológica: 18 minerais reais (36 blocos Stone/Deepslate, brutos, lingotes, pepitas e pós químicos) com geração no Overworld (Worldgen) e Common Tags `#c:*`.
- [x] Implementar Forno de Ligas a Fole (seis ligas) e Fundidora de Ligas Elétrica / Alloy Smelter (Bronze, Latão, Invar, Electrum, Constantan e Aço), além da cadeia chumbo-ácido para o Acumulador Galvânico.
- [x] Implementar Britador de Mandíbulas (`jaw_crusher` — manivela ou torque pela porta QKS) com duplicação de minérios brutos em pós purificados (1 bruto → 2 pós), moagem mecanizada de trigo (1 trigo → 2 farinhas) e trituração de carvão em grafite.
- [x] Integrar minerais químicos reais: Fluorita como fluxo metalúrgico no Forno a Fole, Sal Gema (Halita) na Cuba de Decantação para produzir Ácido Clorídrico Diluído (abstração de gameplay), Grafite em Tijolos Refratários e Apatita + Enxofre em Fertilizante Fosfatado.
- [x] Expandir Trefiladora (`electrum_wire`, `constantan_wire`, `constantan_coil`) e Recozimento Térmico (`heated_bronze_ingot`, `heated_brass_ingot`, `heated_steel_ingot`).
- [ ] Validar a progressão completa com coleta em survival e dois jogadores reais.
- [ ] Validar as seis ligas manuais, os crafts revisados do forno e britador, e o caminho até a primeira Fundidora Elétrica em servidor real.
- [x] Implementar Pilha de Volta primária (5.000 FE, saída inferior de 4 FE/t e carregamento portátil), Prensa Eletromecânica (60 FE/chapa) e transferência adjacente com leitura nos Óculos de Inspeção.
- [x] Implementar armazenamento mecânico: **Guincho Gravitacional (`gravity_winch`)** e **Tambor de Mola Helicoidal (`mainspring_drum`)** com renderização espiral dinâmica, além de rampas vinculadas na **Esteira Mecânica (`mechanical_conveyor`)**.
- [x] Adicionar rotas industriais alternativas (`wood_pulp` → papel, `graphite_dust` → corante preto, curtimento de couro) e suporte a tags de variantes de madeira/pedra/carvão nas receitas fundamentais.
- [x] Introduzir Transportador de Energia de Cobre Nu (`3× Chapa de Cobre → 4`) e Transportador de Energia de Cobre Isolado para distribuir FE com limites de vazão e perda por caminho; conexões, modelos e hitboxes nas seis direções, incluindo pilhas verticais.
- [x] Introduzir Trefiladora com acionamento manual ou FE e fios de cobre/ouro (4 por chapa).
- [x] Introduzir forja térmica com fole e pré-aquecimento para conformação/prensa.
- [x] Introduzir transdutor piezoelétrico e relé de carga por limiares de acumulador.
- [x] Criar tubos pneumáticos com animação de pacotes, ejetor manual/FE e classificador gravitacional.
- [x] Criar dutos hidráulicos nativos NeoForge, bomba peristáltica manual/FE e cuba de decantação 8.000 mB (com suporte a Pó de Enxofre, Lápis-Lazúli e Sal Gema).
- [x] Bomba com sucção traseira, saída pressurizada, perda de escorva por entrada de ar e duto refratário para lava.
- [ ] Criar fluido registrado de eletrólito refinado e integrar como insumo líquido ao Acumulador sem invalidar receitas anteriores.
- [ ] Validar redes energéticas e novas máquinas de processamento em mundo survival e servidor dedicado.

## Química e materiais
- [x] Primeiros reagentes e processos químicos aplicados (Ácido Clorídrico Diluído por receita abstrata de gameplay, Fluxo de Fluorita, Fertilizante Fosfatado e Tijolo Refratário de Grafite).
- [ ] Reações e processos químicos de múltiplas etapas (lixiviação ácida avançada e eletrólise).
- [ ] Separação, purificação e análise de substâncias.
- [ ] Propriedades físicas e químicas com unidades e escalas definidas.
- [ ] Síntese e materiais industriais avançados.

## Caracterização avançada, matéria e energia nuclear

- [x] Caracterização piloto de quartzo em três níveis com histórico individual e blueprint material versionado. O contrato do Banco Atômico cobre o balanço de elementos para matérias-primas. O Computador Quântico consulta os documentos instalados e encaminha pedidos ao banco. Veja [caracterização e blueprints](docs/MATERIAL_BLUEPRINTS.md).

- [ ] Análise de composição dos materiais.
- [ ] Extração e processamento de elementos.
- [ ] Isótopos e separação isotópica.
- [ ] Fissão e sistemas de segurança.
- [ ] Fusão e tecnologias de plasma.
- [ ] Balanceamento de resíduos, calor e riscos.

## Automação e controle digital
- [ ] Redes de controle e automação.
- [ ] Computadores industriais e IA hierárquica.
- [ ] Núcleo de computação quântica.
- [ ] Estabilização, entrelaçamento e aplicações ficcionais.

## Sistemas dimensionais
- [ ] Caracterizar recursos e fenômenos por dimensão.
- [ ] Sistemas de coleta atmosférica e energética específicos por dimensão.
- [ ] Reator de energia de End Crystal com cristal preservado.
- [ ] Investigar fenômenos do Nether, End e futuras dimensões.
- [ ] Tecnologias de alto nível e riscos dimensionais.

## Integração da Engenharia — Fase B

- [x] Projetos como tela inicial dos dois tiers. Mapa consultivo da cadeia hidráulica/elétrica, observações empíricas e documentos do inventário.
- [x] Diagnósticos de geração no simulador para projetos sem serraria.
- [x] Restaurar o ícone do Britador de Mandíbulas em interfaces de item e receitas do JEI.
- [x] B2.1: corrigir bomba e armazenamento, incluir a rota de trefilagem, enquadrar cadeias e consultar receitas exibíveis do servidor.
- [x] Grafo navegável com relações tipadas, filtros e cadeias de geração, vapor, redução e produção.
- [ ] Completar o catálogo e ampliar a descoberta de receitas de datapacks, a inspeção por equipamento, as condições ambientais e os adaptadores de logística.

## Bancada de Engenharia — Fase B1

- [x] Formato versionado, catálogo de registros e projetos persistentes compartilhados entre os dois tiers.
- [x] Editor por camadas, viewport 3D, planta física e primeiros circuitos mecânicos, elétricos e de transporte.
- [x] Tema de caderno artesanal na Bancada de Engenharia Mecânica.
- [x] Tema visual do tablet do Códice na Estação de Engenharia Industrial.
- [x] Redimensionamento da área horizontal de projetos, pan pelo fundo da tela e projeção visível com a planta correspondente na mão.
- [x] Água e lava posicionáveis, acionamento hidráulico por células de água e contato termoelétrico virtual.
- [x] Guia de construção com projeção orientável de plantas físicas.
- [ ] Instrumentos de diagnóstico por máquina e ampliação da simulação. Veja a [arquitetura e os limites atuais](docs/ENGINEERING_B1.md).

## Critérios para avançar de fase

Uma fase não deve avançar apenas porque os blocos existem. Os sistemas centrais precisam:
- funcionar em single-player e servidor dedicado;
- validar operações no servidor;
- persistir dados corretamente;
- ter receitas, custos e feedback compreensíveis;
- ser testáveis sem depender de comandos administrativos.


- [ ] Validar Interruptor Elétrico Industrial (`industrial_circuit_switch`) em servidor e cliente: manual, redstone, rotação, circuito aberto/fechado, rota alternativa, limites de transferência e persistência. Validar orçamento agregado de baterias (48/256 FE/t).


- [ ] Validar Caixa de Transmissão Compacta em todas as orientações, transmissão 1:1, perdas, divisão de carga e persistência. Validar também esteira logística: transporte, reversão, bloqueio, conservação e persistência.

- [ ] Validar gerenciamento térmico: dissipadores, ventilador pago, inventário persistente, refrigeração em biomas frios/quentes, gráficos, renderização e QA cliente/servidor.
- [ ] Evolução térmica: trocadores de calor, circuito líquido e criogenia; calor de fontes finitas e rede térmica compartilhada.
- [x] Exibir os requisitos de cada capítulo do Códice e reduzir os custos da bomba peristáltica (1 FE/t) e da serraria elétrica (3 FE/t).
- [x] Introduzir transporte de vapor com dutos independentes, pressão e ramificações, documentado no Códice.
- [ ] Validar conversão energética: gerador eletromagnético, motor elétrico, caldeira, motor a vapor e gerador termoelétrico; verificar requisitos físicos, conservação, portas, persistência, modelos e uso em survival.
- [x] Implementar a cadeia de **Biocombustível** com sobras da lavoura e da Serraria Elétrica, visores de nível, duto de vidro e geração por cabo de cobre.
- [x] Integrar painéis, controle de pausa, receitas do JEI e inspeção das portas da cuba e do gerador. Validar o saldo de água, combustível e FE desde a bomba até o acumulador.
- [x] Mostrar o fluxo nos roletes da bomba, a reserva no ponteiro do acumulador, a abertura do relé e os pulsos do transdutor em [modelos editáveis de 64 × 64](docs/OFICINA_BIOCOMBUSTIVEL.md).
- [x] Fechar o ciclo da lavoura com a **Colheitadeira Mecânica** no eixo da Turbina Eólica, incluindo a volta do resíduo como adubo.
- [x] Implementar a **usina hidrelétrica** com [represa medida, queda, comporta e bombeamento](docs/HIDRELETRICA.md).
- [x] Implementar o **Cabo de Alta Tensão**, a **Bateria de Alta Tensão**, a **Bomba de Enchimento** e a [escala de energia das grandes usinas](docs/HIDRELETRICA.md#escala-de-energia).
- [x] Implementar a [Usina Geotérmica do Nether](docs/DO_GRAO_AS_ESTRELAS.md#usina-geotérmica-do-nether) e o envio de energia entre dimensões para uma bateria da base.
- [x] Ligar a **Mineradora Profunda**, a **Câmara Hidropônica** e o **Reprocessador de Escória** aos tubos e cabos, e a água da Mineradora, da Câmara e da **Torre de Resfriamento** aos canos. Falta criar os modelos próprios e documentar as máquinas no Códice.
- [x] Implementar **Gerador a Combustão (`combustion_generator`)**: queima combustíveis sólidos (12 FE/t), aceita lava em tanque interno de 4.000 mB via balde ou duto refratário (16 FE/t, 1 mB/2t), co-combustão dupla (24 FE/t), buffer de 2.400 FE / 32 FE/t, pausa automática quando cheio, modelo 3D da industrial (`.bbmodel` + JSON apagado/aceso), HUD QUI completa, receita, Códice, `TechnologyCatalog` e QA in-game em cliente isolado.

- [x] Correção local dos registros ausentes das máquinas industriais, esteira, caixa de engrenagens e chave de circuito; build novamente funcional.

- [x] Gearbox compacta com carcaça aberta, engrenagens animadas pelo QKS, três configurações de eixos e diagnóstico nos óculos.


## Engenharia Pessoal

- [x] Adicionar ferramentas pessoais de mineração, apoio à exploração, agricultura, armazenamento e fabricação sem novos bloqueios de pesquisa.
- [ ] Avaliar o balanceamento em survival prolongado e em multiplayer com jogadores reais.
- [ ] Migrar os bloqueios das máquinas antigas conforme a [Epic 72](https://github.com/Vizinho-hn/Quantum-Industries/issues/72).

- [x] Refinar equipamentos pessoais com prévias, controles ao vestir, recarga pelo Tambor de Mola e proteção adicional na derrubada e retração.

- [x] Refinar os modelos da Serra Portátil e do Capacete de Mineração e sincronizar seus estados visuais.

- [x] Integrar os dois pistões animados ao Gerador a Combustão de um bloco e manter o visor de lava sincronizado com o tanque.
