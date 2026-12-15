# Quantum Industries — Da cratera ao Cérebro de Matriosca

O roteiro começa com um livro encontrado numa cratera. O jogador aprende a medir o que tem nas mãos, a mover uma oficina com água, a distribuir recursos por uma fábrica e a ensinar essa fábrica a atender um pedido que consegue conferir peça por peça. A segunda transmissão recupera o registro da cratera e autoriza um último empreendimento. O desfecho é construir e operar o **Cérebro de Matriosca**, uma IA industrial distribuída em três camadas de estruturas orbitais representadas por construções de Minecraft. A instalação recebe um objetivo de manutenção, escolhe rotas autorizadas e termina a operação mesmo quando um posto sai de serviço.

**No mod** marca o que existe na versão em desenvolvimento, inclusive pilotos em validação. **Planejado** marca objetivos documentados. **Proposta** marca invenções deste roteiro, inclusive a narrativa, os ensaios de aceitação futuros e as peças do epílogo. A ordem de construção ao fim de cada capítulo descreve etapas de implementação e validação do mod.

A produção avança à medida que você obtém materiais, fabrica componentes e monta a infraestrutura de cada máquina. O Códice orienta a fabricação e a operação. As trilhas deste roteiro agrupam sistemas por tema. O Analisador de Materiais atual é a bancada empírica legada e fica fora da jornada inicial. Sua remodelagem e seu reposicionamento estão planejados para a **Era 3**. [Registros científicos e compatibilidade](../RESEARCH_SYSTEM.md).

Mineração e exploração, silvicultura, pecuária, coleta de recursos de criaturas e equipamentos pessoais são cinco caminhos opcionais de abastecimento e especialização. O jogador pode fazê-los à mão, montar uma oficina dedicada ou delegar parte do trabalho à fábrica. O computador, a segunda transmissão e a Matriosca aceitam estoques fornecidos manualmente. Os grandes multiblocos de geração e pesquisa oferecem rotas de escala e precisão com seus próprios custos e produtos.

## Prólogo — O cofre de impacto

O jogador encontra o Códice Quantum Industries no Quantum Vault, numa cratera rasa no Overworld. A primeira missão cabe entre a cratera e um abrigo de madeira. O registro da chegada introduz uma mensagem que ganha significado e função conforme a oficina aprende a medir, transmitir e fabricar.

### O que ficou no chão

No protótipo, o primeiro ingresso no Overworld dispara a colocação do `quantum_vault`, com uma depressão marcada por rocha escura e magma. O evento coloca **um Códice no estoque compartilhado do cofre**. Ele acontece uma vez por mundo, perto da posição de quem entra no Overworld, e altera os blocos da área do impacto. A proteção de construções e o resgate individual são trabalhos futuros. Quem chegar depois pode usar um exemplar emprestado ou fabricar o próprio com livro, cobre e dois papéis.

> **Códice · Registro de chegada 01**
>
> Impacto confirmado. O cofre abriu e a antena partiu. A última leitura inteira foi salva aqui. Se encontrar este registro, reúna madeira, pedra e ferro. Monte uma oficina e descubra o que consegue mover com a água. Guarde o registro. Quando tiver duas pontas no ar, tente devolvê-lo.

O texto do primeiro registro proposto fica associado à cratera no servidor. Uma cópia aparece no Códice quando o jogador recupera o livro ou consulta suas anotações, inclusive depois de perder o item original. A primeira tarefa é ler a nota, reunir madeira, pedra e ferro e preparar espaço para a Bancada de Conformação. O explorador pode visitar a cratera antes de buscar minério para as primeiras chapas. Quem prefere construir pode montar o abrigo e fabricar a própria cópia do Códice.

O rodapé proposto do Registro 01 convida o jogador a notar o que existe perto do abrigo. Uma ravina oferece pedra e minério. Uma borda de mata rende madeira e mudas. Uma planície permite trazer animais com alimento. Ao anoitecer, exposição e escuridão ajudam a escolher onde lutar pelo primeiro osso, fio ou pólvora. Uma bancada e ferramentas comuns bastam para experimentar todas essas opções, que mais tarde ganham usos industriais.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Quantum Vault (`quantum_vault`) | Bloco | No mod | Colocado pelo evento de chegada no Overworld. Interaja para acessar o estoque. | Um Códice inicial no estoque compartilhado. |
| Códice Quantum Industries (`quantum_guidebook`) | Item | No mod | Retire do cofre ou fabrique pela receita disponível. Abra o índice ou consulte uma máquina documentada mirando nela com o Códice, agachado. | Instruções, capítulos de pesquisa e acesso às receitas. |
| Registro de chegada 01 | Documento do Códice | Proposta | Consultar a entrada do mundo vinculada à cratera. | Primeira orientação e conteúdo que será retransmitido no epílogo. |

### Aceite e ordem de construção

1. Integrar cofre, caminho recuperável para o Códice e primeira página orientada às receitas reais. Validar reabertura do mundo e primeira leitura por duas pessoas depois da retirada do único livro do cofre.
2. Acrescentar o Registro 01 recuperável, com localização acessível e alternativa para saves antigos. Testar a colocação perto de construções, a repetição após reinício e a entrada simultânea. A versão proposta para mundos antigos oferece acesso ao registro sem abrir uma cratera na base.
3. Acrescentar a cena cosmética de impacto depois que entrada, recuperação e persistência passarem. O marco jogável termina quando o jogador fabrica a primeira chapa na Bancada de Conformação.

## Oficina — Da conformação ao dínamo

O jogador passa da madeira cortada à mão a uma linha de serraria movida a água. O jogador aprende na prática a conformar metal, alinhar eixos e encontrar uma queda d’água capaz de mover a serraria. A oficina termina com um dínamo que converte trabalho mecânico em uma primeira reserva elétrica.

### Da primeira chapa à primeira carga

> **Códice · Caderno da oficina**
>
> Escrevi “a roda gira” cedo demais. Ela girava sozinha. Acoplei a serraria e parou. Mudei a queda da água para a borda e ensaiei com uma tora só. Seis tábuas saíram do outro lado. Agora posso dizer o que a roda consegue mover.

1. Reúna madeira, pedra e ferro. Use o livro de receitas ou o JEI para montar a Bancada de Conformação e o martelo. Trabalhe os primeiros lingotes para obter as chapas da oficina.
2. Use as chapas para construir a Serraria Mecânica. Comece pela manivela. Instale a roda-d’água junto de água corrente e alinhe o eixo. Passe uma tora pela frente e retire seis tábuas da espécie correspondente pela traseira. Instale esteiras depois que o corte manual e o acionamento hidráulico funcionarem.
3. Produza a estrutura e os componentes do Dínamo Manual conforme a receita. Fabrique o dínamo e registre 12 FE num acionamento aceito. Em modo mecânico, alimente-o pelo eixo, com a manivela retirada, e confirme produção de até 1,5 FE/t nas condições previstas.

No Overworld, **18 minérios somam 36 blocos** de pedra e ardósia. Reúna estanho e zinco para bronze e latão, e chumbo para armazenamento elétrico futuro. A Bússola de Prospecção indica rumo e intensidade aproximados para reservas naturais de carvão, cobre, ferro, estanho e zinco em chunks carregados.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Bancada de Conformação e martelo | Bloco e item | No mod | Trabalhar lingotes a golpes. | Chapas para armações, máquinas e peças de bronze. |
| Serraria Mecânica | Máquina | No mod | Tora, manivela ou movimento fornecido pelo QKS, saída livre. | Seis tábuas da espécie por tora. |
| Roda-d’água, eixos e caixa de transmissão | Fonte e transmissão mecânica | No mod | Posicionar a roda junto à água em movimento e alinhar portas mecânicas. | Trabalho de rotação para serraria, esteiras e dínamo. |
| Esteira Mecânica | Transporte | No mod | Alimentação por eixo lateral e conexão com estoques ou máquinas compatíveis. | Itens visíveis em trânsito. A esteira retém a carga se a saída encher. |
| Britador de Mandíbulas e Forno de Ligas a Fole | Máquinas | No mod | Britador usa manivela ou eixo. Forno aceita metais e usa combustível e fole. | Pós beneficiados e ligas de oficina. Cobre e estanho dão bronze. Cobre e zinco dão latão. |
| Dínamo Manual | Conversor | No mod | Giro manual aceito ou trabalho de eixo pelo QKS. | FE no terminal elétrico e reserva interna de até 240 FE. |
| Moedor Manual, farinha, massa e Pão Rústico | Máquina e itens | No mod | Moer trigo, misturar duas farinhas com água e assar a massa. | Rota de comida com dois trigos por pão. Validação de integração permanece aberta. |
| Guincho Gravitacional e Tambor de Mola | Armazenamento mecânico | No mod | Erguer contrapeso ou tensionar mola antes de liberar trabalho. | Sustentar picos curtos da oficina. |
| Bolsa de Minérios | Equipamento pessoal | No mod | Equipar a bolsa e ativar a coleta opcional durante a extração. | Nove espaços dedicados para trazer amostras e minérios à oficina. |
| Martelo de Mineração | Ferramenta | No mod | Usar em blocos compatíveis e alternar entre um bloco e a área de 3×3. | Abrir uma galeria e alcançar veios com menos operações individuais. |
| Bancada Portátil | Equipamento pessoal | No mod | Abrir a grade de fabricação 3×3 em viagem. | Montar ferramentas e peças no posto de extração. |

### Da mina ao galpão

Use a Bolsa de Minérios, o Martelo de Mineração e a Bancada Portátil para preparar uma expedição curta sem montar outra oficina. A bússola orienta a procura, a ferramenta abre uma galeria e a bolsa ajuda a trazer minérios separados. Um objetivo concreto é voltar com estanho para bronze e chumbo para a primeira reserva elétrica. Ao trabalhar cobre ou chumbo bruto no Britador de Mandíbulas, uma unidade rende dois pós purificados. Funda os pós em lingotes ou reserve os de cobre para um forno de ligas. Quem prefere percorrer cavernas pode montar a oficina junto da mina. Quem já tem base pode transportar só o minério e centralizar o beneficiamento.

### Recursos de partida e escolhas de campo

