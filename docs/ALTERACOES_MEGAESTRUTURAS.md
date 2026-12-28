# Atualização das megaestruturas

Na branch `feat/observatorio-e-plasma`, a montagem ganhou um guia no mundo, o Quadro de Invar recebeu um novo modelo e as plantas passaram a funcionar também fora do jogo. Esta página reúne essas mudanças e a atualização anterior da doca, dos drones e dos detectores.

## Da maquete ao bloco

Na **Planta 2D**, clique no quadrado de uma peça. Na **Maquete 3D**, selecione o cubo e use **Marcar**. Se quiser resolver a primeira pendência do console, use **Localizar → Marcar**. Ao fechar a tela, siga a indicação da distância e da face do bloco. Uma seta na borda da tela ajuda a reencontrar o alvo quando ele sai de vista.

![O contorno da Entrada de Carga mostra o encaixe e a orientação](qa/expansao/marca-na-obra.jpg)

| Sinal | O que fazer |
| --- | --- |
| Contorno ciano | Confira o encaixe e a seta antes de instalar a peça. |
| Contorno vermelho | Confira a orientação ou libere o espaço indicado. Os drones preservam o bloco que está no caminho. |
| Confirmação verde | A pendência foi resolvida. A marca desaparece em cerca de um segundo e meio. |

Cada jogador pode manter uma marca por até dois minutos. Use **Desmarcar**, clique novamente no quadrado ou pressione **M** com a maquete em foco. A marca é local. O projetor compartilhado e a fila dos drones continuam como estavam.

- As duas telas de planta mostram o sentido das conexões e os espaços que precisam ficar livres. O aviso de obstrução agora pede para liberar o vão e informa as coordenadas.
- As entregas preservam o corte e a peça selecionada. O cliente reutiliza a planta quando chegam atualizações de progresso. A tela 2D consulta só o andar visível. Uma mudança de tamanho ou orientação renova o desenho, inclusive nas versões antigas do gabinete.
- [Veja os controles e um exemplo de obstrução na Câmara de Calibração](DO_GRAO_AS_ESTRELAS.md#como-encontrar-um-encaixe-no-mundo).

## Quadro de Invar

As vigas ficaram mais finas e o vão central aumentou. Nos encontros de quatro quadros, as pontas de cobre agora formam um único parafuso. O [modelo editável no Blockbench](../design/industrial/invar_frame.bbmodel) usa 20 cubos e uma textura de 64 × 64 pixels. O identificador, a receita e a colisão do bloco permanecem iguais.

| Antes | Agora |
| --- | --- |
| ![Quinze quadros com quatro parafusos por junção](qa/expansao/quadros-invar-antes.jpg) | ![Os mesmos quadros com um parafuso por junção](qa/expansao/quadros-invar.jpg) |

## Planeje a construção sem abrir o jogo

Baixe [maquetes.html](maquetes.html) e abra o arquivo no navegador. Escolha entre 15 estruturas e 39 configurações, gire o modelo, isole um andar ou use a vista de cima. Selecione um material para encontrar todos os encaixes dele.

- A lista TXT separa peças obrigatórias e opcionais e mostra pilhas completas e sobras.
- O CSV informa posições, orientações e vãos. Deixe as coordenadas em zero para planejar em relação ao console ou digite a posição dele para obter coordenadas do mundo.
- As quantidades são as do projeto inteiro. O visor funciona offline e não lê o mundo nem o estoque da doca. [Veja como conferir e atualizar as plantas](DO_GRAO_AS_ESTRELAS.md#planejamento-fora-do-jogo).

![Visor offline com a planta da Matriosca](qa/expansao/maquetes-offline.jpg)

## Recursos da atualização anterior

O commit `32bf8388` introduziu os recursos abaixo, mantidos nesta versão.

### Construção automática

- Adicionada a Doca de Montagem, com inventário de 27 espaços e suporte a funis.
- Os drones montam a estrutura por andares, retirando da doca cada bloco instalado. A doca só recebe o que falta para completar o projeto.
- A construção pode ser pausada e retomada depois de repor material ou liberar um espaço obstruído. O console permanece desligado ao final.
- Adicionados modelo Blockbench, textura, receita, tabela de saque e registro do novo bloco.

### Maquete 3D das plantas

- A tela de planta e a tela de reator mostram as posições do projeto em 3D.
- É possível girar a vista, cortar andares, isolar uma camada, filtrar materiais, consultar posições e orientações e localizar a primeira pendência indicada pelo console.
- A maquete é uma consulta local. Seus controles não alteram a estrutura compartilhada ou a fila dos drones.

### Síncrotron e difração

- Adicionada uma coroa animada de 12, 20 ou 28 detectores, conforme o tamanho da estrutura.
- A leitura pausa sem energia e conserva os setores já confirmados.
- A nova aba Difração projeta os quatro planos de quartzo em três comprimentos de onda. A projeção é um modelo educativo das posições ideais dos anéis.

### Armadilha de Pósitrons

- Revisados os acabamentos da câmara, solenoides e detectores opostos para os três tamanhos existentes.
- Adicionado um mostrador de cinco segmentos para a reserva de contenção.
- A aba Sinais permite comparar janelas de coincidência de 150, 300 e 600 ps e rever o último par registrado em câmera lenta.
- A animação representa um evento já processado e não inicia produção adicional.

### Documentação, modelos e testes

- Atualizados os modelos Blockbench da Doca, do circuito térmico e do barramento de luz.
- Documentadas as etapas de montagem, controles da maquete, difração e sinais da armadilha em `DO_GRAO_AS_ESTRELAS.md`.
- Incluídas capturas das interfaces e das novas estruturas em `docs/qa/expansao/`.
- Incluídos testes de seleção 3D, temporização de sinais, difração, montagem automática, pausa, obstrução e persistência após reinício do servidor.

## Verificações desta versão

- O build Gradle, os 113 testes Python e a conferência das exportações do Blockbench passaram.
- O cliente testou a seleção em 2D e 3D nos 15 consoles, em português a 1280 × 800 e em inglês a 960 × 540. O teste do guia incluiu entrega em andamento, alvo fora de vista, obstrução, liberação e remoção automática da marca.
- No Chromium sem conexão, as 39 listas TXT e as 40.368 linhas de posições CSV conferiram com os projetos nas quatro orientações, incluindo coordenadas negativas, faces e espaços livres. O visor permaneceu sem chamadas de rede.
- A cena do computador cobriu os três tamanhos, quatro máquinas em atividade e a entrega de 16 engrenagens. A cena de modelos comparou 22 vistas, incluindo emendas e a aparência dos itens no inventário.
- O síncrotron passou pelas 28 cenas de teste, incluindo a pausa por falta de energia e a difração. A Armadilha de Pósitrons passou pelas 26 cenas nos três tamanhos da câmara.
- No servidor dedicado, o cenário de construção passou por 45 verificações antes da reinicialização e 521 depois. Os drones concluíram as 15 estruturas no maior tamanho de cada uma, com 3.440 peças obrigatórias no total. A verificação final conferiu as estruturas no mundo e o consumo das reservas.

## Compatibilidade e instalação

Minecraft Java 26.1.2, NeoForge 26.1.2.125, GeckoLib 5.5.2 e Java 25.

Para jogar, instale o JAR correspondente à atualização e mantenha uma única versão do mod na pasta `mods`. Em multiplayer, atualize cliente e servidor. Faça backup do mundo antes de abrir a versão atualizada.
