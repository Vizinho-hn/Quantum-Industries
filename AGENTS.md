# AGENTS.md — Quantum Industries

Instruções para agentes de programação (incluindo Codex). Este arquivo complementa `CONTRIBUTING.md`; em caso de conflito, preserve as regras de contribuição e peça esclarecimento.

## Contexto confirmado
- Mod **Quantum Industries**: ciência, investigação, pesquisa individual e progressão industrial.
- Minecraft **26.1.2**, NeoForge **26.1.2.125**, **Java 25**, Gradle Wrapper **9.2.1**.
- Mod ID: `quantumindustries`; grupo: `br.com.quantumindustries`.
- Fontes Java principais em `src/main/java`, fontes específicas de cliente também em `src/client/java` (configuradas em `build.gradle`).
- Recursos em `src/main/resources` e `src/generated/resources`.
- Consulte `README.md` e `ROADMAP.md` para o estado atual do jogo e `docs/design/bancada-de-ensaio/README.md` para a implementação legada da Bancada de Ensaio.
- A progressão de produção ocorre por materiais, componentes, processos e infraestrutura. Pesquisa e ciência são opcionais para fabricar e operar máquinas. Veja o [sistema de pesquisa](docs/RESEARCH_SYSTEM.md).
- Identificadores de estações: `scientific_analyzer_tier_1` é a Bancada de Engenharia Mecânica; `scientific_analyzer` é a Estação de Engenharia Industrial. Ambas abrem em Projetos e guardam a ciência em Documentos. O Códice abre normalmente com filtros legados; somente a Bancada de Engenharia Mecânica limita a lista de estudos a `era <= 1`. `empirical_assay_bench` é a Bancada de Ensaio legada e a versão antiga do Analisador de Materiais, não um segundo equipamento.
- O piloto de caracterização de quartzo é separado da futura remodelação do Analisador de Materiais: MK1 existe nas duas estações; MK2 e MK3, na Industrial. MK3 e a emissão de Blueprint exigem `atomic_characterization`.

## Architecture navigation (Graphify)
- When the Graphify CLI is available, query the shared map with `graphify query "<specific question>" --graph graphify-out/graph.json`; also consult `graphify-out/GRAPH_REPORT.md`.
- If the CLI is unavailable, inspect the report and graph JSON as navigation aids, then verify the relevant source files.
- The map covers `src`; paths in query results are relative to `src/`. The 126 image assets were excluded from semantic extraction.
- Treat graph links, clusters, and hubs as navigation clues, not authority. Verify relevant conclusions in source; the report records dangling edges, self-loops, collapsed relationships, and incomplete semantic token accounting.

## Antes de alterar código
0. Leia este `AGENTS.md` antes de cada tarefa de alteração. Ao confirmar um aprendizado novo e reutilizável sobre o projeto, registre aqui uma orientação curta ou um link para a documentação específica. Preserve o conteúdo dos colaboradores e evite hipóteses, logs de sessão e instruções duplicadas.
1. Leia somente os arquivos relevantes à tarefa; comece por `README.md`, `CONTRIBUTING.md`, `ROADMAP.md` e a documentação específica quando necessário. Não varra o repositório inteiro sem motivo.
2. Verifique o estado do Git (`git status --short`) e preserve alterações de outras pessoas. Não sobrescreva trabalho alheio.
3. Identifique a implementação real antes de criar classes, pacotes ou abstrações. `docs/ARCHITECTURE.md` descreve também módulos **conceituais**, não necessariamente existentes.
4. Para APIs NeoForge/Minecraft, confira assinaturas na versão instalada, nas dependências ou na documentação correspondente; não invente métodos nem use exemplos de versões incompatíveis.
5. Para trabalho compartilhado, confirme a tarefa com a equipe e use uma branch `feat/*`, `fix/*` ou `docs/*`. Abra PR; não faça push direto na `main` sem autorização explícita.

## Regras de implementação