1. **Mineração e exploração.** Marque a entrada da galeria e colete uma amostra de cada veio que aparecer. O Martelo Geológico indica a intensidade de amostras próximas. A Bússola de Prospecção ajuda a voltar à região com reservas naturais em chunks carregados. Use picareta comum se a galeria for estreita. A bolsa e o martelo de mineração rendem viagens mais longas, com mais espaço e trabalho por passada.
2. **Silvicultura.** Corte um pequeno talhão, recolha as mudas quando a folhagem as soltar e replante com espaço compatível com a espécie. A serraria transforma as toras em tábuas. O Britador de Mandíbulas transforma toras, tábuas ou bambu em polpa, que pode virar papel. Na proposta, registre quantas mudas voltaram ao talhão antes de mandar sobras para a oficina.
3. **Pecuária.** Comece com um cercado e alimentação manual. Trigo atrai e reproduz bovinos e ovinos. Sementes servem às galinhas. Leite por balde, lã por tesoura e ovos coletados do piso dão produtos sem abater o rebanho. Carne e couro vêm de abate manual. Guarde casais e alimento para as próximas crias antes de contar com fornecimento regular.
4. **Coleta de criaturas.** Uma câmara simples com corredores iluminados do lado de fora permite enfrentar zumbis, esqueletos e aranhas que surgirem pelas regras normais de Minecraft. Separe manualmente ossos, flechas, fios e carne podre. O osso vira farinha de osso para o talhão e o fio serve para fabricar cordas e itens de transporte. A XP inicial vem do combate elegível no jogo.
5. **Equipamento de campo.** Comece com ferro e uma peça pessoal adequada à rota. O Capacete de Mineração ilumina a visão do operador. A Picareta de Impacto leva uma reserva de mola armada. Para exploração, o conjunto proposto troca um encaixe de proteção por alcance do gancho ou capacidade da bolsa. Para produção, a braçadeira de impacto reduz interrupções no uso da ferramenta pesada. O jogador pode levar ferramentas comuns separadas e pagar o custo em espaço de inventário.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Martelo Geológico e Bússola de Prospecção | Instrumentos | No mod | Amostrar a região e consultar direção e intensidade aproximadas dos depósitos naturais em chunks carregados. | Indício para escolher onde explorar manualmente. |
| Capacete de Mineração e Picareta de Impacto | Armadura e ferramenta | No mod | Equipar o capacete e armar a mola da picareta manualmente ou com o Tambor de Mola. | Luz pessoal e trabalho de mineração armazenado. |
| Bloco de Manejo Florestal | Marcador | Proposta | Montar em madeira e papel, marcar o perímetro e preencher a reserva com mudas da espécie escolhida. | Contagem local de madeira e mudas e referência para recolher e replantar à mão. |
| Inventário do Criador | Quadro de manejo | Proposta | Fabricar com placas de madeira, papel e uma grade. Registrar espécie, alimento, adultos e crias no cercado marcado. | Meta de reserva de adultos e alimento para orientar coleta manual. |
| Traje de Oficina | Família de armadura | Proposta | Montar couro e chapas de ferro. Configurar um encaixe de cada vez para proteção, transporte ou mobilidade. | Proteção e utilidade pessoal alinhadas à rota escolhida. |
| Braçadeira de Impacto | Upgrade de ferramenta | Proposta | Instalar couro e uma mola em ferramenta de impacto compatível com um encaixe. | Menor interrupção ao minerar em sequência, com consumo de reserva por golpe ampliado. |

### Onde procurar quando a oficina para

Se a roda para com a máquina acoplada, confira a água em movimento e a carga nos Óculos de Inspeção. Se o eixo gira e a lâmina fica parada, confirme o alinhamento da porta e a existência de insumo. Se a tora já entrou e nenhum item atravessa a linha, esvazie a saída e inspecione o sentido da esteira. Uma bancada pequena funciona à manivela. Uma oficina permanente pode usar queda d’água e armazenamento mecânico. Quem prefere agricultura pode usar a linha de farinha e pão para experimentar o mesmo ciclo de moagem, estoque e processamento.

### Aceite e ordem de construção

1. Validar a partida em sobrevivência com materiais obtidos no mundo. Fabricar as primeiras chapas na Bancada de Conformação, serrar uma tora à manivela e gerar os primeiros FE no Dínamo Manual. Começar com um perfil novo e confirmar que receitas e operação ficam disponíveis desde o início.
2. Validar a oficina hidráulica do QKS com uma tora entrando, seis tábuas no baú e o dínamo registrando FE. Incluir desalinhamento, esteira bloqueada e reinício com item em trânsito. Depois, expandir para o beneficiamento e as rotas opcionais.

## Indústria — Energia, logística e produção

A oficina ganha duas linhas úteis por si mesmas. A térmica produz calor e vapor para trabalhar materiais ou mover um eixo. A elétrica gera, armazena e distribui FE para prensas, serrarias e fundição. Cada recurso tem seu próprio caminho, e os instrumentos mostram onde a fábrica deixou de produzir.

### A mesma encomenda em duas oficinas

> **Códice · A fábrica fechou no segundo lote**
>
> O manômetro tinha pressão e a prensa tinha energia. A caixa de saída estava cheia. Separei as leituras por linha e pus um baú em cada produto. Hoje, quando a produção para, eu sei onde colocar a mão primeiro.

**Linha térmica.** Aqueça um lingote e prense enquanto ele está trabalhável. Os estudos de recozimento, transferência de calor e hidrostática explicam as condições do processo. Para fabricar sem manivela, leve água por duto de líquido à caldeira e combustível por esteira ou tubo de itens. O vapor sai pela frente da caldeira, entra pela traseira do motor a vapor e vira trabalho no eixo do QKS. Uma caldeira entrega 10 unidades de vapor por tick. O motor a vapor usa até 10 unidades por tick para fornecer trabalho ao eixo. Use o duto de gás para transportar vapor e reserve a tubulação de líquido para a água. Ramificar o duto dá acesso a mais motores, mas a oferta continua limitada pela caldeira.

**Linha elétrica.** Comece com dínamo e acumulador, leve FE por cabos e use a Prensa Eletromecânica ou a Serraria Elétrica, que entrega oito tábuas e uma polpa por tora compatível em 40 ticks a 3 FE/t. No Códice, o estudo de **Efeito Joule** liga Indução, Trefilação e Transferência de Calor ao aquecimento resistivo da Fornalha Elétrica. A rota de produção de bronze pode continuar no forno a fole ou migrar para a Fundidora de Ligas Elétrica. A mesma fábrica pode usar roda-d’água, vapor ou a Turbina Eólica para mover o alternador. A turbina gira dia e noite conforme o vento, fornece até 40 UM de acionamento nas condições do piloto e freia se as pás estiverem obstruídas. O alternador precisa de 24 FE de excitação inicial e entrega até 8 FE/t líquidos na faixa de 50–60 RPM.

### Geração de energia

O **Gerador a Combustão** é uma rota direta para obter FE. Usa combustíveis sólidos compatíveis, lava ou os dois juntos. Os limites nominais são 6, 8 e 10 FE/t, respectivamente. A potência efetiva depende da operação. O tanque aceita até 4.000 mB de lava por balde ou duto refratário. A reserva guarda 2.400 FE, entrega até 32 FE/t e pausa o consumo quando enche. Separe esses valores dos 50.000 FE do Acumulador Chumbo-Ácido.

O **Gerador Termoelétrico** aproveita a diferença entre fontes quente e fria em lados opostos e entrega até 6 FE/t. O **Motor Elétrico** usa FE para mover um eixo QKS. A caldeira com motor a vapor e a turbina ligada ao alternador são outras rotas físicas de geração. Escolha a fonte conforme os recursos e a carga da fábrica.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Gerador a Combustão | Máquina | No mod | Usar combustível sólido compatível e alimentar o tanque com lava por balde ou duto refratário. | FE para cabos e equipamentos adjacentes, com reserva de 2.400 FE. |
| Gerador Termoelétrico | Máquina | No mod | Colocar fontes quente e fria em lados opostos. | Até 6 FE/t conforme o par e as condições térmicas. |
| Motor Elétrico | Máquina | No mod | Fornecer FE e alinhar o eixo à porta mecânica. | Movimento para máquinas QKS. |

### Dois usos para a primeira carga de minerais

- **Reserva para a oficina.** Leve pó de enxofre ou lápis-lazúli, um frasco e 1.000 mB de água à Cuba de Decantação. Recolha o Concentrado de Eletrólito Galvânico e o sedimento em saídas separadas. Use o concentrado junto de chapas de cobre e chumbo para fabricar um acumulador galvânico. Confirme uma prensagem com a energia reservada depois de desligar a fonte primária.
- **Liga de temperatura alta.** Faça dois lotes iguais no Forno a Fole, com fluorita em um deles. A fluorita do jogo reduz em 40 o limiar de calor relativo do lote complexo. Observe se o forno alcança a condição de trabalho mais cedo. Halita na cuba segue uma receita distinta que produz reagente ácido engarrafado e sedimento. Essa conversão é uma abstração do jogo.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Forja de Recozimento e Trefiladora de Bancada | Máquinas | No mod | Forja usa fonte térmica e fole. Trefiladora recebe chapa compatível e usa manivela ou FE. | Lingote temporariamente trabalhável e fios para bobinas. |
| Caldeira, Motor a Vapor e Bomba Peristáltica | Máquinas | No mod | Alimentar bomba e caldeira, encaminhar água e combustível às entradas, ligar saída de vapor ao motor. | Vazão de água, vapor limitado por produção e trabalho mecânico. |
| Turbina Eólica e Alternador Eletromagnético | Fonte e conversor | No mod | Liberar área das pás, alinhar eixo, fornecer excitação elétrica ao alternador. | Movimento variável e até 8 FE/t líquidos do alternador na faixa nominal. |
| Pilha de Volta e Acumulador Chumbo-Ácido | Fonte e armazenamento | No mod | Posicionar a pilha e usar a saída inferior ou conectar uma fonte ao acumulador. | Pilha de 5.000 FE com saída de 4 FE/t. Acumulador de 50.000 FE com limite de transferência de 256 FE/t. |
| Barramento, conduíte isolado e interruptor | Distribuição | No mod | Configurar terminais elétricos por face e abrir ou fechar o circuito. | Transferência sujeita aos limites dos trechos, com reserva apenas nos equipamentos. |
| Tubos de itens, líquidos e gases, ejetor e classificador | Logística | No mod | Escolher meio e porta compatíveis. Ajustar as faces com a Chave de Configuração. | Itens separados por destino, líquidos pelo circuito hidráulico e gases por duto vedado. |
| Prensa, Fornalha, Fundidora de Ligas e Serraria Elétrica | Máquinas | No mod | Entregar FE, insumos válidos e espaço no estoque de saída. | Chapas, peças processadas, ligas e oito tábuas por tora na serraria. |
| Estação de Engenharia Industrial e Planta Industrial | Bloco e documento | No mod | Projetar em coordenadas locais, simular máquinas suportadas e exportar com papel. | Lista de materiais e projeção orientada para construção manual. |
| Óculos de Inspeção, Chave de Configuração e Analisador de Rede Elétrica MK1 | Instrumentos | No mod | Inspecionar blocos e faces. Ligar o MK1 a um cabo. | Vazão, reserva, perdas, gargalos e controle da passagem por face. |
| Cuba de Decantação | Máquina química | No mod | Receber água, frasco e pó ou mineral compatível. | Concentrado galvânico ou reagente ácido, conforme a receita, e sedimento. |
| Concentrado de Eletrólito Galvânico | Reagente | No mod | Separar na cuba a partir de água, frasco e pó de enxofre ou lápis-lazúli. | Ingrediente de armazenamento galvânico e recondicionamento da Pilha de Volta. |
| Fluorita | Mineral e insumo | No mod | Minerar e adicionar como fundente opcional ao Forno a Fole. | Lote complexo com limiar de calor reduzido. |
| Ácido Clorídrico Diluído | Reagente | No mod | Seguir a receita ficcional da cuba com sal-gema, água e frasco. | Reagente engarrafado e registro da rota de química mineral. |

