# Oficina mecânica

Fabrique os componentes e monte a transmissão para iniciar a oficina. Consulte os ingredientes pelo Códice Quantum Industries, pelo JEI ou pelo livro de receitas. Os estudos são opcionais. Veja [pesquisa e progressão](RESEARCH_SYSTEM.md).

## Do moinho à prensa

Uma linha de graxa vegetal pode trabalhar em dois andares. Deixe a saída do moinho e a frente do elevador apontadas na mesma direção.

1. Encoste a parte de trás do **Elevador de Carga** na saída do Moinho de Pedra. Coloque uma **Guia de Elevação** sobre o elevador.
2. Na frente da guia, instale a **Balança de Lotes**. Coloque a Prensa Mecânica de Fuso logo abaixo da balança. Ligue os eixos do moinho, do elevador e da prensa.
3. Segure o **Gabarito de Oficina** na mão principal e o farelo na outra. Agache e use o gabarito na prensa vazia. Solte o agachamento e aplique a medida na balança vazia. Ela aguarda três porções antes de alimentar a prensa.
4. Entregue sementes ao moinho. O elevador recolhe o farelo, sobe e descarrega pela frente da última guia. Se a saída estiver cheia, a plataforma espera com a carga.

O elevador leva até quatro peças por viagem e aceita até doze guias alinhadas. A carga e a altura aumentam a força necessária. Um sinal de redstone freia o elevador. A balança aceita lotes de 1 a 16 peças e fornece sinal 15 ao comparador quando completa o lote.

Para separar a produção, alimente uma **Mesa Desviadora** por cima ou por trás. Por padrão, ela alterna a saída entre a frente e a lateral. Use uma amostra para mandar apenas aquele tipo de item pela lateral. A amostra fica na mão. Uma saída bloqueada segura a peça até liberar o caminho.

Use a **Tenaz de Oficina** para retirar a carga. Para inserir uma peça, segure a tenaz na mão principal, coloque o item na outra mão e use a ferramenta enquanto estiver agachado.

## Mina mecânica

A **Bússola de Prospecção** ajuda a escolher o terreno. Para testar a primeira mina, reserve um quadrado plano de 3×3 com quatro blocos de altura livre. O **Guincho de Mineração** abre um poço de verdade atrás dele. Mantenha construções e jogadores fora da área de corte.

| Torre | Área escavada | Profundidade máxima | Eixos entre a caixa e o guincho | Trilhos | Cortes por viagem | Carga do guincho |
| --- | --- | --- | --- | --- | --- | --- |
| 3×3 | 1×1 | 12 blocos | 0 | 6 | 1 | 6 UM |
| 5×5 | 3×3 | 24 blocos | 1 | 10 | 2 | 12 a 14 UM |
| 7×7 | 5×5 | 36 blocos | 2 | 14 | 3 | 18 a 22 UM |

### Montagem

No Códice, abra **Guincho de Mineração** e arraste a maquete para ver a face dos eixos. O exemplo mostra a torre 3×3 em corte, desde a descida até a descarga de cobre. A maquete funciona mesmo antes de você construir a primeira torre.

Em qualquer tamanho, separe **1 guincho, 1 Caixa de Transmissão Compacta, 11 Cavaletes de Mina** e uma picareta de ferro, diamante ou netherita. Some os eixos e trilhos da tabela. O desenho mostra a primeira camada de cima, com a saída embaixo.

```text
       3×3          5×5            7×7
                                 P.....P
                  P...P          .ooooo.
      P.P         .ooo.          .ooooo.
      .o.         .ooo.          .ooooo.
      CGP         .ooo.          .ooooo.
       ↓          CEG.P          .ooooo.
                    ↓            CEEG..P
                                    ↓
```

**G** representa o guincho, **C** a caixa de transmissão, **E** os eixos e **P** os pés dos pilares. O **o** marca cada coluna que a broca alcança. Deixe os pontos livres. É possível espelhar a montagem e trazer força pelo outro lado.

