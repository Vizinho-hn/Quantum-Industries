# Interfaces industriais Quantum

Use `QuiMachineScreen` para menus de máquinas e `WorkshopTheme` para molduras chanfradas, cores, modelos e medidores. O cabeçalho reúne marca, nome localizado e estado. Separe o inventário do operador das portas da máquina. Cada moldura interativa corresponde a um Slot do menu.

No painel energético, apresente o equipamento, os insumos, a geração instantânea, a reserva e o histórico. Use amarelo para FE, laranja para calor e verde para operação. Acompanhe a cor com uma unidade ou estado textual. QuiGraph recebe amostras em ordem cronológica. Intervalos sem dados ficam vazios.

O Gerador Térmico aceita carvão/carvão vegetal e baldes de lava. O balde vazio fica em um slot de saída próprio. O modo Automático usa as fontes simultaneamente; Carvão e Lava restringem a entrada. A máquina aceita 4.000 mB, armazena 8.000 FE e exporta até 32 FE/t. Geração máxima: 8 FE/t com carvão, 12 FE/t com lava e 16 FE/t com ambos; o ramp-up também depende da temperatura da câmara. Cada carvão fornece 12 TU/t por 1.600 ticks (19.200 TU); cada mB de lava fornece 24 TU a cada 2 ticks. A conversão consome 1 TU por FE útil acima da reserva térmica ambiente. O histórico usa 60 médias de 100 ticks (cinco segundos cada) e reinicia ao descarregar o bloco. A recuperação térmica exibida é a parte da perda de energia do corpo térmico que virou FE; o restante foi dissipação ambiental.

O terminal do Computador Quântico tem identidade própria em `ComputerScreen`: painéis azul-escuros com cantos cortados, moldura de cobre e medidores segmentados. Ciano marca seleção e produção, violeta marca AE2, dourado marca FE e avisos, verde marca estado normal. Só a ação principal de cada aba é preenchida. Pulsos na rede e na aba IA aparecem apenas enquanto há trabalho. O selo Remoto indica acesso pelo traje. As posições dos slots pertencem a `ComputerMenu`.

Valide abertura por interação, movimentação de pilhas, persistência, portas físicas, medidas em carga e em pausa. Compare capturas reais em português e inglês nas escalas de GUI usadas pelos jogadores.

## Terminal do Computador Quântico

O terminal tem quatro abas. Os slots físicos e o inventário ficam no rodapé de Estoque. A grade superior é um índice da oficina e dos itens simples de uma rede ME conectada. A Central continua disponível para consultar os estoques externos, as instalações e a topologia detalhada. A rede é relida a cada dez ticks enquanto o menu está aberto.