### Portas, equipes e verificação

Ao parar um lote, confira estoque de entrada e de saída, orientação, modo da face e energia medida no equipamento. Em cabos, observe FE/t e saturação do trecho. Em vapor, compare a produção da caldeira com o consumo. Em líquidos, uma face em Puxar exposta ao ar pode interromper a sucção. Uma ponta de tubo em Empurrar junto da entrada de uma máquina entrega o recurso, enquanto Puxar junto da saída retira o produto permitido. A mesma planta comporta uma bancada de produção sob demanda ou um galpão com turnos, reserva e linhas paralelas.

O Analisador de Rede Elétrica MK1 está no protótipo e aguarda o aceite em cliente e servidor. Para a oficina, confira simultaneamente a leitura do instrumento e o saldo dos equipamentos do circuito.

A Bancada de Engenharia Mecânica e a Estação de Engenharia Industrial abrem direto em Projetos. O autor edita a planta original. Compartilhamento concede leitura. O leitor pode tirar uma cópia privada e seguir editando essa cópia após eventual revogação do acesso ao original. Em equipe, alguém pode desenhar a linha e outra pessoa montar e operar os blocos com autorizações próprias. O mapa descreve relações físicas e oferece receitas do servidor sob demanda. O simulador cobre instalações selecionadas, como serraria e geração mecânica/elétrica. Os testes de líquido, vapor e pneumática do roteiro exigem blocos reais.

### Cinco rotas depois da oficina

#### Mineração e exploração

Fabrique uma mineradora de bancada com aço, uma cabeça de corte de ferro e um módulo de transmissão. Posicione a base sobre uma área de 5×5 blocos e marque uma profundidade de até 24. A máquina precisa de FE, espaço na saída e blocos elegíveis já em chunks carregados. Ela retira um bloco real por operação, cobra desgaste da cabeça e entrega o drop permitido para a ferramenta instalada. Recusa rochas que a cabeça não pode quebrar, estruturas protegidas, blocos com inventário e alvos fora da área. Tubos separam minério para o britador e rocha para construção. Pare o equipamento e continue com a picareta quando um veio passa da coluna ou a extração do resíduo encarece o lote.

#### Silvicultura

Use a Serra Portátil para derrubar árvores reconhecidas. O coletor proposto recolhe toras, gravetos e mudas de um talhão de até 7×7 marcado pelo dono. Depois de uma queda autorizada, ele replanta nas posições válidas apenas com mudas do estoque reservado. Enquanto uma muda cresce, a esteira pode levar madeira de outro talhão, ou o operador pode alimentar a serraria à mão. O controlador para a colheita automática se acabar a reserva de mudas e mantém madeira e mudas em saídas diferentes. A Foice Mecânica colhe culturas maduras e pode replantá-las com sementes do inventário. Esse alimento abastece o cercado e a polpa da madeira abastece papéis industriais.

#### Pecuária

Equipar um cercado com o alimentador cria um ciclo de reposição. Selecione a espécie, limite de adultos e reserva de alimento. O aparelho alimenta pares elegíveis até a capacidade configurada, respeitando o tempo de crescimento das crias. A coleta básica recolhe ovos do chão e usa baldes e tesouras fornecidos pelo jogador para leite e lã. Cada produto sai por uma rota de itens. Carne e couro continuam disponíveis por coleta manual, com retirada de adultos acima da reserva. Observe o consumo de trigo e a ocupação do cercado antes de ampliar a linha.

#### Coleta de criaturas

Acople uma triagem a uma mobtrap construída com blocos do Minecraft. Corrente d’água ou portas guiadas encaminham entidades elegíveis. O filtro por tipo aceita, por exemplo, zumbis, esqueletos ou aranhas e desvia os excluídos. Em modo assistido, o jogador finaliza o combate e o coletor separa os drops do piso por tag. Uma baia cheia interrompe a admissão e a sala respeita as regras de surgimento do mundo. O osso vai ao talhão, o fio segue à oficina e a carne podre pode entrar na rota industrial de couro existente. O combate manual continua disponível fora da estrutura.

#### Equipamento de campo

Fabrique variantes do Traje de Oficina com couro e chapas de aço ou de invar. Escolha uma função por peça. O peitoral reforçado protege e pesa na mobilidade. O arnês carrega ferramentas e dá espaço sem reforçar a placa de proteção. As botas de tração reduzem escorregamento, enquanto as de avanço ajudam a atravessar terreno e gastam mais carga. Na ferramenta, escolha cabeça cortante para madeira, bico reforçado para rocha ou acabamento de precisão para fabricação. Compare durabilidade, consumo e tolerância ao calor antes de trocar. O conjunto de ferro e as ferramentas sem módulos continuam reparáveis na oficina comum.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Mineradora de Coluna | Máquina | Proposta | Montar com aço, cabeça de corte e transmissão. Demarcar coluna, fornecer FE e recolher o material. | Rocha e minérios realmente extraídos, com pausa por proteção, desgaste ou saída cheia. |
| Cabeça de Corte | Peça de desgaste | Proposta | Instalar cabeça de ferro para rochas comuns ou reforçada de aço para alvos mais exigentes. | Define a classe de bloco removível e o custo de cada passada. |
| Serra Portátil e Foice Mecânica | Ferramentas | No mod | Cortar troncos ou árvores reconhecidas. Colher culturas maduras e replantar com sementes do inventário conforme configuração. | Madeira e colheita manual ampliadas. |
| Coletor Florestal | Máquina | Proposta | Usar aço, correia e balde coletor no talhão marcado. Fornecer trabalho do QKS, água se exigida pela espécie e mudas na reserva. | Coleta de produtos presentes e replantio até a reserva esgotar. |
| Alimentador de Cercado | Máquina | Proposta | Montar madeira, funil e chapa. Configurar espécie e lotação. Abastecer com alimento e FE para os ciclos. | Reprodução controlada por capacidade e reserva do rebanho. |
| Módulo de Coleta Pecuária | Máquina | Proposta | Instalar em cercado autorizado. Fornecer baldes, tesouras e espaço de saída. | Leite, lã ou ovos em inventários, com desgaste ou recipiente conforme a operação. |
| Filtro de Triagem de Criaturas | Bloco de logística | Proposta | Montar grades, placa de pressão e redstone. Escolher tipos permitidos e ligar duas saídas. | Direcionamento de mobs Minecraft já presentes, com desvio de excluídos. |
| Coletor de Drops | Máquina | Proposta | Receber itens soltos na câmara, filtrar por tag e descarregar em baús. | Drops rastreáveis para agricultura, couro e componentes. |
| Placas de Traje, Arnês e Botas Modulares | Armaduras e upgrades | Proposta | Combinar couro, aço ou invar com um módulo por peça. | Escolha entre proteção, transporte, tração e mobilidade. |
| Cabeças de Ferramenta Modulares | Upgrades | Proposta | Trocar na bancada uma cabeça de corte, mineração ou precisão. | Trabalho mais eficiente na família escolhida e custo de desgaste próprio. |

### Biocombustível a partir das sobras da oficina

A rota liga as sobras da fazenda e da Serraria Elétrica à rede de energia da oficina. A serraria produz uma polpa de madeira por operação, além das oito tábuas.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Cuba de Biomassa | Máquina | No mod | Insira sementes ou polpa pelo topo e água pela esquerda. | A cada cinco segundos, usa uma sobra e 250 mB de água para produzir 250 mB de combustível e um resíduo. |
| Biocombustível | Fluido | No mod | Ajuste o duto de vidro conectado à saída direita da cuba para **Puxar**. | Entra pelo lado esquerdo do gerador. |
| Gerador a Biocombustível | Máquina | No mod | Conecte o duto à esquerda e o cabo de cobre à direita. | Gera 6 FE por mB e pausa quando a reserva interna enche. |
| Resíduo Orgânico | Item | No mod | Recolha pela saída frontal da cuba. | Subproduto separado do combustível. |

### Aceite e ordem de construção

1. Fechar os dois percursos curtos em survival. Testar a caldeira com ramificação, contabilizando reservas, dutos e consumo dos motores. Testar a linha FE com carga, perda e saída cheia. Demonstrar um lote antes de ligar as duas linhas.
2. Integrar inspeção e projetos. Executar `bash tools/verify-engineering.sh` com Java 25 para validar autorização, cópia, orientação, persistência e conservação nos adaptadores atuais. Realizar o teste de construção e operação com dois jogadores, incluindo revogação, chunk descarregado e proteção dos estudos individuais.
3. Prototipar cada rota opcional isoladamente. Medir um lote de minério, uma colheita com reposição de mudas, um cercado no limite de capacidade, uma câmara com filtro invertido e dois equipamentos da mesma família com upgrades diferentes. Conferir que os recursos manuais entram nas mesmas cadeias industriais. Para o biocombustível, confirmar a pausa com a reserva cheia e avaliar o rendimento em survival.