1. Coloque o guincho no centro da borda mais próxima de você. O lado com a bandeja fica virado para você. Agache e clique de mão vazia para alternar o tamanho antes de instalar a ferramenta.
2. Use a caixa de transmissão no guincho. Ela forma o pé de um dos pilares da frente. Depois use os cavaletes quatro vezes e os trilhos duas vezes. Cada clique monta até um pilar ou uma lateral com o material que você segura. As faíscas apontam a próxima peça.
3. Se montar à mão, apoie cada canto em chão firme. Ponha dois cavaletes sobre a caixa e três em cada outro canto. Na quarta camada, ligue os pilares da frente aos do fundo com duas linhas de trilhos. Use a Chave de Configuração para corrigir a direção. Mantenha o vão central e o espaço sobre o guincho livres.
4. Ligue uma fonte de rotação à caixa. Na torre 3×3 ela já encosta no tambor. Nas maiores, use os blocos de eixo mecânico no guincho para completar a ligação. Uma transmissão instalada à mão também serve se levar a rotação de um lado ao outro. Encoste uma esteira apontada para fora, um barril ou um baú na frente do guincho.
5. Use a picareta no guincho. A ponte percorre os trilhos, o carrinho alinha a broca e o cabo desce. A régua de latão acompanha a profundidade. Cada viagem acaba com a caçamba voltando à bandeja.

### Operação e segurança

- **Para recolher a carga**, clique de mão vazia quando a caçamba chegar. A saída automática entrega uma peça a cada quatro ticks. Se o destino encher, a carga espera. Um sinal de redstone freia o movimento e a entrega automática.
- **Para trocar de picareta**, agache e clique de mão vazia. Se a ferramenta quebrar, a caçamba traz o que já recolheu. Instale outra para seguir. Só quem colocou o guincho pode comandá-lo.
- **Para ampliar**, espere a ponte voltar, retire a ferramenta e altere o tamanho com outro clique agachado. Reposicione os pilares e os trilhos. A nova área é varrida desde a superfície. Uma passagem por ar não produz itens.
- **Para acompanhar a linha**, leia o comparador. A faixa de 0 a 13 indica avanço. O sinal 14 indica carga à espera e o 15 indica conclusão. Clique no guincho para consultar o nível, a ferramenta ou a peça que falta.
- A ferramenta se desgasta ao minerar. O servidor usa as regras de quebra e coleta do jogo. Ele verifica a estrutura antes de cada corte e guarda a viagem, a ferramenta e a carga ao salvar. Remover um suporte interrompe o trabalho. Quebrar o guincho solta a ferramenta e o conteúdo guardado segundo as regras de queda do mundo.
- A lista `#quantumindustries:winch_mineable` define os terrenos aceitos. Um líquido, uma entidade de bloco, uma obstrução no poço, um material inadequado para a picareta ou uma negativa de proteção encerra aquela coluna até o fim da varredura. A broca segue para as outras. Pedra colocada por um jogador também pode fazer parte da lista. Respeite a área indicada.

### Como separar o cobre da pedra

Deixe a saída livre de receptores até ver cobre bruto na bandeja. Se houver várias pilhas, use a **Tenaz de Oficina** para retirar a da frente. Quando o cobre aparecer, agache e use o **Gabarito de Oficina** no guincho. Ele copia o tipo do item e deixa o material no lugar.

Solte o agachamento e aplique o gabarito a uma **Mesa Desviadora** vazia. Ligue a bandeja à entrada da mesa com a esteira. O cobre sai pela lateral marcada e a pedra segue em frente. Se a picareta tiver Toque Suave, faça a amostra com o bloco de minério que realmente chega à bandeja.

### Por que a torre maior exige mais força?

Para levantar a mesma massa por uma altura maior, a energia necessária cresce com a altura. Uma caçamba que sobe de 20 metros exige, em condições ideais, o dobro do trabalho de uma que sobe de 10 metros. Na oficina, o cabo mais longo exige mais voltas do eixo. A torre maior distribui o percurso de volta entre mais cortes. O jogo acrescenta 2 UM de carga a cada 12 níveis completos para representar o esforço adicional do equipamento. UM é uma unidade da simulação.

## Auditoria histórica da primeira entrega

Base: `main` em `680a9b3` (Minecraft 26.1.2, NeoForge 26.1.2.125, Java 25).
Branch: `feat/era1-mechanical-foundation`. Não integrar automaticamente.

Foram inspecionados os catálogos ResearchCatalog, AssayCatalog,
EmpiricalMaterialCatalog, AssayProfile, WorldResearchData, FoundationRecipe,
ResearchCraftingAccess, ModRecipeBook, a árvore, o caderno, as receitas
desbloqueadas, os registros, a conformação e a infraestrutura de máquinas.
O eixo e a manivela atuais são itens, sem rede mecânica. Os identificadores
e os conhecimentos persistidos serão preservados. A descoberta específica
de prensa mecânica do ferro já sustenta Mecânica Fundamental e não será
substituída por uma exigência de quatro ensaios completos.

