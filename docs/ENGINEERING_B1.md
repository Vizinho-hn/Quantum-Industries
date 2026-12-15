# Bancada de Engenharia — Fase B1

## Mapa Tecnológico interativo — Fase B2

A estabilização B2.1 separa carga e descarga e indica a alimentação manual ou elétrica da bomba, com entrada traseira ou inferior e saída frontal. A cadeia de bobinas inclui a opção da Trefiladora a partir de chapa de cobre. As categorias das cadeias ficam no catálogo, em vez de depender da posição delas na lista.

Use **Contexto** para manter nós intermediários visíveis, **Limpar filtros** para voltar à visão geral dos resultados e **Centro** para enquadrar a cadeia. O painel de inspeção e a lista de cadeias rolam separadamente. O nível de aproximação mais baixo mostra ícones, com o nome completo no tooltip.

Clique em **Ver receita** para consultar a bancada ou o forno do RecipeManager do servidor. A consulta é por produto e limita a resposta a 12 receitas com exibição suportada. As alternativas de uma mesma entrada aparecem juntas. Use botão direito em **Ver receita** para abrir no JEI. Os processos de máquinas com catálogos próprios continuam disponíveis onde há integração específica. O mapa ainda não expande recursivamente todas as receitas e não audita automaticamente equipamentos sem capítulo no Códice.


As conexões de geração elétrica, vapor e redução são exemplos de instalações. O grafo diferencia movimento, eletricidade, itens, líquidos, gases, calor, conversão, fabricação, processamento e alternativas. O filtro de eras reúne categorias legadas do catálogo. A progressão industrial segue os recursos, componentes e condições de operação.

As cadeias de produção incluídas são tábuas de carvalho, farinha, bronze e bobina de cobre. O exemplo da serraria mecânica usa a receita ativa no servidor para carvalho. A fundição usa o catálogo metalúrgico e a serraria elétrica usa os limites da máquina. O mapa não enumera automaticamente todas as receitas de datapacks. Use o JEI para ver as opções disponíveis. Os nós informam quais máquinas têm adaptador virtual no simulador atual.

## Integração da Fase B

