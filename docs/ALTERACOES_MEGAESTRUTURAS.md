# Atualização das megaestruturas

Resumo das mudanças publicadas na branch `feat/observatorio-e-plasma`, commit `32bf8388`.

## Construção automática

- Adicionada a Doca de Montagem, com inventário de 27 espaços e suporte a funis.
- Os drones montam a estrutura por andares, retirando da doca cada bloco instalado. A doca só recebe o que falta para completar o projeto.
- A construção pode ser pausada e retomada depois de repor material ou liberar um espaço obstruído. O console permanece desligado ao final.
- Adicionados modelo Blockbench, textura, receita, tabela de saque e registro do novo bloco.

## Maquete 3D das plantas

- A tela de planta e a tela de reator mostram as posições do projeto em 3D.
- É possível girar a vista, cortar andares, isolar uma camada, filtrar materiais, consultar posições e orientações e localizar a primeira pendência indicada pelo console.
- A maquete é uma consulta local. Seus controles não alteram a estrutura compartilhada ou a fila dos drones.

## Síncrotron e difração

- Adicionada uma coroa animada de 12, 20 ou 28 detectores, conforme o tamanho da estrutura.
- A leitura pausa sem energia e conserva os setores já confirmados.
- A nova aba Difração projeta os quatro planos de quartzo em três comprimentos de onda. A projeção é um modelo educativo das posições ideais dos anéis.

## Armadilha de Pósitrons

- Revisados os acabamentos da câmara, solenoides e detectores opostos para os três tamanhos existentes.
- Adicionado um mostrador de cinco segmentos para a reserva de contenção.
- A aba Sinais permite comparar janelas de coincidência de 150, 300 e 600 ps e rever o último par registrado em câmera lenta.
- A animação representa um evento já processado e não inicia produção adicional.

## Documentação, modelos e testes

- Atualizados os modelos Blockbench da Doca, do circuito térmico e do barramento de luz.
- Documentadas as etapas de montagem, controles da maquete, difração e sinais da armadilha em `DO_GRAO_AS_ESTRELAS.md`.
- Incluídas capturas das interfaces e das novas estruturas em `docs/qa/expansao/`.
- Incluídos testes de seleção 3D, temporização de sinais, difração, montagem automática, pausa, obstrução e persistência após reinício do servidor.

## Verificações realizadas

- Build Gradle e 111 testes Python passaram.
- As 15 plantas foram verificadas em quatro orientações.
- Em cenários descartáveis de sobrevivência, os drones montaram o Tokamak com 570 peças e a Matriosca com 576 peças. A doca terminou vazia e os consoles desligados.
- Armadilha, síncrotron e construção retomaram corretamente após reinício em servidor de teste.

## Compatibilidade e instalação

Minecraft Java 26.1.2, NeoForge 26.1.2.125, GeckoLib 5.5.2 e Java 25.

Para jogar, instale o JAR correspondente à atualização e mantenha uma única versão do mod na pasta `mods`. Em multiplayer, atualize cliente e servidor. Faça backup do mundo antes de abrir a versão atualizada.