## Eletrônica — Sinais, controle e gases

A primeira estação fora da base informa o estado de um acumulador por rádio. A oficina fabrica seus primeiros circuitos, lentes e controlador com insumos produzidos na oficina. A expansão proposta usa essas peças para controle, transmissão de energia sem fio, refrigeração e separação de gases. O reator ficcional oferece uma rota opcional de geração em grande escala.

### Da estação da mina à primeira coluna fria

> **Códice · Posto da mina, 06h10**
>
> O painel voltou a carregar antes que a luz chegasse ao fundo do poço. Vi a reserva subir pelo rádio. À noite, o posto ainda respondeu. Quando a leitura sumir, primeiro descubra se o posto perdeu energia ou se você perdeu o posto.

1. Instale um **Painel Solar** sobre o acumulador da mina, com céu livre. Ele entrega pela face inferior até **24 FE/t** sob sol direto, varia com iluminação e deixa de gerar à noite ou sob cobertura opaca. Monte duas **Torres de Rádio Industrial** em chunks carregados da mesma dimensão, separadas por até **32 blocos**. Selecione TX e RX, use a mesma frequência e ajuste o azimute em passos de 22,5°. Com transmissoras concorrentes, o receptor escolhe a telemetria pelo sinal mais forte. O piloto transmite a intensidade de redstone e a carga do acumulador adjacente ao TX, sem custo de FE.
2. Na expansão proposta, monte ao lado do primeiro coletor atmosférico um circuito com sensor de pressão e temperatura e controlador. O controlador abre o lote quando há espaço no tanque de saída e reserva suficiente. Se a leitura vence, ele suspende a alimentação e mostra a condição que causou a parada. O operador pode retomar no painel local.
3. Comece no Overworld com mistura inspirada em N₂, O₂, Ar e traços de CO₂. Filtre a mistura, comprima, retire calor no trocador, resfrie por expansão e separe na coluna já fria. Use tanques distintos para cada produto. Compare dois lotes mudando só o resfriamento. O Códice mostra temperatura, vazão e pureza medida e registra as condições de uma separação satisfatória.
4. Leve o mesmo procedimento às dimensões que tiverem perfil configurado. A proposta de campanha usa o Nether como teste de rejeição de calor e filtragem reforçada. No End, o primeiro ensaio pode registrar ausência de perfil coletável e ensinar a consultar o diagrama antes de investir numa planta. Perfis de Nether e End são ficção do mod. Cada estação mede e controla localmente. A equipe leva gases ou relatórios entre dimensões, e o rádio atual opera dentro de uma dimensão.

O painel solar e a torre existem no protótipo. O painel já tem receita com vidro, ferro, sensor de luz solar e fio de cobre. O rádio opera em 16 canais e usa o azimute dos dois lados no cálculo do sinal. Seus capítulos do Códice e suas entradas no Mapa Tecnológico ainda precisam ser integrados. O primeiro painel de operação pode indicar a receita, o lado de energia, a sintonia e o alcance.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Painel Solar e Torre de Rádio Industrial | Fonte e comunicação | No mod | Sol e céu livre para o painel. Duas torres em TX/RX com frequência e alcance compatíveis. | Até 24 FE/t solares, redstone remota e telemetria de carga. |
| Coletor Atmosférico, tanque bruto e purificador | Captação e preparação | Planejado | Conferir perfil dimensional, captar mistura e retirar impurezas com filtro. | Mistura filtrada, com vazão e impurezas registradas. |
| Compressor, trocador e resfriador por expansão | Trem térmico | Planejado | Alimentar com FE, mistura e circuito de rejeição de calor dimensionado. | Corrente nas condições requeridas pela separação. |
| Separador criogênico e tanques de gases | Máquina e armazenamento | Planejado | Inserir mistura condicionada e respeitar temperatura e capacidade a jusante. | Gases moleculares separados para processos industriais e dissociação futura. |
| Sonda de Processo | Instrumento | Proposta | Encaixar em linha compatível e amostrar pressão e temperatura. | Leituras locais com idade e validade. |
| Controlador de Lote Frio | Controle | Proposta | Receber um Controlador de Processo, leituras e limites escolhidos pelo operador. Acionar a alimentação do lote. | Comandos de partida e pausa, com motivo da última transição. |

### A primeira placa que decide sozinha

Monte uma **Estação de Eletrônica e Óptica** na bancada comum com quatro chapas de ferro, dois fios de cobre, um vidro e uma alavanca. Ligue-a ao acumulador com cabo de cobre e escolha os processos no seletor local. Todos os materiais do primeiro lote saem do forno, da conformação e da mineração. O rádio serve para comparar leituras depois da montagem. A estação funciona ligada diretamente à rede de FE.

1. Reserve três chapas de cobre e três vidros. Execute três laminações e retire seis placas de circuito virgens. Em seguida, combine cada placa com dois fios de cobre e um pó de redstone na mesma estação. Reserve seis circuitos e três lentes. Para as lentes, use três vidros e três quartzos comuns. Esses quartzos entram como insumo óptico da receita ficcional. O blueprint de material serve à reconstrução de matéria-prima.
2. Use um circuito e uma lente para montar o primeiro controlador de processo, com fio e chapa de ferro. Instale-o na captação, ligue a sonda a uma entrada e a alimentação do lote à saída. Simule tanque cheio pelo controle de teste ou enchendo o reservatório. Observe o desligamento da alimentação e a retomada após liberar espaço e validar uma nova leitura.
3. Guarde os cinco circuitos e duas lentes restantes. Um circuito e uma lente vão para a Câmara de Calibração, e a segunda lente vai para a cápsula do núcleo. Na trilha de automação, um circuito vai para o computador de controle e dois equipam os primeiros adaptadores. O último fica disponível para uma sonda adicional, manutenção ou outro adaptador. O lote inicial completo consome cerca de 2.440 FE nos processos propostos, antes da operação dos equipamentos instalados.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Estação de Eletrônica e Óptica | Máquina | Proposta | Montar com chapas de ferro, fios de cobre, vidro e alavanca em bancada comum. Alimentar por cabo e selecionar a tarefa no painel local. | Produção de placas, circuitos, lentes e controladores antes da rede digital. |
| Placa de Circuito Virgem | Componente | Proposta | Laminar uma chapa de cobre com um vidro por 120 FE na estação. | Duas placas prontas para receber trilhas. |
| Circuito de Controle | Componente | Proposta | Usar uma placa, dois fios de cobre e um pó de redstone por 160 FE na estação. | Um circuito para controlador, calibração, computador ou adaptador. |
| Lente Colimada | Componente | Proposta | Lapidar um vidro e um quartzo comum por 240 FE na estação. | Uma lente para leitura óptica ou alinhamento do núcleo. |
| Controlador de Processo | Bloco de controle | Proposta | Montar um circuito, uma lente, um fio e uma chapa de ferro por 400 FE na estação. | Controle local de entradas e saídas. Pode acionar o lote frio antes do Quantum Computer. |

### Postos, sensores e seleção de lotes

- **Mineração e exploração.** Instale um Marco de Sondagem junto de uma passagem já explorada. O sensor mostra a tendência da família de minérios detectáveis em região carregada e a registra no diário de posto. A proposta usa um módulo de telemetria para mandar reserva, desgaste e estado da mineradora ao abrigo. A torre atual fornece redstone e leitura de carga de um acumulador. Uma rota com martelo geológico e caderno continua possível em regiões onde um enlace fica caro.
- **Silvicultura.** Dê ao controlador um contador de mudas por espécie e um limite de espaço no depósito. Priorize replantio e o fornecimento de madeira à serraria. Restrinja a colheita à faixa sinalizada e adie o corte se a estação perde energia. Quem prefere manejo manual usa a mesma contagem para planejar o turno de corte.
- **Pecuária.** Ligue o quadro de manejo a um sensor de ocupação. Quando adultos e crias alcançarem o limite do cercado, o controlador para de alimentar pares; a coleta de leite, lã ou ovos pode seguir se houver insumos e espaço. Um sinal de estoque baixo pede trigo ou sementes da plantação. O modo manual mantém o contador local para o criador.
- **Coleta de criaturas.** Adicione um Coletor de Experiência ao modo assistido. Ele usa recipientes e recolhe orbes que efetivamente surgiram, em quantidade limitada pelo tanque e pelos eventos válidos de combate. Quando a coleta está desligada, a XP fica disponível como orbe. A madeira, os fios e a redstone que alimentam portas e filtros vêm de estoques separados. Um modo automático pode coletar drops comuns e requer uma regra expressa para qualquer XP atribuída.
- **Equipamento de campo.** Instale um Visor de Campo no capacete para mostrar a última leitura dos postos próximos e o estado da própria ferramenta. Ele gasta carga quando ligado. A bateria reserva um encaixe que poderia receber uma lente de navegação local. Ferramentas elétricas podem levar cabeça de rendimento ou de precisão. Uma Pilha de Volta e peças manuais cobrem a expedição quando a rede perde alcance.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Marco de Sondagem | Instrumento | Proposta | Combinar base de ferro, sensor e controlador. Consultar famílias naturais em chunks carregados da mesma dimensão. | Indicador aproximado por região e registro para prospecção. |
| Sensor de Estoque e Ocupação | Instrumento | Proposta | Ligar a estoque ou zona de manejo autorizada. Configurar recurso, limiar e intervalo de leitura. | Alertas de falta de mudas, lotação e alimentação. |
| Coletor de Experiência | Máquina | Proposta | Recolher orbes reais dentro do alcance, usar FE e armazenar até o limite. | XP resgatável em terminal local, debitada a cada retirada. |
| Visor de Campo | Upgrade de capacete | Proposta | Usar lente, circuito e bateria no encaixe do capacete. | Última leitura de postos, desgaste e estado de carga. |

### Controle e energia sem fio

O rádio dá o primeiro sinal de comando. Na proposta de **Módulos de Telemetria**, um posto envia leituras de nível e recebe comandos locais autorizados. Encher o tanque deve parar a bomba. Se o enlace cair ou a leitura vencer, o controlador pausa e mostra o último estado válido no console.