O PR #22 foi consultado: permanece aberto e em rascunho. Trefiladora,
recozimento, cabos elétricos e pneumática não são implementados aqui.
Há sobreposição de arquivos em ModItems, ModBlocks, FoundationRecipe,
ResearchCatalog, ResearchTreeView, ResearchTableScreen e traduções. A futura
integração deve combinar registros/entradas, sem substituir catálogos inteiros.
Sistemas pneumáticos e FE não devem ser conectados implicitamente à rotação.
A manivela existente pode ser reutilizada, mas a Trefiladora do PR #22 deverá
adotar explicitamente o contrato mecânico se vier a receber eixos.

## Montar a oficina

1. Fabrique o Martelo Manual e a Bancada de Conformação. Martele ferro para obter chapas.
2. Fabrique uma Engrenagem de Ferro, um Eixo Mecânico e uma manivela. Separe tábuas e um lingote de ferro para a serraria.
3. Monte a grade abaixo e instale a manivela. Para produção contínua, instale uma roda-d'água e eixos ligados à entrada da serraria.

### Receita da Serraria Mecânica

| Chapa de ferro | Lingote de ferro | Chapa de ferro |
|---|---|---|
| Tábua de carvalho | Engrenagem de ferro | Tábua de carvalho |
| Tábua de carvalho | Eixo mecânico antigo | Tábua de carvalho |

O eixo antigo (`mechanical_shaft`) mantém seu ID e usos anteriores. Para
colocar uma transmissão no mundo, faça `mechanical_shaft_block`: duas linhas
de tábua/eixo/tábua produzem dois blocos. Não há conversão inversa gratuita.
A roda usa seis tábuas de carvalho, duas engrenagens e um eixo antigo.
Nenhum craft novo usa núcleo eletromagnético, FE ou componentes elétricos.

## Controles da serraria

- Coloque-a voltada para você. Suas conexões de eixo ficam nas laterais.
- Clique com uma tora para inserir uma unidade. A fila pode armazenar uma
  pilha do mesmo item; não é permitido misturar espécies na entrada.
- Clique com a manivela para instalar **uma unidade**. Instalações repetidas
  não consomem outras manivelas.
- Mão vazia retira a saída pronta; se não houver saída, gira a manivela.
- Shift + mão vazia retira a entrada e cancela somente seu progresso. Quando
  não houver entrada, retira a manivela, mesmo que existam tábuas na saída.
- A saída fica armazenada. Buffer cheio ou saída de outra espécie pausam o
  trabalho, sem consumir a entrada. Quebrar devolve os itens uma única vez.

Cada receita padrão consome uma tora e produz **seis tábuas correspondentes**
após 100 ticks válidos, contra quatro no crafting vanilla: 50% mais rendimento.
Há onze famílias: carvalho, pinheiro, bétula, selva, acácia, carvalho escuro,
mangue, cerejeira, carvalho pálido, carmesim e distorcida. Os respectivos
blocos de madeira/hifas e variantes descascadas também são aceitos. Bambu não
é tratado como tora: seu rendimento vanilla é diferente.

### Linha de esteiras

Monte **baú → esteira → serraria → esteira → baú**. Alinhe a esteira de entrada
à frente da serraria e a de saída à traseira. A altura das bordas do leito
é Y=12, igual à da esteira plana. Os roletes levam o material ao centro do
leito, enquanto os encaixes laterais de 4×4 ficam em Y=8 e terminam nas faces
do bloco. Oriente as esteiras para levar os itens ao destino com o sentido de
rotação instalado. Uma roda-d'água pode alimentar os três blocos por eixos e
caixas de transmissão compactas. As máquinas precisam de acionamento válido e espaço na saída.

A animação usa a tora da fila, o progresso confirmado pelo servidor e o
resultado da receita. Há serragem e som apenas enquanto a tora avança sob
os dentes. A saída usa a pilha real, e um baú cheio acumula tábuas na esteira
e no buffer até faltar espaço para o próximo lote. As permissões por face
dos tubos e de instalações anteriores continuam válidas.

O [modelo editável](../design/mechanical/mechanical_sawmill.bbmodel) contém
`base` para a estrutura, `rotor` para o eixo e a lâmina, `carriage` para o
leito e `crank` para a manivela. O renderizador nativo aplica a fase do QKS
ao rotor e à manivela. O exportador dedicado é
[`tools/export-mechanical-sawmill.py`](../tools/export-mechanical-sawmill.py).

