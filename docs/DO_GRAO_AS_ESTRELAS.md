# Do grão às estrelas

## A primeira oficina

![O moinho recebe sementes e a prensa trabalha a pasta, em capturas do Minecraft](qa/expansao/moinho-prensa.jpg)

As primeiras duas máquinas cabem em um bloco cada. A bandeja marca a frente. Use o botão direito com um ingrediente para inserir uma unidade ou agache para passar o lote. Com a mão livre, clique quatro vezes, esperando o fim de cada movimento. Clique na bandeja para recolher a produção. Agache e clique com a mão livre para recuperar a carga inacabada depois de retirar o produto.

Para trabalhar sem intervenção, encaixe um eixo com força disponível atrás da máquina. O moinho exige 4 UM em carga e a prensa, 5 UM. Os dois aceitam insumos por cima e liberam produtos pela frente ou por baixo. A máquina aguarda espaço para a produção inteira antes de gastar o lote.

| Equipamento | Carga | Rendimento |
| --- | --- | --- |
| Moinho de Pedra | 1 semente de melancia ou de abóbora | 1 pasta de sementes |
| Moinho de Pedra | 1 girassol | 2 pastas de sementes |
| Moinho de Pedra | 1 trigo | 2 farinhas |
| Moinho de Pedra | 1 osso | 4 farinhas de osso |
| Moinho de Pedra | 1 quartzo | 1 quartzo moído |
| Prensa Mecânica de Fuso | 3 pastas de sementes | 1 graxa vegetal |
| Prensa Mecânica de Fuso | 2 polpas de madeira ou 3 papéis | 1 filtro de fibras |
| Prensa Mecânica de Fuso | 3 canas | 4 papéis |

Veja as capturas em movimento do [moinho](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/mill.mp4) e da [prensa](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/press.mp4). Os vídeos são sequências de quadros da oficina no jogo, sem áudio. As fontes editáveis estão em [stone_mill.bbmodel](../design/mechanical/stone_mill.bbmodel) e [screw_press.bbmodel](../design/mechanical/screw_press.bbmodel). Os atlas de 64 × 64 ficam embutidos nos projetos.

O cenário de cliente de `tests/biofuel-preview.init.gradle` com `-PproductionPreview=millwork` recebe um mundo descartável em `-PbiofuelSeed` e uma pasta de execução própria em `-PbiofuelPreviewDir`. Ele verifica o saldo de três sementes até a graxa e a recusa de uma carga incompleta. Acrescente `-PcaptureFrames=true` para gravar o movimento quadro a quadro.

## A linha de ar

![Torno com mandril e carro de corte, coletor com hélice, compressor, trocador sobre gelo, coluna com condensador e célula com eletrodos](qa/expansao/atmosfera.jpg)

[Ver as seis máquinas em movimento no Minecraft](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/atmosfera.mp4)

Ligue um cabo atrás de cada máquina. Olhando de frente, coloque o tubo de entrada à esquerda e o de saída à direita ou por baixo. Também dá para operar com o inventário. Cada estação acumula até 4.800 FE e recebe no máximo 64 FE por tick. O cartão mostra o lote completo e o custo total. As setas servem para consulta. **Seguir carga** seleciona a receita compatível com os materiais presentes.

![Painel do torno durante um corte de cobre](qa/expansao/torno.jpg)

1. Faça quatro rotores no **Torno de Precisão**. Cada um usa dois lingotes de cobre, uma graxa e 240 FE. Use um rotor em cada uma das quatro máquinas da linha de ar. O torno também usina engrenagens de ferro ou bronze. Uma vidraça e quartzo moído dão uma lente polida.
2. Abra espaço diretamente acima do **Coletor Atmosférico**. Na Superfície, carregue um cilindro vazio e um filtro de fibras. O coletor gasta 150 FE.
3. Com 300 FE, o **Compressor de Pistões** comprime a amostra no próprio cilindro.
4. Instale o **Trocador de Calor** sobre uma fonte de água ou gelo comum, compactado ou azul. Ele usa 480 FE para liquefazer o ar. A base permanece no lugar.
5. Monte a **Coluna Criogênica** com o **Condensador de Refluxo** diretamente em cima. O ar liquefeito e um segundo cilindro vazio rendem nitrogênio e oxigênio, cada um no seu recipiente. Essa separação gasta 800 FE. A linha completa soma **1.730 FE** antes de contar a fabricação das peças.
6. Na **Célula Eletrolítica**, combine duas porções de quartzo moído e um eletrólito galvânico para obter duas lâminas de silício e recuperar o frasco. Leve as lâminas e o nitrogênio ao trocador. Com mais 1.170 FE entre as duas etapas, saem duas lâminas criotratadas e um cilindro vazio. O oxigênio dá uma segunda rota para a célula, com dois lingotes por ferro bruto e retorno do cilindro. Para cobre, processe o minério bruto com ácido clorídrico e passe a solução pela célula de novo.

### Os outros céus

| Onde coletar | Filtros por cilindro | Produto da torre | Consumo da linha |
| --- | --- | --- | --- |
| Superfície | 1 | Nitrogênio e oxigênio | 1.730 FE |
| Nether | 2 | Cristal de cinza e cilindro vazio | 2.660 FE |
| End | 3 | Condensado de eco e cilindro vazio | 3.490 FE |

O Nether e o End usam atmosferas fictícias. Só a coleta precisa acontecer na dimensão de origem. O segundo cilindro só é necessário para o ar da Superfície. A máquina espera se faltar energia, espaço para qualquer um dos produtos, refrigeração ou o topo da torre. A pausa mantém o andamento do lote.

### Como estender a linha

O servidor lê as [receitas de processamento](../src/main/resources/data/quantumindustries/recipe/plant). Cada arquivo define uma estação, carga principal, segundo material opcional, produto, eventual retorno, duração em ticks e gasto por tick. Uma receita de coleta exige um identificador de dimensão. Dimensões sem perfil ficam sem coleta. Os projetos originais de 64 × 64 estão em [design/industrial](../design/industrial). A cena de cliente usa `-PproductionPreview=plant` no mesmo cenário da primeira oficina. Ela acompanha os FE recebidos e gastos, a pausa no meio do corte, os bloqueios físicos da linha e a retirada de oxigênio mesmo com nitrogênio na outra saída.

## Arquivo de matéria

![Da esquerda para a direita, decompositor, banco e montador no jogo](qa/expansao/banco.jpg)

[Veja o analisador, os rolos e as pinças em movimento](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/materia.mp4)

### Banco integrado

Monte a base com o **Decompositor** à esquerda, o **Banco Atômico** no centro e o **Montador** à direita. Agache para colocar o **Analisador de Materiais** (`material_analyzer`) sobre o banco. Vire as quatro frentes para o mesmo lado. Deixe espaço sobre os braços para enxergar as duas bobinas.

O mesmo jogador deve instalar o banco e o analisador. Conecte FE atrás do banco, que cobre a energia que faltar na análise. Coloque um filme de difração e um lingote de cobre no analisador, com as saídas livres. Com o arquivo de Cu e a entrada de amostras vazios, o banco guarda o blueprint e o decompositor consome o lingote. Confira **1 Cu** na tabela e peça **+1** para o montador devolver o lingote. O ciclo custa **2.120 FE**.

Se o blueprint já estiver instalado ou faltar espaço na entrada, retire os dois resultados do analisador. Para recuperar mais cobre com o mesmo blueprint, coloque os lingotes direto na entrada do banco pelo painel. O analisador ocupa a face superior usada pelo tubo de entrada na configuração separada. Uma máquina pausada ou reservada pelo computador suspende a transferência automática.

### Primeira reconstrução com o analisador separado

1. Faça filme de difração com três vidraças, dois papéis e uma bolsa de tinta brilhante. Leve um filme e um lingote de cobre ao **Analisador de Materiais**. O filme registra a estrutura, o lingote volta intacto e a segunda saída precisa ficar livre.
2. De frente para a instalação, alinhe **Decompositor de Matéria**, **Banco Atômico** e **Montador de Matéria**, todos voltados para você. Conecte energia atrás do bloco central. Cada lado funciona assim que o braço correspondente estiver instalado.
3. Abra qualquer um dos três blocos. Coloque o blueprint sobre **Cu**. Insira o lingote devolvido pelo analisador na entrada de amostras. Os dois rolos depositam uma unidade de Cu no saldo.
4. Selecione **Cu** e clique em **+1**. As pinças entregam um lingote. O blueprint fica no arquivo. Esse primeiro ciclo custa 1.080 FE pelo documento, 320 FE pela recuperação e 720 FE pela montagem.
5. Para transportar os saldos, termine a fila, esvazie o retorno e clique em **Encapsular**. Insira a cápsula no novo banco. O depósito precisa caber inteiro. Desmontar o centro também solta os itens e uma cápsula se houver saldo.

![O filme de cobre revelado e a montagem com a reserva de duas unidades](qa/expansao/materia.jpg)

### Equivalentes e custos da oficina

| Carga ou produto | Saldo por unidade | Recuperação | Montagem |
| --- | --- | --- | --- |
| Lingote de cobre | Cu | 320 FE | 720 FE |
| Lingote de estanho | Sn | 320 FE | 720 FE |
| Lingote de ferro | Fe | 400 FE | 864 FE |
| Quartzo | Si + 2 O | 480 FE | 1.400 FE |
| Pó de grafite | C | 240 FE | 440 FE |
| Diamante | C | 900 FE | 9.600 FE e 1 condensado de eco |
| Lâmina de silício | Si | 336 FE | Somente recuperação |
| Cilindro de oxigênio | 2 O e devolução do cilindro | 384 FE | Somente recuperação |

Os valores representam unidades de jogo. O arquivo distingue a rede em camadas do grafite e a rede cúbica do diamante, embora ambos tenham carbono. O diagrama do filme é ilustrativo. As estruturas metálicas e as duas de carbono usam o analisador. O quartzo continua a exigir o [documento MK3](MATERIAL_BLUEPRINTS.md) emitido na Estação de Engenharia Industrial.

O banco comporta até 4.096 unidades por elemento e até 24.000 FE. Recebe até 96 FE por tick. Tubos alimentam o centro por cima e retiram produtos por baixo. Os documentos ficam fora dessas rotas. A fila pede até 64 unidades do mesmo material. Se faltar matéria, o decompositor ainda pode reabastecer o banco. Cancelar um pedido não recupera os FE já usados. Se faltar o braço no meio do trabalho, o progresso fica guardado.

As [taxas do banco](../src/main/resources/data/quantumindustries/recipe/atomic) são ajustáveis em pacotes de dados. A fórmula e a lista de matérias-primas permanecem sob validação do servidor. O cenário de cliente usa `-PproductionPreview=matter`. O comando `bash tools/verify-expansion.sh matter` levanta duas vezes um servidor de desenvolvimento local em uma pasta de mundo descartável.

## A primeira encomenda