Outro par, o **Transmissor e Receptor de Energia**, usa um circuito e bobinas para fornecer FE a um posto sem cabo entre as pontas. A fonte conserva seu papel. O transmissor debita FE aceito pela rede, o receptor entrega uma parcela menor e o painel mostra as perdas. Um acumulador no posto mantém a carga por um tempo quando o enlace cai. O teste inicial compara energia extraída, entregue e perdida a duas distâncias dentro do alcance a balancear.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Módulos de Telemetria | Máquina | Proposta | Usar circuito, antena e sensor ligados a dois postos cadastrados. | Sinal de comando e leitura com idade e estado do enlace. |
| Transmissor e Receptor de Energia | Máquina | Proposta | Montar duas pontas com bobinas, circuitos e FE na origem. Parear e ligar a carga no destino. | FE recebido com perdas, medidor de vazão e motivo de pausa. |

### Reator nuclear ficcional — Energia em grandes lotes

A geração em grande escala prevê uma estrutura de **11×11×9 blocos** com carcaça refratária, câmara central de conversão, módulos de isolamento e portas identificadas. Coloque o console na face frontal e conecte portas distintas para insumo, refrigeração, saída FE e resíduo. A formação confere as peças, as orientações, o interior livre e os chunks autorizados. O console mostra a primeira posição incompatível antes de aceitar uma carga. Todas as grandezas e peças do reator abaixo são regras de gameplay ficcionais.

Cada lote consome uma Carga de Núcleo fabricada com redstone, ametista e cerâmica refratária. Reserve espaço no depósito de resíduo, água no circuito de refrigeração e capacidade de recebimento de FE. Uma leitura de estabilidade fictícia no console indica a margem antes de pausar a conversão. Ao encher o depósito, perder água ou interromper a estrutura, o servidor desativa a geração e preserva a instalação. O controlador só credita FE quando o lote avança e contabiliza o resíduo conforme o processamento. Restaure a peça ou a alimentação ausente e confirme a retomada no console. A carga em andamento continua contabilizada pelo mesmo controlador após recarga do chunk.

O aceite pede um lote completo com débito de uma carga, FE registrado no medidor da saída e um resíduo exportado. Retire a alimentação de água durante outro lote, compare as leituras antes e depois da pausa e retome sem repetir o débito. Compare a instalação com eólica, vapor ou energia do End quando a fábrica usa pouca carga. A Matriosca pode operar com uma dessas rotas e acumuladores em paralelo.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Reator Nuclear Ficcional | Multibloco | Proposta | Formar estrutura de 11×11×9 com carcaça, núcleo, módulos de isolamento e portas. Operar com suprimentos e espaço para resíduos. | FE para grandes lotes e resíduo de conversão contabilizado. |
| Câmara e Módulos de Isolamento | Estrutura e peças | Proposta | Construir com blocos refratários, vidro industrial e chapas de aço. Encaixar os módulos indicados na planta. | Geometria verificável e continuidade do lote enquanto a estrutura permanece válida. |
| Console e Portas do Reator | Controle e interfaces | Proposta | Usar circuitos e carcaças. Ligar entradas de carga e refrigeração, descarga de resíduo e saída de FE. | Formação, leitura da margem fictícia e estados de pausa ou retomada. |
| Carga de Núcleo | Item consumível | Proposta | Montar redstone, ametista e cerâmica refratária em estação local. Reservar uma unidade para cada lote. | Insumo ficcional que sustenta um lote gerador. |
| Resíduo de Conversão | Resíduo | Proposta | Retirar da saída dedicada e encaminhar ao depósito de rejeitos. | Produto contabilizado que ocupa capacidade e limita o lote seguinte. |

### Aceite e ordem de construção

1. Estabilizar o protótipo solar e de rádio. Ligar o painel a um acumulador e uma carga consumidora. Demonstrar carga durante o dia, queda da reserva durante a noite, sintonia incorreta, antena fora do alcance e perda do transmissor por descarregamento de chunk. A eólica pode suprir o posto durante a noite.
2. Construir a estação de bancada e conferir as quantidades e débitos do lote de seis placas, seis circuitos e três lentes. Demonstrar o controlador de processo interrompendo e retomando uma carga local com a indicação correta do motivo.
3. Construir um separador de bancada com mistura do Overworld. Fechar o balanço entre gás captado, impurezas, reservatórios, produto e rejeitos. Testar pausa por tanque cheio, pressão fora da faixa e calor acumulado no trocador. Integrar o controlador depois que os bloqueios locais forem legíveis.
4. Expandir o perfil por dimensão e a telemetria futura. Registrar o motivo de coleta zero em dimensão sem atmosfera configurada. O marco desta trilha combina um controlador feito a partir dos insumos da oficina, dois tanques de gases separados e um relatório capaz de orientar outra pessoa pela mesma sequência. Nas rotas opcionais, verificar a queda do enlace sem fio e a formação e a pausa do reator ficcional.

## Quântica — Materiais e fabricação de precisão

O quartzo abre a passagem entre reconhecer um material e saber reconstruí-lo. Uma trilha paralela usa os circuitos, as lentes e a linha criogênica planejada para montar e testar o núcleo do futuro computador. O piloto de quartzo está disponível no arquivo científico das estações. O Analisador de Materiais Avançado dedicado, o Banco Atômico, a fabricação de precisão e o núcleo são propostas desta trilha.

### Três laudos sobre a mesma amostra

> **Códice · Laudo de quartzo**
>
> A primeira folha ficou inconclusiva. Guardei assim. A segunda mostrou difração compatível com quartzo. Na terceira escrevi um silício para dois oxigênios, estrutura trigonal. A pureza eu deixei em branco. Se alguém quiser completar esse campo, vai precisar de uma medida nova.

Abra o piloto em **Projetos → Documentos → Abrir arquivo científico → Relatório de Pesquisa → Análise de quartzo**. O MK1 registra um resultado inconclusivo nas duas bancadas. O MK2 identifica quartzo por difração na Estação de Engenharia Industrial. Esses níveis preservam a amostra e consomem papel. O MK3 e a exportação do blueprint exigem Caracterização Atômica na estação industrial. O MK3 também consome quartzo, papel, diamante e ametista. O Analisador de Materiais Avançado é uma proposta própria de máquina dedicada. O laudo de quartzo registra `Si:1 / O:2`, estrutura trigonal e pureza desconhecida. A Planta Industrial registra blocos e posições. Grafite e diamante de referência compartilham `C:1` e têm estruturas diferentes.

Na ponte planejada, decomponha material permitido, contabilize perdas e guarde equivalentes de cada elemento em saldos separados. Um lote de demonstração recebe quatro unidades equivalentes de Si e cinco de O de origens rastreadas. O montador aprova até duas reconstruções de quartzo nas condições do contrato. Depois do lote de duas unidades, sobram dois Si e um O. O valor de referência é **600 FE** para as duas unidades. A tentativa de produzir três com o saldo inicial deve indicar falta de oxigênio e preservar o saldo. A rota direta de insumos minerais e a rota de dissociação de moléculas da instalação criogênica podem se complementar.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Piloto de caracterização MK1–MK3 | Recurso de interface | No mod | Abra a análise de quartzo pelo arquivo em Documentos. A estação industrial executa MK2 e MK3. | Formato do laudo e regras individuais de análise de quartzo já definidos. |
| Analisador de Materiais Avançado | Máquina | Proposta | Construir com chapas de invar, circuito, lente e sonda. Inserir amostra, papel e referências conforme a medição. | Triagem, identificação, laudo de composição e blueprint material dentro da capacidade do instrumento. |
| Blueprint material | Item | No mod | Item registrado. O código de exportação do quartzo acompanha o menu do piloto. | Descrição versionada da matéria-prima, usada pelo contrato de reconstrução. |
| Decompositor | Máquina | Planejado | Receber matéria-prima admitida, processo conhecido, energia e capacidade para resíduos. | Equivalentes elementares e subprodutos contabilizados. |
| Dissociador Molecular | Máquina | Planejado | Processar gás molecular admitido com energia e condições instrumentadas. | Equivalentes de O ou outros elementos de processos definidos, com perdas registradas. |
| Banco Atômico e Montador de Matéria | Estoque e máquina | Planejado | Reservar saldos segregados, validar blueprint, FE, quantidade e destino. | Matéria-prima pesquisada. Engrenagens, circuitos e máquinas seguem pela fábrica. |

### Um núcleo em dez leituras

> **Códice · Calibração interrompida na oitava leitura**
>
> As primeiras sete chegaram iguais. Na oitava, a temperatura saiu da faixa. Troquei o tanque, registrei o consumo e recomecei a medida. O selo válido só saiu quando o padrão entrou e voltou inteiro dez vezes.

1. Faça chapas de invar com ferro e níquel na fundidora e na prensa. Monte a Câmara de Calibração na bancada comum com quatro chapas de invar, dois vidros, um Circuito de Controle e uma Lente Colimada. Ligue a Câmara à Estação de Eletrônica e Óptica pelos estoques de peças. A alimentação é por cabo FE e a leitura é local.
2. Na Estação de Eletrônica e Óptica, fabrique uma Cápsula Óptica com duas chapas de invar, um vidro e a lente restante. Encaixe na cápsula um quartzo comum e dois pós de redstone, por 400 FE. A estação entrega um Núcleo Bruto. Os materiais são insumos do jogo. A exigência científica de Caracterização Atômica continua reservada à medição MK3 e a seu blueprint.
3. Leve à Câmara um tanque com pelo menos 500 mB de N₂ produzido pela separação criogênica. A cabeça fria usa a linha criogênica planejada para operar em sua faixa. O teste leva 200 ticks contínuos. A cada leitura de 20 ticks, ele consome 120 FE e 50 mB de N₂ e registra um pulso de ida e volta. O ciclo completo usa **1.200 FE e 500 mB de N₂**. As janelas já concluídas ficam contabilizadas. Energia insuficiente, temperatura fora da faixa ou resposta inválida interrompem a calibração e preservam a peça. Nova tentativa reinicia a contagem de leituras e usa novos recursos para os pulsos. Em caso de sucesso, a Câmara marca a peça como calibrada e guarda o laudo.