A integração parte da Fase A da [Issue #72](https://github.com/Vizinho-hn/Quantum-Industries/issues/72) e do editor validado no PR #85. A [Issue #25](https://github.com/Vizinho-hn/Quantum-Industries/issues/25) orienta a evolução dos instrumentos. As estações mostram os registros empíricos legados na aba Materiais. O [piloto de caracterização de quartzo](MATERIAL_BLUEPRINTS.md) está no arquivo científico.

A abertura direta reutiliza o editor e as Block Entities existentes. O servidor valida o acesso à estação e sincroniza as observações empíricas apenas com o próprio jogador. As relações do mapa descrevem conexões de uma instalação de exemplo. O manual continua no Códice e os relatórios existentes continuam no arquivo científico.

A instalação virtual atual cobre rodas-d’água, eixos, serraria mecânica, esteiras e estoques compatíveis, dínamo, gerador termoelétrico, barramento e conduíte elétrico, acumuladores e serraria elétrica. O catálogo permite planejar com outros blocos. A simulação de redes QTS de líquidos, gases e tubos pneumáticos, a catalogação dos equipamentos restantes, a inspeção detalhada por equipamento e os testes de desempenho e multiplayer com dois clientes ainda estão pendentes.

## Etapa 1 — Projetos compartilhados

Aponte para a Bancada de Engenharia Mecânica ou a Estação de Engenharia Industrial ao alcance e abra o chat. Os comandos funcionam em survival e respeitam as permissões normais do servidor.

    /quantum:engenharia novo 8 4 8 Oficina Hidráulica

Clique no ID exibido no chat para copiá-lo. Use o seguinte comando para inserir um bloco virtual orientado, substituindo ID pelo número copiado. As coordenadas são locais e começam em zero.

    /quantum:engenharia colocar ID 1 2 3 minecraft:oak_log[axis=x]
    /quantum:engenharia catalogo mechanical_sawmill
    /quantum:engenharia abrir ID

Abrir mostra o resumo e a lista de materiais, incluindo o estoque do jogador. O catálogo busca por ID e distingue blocos posicionáveis de recursos. As alterações são salvas automaticamente. Outros subcomandos são projetos, renomear ID NOME, remover ID X Y Z, copiar ID NOME e excluir ID confirmar.

Compartilhar ID JOGADOR concede leitura a um jogador online. Ele pode copiar o projeto para edição privada. Revogar ID JOGADOR remove a leitura na origem. As cópias existentes são independentes.

O servidor armazena projetos no Overworld com SavedData. Cada documento tem UUID, autor e formato versionado. A planta armazena IDs e propriedades de bloco em coordenadas locais. O documento é independente do tier e das máquinas no mundo. Blocos de mods removidos permanecem como IDs e são indicados na lista de materiais. Somente o autor escreve no original. Limites iniciais de 32 por eixo, 256 blocos, 16 leitores, 8 projetos por autor e 128 por mundo.

Os comandos continuam disponíveis para administrar e compartilhar projetos. Os dois blocos abrem a engenharia diretamente. **Documentos → Abrir arquivo científico** dá acesso à interface de estudos e relatórios anteriores.

## Editores e planta física

- A Bancada de Engenharia Mecânica usa a moldura de madeira, o pergaminho e a encadernação do caderno de pesquisas.
- A Estação de Engenharia Industrial usa os painéis chanfrados, a paleta escura e os destaques ciano do tablet do Códice.
- Interaja com a Bancada de Engenharia Mecânica ou com a Estação de Engenharia Industrial. A aba **Projetos** abre primeiro. Use **Novo** ou selecione um projeto existente. Use **+ Adicionar** para pesquisar itens posicionáveis pelo nome localizado ou pelo ID. Clique na grade para colocar o bloco virtual.
- Use as vistas superior, frontal e lateral e ajuste a camada com **−** e **+**. Use a roda para zoom e arraste com o botão central para deslocar a planta. Clicar com o botão direito cancela a ferramenta atual.
- A barra inferior traz remoção, giro, movimento, duplicação e histórico de até 32 operações na sessão. Limpar e excluir pedem um segundo clique. No 3D, clique na face superior para empilhar ou use **+** no seletor de camadas. Arraste o fundo fora da grade com o botão esquerdo para mover a câmera. O botão central gira a visão 3D. Use **Grade −** e **Grade +** para mudar a área horizontal do projeto em quatro blocos por eixo. O servidor recusa reduções que deixariam peças fora da planta. A lista de materiais compara estoque e quantidades necessárias. Clique em um item para abrir a receita no JEI quando disponível.
- No Tier 2, a vista **3D** usa os modelos reais e mantém o mesmo documento. Arraste com o botão central para orbitar, segure Shift para deslocar e use a roda para zoom. A seleção usa um raio por célula. Para colocar um bloco, clique em uma face ou na camada selecionada.
- **Mapa Tecnológico** apresenta um grafo pesquisável de tecnologias e conexões físicas. Arraste o fundo, use a roda do mouse para aproximar e passe o cursor sobre as linhas para ler o tipo de relação. Alterne entre visão tecnológica, fluxo e produção. Use os filtros de família, categoria de era legada e suporte à simulação. O painel de inspeção abre o Códice, consulta a receita no JEI e prepara a colocação do bloco no projeto. **Materiais** mostra apenas observações que o jogador registrou em ensaios. **Documentos** mostra plantas, fichas e relatórios do inventário.
- **Planta** exporta um item usando 1 papel no inventário em survival. Entregue a planta a outro jogador para que ele a use em uma das estações de engenharia e importe uma cópia privada. O item referencia o projeto original no mesmo mundo. Excluir o original invalida as plantas que ainda não foram importadas.

## Simulação inicial do Tier 2

Na barra inferior, selecione estoque por máquina e alimentação finita ou contínua. **Prep.** usa toras de carvalho, ou o bloco selecionado no catálogo se ele tiver receita de serraria. **Rodar**, **Tick**, **Zerar**, **Água** e **Fim** controlam a execução. Alterar a estrutura encerra a execução atual. Busque água ou lava em **+ Adicionar** e posicione o líquido na grade. Selecione a célula e use **Fluxo** para alternar fonte parada, corrente e queda. Para acionar uma roda, coloque água em queda ao lado da borda. A água parada não gira a roda. O botão **Água** alterna a condição artificial em plantas sem água colocada. Cada execução é limitada a 36.000 ticks.

- **Mecânica.** Rodas-d’água, eixo, esteira reta, dínamo manual em modo mecânico e serraria mecânica. O adaptador usa as faces e orientações reais, as fases calculadas pelo QKS e a receita vigente do datapack.
- **Itens.** Esteiras retas acionadas retiram o produto de uma serraria mecânica e o transportam para outra esteira alinhada ou para um baú simples. A máquina mantém os itens quando a saída fica cheia, e os contadores registram estoque, produção, carga em trânsito e reposições artificiais.
- **Eletricidade.** Dínamo mecânico, gerador termoelétrico com contatos de água e calor, cabos de cobre e isolados, acumulador de chumbo e serraria elétrica. O limite de cada trecho, as perdas FE e o consumo da serraria vêm das regras do jogo. O simulador usa a primeira rota compatível por destino. Selecione um cabo para alternar o modo de cada face ou um interruptor para abrir e fechar seu circuito virtual.
- **Diagnóstico.** A planta sinaliza eixos incompatíveis e blocos não resolvidos. Use o botão de rede no painel de materiais para destacar as conexões mecânicas, elétricas ou de itens disponíveis no projeto. A vista 3D exibe totais da execução e diagnósticos de serrarias, dínamos ou geradores termoelétricos conforme os equipamentos presentes. O projeto guarda o insumo, o estoque inicial e o modo de alimentação que o autor configurou. Os estoques produzidos e os contadores existem somente na sessão da bancada.

Exemplo mecânico: alinhe a roda voltada para leste e o eixo no eixo X, com uma serraria voltada para o norte na extremidade do eixo. Atrás da serraria, coloque uma esteira voltada para sul e um baú depois dela. Acione a esteira pelo eixo lateral com uma segunda roda voltada para leste. Prepare e rode no Tier 2.

Ainda estão pendentes cenários ambientais adicionais, simulação de engrenagens, rampas, tubos pneumáticos, redes de fluidos, gases, calor distribuído e equipamentos elétricos além do circuito descrito. Geometrias que dependem de uma Block Entity têm suporte conforme os adaptadores disponíveis. Os blocos restantes continuam no catálogo de planejamento com a operação indeterminada.

## Projeção assistida

Use uma planta física na face que marca a origem e olhe na direção desejada para orientar a construção. Repita em outra face para reposicionar. O guia aparece enquanto você segura a planta correspondente em qualquer mão. Ao guardar a planta, o guia fica oculto. Ele reaparece ao segurar a mesma planta dentro do alcance. Agache e use a planta para limpar a projeção. Trocar de dimensão também encerra o guia.

O contorno verde indica o bloco certo, o ciano mostra um bloco faltante, o vermelho indica outro bloco, o âmbar indica orientação incorreta e o roxo marca obstrução. Modelos translúcidos aparecem nas células em que falta um bloco. O guia usa apenas os chunks carregados e a construção é manual.

## Integração planejada

- **Tier 1.** Planta por camadas, busca localizada no cliente, edição incremental e validação estática. Use a orientação do bloco para verificar conexões. Marque o resultado como indeterminado para equipamentos sem regras suficientes.
- **Tier 2.** Reaproveitar o visor de modelos reais do Códice e os modelos cinéticos com adaptadores de estado virtual. Separar topologia, documento, câmera e estado temporário. Alterações estruturais invalidam a topologia e devem pausar a simulação.
- **Mecânica.** Reutilizar os cálculos puros de KineticDynamics e HydraulicTorque. KineticNetworkManager depende do mundo real e precisa de uma fonte de topologia independente.
- **Eletricidade.** Reutilizar TransferBudget e as regras de resolução da rede. Adaptar os pontos em que a implementação consulta Block Entities e capacidades NeoForge.
- **Transporte e processamento.** Reutilizar receitas e limites de transferência. ItemRouting e os transportes de fluido e gás consultam chunks ou handlers reais. Use handlers virtuais isolados. Redes térmicas, gás e fluido serão avaliadas após mecânica, eletricidade e itens.

## Expansões planejadas

- **Sinais e monitoramento.** Terminal digital, sensores, RF e QWS, monitoramento remoto, gêmeos digitais, histórico, gráficos e diagnóstico.
- **Engenharia avançada.** Projeções holográficas, maquetes compartilhadas, simulação avançada, comparação de cenários, otimização e construção semiautomatizada.
- **Automação autônoma.** Núcleo autônomo, geração de projetos por objetivo, dimensionamento, manutenção, robôs construtores e execução com recursos reais.

## Validação

Execute **bash tools/verify-engineering.sh** com Java 25 para testar autorização, orientação, catálogo, cópia, serialização, reabertura entre tiers, conservação de itens e energia e paradas por desconexão. O roteiro usa jogadores simulados e um mundo isolado.