## Movimento e carga, sem FE

Fonte → eixo alinhado → máquina. Instalar manivela na própria serraria permite
começar sem rede. Também é possível instalar a mesma manivela num eixo.

| Componente | Regra inicial |
|---|---|
| Manivela | 6 UM por até 20 ticks; novo giro a cada 10 ticks; pulsos não se acumulam |
| Roda-d'água | 18 UM enquanto houver contato válido com fluxo |
| Serraria | Carga definida no JSON; padrão 6 UM, um tick de trabalho por tick válido |

UM são unidades de balanceamento, não torque ou grandezas físicas. Potência
excedente não acelera a receita. A soma das cargas deve caber na soma das
fontes: uma roda sustenta três serrarias de 6 UM. Quatro sobrecarregam e
param a rede inteira, sem multiplicação de potência por ramificação/ciclo.

O eixo é orientado pela face clicada: só conecta nas duas extremidades do seu
eixo X, Y ou Z. Use uma peça de transmissão compatível para mudar o eixo em 90°. A roda conecta pelo eixo
central; a serraria, pelas laterais. Blocos intermediários interrompem a rede.

A rede é calculada **no servidor**, com deduplicação de posições e cache por
tick/componente. O limite é 256 nós e 8.192 visitas por nível/tick. Rede grande
demais falha fechada; nunca continua com uma fonte parcial. Nenhuma consulta
carrega chunk. Remoção invalida o cache; mudanças de topologia, água ou carga
são reavaliadas no próximo tick, sem contadores de produção no cliente.

## Instalar a roda-d'água

A roda tem eixo horizontal. Água corrente deve tocar uma das quatro posições
do aro no **plano da roda**: acima, abaixo ou nas duas laterais tangenciais.
Uma célula de água não-fonte precisa ter fluxo tangencial mensurável ou estar
em queda (`FALLING`). Água fonte parada, água distante ou fluxo paralelo ao
eixo não alimentam a roda. Os chunks que a consulta de fluxo poderia ler são
conferidos antes dela; não há carregamento indireto de vizinhos.

Exemplo reproduzível: instale a roda com eixo leste/oeste, forneça uma queda
d'água no aro inferior e leve os eixos X até a lateral da serraria. Deixe o
percurso de queda desobstruído e confirme a leitura de 18 UM ao clicar na roda.
Remova o fornecimento de água: a rede para. Reponha: o trabalho retoma.

## Uma fonte para a receita e sua prévia

`MechanicalProcessingRecipe` é um `Recipe<SingleRecipeInput>` registrado,
separado de `FoundationRecipe` (crafts). Seus JSONs em
`data/quantumindustries/recipe/sawing/` declaram alternativas de entrada,
resultado, duração, carga e pesquisa. Usam `ItemStackTemplate`, necessário
para carregar receitas antes de finalizar os componentes de itens no 26.1.

O RecipeManager alimenta a máquina. A sincronização nativa de RecipeType do
NeoForge alimenta o cliente, com cache limpo ao sair e substituído no reload.
No arquivo científico, a aba **Receitas e Processos** agrupa a documentação por estudo em **Documentos → Abrir arquivo científico**. As setas inferiores percorrem receitas e processos do estudo selecionado. As superiores percorrem os estudos. Novos JSONs do mesmo tipo
entram na prévia sem acrescentar tabelas de conversão à GUI.

`MaterialProcesses` associa propriedades qualitativas e adequação a processos
aos materiais existentes. Cobre, ferro e ouro não ganham IDs de amostra novos;
madeira, pedra e combustível são categorias de aplicação, não ensaios novos.
Os estudos associados aos processos pertencem ao arquivo científico. O cadastro da conformação pode ser estendido para itens aquecidos.

## Persistência e segurança

Entrada, saída, progresso, ID da receita, dados de operador, manivela e rotação são persistidos na Block Entity. O processamento depende de receita válida, acionamento e espaço na saída. O servidor confere permissões de interação manual. A automação verifica as conexões e os limites físicos do processo, inclusive em máquinas com dados antigos de operador.

Inserção, extração, giro e consumo são serializados no thread do servidor.
O cliente apenas anima a geometria sincronizada. A lâmina para sem movimento
válido; eixos e roda têm rotores reais, sem substituição por partículas.
Arquivos editáveis: `design/mechanical/*.bbmodel`; textura original em
`assets/quantumindustries/textures/block/mechanical_workshop.png`.