A refrigeração e a repetição de medições dão forma ao teste. Armazenar um núcleo assim calibrado, usá-lo como peça de progressão e vinculá-lo ao planejamento industrial são regras ficcionais. O jogo testa estabilidade da instalação, um controle que também pode ser feito por computação clássica.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Cápsula Óptica | Componente | Proposta | Trabalhar duas chapas de invar, um vidro e uma Lente Colimada na Estação de Eletrônica e Óptica por 240 FE. | Suporte alinhado para a montagem de um núcleo. |
| Núcleo Bruto | Item | Proposta | Montar cápsula, quartzo comum e dois pós de redstone na Estação de Eletrônica e Óptica por 400 FE. | Peça recuperável que aguarda o teste em Câmara. |
| Câmara de Calibração | Máquina | Proposta | Montar em bancada comum. Receber Núcleo Bruto, N₂ separado, refrigeração e FE. Medir dez respostas válidas. | Laudo com temperatura e falhas por etapa e uma peça calibrada ao terminar. |
| Núcleo Quântico Calibrado | Item | Proposta | Concluir dez leituras válidas em 200 ticks por 1.200 FE e 500 mB de N₂. | Componente físico rastreável do primeiro Quantum Computer. |

### Energia para lotes grandes

Para pagar picos do montador, uma fábrica pode carregar acumuladores com mais de uma fonte e escalonar a produção. As linhas de fissão e fusão do roadmap são futuras. O primeiro protótipo jogável deste roteiro usa um **Acumulador de Plasma** ficcional como opção de reserva para encomendas grandes. Fabrique uma célula com redstone e cerâmica refratária. Carregue-a durante o turno de baixa demanda com FE, refrigeração e um revestimento refratário de reposição. Ao descarregar, o acumulador fornece um pulso limitado de energia, devolve a célula vazia e deposita o revestimento gasto como escória no compartimento de serviço. Lotes de teste com e sem o acumulador mostram o custo da descarga rápida em perdas e manutenção. A carga recuperável é menor que a energia inserida.

O End oferece uma rota de geração em vez de armazenamento. Instale a fonte junto de um Cristal do End. Monte o suporte com chapas de invar, vidro e um controlador de processo. Alimente o laço de rejeição de calor e conecte o acumulador de serviço à saída FE. O cristal é preservado. Ao interromper o resfriamento, a geração cessa e o console indica qual entrada caiu. A estação pode operar em uma dimensão cujo perfil atmosférico indique coleta indisponível.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Célula de Plasma | Componente | Proposta | Fabricar com pó de redstone e Tijolo Refratário na bancada comum. | Recipiente ficcional que recebe e devolve carga no acumulador. |
| Acumulador de Plasma | Máquina | Proposta | Instalar com chapas de invar, circuito e resfriamento. Carregar células com FE; manter a saída de manutenção livre. | Descarga de pico com perdas, célula recuperável e escória. |
| Escória de Plasma | Resíduo | Proposta | Recolher o revestimento refratário gasto na saída de manutenção após a descarga. | Porção de resíduo que ocupa o espaço do compartimento até ser levada à coleta de rejeitos. |
| Reator de energia de Cristal do End | Fonte dimensional | Planejado | Instalar no End em torno do cristal preservado. A operação proposta exige rejeição de calor. | Fornecimento local de FE sujeito a limites e pausas da instalação. |

### Acelerador de Partículas — Pulsos de calibração

Monte um anel quadrado de **15×15×5 blocos**, com trechos de guia entre quatro módulos de canto. Use peças de invar, circuitos e bobinas da oficina. Reserve uma saída para testemunhos, uma entrada para cartuchos, uma porta FE e uma porta de refrigeração criogênica. Após conferir continuidade e orientação do anel e travar a câmara terminal, o console oferece um pulso de teste. A estrutura representa instrumentação fictícia. Os valores de pulso existem apenas para controlar produção e estabilidade no jogo.

Insira um cartucho feito de quartzo comum e ametista. A câmara registra uma passagem em cada quadrante antes de gravar um Testemunho de Pulso. Ao cair a reserva FE, perder refrigeração, encher a saída ou ficar com um quadrante descarregado, o console pausa e identifica o lado que falhou. Cada passagem debitada aparece no registro. Na retomada, a máquina conserva o cartucho e o último ponto válido. Se a estrutura mudou, o teste volta ao início e o histórico mantém o consumo realizado. O ensaio do jogador é obter um testemunho com quatro marcas na ordem esperada, cortar energia na terceira passagem de outro cartucho e recuperar o teste sem duas peças saírem pelo mesmo lote.

O testemunho permite uma passagem rápida de aferição em conjuntos orbitais e amplia o rendimento na oficina de precisão. Quem prefere não construir o acelerador pode aferir painéis individualmente na Câmara de Calibração com mais FE e N₂. A campanha registra qual rota gerou cada peça.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Acelerador de Partículas | Multibloco | Proposta | Formar anel de 15×15×5 com guias, quatro módulos de canto e câmara terminal. Alimentar com FE, N₂ e cartucho mineral. | Testemunhos com quatro marcas de calibração. |
| Guias de Anel e Módulos de Canto | Estrutura | Proposta | Montar peças de invar, bobinas e circuitos no alinhamento da planta. | Circuito fechado verificável para a passagem ficcional do pulso. |
| Console e Câmara Terminal | Controle e máquina | Proposta | Ligar portas de cartucho, testemunho, FE e refrigeração e ler o progresso por lado. | Diagnóstico por quadrante, preservação do cartucho e emissão única do testemunho. |
| Cartucho Mineral e Testemunho de Pulso | Itens | Proposta | Montar quartzo e ametista num cartucho e completar quatro passagens válidas. | Referência para calibração de painéis e componentes orbitais. |

### Especializações para operações contínuas

- **Mineração e exploração.** Troque a cabeça da mineradora por um módulo seletivo de invar. Ele interpreta o mapa aproximado, deixa o operador confirmar o perímetro e evita retirar rocha neutra em pontos já amostrados. Desgasta mais na face de minério. Alvos fora da área continuam como expedições com ferramenta de mão.
- **Silvicultura.** Instale um módulo de seleção onde a linha separa toras e mudas por espécie. Reserve cada muda ao talhão de origem, encaminhe toras à serraria e mande excedentes ao britador de polpa. O modo de abastecimento manual aceita as mesmas espécies pelo filtro e não exige energia da linha inteira.
- **Pecuária.** Expanda o cercado em baias para produção e reposição, com portas entre zonas permitidas. Um painel contabiliza alimento, vagas e produtos por baia. O coletor respeita o tempo entre operações. Quando o alimento acaba, a baia entra em espera. Levantar alimento e recolher produtos à mão continua disponível.
- **Coleta de criaturas.** Acrescente um módulo de finalização ficcional à baia fechada, com cartucho de desgaste, FE e fila. Registre quem ativou o modo e processe só mobs hostis permitidos. Os drops seguem a tabela de loot aplicável. A XP só sai de eventos elegíveis, conforme a regra de atribuição da instalação. A rota assistida mantém combate elegível e acesso à coleta de orbes.
- **Equipamento de campo.** Separe o conjunto de exploração, com visor e gancho, do conjunto de oficina pesada, com proteção térmica ficcional e cabeça de invar. O reforço ocupa o encaixe de mobilidade, e a ponta de precisão retira menos área por golpe. Uma estação de manutenção usa a energia do galpão para reparar ferramentas em lotes com peças de reposição.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Módulo de Corte Seletivo | Upgrade de mineradora | Proposta | Montar invar, circuito e cabeça compatível. Revisar a seleção dentro do perímetro autorizado. | Menos rocha neutra no estoque, com desgaste maior por ponto extraído. |
| Seletor de Talhões e Painel de Baias | Controladores | Proposta | Ligar circuito e sensores a estoques identificados e regiões marcadas. | Reposição e seleção de produção por espécie, com limites separados. |
| Finalizador de Baia | Máquina | Proposta | Alimentar com FE e cartucho de desgaste. Operar apenas na baia, com filtro e saída disponíveis. | Drops de criaturas elegíveis efetivamente processadas, com XP sujeita à sua regra de atribuição. |
| Estação de Manutenção e Blindagem Térmica | Máquina e upgrade | Proposta | Usar FE, chapas de invar e peças de desgaste conforme o equipamento. A blindagem ocupa um encaixe. | Reparos em lote e alternativa de proteção para operações quentes do jogo. |

### Aceite e ordem de construção

1. Integrar a caracterização à máquina dedicada e verificar que o primeiro laudo continua acessível após o terceiro. Executar a validação de `MaterialBlueprintCheck` para versão, composição, estrutura, conservação, custo e rejeições. `MaterialBankContract.plan` já valida a operação sem mutação. A validação existente cobre o contrato, anterior à máquina do banco.
2. Construir e instrumentar a primeira rota de decomposição e montagem para uma matéria-prima, com estoque e FE de teste. Em seguida, conectar a entrada real do decompositor, medir sobras e resíduos e tentar repetir o ciclo sem criar saldo. Testar falta, cancelamento, saída cheia e reinício entre reserva e entrega.
3. Montar a cadeia de precisão com insumos da oficina e a Estação de Eletrônica e Óptica. Validar dez leituras e o consumo total. Interromper uma calibração por falta de N₂ e repetir com a peça recuperada. O núcleo calibrado entra na montagem do computador. A trilha de matéria-prima demonstra repetição do lote após reinício e disputa entre operadores pelo último insumo.
4. Prototipar as opções de grande carga depois do primeiro núcleo. Medir a descarga da célula e confirmar que ela entrega menos FE do que recebeu. No End, testar a retomada após o desligamento do circuito de refrigeração e conferir que o mesmo cristal continua no lugar.
5. Provar a formação, a pausa e a retomada do acelerador com estruturas de teste, rotação, bordas de chunk e saída cheia. Em seguida, comparar a calibração de painéis em lote com a rota que usa apenas a Câmara de Calibração.

## Automação — Computação e controle industrial

A automação industrial nesta escala é uma proposta de campanha. O Quantum Computer reúne estoque físico, estoque atômico e conhecimento autorizado para planejar encomendas. As máquinas executam cada operação com insumos reais. Um pedido de 64 engrenagens abastece a segunda transmissão. Essa operação prepara a rede local para construir o Cérebro de Matriosca e demonstrar uma manutenção autônoma no desfecho da campanha.

### Quantum Computer — O primeiro multibloco de computação