[![Cadinho, computador e gravadora no Minecraft](qa/expansao/rede.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/rede.mp4)

O **Computador Quântico** controla uma célula de produção. A graxa feita no moinho e na prensa volta a ter uso aqui. A liga precisa girar no torno, a gravação precisa de uma mesa livre e os gases de outras dimensões precisam chegar à oficina.

1. Faça uma **Gravadora de Circuitos**. Combine uma lâmina resfriada e dois fios de cobre para gravar dois processadores. Monte o computador com o primeiro par. Reserve outro processador para a bússola.
2. Monte a [câmara de computação](#computação-em-paralelo) com o núcleo no centro. Ligue o **Cadinho de Indução**, o **Torno de Precisão** e a gravadora à energia e à tomada de dados traseira da câmara por **Cabos de Dados**. Uma rede comporta um computador e até 96 cabos.
3. Para a primeira encomenda, deixe as estações vazias. Coloque **3 lingotes de cobre, 1 de estanho, 1 graxa vegetal, 1 processador gravado, 1 condensado de eco, 1 cristal de cinza, 1 vidraça e 1 quartzo moído** no estoque do computador. Se faltar um material, confira o aviso ao lado da barra de progresso.
4. Abra **Catálogo**, escolha **Bússola Estelar**, selecione **1** e clique em **Pedir**. A última gravação sincroniza o rotor e o prisma e só funciona por encomenda.

![O painel aponta uma graxa em falta, acompanha o chip de fase e entrega a bússola](qa/expansao/pedido.jpg)

| Operação | Entrada | Saída | Energia na estação |
| --- | --- | --- | --- |
| Cadinho | 3 cobre + 1 estanho | 4 bronze | 700 FE |
| Torno | 2 bronze + 1 graxa | 1 engrenagem de bronze | 400 FE |
| Gravadora | Processador + condensado de eco | Chip de fase | 1.760 FE |
| Torno | Engrenagem + chip | Rotor de fase | 1.920 FE |
| Torno | Vidraça + quartzo moído | Lente polida | 162 FE |
| Gravadora | Lente + cristal de cinza | Prisma de cinza | 1.760 FE |
| Gravadora | Rotor + prisma | Bússola Estelar | 4.800 FE |

No gabinete 7×7×7 em modo automático, os sete lotes custam **11.726 FE** com os sete envios de 32 FE. Preparação e supervisão da câmara são cobradas à parte. Sobram dois lingotes de bronze. Uma peça disponível encurta a rota. Se o estanho vier do Banco Atômico, acrescente uma operação de 720 FE e um envio.

### Fila e interrupções

- Quem instalou o computador pode editar a fila de até 32 pedidos, ampliada para 128 com o Matriosca ativo. Desligar o Matriosca preserva pedidos já aceitos. Cada pedido aceita 1, 4, 16 ou 64 peças. A seta prioriza uma linha depois da operação corrente. A pausa impede o envio seguinte.
- **Manter estoque** repõe um produto quando a fila fica livre. **Liberar saída** permite que um tubo retire as entregas por baixo. Para passar o cabo de dados por outra face, reserve a traseira para FE e o topo para a entrada de materiais.
- A estação guarda os itens durante o processamento. Se o cabo partir, recoloque o trecho para recolher a carga. Cancelar sem caminho ou espaço libera a carga na estação. Os FE já gastos permanecem gastos. Ao quebrar uma estação, recupere os itens no local antes de retomar.
- A produção depende de blocos carregados e da atmosfera da dimensão. Traga o cristal de cinza do Nether e o condensado de eco do End. Um cabo atende apenas a própria dimensão.

Os [projetos do Blockbench](../design/industrial) incluem o terminal com dois carretéis, a gravadora com carro e cabeçote separados, o cadinho com banho móvel e os conectores do cabo. Os projetos usam atlas de 64 × 64. O cenário de cliente usa `-PproductionPreview=orders` e o ensaio de reinicialização da rede usa `bash tools/verify-expansion.sh orders`.

## O eco da cratera

[![O relógio de latão, o pedestal e a estrela em funcionamento](qa/expansao/farol.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/farol.mp4)

A Bússola Estelar encontrou quatro notas no sinal do cofre. Para ouvi-las, leve a bússola para uma área plana de **5 × 5 na Superfície**. Use a bússola no chão, no centro. As partículas marcam os cantos da construção. Coloque os blocos no mesmo nível.

```text
P · · · P
· · · · ·
· · F · ·
· · · · ·
P · · · P
```

Coloque o **Farol de Origem** em F e alimente a traseira com FE. Os quatro **Pedestais de Ressonância** ocupam P. Deixe o céu aberto acima do farol e o bloco imediatamente acima de cada pedestal livre. Dê uma amostra diferente a cada pedestal com o botão direito. A ordem é livre. Na tabela, o número é a intensidade que um comparador lê no pedestal.

| Sinal | Amostra | Onde obter |
| --- | --- | --- |
| 1 | Engrenagem de bronze | Torno de Precisão |
| 2 | Lente polida | Vidraça e quartzo moído no torno |
| 3 | Cristal de cinza | Linha de ar no Nether |
| 4 | Condensado de eco | Linha de ar no End |

Clique no centro com a bússola e aguarde uma noite limpa. O planetário gira, as quatro notas se unem e um rastro responde no céu. A leitura usa **40 FE por tick por 300 ticks**. O farol recebe até 128 FE por tick e armazena 16.000 FE. Sem energia, com a chegada do dia ou com uma peça fora do lugar, o progresso fica guardado. Clique no mostrador para conferir a condição de retomada.

A **Estrela de Origem** toma o lugar da bússola. O comparador do farol chega a 15. Com o conjunto montado, 2 FE por tick sustentam Pressa e Visão Noturna em um raio de 24 blocos. Quem depositou uma peça pode retirá-la agachando e clicando de mão vazia. Retirar a bússola antes da resposta encerra a tentativa e perde o trabalho parcial. As quatro amostras permanecem nos pedestais.

[Ver o encontro com a estrela](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/farol.mp4). A montagem usa quadros capturados no jogo e os três sons do mod sincronizados na edição. As fontes incluem [farol](../design/industrial/origin_beacon.bbmodel) e [pedestal](../design/industrial/resonance_pylon.bbmodel). O cenário de cliente usa `-PproductionPreview=origin`. O ensaio `bash tools/verify-expansion.sh origin` reinicia o mundo durante a observação, remove um canto, fecha o céu e verifica o consumo e a devolução das peças.

## A segunda transmissão

[![Estação de Retorno, antenas e leitura da fita no Minecraft](qa/expansao/retorno.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/retorno.mp4)

Abra o **Códice**, entre no tutorial inicial e leia o Registro de Chegada 01 na aba de texto. Ele mostra as coordenadas da origem na Superfície. Em um mundo antigo, abra o cofre original para fixar a posição dele. Se já perdeu o cofre, leve o Códice à Estação de Retorno e pressione **Fixar origem aqui**. Esse registro só pode ser feito uma vez por mundo. Outra cópia do Códice mostra o mesmo diário.

Em mundos novos, a cápsula procura um espaço livre sobre terreno natural perto da primeira pessoa que entra. Os escombros ocupam apenas ar. Quando só o cofre cabe, ele pousa sozinho. Sem um local livre, a primeira pessoa recebe o livro e o registro marca o local do resgate. Reentrar preserva os blocos e o diário.

1. Reserve **64 engrenagens de bronze** e **dois eixos mecânicos**. Faça dois pedidos de um **Conjunto de Transmissão** no Computador Quântico ligado ao Torno de Precisão. Cada lote gasta 32 engrenagens, um eixo, 2.880 FE no torno e a taxa de despacho.
2. Monte duas Estações de Retorno e duas Antenas de Retorno. A receita de antena reaproveita a Torre de Rádio. Aproxime o emissor da origem em até 16 blocos. Coloque o posto de escuta a 4–32 blocos do emissor, na mesma altura e em linha reta, de frente um para o outro.
3. Encaixe a antena em cima de cada base. Ligue FE atrás dos rolos. Separe 1.920 FE por estação. Enquanto transmite, a estação usa 12 FE por tick. A que escuta usa 4 FE por tick. Cada trecho dura seis segundos.
4. No botão de modo, selecione **TX** na origem e **RX** na escuta. Escolha o mesmo canal de 1 a 16 e pressione **Enviar registro** em TX. A onda verde leva a fita.
5. Caminhe até RX. Leia a mensagem e pressione **Devolver registro**. Outra pessoa também pode instalar e operar esse posto. A onda dourada traz a resposta. A origem confere o mundo, o número, o texto e a soma de verificação.
6. Ao aparecer **Retransmissão confirmada**, use um papel para imprimir a **Planta Orbital**. O Códice guarda a primeira confirmação, os dois operadores, o canal e o horário em ticks. A planta indica um ponto de partida no End. Confira o terreno antes de construir.

Mantenha os dois postos e o caminho carregados. Faltou energia ou algo bloqueou a linha entre as antenas? Corrija e aguarde. O rolo continua da marca em que parou. **Encerrar** descarta a chamada em andamento. Se substituir uma base, encerre a chamada na outra e selecione novamente o modo. Para recuperar a planta depois de perder tudo, instale uma nova base com antena perto da origem e leve papel.

[Ver o envio e a resposta](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/retorno.mp4). Os sons da partida foram sincronizados com as capturas na edição. Os modelos da [estação](../design/industrial/return_station.bbmodel) e da [antena](../design/industrial/return_antenna.bbmodel) abrem no Blockbench. O ensaio de cliente usa `-PproductionPreview=relay`. O cenário `bash tools/verify-expansion.sh relay` executa os dois pedidos do torno e usa dois operadores simulados, interrompe o sinal, salva durante a devolução e confere a entrega após reiniciar.

## Montagem das megaestruturas

1. Com a máquina desligada, instale uma **Doca de Montagem** imediatamente abaixo do console. Escolha o tamanho na aba **Planta**. No criativo, os drones dispensam a doca.
2. Confira a lista em **Materiais**. **Abastecer doca** transfere da mochila somente o que falta para a obra, descontando as peças já instaladas e as reservas. Os 27 espaços também aceitam funis.
3. Acione **Drones** e permaneça na mesma dimensão, a até 64 blocos do console. Duas ou quatro unidades montam de baixo para cima. Cada peça sai da doca quando o bloco é instalado. **Montar** conserva o modo manual por andar.
4. **Pausar** interrompe a equipe e conserva os blocos instalados. Reponha um material em falta ou remova um obstáculo para a equipe prosseguir. Se a colocação foi negada, resolva a autorização e acione **Drones** novamente. Instale dissipadores opcionais à parte e ligue a máquina quando quiser.

### Maquete 3D

![Vista completa do Cérebro de Matriosca na aba Planta](qa/expansao/maquete-3d.jpg)

Abra **Planta → Maquete 3D** ou a aba com o cubo nos reatores. A maquete mostra os modelos dos blocos previstos para cada posição. Use **V** ou o botão no canto superior esquerdo para alternar entre as texturas e o diagrama por cores. Arraste para girar, role ou use **−** e **+** para cortar andares. A mudança de câmera vale só para você.

- **Obra** distingue as peças instaladas em verde, as ausentes em âmbar e as incorretas em vermelho. Durante a montagem, a vista acompanha o andar ativo. Um corte manual suspende o acompanhamento. Use **Restaurar** para voltar.
- Clique na linha de uma peça em **Materiais** para realçar só as posições dela na maquete. O contador mostra quantas já foram instaladas e quantas faltam. Use **Restaurar** para rever o conjunto.
- **Localizar** corta até a primeira pendência indicada pelo console e destaca o ponto. Confira a coordenada, o bloco esperado e a orientação antes de corrigir a montagem.
- **Um andar** deixa visível só a camada selecionada. Clique em um cubo para consultar nome, posição e orientação. Selecione uma peça antes de ativar **Um andar** para abrir a camada dela. Clique de novo na peça ou no fundo para desfazer a seleção. Em reatores, passe o mouse sobre as coordenadas para conferir o encaixe.
- Selecione uma peça e use **Z** ou clique no fator de ampliação para percorrer **1×, 2×, 4× e 8×**. Use `[` e `]` para avançar entre peças do mesmo tipo. O corte acompanha a peça selecionada.
- Com a maquete em foco, use as setas para girar, Page Up e Page Down para percorrer os andares, **F** para isolar uma camada, **M** para alternar a marca no mundo, espaço para mudar de modo e Home para restaurar a vista.

### Como encontrar um encaixe no mundo

**Para seguir a sequência inteira**, use **Guiar** ou pressione **G** na Maquete 3D e feche a tela. Quando o encaixe está vazio, aparece uma prévia da peça. Uma porta invertida recebe a instrução de giro. O guia só muda de alvo quando o console comunica a próxima pendência. Ao concluir a obra, a marca fica verde e desaparece. Para parar antes, abra a maquete e pressione **G** de novo.

**Para marcar uma única posição**, siga estes passos.

1. Na maquete, selecione uma peça ou use **Localizar** para ir à primeira pendência. Aperte **Marcar** e feche o console. Na **Planta 2D**, basta clicar no quadrado da peça. O norte fica no alto, as setas indicam a orientação e as hachuras indicam onde deixar espaço livre.
2. Siga o indicador na borda da tela até aparecer a mira. Leia a distância e, se houver, a face exigida. A seta no contorno mostra para onde a peça deve apontar. Na imagem, a Entrada de Carga deve ficar voltada para o sul.
3. Corrija a posição em vermelho ou instale a peça que falta em ciano. Ao resolver a pendência, a marca fica verde por cerca de um segundo e meio e se apaga. Quando os drones estão em serviço, eles também podem concluir o encaixe.

![Entrada de Carga a cinco blocos, voltada para o sul](qa/expansao/marca-na-obra.jpg)

**Exemplo de obstrução.** A Câmara de Calibração exige um vão vazio. Se houver ouro ali, o console pede para liberar o vão e os drones aguardam. Remova o ouro se quiser liberar o espaço. Não é preciso fornecer um item para preencher o vão.

| Obra aguardando | Espaço liberado |
| --- | --- |
| ![A marca vermelha aponta o bloco de ouro](qa/expansao/vao-obstruido.jpg) | ![A marca verde confirma que o vão ficou livre](qa/expansao/vao-livre.jpg) |

Cada jogador mantém uma única marca por vez, por até dois minutos de jogo em cada posição. Para removê-la antes, use **Desmarcar** ou clique novamente no mesmo quadrado em 2D. **F1** oculta a indicação junto com a interface. Sair do mundo, morrer, mudar de dimensão, retirar ou descarregar o console ou trocar a planta encerra a indicação. Marcar uma posição mantém o projetor, o andar compartilhado e a fila dos drones como estão.

### Planejamento fora do jogo

Baixe o arquivo [maquetes.html](maquetes.html) e abra-o no navegador. No GitHub, use o botão para baixar o arquivo bruto. As 39 configurações das 15 máquinas já estão no arquivo. O visor funciona sem servidor e sem abrir o mundo.

- Escolha o tamanho e a **Frente do console**. A posição do console é a referência das coordenadas. Gire a vista para observar a planta sem mudar a orientação escolhida.
- **Texturas** ou **V** alterna os modelos do mod em repouso e o diagrama por cores. Os blocos do jogo base aparecem em cores simples. Clique numa peça e use **Z** para ampliar. Use as setas do contador ou `[` e `]` para percorrer as posições dela.
- Use **De cima** para abrir o mapa com o norte no alto e **Um andar** para isolar a camada. A lista de materiais permite localizar todas as ocorrências de uma peça.
- Com X, Y e Z em zero, as posições são relativas ao console. Informe as coordenadas dele no mundo para obter as posições absolutas.
- **Lista de materiais** gera um TXT com pilhas e sobras. **Posições CSV** inclui faces, peças opcionais e vãos. Os arquivos cobrem a planta inteira, mesmo se estiver vendo um único andar. O visor mostra a necessidade total do projeto, sem descontar o estoque da doca ou blocos já instalados.

![Maquete offline do Cérebro de Matriosca com a lista de materiais](qa/expansao/maquetes-offline.jpg)

<details>
<summary>Como conferir ou atualizar as plantas do visor</summary>

Use um mundo descartável do Minecraft 26.1.2 como origem e diretórios de teste separados. A cena de cliente salva cada planta em coordenadas relativas, sem dados de jogadores.

```bash
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle runClient \
  -PproductionPreview=blueprints -PbiofuelPreviewDir=build/qa-plantas \
  -PbiofuelSeed=/caminho/do/mundo-descartavel
python3 tools/export-maquetes.py build/qa-plantas/assembly-plans --check
```

Para substituir os dados do HTML após alterar um projeto, repita o comando Python sem `--check` e revise a diferença. A cena `assembly-guide` verifica a entrega com marca ativa, o vão bloqueado e a retomada. A cena `megastructures` mostra os quadros de Invar sozinhos e em conjunto.

</details>

## Computação em paralelo

[![Câmara em serviço, três gabinetes e quatro tornos](qa/expansao/gabinetes.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/gabinetes.mp4)

A fila, o estoque e as entregas ficam no Computador Quântico. O gabinete completo exibe o refrigerador de placas douradas atrás do vidro. As luzes do chip acendem quando os qubits se estabilizam. Quanto maior o gabinete, mais lotes independentes ele despacha. Para ver quatro serviços simultâneos, ligue quatro Tornos de Precisão aos mesmos cabos de dados, alimente cada um com energia e peça um lote grande de engrenagens. Uma etapa que usa o produto de outra espera a entrega.

### A primeira calibração

1. Grave a Cápsula Óptica com um quartzo na Gravadora de Circuitos. A gravação usa 400 FE e produz um Núcleo Bruto.
2. Coloque a **Câmara de Calibração** no centro da frente de um espaço de 3×3×3. Abra **Planta** e pressione **Projetar**. A projeção fica no mundo com a tela fechada. Passe o mouse nas células para ver bloco, coordenadas e frente. **Localizar** leva à camada do primeiro erro.
3. Monte as camadas à mão ou use **Montar** com as peças no inventário. A assistência coloca somente peças do andar escolhido em espaços livres e respeita as permissões de construção. No criativo, dispensa os materiais. Se encontrar algo ocupando um encaixe, confira a indicação do console.
4. Coloque o Núcleo Bruto na entrada da esquerda, forneça energia por trás e um cilindro de nitrogênio na lateral direita. Pressione **Ligar** e acompanhe os dez pulsos na câmara. Cada leitura concluída debita 120 FE e 50 mB. O ciclo usa 1.200 FE e 500 mB. O restante do nitrogênio fica na entrada. Recolha o cilindro vazio.
5. Retire o núcleo calibrado da saída frontal direita. Grave um Gabinete de Controle com esse núcleo por mais 800 FE para obter o **Console de Computação**.

### Dimensionamento

| Estrutura | Canais máximos | FE por despacho normal | Dissipadores para carga plena sem ME | Carga por tarefa |
| --- | ---: | ---: | ---: | ---: |
| 7×7×7 | 2 | 32 | 1 | 2 |
| 9×9×8 | 3 | 26 | 3 | 3 |
| 11×11×9 | 4 | 20 | 4 | 4 |

Use as setas para escolher largura, profundidade e altura. A menor câmara tem janela de 5×5 blocos, feita de Vidro de Câmara, que não mostra emendas. Os consoles colocados antes desta versão preservam as dimensões originais, com vidro comum. Para passar ao tamanho novo, desmonte a câmara e coloque o console outra vez. Confira o vidro e as demais peças na planta antes de reativá-los. Instale o computador um bloco acima do piso, feche a frente com Vidro de Câmara e conecte os dados atrás. Forneça FE à esquerda, coloque um cilindro de N₂ à direita e recolha o vazio na mesma porta. Clique em **Preparar**. O console faz o vácuo, resfria o núcleo e estabiliza os qubits. Use **Abrir rede** após a preparação. Se faltar energia ou uma janela quebrar, o computador fica indisponível. O banho de 1.000 mB é recuperado no próprio gabinete. A supervisão custa 1 FE a cada 5 ticks com carga.

Cada dissipador retira 4 unidades de calor. Para ganhar mais 4, pare o console e clique nele com um cilindro de hélio-3 da cascata e um de hélio-4 da fusão, em qualquer ordem. Os cilindros voltam vazios. A mistura fica selada no console. Prepare outra vez para acompanhar as metas de 50 K e 4 K e a diluição até 10 mK. As temperaturas representam etapas simuladas do jogo. O circuito de hélio é separado do banho de nitrogênio.

- **Automático** limita os canais ao que os dissipadores aguentam.
- **Econômico** mantém um canal.
- **Turbo** libera todos os canais por mais 4 FE por despacho. Se a carga térmica ultrapassar a dissipação, o calor sobe. A proteção dispara em 85% e aguarda 30% para voltar. Instale mais dissipadores ou mude o perfil para sustentar a produção.

Uma peça removida ou invertida interrompe os trabalhos vinculados. Corrija a montagem e eles retomam o progresso. Para redimensionar, termine os pedidos, pare o console e desengate o computador antes de desmontar. Guarde as peças e recupere o conteúdo de cada porta.

### Sala criogênica de formato livre

Os três gabinetes prontos continuam iguais. Para desenhar a própria sala, feche um espaço de 27 a 4.096 blocos internos em qualquer formato, com um único Computador Quântico dentro.

1. Feche piso, paredes e teto com **Painel de Isolamento**. Quinas e arestas podem ficar vazias, mas o acabamento fica melhor com elas preenchidas. O **Vidro de Vácuo** é opcional e as janelas vizinhas se unem em uma só. Racks e dissipadores também vedam, mas deixam entrar mais calor. Vidro comum e Estrutura de Invar servem só para os três gabinetes prontos.
2. Encaixe o console na parede com a tela para fora e a parte de trás voltada para o interior. Coloque também na casca uma entrada de FE e uma criogênica. A Tomada de Dados liga o computador à rede de fora.
3. Ponha o **Trocador de Calor Criogênico** na parede, com a serpentina para dentro e a ventoinha para fora. Ele retira 12 unidades de calor com o ar livre. Gelo compactado, gelo azul ou água perto da saída ajudam. Um bloco na frente da ventoinha zera a troca e o console avisa.
4. Distribua os racks. Com 14 racks a sala tem dois canais, como o gabinete 5×5×5, e cada oito racks a mais liberam outro, até 16. Os despachos ficam mais baratos até o mínimo de 8 FE.
5. Clique em **Preparar**. Se houver vazamento, o console mostra a posição da abertura. Salas maiores que o gabinete 9×9×7 demoram mais para evacuar.

Com a sala selada, os painéis se fundem em chapas lisas e a parte de fora ganha rodapé, pilares, coroa e moldura nas janelas, em qualquer formato. A faixa de luz da coroa fica apagada em repouso, ciano em serviço e âmbar com uma porta vazando ou calor acima de 70%. Abrir um bloco desfaz o conjunto.

A **Porta Hermética** fecha sozinha em 90 ticks e espera quem estiver na passagem. Uma porta aberta direto para fora aquece a sala aos poucos, sem derramar o banho nem parar os pedidos na hora. Para quase não perder frio, use duas portas com um vestíbulo fechado entre elas. Enquanto uma está aberta, a outra trava e acende a luz âmbar. **Shift + clique** força a passagem.

O cenário de servidor `bash tools/verify-expansion.sh cryoroom` cobre vedação, portas, trocador e reinício. O cenário de cliente usa `-PproductionPreview=cryoroom`.

[Ver a demonstração](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/gabinetes.mp4) · [Câmara no Blockbench](../design/industrial/calibration_chamber.bbmodel) · [Console no Blockbench](../design/industrial/cabinet_console.bbmodel)

O cenário de servidor `bash tools/verify-expansion.sh facility` salva com quatro trabalhos em curso, reinicia, desmonta uma parte e força o limite de temperatura. O cenário de cliente usa `-PproductionPreview=cabinet`.

## Central da Fábrica

[![Visão geral, busca e saldos do banco na Central](qa/expansao/central.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/central.mp4)

Use **Abrir rede** no console. Na aba **Rede** do terminal, selecione o Computador Quântico e pressione **Central**. O painel se atualiza a cada meio segundo enquanto estiver aberto. Para voltar aos pedidos, use a seta do canto superior direito.

### Conecte a oficina

- Ligue o Cabo de Dados ao computador, às máquinas de produção e ao bloco central de cada Banco Atômico. Um gabinete vinculado aparece junto com o computador. Para outras estruturas, leve um cabo até o console.
- Para incluir um baú ou barril, coloque um **Leitor de Estoque** com a traseira contra ele e o visor de barras virado para fora. Ligue o cabo ao leitor. Em um baú duplo, basta um leitor. A lista mostra as coordenadas de cada metade e soma cada pilha uma vez.
- O leitor também consulta máquinas compatíveis do mod que expõem telemetria ou uma porta de itens. Baús trancados, obstruídos, com tesouro ainda por gerar ou sem permissão ficam de fora. A Central não abre contêineres dentro de itens. Personalizações ficam agrupadas por tipo.
- Mantenha um computador por rede, com até 96 cabos e tomadas. A Central acompanha a parte carregada da dimensão atual. Se desconectar um ramo durante a consulta, a última posição permanece visível até fechar a tela. Os totais são recalculados imediatamente na próxima leitura.

### Leia as seis abas

| Aba | O que procurar |
| --- | --- |
| Resumo | Total físico, estoque disponível ao computador, reservas em curso, entregas, FE armazenados, nitrogênio, maior temperatura relativa e avisos. Clique no aviso para localizar a causa. |
| Itens | Pressione **Ctrl+F** e procure por nome sem acentos ou identificador. O botão ao lado de Tudo alterna a situação. Use A / 9 para mudar a ordenação. Selecione o item e depois um local para ver a ficha. |
| Banco Atômico | Confira os elementos, os braços e os projetos de cada banco. Use as setas para comparar. O total da rede é informativo. Uma montagem usa um banco de cada vez. |
| Dispositivos | Clique num bloco para ler as coordenadas, o estado, o progresso e as reservas de energia e refrigeração disponíveis. |
| Pedidos | Veja o total de pedidos, as quatro primeiras linhas e as falhas na produção. Volte ao computador para alterar a fila. |
| Mapa | Siga o caminho do computador até cada ponto. Passe o mouse sobre uma máquina, clique nela para abrir a ficha e use as setas para isolar um andar. A roda do mouse amplia a planta em torno do ponteiro. |

**Guardado** inclui o que está nos baús. Para o computador poder usar essas peças, abasteça a entrada com tubos ou coloque os itens no próprio computador. **Reservado** indica materiais ou resultados de uma tarefa em andamento. **Entrega** indica a saída do computador. Os saldos dos elementos ficam separados dos itens físicos.

[Vídeo da consulta](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/central.mp4) · [Leitor no Blockbench](../design/industrial/stock_reader.bbmodel)

Reproduza a consulta com `-PproductionPreview=central` e a verificação em servidor com `bash tools/verify-expansion.sh central`. O cenário do vídeo abastece o banco com uma célula de exemplo e simula uma queda de cabo durante a busca.

## Pátio de Expedição

[![Ponte do pátio, programação das rotas e reposição de cobre](qa/expansao/patio.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/patio.mp4)

Use o Pátio quando quiser manter várias linhas abastecidas. Cada saída da frente guarda uma peça e uma meta. O estoque de um barril servido pelo tubo fica fora dessa meta. Se o tubo retirar a produção continuamente, a rota continuará encomendando.

| Pátio | Saídas e entradas | Limite por viagem | Custo por item enviado | Ida e retorno |
| --- | ---: | ---: | ---: | ---: |
| 5×5×3 | 2 de cada | 4 | 6 FE | 45 ticks |
| 7×7×4 | 4 de cada | 8 | 4 FE | 40 ticks |
| 9×9×5 | 6 de cada | 16 | 2 FE | 35 ticks |

1. Fabrique um Carro de Içamento, Trilhos de Pórtico e o Pátio de Expedição. Escolha o tamanho no console e monte as camadas da planta. As mesas de roletes alinham as entradas traseiras e as saídas frontais.
2. Conecte a tomada traseira ao Cabo de Dados de **um** Computador Quântico do mesmo jogador. Abra o computador e ative **Liberar saída**. Ligue FE no lado esquerdo do pátio e alimente o computador e as máquinas de produção.
3. Abasteça as entradas traseiras com tubos ou à mão. O Pátio transfere materiais para as entradas do computador por 2 FE cada. As portas de trás alimentam um estoque comum. Os Leitores de Estoque continuam só para consulta.
4. Em **Rotas**, escolha o número da saída, clique no item, selecione uma meta de 1, 4, 8, 16, 32 ou 64 e pressione **Gravar meta**. O limite da pilha é respeitado. Volte a **Operação** e ligue.
5. Conecte os tubos na frente das saídas. Um comparador junto ao console mede a fração de metas completas. Com três das quatro atendidas, o sinal vale 11. Todas completas dão 15.

O perfil **Produzir e distribuir** usa as entregas já disponíveis e encomenda as unidades que faltam. **Somente distribuir** escoa o que estiver pronto. **Produzir com sinal de redstone** permite novos envios quando o console recebe sinal. Uma viagem já iniciada termina. A energia do envio é debitada na retirada da carga.

No vídeo, a segunda saída mantém 16 barras de cobre. Ao retirar 12, confira o movimento do carro e o retorno a 16. Para trocar o produto, retire a peça anterior. Uma saída bloqueada mostra a posição a corrigir. Para recuperar uma carga interrompida, pare e use **Desengatar**. Ao interromper uma rota, o computador deixa de iniciar novos lotes dela. O que já estava sendo fabricado volta ao estoque ao terminar.

[Vídeo do Pátio](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/patio.mp4) · [Console](../design/industrial/dispatch_yard.bbmodel) · [Carro](../design/industrial/gantry_trolley.bbmodel) · [Trilho](../design/industrial/gantry_rail.bbmodel) · [Mesa](../design/industrial/dispatch_track.bbmodel)

Use `-PproductionPreview=yard` para o cenário visual e `bash tools/verify-expansion.sh yard` para o servidor com reinício, interrupção da ponte, falta de receita, saída obstruída, sinal de redstone e perda de rede.

## Reator de Núcleo

[![Três usinas, janela de conversão, alarme e medição da saída](qa/expansao/reator.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/reator.mp4)

Uma Carga de Núcleo combina ametista, redstone e cerâmica refratária. A receita rende duas unidades. O reator converte cada unidade em eletricidade e uma Matriz Exaurida. As grandezas são regras fictícias do jogo.

**De onde vem a ideia?** Em uma usina nuclear de fissão, o núcleo é a região do reator onde o combustível libera calor. Em usinas como as de Angra, um circuito leva esse calor até um gerador de vapor. O vapor gira a turbina acoplada ao gerador elétrico. No Quantum Industries, essa cadeia é condensada em pulsos de FE. A receita de ametista faz parte da ficção do mod.

| Planta | Dissipadores de base → nominais | Potência de base → nominal | Pulsos e produção por carga | Água por carga |
| --- | ---: | ---: | ---: | ---: |
| 7×7×5 | 2 → 2 | 40.960 FE/t | 40 × 204.800 = 8.192.000 FE | 1.000 mB |
| 9×9×7 | 2 → 4 | 37.120 → 74.240 FE/t | 36 × 371.200 = 13.363.200 FE | 1.800 mB |
| 11×11×9 | 4 → 8 | 61.440 → 122.880 FE/t | 32 × 614.400 = 19.660.800 FE | 3.200 mB |

1. Reserve a área atrás do console. Escolha a planta, confira **Materiais** e use o projetor por camada. Deixe o miolo vazio ao redor da coluna. Procure os pontos azuis das aletas nos quatro cantos.
2. De frente para o console, forneça água no lado esquerdo da usina por tubos ou baldes na face da entrada. A capacidade é de 16 baldes. Conecte a rede elétrica no lado direito. A saída guarda 16.384.000 FE e fornece até 131.072 FE por tick entre cabo e consumidores externos. Use o [Cabo de Alta Tensão](HIDRELETRICA.md#cabo-de-alta-tensão).
3. Na frente, ponha a carga à esquerda do console e recolha a matriz à direita. Ligue no perfil **Automático**. Se faltarem aletas opcionais, ele espaça os pulsos. **Nominal** exige a quantidade da tabela. **Redstone** acompanha o sinal junto ao console.
4. Acompanhe o núcleo pela janela e a produção no painel. A margem compara os dissipadores instalados com os necessários para a potência plena. A energia gerada fica registrada mesmo depois de escoar. A Central da Fábrica lê o conteúdo **atual** das portas quando há Cabo de Dados junto ao console.
5. Se a estrutura quebrar, faltar água ou a saída lotar durante a conversão, corrija a causa e clique em **Ligar**. Cada pulso concluído mantém seu crédito e seu gasto. A planta fica travada até o fim do lote. Desmontar o próprio console com uma conversão em curso devolve a matriz gasta.

Para uma estação isolada, os 8.192.000 FE da versão pequena cabem na porta duas vezes. Para aproveitar uma carga inteira na grande, escoe pelo menos 3.276.800 FE durante o ciclo, começando com a saída vazia. Recicle duas matrizes com uma bola de argila no Cadinho de Indução para recuperar um Tijolo Refratário.

[Vídeo da usina](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/reator.mp4) · [Console](../design/industrial/core_reactor.bbmodel) · [Câmara](../design/industrial/converter_core.bbmodel) · [Visor](../design/industrial/pulse_window.bbmodel)

Para reproduzir a cena, use `-PproductionPreview=reactor`. O cenário `bash tools/verify-expansion.sh reactor` monta em sobrevivência e reinicia o servidor com quatro pulsos registrados e 51 mB no tanque.

## Reator de Cristal do End

[![Prismas e captação no End em duas potências](qa/expansao/cristal.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/cristal.mp4)

**A ideia vem do próprio jogo.** No Minecraft, o cristal emite um feixe que cura o dragão. Na oficina, os prismas captam um feixe fictício para gerar FE. Na física, a luz transporta energia. Uma célula fotovoltaica pode converter parte dela em eletricidade, enquanto um prisma desvia a luz. A conversão do feixe e o consumo de N₂ são regras desta máquina.

Para alimentar um posto distante, leve ao End um console, as peças da planta, obsidiana, um Cristal do End e cilindros de nitrogênio. O console usa Condensado de Eco da linha atmosférica do End. Reserve uma área isolada de projéteis. O cristal mantém o comportamento normal do Minecraft, inclusive o risco de explosão ao sofrer dano.

| Planta | Dissipadores de base → nominais | Potência de base → nominal | FE por pulso | N₂ por pulso |
| --- | ---: | ---: | ---: | ---: |
| 5×5×4 | 2 → 2 | 20.480 FE/t | 102.400 | 8 mB |
| 7×7×5 | 2 → 4 | 20.480 → 40.960 FE/t | 204.800 | 12 mB |
| 9×9×6 | 4 → 8 | 38.400 → 76.800 FE/t | 384.000 | 16 mB |

1. Confira as setas dos quatro prismas de captação. Aponte as lentes para a obsidiana do centro. Termine a estrutura antes de colocar o cristal no pedestal.
2. Ligue a porta da direita a um consumidor ou acumulador. Pela esquerda, entregue os cilindros e recolha os vazios. Um tubo pode fazer esse serviço. Se a porta de retorno lotar, retire os vazios para liberar outro cilindro.
3. Use **Automático** para aproveitar a refrigeração instalada. Cada pulso nominal leva cinco ticks. **Nominal** pausa se o número de dissipadores cair. **Redstone** só gera com o console energizado por sinal.
4. Confira a carga e a saída. A captação pausa quando falta o cristal, o resfriamento acaba ou a energia fica represada. Ela retorna sozinha após a correção. Use **Parar** para imobilizar o conjunto durante manutenção.

O reator grande entrega 62 pulsos com um cilindro cheio. Os 8 mB restantes se somam ao próximo. O cristal permanece no pedestal. Um segundo cristal sobreposto bloqueia a captação.

[Vídeo no End](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/cristal.mp4) · [Console](../design/industrial/crystal_reactor.bbmodel) · [Prisma](../design/industrial/prism_head.bbmodel) · [Coluna](../design/industrial/resonant_strut.bbmodel)

Reproduza a cena com `-PproductionPreview=crystal` e o cenário de recarga com `bash tools/verify-expansion.sh crystal`.

## Usina Geotérmica do Nether

**Um lago de lava é uma fonte de calor.** Uma usina geotérmica real perfura até a rocha quente, traz vapor à superfície e o devolve ao subsolo já condensado. Aqui a fonte é o mar de lava do Nether. A quantidade de lava ao alcance define a potência, e ela não é gasta. A capacidade infinita do lago é uma regra do jogo.

A usina só funciona no Nether. Monte-a logo acima da superfície da lava. A medição cobre a área da planta mais dois blocos para cada lado, até oito blocos abaixo do console, e se repete a cada cinco segundos.

| Planta | Lava para potência total | Água no circuito | Dissipadores de base → nominais | Potência de base → nominal |
| --- | ---: | ---: | ---: | ---: |
| 5×5×4 | 128 blocos | 4 baldes | 2 → 2 | 15.360 FE/t |
| 7×7×5 | 256 blocos | 8 baldes | 2 → 4 | 17.920 → 35.840 FE/t |
| 9×9×6 | 512 blocos | 16 baldes | 4 → 8 | 35.840 → 71.680 FE/t |

1. Coloque o console sobre uma passarela rente à lava e siga a planta. Só contam blocos de lava parada. A usina começa a girar com 25% do lago pedido e cresce na mesma proporção até 100%.
2. Encha o circuito uma vez pela porta da esquerda, com baldes ou tubo. A água circula e não é consumida.
3. Ligue a porta da direita a uma linha de alta tensão, ou mande a energia para casa.
4. Ligada, a usina mantém a própria área carregada e continua trabalhando sem jogadores por perto.

### Energia entre dimensões

Agache e clique de mãos vazias em uma **Bateria de Alta Tensão** da sua base. Ela passa a ser a sua bateria de casa. Toda Saída de Energia sua que esteja em outra dimensão atende primeiro os cabos locais e manda o restante para ela, sem perda. Isso vale para esta usina, para o Reator de Cristal do End e para qualquer outra estrutura com a mesma saída.

- Cada pessoa tem uma bateria de casa. Escolher outra troca o destino, e clicar de novo na mesma desfaz a ligação.
- A área da bateria fica carregada enquanto ela for a de alguém.
- Se a bateria encher ou sumir, a energia espera na saída.
- Cada saída envia até 131.072 FE/t. A bateria recebe até 1.000.000 FE/t.

[Console](../design/industrial/geothermal_plant.bbmodel)

Reproduza a cena com `-PproductionPreview=geothermal`. O cenário `bash tools/verify-expansion.sh geothermal` monta a usina em sobrevivência, confere a medição do lago, o circuito fechado e a conservação da energia entre as dimensões, e reinicia o servidor.

## A bruma do End

![Colunas em três tamanhos, visor de pressão e experimento de adsorção](qa/expansao/enderina.jpg)

**O que a fruta do coro carrega do End?** Na história da oficina, a superfície porosa do carvão retém uma molécula da bruma, a **enderina**. A fruta estourada ajuda a preparar uma amostra e uma magnetita dá ao salto um destino conhecido.

1. No End, use três filtros e um cilindro vazio no Coletor Atmosférico. Passe a amostra pelo Compressor de Pistões, pelo Trocador de Calor e pela Coluna Criogênica. Só o coletor precisa ficar no End.
2. Na bancada, junte **1 condensado de eco, 1 fruta do coro estourada e 1 frasco de vidro**. Uma amostra rende uma ampola.
3. Abra a **Coluna de Adsorção**. Escolha a escala antes de ligar. Use a planta andar por andar e confira os blocos na aba de materiais. A frente recebe amostras por uma porta e devolve ampolas pela outra. Ligue energia na lateral marcada FE.
4. Comece sem dissipadores. Veja o ponto amarelo avançar no gráfico ao aumentar a pressão com **+**. Ajuste o resfriamento pelo botão **Resfriar**. As aletas ativas usam nitrogênio. Ponha cilindros na entrada criogênica e retire os vazios por ali.
5. Use uma ampola na **magnetita** para vincular uma dose. Beba na mesma dimensão, a até **96 blocos**, para voltar ao alto da pedra. O destino precisa estar carregado, liberado para o jogador e com dois blocos de ar acima. Uma viagem concluída devolve o frasco no modo Sobrevivência. Se o salto falhar, você conserva a dose.

| Planta | Amostras por lote | Dissipadores para o máximo | 100 kPa sem aletas | 400 kPa com todas as aletas |
| --- | ---: | ---: | ---: | ---: |
| 3×3×4 | 1 | 2 | 512 FE | 800 FE e 120 mB de N₂ |
| 5×5×6 | 2 | 4 | 768 FE | 1.200 FE e 240 mB de N₂ |
| 7×7×8 | 4 | 6 | 1.024 FE | 1.600 FE e 360 mB de N₂ |

O quadro mostra o custo de **um lote**, mesmo quando faltam amostras para ocupar todas as vagas. Por isso vale a pena acumular quatro antes de ligar a maior coluna. Se o suprimento falhar, o saldo fica reservado dentro da máquina. Com a coluna parada, **Desengatar** devolve as amostras e zera o progresso desse lote. Os gastos já feitos permanecem.

### Experimento de adsorção

Abra **Experimentos** no Códice e compare os pontos. A **100 kPa**, o ritmo básico é **64%**. A **400 kPa**, vai a **91%**. Ative o resfriamento completo e chega a **100%**. São 32, 22 e 20 etapas de cinco ticks. Subir a pressão custa energia e pode diminuir o tempo de espera. Para economizar FE por ampola, uma coluna grande e cheia a baixa pressão é uma boa opção.

Na isoterma de Langmuir, uma superfície ideal tem um conjunto finito de sítios. Para uma pressão parcial *p*, a fração ocupada é *p / (p + p½)*. Na pressão *p½*, metade dos sítios está ocupada. Conforme o leito satura, outro aumento de pressão produz uma mudança menor.

Na simulação, resfriar o leito favorece a adsorção e reduz *p½* de 65 para 25 kPa. A barra de rendimento indica a cobertura relativa ao melhor ajuste e controla a velocidade do lote. A enderina, os valores da substância, a conversão de cobertura em velocidade e o salto guiado são invenções do mod. A adsorção em superfícies é real.

[Ver o salto no Minecraft](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/enderina.mp4) · [Console](../design/industrial/sorption_column.bbmodel) · [Leito](../design/industrial/sorption_bed.bbmodel) · [Cabeçote](../design/industrial/fraction_head.bbmodel)

Reproduza a cena com `-PproductionPreview=sorption` e confira lotes, reinício e impedimentos ao salto com `bash tools/verify-expansion.sh sorption`.

## O síncrotron

![Síncrotron durante a leitura e painel de controle da volta](qa/expansao/sincrotron.jpg)

O anel usa quatro ímãs de curvatura para mudar a direção do feixe e quatro cavidades de radiofrequência para acelerá-lo. O console divide a volta em quatro setores. Cada passagem válida acende um monitor e registra uma marca. O quarto registro completa o **Testemunho de Pulso**.

| Planta | Guias | Cartuchos por volta | Dissipadores extras | Custo da volta a 90° com todos os dissipadores |
| --- | ---: | ---: | ---: | ---: |
| 9×9×3 | 24 | 1 | 2 | 4.640 FE e 320 mB de N₂ |
| 15×15×5 | 48 | 2 | 4 | 6.960 FE e 560 mB de N₂ |
| 21×21×7 | 72 | 4 | 6 | 9.280 FE e 800 mB de N₂ |

1. Instale o console no centro da borda da frente. Deixe espaço para a planta atrás dele e escolha a escala. As guias ficam no andar 1, 2 ou 3, conforme o tamanho. Use a planta para conferir as setas das peças de canto.
2. Na bancada, ponha uma ametista no centro, quatro pepitas de ferro nos cantos e quartzo nas quatro casas restantes. Coloque os **quatro cartuchos** na entrada ao lado do console. Alimente energia e cilindros de nitrogênio pelas portas da frente.
3. Observe o marcador da fase no visor. Na aba **Experimentos** do Códice, suba de 45° para 90°. O ritmo passa de 64% a 91%. Instale o conjunto de dissipadores e ligue o reforço de resfriamento para chegar a 100%. A refrigeração básica continua obrigatória.
4. Desligue a alimentação ao fim do terceiro setor. Verifique que o console guarda o lote e as marcas. Ao restabelecer o fornecimento, o feixe conclui o setor restante. Falta de espaço, de nitrogênio ou de uma região carregada também suspende a operação.
5. Inverta uma guia durante outra volta. Ao detectar a falha física o console aponta a coordenada, descarta as marcas da volta e conserva os cartuchos. Ao corrigir a guia, a volta recomeça. O histórico de leituras e os gastos anteriores permanecem. Para recuperar os cartuchos, pare e use **Desengatar**.

### Difração do quartzo

![Coroa de sensores e projeção dos quatro anéis no síncrotron](qa/expansao/coroa-difracao.jpg)

A coroa sobre a câmara tem 12, 20 ou 28 sensores. Ela aparece quando a planta está completa, sem exigir novas peças. O traço âmbar acompanha a leitura em curso. Cada setor só ganha a cor definitiva depois da confirmação do console. Uma pausa de energia suspende a varredura e conserva as marcas.

Na aba **Difração**, compare os três comprimentos de onda. A borda acompanha a volta real. Os quatro anéis internos são uma simulação de difração de pó de quartzo α, usando quatro famílias de planos selecionadas. Passe o mouse sobre a linha ou o anel para associá-los. Os títulos das colunas explicam as unidades. O painel local pode mudar de λ sem afetar a fase de RF, os custos, os produtos ou a referência de 1,5406 Å projetada no mundo.

Para primeira ordem, a lei de Bragg dá **λ = 2d sen θ**. O feixe é desviado de **2θ**. Num detector plano a **L = 100 mm**, o raio é **R = L tan(2θ)**. No plano (112), passar de 1,00 para 1,5406 Å aumenta o raio de 62,3 para 119,8 mm. A simulação usa a célula hexagonal com a ≈ 4,913 Å e c ≈ 5,405 Å. Ela prevê as posições dos anéis. As cores, os setores e a escala da projeção são recursos visuais do jogo. A intensidade e a composição mineral não são medidas.

### De onde vem a curva

O campo elétrico de uma cavidade de radiofrequência oscila. A energia recebida por uma partícula depende da fase no instante em que ela cruza a cavidade. Na convenção desta bancada, o ganho relativo ideal cresce com o seno da fase até 90°. Um síncrotron real combina várias condições de estabilidade e sincroniza os campos com o feixe. O maior ganho instantâneo pode não ser o ajuste mais estável.

O mod converte esse ganho em trabalho a cada cinco ticks. As aletas corrigem uma perda fictícia de até 9%. Cada setor precisa de mil unidades e confirma a leitura antes do seguinte. No menor anel sem aletas, uma volta a 45° leva 64 etapas e consome 5.120 FE e 256 mB de N₂. A forma quadrada do anel, a luz visível e a gravação em ametista fazem parte da linguagem do Minecraft.

[Ver o ensaio de interrupção](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/sincrotron.mp4) · [Console](../design/industrial/synchrotron.bbmodel) · [Cavidade](../design/industrial/rf_cavity.bbmodel) · [Ímã](../design/industrial/bend_magnet.bbmodel) · [Guia](../design/industrial/pulse_guide.bbmodel)

Reproduza a cena com `-PproductionPreview=ring` e a interrupção com reinício em `bash tools/verify-expansion.sh ring`.

## Pósitrons sob custódia

![Acoplamento entre o síncrotron e a armadilha, reserva em queda e leitura de um lote](qa/expansao/positrons.jpg)

**O que sai da máquina é um processador examinado.** Os pósitrons ficam no vácuo entre os eletrodos enquanto o campo está sustentado. Cada pacote usado na medição corresponde a um chip. O anel também continua entregando seus testemunhos.

### Como montar

1. No síncrotron, abra **Acoplamento**. Clique em **Projetar**. Vá ao quadrado indicado e instale o console da armadilha com a frente para fora. Os dois consoles precisam pertencer à mesma pessoa e ter a mesma seleção de escala. O alvo da armadilha encosta na cavidade traseira do anel.
2. Arme uma estrutura de cada vez usando a planta. Para os dois detectores, combine uma ampola de enderina, ametista, lente, chapas de invar e processador. Instale as réguas de vácuo na parede traseira para destacar o movimento contra o fundo escuro. Preserve o espaço vazio no eixo da armadilha. Confira as duas setas dos detectores opostos.
3. Entregue à armadilha cilindros de nitrogênio, FE e **chips de fase**. Ligue a armadilha antes da volta do anel e espere o estado **Pronta**. O painel de acoplamento confirma os consoles. A aba de operação indica se a estrutura e as reservas já aceitam injeção.
4. Processe os cartuchos no anel. Uma volta concluída pode alimentar a armadilha com até um pacote por cartucho. A transferência acontece ao vivo quando as duas instalações estão carregadas, a armadilha está vazia e a reserva inicial pode ser paga. Um pulso que passou sem captura não fica em fila.
5. Recolha os **processadores caracterizados**. Com um deles, fabrique o **Gravador de Ajustes**. Agache e use no console para copiar a regulagem e a escolha de resfriamento. Use em outro do mesmo tipo para aplicar o perfil. A capacidade de refrigeração física da instalação de destino determina o resultado.

| Largura do anel | Armadilha | Distância entre consoles | Pacotes | Reserva inicial | Campo por 5 ticks |
| --- | --- | ---: | ---: | ---: | ---: |
| 9 | 5×5×5 | 13 | 1 | 160 FE e 40 mB | 8 FE e 2 mB |
| 15 | 7×7×7 | 21 | 2 | 320 FE e 60 mB | 16 FE e 3 mB |
| 21 | 9×9×9 | 29 | 4 | 480 FE e 80 mB | 24 FE e 4 mB |

O campo consome energia e N₂ mesmo com a saída cheia ou sem chips. A leitura custa recursos adicionais. Se quiser gastar menos por processador, prepare o lote completo antes de ativar o anel.

### O que mostram os detectores

![Armadilha de nove blocos com solenoides, cabeças de detecção e medidor da reserva](qa/expansao/camara-penning.jpg)

A armadilha completa ganha dois solenoides de cobre, detectores opostos e uma régua com cinco luzes em cada face. Cada luz representa até 20 ticks de reserva. A luz fica âmbar quando a reserva cai e laranja abaixo de 55 ticks. A estrutura menor deixa dois vãos na bobina inferior para as aletas. O acabamento acompanha a planta de 5, 7 ou 9 blocos sem exigir outros materiais.

Em **Sinais**, **Ao vivo** lê a janela escolhida em **Operação**. Compare 150, 300 e 600 ps sem alterar o consumo. Passe o mouse pela curva para medir outro ponto. **Rever par** só fica disponível depois da primeira análise. A animação representa o evento do último lote em câmera lenta. Ela não repete a produção.

![Repetição de um evento na aba Sinais com a curva ideal em 600 ps](qa/expansao/sinais-positrons.jpg)

| Janela | Eventos no modelo ideal | Ritmo sem aletas | Ritmo com todas as aletas ativas |
| --- | ---: | ---: | ---: |
| 150 ps | 71,3% | 65% | 71% |
| 300 ps | 91,8% | 84% | 92% |
| 600 ps | 99,3% | 91% | 100% |

### Duas escalas de tempo

**A reserva de campo** dura até 100 ticks, cinco segundos a 20 ticks por segundo. Se o suprimento cair, reponha energia e nitrogênio enquanto a barra diminui. A recarga consome recursos e tem prioridade sobre a leitura. O tempo conta inclusive quando a região sai de simulação e o restante do mundo continua rodando. Pausar o servidor inteiro congela o relógio.

**Parar** descarrega os pacotes no absorvedor. A perda de integridade da câmara ou o fim da reserva também provocam uma descarga. Os chips reservados continuam lá. Uma nova injeção compatível permite recomeçar a leitura. Se for desmontar, use **Parar** e **Desengatar** para retirá-los.

**A janela do detector** está em picossegundos. Em **Experimentos** no Códice, compare 150 e 600 ps. Com o modelo de vida média única, a fração ideal de eventos registrados até o tempo *t* é *1 − exp(−t/τ)*. A bancada usa *τ* de 120 ps como exemplo. O gráfico é relativo ao resultado em 600 ps. O ritmo vai de 65% para 91% e atinge 100% com resfriamento extra. Aumentar a janela aumenta o custo de cada etapa.

### O que vem da física

Um pósitron é a antipartícula do elétron e tem carga positiva. Em instalações reais, fótons suficientemente energéticos podem produzir um elétron e um pósitron nas proximidades de um núcleo. Armadilhas de Penning combinam campos elétricos e magnéticos para confinar partículas carregadas em vácuo.

Ao se aniquilar com um elétron, o pósitron pode produzir dois fótons. Para o par em repouso nesse canal, eles saem em sentidos opostos com 511 keV cada. O tempo de vida do pósitron no material pode revelar defeitos, como vacâncias na rede cristalina. Medir o chip caracteriza a amostra. Isso, por si só, não repara defeitos.

A enderina nos detectores, o envio de pacotes por volta, a luz visível, o resfriamento em percentuais e a autonomia de cinco segundos são escolhas do jogo. Um equipamento real requer várias etapas adicionais de geração, seleção, transporte e detecção.

[Ver a captura e a recuperação](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/positrons.mp4) · [Armadilha](../design/industrial/positron_trap.bbmodel) · [Detector](../design/industrial/gamma_detector.bbmodel) · [Solenoide](../design/industrial/trap_solenoid.bbmodel)

Reproduza a cena com `-PproductionPreview=trap` e a queda de energia através de um reinício com `bash tools/verify-expansion.sh trap`.

## Do calor à eletricidade

[Ver a central funcionando no Minecraft](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/fissao.mp4)

Com a estrutura completa, quatro linhas de vapor chegam à tampa. Quando a turbina gira, acompanhe o rendimento no ponteiro da fachada. Se as duas luzes piscarem em vermelho, confira o sinal de redstone e o estado da central antes do rearme.

**Se já tem um Reator de Núcleo**, finalize a carga, pare o equipamento e retire os itens das portas. Guarde as peças de ametista para o ciclo de ressonância. Use o console antigo como ingrediente da Central de Fissão. Reaproveite as paredes, os vidros e as portas na mesma escala. Substitua o centro por um Vaso de Fissão. A planta indica onde colocar o Gerador de Vapor, a Turbina com Alternador e o Condensador atrás da janela. A planta mostra também quais aletas de resfriamento são opcionais.

1. Instale uma tubulação de água na lateral e conecte a saída de energia a uma carga ou acumulador com espaço. Encha o reservatório antes de partir.
2. Coloque um Elemento Combustível Selado na entrada, ao lado do console. Mantenha uma [Linha de Microfabricação](#linha-de-microfabricação) produzindo elementos com pastilhas e camisas. A primeira etapa paga retira o elemento da fila.
3. Na aba **Ciclo**, observe o fluxo de energia. O calor produz vapor, o vapor gira a turbina e o alternador gera FE. O condensador devolve água ao circuito. O consumo em mB representa a reposição para o resfriamento.
4. Aponte o Casco de Armazenamento a Seco para a Saída de Produto. As faces de serviço devem ficar encostadas. Instale ambos com o mesmo jogador. O casco recolhe até 64 elementos usados, aceita leitura por comparador e permite retirada manual com a mão vazia ao agachar.

### Um elemento em cada escala

Estes valores pressupõem água e espaço de saída suficientes, todas as aletas, resfriamento ligado e fonte a 680 K durante o ciclo inteiro. A geração deposita um pulso de energia a cada 5 ticks. O medidor em FE/t mostra a média entre pulsos.

| Planta | Aletas básicas + extras | Ticks | Potência média | Água | Energia por elemento |
| --- | --- | ---: | ---: | ---: | ---: |
| 7 × 7 × 5 | 2 + 2 | 300 | 40.960 FE/t | 2.100 mB | 12.288.000 FE |
| 9 × 9 × 7 | 2 + 4 | 360 | 81.920 FE/t | 5.040 mB | 29.491.200 FE |
| 11 × 11 × 9 | 4 + 4 | 400 | 122.880 FE/t | 7.600 mB | 49.152.000 FE |

**Experimento.** Na planta menor, comece com duas aletas e 530 K. A potência é 26.624 FE/t. Suba até 680 K e compare os 36.864 FE/t. Ative mais duas aletas para chegar a 40.960 FE/t. Observe como a água por pulso muda de 25 para 35 mB. Se a água for o recurso escasso da base, vale calcular quanta energia cada balde entrega.

**Proteção.** Um sinal de redstone no console trava a partida. Durante o ciclo, perda de água, falta de espaço na saída ou acúmulo de FE também exigem intervenção. Identifique a causa no visor, resolva o problema e pressione **Ligar**. A central preserva a etapa paga até depois de reiniciar o mundo. Quebrar o console com uma carga em uso devolve um elemento usado.

### Quanto calor pode virar trabalho?

A fissão de um núcleo pesado libera energia. Em uma usina a vapor, o trabalho útil vem da transferência de calor entre regiões a temperaturas diferentes. Para uma máquina térmica ideal que opera entre dois reservatórios, o limite de Carnot é *1 − T fria / T quente*. Use temperaturas absolutas em kelvin. Com 296 K e 680 K, esse limite é de aproximadamente **56,47%**. Máquinas reais têm perdas adicionais.

Na curva do Códice, o mod usa esse ponto como **100% da potência de projeto**. As temperaturas são as dos reservatórios do modelo. A receita de bancada, a duração do combustível, as proteções e o armazenamento instantâneo são simplificações de jogo. O elemento usado permanece distinto da matriz de ametista descarregada.

[Fundamentos do ciclo de Carnot, OpenStax](https://openstax.org/books/university-physics-volume-2/pages/4-5-the-carnot-cycle) · [Como a fissão fornece eletricidade, AIEA](https://www.iaea.org/newscenter/news/what-is-nuclear-energy-the-science-of-nuclear-power)

## Painéis para o End

[Ver a aferição na Câmara de Calibração](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/paineis.mp4)

A mesma Câmara de Calibração de 3 × 3 × 3 que mede núcleos quânticos faz a leitura dos painéis. As conexões continuam nos mesmos lugares. A energia entra por trás, o nitrogênio pela direita e o material pela seta verde.

Use quatro vidraças azuis, duas chapas de invar, dois quartzos e um processador gravado para montar **quatro Painéis Orbitais Brutos**. Insira um deles diretamente na câmara ou use duas receitas e coloque os oito em volta de um Testemunho de Pulso. A segunda opção produz um cassete.

| Entrada | Leituras | Saída | FE gastos | N₂ normal | N₂ com resfriamento |
| --- | ---: | ---: | ---: | ---: | ---: |
| Um painel bruto | 10 | 1 | 1.200 | 500 mB | 600 mB |
| Oito painéis avulsos | 80 | 8 | 9.600 | 4.000 mB | 4.800 mB |
| Um cassete | 16 | 8 | 3.360 | 1.440 mB | 1.600 mB |

Estes números contam só o trabalho na câmara. Para comparar as duas rotas na fábrica inteira, inclua a energia e o nitrogênio da passagem pelo síncrotron e o cartucho mineral. Se a oficina já produz testemunhos, o cassete libera a câmara mais cedo para o próximo serviço. A rota avulsa permite montar a primeira estação antes de ter um acelerador.

**Calibração.** Uma fonte emite luz polarizada. Um segundo filtro deixa passar a fração *cos² θ* da intensidade incidente para um ângulo *θ* entre os eixos. Essa relação é a lei de Malus. Observe no Códice a simetria entre os dois lados da curva. Girar de −32° até 0° leva a taxa do mod de 65% a 91%. Continue até +32° e a taxa volta a cair.

O resfriamento adicional do sensor leva a taxa a 100% no alinhamento. Ele acrescenta 10 mB de N₂ a cada leitura que o utiliza. Esse bônus e os custos por leitura são regras de jogo. Colocar oito painéis em um cassete representa uma medição com referência compartilhada.

**Lotes.** Cada pilha na saída compartilha um número visível na descrição dos painéis. A peça que entra na câmara recebe o número na primeira exposição. Esvazie a saída antes dela para iniciar outro lote. A etiqueta serve para rastrear a origem das placas. As permissões de comando ficam no servidor.

Parar a máquina descarta apenas a exposição incompleta. A peça fica no berço. Desengatar devolve a peça sem restituir energia nem nitrogênio das leituras já feitas.

[Polarização da luz e lei de Malus, OpenStax](https://openstax.org/books/university-physics-volume-3/pages/1-7-polarization)

## Cérebro de Matriosca

[Ver a montagem e a perda de um setor no End](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/matriosca.mp4)

O console fica no centro de um volume de **31 × 31 × 19**. Reserve 15 blocos horizontais em cada direção e 18 acima do ponto de instalação. Escolha uma área do End onde você possa construir. Para usar uma plataforma, ponha o piso abaixo do nível do console.

A aba **Materiais** lista as 576 peças obrigatórias além do console. As quatro aletas extras aparecem à parte. Em **Planta**, avance do nível 0 até o +18. **Montar** usa os blocos da mochila na camada selecionada. Você também pode seguir a projeção e encaixar os blocos à mão. Uma seta no holograma indica para onde virar a face de serviço.

### Os quatro setores

Abra **Anéis** e escolha uma das três camadas para localizar as conexões. Cada coluna representa uma direção do mundo. Equipamentos em colunas diferentes trabalham em paralelo. Uma coluna só participa quando os três serviços estão disponíveis.

| Anel | Nível e diâmetro | Montagem em cada direção |
| --- | --- | --- |
| Cálculo | +4, 9 blocos | Vire o Nó de Processamento para fora e instale o rack acima. Redstone sob o nó permite isolá-lo. |
| Refrigeração | +10, 17 blocos | Coloque cilindros de N₂ no lado de entrada do radiador. Recolha os vazios no Retorno Criogênico do outro lado. |
| Captação | +16, 31 blocos | Instale de um a oito painéis calibrados do mesmo lote em cada coletor. Conecte uma fonte de FE ou um acumulador à entrada logo acima. |

Passe o cursor na tabela para ver as coordenadas e o número do lote. As peças já medidas na câmara continuam instaladas. Para trocar o lote, retire a pilha antiga com a mão vazia ao agachar.

**Primeira partida.** Conclua a montagem e pressione **Ligar**. O painel registra doze verificações locais conforme as condições de cada módulo ficam satisfeitas. A captação fictícia do End acrescenta 5 FE por painel a cada 10 ticks até encher a reserva daquele setor. Com oito painéis são 40 FE por pulso. Cada nó em serviço usa 120 FE no mesmo intervalo. Alimente a diferença ou deixe os acumuladores recarregarem entre etapas.

**Primeiro cálculo.** Insira um Chip de Fase para fabricar um Circuito de Enlace Orbital. Um Processador Caracterizado pela armadilha de pósitrons rende quatro circuitos no mesmo tempo. A saída precisa comportar o lote inteiro. O chip fica no console durante o serviço. Pare a máquina e use **Desengatar** para recuperá-lo se precisar cancelar.

**Registro 01.** Para autorizar a comunicação da instalação, use a Planta Orbital da Estação de Retorno no console. O servidor compara a cópia com o registro confirmado no mundo. Agache e use a planta no console para revogar a autorização. Os cálculos locais funcionam desde a primeira montagem.

### Fabricar pelo terminal

No **Estoque**, aperte o botão do meio do mouse sobre um item e escolha a quantidade. O terminal verifica a rede e os insumos do pedido inteiro. Se houver uma só rota disponível, ela fica selecionada. Quando aparecer **Como fabricar?**, clique em uma opção e confirme em **Fabricar**. A busca e a posição no estoque são preservadas. Use **Ctrl+F** com a receita aberta para pesquisar outra peça sem enviar o pedido.

O computador grava a receita final escolhida e calcula os componentes intermediários à medida que trabalha. A **Bancada do Quantum** usa a grade da CPU. Uma receita de máquina identifica a estação. **Receita + banco** permite buscar materiais intermediários nos blueprints do banco. Uma rota comum aguarda os ingredientes se eles acabarem depois da confirmação. Receitas especiais, como tingir ou copiar mapas, continuam na bancada comum.

Para misturar itens do Applied com átomos, encoste uma **Interface ME** de bloco inteiro na saída de dados traseira do gabinete e ligue o banco ao Cabo de Dados. A rede ME precisa de energia, armazenamento acessível e permissão para retirar os itens. O dono precisa estar online. Pedidos feitos no terminal já buscam os ingredientes no ME. Para regras de reposição, ative também o abastecimento automático.

O Quantum usa primeiro os itens locais, depois os itens simples disponíveis no ME e pede ao banco só os materiais que faltam. Por exemplo, com um lingote de cobre na célula ME e o blueprint de cobre no banco, **Rede ME + banco** faz um para-raios usando o lingote e **2 Cu**. Passe o cursor sobre a rota para conferir as origens. O custo em FE cobre a fabricação e os envios. A câmara e o ME consomem energia à parte. Se os insumos mudarem antes da confirmação, consulte a nova proposta. Se o ME cair, o pedido mantém o limite de montagem aprovado para cada material, mesmo ao salvar o mundo. Ao reconectar a rede, a fila volta a procurar o ingrediente.

O [Refined Storage](QUANTUM_UI_DESIGN_SYSTEM.md#refined-storage) funciona da mesma forma. Encoste a **Interface** dele na saída de dados traseira. A rota com átomos aparece como **Rede RS + banco**.

Use cada barril da oficina em uma só rede. Se ele também estiver ligado a um barramento de armazenamento do AE2 ou do Refined Storage, o terminal soma o mesmo conteúdo duas vezes.

A aba **Fabricação** mostra cada etapa ao vivo. Os itens produzidos no caminho não contam como estoque gasto. O produto pronto fica no **Estoque**. Com **Liberar saída** ligado, ele vai para as entregas, de onde um tubo pode retirá-lo. Cancelar devolve o que ainda não foi transformado.

### Criar itens com átomos

Conecte o centro do [Banco integrado](#banco-integrado) ao computador pelo Cabo de Dados ou pelo vínculo sem fio. Alimente a câmara e o banco com FE. **Blueprint do banco** usa o projeto instalado pelo analisador para recuperar materiais como cobre. **Átomos do banco** monta diretamente um item com fórmula conhecida que já passou pelo computador. Um único banco com montador livre deve cobrir o pedido direto inteiro, com o condensado necessário no próprio banco ou disponível entre o estoque local e o ME. **Decompor** faz o caminho inverso.

- A fórmula vem das receitas do item. O produto nunca tem mais átomos do que os ingredientes, então decompor e montar de novo não cria matéria.
- A montagem direta e a decomposição usam 100 FE por átomo, arredondados para ciclos de 96 FE por tick, com mínimo de 20 ticks por lote, além da taxa de envio. Frações de átomo são cobradas inteiras na montagem e perdidas na decomposição. Itens leves, como gravetos, rendem mais em pilhas.
- Itens feitos com diamante também gastam Condensado de Eco.
- Itens sem receita conhecida, como a Estrela do Nether, não têm fórmula.
- O banco guarda 24 elementos.

### Quantum ×16

Na aba **Fabricação**, ligue **×16** com a oficina sem tarefas em curso. O Computador Quântico passa a enviar receitas iguais em grupo. Cada estação recebe até 16 lotes de uma vez e termina a receita em 1/16 do tempo, arredondado para cima. Um envio usa até 16 estações, ou 256 lotes.

- Os ingredientes de todos os lotes saem do estoque no envio. Se só houver material para cinco lotes, o grupo tem cinco. Entradas, produtos e subprodutos precisam caber nos slots da estação, o que reduz grupos de itens com pilha menor.
- Cada lote paga a taxa de envio da câmara e um pulso extra igual ao consumo da receita por tick. A estação gasta seu FE normal por tick durante o ciclo curto. Dezesseis engrenagens de bronze num gabinete 7×7×7 custam 592 FE no envio e 25 FE no torno.
- Um grupo de 16 lotes gera 3 unidades de calor. O modo automático desconta a carga do AE2 e abre os grupos que a câmara sustenta. Sem reforços ME e com todos os dissipadores, são 9 no gabinete 7×7×7, 14 no 9×9×8 e 16 no 11×11×9. O circuito de hélio eleva os dois primeiros para 10 e 16. O modo intensivo abre 16 em qualquer tamanho e pode desarmar a câmara por temperatura.
- As etapas intermediárias também são agrupadas quando o estoque fecha todas as unidades que dependem delas. Estações iguais e livres dividem os lotes. Os demais pedidos esperam a etapa terminar. Se o material não alcança o pedido inteiro, o Quantum faz a parte que consegue concluir. A CPU do Quantum junta até 16 montagens de bancada, contra 4 no modo normal.
- O Banco Atômico forma até 16 unidades da mesma matéria-prima por ciclo e termina cada trabalho em 1/16 do tempo. O FE por átomo não muda: a mesma energia sai mais depressa da reserva de 24.000 FE do banco. Pedidos maiores que a reserva seguem no ritmo da alimentação, de 96 FE/t. Cada unidade paga a taxa de envio, sem o pulso extra das estações.
- Com a [Matriosca vinculada](#processamento-entre-dimensões), até quatro montagens de bancada adicionais podem rodar em paralelo, inclusive no modo ×16. As estações físicas da oficina em ×16 continuam usando os canais locais.

Cancelar devolve ao estoque os ingredientes do grupo inteiro. O FE gasto não volta. Quebrar a estação solta os ingredientes no chão e pausa a fila.

O cenário de cliente `-PproductionPreview=quantum` compara os dois modos no mesmo torno e verifica as interrupções. O cenário de servidor `bash tools/verify-expansion.sh quantum` reinicia com um grupo de 16 lotes parado em 2/5.

### Upgrades virtuais de máquinas

Na aba **Rede** do console local, filtre pelo nome ou identificador, confira as coordenadas e escolha a velocidade. Use **1×** para remover a reserva. Use o [Wi-Fi industrial](QUANTUM_UI_DESIGN_SYSTEM.md#wi-fi-industrial) ou encoste um cabo de dados na máquina. Na rede ME, use uma Interface ME no gabinete e um Provedor de Padrões em bloco, ativo e apontado para a máquina. A unidade precisa estar em um chunk carregado na mesma dimensão.

| Velocidade escolhida | Reserva no computador | Carga térmica |
|---|---:|---:|
| 1× | 0 FE/t | 0 |
| 2× | 8 FE/t | 1 |
| 4× | 16 FE/t | 1 |
| 8× | 32 FE/t | 2 |
| 16× | 64 FE/t | 2 |

O custo de reserva continua durante a espera. O reforço é suspenso se o dono sair da dimensão, se o computador for pausado, se faltar energia, se a câmara parar ou se a conexão cair. O computador guarda até 32 ajustes por posição e tipo de máquina. Dois computadores não podem somar reforços no mesmo bloco.

- **Oritech** — pulverizador, fundição, centrífuga e montadora. As máquinas ainda precisam estar completas e abastecidas.
- **Mekanism** — infusor metalúrgico, fábricas de infusão, câmara de enriquecimento, triturador e fundidor energizado. As pistas usam a energia, os itens e os produtos químicos da máquina.
- **Energized Power** — a montadora, o Compressor, a Powered Furnace básica e o Fluid Transposer aceleram o processamento dos pedidos do Quantum. O circuito de redstone, a entrada e a saída automáticas seguem o ritmo normal. Forneça FE suficientes às próprias máquinas.
- **Thaumaturge** — a matriz acelera as infusões que o Quantum iniciou em nome do dono. A cada passo, a matriz continua verificando as condições do ritual e consumindo as oferendas e a essência.
- **Occultism** — rituais de fabricação do dono na tigela dourada. Monte o pentáculo, forneça as oferendas e ative o ritual normalmente. A aceleração acompanha o relógio do ritual e preserva as verificações do mod.

A velocidade é um limite por etapa. Ao terminar a receita, os passos extras cessam. O tempo de transporte, a espera por insumos e o planejamento do AE2 continuam contando no prazo do pedido.

### Regulador de Rotação

O **Regulador de Rotação** permite ao Quantum acelerar um eixo mecânico inteiro. Use o item em um **Motor Elétrico**. O motor passa a aparecer na aba **Rede**, pelo Wi-Fi Industrial ou pelo Cabo de Dados. Escolha a rotação como em um upgrade virtual. Cada motor aceita um regulador. Para retirar, agache e use a chave de configuração no motor. Ao quebrar o motor, o regulador cai junto.

| Rotação | Limite do eixo | Torque do motor | Reserva no computador | Requisito |
|---|---:|---:|---:|---|
| 1× | 114 RPM | 18 UM | 0 FE/t | Motor com 24 FE/t |
| 2× | 229 RPM | 36 UM | 8 FE/t | Computador ligado |
| 4× | 458 RPM | 72 UM | 16 FE/t | Computador ligado |
| 8× | 917 RPM | 144 UM | 32 FE/t | Matriosca vinculada |

- O motor continua pagando seus 24 FE/t. O computador paga a reserva e mais 2 FE por unidade de trabalho acima da rotação normal. Um eixo sem carga gasta pouco, e o painel mostra o consumo real.
- O computador guarda um quarto da própria bateria para os pedidos. Com pouca energia, o eixo perde velocidade.
- Se o vínculo com a Matriosca cair, um eixo em 8× passa a 4×. Se o computador parar, o eixo volta ao normal.
- Rodas-d'água, turbinas e motores a vapor no mesmo eixo não ganham trabalho extra. Uma peça com limite próprio, como a turbina eólica, segura o eixo inteiro.
- Um alternador no eixo sempre devolve menos FE do que o motor e o computador gastaram.
- O Moinho de Pedra, a Prensa de Rosca, o Britador e a Serraria Mecânica acompanham a rotação. A esteira mantém sua velocidade máxima.

O cenário `governor` compara a produção em 1× e 4×, a instalação, a retirada e o saldo de FE. O cenário `orbital` verifica o 8× e a volta a 4×.

### Linha de fabricação sem rede ME

1. Instale uma **Ultimate Table** do Extended Crafting, uma ou mais **Assembling Machines** do Energized Power ou uma **Infusion Matrix** do Thaumaturge, conforme a receita. Conecte cada máquina tocando o bloco com o **Cabo de Dados** do gabinete ou usando o **Módulo Wi-Fi Industrial** no console. Até 16 blocos do núcleo a detecção é automática. Para chegar a 64, aplique um **Receptor Wi-Fi Industrial** no equipamento. Forneça energia às montadoras.
2. Use o estoque do Quantum ou coloque até oito barris vanilla renomeados para **QI** diretamente **sobre** o cabo ou no alcance do Wi-Fi. Eles precisam estar desbloqueados e acessíveis ao dono do computador. Os barris também recebem intermediários quando o estoque local está quase cheio. Deixe espaço para a entrega final e para ferramentas reutilizáveis.
3. Para a infusão, ative e estabilize a estrutura, abasteça os frascos e deixe os pedestais vazios. A matriz verifica o acesso do jogador à receita. Permaneça na dimensão da oficina durante o pedido.
4. Escolha o produto no terminal. O Quantum procura os ingredientes nos estoques físicos e tenta fabricar o que faltar. A busca cobre bancada até 3×3, mesa de nível 4, montagem, infusões com até oito oferendas, fundição em fornalha e enchimento com água. O plano completo cobre até 16 níveis, 640 tentativas e 256 operações. Com o vínculo orbital, a consulta pode encerrar a busca completa mais cedo depois de explorar alternativas sem sucesso.

A CPU executa as bancadas, incluindo a receita 9×9 se a mesa estiver conectada e livre. As montadoras e a matriz processam os ingredientes no mundo. O modo acelerado da CPU atua nas bancadas. Na aba **Rede**, ajuste o [upgrade](#upgrades-virtuais-de-máquinas) de cada montadora e da matriz separadamente. Reserve as saídas para o computador. Se outro tubo retirar o produto, a entrega fica pendente. Ao cancelar, os materiais já enviados continuam na máquina externa. A taxa do Quantum é separada dos custos de energia e de essências das máquinas.

#### Fornalhas e concreto

- **Fornalha e Iron Furnaces** — reserve a entrada e a saída para a linha. No Iron Furnaces deixe os três slots de melhorias vazios. O Quantum retira carvão mineral ou vegetal da prateleira ou dos barris QI quando o slot de combustível está vazio. O combustível que sobrar permanece na fornalha. As duas usam o tempo e a queima do próprio bloco.
- **Powered Furnace** — conecte o modelo básico do Energized Power, forneça FE e mantenha o modo de forno comum. O planejador usa as receitas de fundição do servidor. Assim, a areia pode virar vidro e o cacto pode virar corante verde.
- **Alloy Furnace** do Energized Power — deixe os três espaços de entrada e as duas saídas livres. A linha aceita receitas determinísticas sem saída secundária. O Quantum complementa o combustível com carvão mineral ou vegetal do estoque, reservando o necessário para uma queima completa. O excedente fica no forno.
- **Compressor e Energizer** do Energized Power — ligue as versões básicas à energia e à rede da oficina. O próprio equipamento processa a entrada e gasta FE. Desative a retirada externa da saída para que o Quantum consiga recolher o resultado.
- **Fluid Transposer** — configure o modo de enchimento, forneça FE e água na própria máquina. No ATM11 1.0.0 cada bloco de concreto consome um pó da mesma cor e 1.000 mB de água. A máquina só recebe o pó se houver água para a receita. O upgrade da aba Rede pode acelerar tanto o transpositor quanto a Powered Furnace.

Mantenha a saída das máquinas livre e desligue a ejeção para outros inventários. O computador recolhe o produto do slot de saída depois do processamento físico.

#### Matriosca por etapas

Quando a consulta não encontra uma opção completa e há canais orbitais disponíveis, o terminal oferece uma rota parcial para as receitas de linha reconhecidas. O servidor guarda o pedido e a receita final escolhida. Ele percorre as dependências em pequenas parcelas e despacha até 64 operações prontas por lote. O custo em FE da rota é por operação. As máquinas e os nós remotos mantêm seus próprios custos.

Os resultados voltam ao estoque físico. O Quantum recalcula o próximo lote com o que realmente voltou, inclusive após recarregar o mundo. Mantenha espaço para as saídas. Se faltar material, abasteça a prateleira ou os barris QI. Cancelar encerra o pedido e preserva os intermediários já produzidos. O trabalho externo enviado segue as regras de cancelamento da máquina.

A busca parcial limita cada passagem a 512 nós e 24 níveis. Ela privilegia receitas específicas e evita adivinhar substitutos em grupos de ingredientes. Pode ser preciso fornecer manualmente peças ambíguas, itens com componentes especiais, drops, fluidos e produtos de processos sem integração. A rede ME não é necessária.

Para validar só as três máquinas do Energized Power, use um servidor de teste local com mundo novo, `pause-when-empty-seconds=-1` e o JAR do Energized Power em `mods/`. Execute `./gradlew --no-configuration-cache -I tests/line-runtime.init.gradle -PlineServerDir="$TEST_SERVER" runServer`. O cenário usa ingredientes específicos para isolar cada máquina, verifica o débito e a retirada única e encerra o servidor. Confira `QI_TEST PASS` no log.

#### Teste da Estrela ATM

O cenário de cliente `production_line` usa uma cópia descartável do ATM11 1.0.0 com os mods e os scripts originais. Forneça um mundo de teste 26.1.2 com comandos habilitados. Use uma pasta nova para cada execução, sem outro JAR do Quantum. O cenário substitui as opções de vídeo e áudio dessa cópia.

```bash
python tests/line-preview/supplies.py "$PACK" "$PACK/line-inputs.json"
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -Pneo_version=26.1.2.130 -PproductionPreview=production_line -PdisableBetterSearch -PbiofuelPreviewDir="$PACK" -PbiofuelSeed="$SEED" -PbiofuelWidth=1600 -PbiofuelHeight=960 runClient
python tests/line-preview/timing.py "$PACK"
```

Para testar com matérias-primas, acrescente `-PlineRaw=true` ao comando do Gradle em uma instância limpa. Dispense a geração de `line-inputs.json`. O cenário usa `tests/line-preview/line-raw.json`, três fornalhas e dois transpositores com uma reserva conjunta de 64.000 mB de água. As quatro montadoras usam 4× e os três equipamentos novos do Energized Power e a matriz usam 16×. Juntos reservam 320 FE por tick da alimentação de 512 FE por tick. O ensaio prepara a estrutura no End até 420/420 e verifica o cliente. Faz um pedido de uma Estrela, registra a primeira parada, repõe apenas 81 blocos de terra e verifica a retomada, a persistência da rota e o cancelamento. Confira os insumos enviados, a água usada e os ticks de ocupação nos eventos `HEAT`. Compare `totals-*.json`, `line-star.csv` e `line-restock.csv` com os eventos `BATCH_RESULT` no log.

Com `-PlineRaw=true -PlineLuna=true`, o ensaio usa `line-luna.json` com minérios e drops raros adicionais, duas fornalhas de ligas, um compressor e um energizador. O compressor recebe 16× e eleva a reserva dos upgrades para 384 FE por tick. Após a primeira parada, o teste sorteia a tabela de loot do Heart of Luna e deposita o troféu em um barril QI junto com a reposição de terra. Essa injeção existe apenas no teste. No ATM11 1.0.0, encontre o chefe na masmorra lunar do Stellaris e leve o troféu à oficina para a infusão do quarto fragmento. A luta e a coleta no mundo ficam a cargo do jogador ou de uma fazenda externa.

Para medir o terminal aberto, repita em uma cópia nova com `-PlineBatch=true` no comando do Gradle. O cenário seleciona duas Estrelas e clica em **Fabricar** uma vez. Na primeira entrega, fecha o terminal se ele ainda estiver aberto. O teste registra o primeiro fechamento e o tempo total com a tela aberta, inclusive se o jogador a reabrir. Depois reabre o estoque e digita a busca aos poucos. Ele dobra as matérias-primas e os frascos, mantendo uma unidade de cada ferramenta reutilizável. O tempo do lote vai do clique à entrega dos dois itens.

Com o lote duplo, use também `-PlineWireless=true` para testar seis barris e seis estações sem cabo externo. O cenário instala o receptor na matriz além do alcance automático. Acrescente `-PlineBoost=true` para reservar 16× nas quatro montadoras e na matriz. A reserva totaliza 320 FE/t e dez unidades de carga térmica enquanto os cinco upgrades estiverem ativos. O JAR de jogo não contém esse cenário.

A lista inicial parte de insumos avançados e blocos de compressão inferior. A montagem da infraestrutura, a coleta dos insumos e a preparação da câmara ficam fora do cronômetro. A medição inclui o planejamento, as máquinas e a retirada do produto final. Há uma única encomenda por rodada. O cenário mede também o terminal e a mesma cena em repouso. Compare os arquivos `line-*.csv` com as pausas do Java em `lab-gc.log`. As amostras de servidor e de imagem têm relógios independentes, identificados pelo instante inicial de cada uma.

### Teste de fabricação com o Oritech

O cenário `oritech` roda no cliente NeoForge com o AE2 e o Oritech opcionais. Compare as duas filas separadamente.

- O Quantum pede 12 Racks de Memória ao próprio planejador. A célula eletrolítica, o trocador de calor e a gravadora de circuitos usam ingredientes retirados da célula ME. O teste repete o pedido com **×16** e depois substitui seis lingotes de cobre do estoque por seis Cu do Banco Atômico.
- O AE2 pede a uma CPU virtual do Quantum quatro unidades do Anel Guia do Acelerador de Partículas (`oritech:accelerator_ring`). Os 15 padrões precisam estar cadastrados nos provedores. Um montador molecular executa as receitas de bancada e barramentos de importação devolvem as saídas das máquinas do Oritech. O **×16** acelera as estações do Quantum. Os ciclos das máquinas do Oritech seguem as receitas do próprio mod.

Use uma pasta de teste nova em `build` e aponte `biofuelSeed` para uma cópia descartável de um mundo 26.1.2 com comandos habilitados. O cenário copia os dados de geração do mundo, monta a linha e fecha o cliente ao terminar.

```bash
./gradlew --no-configuration-cache -I tests/biofuel-preview.init.gradle -PproductionPreview=oritech -PwithAE2 -PwithOritech -PdisableBetterSearch -PbiofuelPreviewDir=build/oritech-qa -PbiofuelSeed=/caminho/do/mundo runClient
```

Para testar a entrega ao terminal, troque o parâmetro por `-PproductionPreview=oritech_split` e use outra pasta de teste. Esse cenário simula um operador que pede quatro supercondutores ao AE2, espera a centrífuga começar a fibra e pede oito vidros industriais e 12 lingotes de aço em duas outras CPUs. Com os três pedidos em andamento, solicita ao Quantum a montagem dos quatro anéis. O computador retira os componentes da rede ME quando chegam. A divisão inicial em três pedidos é feita pelo teste. O terminal ainda não emite esses subpedidos sozinho.

As linhas `QI_BENCH result` medem do pedido à entrega, incluindo planejamento e transporte. Divida `ticks` por 20 para obter segundos de jogo e compare com `wallMs` se o servidor oscilar. A fonte de teste mantém as máquinas abastecidas de energia. Os campos de FE das estações medem a recarga de cada uma, sem incluir o consumo da rede ME ou da câmara. Máquinas em paralelo podem trabalhar no mesmo tick.

### Processamento entre dimensões

Com a Matriosca ligada no End, use a Planta Orbital confirmada no console dela e leve essa mesma cópia até o **Console de Computação** na dimensão da oficina. Use a planta no console da câmara. Os dois consoles precisam pertencer a você. O vínculo independe do rádio e do AE2. Ao carregar um mundo antigo, passe a planta novamente na Matriosca para gravar o destino.

Faça um pedido de várias peças na aba **Fabricação**. Com dois canais locais e cinco tornos livres, por exemplo, três nós da Matriosca permitem começar cinco engrenagens juntas. Cada despacho extra consome 120 FE e 6 mB de N₂ no setor do End, ou 10 mB com refrigeração intensiva e as quatro aletas. A oficina continua pagando sua taxa de despacho. Cada setor atende uma vez por pulso de dez ticks, até o limite configurado de dois, três ou quatro nós, compartilhado entre os computadores vinculados.

A câmara e as máquinas de fabricação ficam na dimensão da oficina. Os ingredientes e produtos permanecem nessa rede. O servidor ativa temporariamente a área dos anéis sob demanda. A produção de circuitos na Matriosca tem prioridade. Com o enlace indisponível, os trabalhos aceitos terminam e os próximos usam os canais locais. Para desvincular só a câmara, agache e use a planta no Console de Computação. Para revogar todas as cópias daquele enlace, faça isso na Matriosca.

### Experimento de paralelismo

Neste modelo, um quarto do cálculo é sequencial. O restante pode ser dividido entre *n* nós. A lei de Amdahl estima o ganho de velocidade em relação a um nó por *1 / (0,25 + 0,75 / n)*. Com dois nós, o ganho ideal é 1,6 vez. Com quatro, cerca de 2,29 vezes. O referencial de 100% do visor é o conjunto de quatro nós com resfriamento extra.

| Configuração | Ritmo | Pulsos por lote | FE debitados | N₂ debitado |
| --- | ---: | ---: | ---: | ---: |
| Dois nós | 64% | 50 | 12.000 | 600 mB |
| Quatro nós | 91% | 36 | 17.280 | 864 mB |
| Quatro nós, quatro aletas a +12 e **Resfriar** | 100% | 32 | 15.360 | 1.280 mB |

Estes custos pressupõem setores prontos durante todo o lote. A contabilidade separa captação e débitos. Resfriar eleva o consumo por nó de 6 para 10 mB por pulso. O arredondamento ocorre por pulso completo.

Experimente cortar apenas um nó durante a terceira configuração. Com três rotas completas, o ritmo cai para 88%. O painel assinala o desvio e os pulsos de luz seguem os outros setores. O trabalho já pago também sobrevive à indisponibilidade de todas as rotas. Restaure uma coluna para retomar. A instalação respeita as regiões em simulação e não força o carregamento do mundo.

### Onde termina a analogia

O Cérebro de Matriosca é uma hipótese de engenharia em escala estelar. Camadas de computadores aproveitariam energia irradiada, com calor rejeitado por uma camada disponível a temperaturas inferiores nas camadas seguintes. Isso limita a quantidade de trabalho extra possível. Não existe um aparelho desse porte construído. A estrutura no End representa a distribuição de energia, calor e processamento com anéis, redstone e nitrogênio. A lei de Amdahl descreve uma limitação real de tarefas paralelas.

[Artigo de Gene Amdahl sobre paralelismo, 1967](https://doi.org/10.1145/1465482.1465560)

## Do bracelete ao traje quântico

[![Traje, plataforma e painel de vínculos](qa/expansao/traje.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/traje.mp4)

**V dá um salto na direção da mira. Shift + V traz você de volta.** As teclas podem ser trocadas em Controles. No bracelete, usar e agachar + usar também servem. Para saltar, mire em terra firme com dois blocos livres. A mira respeita a primeira colisão, a borda do mundo e o alcance da área carregada. Se o destino for recusado, a carga fica onde estava.

| Equipamento | Salto | Retorno | Recarga |
| --- | --- | --- | --- |
| Bracelete de Fase, até no inventário | 1 de 32 cargas. Até 32 blocos | 2 cargas. Use o bracelete numa magnetita para marcar o destino. Mesma dimensão, até 512 blocos, área carregada | Agache e use o bracelete com uma ampola de enderina na outra mão. Receba o frasco vazio |
| Quatro peças do traje | 1 de 128 cargas. Começa em 64 blocos | 4 cargas. Volte à câmara vinculada mesmo de outra dimensão | Abra **Vínculo → Recarregar**. Cada carga custa 50 FE na entrada da câmara |

Se quiser levar dois destinos, segure o bracelete para dar preferência à magnetita. Guarde-o para voltar a usar o peitoral. Cada circuito orbital rende quatro malhas. As quatro peças usam quinze malhas, a armadura de diamante e o bracelete. Use malha ou chapa de invar para reparar a armadura numa bigorna.

### O resgate

1. Monte a **Câmara de Recriação**. A planta mede 3 × 3 × 4. Mantenha livres a entrada e o espaço entre a plataforma e o emissor.
2. Com o conjunto completo, abra **Vínculo → Vincular**. Só o dono da câmara pode usar os controles. Um novo vínculo substitui o anterior. É possível desvincular mesmo se tiver perdido o traje.
3. Alimente a porta de materiais à esquerda com Matrizes de Eco, forneça FE atrás e nitrogênio à direita. Ligue a câmara. Ela prepara e guarda até três ecos. A cada cinco ticks, consome 240 FE e 8 mB de N₂. Com as duas aletas instaladas e o resfriamento ativo, usa 12 mB.
4. Confira **Resgate automático ativo**. O comparador indica 5, 10 ou 15 para um, dois ou três ecos disponíveis numa estação ligada, vinculada e completa. Retire os cilindros vazios e abasteça com tubos para repor o que usar.

Um golpe fatal primeiro dá a chance de usar o totem do jogo. Se ainda houver morte, a câmara tenta trazer o próprio jogador de volta com vida cheia. O resgate gasta um eco, mesmo se a bateria estiver vazia. Os itens e níveis são os do momento do resgate. O que você gastou ou perdeu antes continua gasto ou perdido. A câmara não armazena uma cópia do inventário.

O traje precisa continuar inteiro e vestido. A plataforma tem de estar livre, a câmara ligada e o vínculo válido. O resgate não funciona montado, transportando passageiros ou sob o comando administrativo de morte. O retorno só consulta a área da estação gravada pelo servidor quando solicitado ou em uma emergência. A câmara não mantém a base carregada à distância.

### O que a IA aprende

Abra **Vínculo → IA do traje**. No Sobrevivência, o conjunto completo registra três tipos de experiência. Cada trilha tem dois níveis locais. No End, ajuste os quatro setores da Matriosca para 100% e escolha **Anéis → Treinar traje**. A operação cobra uma rodada de 480 FE e 40 mB de N₂. Ela libera o terceiro nível e a previsão. O aprendizado pertence ao jogador neste mundo, inclusive quando ele troca de peitoral.

| Trilha | Conte como experiência | Metas I / II / III | Ganho em cada nível | Quando prevista |
| --- | --- | --- | --- | --- |
| Mobilidade | Salto de pelo menos 8 blocos, um registro a cada 2 s | 8 / 32 / 96 | Alcance de 80 / 96 / 128 blocos | Intervalo de 0,2 s entre saltos |
| Mineração | Extração com queda de minério ou recurso, sem recuperar o bloco intacto | 16 / 80 / 256 | +25 / 50 / 75% de velocidade | Mais 50 pontos percentuais |
| Defesa | Monstro derrotado | 6 / 24 / 72 | −10 / 20 / 30% de dano comum | Mais 10 pontos de redução |

A previsão usa uma **cadeia de Markov**. Para cada ação, o traje conta o que costuma ocorrer em seguida. Quando há pelo menos quatro registros e uma opção tem maioria absoluta, ela ganha o bônus. Depois de 24 observações de uma linha, o modelo reduz à metade os pesos dessa linha antes de somar a próxima observação. Assim, mudar de rotina muda a previsão. Toda a conta é feita no servidor de jogo.

### Computador Quântico no traje

1. Vista as quatro peças, mire no Console de Computação da sua câmara e use **Shift + B**. Um novo vínculo substitui o anterior.
2. Use **B** em qualquer distância da mesma dimensão. O terminal funciona como na oficina: pegue e guarde itens, fabrique com o botão do meio, crie com átomos e acompanhe a produção.
3. Para usar em outra dimensão, vincule a câmara à Matriosca com a [Planta Orbital](#processamento-entre-dimensões). A Matriosca precisa estar ligada e com energia.

A câmara precisa estar ligada, abastecida e pronta. O servidor tenta abrir por até cinco segundos.

### O traje se adapta

Com as quatro peças e o vínculo do terminal, o traje reage sozinho e busca o que precisa no estoque do Computador Quântico. Os cilindros vazios voltam para o mesmo estoque. Se ele estiver cheio, ficam com você.

| Situação | O que muda | Consumo |
| --- | --- | --- |
| Cabeça na água | Visor azul, tanques curtos nas costas e nadadeiras. Você respira, anda sem o freio da água e nada 50% mais rápido. | Um Cilindro de Oxigênio dura 60 s. O traje guarda até 120 s. |
| Fogo ou lava | Placas claras e visor dourado. O dano de fogo é cancelado e a chama apaga ao sair da lava. | Um Cilindro de Nitrogênio dura 30 s. O traje guarda até 60 s. |
| Voo | Pulo duplo liga o núcleo gravitacional das costas. Correr no ar acende os propulsores das botas e das mãos e dobra a velocidade. | O mesmo nitrogênio. Um cilindro dura 120 s, e os propulsores gastam três vezes mais. O traje guarda até 240 s. |
| Queda | O campo anula o impacto. Quem cai para fora do mundo é lançado para cima, já voando. | Nenhum, com reserva de voo. |
| Ataque | Luzes brancas e um escudo de hexágonos. A absorção é a da [Barreira](#nanitas-no-traje). | Quatro nanitas. Com 64 ou menos, o traje busca outra cápsula. |

**H liga a camuflagem.** As nanitas encolhem até sumir e a sua skin aparece, na terceira pessoa e na mão. A proteção continua valendo, e só se monta a peça que a situação pede:

| Situação | O que aparece |
| --- | --- |
| Voar | Núcleo nas costas e botas. Os propulsores acrescentam as manoplas. |
| Monstro mirando em você a até 6 blocos | O peitoral para a frente e as costas, a manopla do lado do ataque, o capacete para quem vem de cima ou as botas para bichos baixos. |
| Projétil a caminho | A peça que ele vai atingir. |
| Água | Capacete e cilindros. Ao nadar, também as botas com nadadeiras. |
| Queda de mais de quatro blocos | Botas. |
| Fogo, lava, explosão, creeper por perto ou ataque com até 30% da vida | O traje inteiro. |

O escudo cobre só o lado do golpe. Cada peça some 1,5 segundo depois de deixar de ser necessária. Os monstros continuam enxergando você normalmente.

A reserva fica no peitoral e continua valendo com a câmara desligada ou fora de alcance. Outra dimensão segue a regra do terminal e exige a Matriosca. Poções de respiração e de resistência ao fogo poupam a reserva. As nanitas entram no abastecimento automático depois da primeira cápsula, e o modo **Desligado** suspende a busca. Se o nitrogênio acabar no ar, o pouso seguinte ainda é protegido. O dano do vazio e o comando administrativo de morte passam pelo traje.

Nenhuma tecnologia conhecida anula a gravidade, e o núcleo é ficção de Minecraft. Os propulsores têm base real: a mochila espacial MMU da NASA se movia com jatos de nitrogênio frio.

O servidor é testado por `bash tools/verify-expansion.sh quantum --offline`, e o cliente integrado usa `-PproductionPreview=adapt`.

### Área sempre carregada

O Console de Computação e o Cérebro de Matriosca carregam 5 × 5 chunks em volta de si enquanto estiverem ligados. A oficina continua produzindo com você longe, em outra dimensão ou com o terminal fechado. O dono precisa estar conectado ao servidor para as máquinas ligadas por cabo, a rede ME e as velocidades reservadas. Desligar ou quebrar o console libera a área. O carregamento é salvo com o mundo e não cobra FE à parte.

Deixe os geradores e as estações dentro dos 5 × 5 chunks. O que estiver fora para quando ninguém estiver por perto. Um servidor dedicado que pausa sem jogadores também pausa a oficina. Em saves antigos, visite cada console ligado uma vez para ativar o carregamento.

Tirar uma peça, desligar a câmara ou perder a Matriosca em outra dimensão fecha o terminal. Os painéis das máquinas e os botões de iniciar e pausar cada estação continuam exigindo a presença na oficina. O uso à distância não tem custo próprio.

### Onde termina a física

A curva da câmara aproxima a potência perto da ressonância por uma lorentziana. O jogo escolhe 320 Hz como centro. Compare 280 Hz (65%), 320 Hz (91%) e 360 Hz (65%). Repita a 320 Hz com aletas e refrigeração extra (100%). Cada matriz leva respectivamente 37, 27, 37 ou 24 passos. Os parâmetros e o bônus de refrigeração foram escolhidos para a oficina.

O [teletransporte quântico](https://quantum.cloud.ibm.com/learning/en/courses/basics-of-quantum-information/entanglement-in-action/quantum-teleportation) usa emaranhamento compartilhado e comunicação clássica para transferir um estado quântico. O protocolo destrói o estado original no processo. O teorema da não clonagem impede copiar perfeitamente um estado arbitrário desconhecido. A movimentação de pessoas, a enderina e o resgate são ficção de Minecraft.

[Vídeo no Minecraft](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/traje.mp4) · [Console no Blockbench](../design/industrial/reconstruction_chamber.bbmodel) · [Bobina](../design/industrial/phase_coil.bbmodel) · [Emissor](../design/industrial/echo_emitter.bbmodel) · [Plataforma](../design/industrial/return_pad.bbmodel)

Os cenários de servidor usam `bash tools/verify-expansion.sh phase --offline` e `bash tools/verify-expansion.sh mind --offline`. O cliente integrado usa `-PproductionPreview=phase`.

## Linha de Microfabricação

[Ver a linha e o traje no Minecraft](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/nanitas.mp4)

A fissão e o traje compartilham a mesma prensa. Escolha **5 × 4 × 4**, **7 × 4 × 4** ou **9 × 4 × 4** para montar uma, duas ou três pistas. A aba **Lotes** mostra os pares aceitos. Olhando de frente para o console, alimente as duas entradas da frente. Instale energia à esquerda e N₂ à direita nas laterais. Recolha o produto na traseira e retire os cilindros vazios da porta de N₂.

| Produto de uma pista | Entrada esquerda | Entrada direita |
| --- | --- | --- |
| 1 Elemento Combustível Selado | 4 Pastilhas Cerâmicas | 1 Camisa de Invar |
| 4 Cápsulas de Nanitas | 2 Filmes de Grafeno | 1 Matriz de Nanitas |

- **Para manter a fissão**, leve um lingote de urânio e um Tijolo Refratário de Grafite ao Cadinho de Indução para produzir quatro pastilhas. O Torno de Precisão transforma dois lingotes de invar e duas pepitas de ferro em uma camisa. Mantenha as duas máquinas abastecidas e encaminhe os elementos prontos à central.
- **Para manter o traje**, use três pós de grafite e um fragmento de ametista na Célula Eletrolítica para obter quatro filmes. Um Circuito de Enlace Orbital e duas Lâminas Criotratadas rendem quatro matrizes na Gravadora de Circuitos. Para cada lote da gravadora, faça dois lotes na célula.

Cada ciclo ocupa tantas pistas quantos pares completos houver, até o limite da estrutura. O lote começa se houver espaço para a saída inteira. Um sinal de redstone pausa a linha. Retire o sinal para continuar. Os insumos em processamento ficam reservados no console. Recupere-os antes de mudar o produto.

### Experimento com o cabeçote

Comece com uma razão de impedâncias de 30%. Compare 80% e 125% no Códice e veja por que o resultado se repete. Uma é o inverso da outra. Para uma onda sonora em incidência normal e uma interface ideal, a fração transmitida da energia é `4r/(1+r)²`, em que `r` é a razão entre as impedâncias acústicas dos dois meios. O máximo ocorre em 1.

A oficina converte essa fração em velocidade de inspeção. O bônus térmico, as receitas e a escala de tempo são regras do mod. Instale uma aleta a mais que o número de pistas e ative **Resfriar** para usar todo o potencial.

| Configuração | Rendimento | Tempo | N₂ por pista | FE por lote de três pistas |
| --- | ---: | ---: | ---: | ---: |
| 30%, normal | 65% | 235 ticks | 141 mB | 22.936 |
| 100%, normal | 91% | 165 ticks | 99 mB | 16.104 |
| 100%, resfriada | 100% | 150 ticks | 180 mB | 14.640 |

Cada passo de cinco ticks custa 56 FE mais 144 FE por pista ocupada. Quando o nitrogênio é escasso, o ajuste de 91% economiza 81 mB por pista frente ao ciclo mais rápido. Uma linha de três pistas a 100% entrega três elementos ou doze cápsulas a cada 7,5 segundos a 20 ticks por segundo.

## Nanitas no traje

Vista as quatro peças e use uma cápsula na mão. Ela precisa de espaço para todas as 64 nanitas no peitoral, que guarda até 256. A carga de salto permanece independente. Pressione **N** para trocar o modo ou **Shift + N** para consultar o saldo. As teclas podem ser reconfiguradas.

| Modo | Como usar | Custo |
| --- | --- | --- |
| Automático | Combina as três funções. A previsão da IA pode ampliar a próxima ação. | O reparo automático preserva as quatro últimas nanitas. |
| Mineração | Quebre um minério com a ferramenta adequada. O enxame segue até sete blocos extras iguais, ligados por uma face e dentro do alcance. Agache para limitar a quebra a um bloco. | Uma nanita por bloco extra, com uso normal da ferramenta. |
| Barreira | Intercepta um ataque direto, um projétil elegível ou uma queda que o núcleo gravitacional não freou. Absorve até 12 pontos de dano e deixa passar o excedente. | Quatro nanitas. Recarga de quatro segundos. |
| Reparo | Pare em solo firme. A cada dois segundos o enxame recupera até oito pontos de durabilidade da peça proporcionalmente mais gasta. | Uma nanita por reparo. |
| Desligado | Suspende os efeitos e oculta o enxame. | Nenhum. |

No **Automático**, uma previsão de mineração eleva o limite para quinze blocos extras. Uma previsão de defesa absorve até vinte pontos por três nanitas, com recarga de 2,5 segundos. Uma previsão de viagem prepara o traje reparando doze pontos por vez. A IA usa o histórico do jogador após o treinamento no Cérebro de Matriosca. O modo manual dá controle sobre o consumo. A mineração em área de outras ferramentas fica separada.

O grafeno é uma camada de átomos de carbono organizados em uma rede hexagonal. A fabricação com ametista e o comportamento coletivo das nanitas são ficção de Minecraft.

[Console no Blockbench](../design/industrial/precision_line.bbmodel) · [Cabeçote](../design/industrial/bonding_head.bbmodel) · [Sonda](../design/industrial/acoustic_probe.bbmodel) · [Base](../design/industrial/indexing_bed.bbmodel)

Use `bash tools/verify-expansion.sh precision --offline` e `bash tools/verify-expansion.sh swarm --offline` para repetir os cenários de produção e do peitoral. O cliente integrado usa `-PproductionPreview=swarm`.

## Duas linhas de isótopos

[Da água ao End no Minecraft](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/isotopos.mp4)

Monte uma **Cascata de Isótopos** por gás para manter os dois estoques ao mesmo tempo. A menor mede 5 × 5 × 5. A segunda mede 7 × 5 × 6 e a maior, 9 × 5 × 7. Cada coluna processa um cilindro por lote. Forneça FE à esquerda da estrutura, nitrogênio à direita e cilindros vazios na frente, à esquerda do console. Os cheios saem à direita. Retire também os cilindros vazios da porta de nitrogênio.

1. **Deutério.** Conecte água atrás e escolha a primeira rota na aba **Isótopos**. O tanque guarda 16 baldes. Regule a leitura para 200.
2. **Hélio-3.** Monte a segunda cascata no End. Mantenha o céu livre acima dos coletores, inclusive de vidro. Escolha a segunda rota e ajuste para 300. Cada coletor usa dois painéis calibrados. Com menos coletores livres, o próximo lote enche menos cilindros.
3. Instale duas aletas por coluna e ative o resfriamento. O ajuste padrão dá 65%, o pico dá 90% e o pico com refrigeração dá 100%. Fora do pico, a curva mais estreita pode piorar o resultado. Faça a comparação em **Experimentos**.
4. Use um sinal de redstone para pausar. Se perder um coletor em uso, libere o céu para continuar o lote. Para mudar de gás, esvazie a saída. Termine o lote ou pare e recupere os cilindros vazios. A energia e os fluidos já consumidos permanecem gastos.

### Custo de um lote de três cilindros

| Gás | Ajuste | Tempo | FE | N₂ | Água |
| --- | ---: | ---: | ---: | ---: | ---: |
| Deutério | 90% | 135 ticks | 7.128 | 162 mB | 10.125 mB |
| Deutério | 100% | 120 ticks | 6.336 | 288 mB | 9.000 mB |
| Hélio-3 | 90% | 535 ticks | 43.656 | 1.284 mB | 0 |
| Hélio-3 | 100% | 480 ticks | 39.168 | 2.304 mB | 0 |

**Por que há dois picos?** O núcleo do deutério tem um próton e um nêutron. O hélio-3 tem dois prótons e um nêutron. Eles são estáveis. A tela compara íons atômicos com uma carga positiva. A razão entre massa e número de cargas, chamada m/z na espectrometria de massas, fica próxima de 2 e de 3, respectivamente. O mostrador multiplica a leitura por 100.

O vento solar contém hélio-3. O End, o tamanho das reservas, a curva gaussiana convertida em velocidade de produção e a separação completa em uma única máquina são simplificações ou ficção do jogo. Um espectrômetro mede abundâncias e massas. A produção industrial de grandes quantidades de isótopos envolve outras tecnologias.

[Console](../design/industrial/isotope_cascade.bbmodel) · [Estágio](../design/industrial/mass_stage.bbmodel) · [Coletor](../design/industrial/wind_collector.bbmodel)

O cenário de interrupção é `bash tools/verify-expansion.sh isotope --offline`. Para ver a troca de dimensão, use `-PproductionPreview=isotope`.

## Tokamak de Fusão

[Ver as três escalas e dois ciclos consecutivos](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/fusao.mp4)

**Antes de montar**, prepare os circuitos no Cérebro de Matriosca, os chips caracterizados na armadilha de pósitrons e os cilindros nas cascatas. Um par de cilindros serve para uma reação, em qualquer escala.

- De frente para o console, conecte, da esquerda para a direita, **FE de partida, deutério, console, hélio-3 e N₂**.
- Nas laterais, ligue as saídas de FE a consumidores ou acumuladores. Uma porta transfere até 131.072 FE/t. A vazão dos cabos e dos consumidores pode ser menor, e o Cabo de Alta Tensão leva a potência inteira das oito portas. Use ramais independentes e veja a reserva na aba **Plasma**.
- Atrás, recolha o cilindro de hélio-4 e o cilindro vazio. As posições seguem as colunas das entradas de deutério e hélio-3, respectivamente. Recolha também os cilindros vazios da porta de nitrogênio.
- Confira os espaços livres da planta, ligue o reator e observe os arcos. Durante a partida, a luz é azul. Quando o anel fica rosa, a central está produzindo. Nos oito arcos de cobre, observe também as faixas de carga. Elas avançam em âmbar durante a partida e ficam azuis com o campo cheio em espera ou verde-água em geração.

### Energia por par de cilindros

Valores a 100%, com o ajuste em 200, todas as aletas ativas e nenhuma interrupção. As etapas duram cinco ticks. A potência é a média durante a geração. O consumo de partida é cobrado antes do primeiro pulso. A conta abaixo exclui o custo de fabricar os gases.

| Planta | Aletas básicas + extras | Saídas | Partida | Geração | Potência | Total bruto |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 11 × 11 × 5 | 2 + 2 | 2 | 80 ticks e 5.120 FE | 300 ticks | 163.840 FE/t | 49.152.000 FE |
| 15 × 15 × 7 | 4 + 4 | 4 | 120 ticks e 11.520 FE | 400 ticks | 409.600 FE/t | 163.840.000 FE |
| 19 × 19 × 9 | 6 + 6 | 8 | 160 ticks e 20.480 FE | 500 ticks | 983.040 FE/t | 491.520.000 FE |

**Manter o campo compensa.** Mantenha um segundo par nas entradas e espaço nas quatro rotas de saída, incluindo as baterias e o retorno de N₂. O reator inicia a próxima queima sem aquecer de novo. Na escala maior, dois ciclos seguidos deixam 983.019.520 FE depois de descontar a partida. Eles usam 13.920 mB de N₂, incluindo o aquecimento.

**Se faltar espaço ou refrigeração**, a máquina interrompe o campo antes de gerar o próximo pulso. O mesmo vale para redstone, peças removidas ou uma interrupção prolongada do processamento. Para retomar, resolva a causa e forneça energia para aquecer novamente. Um par já aberto fica no reator e conserva os pulsos restantes. Desmontar o console durante a queima devolve os dois recipientes vazios. Para preservar o combustível, espere o fim do ciclo.

### O que vem da física

Um tokamak usa campos magnéticos para confinar plasma em forma de toro. Na reação principal entre deutério e hélio-3, os produtos são um núcleo de hélio-4 e um próton. Reações secundárias, como as que envolvem dois núcleos de deutério, podem produzir nêutrons. A produção comercial de eletricidade por fusão de deutério e hélio-3 continua em pesquisa.

O gráfico da oficina usa o formato de uma curva de saturação exponencial. Para eventos independentes com taxa constante, a probabilidade de observar pelo menos um evento até o instante `t` cresce como `1 − exp(−t/τ)`. O jogo usa essa curva para representar ganhos decrescentes à medida que o índice de confinamento cresce. O rendimento de 65%, 92% ou 100% indica potência relativa ao máximo daquela planta. A física de um plasma real envolve densidade, distribuição de energia, transporte e perdas muito mais complexos.

[Console](../design/industrial/fusion_plant.bbmodel) · [Bobina](../design/industrial/toroidal_coil.bbmodel) · [Solenoide](../design/industrial/tokamak_solenoid.bbmodel) · [Manto](../design/industrial/plasma_wall.bbmodel) · [Conversor](../design/industrial/particle_converter.bbmodel)

Teste saturação, reinício e redistribuição com `bash tools/verify-expansion.sh fusion --offline`. O cenário com carga contínua usa `-PproductionPreview=fusion`.