## Verificação reproduzível

```text
./gradlew build
python -X utf8 -m unittest discover -s tests -v
# Windows, JDK 25 e cache local:
powershell -ExecutionPolicy Bypass -File tools/verify-mechanical.ps1 -Offline
# Linux, JDK 25:
bash tools/verify-mechanical.sh
```

Cada execução cria um mundo novo em `build/mechanical-verification/runs/` e
inicia o servidor **duas vezes** no mesmo save. Os logs, resultados e NBTs
ficam ali, em um mundo separado dos saves de `run/`. As fixtures fornecem suprimentos de teste. A primeira entrega incluía ensaios do ferro, estudos pelo menu e concorrência entre jogadores com registros diferentes.

Na primeira entrega, a execução local `20261106-190239` passou em 201 verificações na gravação e
156 na retomada: ciência, custos, crafting, conformação, rendimento das onze
famílias, manivela, sobrecarga, retirada de entrada/saída, quebra, expiração,
reinício do servidor e descarregamento/recarga reais de chunk. O diagnóstico
de chunk aguarda o descarregamento efetivo; não confunde uma readmissão rápida
do mesmo objeto com perda de inventário. O verificador Java puro cobre ciclos,
limites e conservação de capacidade; os testes Python cobrem recursos e dados.
Os 23 testes Python passaram, assim como a regressão dedicada do dínamo,
evidências de pesquisa, bloqueios individuais de crafting e livro vanilla.

O preview gráfico é separado: `tests/mechanical-preview.init.gradle`, mundo
MechanicalQA e capturas em `build/mechanical-preview/screenshots/`. Ele usa
câmera espectadora e desbloqueios só para exibir a interface; **não** é evidência
de uma partida survival manual. O teste automático em survival também não
equivale a uma sessão humana coletando todos os recursos desde o spawn.

O cliente da primeira entrega recebeu os onze processos e produziu as capturas históricas abaixo, com
modelos, textura, animação e caderno carregados pelo jogo. A fixture gráfica
usa desbloqueios administrativos apenas para enquadrar todos os elementos.

![Oficina mecânica no cliente](design/mechanical/images/workshop.png)
![Processos sincronizados no caderno](design/mechanical/images/processes.png)
![Crafts das máquinas](design/mechanical/images/crafts.png)
![Árvore de pesquisa](design/mechanical/images/tree.png)

Para reproduzir o preview, copie o diretório `world` de uma execução completa
do verificador para `build/mechanical-preview/saves/MechanicalQA` (sem
`playerdata`) e execute `./gradlew --init-script
tests/mechanical-preview.init.gradle runClient`. A fixture encerra o cliente
após capturar e verificar o caderno; o resultado explícito fica em
`build/mechanical-preview/preview-result.txt`. A janela fica oculta para não
interromper o uso do computador. A CI executa o roteiro de servidor em duas
inicializações e depois compila novamente o JAR normal, sem classes de QA.

## Roteiro de revisão humana

Em um mundo novo de sobrevivência, reúna os materiais, fabrique a serraria e confira sua grade 3×3 no Códice ou no JEI. Produza seis tábuas manualmente.
Depois fabrique a roda e os eixos, alinhe-os e use água em movimento para a
produção contínua. Deixe entrada/saída na máquina, feche e reabra o mundo e
confira a retomada. Durante uma operação, remova um eixo e depois a água;
verifique a pausa e a retomada, sem tábuas extras. Repita com dois clientes
conectados e conhecimentos diferentes. Registre separadamente essa sessão:
ela não está declarada como uma coleta survival humana aprovada.

## Limitações registradas na primeira entrega

Não há engrenagem de canto, perdas, atrito, inércia, multiplicação de velocidade,
funil/automação de inventário, motor ou adaptação FE neste estágio. Modelos
são voxel de oficina, não versões elétricas. Máquinas elétricas preexistentes
continuam disponíveis, mas não receberam novos sistemas nesta branch.

Planejados: Moinho de Pedra, Prensa Mecânica de Fuso, Guincho de Mineração,
Bomba Mecânica, transmissões avançadas e evolução elétrica na Era II. Nada
disso está marcado como implementado. Um futuro motor pode fornecer capacidade
pelo contrato rotacional; sua conversão de FE deverá ser explícita.