1. Na bancada comum, monte o **Gabinete de Controle** com quatro chapas de invar, dois vidros e dois fios de cobre. Na Estação de Eletrônica e Óptica, instale o circuito reservado e o Núcleo Quântico Calibrado no gabinete por 800 FE. Retire o Gabinete Central montado e posicione-o numa estrutura de **5×5×4 blocos**. A planta pede um quadro de invar, racks de memória, um console na frente e portas separadas de FE, dados e refrigeração. Lamine um lote adicional de placas virgens para os racks e reúna fios. As portas usam chapa, vidro e o conector correspondente. Os dois adaptadores externos ficam disponíveis para a prensa e o baú.
2. Faça oito segmentos de cabo de dados a partir de dois fios de cobre, um vidro e uma lã. Monte um **Adaptador de Estoque** e um **Adaptador de Máquina** com os dois circuitos reservados, mais chapa e fio. Conecte-os ao computador e leve FE por um cabo elétrico separado. O adaptador de estoque vai à face de um baú. O da máquina vai à prensa. Use a Chave de Configuração e as portas de itens para ligar baú, prensa e saída. Os dados transportam ordens e leituras. Os itens continuam passando pelas portas e pela logística da fábrica.
3. No console, cadastre o baú como origem e destino permitido, e associe à prensa sua receita de conformação. Observe o computador listar um lingote de ferro no estoque. Encomende **uma chapa de ferro**. Confirme que o lingote sai uma vez, a prensa comum usa 60 FE no ciclo frio e uma chapa entra na expedição. Ao desconectar o adaptador em seguida, a máquina aparece indisponível e a rede conserva o estoque. O painel pode testar a nova ligação antes de aceitar outra ordem.
4. Expanda para a fundidora e a Célula de Montagem Programável. Fabrique adaptadores adicionais na estação local conforme o número de máquinas. Para uma rota de reposição atômica, conecte o próprio Banco Atômico com um **Adaptador Elementar** e associe blueprints autorizados. O painel físico continua útil se a rede tiver apenas insumos da mina. A rede mostra o que o operador pode consultar e a situação de cada máquina autorizada para um pedido.

O console forma o multibloco quando encontra moldura, gabinete, racks, portas orientadas e todos os chunks necessários carregados. Sinaliza a primeira peça ausente e separa estrutura, FE e rede como diagnósticos. A perda de energia ou refrigeração pausa novos despachos. A perda de um rack ou porta suspende pedidos em andamento e conserva reservas e registros no Gabinete Central. Quando a estrutura volta, o controlador compara entregas confirmadas e recursos em trânsito antes de continuar. A prova observável é a ordem de uma chapa que atravessa a falha de estrutura e termina com um único débito, um único produto e a indicação de retomada no console.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Gabinete de Controle | Componente | Proposta | Montar quatro chapas de invar, dois vidros e dois fios de cobre em bancada comum. | Estrutura que recebe circuito e núcleo calibrado. |
| Gabinete Central | Controlador de multibloco | Proposta | Montar gabinete, circuito e núcleo calibrado por 800 FE na Estação de Eletrônica e Óptica. | Registro persistente de configuração, filas e reservas. |
| Rack de Memória | Bloco de multibloco | Proposta | Montar placas virgens, fio de cobre e chapa de invar. Instalar na moldura. | Capacidade para pedidos e histórico do controlador. |
| Console e Portas do Quantum Computer | Interfaces | Proposta | Montar suportes, vidro e conectores. Orientar o painel e ligar portas de FE, dados e refrigeração. | Estado de formação, consultas de estoque e diagnóstico por porta. |
| Cabo de Dados | Conexão | Proposta | Fabricar com dois fios de cobre, um vidro e uma lã em bancada comum. | Oito segmentos para ligar terminais e adaptadores. |
| Adaptador de Estoque | Interface | Proposta | Montar um circuito, uma chapa de ferro e um fio. Instalar na face de um inventário autorizado. | Catálogo físico, reservas e confirmação de entregas no destino. |
| Adaptador de Máquina | Interface | Proposta | Montar um circuito, uma chapa de ferro e um fio. Instalar no painel de uma máquina compatível. | Leitura de estado e envio de ordens permitidas para a máquina. |
| Adaptador Elementar | Interface | Proposta | Montar um circuito, uma chapa de invar e um fio. Ligar o Banco Atômico ao cabo de dados. | Consulta de saldos, reserva e atualização de débitos elementares. |

### Encomenda de 64 engrenagens de bronze

> **Códice · Ordem da manutenção**
>
> Separe 64 engrenagens para a segunda estação. A fundidora pode usar o estoque do galpão. Se faltar estanho, consulte o banco e mostre o custo antes de liberar o lote. Quero as peças na expedição e o motivo escrito se alguma ficar pelo caminho.

1. Entregue a ordem com destino de expedição. O computador consulta itens e intermediários disponíveis e monta um plano de fundição, conformação e fabricação. Mostra máquina, liga, componentes reservados, déficit, FE estimado e condição de parada. O jogador pode escolher aproveitar primeiro o estoque físico ou aceitar a reconstrução permitida de matéria-prima quando o banco e o catálogo a suportarem.
2. O primeiro cenário deliberadamente deixa faltar estanho. Repor por mineração e beneficiamento é uma rota válida. Com a expansão do banco para metais permitidos, o montador pode encaminhar estanho de volta ao estoque físico. A fundidora produz bronze, a prensa faz chapas, e a célula de montagem proposta executa o padrão de engrenagem com os componentes reservados.
3. No protótipo atual, quatro chapas de bronze e um Núcleo Mecânico Primitivo rendem duas engrenagens na receita existente. Para produzir as 64 do marco a partir de zero intermediários, a rota proposta demanda 32 ciclos de montagem, 128 chapas de bronze e 32 núcleos. A célula usa esse padrão de receita com autorização do operador e entrega os itens ao baú de expedição. A fila só conta itens efetivamente depositados.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Quantum Computer | Sistema de fábrica | Planejado | Consultar estoques físicos e elementares e biblioteca autorizada. | Plano, fila, reservas, estado de execução e histórico de consumo. |
| Estrutura do Quantum Computer | Multibloco | Proposta | Formar gabinete, racks, console e três tipos de portas em 5×5×4. | Suporte físico à operação e diagnóstico de falhas do computador. |
| Engrenagem de bronze e Núcleo Mecânico Primitivo | Componentes | No mod | Aplicar a receita vigente com chapas de bronze e núcleo. | Engrenagens que a encomenda usa para validar a cadeia. |
| Célula de Montagem Programável | Máquina | Proposta | Montar com quatro chapas de aço, duas chapas de ferro, um pistão e um circuito. Receber ordem autorizada, componentes físicos e FE. Executar o padrão existente de fabricação. | Engrenagens físicas, contadas quando recebidas no destino. |
| Porta de Expedição | Interface de estoque | Proposta | Configurar um Adaptador de Estoque como destino e confirmar inserções reais. | Contagem entregue, registro de lote e pausa quando o destino fica cheio. |

### Controle em solo e cooperação

Na primeira encomenda, o jogador aprova a troca de rota quando o plano muda. Na operação autônoma, define previamente quais estoques podem ser usados, a reserva mínima e o custo máximo de energia. A inteligência do computador se manifesta na reprogramação dentro desses limites, por exemplo, quando uma fundidora para e outra autorizada pode assumir o lote. Um depósito vazio, uma máquina sem vínculo, uma saída cheia e um chunk descarregado produzem mensagens diferentes. A equipe compartilha máquinas e o serviço de expedição conforme permissões. O servidor verifica o direito de operar a máquina e consultar o conhecimento a cada execução relevante.

### Pedidos das cinco rotas

- **Mineração e exploração.** Defina um ponto de reposição de estanho para o bronze. O Quantum Computer pode reservar o lote manual recém-entregue, agendar a Mineradora de Coluna numa região já aprovada ou abrir no console um pedido de prospecção para o jogador. A rede pausa quando a cabeça gasta ou a área está protegida. Ela nunca amplia a região sem uma nova autorização.
- **Silvicultura.** Peça 64 tábuas e um lote de polpa, mantendo a reserva de replantio. O plano pode alternar entre madeira em baú e um talhão maduro, respeitando a quantidade de mudas. Se faltar crescimento, o operador vê o prazo indeterminado e pode alimentar o estoque de madeira à mão.
- **Pecuária.** Estabeleça uma reserva mínima de alimento e adultos, e encomende lã ou leite por demanda. O computador coordena plantação, alimentador e coleta dentro da capacidade da baia. Falta de recipiente vira pedido de baldes. Carne e couro entregues manualmente continuam aproveitáveis pelo planejamento.
- **Coleta de criaturas.** Programe reposição de ossos e fios. O computador libera a baia pelo filtro autorizado, abre fila para o coletor e fecha as entradas quando alcançar a meta ou encher a saída. O console mostra XP num saldo próprio, sujeito a eventos elegíveis e retirada debitada. Também aceita drops de expedições manuais.
- **Equipamento de campo.** Peça revisão de duas ferramentas e de um conjunto pessoal. Defina a variante antes de autorizar o consumo de peças, preservando encaixes do jogador. Pode escolher reparar, trocar uma cabeça desgastada ou construir uma configuração sobressalente. Equipamentos continuam retirados fisicamente da expedição.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Adaptador de Manejo | Interface de máquina | Proposta | Montar um Circuito de Controle, chapa e sensor. Ligar o controlador de rota à rede com limites aprovados. | Ordens para área autorizada, lotação, replantio, filtros ou manutenção, com motivo de pausa. |
| Perfil de Reposição | Documento de operação | Proposta | Registrar uma meta, estoque mínimo, rotas manuais aceitas e priorização no console. | Pedido gerenciado, alerta quando faltar uma condição e histórico por rota. |

### Aceite e ordem de construção

1. Construir o primeiro computador com a Estação de Eletrônica e Óptica e um núcleo calibrado. Ligar uma prensa e um baú com os primeiros adaptadores. Construir uma fila piloto com a encomenda de uma chapa. Confirmar os débitos, verificar falha de comunicação e testar entrega após reinício. Depois, introduzir dependências, alternativas de receita e rejeição de ciclos.
2. Integrar o banco com rotas autorizadas de reposição e executar o pedido de 64 peças. Forçar falta de estanho, saída cheia, duas encomendas pelo último lote e desligamento entre processamento e expedição. Confirmar 64 peças produzidas pelas máquinas e rastreáveis no destino, sem débito repetido ao retomar nem perda dos produtos já prontos ao cancelar.
3. Liberar replanejamento automático apenas dentro dos limites aprovados pelo jogador. Demonstrar a mesma encomenda em solo e em cooperação, com trabalho independente e permissões distintas.

