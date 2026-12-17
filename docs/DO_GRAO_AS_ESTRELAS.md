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
