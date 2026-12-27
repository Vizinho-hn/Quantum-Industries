# Interfaces industriais Quantum

Prefira janelas pequenas, com a máquina em movimento atrás do vidro, uma leitura principal e pouco texto. O resto fica nas abas laterais ou na dica do mouse. `VisorScreen` é a base das janelas novas, como a turbina e os reatores. `QuiMachineScreen` e `WorkshopTheme` atendem aos painéis com muitos dados. Cada moldura interativa corresponde a um Slot do menu.

### Visual por fase

A cor da moldura acompanha a fase do mod em que a máquina aparece. `Stage` lê a era do capítulo do bloco no Códice e define a paleta:

| Fase | Capítulo | Acabamento |
| --- | --- | --- |
| Mecânica | eras 0 e 1 | tábuas escuras, rebites e teclas de latão |
| Elétrica | era 2 | ferro escuro com barra de cobre |
| Atômica | era 3 | aço azulado |
| Quântica | era 4 | azul-noite com linha ciano |

A mesma paleta vale para as janelas e para o HUD dos óculos. Use `Stage.current()` nas molduras, teclas e slots, sem repetir cores fixas. Toda tela chama `Stage.enter` antes do primeiro traço. As cores de leitura não mudam: âmbar para FE, verde para operação, vermelho para falha e azul para água ou frio. Um bloco sem capítulo recebe a fase em `Stage.of`.

`tools/render-machine-view.py` gera os quadros das máquinas vistas pelo vidro e o mostrador. Use `--check` para conferir se os arquivos correspondem ao programa.

No painel energético, apresente o equipamento, os insumos, a geração instantânea, a reserva e o histórico. Use amarelo para FE, laranja para calor e verde para operação. Acompanhe a cor com uma unidade ou estado textual. QuiGraph recebe amostras em ordem cronológica. Intervalos sem dados ficam vazios.

O Gerador Térmico aceita carvão/carvão vegetal e baldes de lava. O balde vazio fica em um slot de saída próprio. O modo Automático usa as fontes simultaneamente; Carvão e Lava restringem a entrada. A máquina aceita 4.000 mB, armazena 8.000 FE e exporta até 32 FE/t. Geração máxima: 8 FE/t com carvão, 12 FE/t com lava e 16 FE/t com ambos; o ramp-up também depende da temperatura da câmara. Cada carvão fornece 12 TU/t por 1.600 ticks (19.200 TU); cada mB de lava fornece 24 TU a cada 2 ticks. A conversão consome 1 TU por FE útil acima da reserva térmica ambiente. O histórico usa 60 médias de 100 ticks (cinco segundos cada) e reinicia ao descarregar o bloco. A recuperação térmica exibida é a parte da perda de energia do corpo térmico que virou FE; o restante foi dissipação ambiental.

O Computador Quântico mostra o Estoque em uma janela de 294 × 230, com nove colunas e o refrigerador atrás do vidro. O refrigerador acende enquanto há trabalho e acompanha o pedido atual. As outras abas usam a largura completa. Ciano marca seleção e produção, violeta marca AE2, dourado marca FE e avisos, verde marca estado normal. Só a ação principal de cada aba é preenchida em cobre. O selo Remoto indica acesso pelo traje. As posições dos slots pertencem a `ComputerMenu`. Em testes, converta as coordenadas do painel com `BiofuelPanelPreview.canvas`, pois a janela muda de tamanho entre as abas.

Valide abertura por interação, movimentação de pilhas, persistência, portas físicas, medidas em carga e em pausa. Compare capturas reais em português e inglês nas escalas de GUI usadas pelos jogadores.

## Banco Atômico

O Banco Atômico compartilha os medidores de `TerminalScreen` com o computador e usa a paleta da fase atômica. A tabela segue a disposição de 18 grupos, com lantanídeos e actinídeos em duas linhas abaixo. As casas numeradas servem de referência. Os símbolos com saldo correspondem aos 22 elementos de `ElementStock`. Redstone e lápis-lazúli ficam em **Extras** e conservam seus índices originais.

Passe o mouse sobre um símbolo para consultar o saldo e o custo por peça. Clique para fixar a seleção ou clique novamente para soltá-la. O cartão central acompanha o blueprint quando nenhum elemento está fixado. Os marcadores verdes e laranja indicam, respectivamente, saldo suficiente ou insuficiente para uma peça. Os seis cartões ficam à direita e as portas à esquerda do inventário. As posições vêm de `BankMenu`, sem mudança na ordem dos slots.