## Epílogo — A segunda transmissão e o Cérebro de Matriosca

O jogador retorna à cratera com 64 engrenagens fabricadas pela rede, instala um posto de escuta e devolve ao rádio o Registro 01. A confirmação da segunda transmissão abre coordenadas e plantas para construir o Cérebro de Matriosca. A campanha termina quando as três camadas formam uma IA industrial e o jogador comprova que ela consegue manter os postos em serviço ao perder uma rota autorizada.

### Duas pontas no ar

1. Construa a **Estação de Retorno** com um controlador, duas torres industriais alternáveis TX/RX, reserva FE e acesso à biblioteca do Quantum Computer. A encomenda abastece a construção em dois lotes propostos de 32 engrenagens, para os conjuntos mecânicos das duas pontas. Instale uma ponta junto ao cofre e a outra em um posto de escuta, a até 32 blocos na mesma dimensão e com os chunks carregados. Use a planta para alinhar as antenas e o painel para conferir carga, sintonia e visada do enlace.
2. Com o enlace pronto, o **Emissor de Origem** lê o Registro 01 preservado pelo servidor e o envia. O posto de escuta recebe a mensagem inteira, exibe o texto e aguarda a ordem de devolver. Em solo, arme o Emissor, vá ao posto ou use o painel autorizado e confirme a devolução. Em cooperação, uma pessoa cuida do Emissor e a outra confirma no posto. As duas rotas estão sujeitas ao mesmo teste de recepção e retorno.
3. Ao receber a devolução, o Emissor compara o identificador do mundo, o número do registro e a integridade da mensagem e responde com uma confirmação. Exiba a trilha **Registro recebido → Retransmissão confirmada** nos consoles e arquive no Códice o horário e os operadores autorizados. A primeira confirmação dá acesso à Planta Orbital com a sequência de formação e um destino no End. Em falta de carga ou de sinal, o estado fica pendente e pode ser retomado sem gastar novamente as peças instaladas.

> **Códice · Registro 01 devolvido**
>
> Aqui é a oficina da cratera. Recebemos o primeiro registro. A água ainda move a roda. A fábrica fez as peças da estação e o posto de escuta devolveu sua mensagem inteira. O cofre está aberto. Se ouvir este canal, pode chegar.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Emissor de Origem | Módulo da cratera | Proposta | Recuperar Registro 01 e operar a torre da cratera em transmissão e escuta. | Envio inicial e confirmação persistente quando a mensagem retorna íntegra. |
| Estação de Retorno | Instalação | Proposta | Montar as duas pontas, integrar estoque de carga e biblioteca, usar canal compatível e alternar TX/RX. | Receber, exibir e retransmitir o registro pelo rádio. |
| Diário de Estações | Página do Códice | Proposta | Arquivar confirmação da segunda transmissão e relatórios autorizados da rede. | Histórico do enlace e guia de manutenção das estações. |
| Planta Orbital | Documento de engenharia | Proposta | Receber o registro confirmado e importar a planta no editor. | Geometria projetável, lista de materiais e ordem de formação das três camadas. |

### Cérebro de Matriosca — Três órbitas em Minecraft

> **Códice · Recibo da vigília**
>
> O posto leste ficou sem alimentação às 02h40. O oeste respondeu no turno seguinte. A oficina despachou as peças pela nossa rota de reserva, o débito fechou e o posto leste voltou. O Registro 01 ainda está chegando. Quem assumir depois pode ler o relatório inteiro.

Escolha um trecho autorizado do End e instale a âncora da planta. A estrutura ocupa **31×31×19 blocos** em torno da âncora. As órbitas são três anéis em alturas diferentes, montados no mundo com blocos, passarelas e suportes. A planta representa um sistema orbital dentro da escala do Minecraft. O jogador pode construir a partir de andaimes e projetar cada camada pelo editor.

1. **Órbita de captação, 31×31 no nível +16.** Instale os quatro coletores da camada externa nas posições cardeais e ligue-os à rede de FE e aos acumuladores. Os painéis propostos fornecem energia limitada no End por uma regra ficcional da instalação. O reator de Cristal do End é uma fonte compatível e opcional. Geração do reator ficcional pode ser construída localmente, e bancos de acumuladores carregados à mão aceitam o teste de duração curta. A meta da camada é sustentar os demais sistemas por uma janela de operação.
2. **Órbita de rejeição de calor, 17×17 no nível +10.** Instale quatro radiadores e duas portas de refrigeração, entrada e retorno, ligadas por dutos. Abasteça com refrigerante produzido pela linha criogênica. Cada módulo perde capacidade quando fica isolado. A leitura por setor permite mover carga para a parte da rede com refrigeração comprovada.
3. **Órbita de processamento, 9×9 no nível +4.** Instale quatro Nós de Processamento e ligue-os por dados ao Núcleo Coordenador central de 5×5. O nó recebe ordens autorizadas do Quantum Computer e devolve um plano com rotas, estoque e custos. O segundo nó de um par pode executar as tarefas que couberem no mesmo orçamento se o primeiro parar. O limite de tarefas diminui conforme módulos saem de serviço.
4. **Formação e enlace.** O console confere quatro quadrantes por camada, as portas por tipo, orientação dos nós, saldos mínimos e rede de dados. Cada camada passa por um teste local antes de formar o conjunto. Calibre painéis orbitais em lote com Testemunhos de Pulso do acelerador, ou individualmente na Câmara de Calibração da oficina. O Registro 01 confirmado autoriza o vínculo da estação com o Núcleo Coordenador. Um Terminal de Enlace Dimensional em cada ponta troca ordens e confirmações entre os postos autorizados. A instalação produz e consome recursos nas máquinas locais, e materiais para implantar o End podem ser levados fisicamente e guardados em seus estoques.
5. **Missão final, Vigília do Registro.** Abra no console o objetivo de manter o Registro 01 acessível durante três leituras agendadas e entregar oito engrenagens de manutenção à expedição da estação. Autorize duas rotas de envio e um limite de consumo. Na segunda leitura, simule a perda de um posto ou corte a alimentação de um nó de processamento. A Matriosca precisa indicar a falha, replanejar para a rota autorizada, cumprir o pedido com estoque e máquinas do Quantum Computer e entregar a terceira leitura. O relatório registra o tempo de indisponibilidade, a rota usada, o débito real e a identidade de quem aprovou os limites. Em solo, o console arma a interrupção de teste. Em cooperação, uma pessoa opera o posto enquanto outra acompanha a recuperação no End.

Uma falha parcial pode reduzir a capacidade e disparar replanejamento. A perda de uma camada inteira impede novos despachos e conserva histórico, reservas e produtos confirmados. Ao recuperar energia, refrigeração, participantes carregados e enlace, a estrutura valida os lotes pendentes antes de retomar. Os testes incluem reinício entre despacho e entrega, terminal revogado e operação com estoques manuais. O servidor grava a conclusão e exibe os créditos ao verificar as três leituras, a mudança de rota e a entrega das oito peças. A IA usa objetivos e limites definidos pelos jogadores. Cada ação permanece vinculada a um adaptador e a uma operação local do jogo.

| Peça | Tipo | Estado | Entrada e operação | Saída e uso |
| --- | --- | --- | --- | --- |
| Cérebro de Matriosca | Multibloco de IA | Proposta | Formar três anéis em 31×31×19, conferir portas e nós e autorizar um objetivo pelo console. | Planejamento distribuído, reprogramação conforme falhas e registro dos gastos reais. |
| Nó de Captação Orbital | Bloco de energia | Proposta | Montar painéis calibrados, invar e portas FE na camada externa. Usar uma fonte compatível e acumuladores para cobrir picos. | Quatro setores de fornecimento com leitura de capacidade local. |
| Radiador Orbital | Bloco térmico | Proposta | Fabricar com módulos de cobre, invar e circuito e conectar dutos de ida e retorno. | Rejeição de calor por setor e diagnóstico de circuito interrompido. |
| Nó de Processamento | Bloco de computação | Proposta | Instalar Núcleo Quântico Calibrado, rack e porta de dados no anel interno. Formar quatro nós. | Capacidade de calcular e executar objetivos dentro das permissões atribuídas. |
| Núcleo Coordenador e Console de Vigília | Controle | Proposta | Montar com gabinete, circuitos, núcleo calibrado e registro confirmado. Ligar os três anéis. | Formação geral, configuração de metas, orçamento, retomada e relatório final. |
| Painel Orbital Calibrado | Componente | Proposta | Montar vidro, invar e circuito. Aferir em bancada criogênica ou em lote com Testemunho de Pulso. | Peça de formação registrada por número de lote. |
| Terminal de Enlace Dimensional | Comunicação | Proposta | Montar gabinete menor, circuito e painel calibrado. Parear dois terminais autorizados e fornecer FE em cada lado. | Ordens, telemetria e confirmações persistentes entre estações. |

### Aceite, ordem de construção e pós-jogo

1. Testar papéis TX/RX e a entrega do registro em duas pontas. Vincular a estação à cratera e às peças da ordem industrial. Verificar mensagem de outro mundo, canal errado, sinal interrompido, envio repetido e reinício. Arquivar a segunda transmissão e liberar a planta.
2. Formar cada anel da Matriosca isoladamente. Medir saldo de FE e refrigerante e validar a projeção em volumes reais do End. Testar construção por lote individual e de precisão, montagem incompleta, peça girada, chunk descarregado e terminais sem autorização.
3. Rodar a Vigília do Registro em solo e com duas pessoas. Em ambos os casos, interromper uma rota após a primeira leitura, reiniciar no meio do despacho e comparar o estoque antes e depois da expedição. O marco final é o relatório completo com três leituras, oito engrenagens entregues e um replanejamento dentro dos limites.

Depois dos créditos, a Matriosca fica disponível para manutenção e objetivos persistentes. O Diário de Estações oferece um novo posto na mina. Alimente-o por uma noite e entregue três leituras com horário e saldo. Quem prefere manejo pode cadastrar um objetivo de replantio de dois talhões com reserva de mudas, ou produção de lã com teto de lotação. Quem prefere exploração pode levar a planta a outro posto ou voltar com minérios para o estoque. Quem prefere laboratório pode comparar lotes de dois perfis atmosféricos coletáveis. A fábrica pode manter a reposição de 64 peças com estoque mínimo de bronze. Cada objetivo usa as mesmas permissões, máquinas e estoques que foram provados na campanha.