- **Estoque** funciona como um terminal ME. Clique para pegar uma pilha, use o botão direito para pegar metade e Shift + clique para mandar ao inventário. Com itens no cursor, o botão esquerdo guarda tudo e o direito guarda um. O botão do meio abre a fabricação do item, inclusive dos que ainda não existem no estoque, marcados com **+**. O filtro alterna entre todos, guardados, fabricáveis e montáveis por átomos. Ctrl+F busca por nome ou ID. Itens com dados próprios, como os renomeados ou encantados, não entram pela grade.
- **Janela de fabricação** mostra ingredientes, etapas, FE e a fórmula atômica para a quantidade escolhida. **Fabricar** usa máquinas e CPU, **Criar com átomos** usa o Banco Atômico, **Decompor** devolve átomos ao banco e **Manter** repõe o item quando as entregas ficam abaixo da quantidade. São até quatro regras. Veja [criação por átomos](DO_GRAO_AS_ESTRELAS.md#criar-itens-com-átomos).
- **Fabricação** lista os pedidos da oficina e os concluídos há pouco. Clique em um pedido para ver a cascata: o que saiu do estoque, cada máquina, a CPU do Quantum e o produto. Clique em uma etapa para ver a máquina, os itens dentro dela, o consumo em FE/t e o tempo restante. **Ver na rede** abre os controles daquela máquina. Os pedidos não são enviados ao serviço de autocrafting do AE2.
- O botão **×16** da Fabricação liga o Quantum ×16 e fica disponível sem tarefas em curso. O estado do pedido mostra os lotes ativos. Sem pedidos, o rodapé mostra o último envio e o FE pago no despacho. Veja [custos e limites](DO_GRAO_AS_ESTRELAS.md#quantum-16).
- **Rede** reúne computador, rede ME e tudo que está ligado por cabo ou Wi-Fi. Selecione o computador para ver o mapa e ligar ou pausar todas as estações. Selecione uma máquina para ver energia, consumo, tempo e itens, ligar, pausar ou abrir o **Painel**. Uma reserva de fabricação bloqueia esses comandos até a entrega. Selecione um Banco Atômico para ver os 24 elementos. O painel de um reator permite iniciar e parar com as verificações normais de montagem e segurança. Os demais consoles abrem para consulta. A linha **AE2 / ME** traz canais, CPUs, memória, cabos e o abastecimento automático.
- **IA** usa apenas medições deste computador, sem chamadas a serviços externos. A lista traz até seis conselhos, com o que está parando a produção no topo, e um botão que abre a solução. Os gráficos comparam o FE gasto por máquina, os itens mais e menos gastos e os motivos de espera. As contagens são salvas com o mundo. Um conselho nunca age sozinho.

Um pedido feito na janela de fabricação busca na rede ME os ingredientes que faltam na oficina, mesmo com **Abastecer via ME** desligado. Essa opção vale para as reposições e os pedidos antigos. Nela o servidor reavalia o déficit a cada 20 ticks, mesmo com a tela fechada, e traz no máximo uma pilha por vez.

O cenário `-PproductionPreview=cascade` pega e guarda com o mouse, pede um rack de memória pelo botão do meio e acompanha a cadeia de silício por três máquinas e pela CPU. Depois decompõe um baú e o monta de novo com os mesmos átomos. `bash tools/verify-expansion.sh terminal` confere as mesmas regras no servidor e reinicia com uma peça na CPU.

### Acesso pelo traje

O traje abre os mesmos menus do computador e da Central, com `QuantumComputer.serves`. `canUse` continua local e protege os painéis das estações. O servidor entrega a Block Entity ao menu, porque o jogador pode estar em outra dimensão. Use sempre o mundo do computador nas consultas. O cenário `-PproductionPreview=suit` cobre a câmara sem jogadores por perto, o Nether com e sem Matriosca e a perda do vínculo. Veja as [regras do traje](DO_GRAO_AS_ESTRELAS.md#computador-quântico-no-traje).

### Conexão opcional e verificação

No Minecraft 26.1.2 com NeoForge, use AE2 26.1.16-beta e GuideME 26.1.17-beta. Encoste uma única Interface ME na tomada de dados traseira ou, se houver um Cabo de Dados imediatamente atrás da tomada, nesse primeiro cabo e conecte-o a uma rede energizada com canal disponível e armazenamento. O cabo de dados Quantum continua separado. Duas interfaces adjacentes deixam a conexão ambígua. A consulta examina até 2.048 entradas do cache ME e omite fluidos e itens com componentes personalizados. A retirada usa energia da rede ME, identifica o jogador e verifica novamente o nó ativo no servidor.

### Wi-Fi industrial

Use um **Módulo Wi-Fi Industrial** no Console de Computação. A busca alcança 64 blocos a partir do núcleo, na mesma dimensão, em áreas carregadas. Aguarde até um segundo para detectar mudanças. Para retirar o módulo, termine as tarefas e use o console agachado com a mão vazia.

O rádio inclui até 64 equipamentos do dono, entre estações, Bancos Atômicos e consoles. O servidor prioriza o cabo quando os dois caminhos chegam ao mesmo bloco. O operador precisa estar na dimensão da oficina ou conectado pelo traje. Cada estação continua precisando de energia própria. Estações instaladas antes do registro de proprietário continuam atendendo por cabo. Para habilitar o Wi-Fi nelas, esvazie e recoloque o bloco. Abrir o painel exige que a máquina esteja visível para o cliente e que o terminal continue acessível.

O rádio conecta o Quantum à oficina. A conexão ME continua usando a Interface ME. Um Quantum no End pode consultar o console do Cérebro de Matriosca pelo mesmo mecanismo. A [Planta Orbital](DO_GRAO_AS_ESTRELAS.md#processamento-entre-dimensões) vincula a câmara aos nós da Matriosca no End. Em **Rede**, o mapa indica a capacidade extra ou o número de tarefas em curso e a parcela atendida pelo End. A aba **Fabricação** mostra a mesma parcela no estado do pedido. O cenário `orbital` compara os tempos de produção com e sem o enlace e o interrompe durante um pedido.

O cenário `-PproductionPreview=radio` usa um Banco Atômico, um torno a 15 blocos e um reator a 18 blocos, sem cabo externo.

### Reforços experimentais do AE2

Use **Preparar** no Console de Computação. O servidor verifica a montagem, cria vácuo, carrega o banho de N₂ e estabiliza o núcleo antes de liberar **Abrir rede**. A preparação completa custa 584 FE em 26 passos de 5 ticks. A entrada criogênica devolve o cilindro vazio. O circuito opcional de hélio soma quatro unidades de refrigeração. Veja [dimensionamento](DO_GRAO_AS_ESTRELAS.md#dimensionamento).

Na aba **Rede**, selecione **AE2 / ME** e ative uma ou ambas as opções. A rede ME precisa de energia própria.

| Opção | Requisito | FE/t | Carga térmica |
| --- | --- | ---: | ---: |
| Canais ∞ | Rede ME no modo padrão, sem bloqueio administrativo. Retira o limite de canais da rede ou do cabo selecionado. | 32 | 1 |
| CPU virtual | Interface ME ativa. Use **+** e **−** para escolher até 64 CPUs independentes de 4 KiB. **Máx.** ativa todas e **0** retira de uma vez as livres. | 4 por CPU | 1 a cada 4 CPUs |


Com uma controladora ME, use **‹** e **›** em **AE2 / ME** para alternar entre a rede inteira e os cabos comuns. A seleção mostra coordenadas, uso e capacidade do trecho. Com **Canais ∞** ligado, o reforço acompanha a seleção. Um cabo comum deixa de ter o limite de 8 canais. Outros trechos no caminho continuam sujeitos aos próprios limites. Sem controladora, vale o limite coletivo do AE2.

A seleção por computador abrange um cabo de cada vez. A busca considera até 64 cabos comuns em 2.048 nós da mesma dimensão, em áreas carregadas e acessíveis ao dono. O endereço é salvo por posição. Um cabo ausente não converte a seleção em reforço global. O modo administrativo do AE2 permanece intacto. Uma rede acima da capacidade pode perder dispositivos quando o reforço acaba.

As CPUs virtuais usam o serviço de fabricação do AE2 através da Interface ME. Ainda é preciso fornecer padrões e montadores. A capacidade ligada consome energia mesmo ociosa. As 64 CPUs e o reforço usam 288 dos 512 FE/t de entrada, com carga térmica 17. As CPUs saem da última para a primeira. O botão **0** para na última CPU que ainda tem trabalho ou ingredientes a devolver. A supervisão da câmara ativa custa 1 FE a cada 5 ticks.

Pausar a fila, desconectar a interface ou retirar o proprietário da dimensão sem a conexão do traje suspende os reforços. Se faltar FE ou a câmara parar, a rede perde esses recursos até a retomada. Os trabalhos em andamento ficam guardados e continuam recebendo as peças que os montadores terminam. Se a Interface ME for removida ou o chunk descarregar, essas peças vão para o estoque ME e o trabalho pode precisar ser cancelado e refeito. Os controles começam desligados. Use a versão indicada do AE2 porque a integração estende o cálculo de canais e a formação de CPUs dessa versão.

Para jogar no ambiente de desenvolvimento, use `./gradlew runClient -PwithAE2`. Os JARs do AE2 e GuideME ficam fora do JAR do Quantum. O cenário `cabinet` verifica os três tamanhos em um mundo isolado. O cenário `terminal` testa a carga dos dois isótopos e o bloqueio do terminal sem a janela. Ele começa sem CPUs físicas, solicita 64 blocos de diamante em 64 CPUs, corta a energia com todas ocupadas, pausa a fila durante a montagem, confere o saldo na célula e alterna a capacidade de dois cabos com nove consumidores cada. Para reproduzir o teste em um mundo descartável, passe em `biofuelSeed` o caminho de um mundo de QA 26.1.2 contendo level.dat e data/minecraft/world_gen_settings.dat.

```sh
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=terminal -PwithAE2 -PbiofuelSeed=/caminho/para/QA -PbiofuelPreviewDir=build/qa-me runClient
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=orders -PbiofuelSeed=/caminho/para/QA -PbiofuelPreviewDir=build/qa-pedidos runClient
```

## Gerador Térmico

Parâmetros fixos: 8.000 FE de reserva, 4.000 mB de lava e 32 FE/t de exportação. Geração máxima de 8 FE/t (carvão), 12 FE/t (lava) ou 16 FE/t (fontes simultâneas), antes do ramp-up térmico. Carvão fornece 1.600 ticks × 12 TU (19.200 TU); lava fornece 24 TU/mB a cada dois ticks (24.000 TU por balde). A conversão consome 1 TU/FE acima da energia térmica equivalente à temperatura ambiente. A recuperação mostrada é `FE gerada ÷ TU total removida da câmara`, limitada a 100%; portanto, conta conversão e dissipação do corpo, não representa eficiência de Carnot nem rendimento total do combustível. O buffer cheio interrompe a alimentação de novas fontes; o calor já armazenado ainda pode gerar até a temperatura se aproximar do ambiente.

O modelo parte de [design/thermal_generator.bbmodel](../design/thermal_generator.bbmodel), editável no Blockbench sobre um atlas de 64×64. `tools/generate-thermal-generator.ps1` reproduz o atlas, os modelos Java (idle e ativo) e o bbmodel de forma determinística, com os mesmos bytes a cada execução; `./gradlew verifyThermalGeneratorModel` confere UVs, variantes, texturas, item e traduções. O Gerador Térmico integra JEI (combustíveis e devolução de balde), Códice, portas de energia/itens e tanque de lava apenas na face superior. No editor de Engenharia o bloco é posicionado como visual, sem simular a conversão de combustível. Capturas reais e limitações estão em [QA do Gerador Térmico](qa/thermal-generator.md).

## Aplicação por família

Prensa, britador, serraria elétrica, fundidora e fornalha usam a composição de processo. O Gerador a Combustão e o Termoelétrico compartilham `QuiGeneratorScreen`, com ponteiro, séries e diagnósticos. A cuba e o gerador de biocombustível usam `BiofuelScreen` com a composição de conversão. O analisador de rede mantém o mapa de condutores e gráficos sobrepostos. A bancada de ensaios mantém a superfície científica e usa abas do tablet nos controles. Engenharia, pesquisas e Códice conservam os temas aprovados. Equipamentos operados no mundo continuam apresentando telemetria nos óculos.

A tela de contêiner usa uma superfície lógica de 416 × 282. Os slots do jogador começam em (128, 200) e a barra rápida em (128, 258), com passo de 18. Transforme tanto o ponteiro quanto o desenho ao reduzir a escala. Use a fonte do Minecraft e as traduções de pt_br e en_us para títulos, comandos e diagnósticos.

O modo da face é definido no servidor. Aponte a porta em coordenadas de mundo, confira o tipo de recurso e aplique o limite físico antes da transferência. O gerador térmico exporta para a rede de cabos. Seu histórico usa 60 médias reais de 100 ticks e apresenta janelas de 30 s, 1 min e 5 min. As séries registradas são geração, energia exportada, temperatura, reserva FE, energia térmica armazenada e calor de combustível. Séries sem amostras ficam vazias; o gráfico não deve fabricar valores para preencher intervalos. O tooltip da amostra deve mostrar o valor e a unidade correspondentes ao canal selecionado.


## Leitura no chão de fábrica

Use ferro fosco, latão e cobre nas molduras, fundo de esmalte claro nos instrumentos e lâmpadas pequenas com texto. A prévia 3D do painel usa o mesmo movimento e o mesmo nível de líquido do bloco. Os óculos complementam o que já se vê na máquina. Ao segurar Shift, identifique a porta sob a mira e a função daquela face. O Códice continua com seu próprio tema.

Ao trocar de aba, chame `hideMachineSlots` sempre que um espaço de máquina desaparecer. A mudança de visibilidade é local ao menu de cada jogador. O servidor continua validando o bloco, a distância e a ação. Com os espaços ocultos, Shift + clique move apenas entre mochila e barra rápida. Ao voltar à aba principal, testar de novo a transferência para a máquina. A [linha de biocombustível](OFICINA_BIOCOMBUSTIVEL.md) inclui testes com cliques reais em duas escalas de interface.