## Terminal do Computador Quântico

O terminal tem quatro abas na lateral direita. O inventário fica no rodapé de Estoque. A grade superior é um índice da oficina e dos itens simples de uma rede ME conectada. A Central continua disponível para consultar os estoques externos, as instalações e a topologia detalhada. A rede é relida a cada dez ticks enquanto o menu está aberto.

O catálogo do terminal aceita até 32.768 itens. O protocolo 2 de `terminal_catalog` envia o ID do item e as quatro indicações de fabricação e análise em um único inteiro de tamanho variável. Cliente e servidor precisam usar a mesma versão. O cliente prepara os nomes em pequenos intervalos ao carregar um computador e usa a ordem do catálogo enquanto o idioma e a ordenação forem os mesmos. Digitar uma busca atualiza o filtro no próximo desenho ou antes do clique na grade.

- **Estoque** funciona como um terminal ME. Clique para pegar uma pilha, use o botão direito para pegar metade e Shift + clique para mandar ao inventário. Com itens no cursor, o botão esquerdo guarda tudo e o direito guarda um. O botão do meio abre a fabricação do item, inclusive dos que ainda não existem no estoque, marcados com **+**. O filtro alterna entre todos, guardados, fabricáveis e montáveis por átomos. Ctrl+F busca por nome ou ID. Itens com dados próprios, como os renomeados ou encantados, não entram pela grade.
- **Janela de fabricação** lista as receitas disponíveis para a quantidade escolhida, com ingredientes, custo em FE e fórmula atômica. Na rota **Rede ME + banco**, a linha mostra os itens do ME em violeta e a parcela atômica em verde. A dica separa os itens locais dos retirados do ME e dos produzidos pelo montador. Com várias opções, escolha a rota antes de confirmar em **Fabricar**. **Decompor** devolve átomos ao banco e **Manter** repõe o item quando as entregas ficam abaixo da quantidade. São até quatro regras. Fabricar, criar com átomos ou decompor fecha a janela e mantém a grade do Estoque com a mesma busca, filtro, ordenação e rolagem, limitada ao número de linhas restante. O vidro ao lado da grade mostra o pedido em curso ou a última entrega. Clique nele para abrir **Fabricação**. O botão de cobre abre a janela do mesmo item com a mesma quantidade. Veja [criação por átomos](DO_GRAO_AS_ESTRELAS.md#criar-itens-com-átomos).
- **Fabricação** lista os pedidos da oficina e os concluídos há pouco. Clique em um pedido para ver a cascata: o que saiu do estoque, cada máquina, a CPU do Quantum e o produto. Clique em uma etapa para ver a máquina, os itens dentro dela, o consumo em FE/t e o tempo restante. **Ver na rede** abre os controles daquela máquina. Quando há espaço abaixo da fila, o resumo separa unidades entregues e etapas concluídas. Cada segmento representa uma etapa para cadeias de até 16 etapas. Os pedidos não são enviados ao serviço de autocrafting do AE2.
- O botão **×16** da Fabricação liga o Quantum ×16 e fica disponível sem tarefas em curso. O estado do pedido mostra os lotes ativos. Sem pedidos, o rodapé mostra o último envio e o FE pago no despacho. Veja [custos e limites](DO_GRAO_AS_ESTRELAS.md#quantum-16).
- **Rede** reúne computador, rede ME e tudo que está ligado por cabo ou Wi-Fi. Selecione o computador para ver o mapa e ligar ou pausar todas as estações. Selecione uma máquina para ver energia, consumo, tempo e itens, ligar, pausar ou abrir o **Painel**. Uma reserva de fabricação bloqueia esses comandos até a entrega. Selecione um Banco Atômico para ver os 24 elementos. O painel de um reator permite iniciar e parar com as verificações normais de montagem e segurança. Os demais consoles abrem para consulta. A linha **AE2 / ME** traz canais, CPUs, memória, cabos e o abastecimento automático. A linha **Refined Storage** mostra o estado, os itens mais numerosos e o mesmo abastecimento.
- **IA** usa apenas medições deste computador, sem chamadas a serviços externos. A lista traz até seis conselhos, com o que está parando a produção no topo, e um botão que abre a solução. Os gráficos comparam o FE gasto por máquina, os itens mais e menos gastos e os motivos de espera. As contagens são salvas com o mundo. Com até três conselhos, o medidor circular mostra a parcela do consumo de FE da primeira máquina, a parcela das unidades consumidas do primeiro item ou a fração do tempo medido em espera. As barras laterais de energia e itens comparam cada linha com o maior valor da lista. Um conselho nunca age sozinho.

Um pedido feito na janela de fabricação busca nas redes ligadas os ingredientes que faltam na oficina, mesmo com **Abastecer da rede** desligado. Essa opção vale para as reposições e os pedidos antigos. Nela o servidor reavalia o déficit a cada 20 ticks, mesmo com a tela fechada, e traz no máximo uma pilha por vez.

O cenário `-PproductionPreview=routes` compara dois caminhos para um baú e testa o saldo de cobre do banco integrado. O cenário `-PproductionPreview=cascade` pega e guarda com o mouse, pede um rack de memória pelo botão do meio e acompanha a cadeia de silício por três máquinas e pela CPU. Depois decompõe um baú e o monta de novo com os mesmos átomos. `bash tools/verify-expansion.sh terminal` confere as mesmas regras no servidor e reinicia com uma peça na CPU.

### Acesso pelo traje

O traje abre os mesmos menus do computador e da Central, com `QuantumComputer.serves`. `canUse` continua local e protege os painéis das estações. O servidor entrega a Block Entity ao menu, porque o jogador pode estar em outra dimensão. Use sempre o mundo do computador nas consultas. O cenário `-PproductionPreview=suit` cobre a câmara sem jogadores por perto, o Nether com e sem Matriosca e a perda do vínculo. Veja as [regras do traje](DO_GRAO_AS_ESTRELAS.md#computador-quântico-no-traje).

### Conexão opcional e verificação

No Minecraft 26.1.2 com NeoForge, use AE2 26.1.16-beta e GuideME 26.1.17-beta. Encoste uma única Interface ME na tomada de dados traseira ou, se houver um Cabo de Dados imediatamente atrás da tomada, nesse primeiro cabo e conecte-o a uma rede energizada com canal disponível e armazenamento. O cabo de dados Quantum continua separado. Duas interfaces adjacentes deixam a conexão ambígua. A consulta examina até 2.048 entradas do cache ME e omite fluidos e itens com componentes personalizados. A retirada usa energia da rede ME, identifica o jogador e verifica novamente o nó ativo no servidor.

### Refined Storage

A integração usa o Refined Storage 3.2.1 para NeoForge 26.1.2 e também é opcional. Encoste uma única **Interface** do Refined Storage na tomada de dados traseira ou no primeiro Cabo de Dados atrás dela. A rede precisa de controladora com energia e de armazenamento. Duas interfaces encostadas deixam a conexão ambígua. Só o dono do computador usa essa rede, sempre com as permissões de abrir, retirar e inserir verificadas no servidor.

O Quantum usa os itens simples como ingredientes, igual ao que faz com o ME. Com as duas redes ligadas, o estoque aparece somado e as retiradas e os depósitos tentam primeiro o Refined Storage. A prévia separa **RS** e **ME**. As CPUs virtuais e os canais existem só no AE2, e os pedidos do Quantum não usam o autocrafting do Refined Storage.

O cenário `refined` cobre retirada e depósito, receita só com itens do RS, receita com banco e com outra origem, prévia desatualizada, queda e retorno da interface, reposição automática, duas interfaces e controladora desligada. Acrescente `-PwithAE2` para testar as duas redes juntas.

```sh
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=refined -PwithRefinedStorage -PbiofuelSeed=/caminho/para/QA -PbiofuelPreviewDir=build/qa-refined runClient
```

### Wi-Fi industrial

Use um **Módulo Wi-Fi Industrial** no Console de Computação. A busca alcança 64 blocos a partir do núcleo, na mesma dimensão, em áreas carregadas. Aguarde até um segundo para detectar mudanças. Para retirar o módulo, termine as tarefas e use o console agachado com a mão vazia.

O rádio inclui até 64 equipamentos do dono. Estações, Bancos Atômicos e consoles do Quantum mantêm o alcance de 64 blocos. O servidor prioriza o cabo quando os dois caminhos chegam ao mesmo bloco. O operador precisa estar na dimensão da oficina ou conectado pelo traje. Cada estação continua precisando de energia própria. Estações instaladas antes do registro de proprietário continuam atendendo por cabo. Para habilitar o Wi-Fi nelas, esvazie e recoloque o bloco. Abrir o painel exige que a máquina esteja visível para o cliente e que o terminal continue acessível.

Para máquinas externas [compatíveis](DO_GRAO_AS_ESTRELAS.md#upgrades-virtuais-de-máquinas), a mesa Ultimate e barris vanilla destrancados chamados **QI**, o alcance automático é de **16 blocos**. Use um **Receptor Wi-Fi Industrial** na máquina para chegar a **64 blocos**. Agache e use a mão vazia na máquina para retirar o receptor. As seis faces ficam livres. Em servidores, a proximidade inclui equipamentos colocados pelo operador. Para máquinas antigas sem registro de dono, instale o receptor pessoalmente. O mapa marca os vínculos sem fio com traços azuis. A aba **Rede** exibe a distância e o tipo de conexão.

O rádio conecta o Quantum à oficina. A conexão ME continua usando a Interface ME. Um Quantum no End pode consultar o console do Cérebro de Matriosca pelo mesmo mecanismo. A [Planta Orbital](DO_GRAO_AS_ESTRELAS.md#processamento-entre-dimensões) vincula a câmara aos nós da Matriosca no End. Em **Rede**, o mapa indica a capacidade extra ou o número de tarefas em curso e a parcela atendida pelo End. A aba **Fabricação** mostra a mesma parcela no estado do pedido. O cenário `orbital` compara os tempos de produção com e sem o enlace e o interrompe durante um pedido.

O cenário `-PproductionPreview=radio` usa um Banco Atômico, um torno a 15 blocos e um reator a 18 blocos, sem cabo externo. Também verifica os limites de 16 e 64 blocos, a prioridade de conexão, a propriedade e a devolução do receptor.

### Reforços experimentais do AE2

Use **Preparar** no Console de Computação. O servidor verifica a montagem, cria vácuo, carrega o banho de N₂ e estabiliza o núcleo antes de liberar **Abrir rede**. A preparação completa custa 584 FE em 26 passos de 5 ticks. A entrada criogênica devolve o cilindro vazio. O circuito opcional de hélio soma quatro unidades de refrigeração. Veja [dimensionamento](DO_GRAO_AS_ESTRELAS.md#dimensionamento).

Na aba **Rede**, selecione **AE2 / ME** e ative uma ou ambas as opções. A rede ME precisa de energia própria.

| Opção | Requisito | FE/t | Carga térmica |
| --- | --- | ---: | ---: |
| Canais ∞ | Rede ME no modo padrão, sem bloqueio administrativo. Retira o limite de canais da rede ou do cabo selecionado. | 32 | 1 |
| CPU virtual | Interface ME ativa. Use **+** e **−** para escolher até 64 CPUs independentes de 4 KiB. **Máx.** ativa todas e **0** retira de uma vez as livres. | 4 por CPU | 1 a cada 4 CPUs |


Com uma controladora ME, use **‹** e **›** em **AE2 / ME** para alternar entre a rede inteira e os cabos comuns. A seleção mostra coordenadas, uso e capacidade do trecho. Com **Canais ∞** ligado, o reforço acompanha a seleção. Um cabo comum deixa de ter o limite de 8 canais. Outros trechos no caminho continuam sujeitos aos próprios limites. Sem controladora, vale o limite coletivo do AE2.

A seleção por computador abrange um cabo de cada vez. A busca considera até 64 cabos comuns em 2.048 nós da mesma dimensão, em áreas carregadas e acessíveis ao dono. O endereço é salvo por posição. Um cabo ausente não converte a seleção em reforço global. O modo administrativo do AE2 permanece intacto. Uma rede acima da capacidade pode perder dispositivos quando o reforço acaba.

Em **Rede**, as [máquinas com upgrades virtuais](DO_GRAO_AS_ESTRELAS.md#upgrades-virtuais-de-máquinas) aparecem com posição e multiplicador. O painel separa velocidade escolhida de consumo e calor ativos. Mesmo desconectado, o alvo pode ser removido com **1×**. A busca não altera o alvo nem a reserva de energia.

As CPUs virtuais usam o serviço de fabricação do AE2 através da Interface ME. Ainda é preciso fornecer padrões e montadores. A capacidade ligada consome energia mesmo ociosa. As 64 CPUs e o reforço usam 288 dos 4.096 FE/t de entrada, com carga térmica 17. As CPUs saem da última para a primeira. O botão **0** para na última CPU que ainda tem trabalho ou ingredientes a devolver. A supervisão da câmara ativa custa 1 FE a cada 5 ticks.

Pausar a fila, desconectar a interface ou retirar o proprietário da dimensão sem a conexão do traje suspende os reforços. Se faltar FE ou a câmara parar, a rede perde esses recursos até a retomada. Os trabalhos em andamento ficam guardados e continuam recebendo as peças que os montadores terminam. Se a Interface ME for removida ou o chunk descarregar, essas peças vão para o estoque ME e o trabalho pode precisar ser cancelado e refeito. Os controles começam desligados. Use a versão indicada do AE2 porque a integração estende o cálculo de canais e a formação de CPUs dessa versão.

Para jogar no ambiente de desenvolvimento, use `./gradlew runClient -PwithAE2`. Os JARs do AE2 e GuideME ficam fora do JAR do Quantum. O cenário `cabinet` verifica os três tamanhos em um mundo isolado. O cenário `terminal` testa a carga dos dois isótopos e o bloqueio do terminal sem a janela. Ele começa sem CPUs físicas, solicita 64 blocos de diamante em 64 CPUs, corta a energia com todas ocupadas, pausa a fila durante a montagem, confere o saldo na célula e alterna a capacidade de dois cabos com nove consumidores cada. Para reproduzir o teste em um mundo descartável, passe em `biofuelSeed` o caminho de um mundo de QA 26.1.2 contendo level.dat e data/minecraft/world_gen_settings.dat.

```sh
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=me_routes -PwithAE2 -PbiofuelSeed=/caminho/para/QA -PbiofuelPreviewDir=build/qa-me-routes runClient
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=terminal -PwithAE2 -PbiofuelSeed=/caminho/para/QA -PbiofuelPreviewDir=build/qa-me runClient
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=orders -PbiofuelSeed=/caminho/para/QA -PbiofuelPreviewDir=build/qa-pedidos runClient
```

## Gerador Térmico

Parâmetros fixos: 8.000 FE de reserva, 4.000 mB de lava e 32 FE/t de exportação. Geração máxima de 8 FE/t (carvão), 12 FE/t (lava) ou 16 FE/t (fontes simultâneas), antes do ramp-up térmico. Carvão fornece 1.600 ticks × 12 TU (19.200 TU); lava fornece 24 TU/mB a cada dois ticks (24.000 TU por balde). A conversão consome 1 TU/FE acima da energia térmica equivalente à temperatura ambiente. A recuperação mostrada é `FE gerada ÷ TU total removida da câmara`, limitada a 100%; portanto, conta conversão e dissipação do corpo, não representa eficiência de Carnot nem rendimento total do combustível. O buffer cheio interrompe a alimentação de novas fontes; o calor já armazenado ainda pode gerar até a temperatura se aproximar do ambiente.

O modelo parte de [design/thermal_generator.bbmodel](../design/thermal_generator.bbmodel), editável no Blockbench sobre um atlas de 64×64. `tools/generate-thermal-generator.ps1` reproduz o atlas, os modelos Java (idle e ativo) e o bbmodel de forma determinística, com os mesmos bytes a cada execução; `./gradlew verifyThermalGeneratorModel` confere UVs, variantes, texturas, item e traduções. O Gerador Térmico integra JEI (combustíveis e devolução de balde), Códice, portas de energia/itens e tanque de lava apenas na face superior. No editor de Engenharia o bloco é posicionado como visual, sem simular a conversão de combustível. Capturas reais e limitações estão em [QA do Gerador Térmico](qa/thermal-generator.md).

## Aplicação por família

O britador usa a composição de processo. A Fornalha Elétrica, a Fundidora de Ligas, a Prensa e a Serraria Elétrica usam `PanelScreen`, base aprovada para refazer as telas no [novo estilo](superpowers/specs/2026-12-25-redesign-visual-design.md). O fundo acompanha a época da máquina: papel nas mais antigas e planta técnica azul nas elétricas. A folha do painel é gerada por `python tools/draw-panels.py`, e as posições ficam na classe `Layout` do menu de cada máquina. As máquinas elétricas dividem a mesma folha, `blueprint.png`. Na aba de conexões, `MachineView` gira a máquina e identifica o lado sob o mouse. O Gerador a Combustão e o Termoelétrico compartilham `QuiGeneratorScreen`, com ponteiro, séries e diagnósticos. A cuba e o gerador de biocombustível usam `BiofuelScreen` com a composição de conversão. O analisador de rede mantém o mapa de condutores e gráficos sobrepostos. A bancada de ensaios mantém a superfície científica e usa abas do tablet nos controles. Engenharia, pesquisas e Códice conservam os temas aprovados. Equipamentos operados no mundo continuam apresentando telemetria nos óculos.

A tela de contêiner usa uma superfície lógica de 416 × 282. Os slots do jogador começam em (128, 200) e a barra rápida em (128, 258), com passo de 18. Transforme tanto o ponteiro quanto o desenho ao reduzir a escala. Use a fonte do Minecraft e as traduções de pt_br e en_us para títulos, comandos e diagnósticos.

O modo da face é definido no servidor. Aponte a porta em coordenadas de mundo, confira o tipo de recurso e aplique o limite físico antes da transferência. O gerador térmico exporta para a rede de cabos. Seu histórico usa 60 médias reais de 100 ticks e apresenta janelas de 30 s, 1 min e 5 min. As séries registradas são geração, energia exportada, temperatura, reserva FE, energia térmica armazenada e calor de combustível. Séries sem amostras ficam vazias; o gráfico não deve fabricar valores para preencher intervalos. O tooltip da amostra deve mostrar o valor e a unidade correspondentes ao canal selecionado.


## Leitura no chão de fábrica

Os óculos usam a moldura da fase da máquina sob a mira. A prévia 3D do painel usa o mesmo movimento e o mesmo nível de líquido do bloco. Os óculos complementam o que já se vê na máquina. O Códice continua com seu próprio tema.

`GogglesReadings` escolhe o que os óculos dizem, e `InspectionCard.draw` desenha um único cartão no canto. Sem Shift, mostre no máximo duas linhas: o estado e a medida que mais importa naquela máquina. Nas máquinas com a tela nova, como a Fornalha Elétrica, a Fundidora de Ligas, a Prensa e a Serraria Elétrica, basta uma linha com o estado, e a barra aparece quando há algo em produção. Nos condutores, a segunda linha é a ponta sob a mira com o modo dela. Shift acrescenta linhas ao mesmo cartão, sem abrir outro painel. O cartão não repete o nome da máquina e não ensina o atalho, que está no Códice. Torque, inércia e potência ficam nos eixos e engrenagens. Uma parada ou falha ocupa o lugar do rótulo e usa cor junto com o texto. O passeio de captura é `-PgogglesTour=true` em `tests/goggles-preview.init.gradle`.

No Alternador, `AlternatorDial` prende um mostrador de RPM ao lado da máquina. O ponteiro usa a escala de 0 a 90 RPM, com a faixa ideal de 50 a 60 em verde e o aquecimento acima de 65 em vermelho. A placa de baixo tem uma linha só: a geração, ou o que impede a máquina de gerar. Sem Shift, o instrumento não mostra mais nada, para deixar a visão livre. As setas de cobre indicam o giro do eixo e as faces que entregam energia, com as mesmas condições de `ConversionPower`. Shift troca o mostrador por um painel pequeno com a curva de potência, a carga do eixo, a temperatura do rotor e a reserva. Uma orientação em texto só aparece quando a máquina para ou esquenta. A leitura completa do QKS fica nos eixos e engrenagens da mesma rede. `tools/render-machine-view.py` desenha o mostrador. Se `GeneratorModel` mudar as faixas, mude as duas coisas juntas. O cenário de captura é `tests/goggles-preview.init.gradle`.

Ao trocar de aba, chame `hideMachineSlots` sempre que um espaço de máquina desaparecer. A mudança de visibilidade é local ao menu de cada jogador. O servidor continua validando o bloco, a distância e a ação. Com os espaços ocultos, Shift + clique move apenas entre mochila e barra rápida. Ao voltar à aba principal, testar de novo a transferência para a máquina. A [linha de biocombustível](OFICINA_BIOCOMBUSTIVEL.md) inclui testes com cliques reais em duas escalas de interface.