- [Montagem das megaestruturas](docs/DO_GRAO_AS_ESTRELAS.md#montagem-das-megaestruturas). Mantenha o corte da maquete no cliente. `Facility.layer()` dirige o projetor e a equipe no servidor. Reutilize a leitura da planta por tick em vez de percorrê-la a cada quadro. Se um novo parâmetro mudar a geometria, invalide a planta com `invalidatePlan()` antes de ler o andar. Confira o [visor offline](docs/DO_GRAO_AS_ESTRELAS.md#planejamento-fora-do-jogo) com a cena `blueprints`. Na maquete, calcule o recorte com os limites da interface. O destino de renderização já aplica a escala gráfica. Verifique a seleção com zoom nas duas resoluções da cena.
- [Traje Quântico](docs/DO_GRAO_AS_ESTRELAS.md#do-bracelete-ao-traje-quântico). Um retorno entre dimensões pode substituir a Block Entity da base. Confira o vínculo na instância atual e só debite o resgate após confirmar a chegada. O teste com jogador conectado é `-PproductionPreview=phase`.

- Nos painéis da oficina, sincronize os slots ocultos com `hideMachineSlots`. Valide Shift + clique com a aba aberta no cliente e no servidor. Os projetos, pivôs, visores e cenários de teste da cadeia de biocombustível estão em [Oficina de biocombustível](docs/OFICINA_BIOCOMBUSTIVEL.md).

- Em testes da Fornalha Elétrica, meça o débito de cada bobina na reserva interna antes e depois do tick. A recarga por cabo tem limite próprio e pode alimentar vários ticks. Confira também o saldo em `tools/verify-cables.sh`.
- Em telas de contêiner com campos de texto, respeite o foco antes de tratar o atalho configurável de inventário. Valide que a tecla digita no campo e continua fechando a tela fora dele.

- Para interfaces artesanais inspiradas no caderno de pesquisas do Tier 1, reutilize a paleta, a moldura e a encadernação de `ResearchTheme`.
- Para as telas com identidade do tablet do Códice, reutilize as texturas e os controles de `CodexTheme`.
- Na Estação de Engenharia, diferencie a área de desenho na tela das dimensões persistentes do projeto. Teste o arraste no fundo visível fora da grade projetada e o redimensionamento com blocos na borda.
- Cadastre nós e relações industriais em `TechnologyCatalog` e valide os IDs e capítulos no teste dedicado de engenharia. A visualização não deve deduzir compatibilidade física por nomes. Distinga carga e descarga e verifique as portas no código da máquina. Para exibir receitas do servidor, limite a resposta e consulte o RecipeManager atual sob demanda.
- As estações de engenharia abrem em Projetos. Preserve o arquivo científico em Documentos, os IDs dos dois blocos e o caráter consultivo do mapa tecnológico. Use relações físicas, não pré-requisitos de pesquisa, ao adicionar tecnologias.
- Blueprints materiais mantêm esquema versionado, proporções atômicas inteiras e registros individuais separados das plantas de instalações. Veja `docs/MATERIAL_BLUEPRINTS.md`.
- Projetos de engenharia usam coordenadas locais, IDs de registro e propriedades serializadas. Preserve os limites e a autorização de leitura e escrita do servidor. Veja [Fase B1](docs/ENGINEERING_B1.md).
- Simulação da bancada: use o solver QKS, receitas e limites reais com células e estoques virtuais. Os renderizadores devem receber snapshots sem Block Entities do mundo. Mantenha tokens de plantas fora das respostas de edição.
- Prospecção mineral: grave as posições naturais no attachment do próprio chunk durante a geração e retire posições quando o minério for substituído. A bússola consulta apenas chunks carregados e sincroniza somente direção aproximada e intensidade. Veja [prospecção mineral](docs/MINERAL_PROSPECTING.md).
- Serraria Elétrica: reutiliza `MechanicalProcesses` para espécies/variantes. Reserve espaço para 8 tábuas e 1 polpa antes do débito de FE no bloco e em `EngineeringSimulation`. Confira a paridade em `HydraulicSawmillParity`. Menu expõe o `SimpleContainer` real (0–3 entrada, 4–7 saída). Preserve progresso/receita/slot reservado durante NBT load; callbacks de alteração do inventário não devem invalidar a reserva enquanto o próprio save está sendo restaurado. O limite de recebimento FE é acumulado por tick, não por chamada.

- Serraria Mecânica: preserve o UUID persistido `automation_operator`. `canInsertAutomated` valida apenas receita e estoque, sem exigir pesquisa; extraia somente `output`. O HUD usa os estoques e estados do update tag do servidor.
- Na Serraria Mecânica, mantenha o leito nas bordas em Y=12 para a esteira plana e o pivô comum da lâmina e do eixo em Y=8. Renderize a madeira com os estoques e o progresso sincronizados pelo servidor. Veja a [referência histórica da oficina mecânica](docs/ERA1_MECHANICAL.md#linha-de-esteiras).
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
- No terminal do Quantum, preserve a receita escolhida na prévia, nos replanejamentos e na fila salva. Valide a escolha no servidor e teste a tela com `-PproductionPreview=routes`. Veja [Fabricação pelo terminal](docs/DO_GRAO_AS_ESTRELAS.md#fabricar-pelo-terminal).
- Para a difração e a integração com o Banco Atômico, use `material_analyzer` (PlantBlockEntity). A montagem e os custos estão em [Banco integrado](docs/DO_GRAO_AS_ESTRELAS.md#banco-integrado).
- A Bancada de Ensaio Empírico (`empirical_assay_bench`) é a versão legada do Analisador de Materiais ainda presente nesta build. Preserve seus IDs e dados de saves até definir e executar uma migração. Não use o fluxo antigo de quatro métodos e 52 descobertas como especificação da remodelação planejada do Analisador de Materiais para a Era 3. Preserve a integridade dos itens e dos dados durante a transição.
- Ao definir componentes no resultado de uma receita da FoundationRecipe, use ItemStackTemplate com DataComponentPatch. A desserialização da receita pode ocorrer antes de os componentes padrão do item estarem disponíveis.
- Novos requisitos científicos afetam pesquisas futuras. Preserve estudos já concluídos e use WorldResearchData.canLearn/learn em todos os caminhos normais.
- Nomes de classes e métodos em inglês, seguindo convenções Java. Evite comentários redundantes e abstrações prematuras.
- Para blocos desenhados por um renderer de Block Entity, confira se o JSON de item aponta para geometria própria. O modelo vazio do bloco pode deixar o ícone invisível no inventário e no JEI.
- Ao mudar itens, blocos ou interfaces, confira registros, recursos, modelos, traduções PT-BR/EN-US e receitas pertinentes.
- Não inclua credenciais, arquivos locais, caches Gradle, mundos de teste ou saídas de build no commit.
- Não altere licença nem redistribua assets de terceiros sem autorização.
- Quando uma mudança alterar o comportamento do mod ou o estado do projeto, atualize as seções pertinentes do README.md e/ou ROADMAP.md no mesmo PR. Não altere documentos que não foram afetados.

- Na linha do Quantum, confira a receita escolhida pela própria máquina e valide o estoque físico antes de despachar. Para distinguir drops externos de produtos da oficina, compare os saldos por etapa do [teste da Estrela ATM](docs/DO_GRAO_AS_ESTRELAS.md#teste-da-estrela-atm).

## Referências técnicas entre mods — obrigatório para qualquer subsistema
- **Antes de implementar ou refatorar cabos, tubos, energia, fluidos, itens, máquinas, mecânica, redes, armazenamento, autocrafting, pesquisas, GUIs, renderização, performance ou multiplayer**, consulte a área correspondente de **`docs/ENGINEERING_REFERENCE_ATLAS.md`**. Use `docs/MOD_REFERENCES.md` como índice das fontes Create, Oritech, AE2 e Mekanism.
- O atlas separa **fatos verificados nos códigos externos**, **implementação já existente no Quantum Industries**, **propostas de melhoria** e **testes pendentes**. Não trate sugestões como bugs confirmados ou como requisitos obrigatórios; não reproduza arquitetura, APIs, assets ou licenças de terceiros sem justificativa.
- Para conduítes, mantenha coerentes **topologia, permissões por face (`AUTO/PULL/PUSH/NONE`), transferência real e aparência**. Teste as seis direções, bifurcações, gargalos, múltiplas fontes/destinos, ciclos, save/reload e bordas de chunks.
- Para energia, fluidos e itens, preserve **conservação de recursos, limites por trecho/tick, atomicidade quando aplicável, inserção parcial e ausência de duplicação**. Respeite o contrato atual de cabos sem armazenamento, as transações de fluido e os pacotes físicos dos tubos pneumáticos.
- Para mecânica, não substituir o modelo de **UM** pelo sistema de RPM/stress do Create sem decisão de gameplay. Para redes digitais e autocrafting futuros, documente o design e valide um protótipo antes de criar frameworks genéricos.
- Verifique assinaturas nas dependências reais do projeto (**Minecraft 26.1.2 / NeoForge 26.1.2.125**); branches externos podem ser de outras versões. Execute testes de contrato e runtime pertinentes, e registre o que foi de fato validado.

## Quantum Kinetic System — PRs 1–3 (implementação)
- Para qualquer alteração de física de rotação, eixos, rodas-d'água, engrenagens ou renderer cinético, **consulte `docs/KINETIC_ENGINE_ARCHITECTURE.md`**.
- Para geometria de portas, altura dos eixos e encaixes de transmissão em qualquer máquina, siga `docs/MECHANICAL_CONNECTION_STANDARD.md`; a topologia QKS por si só não confirma alinhamento físico.
- O PR 1 integra `KineticDynamics` à rede mecânica via `KineticNetworkManager`, com dinâmica por componente, snapshots e sincronização de chunks. O PR 2 acrescenta engrenagens, volante, polias/correias e rodas 3×3/5×5; o PR 3 entrega telemetria dos óculos, capítulos opcionais de física no Códice e `tools/verify-qks.sh`. A aceitação dedicada do PR 3 passou com `bash tools/verify-qks.sh`: fases write/read, persistência após reinício e isolamento de classes nas duas JVMs. O preview cliente verificou o HUD normal, os diagnósticos com Shift e a paginação do Códice.
- O renderer mecânico nativo é `client/kinetic/QksBlockEntityRenderer`; `ClientKineticTracker.init()` deve instalar o sink antes da entrada no mundo. O diretório legado dos assets não implica dependência da API GeckoLib. O PR 1 foi verificado em preview do cliente e suítes de servidor, incluindo serraria/dínamo, sem API GeckoLib no subsistema mecânico. Preserve essas regressões em mudanças futuras; veja `docs/adr/0001-qks-native-renderer.md`.
- A suíte QKS é opt-in (`tests/qks.init.gradle`, `tests/qks-runtime/`), usa dois servidores reais sobre um mundo isolado e audita classes carregadas. Preserve os 14 campos originais de `InspectionSnapshot` antes dos 11 campos QKS; valide o codec com `RegistryFriendlyByteBuf` e registries reais.
- Não importar RPM/torque físico em SI como se as unidades UM já fossem N·m, não duplicar energia, não bloquear pesquisas por conteúdo opcional do livro, e não trocar modelos existentes por placeholders.

## Direção artística e produção de assets (obrigatório)
- **Leia `docs/ART_DIRECTION.md` antes de criar ou alterar itens, blocos, modelos 3D, texturas ou animações.** Siga a família visual artesanal/mecânica ou eletromecânica/industrial e consulte os guias históricos [ERA1](docs/ERA1_VISUAL_STYLE_GUIDE.md) e [ERA2](docs/ERA2_VISUAL_STYLE_GUIDE.md), respectivamente. `docs/MOD_REFERENCES.md` registra referências externas verificadas, mas não substitui as regras do projeto.
- Os guias ERA1/ERA2 conservam nomes históricos de organização visual, não etapas de progressão. **`wire_drawing_bench` permanece no guia da família eletromecânica/industrial.** Não deduza bloqueios de fabricação ou paletas para outros sistemas a partir desses nomes.
- Identidade visual: **Minecraft industrial detalhado**, com acabamento de alto nível, silhueta legível, pixel art nítida e detalhes mecânicos com propósito. Não simplifique por reflexo nem confunda complexidade com ruído, gradientes pintados, brilho futurista ou estética desconectada do Minecraft.
- Preserve materiais, rampas de cor, atlas e proporções da família visual correspondente. **A grade de 16 unidades por bloco não exige textura 16×16**: respeite os sprites 16×16/32×32 e atlas 128×128 já utilizados. Verifique UVs e todos os consumidores de atlas compartilhados antes de modificá-los.
- Antes de modelar, localize o asset existente, sua fonte `.bbmodel`, modelo JSON/`.geo.json`, textura, renderizador, blockstate, modelos de item, animações, bones, pivôs, orientação, colisões e conexões relevantes. Prefira **JSON vanilla para geometria estática** e **GeckoLib quando houver necessidade real de animação**, respeitando a implementação existente.
- Imagens conceituais geradas ou fornecidas servem como **referência artística**, não como geometria exata. Adapte proporções à grade voxel, faça vistas úteis e preserve encaixes, mecânica e leitura em escala de jogo. Não copie assets ou código de Create, Oritech, AE2, Mekanism ou outros terceiros.
- Pipeline: **inspeção → diagnóstico visual → proposta → protótipo único no Blockbench/MCP → integração → QA in-game → aprovação**. Reaproveite o harness e o `minecraft-live` descritos abaixo. Não confunda screenshot do Blockbench com validação no Minecraft; registre antes/depois quando possível e declare o que realmente foi testado.
- **Sem padronização em lote sem aprovação do piloto.** Preserve IDs, receitas, progressão, registros, animações e contratos de teste. Para cada mudança visual, relate arquivos alterados, decisões de design, verificações executadas e pendências.

## Fluxo reutilizável de modelagem e refinamento — Blockbench e Blender

Estas orientações consolidam os guias visuais e as correções disponíveis nas conversas do projeto. Uma proposta ainda em avaliação não constitui um novo padrão aprovado. Consulte o histórico acessível quando existir; não afirme lembrar conversas indisponíveis.

### 1. Interpretar a referência e definir o aceite
- Antes de modelar, anote três grupos: **obrigatório** (pedido explícito e características que identificam a referência aprovada), **adaptável** (perspectiva, iluminação, fundo e detalhes decorativos) e **contrato funcional** (portas, movimento, colisão e regras existentes). Não transforme decoração em funcionalidade por conta própria.
- Compare silhueta, proporção entre caixa e peças, aberturas, espessura dos reforços, projeção dos eixos e visibilidade do mecanismo. Repetir apenas os mesmos materiais não reproduz a composição aprovada. Se o usuário repetir a referência após uma entrega, identifique as diferenças concretas e corrija-as antes de propor outra interpretação.
- Uma referência conceitual pode ter perspectiva ou encaixes impossíveis. Explique a incompatibilidade e a adaptação mínima; peça esclarecimento quando a solução mudar uma característica obrigatória ou o comportamento. Não use essa ressalva para simplificar arbitrariamente a aparência pedida.

### 2. Confirmar medidas e contratos antes do detalhe
- Localize fonte editável, exports, atlas, variantes, renderer e animações reais. Registre dimensões em unidades do projeto (Minecraft: 16 unidades por bloco), limites permitidos, centros das portas, orientações, peças fixas/móveis, hierarquia, pivôs e eixos locais/de mundo.
- Faça primeiro um volume simples com os principais encaixes. Confira vistas frontal, lateral e superior; verifique o pivô com uma rotação de teste. Diferencie eixo de conexão, eixo excluído e orientação visual; não presuma que um campo chamado AXIS representa o eixo de rotação.
- Confirme que peças móveis cabem no percurso inteiro. Se houver saliências além do bloco, confira seleção, colisão, blocos vizinhos e conexões antes de aceitá-las. Não altere física, IDs, receitas ou progressão para acomodar uma mudança apenas visual.

### 3. Construir um piloto fiel ao estilo
- Siga a família visual confirmada e as paletas dos guias existentes. Prefira pixel art nítida, rampas controladas e detalhes com propósito. Reduza ruído gratuito e texturas fragmentadas; preserve volume, contraste entre materiais e complexidade útil.
- Priorize a silhueta e os elementos obrigatórios, depois mecanismos, materiais e acabamento. Não acrescente luzes, peças, materiais ou ornamentos sem justificativa no pedido ou no padrão aprovado.
- Confira se o próprio modelo mantém aberturas, partes vazadas e mecanismos legíveis. Tampas, mancais, cintas ou outras peças não devem ocultar justamente o detalhe aprovado. Corrija a geometria quando necessário, em vez de depender de um único ângulo favorável.

### 4. Validar nos editores e preservar fontes
- **Blockbench:** abra/reabra o .bbmodel, confirme formato de exportação e textura vinculada/embutida, grupos/bones, pivôs, UVs e escala. Inspecione todas as faces, cubos com dimensão nula, faces sobrepostas, peças flutuantes e limites do atlas. Execute check_model quando disponível e registre o resultado; corrija os problemas antes da aprovação técnica exigida pelo guia.
- **Blender, quando aplicável:** confirme unidades, orientação dos eixos, origem dos objetos, parentesco e escala de importação/exportação. Inspecione normais, faces duplicadas, UVs e materiais. Aplique transformações apenas quando compatíveis com o rig e o exportador; não destrua pivôs ou animações já funcionais. Teste um export pequeno e sua reimportação antes de detalhar ou converter todo o asset.
- Mantenha .bbmodel e/ou .blend editáveis, texturas e exports coerentes com a versão integrada. Materiais procedurais, modificadores e iluminação do Blender só podem ser usados no produto final se o formato/renderer os suportar ou se forem convertidos corretamente. Verifique o resultado exportado, não apenas o viewport.

### 5. Refinar por etapas verificáveis
- Trabalhe em um piloto por vez: **volumes/encaixes → mecanismo → materiais → animação → integração**. Confira ou mostre cada marco antes de expandir. Preserve o que já foi aprovado; uma correção localizada não autoriza redesenhar o conjunto ou aplicar o estilo a outros modelos.
- Ao receber uma correção, liste as diferenças observadas, mude a menor parte necessária e compare antes/depois em escala e ângulo equivalentes. Quando a causa de um erro se repete, diagnostique formato, orientação ou exportação antes de repetir builds, reinícios e ajustes de câmera.
- Prefira trabalho em segundo plano quando possível. Abra o aplicativo ou o jogo quando solicitado, usando um cenário isolado; preserve saves e trabalho aberto do usuário. Não faça merge ou publicação como consequência automática de uma aprovação visual local.

### 6. Conferir movimento e integração em contexto
- Teste início, execução, parada, retomada e limites do movimento: sentido, velocidade, hierarquia, colisões entre peças, encaixes e continuidade do loop. Partes que dependem de atividade precisam acompanhar o estado real; confirme a semântica de parada/inércia do sistema existente.
- No Minecraft, confira bloco colocado, item na mão/inventário, orientações aplicáveis e conexão com equipamentos vizinhos. Compare com um bloco vanilla para julgar escala; confirme seleção/colisão e encaixes durante o movimento, não apenas em repouso.
- Use captura próxima em três quartos, vistas auxiliares e uma vista na distância normal de jogo. Garanta luz suficiente e contraste; remova sobreposições da captura sem esconder defeitos. Use a mesma pose/estado na comparação antes/depois. Se houver animação, registre sequência ou vídeo além da imagem parada.
- Reutilize o renderer e os harnesses existentes. Escolha build, testes de recursos e runtime proporcionais ao que mudou; ampliar validação quando alterações afetarem renderização compartilhada, conexões ou comportamento. Não confunda compilar com validar aparência ou funcionamento.

### 7. Entregar evidências e manter a memória confiável
- Informe arquivos/fonte editável, mudanças observáveis, verificações executadas, evidências e pendências. Diferencie claramente: arquivo gerado, aberto no editor, exportado, compilado e observado dentro do jogo. Uma imagem conceitual ou render do Blender não comprova integração no Minecraft.
- Se Blockbench, Blender, MCP ou um teste não estiver disponível, declare a limitação e o que foi verificado por alternativa; não registre check_model sem executá-lo nem apresente pendência como aprovação. Não afirme fidelidade exata com base apenas na intenção.
- Após aprovação ou correção confirmada, registre aqui somente o aprendizado geral reutilizável, sem transformar dimensões, paletas ou soluções de um único modelo em regra universal. Preserve os guias e as instruções úteis já existentes.

- No Minecraft 26.1.2, o renderizador do jogador fornece um `PlayerModel` à extensão de armadura. Em `NanoSuitModel`, o conjunto completo usa os mapas de skin `eclipse_wide` e `eclipse_slim` no estado visual do avatar e na mão em primeira pessoa. As peças avulsas usam os atlas de equipamento. `SuitRelief` levanta as placas a partir de `eclipse_{wide,slim}_relief`, e `KnightOrnaments` prende a flor das costas e a crista às articulações. `SuitLook` escolhe as cores de água, calor e escudo pelo estado que `SuitAdaptation` e `NaniteSwarm` gravam no peitoral, conferido em `-PproductionPreview=adapt`. Regenere os PNGs com `java tools/NanoWeave.java`. Compare a silhueta em `-PproductionPreview=nano` com `tests/biofuel-preview.init.gradle` e confira `NANO_WALK` no log do servidor. A caminhada é testada também sem gravação. Use `-PcaptureFrames=true` apenas para capturar os quadros.
- As peças do escafandro, do traje de reator e do exoesqueleto são modelos 3D independentes. `tools/industrial-suits.py` gera as caixas em `suits/`, as texturas e os ícones, e `IndustrialSuitModel` os desenha. Edite o gerador e rode-o de novo, sem alterar os arquivos gerados. Confira com `-PsuitsPreview=true` em `tests/furnace-preview.init.gradle`.

## Verificação proporcional ao risco
- Em Linux headless, use [o perfil do Quantum](.agents/skills/quantum-neoforge/references/linux-headless.md) e `./tools/quantum-headless.sh`. O perfil separa os checks locais das etapas que exigem cliente gráfico e MCPs de desktop.
- Para conferir uma carga que passa entre peças móveis, siga `tests/MiningCycleCheck.java`. Projete a carga no referencial de cada peça usando os cubos compilados pelo QKS. Verifique o trajeto inteiro e o apoio na chegada. A [mina mecânica](docs/ERA1_MECHANICAL.md#mina-mecânica) usa esse teste na descarga da caçamba.
- Verificações da CI: `python3 -m unittest discover -s tests -p 'test_*.py' -v`, `bash ./gradlew --no-daemon verifyLegacyResearch`, `bash tools/verify-mechanical.sh` e `bash ./gradlew --no-daemon build` (requer JDK 25).
- Integração de bancada em servidor isolado: `./tools/verify-assay.sh`.
- Preview visual da bancada (Linux, Xvfb e cache configurados): `./tools/preview-assay.sh`.
- Execução manual: `./gradlew runClient`; servidor: `./gradlew runServer`.
- Comece com o teste mais específico. Execute verificações amplas quando o impacto justificar; testes de cliente/preview são mais caros e podem abrir processos gráficos.
- Nunca afirme que compilou, testou ou verificou visualmente se não executou o procedimento. Relate impedimentos de ambiente.

### Inspeção visual e QA in-game autônomo (MCP + Harness sem interação humana)
1. **`minecraft-live` MCP sem clique manual ("MCP Take Over"):**
   - `build.gradle` (`runs.client`) e `Jogar.sh` já passam `-Dmcp.remote_control=true` e `-Dmcp.background_input=true` (`MC_MCP_REMOTE_CONTROL=true`, `MC_MCP_BACKGROUND_INPUT=true`). Isso libera `enter_control_mode`, `screenshot`, `get_screen_buttons`, `enumerate_widgets`, `click_button_index`, `click` e `set_view_angle` na porta `19132` sem o usuário precisar clicar em *MCP Take Over* no menu de pausa.
   - **Limitações do bridge `minecraft-mcp-26.1.2-neoforge-v0.4.28.jar` no MC 26.1.2:** `execute_command`, `open_chat` e `press_key` falham por reflection (`performCommand` vs `performPrefixedCommand`), e `get_player_info` quebra o JSON em locale `pt_BR` por vírgula decimal (`String.format("%.1f")`).
2. **Harness autônomo de QA in-game (`tests/qa-preview.init.gradle`):**
   - Sobe o cliente NeoForge, entra direto no mundo isolado `build/qa-preview/saves/MachinesQA` (`--quickPlaySingleplayer MachinesQA`), instancia e testa as máquinas no servidor, move a câmera por estágios, captura screenshots nativas e fecha o cliente sozinho:
     ```bash
     ./gradlew --no-daemon --max-workers=2 --init-script tests/qa-preview.init.gradle runClient --console=plain > /tmp/quantum-qa-preview.log 2>&1
     ```
   - Fontes de QA ficam em `tests/qa-preview/br/com/quantumindustries/qa/MachinesQaSetup.java` e `MachinesQaClient.java` (fora do JAR de produção).
   - Saídas para inspeção direta pelo agente: `build/qa-preview/qa-report.txt`, screenshots em `build/qa-preview/screenshots/` (`01-machines-overview.png` a `06-mechanical-era1-closeup.png`) e log completo em `/tmp/quantum-qa-preview.log`.
3. **Blockbench MCP autônomo (`http://127.0.0.1:8787`):**
   - Se o Blockbench estiver fechado, inicie em background com `DISPLAY=:0 /mnt/dados/apps/blockbench/squashfs-root/AppRun` e aguarde ~4s para usar `get_status`, `new_project`, `import_texture`, `add_cubes`, `check_model`, `screenshot_views`, `save_project` e `export_model`.

## Economia de contexto e franquia do Codex
- Primeiro responda internamente: quais arquivos e invariantes a tarefa afeta? Abra apenas esses caminhos.
- Prefira buscas direcionadas (`rg` com caminho ou padrão específico) a dumps completos de código, logs e diretórios.
- Para logs extensos, capture o erro e algumas linhas de contexto, não milhares de linhas.
- Não repita `./gradlew build` nem previews completos sem alteração relevante ou hipótese nova.
- Divida mudanças grandes em etapas verificáveis. Peça esclarecimento se a solicitação mudar regras de gameplay, escopo ou arquitetura.
- Não gere documentação longa automaticamente; atualize apenas o documento pertinente.
- Se uma tentativa falhar repetidamente, pare, resuma a causa provável e proponha próximo diagnóstico em vez de repetir comandos.

## Formato da entrega ao colaborador
Responda de forma objetiva:
1. **O que mudou** e por quê.
2. **Arquivos alterados**.
3. **Testes executados**, resultados e limitações.
4. **Riscos/pendências** e eventual necessidade de revisão de design.

Não faça commits, push, merge, force-push nem mudanças destrutivas sem autorização explícita na tarefa. Sempre revise o diff antes de propor integração.

- Ao integrar mudanças em `ModBlocks`/`ModItems`, preserve os registros industriais e suas entidades, incluindo o interruptor no conjunto de blocos válidos de `COPPER_CABLE_ENTITY`, bem como os registros de conversão industrial, esteira, caixa de engrenagens e chave de circuito, com a chave declarada antes do tipo de Block Entity dos cabos que a inclui em seus blocos válidos. A suíte de contratos verifica essas declarações para prevenir regressões de merge.

- A gearbox usa AXIS como eixo excluído das conexões. Os três modelos visuais mantêm a caixa na vertical e adaptam apenas os mecanismos aos dois eixos permitidos; a textura dedicada é compact_gearbox.png.

- Transmissões com dois eixos podem usar uma única fase sincronizada do QKS. Aplique o sinal de cada porta ao grupo giratório em seu eixo de mundo. Separe o modelo estático da geometria móvel para evitar duplicação ou cintilação.

- Em transporte industrial, preserve os IDs de blocos e os dados de mundos existentes. Compartilhe a configuração por face, mas mantenha cada meio restrito aos próprios recursos e portas. Para vapor, confira a conservação somando os reservatórios, o que está nos dutos e os débitos dos motores em um teste com ramificação.
- Dutos de vidro exibem o volume armazenado e o fluxo confirmado pelo servidor. A sucção direta de uma fonte usa um estado visual transitório nas faces do trajeto, sem inserir líquido nos reservatórios dos trechos.

- Ao revisar capítulos de equipamentos, confira a grade de fabricação em `FoundationRecipe` e diferencie componentes de fabricação de blocos instaláveis. `FoundationRecipe.matches` compara a grade de fabricação; não o trate, por si só, como verificação de pesquisa. Se mudar custo em FE, use a mesma constante na máquina e na interface e revise as traduções e a documentação.

- Equipamentos pessoais usam receitas comuns e Códice consultivo. Preserve a validação do servidor por bloco e mantenha inventários portáteis vinculados à pilha que abriu o menu. Veja docs/PERSONAL_ENGINEERING.md.

- O cenário `radio` verifica os painéis nativos da oficina pelo Wi-Fi do Quantum. Em `RemotePanel`, revalide o vínculo e a identidade do equipamento a cada ação. Preserve os limites de distância do uso local. Para máquinas externas, compare o alcance a partir do núcleo. O cabo interno e a tomada obrigatória contam em `WorkshopNetwork.cables()` mesmo sem cabo externo. O cenário `radio` testa 16/17 e 64/65 blocos, devolução e prioridade do cabo. A suíte `terminal` confere o vínculo em duas JVMs. Veja a [linha de fabricação](docs/DO_GRAO_AS_ESTRELAS.md#teste-da-estrela-atm).
- No terminal do computador, cada ação passa por `ComputerMenu.execute`, que confere quantidade, origem e espaço antes de mover itens. `AtomicTable` deriva as fórmulas das receitas e nunca deixa o produto valer mais átomos que os ingredientes. Ao criar receitas, rode `bash tools/verify-expansion.sh terminal`, que verifica essa regra em todas elas. O cenário de cliente é `cascade`. `TerminalHand` aciona a tela por eventos reais de mouse e teclado.
- Ao alterar o planejamento de receitas, confira o consumo real no cenário `me_routes` com `-PwithAE2`. Use o saldo ME na prévia e no plano de execução. Só considere um item disponível para despacho após a extração e a entrada no estoque físico. Preserve o limite de montagem de cada pedido misto ao replanejar e salvar.
- Redes externas de itens passam por `TerminalLink`. Na tela, some com `available` ou `combined`, pois `stock` contém só o ME. O cenário `refined` com `-PwithRefinedStorage` testa o Refined Storage. Rode também com `-PwithAE2`.
- O Computador Quântico só aceita trabalho dentro da câmara. Em testes, monte-a com `Chamber` (servidor) ou `ChamberRig.at` (cliente) e espere `workAllowed()` antes de pedir.
- No enlace orbital, preserve o limite de quatro pedidos separado dos oito trabalhos em andamento. Valide o despertar temporário do End sem jogadores, o débito no setor e a recuperação dos trabalhos no cenário `orbital`.
- No [Regulador de Rotação](docs/DO_GRAO_AS_ESTRELAS.md#regulador-de-rotação), o trabalho extra do eixo é pago por `MachineBoosts.Channel.draw`. Máquinas novas devem usar `claimLoadWork` em vez de contar ticks. O cenário é `governor`, e `orbital` cobre o 8×.
- No terminal do traje, `SuitTerminal` revalida o vínculo a cada ação. Use `QuantumComputer.serves` só nos menus do computador e `canUse` onde a presença é obrigatória. Consulte blocos pelo mundo do computador, nunca pelo mundo do jogador. O cenário é `suit`.
- `ChunkKeeper` mantém carregados os chunks de consoles com `keepsLoaded`. Em testes, ler uma Block Entity a cada tick também segura o chunk. Confira com `isPositionEntityTicking` antes de ler.
- Valide a câmara do Computador Quântico em `Cabinet.permits` no servidor. O cenário `cabinet` mostra o refrigerador nos três tamanhos e `terminal` verifica o bloqueio sem vidro e os reforços ME.
- No modo Quantum ×16, `Commission.parallel` igual a zero identifica pedidos comuns e de saves antigos. Preserve o débito único de insumos, taxa e pulso por lote. Um grupo só reúne receitas diretas do pedido. O cenário `quantum` cobre recarga das duas pontas, cancelamento, quebra, falta de FE, saída cheia e 256 lotes.
- No terminal quântico, use a lista de pedidos do relatório de fabricação e o número de série para priorizar ou cancelar após rolagem. O limite de admissão depende da ligação orbital. A leitura de saves deve aceitar a capacidade máxima mesmo sem o vínculo.
- Em armazenamento digital, preserve a contagem no SSD ao ejetar, salvar e quebrar o rack. No terminal, some apenas nós de suprimento autorizados. Estoques vistos por leitores também usam `STORED`, mas são apenas para consulta.
- Na [linha sem rede ME](docs/DO_GRAO_AS_ESTRELAS.md#linha-de-fabricação-sem-rede-me), valide devoluções simultâneas com a prateleira cheia. Em `LineStock`, simule a capacidade do conjunto antes de liberar qualquer produto. O cenário `terminal` cobre recusas e divisão entre barris.
- No ensaio orbital da [Estrela ATM](docs/DO_GRAO_AS_ESTRELAS.md#teste-da-estrela-atm), use `-PlineRaw=true`. Confira a construção no servidor e no cliente com `StellarProgress.FINISHED`. Meça o uso remoto pelos débitos após a montagem e pelos trabalhos simultâneos. Canais disponíveis sozinhos não comprovam execução.
- Em cenários com upgrades virtuais, reserve margem entre a soma de `MachineBoosts.cost(tier)` e a alimentação do gabinete para os despachos. Confira o estado `MISSING` antes de registrar uma parada por falta de insumo. `POWER` indica falta de FE.
- Para indexar receitas de bancada de outros mods, consulte `GridSample.all` por versão do mapa de receitas. Valide `matches`, `assemble` e as sobras com os ingredientes reais no servidor. Uma grade vazia pode invalidar receitas que leem os componentes da entrada.
- Para medir fabricação com mods externos, use o [cenário `oritech`](docs/DO_GRAO_AS_ESTRELAS.md#teste-de-fabricação-com-o-oritech). Mantenha o dono da rede em modo de jogo com permissão de construção durante a medição. O modo espectador suspende a CPU virtual.
- Em `IndustrialController`, use `suspend` nas interrupções temporárias. `disconnect` retira a CPU do serviço do AE2, e as peças que voltam dos montadores deixam de chegar ao trabalho em andamento.
- No Computador Quântico, preserve a carga opcional do AE2 em `MeInterface` e nos mixins `@Pseudo`. Evite `setForcedChannelMode` para bônus transitórios, pois o AE2 salva essa configuração nos nós da rede. O AE2 reconstrói a lista de CPUs quando a topologia muda. Verifique a reinscrição das CPUs virtuais após essa mudança e valide os cenários com e sem o mod. Veja [terminal e cenário ME](docs/QUANTUM_UI_DESIGN_SYSTEM.md#terminal-do-computador-quântico).
- Para GUIs de máquinas, consulte docs/QUANTUM_UI_DESIGN_SYSTEM.md. Janelas novas partem de `VisorScreen`, e a paleta vem de `Stage`, conforme a era do capítulo no Códice. Capture o menu pelo uso normal do bloco e valide os valores exibidos contra débitos e estoques do servidor.
- Na HUD do Gerador Térmico, use telemetria real do servidor: entrada de calor, FE gerada/exportada, temperatura, reserva e histórico não são intercambiáveis. Métrica de recuperação térmica é FE gerada dividida pelo calor removido da câmara; não a rotule como eficiência total do combustível. Ao ampliar os canais do menu, confira a faixa de sincronização de `ContainerData` e valide o painel no cliente, não apenas por compilação.

- Para máquinas com ajuste, consulte [o padrão de eficiência](docs/EFFICIENCY_STANDARD.md). Compartilhe a mesma equação entre a produção e os gráficos do painel, do bloco e do Códice. O servidor deve aplicar incrementos ao valor que acabou de validar. Confira cliques consecutivos antes da próxima sincronização e distinga potencial de ritmo efetivo durante uma pausa.

- No alternador, `GeneratorModel.load` freia conforme a rotação. O freio precisa crescer acima de 60 RPM mesmo com a reserva cheia. Teste a mudança de carga com `tests/workshop-preview.init.gradle`.
- Ao refazer uma máquina elétrica, siga o [padrão aprovado na Fornalha](docs/ART_DIRECTION.md#padrão-das-máquinas-elétricas). O cenário `tests/furnace-preview.init.gradle` fotografa bloco, tela, óculos e bancada. `-PsmelterPreview=true` faz o mesmo com bloco, tela e óculos da Fundidora, `-PpressPreview=true` com os da Prensa, `-PsawmillPreview=true` com os da Serraria Elétrica, e `-PfurnacePanelOnly=true` pula o bloco. Use `-PfurnacePortsOnly`, `-PfurnaceBlockOnly`, `-PfurnacePanelOnly`, `-PfurnaceGogglesOnly` ou `-PfurnaceBenchOnly` para rodar só uma parte.
- Em máquinas `PortedMachine`, os modos salvos em `MachineFaces` mandam, e o blockstate só desenha os lados abertos. `setPlacedBy` fecha todos, e um bloco posto por comando ou de um mundo antigo fica aberto. Mude os lados por `MachineFaces.apply` ou `turn`, que atualizam cabos, capacidades e desenho.
- Nos óculos, `GogglesReadings` mostra no máximo duas linhas sem Shift e um cartão único com Shift. Veja [leitura no chão de fábrica](docs/QUANTUM_UI_DESIGN_SYSTEM.md#leitura-no-chão-de-fábrica).
- Para instrumentos dos óculos presos a uma máquina, siga `AlternatorDial`. A posição vem de `GameRenderer.projectPointToScreen` e fica limitada à área livre da tela. As setas de saída consultam `EnergyPorts` e `MachineFaces`. A reserva pode ficar em zero durante a entrega, por isso confira também `lastGenerated`. O cenário é `tests/goggles-preview.init.gradle`.
- Registre blocos por `ModBlocks.BLOCKS`. Ele marca todos como sólidos, pois a água corrente destrói blocos finos, como tubos e cabos. O cenário `farm` confere isso em todos os estados.
- Na [usina hidrelétrica](docs/HIDRELETRICA.md), só a tomada líder guarda o volume do lago. Leia e gaste a água por `reservoir()` e `draw`. A potência vem de `HydroModel`, usado também pelo painel. O cenário é `hydro`.
- Na [energia entre dimensões](docs/DO_GRAO_AS_ESTRELAS.md#energia-entre-dimensões), `HomeGrid` guarda a bateria de casa por jogador, e `ServiceHatch` envia só o que os cabos locais deixaram. O débito da saída é igual ao que a bateria aceitou. O cenário é `geothermal`, no servidor e no cliente.
- Metal apoiado dentro de uma máquina usa `MetalStock`: barras para lingotes, montes para pó e chapas, com a cor tirada do ícone do item. A cor da chapa vem do lingote, pois alguns modelos de chapa usam um atlas com vários materiais. Evite o ícone chapado em `submitItem` nas máquinas refeitas. Confira com `-PsmelterPreview=true -PfurnaceBlockOnly=true`.
- Máquina de dois blocos: siga `PeristalticPumpBlock`. A metade principal guarda os dados, a outra só repassa energia e leitura, e o giro pela chave move as duas. Blocos de mundos antigos ficam com `formed=false`. Em dutos, a pressão nunca volta para a face de onde veio (`pressureSide`). Os cenários estão em `tools/verify-connections.sh`.
- Máquina nova de vários blocos: implemente `MultiCell` (ou `Footprint`, para 3 × 3). Um bloco guarda a máquina e os outros usam `MachinePartBlockEntity`, que repassa energia e leitura. Leia a máquina por `machinePos`, nunca pela posição clicada. O cenário `hydro` cobre montagem, quebra e item único.
