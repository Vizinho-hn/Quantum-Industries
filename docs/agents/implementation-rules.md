# Regras de implementação

> Movido de `AGENTS.md`.

- [Traje Quântico](../DO_GRAO_AS_ESTRELAS.md#do-bracelete-ao-traje-quântico). Um retorno entre dimensões pode substituir a Block Entity da base. Confira o vínculo na instância atual e só debite o resgate após confirmar a chegada. O teste com jogador conectado é `-PproductionPreview=phase`.

- Nos painéis da oficina, sincronize os slots ocultos com `hideMachineSlots`. Valide Shift + clique com a aba aberta no cliente e no servidor. Os projetos, pivôs, visores e cenários de teste da cadeia de biocombustível estão em [Oficina de biocombustível](../OFICINA_BIOCOMBUSTIVEL.md).

- Em testes da Fornalha Elétrica, meça o débito de cada bobina na reserva interna antes e depois do tick. A recarga por cabo tem limite próprio e pode alimentar vários ticks. Confira também o saldo em `tools/verify-cables.sh`.
- Em telas de contêiner com campos de texto, respeite o foco antes de tratar o atalho configurável de inventário. Valide que a tecla digita no campo e continua fechando a tela fora dele.

- Para interfaces artesanais inspiradas no caderno de pesquisas do Tier 1, reutilize a paleta, a moldura e a encadernação de `ResearchTheme`.
- Para as telas com identidade do tablet do Códice, reutilize as texturas e os controles de `CodexTheme`.
- Na Estação de Engenharia, diferencie a área de desenho na tela das dimensões persistentes do projeto. Teste o arraste no fundo visível fora da grade projetada e o redimensionamento com blocos na borda.
- Cadastre nós e relações industriais em `TechnologyCatalog` e valide os IDs e capítulos no teste dedicado de engenharia. A visualização não deve deduzir compatibilidade física por nomes. Distinga carga e descarga e verifique as portas no código da máquina. Para exibir receitas do servidor, limite a resposta e consulte o RecipeManager atual sob demanda.
- As estações de engenharia abrem em Projetos. Preserve o arquivo científico em Documentos, os IDs dos dois blocos e o caráter consultivo do mapa tecnológico. Use relações físicas, não pré-requisitos de pesquisa, ao adicionar tecnologias.
- Blueprints materiais mantêm esquema versionado, proporções atômicas inteiras e registros individuais separados das plantas de instalações. Veja `docs/MATERIAL_BLUEPRINTS.md`.
- Projetos de engenharia usam coordenadas locais, IDs de registro e propriedades serializadas. Preserve os limites e a autorização de leitura e escrita do servidor. Veja [Fase B1](../ENGINEERING_B1.md).
- Simulação da bancada: use o solver QKS, receitas e limites reais com células e estoques virtuais. Os renderizadores devem receber snapshots sem Block Entities do mundo. Mantenha tokens de plantas fora das respostas de edição.
- Prospecção mineral: grave as posições naturais no attachment do próprio chunk durante a geração e retire posições quando o minério for substituído. A bússola consulta apenas chunks carregados e sincroniza somente direção aproximada e intensidade. Veja [prospecção mineral](../MINERAL_PROSPECTING.md).
- Serraria Elétrica: reutiliza `MechanicalProcesses` para espécies/variantes. Reserve espaço para 8 tábuas e 1 polpa antes do débito de FE no bloco e em `EngineeringSimulation`. Confira a paridade em `HydraulicSawmillParity`. Menu expõe o `SimpleContainer` real (0–3 entrada, 4–7 saída). Preserve progresso/receita/slot reservado durante NBT load; callbacks de alteração do inventário não devem invalidar a reserva enquanto o próprio save está sendo restaurado. O limite de recebimento FE é acumulado por tick, não por chamada.

- No Moinho de Pedra, use a [referência aprovada](../../design/concept-art/stone_mill-full.jpg) e o [modelo editável](../../design/mechanical/stone_mill.bbmodel). Confira a folga da mó superior (`runner`) contra a manivela e o encaixe traseiro e alinhe os itens de `MachineWorkpieceRenderer` ao funil e ao bico.
- Serraria Mecânica: preserve o UUID persistido `automation_operator`. `canInsertAutomated` valida apenas receita e estoque, sem exigir pesquisa; extraia somente `output`. O HUD usa os estoques e estados do update tag do servidor.
- Na Serraria Mecânica, mantenha o leito nas bordas em Y=12 para a esteira plana e o pivô comum da lâmina e do eixo em Y=8. Renderize a madeira com os estoques e o progresso sincronizados pelo servidor. Veja a [referência histórica da oficina mecânica](../ERA1_MECHANICAL.md#linha-de-esteiras).
- A autorização persistente dos processadores e a reivindicação de trabalho cinético por tick são descritas em `docs/ERA2_STABILIZATION.md`; preservar recuperação de itens legados, reautorização e registros científicos individuais.
- Cabos de cobre são condutores sem buffer FE: `energy()` legado representa fluxo. Não some esse valor como reserva; os snapshots de cabos separam reserva/capacidade dos equipamentos conectados (`load`/`capacity`) de fluxo/limite local (`localCapacity`/`localLoad`).
- Inspeção hidráulica: `hydraulicContributions()` reutiliza as amostras em cache das rodas, em unidades locais de acionamento QKS após normalização/saturação. Use o protocolo detalhado sob demanda; preserve o codec básico de `InspectionSnapshot`. Veja `docs/HYDRAULIC_INSPECTION.md`.
- Transporte para fundidoras: use `canInsertIngredient` para consultar capacidade sem mutação; nunca simule inserção alterando inventários. A busca dos tubos é limitada e respeita lados e chunks carregados. A devolução de excedentes só usa um inventário na origem de uma conexão Puxar.
- Máquinas novas com itens implementam `ProductionPort`, que `ItemRouting` já atende, e registram suas portas em `ModFluidCapabilities`. Use `MachineEnergyPort` para o limite de FE por tick e `WaterInlet` para tanques só de entrada. O cenário `ecosystem` de `tools/verify-expansion.sh` cobre Mineradora Profunda, Câmara Hidropônica, Reprocessador de Escória, Torre de Resfriamento e o nitrogênio da entrada criogênica.
- Interfaces de processamento: `MachineProcessingMenu` compartilha os slots reais das Block Entities da Fundidora Elétrica e do Britador. Fechar uma tela deve manter entradas, saída e progresso na máquina. Em MC 26.1.2, o desenho dessas telas usa `extractContents(GuiGraphicsExtractor, int, int, float)`; confira o padrão em `MachineProcessingScreen` antes de usar assinaturas de versões antigas.
- Conexões: `ConnectionMode.AUTO` é o identificador persistido do modo exibido como **Entrada e saída**. Ele permite tráfego nos dois sentidos e participa do ciclo da chave. Preserve o valor salvo e as permissões ao alterar nomes ou incluir novos modos.
- Faça a **menor alteração correta** para atender à solicitação. Evite refatorações oportunistas, dependências novas e mudanças de versão.
- Preserve a separação cliente/servidor: o **servidor é autoridade** sobre inventários, custos, descobertas, pesquisas, permissões e desbloqueios.
- Mantenha descobertas e pesquisas persistentes **por jogador**. Compartilhar máquina não deve misturar progresso individual.
- Nunca confie em pacotes ou ações do cliente como prova de conclusão de pesquisa. Valide requisitos e operações no servidor.
- No terminal do Quantum, preserve a receita escolhida na prévia, nos replanejamentos e na fila salva. Valide a escolha no servidor e teste a tela com `-PproductionPreview=routes`. Veja [Fabricação pelo terminal](../DO_GRAO_AS_ESTRELAS.md#fabricar-pelo-terminal).
- Para a difração e a integração com o Banco Atômico, use `material_analyzer` (PlantBlockEntity). A montagem e os custos estão em [Banco integrado](../DO_GRAO_AS_ESTRELAS.md#banco-integrado).
- A Bancada de Ensaio Empírico (`empirical_assay_bench`) é a versão legada do Analisador de Materiais ainda presente nesta build. Preserve seus IDs e dados de saves até definir e executar uma migração. Não use o fluxo antigo de quatro métodos e 52 descobertas como especificação da remodelação planejada do Analisador de Materiais para a Era 3. Preserve a integridade dos itens e dos dados durante a transição.
- Ao definir componentes no resultado de uma receita da FoundationRecipe, use ItemStackTemplate com DataComponentPatch. A desserialização da receita pode ocorrer antes de os componentes padrão do item estarem disponíveis.
- Novos requisitos científicos afetam pesquisas futuras. Preserve estudos já concluídos e use WorldResearchData.canLearn/learn em todos os caminhos normais.
- Nomes de classes e métodos em inglês, seguindo convenções Java. Evite comentários redundantes e abstrações prematuras.
- Para blocos desenhados por um renderer de Block Entity, confira se o JSON de item aponta para geometria própria. O modelo vazio do bloco pode deixar o ícone invisível no inventário e no JEI.
- Ao mudar itens, blocos ou interfaces, confira registros, recursos, modelos, traduções PT-BR/EN-US e receitas pertinentes.
- Não inclua credenciais, arquivos locais, caches Gradle, mundos de teste ou saídas de build no commit.
- Não altere licença nem redistribua assets de terceiros sem autorização.
- Quando uma mudança alterar o comportamento do mod ou o estado do projeto, atualize as seções pertinentes do README.md e/ou ROADMAP.md no mesmo PR. Não altere documentos que não foram afetados.

- Na linha do Quantum, confira a receita escolhida pela própria máquina e valide o estoque físico antes de despachar. Para distinguir drops externos de produtos da oficina, compare os saldos por etapa do [teste da Estrela ATM](../DO_GRAO_AS_ESTRELAS.md#teste-da-estrela-atm).
