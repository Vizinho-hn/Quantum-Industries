# Quantum Industries

**Um mod de Minecraft sobre ciência, engenharia e indústria.** Monte uma oficina, transforme minérios e madeira em componentes e ligue máquinas por eixos, cabos e tubos. O protótipo jogável inclui processamento mecânico, geração e armazenamento de energia, transporte industrial e análise de materiais.

## Atualização Visual, Itens e Esteira Mecânica

Consolidação recente de visual, ícones de itens e transporte na oficina — preservando IDs, receitas, compatibilidade de saves e contratos de teste.

### O que foi atualizado
- **Unificação de ícones de itens (`16×16` e `32×32`):** Lotes 1 a 4 padronizados em pixel art nítida, iluminação topo-esquerda, contorno na cor do próprio material (zero `#000000`), sem tons neon e seguindo as rampas oficiais do [guia de estilo](docs/ERA1_VISUAL_STYLE_GUIDE.md) (§2.2). Itens de inventário e esteira (minérios, lingotes, pepitas, pós, gemas, frascos, cilindros, chips, painéis, `plant_grease`, Wi-Fi) em `16×16`; blocos/máquinas e documentos (incluindo `manual_dynamo` redesenhado em código) em `32×32`.
- **21 peças de oficina em código + `era1_materials.png` limpo:** bobinas (`copper_coil`, `constantan_coil`), 5 fios (`copper_wire`, `insulated_copper_wire`, `constantan_wire`, `electrum_wire`, `gold_wire`), 2 engrenagens (`iron_gear`, `bronze_gear`) e 12 chapas metálicas em `16×16` coeso (substituindo modelos 3D antigos e removendo mais de 14 mil linhas de JSON). `copper_wire.json` foi convertido para modelo 3D extrudado pixel a pixel do próprio sprite (sem depender de `block/copper_busbar.png`, preservando `test_foundation_contract.py`), e `era1_materials.png` foi repintado em aço escovado/carvalho/couro/vidro suave para os 9 itens 3D restantes.
- **Esteira Mecânica e Rampa Diagonal 45° (`MechanicalConveyorRenderer` + `mechanical_conveyor_ramp`):** potes (`plant_grease`), frascos, cilindros, líquidos/gases, células e bobinas trafegam **em pé** (inspirado no padrão `upright_on_belt` do Create); itens deitados inclinam suavemente (`smoothstep`) nas dobras de 45°; sombra de contato suave (`textures/misc/shadow.png`); trava visual nas pontas expostas; rampa diagonal com miolo sólido recuado (`inner_core`), trilhos laterais contínuos (`16√2`), `return_mid` sem fresta e tambores centralizados na bissetriz (`9.657/16`).
- **Redesign de blocos e oficina já integrados na `main`:** PRs **#107** (`visual/fornalha-piloto`), **#108** (`visual/unidade-era1`) e **#109** (`visual/maquinas-catalogo`).

### Galeria da atualização

| Inventário Survival (36 slots unificados) | 21 itens de oficina + `era1_materials.png` limpo |
| :---: | :---: |
| ![Inventário Survival com itens unificados](docs/qa/visual-itens/inventario-oficina.jpg) | ![21 itens de oficina em 16x16 e atlas era1_materials limpo](docs/qa/visual-itens/oficina-coesa-itens.jpg) |

| Esteira reta (antes e depois) | Rampa diagonal 45° (antes e depois) |
| :---: | :---: |
| ![Esteira Mecânica antes e depois](docs/qa/visual-itens/esteira-antes-depois.jpg) | ![Rampa diagonal 45° antes e depois](docs/qa/visual-itens/rampa-antes-depois.jpg) |

### Como estamos trabalhando
- **Branches e `git worktree` isoladas:** cada frente (blocos/oficina, catálogo de máquinas, ícones de itens, renderer da esteira) roda em sua própria worktree e branch dedicada, integrando na `main` exclusivamente via Pull Requests.
- **Direção de arte e assets reproduzíveis:** paleta e regras centralizadas em [ART_DIRECTION.md](docs/ART_DIRECTION.md) e [ERA1_VISUAL_STYLE_GUIDE.md](docs/ERA1_VISUAL_STYLE_GUIDE.md) (§2.2). Os sprites 2D são gerados por scripts Python/Pillow com checagem automática de transparência e ausência de `#000000`; modelos 3D `.bbmodel` são exportados por `tools/export-workshop.py`.
- **Verificação antes de fechar cada lote:** suíte rápida (`py0`/`py1`/`py2` de contratos + conferência byte a byte de exportação + compilação Gradle) seguida de captura fotográfica automatizada dentro do Minecraft 26.1.2 (`runClient` isolado).

## Do grão às estrelas

[Atualização das megaestruturas](docs/ALTERACOES_MEGAESTRUTURAS.md) · [Guia de montagem](docs/DO_GRAO_AS_ESTRELAS.md#montagem-das-megaestruturas) · [Maquetes para uso offline](docs/maquetes.html)

Na **Maquete 3D**, escolha uma peça e aperte **Z** para ampliar, **M** para marcar a posição ou **G** para seguir as pendências do console. Para construir com drones, coloque a Doca de Montagem sob o console. Para planejar fora do jogo, baixe o arquivo HTML e abra no navegador.

O Tokamak de Fusão mostra a carga do campo nos arcos de cobre. Na Central de Fissão, o ponteiro indica o rendimento e as luzes vermelhas avisam quando é preciso rearmar a máquina.

Para gerar o JAR com estas mudanças, use Java 25 e execute `./gradlew build` na raiz do projeto. O arquivo fica em `build/libs/`.

[JAR da edição anterior (Ciência)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/quantumindustries-0.1.0.jar) · [Guia de produção e vídeos](docs/DO_GRAO_AS_ESTRELAS.md)

Moa sementes no Moinho de Pedra e extraia graxa com a Prensa Mecânica de Fuso. As duas máquinas funcionam à mão ou por eixo. O Ejetor Mecânico comprime o fole quando um pacote chega ao tubo.

Para [automatizar a oficina da Era I](docs/ERA1_MECHANICAL.md#do-moinho-à-prensa), use o Elevador de Carga para levar o farelo até uma Balança de Lotes sobre a prensa. O Gabarito copia a medida da receita. A Mesa Desviadora separa os produtos e a Tenaz permite retirar uma peça da linha.

Na [mina mecânica](docs/ERA1_MECHANICAL.md#mina-mecânica), uma ponte leva a broca até o ponto de corte. A caçamba traz o material até a esteira. Comece com uma torre 3×3 e amplie para 5×5 ou 7×7 para alcançar mais colunas e maior profundidade. O guia mostra os três desenhos de montagem e a carga de cada tamanho.

Transforme a graxa em rotores no torno e construa uma linha de separação do ar. Uma coluna de dois blocos produz oxigênio e nitrogênio. No Nether e no End, a mesma oficina processa amostras de outros céus.

[![Seis máquinas industriais dentro do Minecraft](docs/qa/expansao/atmosfera.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/atmosfera.mp4)

Na Era III, alinhe o decompositor, o Banco Atômico e o montador. Coloque o Analisador de Materiais sobre o banco para integrar os quatro blocos. A primeira análise arquiva o blueprint e envia a amostra ao decompositor quando há espaço livre. A tabela periódica mostra os 22 elementos aceitos pelo banco e, nos extras, redstone e lápis-lazúli. Selecione um dos seis blueprints para ver os ingredientes de uma peça ou clique em um símbolo para fixar o saldo. Consulte os [custos e a primeira reconstrução](docs/DO_GRAO_AS_ESTRELAS.md#arquivo-de-matéria).

[![Arquivo de matéria em três blocos](docs/qa/expansao/banco.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/materia.mp4)

O **Computador Quântico** precisa de uma câmara fechada. A menor ocupa 7×7×7 blocos e exibe o refrigerador por uma janela inteiriça de 5×5. Monte a planta pelo **Console de Computação**, forneça FE à esquerda e um cilindro de nitrogênio à direita. Clique em **Preparar** e acompanhe o vácuo, o resfriamento e a estabilização dos qubits. Use **Abrir rede** para acessar o estoque, a fabricação e as estações. O banho de 1.000 mB recircula. Para aumentar a refrigeração, pare o console e use nele um cilindro de hélio-3 e outro de hélio-4.

Use o **Módulo Wi-Fi Industrial** no console para conectar suas estações e reatores em um raio de 64 blocos. Na aba **Rede**, selecione o equipamento e escolha **Painel** para acompanhar a produção e comandar o reator. O vínculo funciona em áreas carregadas da mesma dimensão.

No **Estoque**, pegue e guarde itens direto na grade e aperte o botão do meio do mouse para [fabricar](docs/DO_GRAO_AS_ESTRELAS.md#fabricar-pelo-terminal). Se houver várias receitas disponíveis, selecione a rota antes de confirmar em **Fabricar**. Com a Interface ME do AE2 e o [Banco integrado](docs/DO_GRAO_AS_ESTRELAS.md#banco-integrado), a opção **Rede ME + banco** mostra quais ingredientes vêm do Applied e quantos átomos o montador usará. O Quantum aproveita o estoque local primeiro. Após o pedido, o terminal mantém a busca e a posição da grade no **Estoque**. Abra **Fabricação** para acompanhar a cadeia ao vivo, do estoque às máquinas e à CPU do Quantum. O resumo do pedido distingue as etapas concluídas das unidades entregues. Tudo que entra no computador é aprendido e pode ser [criado com átomos](docs/DO_GRAO_AS_ESTRELAS.md#criar-itens-com-átomos) do Banco Atômico.

A aba **IA** mostra o que falta e o que vale manter em estoque. Selecione **Energia**, **Itens** ou **Esperas** para ver qual máquina gastou mais FE, qual item foi mais consumido ou quanto tempo o computador passou esperando. A aba **Rede** oferece até 64 CPUs virtuais de 4 KiB para o AE2. Ative **Canais ∞** para a rede ou, com controladora, escolha um cabo comum com as setas. As 64 CPUs e o reforço consomem 288 FE/t juntos, além da supervisão do gabinete.

Na aba **Rede**, selecione uma máquina compatível do Oritech, Mekanism, Occultism, Energized Power ou Thaumaturge e escolha de **2× a 16×**. Os [upgrades virtuais](docs/DO_GRAO_AS_ESTRELAS.md#upgrades-virtuais-de-máquinas) usam energia e resfriamento do Quantum e preservam os slots físicos. Selecione **1×** para desligar.

O [Regulador de Rotação](docs/DO_GRAO_AS_ESTRELAS.md#regulador-de-rotação) instalado em um Motor Elétrico deixa o Quantum converter FE em torque e girar o eixo em 2× ou 4×. Com a Matriosca vinculada, chega a 8×.

Para abrir a tela original do **Compressor do Energized Power** ou do **Infusor Metalúrgico do Mekanism**, selecione a máquina em **Rede** no console. A instalação de Speed ou Energy consome um módulo compatível do estoque. A máquina precisa estar livre, carregada e acessível ao operador. O painel remoto fecha se a conexão ou a autorização cair.

Para guardar itens sem Applied Energistics, ligue um **Rack de armazenamento** ao Cabo de Dados ou use o Wi-Fi do Quantum do mesmo dono. Use um **SSD quântico** no rack para instalar. Cada rack aceita quatro SSDs, cada um com até 64 tipos e 1.048.576 unidades no total. Com a mão vazia, clique para consultar a ocupação ou segure **Shift** e clique para retirar o último SSD com seu conteúdo. Quebrar o rack solta os discos. Só itens sem dados personalizados entram nos SSDs. Guarde variantes especiais fisicamente.

A aba **Estoque** reúne prateleira, SSDs, barris **QI** e, quando conectados, o Applied e o [Refined Storage](docs/QUANTUM_UI_DESIGN_SYSTEM.md#refined-storage) em uma grade única de 120 posições por página. Clique com um item na grade ou use Shift + clique no inventário para depositar. Consulte as conexões externas em **Rede**. **Fabricados** mostra os três resultados mais recentes, incluindo componentes intermediários. As entregas continuam disponíveis na grade unificada. Depósitos priorizam SSDs e barris. As retiradas usam primeiro a prateleira, depois o armazenamento ligado e por fim as redes externas. Há até oito pontos de armazenamento próprios por rede, contando racks e barris.

O Quantum aceita **32 pedidos** ou **128 com o Matriosca ativo**. A rolagem sobre a lista em **Fabricação** percorre a fila. A área à direita rola as etapas do pedido selecionado. Ao perder o vínculo orbital, os pedidos permanecem na fila e continuam sujeitos às máquinas e aos canais disponíveis. A entrada de novos pedidos só é liberada quando houver espaço.

Para [fabricar em cadeia sem rede ME](docs/DO_GRAO_AS_ESTRELAS.md#linha-de-fabricação-sem-rede-me), ligue as máquinas ao Cabo de Dados e coloque os barris **QI** sobre o cabo, ou instale o **Módulo Wi-Fi Industrial** no console. Com o módulo, o Quantum detecta máquinas externas compatíveis e barris **QI** do operador até **16 blocos** do núcleo. Até **64 blocos**, use o **Receptor Wi-Fi Industrial** direto no equipamento. Ele deixa as faces livres para energia, tubos e outras conexões. A montagem e a infusão aceitam upgrades de velocidade para os pedidos enviados pelo Quantum.

Para testar as CPUs com o Oritech no cliente de desenvolvimento, use `-PwithAE2 -PwithOritech`. Os dois mods são opcionais. Veja [como comparar a fila do Quantum com uma linha de máquinas do Oritech](docs/DO_GRAO_AS_ESTRELAS.md#teste-de-fabricação-com-o-oritech).

Na aba **Fabricação**, ative **×16** para acelerar em 16 vezes as estações da oficina e agrupar até 16 lotes iguais em cada uma, com limite de 16 estações por envio. Os ingredientes e produtos são reais. Consulte os [custos e limites do modo](docs/DO_GRAO_AS_ESTRELAS.md#quantum-16) e [conexão, limites e testes](docs/QUANTUM_UI_DESIGN_SYSTEM.md#terminal-do-computador-quântico).

Organize uma [rede de produção](docs/DO_GRAO_AS_ESTRELAS.md#a-primeira-encomenda). Peça uma Bússola Estelar no Computador Quântico e acompanhe os sete lotes entre o cadinho, o torno e a gravadora. A fila persiste ao sair do mundo.

[![Computador, cadinho e gravadora durante uma encomenda](docs/qa/expansao/rede.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/rede.mp4)

A [observação do Farol de Origem](docs/DO_GRAO_AS_ESTRELAS.md#o-eco-da-cratera) reúne uma peça de cada canto da oficina. Aguarde a noite, instale a bússola e escute a resposta do céu.

A [Estação de Retorno](docs/DO_GRAO_AS_ESTRELAS.md#a-segunda-transmissão) une duas antenas e o cofre da chegada. Devolva o Registro 01 para receber a Planta Orbital.

[![Planetário, pedestal e estrela de origem](docs/qa/expansao/farol.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/farol.mp4)

![Moinho e prensa em funcionamento](docs/qa/expansao/moinho-prensa.jpg)

Expanda o [Computador Quântico](docs/DO_GRAO_AS_ESTRELAS.md#computação-em-paralelo) até quatro canais de produção. Na planta do console, consulte as peças por andar, projete os encaixes no terreno e acompanhe a refrigeração. Se preferir, construa uma [sala criogênica de qualquer formato](docs/DO_GRAO_AS_ESTRELAS.md#sala-criogênica-de-formato-livre) com painéis isolantes, vidro de vácuo opcional, portas herméticas e trocadores de calor. Ao selar, os blocos se fundem em um único multibloco blindado.

[![Calibração e gabinetes em três escalas](docs/qa/expansao/gabinetes.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/gabinetes.mp4)

A [Central da Fábrica](docs/DO_GRAO_AS_ESTRELAS.md#central-da-fábrica) reúne itens, locais, Banco Atômico, energia e pedidos. Abra **Central** no computador. Procure um item com **Ctrl+F** ou siga a rede pelo mapa de cabos.

[![Busca de cobre e saldos dos bancos](docs/qa/expansao/central.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/central.mp4)

Programe o [Pátio de Expedição](docs/DO_GRAO_AS_ESTRELAS.md#pátio-de-expedição) para manter até seis saídas abastecidas. O carro transporta as peças do computador até as linhas de montagem. [Veja a reposição em movimento](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-oficina/oficina/patio.mp4).

Experimente a [bruma do End](docs/DO_GRAO_AS_ESTRELAS.md#a-bruma-do-end). Regule a pressão de um leito de carvão, separe a enderina e vincule uma dose a uma magnetita para voltar à oficina.

[![Coluna de adsorção, curva de eficiência e ampola de enderina](docs/qa/expansao/enderina.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/enderina.mp4)

Construa o [síncrotron](docs/DO_GRAO_AS_ESTRELAS.md#o-síncrotron) em três escalas. Acompanhe as quatro leituras de cada volta e ajuste a fase das cavidades pelo console.

[![Os três anéis, o feixe e a retomada de uma volta](docs/qa/expansao/sincrotron.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/sincrotron.mp4)

Acople a [armadilha de pósitrons](docs/DO_GRAO_AS_ESTRELAS.md#pósitrons-sob-custódia) à traseira do anel. Sustente o campo, examine chips de fase e use o Gravador de Ajustes para replicar uma regulagem em outra máquina.

[![Acoplamento e leitura de pósitrons](docs/qa/expansao/positrons.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/positrons.mp4)

Converta o invólucro do Reator de Núcleo em uma [Central de Fissão](docs/DO_GRAO_AS_ESTRELAS.md#do-calor-à-eletricidade). Observe a turbina através do vidro, varie as temperaturas e acompanhe o consumo de água e a potência.

[![Central de fissão, turbina e circuito de vapor](docs/qa/expansao/fissao.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/fissao.mp4)

Calibre os [painéis orbitais](docs/DO_GRAO_AS_ESTRELAS.md#painéis-para-o-end) individualmente ou em cassetes de oito. A Câmara de Calibração mostra o efeito do alinhamento de dois filtros sobre a luz que chega ao sensor.

[![Painéis em exposição e curva de Malus na câmara](docs/qa/expansao/paineis.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/paineis.mp4)

Erga o [Cérebro de Matriosca no End](docs/DO_GRAO_AS_ESTRELAS.md#cérebro-de-matriosca). Seus três anéis ocupam 31 × 31 × 19 blocos. Acompanhe a energia, o nitrogênio e os quatro nós de cálculo. Isole um setor com redstone durante o serviço e observe a redistribuição.

Para [emprestar processamento ao Computador Quântico](docs/DO_GRAO_AS_ESTRELAS.md#processamento-entre-dimensões), use a Planta Orbital confirmada na Matriosca e depois no Console de Computação da sua oficina, em qualquer dimensão. A aba **Fabricação** mostra quantos trabalhos usam o End. Cada setor disponível permite despachar mais uma tarefa para uma máquina livre ou executar outra montagem de bancada, inclusive com **×16**.

Se uma [linha de fabricação](docs/DO_GRAO_AS_ESTRELAS.md#linha-de-fabricação-sem-rede-me) ficar sem rota completa, procure **Matriosca por etapas** no terminal. O Quantum prepara as peças possíveis com os recursos da oficina. Abasteça o estoque do computador ou os barris QI para continuar o mesmo pedido. A taxa indicada vale por operação.

Para assar, conecte uma fornalha comum, uma fornalha sem melhorias do Iron Furnaces ou a **Powered Furnace** básica do Energized Power. O Quantum busca carvão mineral ou vegetal no estoque. Para endurecer o concreto, abasteça o **Fluid Transposer** do Energized Power com água e FE e selecione **Filling**. O Quantum também abastece a **Alloy Furnace**, o **Compressor** e o **Energizer** do Energized Power. Veja a [configuração das máquinas](docs/DO_GRAO_AS_ESTRELAS.md#fornalhas-e-concreto).

**Protótipo visual no End.** Ao concluir a estrutura, procure o portal acima da plataforma superior. Nos primeiros 420 ticks de processamento, sete drones entram no portal. Cada um passa seis ticks em trânsito antes de surgir junto à estrela, onde a frota monta três camadas. A estrela mantém a mesma direção no céu quando o observador se desloca. O efeito usa o tempo de operação salvo do controlador e só fica visível perto da instalação. Os drones são visuais e não transportam itens.

[![Anéis e setores do Cérebro de Matriosca](docs/qa/expansao/matriosca.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/matriosca.mp4)

Use **V** para saltar e **Shift + V** para voltar. O [Bracelete de Fase e o Traje Quântico](docs/DO_GRAO_AS_ESTRELAS.md#do-bracelete-ao-traje-quântico) guardam 32 e 128 cargas. A armadura aprende com a exploração, a mineração e o combate. Prepare até três resgates na Câmara de Recriação e treine o traje nos quatro setores da Matriosca.

Com o traje completo, mire no Console de Computação e use **Shift + B** para vincular. Depois, **B** abre o [Computador Quântico à distância](docs/DO_GRAO_AS_ESTRELAS.md#computador-quântico-no-traje) para retirar itens e pedir fabricação. Outra dimensão exige a Matriosca ligada à câmara. A câmara e a Matriosca mantêm os próprios chunks carregados enquanto estiverem ligadas.

O traje vinculado também [se adapta sozinho](docs/DO_GRAO_AS_ESTRELAS.md#o-traje-se-adapta). Ele gasta oxigênio do computador para respirar na água, nitrogênio contra fogo e lava e para voar, e nanitas para erguer o escudo.

Com as quatro peças equipadas, a malha grafite do Traje Quântico acompanha o corpo do jogador, tanto em braços clássicos quanto finos. O visor e os pulsos têm faixas turquesa. Ao retirar uma peça, a skin original volta a aparecer sob os equipamentos restantes. As nanitas saem das faixas dos pulsos e retornam a elas quando o programa muda ou entra em espera.

[![Traje Quântico e Câmara de Recriação](docs/qa/expansao/traje.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/traje.mp4)

Abasteça a fissão com a [Linha de Microfabricação](docs/DO_GRAO_AS_ESTRELAS.md#linha-de-microfabricação). Troque o material nas duas entradas para fabricar cápsulas de nanitas. O enxame do traje segue veios de minério, intercepta golpes e repara as peças. Use **N** para escolher o modo e **Shift + N** para consultar a reserva.

[![Linha de três pistas, nanitas e barreira em movimento](docs/qa/expansao/nanitas.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/nanitas.mp4)

Separe deutério da água e capte hélio-3 no céu do End em [duas linhas de isótopos](docs/DO_GRAO_AS_ESTRELAS.md#duas-linhas-de-isótopos). Cada cascata tem até três colunas. Experimente a seleção por massa e o efeito do resfriamento no Códice.

[![Cascata de Isótopos na Superfície e no End](docs/qa/expansao/isotopos.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/isotopos.mp4)

Alimente o [Tokamak de Fusão](docs/DO_GRAO_AS_ESTRELAS.md#tokamak-de-fusão) com os dois gases. Projete um anel de 11, 15 ou 19 blocos, mantenha o plasma entre ciclos e distribua até 983.040 FE/t por oito saídas.

[![Plasma no anel de fusão e balanço de energia](docs/qa/expansao/fusao.jpg)](https://raw.githubusercontent.com/geagas-lab/Quantum-mais-melhor/download-ciencia/oficina/fusao.mp4)

## Como começar

A progressão industrial por eras foi encerrada. Hoje você avança ao reunir recursos, montar processos e construir a infraestrutura para sustentá-los. Use o livro de receitas do Minecraft para consultar a fabricação. Desative o filtro de itens fabricáveis para ver também as receitas que ainda precisam de ingredientes. Com JEI instalado, consulte insumos e produtos dos processos de cada máquina.

1. **Faça as primeiras peças.** Com madeira e ferro, fabrique o Martelo Manual e a Bancada de Conformação. Prense lingotes de ferro para fazer chapas. Use ferro para fabricar a engrenagem e o eixo, que também entram na receita da manivela.
2. **Monte uma oficina mecânica.** Use chapas, engrenagem e eixo para fabricar a Serraria Mecânica. Instale a manivela e acione a máquina para obter seis tábuas por tora. Para manter a produção, passe o movimento de uma roda-d’água por eixos alinhados à entrada lateral da serraria. Uma linha de esteiras pode levar toras pela frente e recolher tábuas pela traseira. [Montagem da oficina e controles](docs/ERA1_MECHANICAL.md) · [Padrão de encaixe dos eixos](docs/MECHANICAL_CONNECTION_STANDARD.md).
3. **Estenda a oficina com metalurgia e energia.** No Forno de Ligas a Fole, funda cobre e estanho para fazer bronze. Com engrenagens de bronze, bobina de cobre e componentes eletromecânicos, use uma Serraria Mecânica como parte da receita da Serraria Elétrica. Para começar a gerar FE, fabrique um Dínamo Manual, instale a manivela ou ligue uma roda-d’água ao eixo e leve energia à máquina por cabo de cobre. [Montagem do dínamo](docs/MANUAL_DYNAMO.md).

A **Bússola de Prospecção** ajuda a encontrar reservas naturais em chunks carregados. Fabrique-a com uma bússola vanilla, quatro lingotes de cobre e um ferro bruto. [Prospecção mineral e controles](docs/MINERAL_PROSPECTING.md).

## Estações de engenharia e análise de materiais

Na Era III, o **Analisador de Materiais** (`material_analyzer`) usa filme de difração e pode trabalhar junto ao Banco Atômico. A antiga Bancada de Ensaio Empírico (`empirical_assay_bench`) conserva os dados dos mundos antigos e fica fora do multibloco.

A **Bancada de Engenharia Mecânica** (`scientific_analyzer_tier_1`) e a **Estação de Engenharia Industrial** (`scientific_analyzer`) mantêm os IDs dos antigos Analisadores Científicos. Ambas abrem em **Projetos**. No **Mapa Tecnológico**, explore relações entre máquinas e consulte receitas de bancada ou forno. Em **Materiais**, leia as observações. Em **Documentos**, abra o arquivo científico com estudos, base de conhecimento, receitas e processos e relatórios. A bancada usa o visual do caderno artesanal, com tampo inclinado, diagramas, livros e uma esfera armilar. A estação usa o visual do tablet do Códice e permite testar circuitos compatíveis, inclusive com água e lava na vista 3D. [Guia das estações de engenharia](docs/ENGINEERING_B1.md) · [Modelo editável da bancada](design/research_table_drafting_desk.bbmodel).

A **análise instrumental** fica na **Base de Conhecimento** da Estação de Engenharia Industrial. Para o **piloto de caracterização do quartzo**, abra **Projetos → Documentos → Abrir arquivo científico → Relatório de Pesquisa → Análise de quartzo**. O **MK1** registra um resultado inconclusivo tanto na bancada quanto na estação. O **MK2** identifica o quartzo e o **MK3** registra a fórmula SiO₂ e a estrutura trigonal, com pureza desconhecida. O MK2 e o MK3 usam a Estação de Engenharia Industrial. O MK3 e a exportação do blueprint material exigem **Caracterização Atômica**. A planta industrial documenta uma instalação, enquanto o blueprint material descreve a matéria-prima. [Caracterização e blueprints de materiais](docs/MATERIAL_BLUEPRINTS.md).

## Pesquisa e produção

A fabricação e a operação da oficina seguem as receitas e as condições de cada máquina. Estudos e relatórios compõem um percurso opcional, com evidências, conhecimentos prévios, custos e registros individuais. O Dínamo Manual, por exemplo, registra evidência de geração para o estudo de Indução Eletromagnética quando você o aciona. Os filtros por era ainda aparecem no caderno e no Códice como categorias herdadas. A Bancada de Engenharia Mecânica ainda limita a conclusão de estudos aos que o catálogo classifica como Era I. A Estação de Engenharia Industrial recebe os demais estudos. [Sistema de pesquisa](docs/RESEARCH_SYSTEM.md).

A mecânica, a distribuição elétrica, a química mineral e a caracterização de materiais já têm sistemas jogáveis. Engenharia nuclear e quântica, computação avançada, automação autônoma e tecnologias dimensionais fazem parte do planejamento. [Roadmap de desenvolvimento](ROADMAP.md).

## Sistemas físicos

Os motores físicos compartilhados governam a simulação no servidor.
- **QKS** — Quantum Kinetic System ([arquitetura](docs/KINETIC_ENGINE_ARCHITECTURE.md)): núcleo cinético, solver de rede, sincronização de chunks, renderer nativo e telemetria nos óculos (`bash tools/verify-qks.sh`).
- **QES** — Quantum Electrical System ([arquitetura](docs/ELECTRICAL_ENGINE_ARCHITECTURE.md)): aproximação DC resistiva com circuito de retorno implícito, solver determinístico para fontes/cargas/gargalos, perdas Joule, integração FE e telemetria no [Analisador MK1](docs/ELECTRICAL_NETWORK_ANALYZER.md).
- **QTS** — Quantum Thermal System ([arquitetura](docs/THERMAL_ENGINE_ARCHITECTURE.md)): temperatura vs. energia térmica armazenada (`TU`), capacidade térmica, condução sem overshoot numérico, dissipação passiva/ativa e inércia térmica.
- **Visão Integrada** — [PHYSICS_SYSTEMS_ARCHITECTURE.md](docs/PHYSICS_SYSTEMS_ARCHITECTURE.md): contrato de conservação `PhysicsEnergyContract` (`1 FE = 1 TU` em aquecimento resistivo puro) e integração nos Óculos de Inspeção.

## Biocombustível

A Cuba de Biomassa recebe sementes ou polpa da Serraria Elétrica pelo topo e água pelo lado esquerdo. Ajuste o duto de vidro na saída direita para **Puxar** e leve o líquido ao Gerador a Biocombustível. A saída elétrica do gerador fica à direita e pode alimentar um Acumulador de Chumbo-Ácido por cabo de cobre.

Cada lote usa **1 semente ou polpa e 250 mB de água**. Em 100 ticks de trabalho, a cuba entrega **250 mB de biocombustível e 1 resíduo orgânico**. São aceitas sementes de trigo, beterraba, abóbora e melancia, além de trigo, beterraba, cenoura e batata. O gerador queima 1 mB por tick para produzir 24 FE. Um lote rende 6.000 FE antes das perdas de transporte. A reserva interna de 2.400 FE permite parar de queimar combustível quando não há espaço para outro pulso.

- Clique com a mão vazia para abrir o painel. Em **Monitoramento**, use os espaços de entrada e saída da cuba ou Shift + clique para transferir uma pilha. As demais abas explicam o abastecimento, o diagnóstico e as faces físicas.
- Para retirar itens no mundo, agache-se com a mão vazia e clique no topo para recuperar o ingrediente ou na frente para recolher o resíduo. A entrada de água aceita um balde pela esquerda, olhando a máquina de frente.
- **Pausar** conserva o progresso do lote. A reserva elétrica pode continuar alimentando a rede. **Operar** retoma o trabalho. O agitador e o rotor acompanham a produção, inclusive na prévia do painel.

A **Colheitadeira Mecânica** fecha o ciclo com a Turbina Eólica. O vento gira o braço, a colheita alimenta a cuba e o resíduo volta como adubo. O gerador paga a bomba e o restante vai para o acumulador.

Veja a [montagem e os projetos editáveis da linha](docs/OFICINA_BIOCOMBUSTIVEL.md).

## Serraria Elétrica

A Serraria Elétrica (`electric_sawmill`) alterna entre quatro entradas e possui quatro saídas. Cada tora rende **8 tábuas e 1 polpa de madeira em 40 ticks** e consome **120 FE** (3 FE/t). A reserva armazena 1.200 FE e recebe até 64 FE por tick. A receita usa a Serraria Mecânica, uma engrenagem de bronze, uma bobina de cobre e outros componentes da oficina.

A tora entra pelos roletes de trás, atravessa quatro lâminas e sai pela frente já separada em tábuas. A frente é a área de trabalho e não recebe itens nem cabos. Os outros cinco lados começam fechados e se abrem pela tela ou com a Chave de Configuração. Em mundos antigos eles continuam abertos, e um tubo ou cabo ligado na frente precisa mudar de lado. O painel azul mostra as quatro entradas, as quatro saídas, a energia e o motivo da parada.

O JEI mostra as duas saídas. Um tubo ligado ao topo da Cuba de Biomassa pode retirar só a polpa. Sem retirar nada, 24 toras de carvalho enchem as quatro saídas com 192 tábuas e 24 polpas. Tanto no mundo quanto na simulação da Estação de Engenharia, a serraria para antes de cobrar energia pelo próximo corte.

[Arquitetura, reprodução e evidências](docs/ELECTRIC_SAWMILL.md).

## Operação e diagnóstico de máquinas

### Energia e transporte na oficina

**Energia por tick.** Duas fontes ligadas à mesma prensa entregam, juntas, até 48 FE por tick. Cabos, blocos vizinhos e portas de outros mods usam o mesmo limite por máquina. Entrada e saída têm contadores independentes. Simular uma transferência e cancelá-la devolve o limite reservado. Segure Shift com os óculos para consultar a taxa nominal.

| Equipamento | Entrada em FE/t | Saída em FE/t |
| --- | ---: | ---: |
| Bomba centrífuga, ejetor e trefiladora | 32 | — |
| Bomba sapo | 64 | — |
| Prensa eletromecânica | 48 | — |
| Fundidora de ligas elétrica | 64 | — |
| Dínamo manual | — | 24 |
| Relé de carga | 48 | 48 |

**Exemplo de automação.** Ligue um barril a um tubo em **Puxar** e crie duas saídas de mesmo comprimento para duas prensas. Misture terra e lingotes de cobre no barril. O tubo escolhe os lingotes, deixa a terra na origem e alterna as entregas entre as prensas disponíveis. Se uma encher, a outra continua recebendo. Em cada salto a busca prefere o destino compatível mais próximo e visita até 256 tubos em chunks carregados. As prioridades de entrada e saída sobrevivem ao recarregar o mundo.

**Diagnóstico.** Os óculos distinguem uma saída ausente, um trecho ocupado, um destino incompatível ou cheio e o limite de busca. Confira as faces com a chave de configuração. Um trecho sem saída pode guardar um pacote até a reconexão. Se um destino recusar material em trânsito, a linha tenta devolver o excedente a um inventário de origem em **Puxar**. Quando não há espaço para devolução, o pacote permanece no tubo. Tubos parados repetem a busca a cada cinco ticks.

Para reproduzir os testes de integração, rode `bash tools/verify-connections.sh` e `bash tools/verify-cables.sh` com JDK 25.

Veja [operação de máquinas, orçamento de cabos e análise instrumental](docs/ERA2_STABILIZATION.md), incluindo uso e testes pendentes.

![Fornalha Elétrica em repouso e em funcionamento](docs/images/blocks/electric_furnace.png)

A Fornalha Elétrica é uma caixa de aço com câmara de tijolo refratário. As três resistências acendem atrás do vidro enquanto ela aquece ou processa um item. O brilho indica atividade, sem medir o calor residual. A frente mostra a câmara e não recebe itens nem cabos. Os outros cinco lados começam fechados. Abra um lado na aba de conexões ou com um clique da Chave de Configuração, e o contato de cobre aparece nele. Máquinas de mundos antigos continuam com os lados que já estavam abertos, menos a frente.

Na Fornalha Elétrica, instale uma bobina de cobre ou constantan e alimente a máquina para comparar resistência, tensão nos terminais, corrente e potência. Na Estação de Engenharia Industrial, o arquivo científico exibe as propriedades dos materiais analisados. Veja [propriedades, unidades e montagem do circuito](docs/MATERIAL_PROPERTIES_C1_C2.md).
O painel da Fornalha é uma planta técnica azul com entrada, bobina, saída, progresso, temperatura e reserva de energia. Quando a máquina para, ele mostra o motivo. As abas laterais abrem as conexões, as leituras da bobina e do calor e o Códice. Em conexões, a máquina aparece em 3D com os vizinhos transparentes. Arraste para girar e clique em um lado para mudar entrada ou saída. Um clique na seta abre as receitas no JEI.


O Códice, o caderno de pesquisas, os nomes e as descrições dos itens e os relatórios acompanham o idioma do Minecraft, em português (`pt_br`) e inglês (`en_us`). As traduções ficam em `assets/quantumindustries/lang/`. Para verificar a troca de idioma em um servidor isolado, use `bash tools/verify-localization.sh`.

## 🖼️ Galeria Visual de Itens e Equipamentos

O Quantum Industries conta com um catálogo visual completo com ilustrações em pixel art de alta definição e modelos dos componentes e máquinas industriais.

> 👉 **[Consulte o Catálogo Completo com Todos os Itens e Máquinas Detalhados (docs/ITEMS.md)](docs/ITEMS.md)**

### Destaques do catálogo

| Instrumentos Científicos | Metalurgia & Conformação | Oficina & Transmissão | Geração & Eletricidade | Hidráulica & Fluidos |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/images/items/magnifying_glass.png" width="48" height="48" /><br><sub>**Lupa de Vidro**</sub> | <img src="docs/images/items/manual_hammer.png" width="48" height="48" /><br><sub>**Martelo Manual**</sub> | <img src="docs/images/blocks/mechanical_sawmill.png" width="48" height="48" /><br><sub>**Serraria Mecânica**</sub> | <img src="docs/images/blocks/manual_dynamo.png" width="48" height="48" /><br><sub>**Dínamo Manual**</sub> | <img src="docs/images/blocks/settling_vat.png" width="48" height="48" /><br><sub>**Cuba Decantação**</sub> |
| <img src="docs/images/items/assay_flask.png" width="48" height="48" /><br><sub>**Frasco de Ensaio**</sub> | <img src="docs/images/items/iron_sheet.png" width="48" height="48" /><br><sub>**Chapa de Ferro**</sub> | <img src="docs/images/blocks/primitive_water_wheel.png" width="48" height="48" /><br><sub>**Roda-d'Água**</sub> | <img src="docs/images/blocks/galvanic_accumulator.png" width="48" height="48" /><br><sub>**Pilha de Volta**</sub> | <img src="docs/images/blocks/peristaltic_pump.png" width="48" height="48" /><br><sub>**Bomba Centrífuga**</sub> |
| <img src="docs/images/items/flame_test_kit.png" width="48" height="48" /><br><sub>**Kit de Chama**</sub> | <img src="docs/images/items/copper_coil.png" width="48" height="48" /><br><sub>**Bobina de Cobre**</sub> | <img src="docs/images/blocks/forming_bench.png" width="48" height="48" /><br><sub>**Bancada Conformação**</sub> | <img src="docs/images/blocks/electromechanical_press.png" width="48" height="48" /><br><sub>**Prensa (FE)**</sub> | <img src="docs/images/items/galvanic_electrolyte.png" width="48" height="48" /><br><sub>**Eletrólito**</sub> |
| <img src="docs/images/items/energy_inspection_goggles.png" width="48" height="48" /><br><sub>**Óculos Inspeção**</sub> | <img src="docs/images/items/primitive_mechanical_core.png" width="48" height="48" /><br><sub>**Núcleo Mecânico**</sub> | <img src="docs/images/items/mechanical_shaft.png" width="48" height="48" /><br><sub>**Eixo de Transmissão**</sub> | <img src="docs/images/blocks/wire_drawing_bench.png" width="48" height="48" /><br><sub>**Trefiladora**</sub> | <img src="docs/images/items/pigment_sediment.png" width="48" height="48" /><br><sub>**Sedimento**</sub> |

---

## Oficina, metalurgia e processamento

Coloque o volante de inércia na segunda camada, com um bloco livre abaixo para o suporte alcançar o piso. O eixo fica na mesma camada do volante e sua ponta de 4×4 entra no rebaixo do cubo.

Com JEI instalado, os processos da serraria, britador, fornos de ligas, bancada de conformação, prensa elétrica, trefiladora, braseiro, cuba de decantação e moedor manual aparecem em categorias próprias. Para executar os processos, alimente cada máquina conforme a montagem pede, com combustível, acionamento manual, movimento ou energia elétrica.

A lâmina da Serraria Mecânica segue a rotação do QKS e o avanço da madeira acompanha o progresso do corte. Os Óculos de Inspeção mostram o estado das máquinas e das redes conectadas.

### Fundição de ligas

O Forno a Fole exibe os ingredientes no cadinho e a liga pronta no molde. O fole lateral acompanha os acionamentos aceitos pelo servidor, e as brasas acompanham o calor interno.

- **Forno de Ligas a Fole (`bellows_alloy_kiln`):** fabricado com fogueira vanilla, tijolos, terracota, chapa, pedra lisa e fornalha. Produz bronze (3 cobre + 1 estanho → 4), latão (3 cobre + 1 zinco → 4), invar (2 ferro + 1 níquel → 3), electrum (1 ouro + 1 prata → 2), constantan (1 cobre + 1 níquel → 2) e aço (1 ferro + 2 carvão ou grafite → 1). Usa carvão/carvão vegetal e Fole Manual. Ligas complexas exigem calor relativo 160 (aço 240), o dobro do tempo elétrico e maior consumo durante a fusão. O britador pode ser fabricado somente com componentes mecânicos e vanilla.
- **Fundidora de Ligas Elétrica (`electric_alloy_smelter`):** opera com energia elétrica (capacidade de 1.200 FE) e trabalha com bronze, latão e ligas como **Invar** (`2 Ferro + 1 Níquel → 3 Invar`), **Electrum** (`1 Ouro + 1 Prata → 2 Electrum`), **Constantan** (`1 Cobre + 1 Níquel → 2 Constantan`) e **Aço** (`1 Ferro + 2 Pós de Grafite ou Carvões → 1 Aço`). A frente é aberta: os dois metais caem no cadinho de grafite, o banho acende enquanto a máquina trabalha e a liga pronta espera na frente dele. Como na Fornalha Elétrica, a frente não recebe conexões e os outros cinco lados começam fechados.
- **Prensa Eletromecânica (`electromechanical_press`):** a bobina de cobre empurra o pistão, que achata o lingote na bigorna da frente aberta. A chapa pronta fica ali até ser retirada. A frente é a área de trabalho e não recebe itens nem cabos. Os outros cinco lados começam fechados e se abrem pela tela ou com a Chave de Configuração. O painel azul mostra a energia, o progresso e o produto, e escreve por que a máquina parou.
- **Chapas de Novos Metais e Ligas:** Chumbo, Estanho, Zinco e todas as seis ligas podem ser prensados em chapas na Bancada de Conformação Manual ou na Prensa Eletromecânica, com suporte a Common Tags (`#c:ingots/*`, `#c:nuggets/*`, `#c:plates/*`). Tanto o Forno a Fole quanto a Fundidora Elétrica aceitam **Lingotes** ou **Pós Minerais Purificados (`*_dust`)**.

### Beneficiamento Mineral 2× e Britador de Mandíbulas (`jaw_crusher`)

O britador usa o **A compacto (1×1×1)** em novas colocações. Posicione o hopper diretamente acima da cuba. A saída aceita extração pela frente da calha ou por um hopper abaixo dela. Clique com matéria prima para inserir e agache com a mão vazia para recolher. Britadores já instalados, incluindo o B de teste, mantêm a montagem e o inventário ao carregar o mundo.

- O **Britador de Mandíbulas** processa cada receita com **três giros da manivela** ou com **torque do QKS**. No compacto A, ligue um eixo horizontal à esquerda de quem olha a calha. Quando há material e espaço na saída, o britador solicita **6 UM** e avança de acordo com o trabalho mecânico entregue.
- **Duplicação de Minérios (1 Bruto → 2 Pós):** tritura `raw_copper`, `raw_iron`, `raw_gold`, `raw_tin`, `raw_zinc`, `raw_lead`, `raw_nickel` e `raw_silver` em **2× Pós Purificados (`*_dust`)**. Cada pó pode ser fundido 1:1 em lingote na fornalha/alto-forno ou usado diretamente nos fornos de liga.
- **Moagem Mecanizada, Polpa Celulósica e Carvão:** também mói **1 Trigo → 2 Farinhas** (dobrando o rendimento do Moedor Manual), processa toras/tábuas/bambu em **Polpa de Madeira (`wood_pulp`)** para fabricação industrial de **Papel** (na Bancada de Conformação ou Prensa Eletromecânica) e tritura **Carvão ou Carvão Vegetal → Pó de Grafite (`graphite_dust`)** (também suportado no Moedor Manual), permitindo produzir **Corante Preto** industrialmente além de Tijolos Refratários. Carne Podre também pode ser curtida em **Couro** (`leather_from_tanning`), e receitas fundamentais/custos de pesquisa aceitam qualquer variante via tags (`#minecraft:planks`, `#minecraft:logs`, `#minecraft:stone_crafting_materials`, `#minecraft:coals`).

### Química Mineral Aplicada (Fluorita, Halita, Grafite e Apatita)

A cuba, o forno e as receitas de química mineral dão usos distintos aos minerais não metálicos do mod.

- **Sal Gema / Halita (`salt_rock`) → Ácido Clorídrico Diluído (abstração de gameplay) (`hydrochloric_acid`):** processado na **Cuba de Decantação** com 1.000 mB de água e frasco de vidro, gerando um reagente engarrafado e sedimento mineral. Essa receita é uma abstração de gameplay; dissolver halita em água não produz HCl.
- **Fluorita (`fluorite_gem`) como Fluxo Metalúrgico:** no Forno a Fole, uma unidade opcional reduz em 40 o limiar de calor relativo de um lote complexo, sem adicionar combustível nem calor. O Braseiro usa fontes térmicas externas e não consome fluorita.
- **Grafite (`graphite_dust`) → Tijolo Refratário (`refractory_brick`):** usado na construção da Fundidora de Ligas Elétrica e como núcleo isolante da **Bobina Térmica de Constantan**.
- **Apatita (`apatite_gem`) + Enxofre (`sulfur_dust`) → Fertilizante Fosfatado (`phosphate_fertilizer`):** fertilizante químico de alta eficiência que acelera o crescimento de plantações ao clicar com o botão direito.

### Moagem manual e panificação

O Pão Rústico é uma alternativa ao pão da receita vanilla.

- **Moedor Manual de Grãos** usa madeira, pedra e ferro para a fabricação. Coloque trigo com clique direito; com a mão vazia clique para girar **quatro vezes** (intervalo mínimo de seis ticks). Segure a manivela do mod para girar da mesma forma; agache e clique sem item para retirar a farinha ou recuperar trigo ainda não moído. A máquina tem slots internos de entrada/saída persistentes e devolve os conteúdos ao ser quebrada.
- **Rendimento**: 1 trigo → 1 farinha; 2 farinhas + 1 balde de água → 1 massa (o balde deve retornar pelo comportamento vanilla de crafting); 1 massa assada na fornalha → 1 **Pão Rústico**.
- **Benefício**: 2 trigos por pão, em vez dos 3 da receita vanilla, mantendo **5 pontos de fome e saturação vanilla-equivalente**. O custo extra é a moagem, a água e o combustível do forno.
- **Sprites provisórios**: o moedor usa geometria voxel em madeira/pedra/ferro; os ícones de farinha, massa e pão referenciam texturas vanilla até os sprites finais em 32×32.
- **Pendente antes do merge**: validação de compilação, interação no cliente, balde retornado pela receita, drops, saves e multiplayer. Fermento e pão de alta saturação serão uma próxima expansão.

Os canos e tubos são finos, com quatro trilhos de metal e vidro entre eles. O vidro mostra o conteúdo real: líquido, lava, vapor ou o item em trânsito. O **Transportador de Líquidos de Cobre** e o **Tubo Fechado Temperado** usam chapa no lugar do vidro e não mostram o conteúdo.

### Distribuição elétrica

Barramentos de Cobre Nu e Conduítes Isolados levam FE do dínamo e do acumulador até consumidores carregados por rede. O barramento admite até 32 FE/t e dissipa 1 FE por quatro segmentos nus no trajeto; o conduíte admite 64 FE/t, sem perda. A rede percorre somente chunks carregados, não cria FE e informa o fluxo nos Óculos de Inspeção. Os barramentos nus sob carga podem dar choque leve em entidades sem botas.

Ambos conectam-se a cabos e máquinas adjacentes nas seis direções, inclusive diretamente acima e abaixo. O miolo dos cabos acende em verde enquanto passa energia e apaga um segundo depois. O brilho não indica o sentido do fluxo. Modelo e hitbox acompanham cada conexão; vizinhos diagonais não se conectam. As conexões dos cabos salvos são recalculadas ao carregar. Verificação em servidor isolado: `bash tools/verify-cables.sh`.

O **Dínamo** aceita manivela ou movimento da roda-d'água pelo Eixo de Transmissão Mecânica. Retire a manivela com Shift + botão direito e conecte o eixo ao encaixe lateral. Com acionamento pela rede mecânica, o dínamo solicita **6 UM** e gera até **1,5 FE/t**, conforme a rotação e o trabalho recebido. A porta elétrica fica no lado oposto e alimenta cabos ou máquinas adjacentes. Eixo desconectado, água sem movimento ou sobrecarga interrompem a geração. O bloco mantém o ID `manual_dynamo` e a capacidade de 240 FE.

### Trefiladora de bancada

O [modelo editável](design/mechanical/wire_drawing_bench.bbmodel) separa o chassi, a matriz, os dois carretéis e o fio. O metal real da máquina fica enrolado: o carretel de entrada esvazia enquanto o de saída enche, e os dois giram durante o ciclo. A frente não recebe itens nem cabos. Os outros cinco lados começam fechados e se abrem pela tela ou com a Chave de Configuração. A manivela mantém o comportamento manual original.

Uma chapa de **cobre, ouro, electrum ou constantan** rende 4 fios do respectivo metal (`copper_wire`, `gold_wire`, `electrum_wire`, `constantan_wire`). O equipamento funciona manualmente com a Manivela na mão ou alimentado por FE, consumindo 60 FE por operação automatizada. Fios de Constantan e Tijolos Refratários permitem fabricar a **Bobina Térmica de Constantan (`constantan_coil`)**, utilizada no aquecimento resistivo da Fundidora de Ligas Elétrica.

### Recozimento térmico

A Forja de Recozimento utiliza uma fonte térmica válida abaixo do bloco e recebe um lingote de **ferro, cobre, bronze, latão ou aço**, e utiliza o Fole Manual para sustentar o calor. Após 60 ticks quentes, o material fica trabalhável por um prazo definido pela estabilidade térmica do material (`heated_*_ingot`). Cobre permanece quente por 460 ticks, ferro por 540 e aço por 580. Se ainda quente, a Bancada de Conformação produz chapa com um golpe e a Prensa completa o ciclo em 10 ticks (30 FE), mantendo o rendimento de 1 chapa/lingote. O calor não cria itens nem energia elétrica.

### Instrumentação elétrica

- **Analisador de Rede Elétrica MK1 (`electrical_network_analyzer`):** coloque em uma face de um cabo e abra o painel com clique direito. Instrumento passivo, sem buffer, limitado a 16 blocos e 128 nós conectados carregados. Mostra injeção/entrega FE/t, perdas, reserva real dos equipamentos, histórico de 60 segundos de simulação, mapa XZ e seis maiores picos de utilização dos cabos. Escopos incompletos são sinalizados; os fluxos medidos são transferências da rede de cabos, não produção/consumo interno de cada máquina. Veja [telemetria elétrica](docs/ELECTRICAL_NETWORK_ANALYZER.md).

Com o **Acumulador de Chumbo-Ácido**, acompanhe a reserva pela barra verde da frente, que sobe com a carga. No meio da escala há 25.000 dos 50.000 FE.

O **Transdutor Piezoelétrico** transforma impactos discretos em pulsos de 40 FE, com intervalo mínimo por entidade e proteção contra geração AFK imóvel. Ele mantém um buffer interno de 200 FE e pode carregar máquinas adjacentes ou pelos cabos. O contato inicial e o deslocamento real dos pés sobre a placa são detectados no servidor, inclusive quando a velocidade informada pelo jogador é zero. Uma entidade parada não gera pulsos repetidos; a saída total por placa é limitada a 40 FE/t. A placa desce e volta quando o circuito aceita um pulso.

O **Relé de Carga** acompanha pilhas voltaicas e acumuladores de chumbo-ácido diretamente adjacentes. Se qualquer bateria estiver abaixo de 10%, ele interrompe o fornecimento a máquinas e portas externas. Se alguma atingir 80% ou mais, emite sinal de redstone de intensidade 15. O relé armazena até 96 FE para encaminhamento, sem geração própria. A ponte sobe durante o corte e a bandeirola vermelha indica o sinal de redstone. Com duas baterias, os dois avisos podem aparecer juntos.

### Pneumática, hidráulica e decantação

Coloque o ejetor apontado do baú/fornalha/prensa para um tubo; sopre com **Fole Manual** ou use **Manivela** (1 item, Shift = até 1 pilha) ou forneça **10 FE por pulso** (modo automático com 1 item). Os tubos guardam pacotes individuais por segmento e exibem os itens viajando dentro do vidro. Os tubos descarregam em baús, fornalhas ou na entrada da prensa. Um classificador pode encaminhar itens em linha reta ou para a direita, com peneira alternável por clique com barras de ferro; as categorias são discretas (pós vs lingotes), não densidade contínua. Os modelos 3D são protótipos voxel com texturas vanilla e podem ser refinados no Blockbench.

A rede transporta fluidos pela API NeoForge 26.1 `ResourceHandler<FluidResource>` sem usar `IFluidHandler` legado. Os dutos (250 mB de volume interno) escoam lateralmente/para baixo. A **Bomba Centrífuga** transfere até **50 mB/t** usando **1 FE por tick** ou uma manivela manual e pressuriza os trechos seguintes para vencer desníveis. Ela prioriza a sucção traseira e pode captar pela face inferior (fonte renovável 2×2, duto ou reservatório). Ela ocupa dois blocos: o caracol, com o anel azul da sucção atrás e o anel de cobre da descarga em cima, e o motor, que recebe o cabo. A ventoinha do motor gira em função do volume entregue. Quando o destino enche, a ventoinha e o consumo de FE param. Bombas de mundos antigos continuam com um bloco só e ainda descarregam pela frente se não houver nada em cima. A **Bomba Sapo** é o passo seguinte: fica dentro da água, com pelo menos duas fontes ao lado, dispensa o duto de sucção e envia até **200 mB/t** por **4 FE por tick**. A linha ligada a ela leva essa mesma vazão.

Nos dutos de vidro, o movimento do líquido acompanha as transferências na sucção e na descarga. Uma face em **Puxar** exposta ao ar interrompe a sucção. Ao fechar essa boca com a chave, a bomba volta a transferir líquido depois da escorva.

Para transportar lava, use um **Tubo Fechado Temperado** ou um **Tubo de Vidro Temperado**. As receitas revestem cada variante com dois tijolos refratários.

A cuba tem 8.000 mB de capacidade. Com **1.000 mB de água + 1 pó de enxofre (ou lápis-lazúli) + 1 frasco de vidro**, após decantação controlada produz **1 Concentrado de Eletrólito Galvânico** (reagente engarrafado usado na fabricação do Acumulador de Chumbo-Ácido) e **1 Sedimento de Pigmento**. Com **Sal Gema (`salt_rock`)**, produz **1 Ácido Clorídrico Diluído (`hydrochloric_acid`)** e **1 Sedimento de Pigmento**, por uma abstração de gameplay, não uma reação química real.

## Serraria automática e reserva elétrica nos óculos

A Serraria Mecânica recebe toras e entrega tábuas pelos tubos de itens. Um tubo com a ponta voltada à máquina em **Empurrar** alimenta a entrada. Outro em **Puxar** recolhe apenas os produtos. A inserção aceita toras compatíveis enquanto há espaço no estoque.

Os óculos mostram no máximo duas linhas por máquina. Na serraria, elas trazem o
corte com o progresso e o estoque de toras e tábuas. **Shift** acrescenta ao mesmo
cartão a situação dos tubos, a rotação e a carga.
Nos cabos, a leitura rápida traz o **fluxo sobre o limite** e o modo da ponta sob a
mira. Shift acrescenta a perda e a **reserva dos equipamentos conectados** no trecho
inspecionado. Cabos não armazenam FE; fluxo não é exibido como carga de bateria.
[Funcionamento e testes](docs/SAWMILL_LOGISTICS.md).

## Visualização hidráulica dos óculos

Mire a roda-d'água com os Óculos de Inspeção e segure **Shift**: setas azuis
mostram o fluxo real; setas duplas verdes/vermelhas indicam torque favorável ou
contrário à rotação. Em repouso, âmbar identifica a referência positiva do eixo.
O cartão mostra as parcelas positivas e negativas da água no eixo, com a rotação,
a carga e o torque da rede em unidades QKS. Funciona nas rodas
1×1, 3×3 e 5×5. O capítulo opcional **Como a Água Movimenta as Rodas** usa a
pesquisa hidráulica existente. [Arquitetura, limites e QA](docs/HYDRAULIC_INSPECTION.md).

## Interfaces de processamento

Abra a **Fundidora de Ligas Elétrica** com botão direito para acessar as duas
entradas, saída e inventário. O painel é uma planta técnica azul, como o da
Fornalha, e mostra a reserva de energia, o progresso e a liga que os dois metais
formam. Quando falta metal, ele escreve quanto há e quanto a receita pede. Se a
máquina para, o motivo aparece ao lado do inventário. As abas laterais abrem as
conexões em 3D, os números da receita e o Códice. Entradas, saída e progresso
pertencem à máquina e ficam guardados ao fechar a interface.

O **Britador de Mandíbulas** tem uma tela própria, com uma entrada, saída,
mandíbulas ilustradas, progresso e nome do material em britagem. O botão
**Acionar manivela** usa a manivela presente no inventário, respeitando o intervalo entre giros. O acionamento com a ferramenta na mão
também continua disponível. Shift + clique transfere itens entre os slots e
o inventário, e o servidor valida os ingredientes e as permissões de interação.

## Chave de Configuração e pontas dos tubos

A **Chave de Configuração** aparece no caderno e na aba criativa. A receita usa dois lingotes de ferro nos cantos
superiores, uma engrenagem de ferro no centro e um graveto abaixo dela.

Clique na ponta de um tubo de itens, duto de cobre/vidro ou cabo elétrico para
alternar **Entrada e saída → Puxar → Empurrar → Nenhum**. Os modos são relativos ao segmento
selecionado: Puxar é entrada e Empurrar é saída. Cada uma das seis direções
tem configuração própria. **Shift + clique** seleciona **Entrada e saída**, o padrão
dos tubos novos e dos saves anteriores. Nenhum bloqueia a passagem nessa ponta.
Nos cabos elétricos, Entrada e saída permite que uma bateria receba energia e
depois alimente consumidores usando a mesma conexão.

Tubos de itens em Puxar retiram um item por vez de inventários e saídas de
máquinas adjacentes; as pontas de saída encaminham o pacote até o destino.
Ao alimentar uma Fundidora Elétrica, o tubo percorre os slots do inventário de
origem e pula materiais que a máquina não aceita no momento (por exemplo, cobre
cheio antes do estanho). Cada metal ocupa apenas uma entrada da fundidora,
tanto pela interface quanto por automação. Pacotes excedentes já em trânsito
podem voltar ao inventário de origem pela conexão de extração, sem descarte;
se não houver espaço, permanecem no tubo. A busca respeita as conexões e limita-se
a 256 estados por tentativa, sem carregar chunks.
Dutos em Puxar recebem fluidos dos reservatórios adjacentes e Empurrar dirige
a saída. Trechos ascendentes continuam usando pressão da bomba. Nos cabos,
Puxar recebe FE da fonte e Empurrar libera FE para o destino, com os limites
e perdas do tipo de cabo. Configurações e conteúdo ficam salvos ao reiniciar.

Equipe os **Óculos de Inspeção Energética** e mire na ponta desejada. O painel
mostra a direção e o modo da mesma ponta que a chave seleciona, além da leitura
de energia ou fluido do segmento. Os quatro estados são traduzidos em PT-BR
e EN-US. Testes dedicados: `bash tools/verify-connections.sh`, em dois
carregamentos de um mundo isolado, incluindo conservação, bloqueios e retomada.

Cada componente tem sua documentação no [índice de componentes](docs/design/README.md).

## Descobertas, estudos e relatórios

- **Descoberta** é uma observação obtida por análise ou experimento. O perfil guarda a evidência para consultas e estudos posteriores.
- **Pesquisa** é um estudo individual que pode pedir descobertas, estudos anteriores, evidências de operação e materiais.
- **Relatório de pesquisa** compartilha um estudo concluído. Em **Documentos**, abra o arquivo e entre em **Relatório de Pesquisa**. Deposite corante preto, pena e papel, selecione um estudo concluído e clique em **Escrever relatório**. A escrita consome uma unidade de cada insumo. Os insumos restantes ficam no bloco. Quem recebe o relatório pode usá-lo com o botão direito se já tiver os estudos anteriores e as evidências exigidas.

As fichas de observação existentes compartilham as descobertas do ensaio empírico legado. [Registros e compatibilidade](docs/RESEARCH_SYSTEM.md).

O compartilhamento de máquinas e instalações em multiplayer preserva o conhecimento individual e os registros existentes nos saves. [Sistema de pesquisa](docs/RESEARCH_SYSTEM.md) · [Regras científicas e compatibilidade](docs/SCIENTIFIC_RESEARCH.md).

### Comandos administrativos

Com permissão de operador, o jogador pode usar
`/quantum:desbloquear_pesquisas` para liberar as pesquisas e
`/quantum:clear_conhecimento` para limpar o próprio progresso de pesquisa.
O desbloqueio administrativo
concede as pesquisas diretamente. A limpeza de pesquisas mantém as descobertas
experimentais registradas no perfil do jogador.

## Dimensões e energia

Para testes em modo Criativo, procure **Fonte Criativa de Energia** no inventário ou use `/give @s quantumindustries:creative_energy_source`. Coloque-a ao lado de uma máquina ou ligue-a por cabos. A fonte fornece até 256 FE/t sem se esgotar e respeita a vazão dos cabos e das máquinas.

Overworld, Nether, End e futuras dimensões poderão apresentar recursos e fenômenos diferentes. A ideia é que máquinas de análise e coleta reconheçam o ambiente em que operam, em vez de tratar toda atmosfera, fluido ou fonte de energia como equivalente.

Tecnologias dimensionais — como extração de energia de End Crystals sem consumi-los — são conceitos de gameplay ficcional e deverão ser equilibradas como sistemas próprios do mod.

## Tecnologia e desenvolvimento

- **Minecraft:** 26.1.2.
- **Loader:** NeoForge 26.1.2.125.
- **Linguagem:** Java 25.
- **Build:** Gradle Wrapper 9.2.1.
- **Ambiente de desenvolvimento:** VS Code e Gradle.
- **Repositório:** [Vizinho-hn/Quantum-Industries](https://github.com/Vizinho-hn/Quantum-Industries).

As versões usadas pelo projeto estão fixadas em `gradle.properties`, `build.gradle` e no Gradle Wrapper.

## Documentação

- [Roadmap](ROADMAP.md)
- [Mapa de progressão industrial](docs/atlas-industrial/index.html)
- [Roteiro industrial detalhado](docs/atlas-industrial/ROTEIRO.md)
- [Contribuição e fluxo Git](CONTRIBUTING.md)
- [Arquitetura inicial](docs/ARCHITECTURE.md)
- [Sistema de pesquisa](docs/RESEARCH_SYSTEM.md)
- [Caracterização e blueprints de materiais](docs/MATERIAL_BLUEPRINTS.md)
- [Referência da bancada empírica legada](docs/design/bancada-de-ensaio/README.md)

## Como rodar o projeto

Em Linux sem interface gráfica, use `./tools/quantum-headless.sh` com JDK 25 e Python 3. O [guia do ambiente headless](.agents/skills/quantum-neoforge/references/linux-headless.md) explica como ativar o terminal e executar os testes separadamente.

```bash
# Clonar e entrar
git clone https://github.com/Vizinho-hn/Quantum-Industries.git
cd Quantum-Industries

# Compilar (baixa dependências na primeira vez)
./gradlew build

# Abrir o jogo no Linux
./Jogar.sh

# Cliente de desenvolvimento via Gradle
./gradlew runClient

# Rodar servidor de desenvolvimento
./gradlew runServer
```

**Nota sobre `runClient` com o harness QUI (`tests/qui-preview.init.gradle`):** o cliente de desenvolvimento pode encerrar com código de saída `1` após o desligamento limpo da janela do jogo. Isso é um artefato do harness de capturas (`QuiCapture`) e **não indica erro no mod** — `./gradlew build` segue verde, `capture-complete.txt` é gravado antes do encerramento e as screenshots em `docs/qa/qui/` são produzidas normalmente.

**Verificadores aplicáveis ao Gerador Térmico:**
- `./gradlew verifyThermalGeneratorModel` — confere 50 elementos, 300 faces com UVs válidas (0–16), atlas 64×64, 8 variantes de blockstate, modelo de item e paridade das traduções PT-BR/EN-US.
- `./gradlew verifyThermalSystem` — valida modos, calor residual, tanque de 4.000 mB, eficiência ≤100%, devolução de baldes, persistência e servidor autoritativo.
- Ambos estão incluídos na task `check` (executada por `./gradlew build`).

**Requisitos:** JDK 25 e internet para baixar dependências Gradle/NeoForge na primeira execução.

## Quantum Kinetic System

O QKS reúne núcleo de dinâmica angular, solver por componente, sincronização de chunks,
transmissões por engrenagens 8:16/16:8, volante de ferro, polias/correias e rodas-d'água
1×1/3×3/5×5. O renderer nativo preserva a geometria existente. Os Óculos de Inspeção
mostram rotação, carga e motivo de parada. Com Shift, eixos e engrenagens mostram também
torque, inércia, potência e razão. Os valores vêm do servidor;
os capítulos de física do Códice são opcionais e não bloqueiam pesquisas.

A suíte `bash tools/verify-qks.sh` usa duas inicializações de servidor dedicado para
verificar física, produção, transmissões, persistência e isolamento de classes cliente.
A aceitação dedicada do PR 3 passou nas fases write/read, incluindo persistência após
reinício completo (`read assertions=30`) e isolamento de classes nas duas JVMs.
O preview cliente verificou o HUD normal, os diagnósticos com Shift e a paginação do
Códice com telemetria recebida do servidor. Consulte [evidências e limites da verificação](docs/KINETIC_ENGINE_ARCHITECTURE.md).

## Como verificar

O CI executa a migração de pesquisas com `./gradlew verifyLegacyResearch`, usando
as dependências do Minecraft/NeoForge configuradas no projeto.

```bash
# Contratos e recursos
python3 -m unittest discover -s tests -v

# Integração da Bancada de Ensaio em um mundo isolado
./tools/verify-assay.sh

# Integração de receitas, relatórios, comandos e dínamo
./gradlew --init-script tests/dynamo.init.gradle runServer

# Compilação normal
./gradlew build

# Preview automatizado da interface (Linux com Xvfb e cache Gradle preenchido)
./tools/preview-assay.sh
```

O preview usa um mundo separado em `build/assay-preview` e captura oito estados
da interface e dos itens exibidos na bancada. O limite de 30 FPS e as distâncias reduzidas pertencem a esse
procedimento de verificação. Para jogar manualmente, use `./gradlew runClient`.
As classes de verificação e preview ficam fora do JAR normal. Para preparar o
servidor de teste do dínamo, consulte [Dínamo Manual V1](docs/MANUAL_DYNAMO.md).

## Créditos e integrações externas

Agradecemos a mezz (JEI), Rivalzin (Better Search), Snownee (Jade), Xeonz (Zoomly), à equipe GeckoLib e à equipe NeoForged, além de seus colaboradores. Consulte [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) para autoria, licenças e links oficiais.

O Better Search 1.6.4 é carregado automaticamente no `runClient` de desenvolvimento, sem exigir instalação no servidor ou incluir o mod no nosso JAR. Configure português e inglês no menu do Better Search (Alt + O) para pesquisar nos dois idiomas, inclusive no JEI. Em instalações normais, instale o [Better Search](https://modrinth.com/mod/bettersearch) separadamente se desejar. Para executar o cliente de desenvolvimento sem ele, use `./gradlew runClient -PdisableBetterSearch` (Windows: `.\\gradlew.bat runClient -PdisableBetterSearch`). GeckoLib e NeoForge continuam obrigatórios.

## Licença

**Todos os direitos reservados (© 2026 Hian e Guilherme).** A concepção e a idealização do Quantum Industries são atribuídas a Hian e Guilherme. O acesso público ao repositório não concede licença para copiar, modificar, redistribuir ou explorar os conteúdos originais do projeto. Consulte o arquivo [LICENSE](LICENSE) para os termos completos, respeitados os direitos e licenças de terceiros.

## Abrir o jogo pelo atalho

- **Linux:** abra **Quantum Industries** no menu de aplicativos ou use o atalho
  na área de trabalho deste computador. No terminal, execute `./Jogar.sh`.
- **Windows:** dê dois cliques em `Jogar.bat` na raiz do repositório. O
  `Jogar.exe` existente também continua disponível.

É necessário ter JDK 25. O lançador usa o Gradle Wrapper e abre o cliente normal,
sem entrar no mundo de preview, automatizar cliques ou impor limite de FPS.
Na primeira execução, o Gradle pode baixar dependências. No Linux, o script usa
`/mnt/dados/cache/quantum-gradle` quando esse volume existe e evita abrir outra
instância do cliente do projeto. `./Jogar.sh --check` verifica os pré-requisitos
sem abrir o Minecraft. Feche e reabra o jogo para carregar alterações no código.


### Interruptor Elétrico Industrial e armazenamento elétrico

O `industrial_circuit_switch` utiliza a rede de cabos existente, sem buffer de FE, com dois terminais horizontais e limite de 64 FE por tick. Clique com a mão vazia para abrir/fechar; Shift + clique alterna entre controle manual e redstone (sinal fecha o circuito). A chave gira o eixo horizontal. Rotas alternativas de cabos continuam independentes. A Pilha de Volta sai da fabricação com 5.000 FE e fornece até 4 FE/t pelo terminal inferior. Use Shift + botão direito com a pilha na mão para carregar itens com suporte a energia no inventário. A pilha esgotada volta à carga completa na bancada de trabalho com uma chapa de zinco e eletrólito galvânico. O Acumulador Chumbo-Ácido armazena 50.000 FE e tem limites agregados de carga e descarga de 256 FE/t.


### Caixa de Transmissão Compacta

`compact_gearbox` conecta dois eixos perpendiculares (quatro faces) em relação de módulo 1:1. O eixo indicado na colocação/chave é o eixo excluído; os outros dois são ligados por engrenagens cônicas internas. O QKS mantém um único rotor, com inversão de sinal entre eixos, inércia própria e eficiência de porta de 98% (aproximadamente 96% em uma passagem entre duas portas). Não fornece UM nem FE. A carcaça aberta ocupa o bloco inteiro e deixa os dois conjuntos de bronze e aço visíveis, com encaixes embutidos nas faces. As engrenagens e eixos usam a fase sincronizada do QKS e os óculos mostram RPM por eixo e perda nominal.

### Esteira Mecânica

`mechanical_conveyor` transporta uma unidade de item por segmento, movida pelo QKS. Ligue um eixo perpendicular à direção da esteira e alinhe segmentos horizontalmente; para vencer desnível de um bloco, clique com a **Chave de Configuração** na primeira esteira e depois na esteira adjacente superior/inferior para vinculá-las em rampa. A rotação define velocidade e sentido; uma saída obstruída retém a carga. Clique com o item para inserir e agache com a mão vazia para retirar. Baús, barris, funis e máquinas compatíveis podem servir de entrada ou saída. A carga e sua posição são persistidas; o renderizador mostra o item em trânsito.

### Conversão energética industrial

- **Alternador Eletromagnético** recebe movimento pelo eixo à esquerda de quem olha a frente e entrega FE pela boca de cobre do lado oposto. A reserva armazena 1.200 FE.
- **Motor Elétrico:** recebe FE pela boca de cobre e produz até 18 UM no eixo, à esquerda de quem olha a frente, pagando 24 FE/t antecipadamente. Shift + clique com mão vazia desativa ou reativa.
- **Caldeira a Vapor:** água (4.000 mB) por balde ou tubulação e carvão/carvão vegetal; converte 10 mB/t em 10 unidades de vapor, com buffer de 2.000 unidades e 3.200 ticks úteis por combustível. O fogo e o visor de água ficam na frente. A saída, atrás, entrega vapor a um Transportador de Gases de Cobre ou diretamente a um motor adjacente.
- **Motor a Vapor:** entrada traseira conectada a um transportador de gases ou à saída da caldeira; consome 10 unidades de vapor/t antes de fornecer até 24 UM no eixo, à esquerda de quem olha a frente.
- **Gerador Térmico:** carvão/carvão vegetal, lava ou co-combustão no modo automático. A câmara QTS converte calor útil em FE a 1 TU/FE, com ramp-up por temperatura, dissipação ambiental, 8.000 FE de armazenamento e exportação de até 32 FE/t. Carvão fornece 12 TU/t por 1.600 ticks (19.200 TU); lava fornece 24 TU/mB a cada 2 ticks (24.000 TU por balde). O tanque guarda 4.000 mB; baldes vazios são recuperáveis. O consumo pausa quando a reserva elétrica enche. Veja [Interface do Gerador Térmico](docs/QUANTUM_UI_DESIGN_SYSTEM.md) · [Parâmetros e testes](docs/qa/thermal-generator.md).
- **Gerador Termoelétrico:** fontes quente e fria em faces opostas nos três eixos; até 6 FE/t conforme gradiente, reserva de 480 FE e saída atrás. Lava direta excede o limite térmico de 250 °C; magma e fogo são alternativas. Refrigerantes finitos aquecem e podem ser consumidos; apenas o melhor par é utilizado. Taxas são valores de balanceamento, não medidas termodinâmicas reais. Clique direito abre o painel térmico; Shift + clique mantém a inspeção. Quatro slots aceitam dissipadores de cobre/alumínio e ventiladores (1 FE/t ativo), renderizados no chassi. A temperatura ambiente depende do bioma; a troca térmica tem sinal e pode aquecer o refrigerante em ambientes quentes. Água parada também pode congelar. O painel registra 60 amostras de temperatura, eficiência bruta e produção líquida, em segundos de simulação; o histórico reinicia ao descarregar a entidade. A conversão entre unidade térmica e FE é uma convenção de gameplay.

Os equipamentos reutilizam os sistemas de energia e calor existentes e não introduzem uma rede de energia paralela. O Gerador Térmico é editável no Blockbench; a validação visual comparativa e testes em servidor dedicado devem ser registrados no QA antes de considerar a máquina finalizada.

### Códice Quantum Industries e armazenamento mecânico

Com o tablet do Códice na mão, agache e clique com o botão direito em uma máquina documentada para abrir o capítulo dela.


O **Códice Quantum Industries** (`quantum_guidebook`, encontrado no **Quantum Vault** ou fabricado com um livro, um lingote de cobre e dois papéis) apresenta interface tática reconstruída com busca textual, filtros temáticos herdados, abas de **Visão geral**, **Construção**, **Como usar** e **Experimentos**, **prévia 3D interativa** das máquinas/blocos (arrastável com o mouse) e integração direta com o **JEI** pelo botão *Ver receita*.

O **Guincho Gravitacional** (`gravity_winch`) armazena trabalho do QKS. O carretel vem vazio. Instale um laço do Minecraft com clique direito para abastecê-lo com até 32 blocos de corda. Clique com pedra, bloco de ferro, bloco de chumbo, chapa de chumbo ou pesos de latão para instalar o contrapeso. Com a mão vazia, clique para alternar entre enrolar, travar e liberar. Agache e clique para retirar o peso e depois a corda. O carretel esvazia à medida que o peso desce e volta a encher na subida. Deixe um poço livre (até 32 blocos) e acople um eixo horizontal em qualquer ponta. A trava desacopla a transmissão e mantém o peso suspenso. Um sinal de redstone pode liberar a carga. A descida retorna trabalho à rede até o limite armazenado. O gancho mostra o modelo do material pendurado, em escala para caber no poço. Nove lingotes de chumbo formam um bloco, que pode ser desmontado nos mesmos nove lingotes. O **Tambor de Mola Helicoidal** (`mainspring_drum`) complementa o armazenamento cinético compacto sem exigir poço vertical, renderizando em tempo real a compressão da espiral interna e expondo o modo da mola, tensão percentual e energia potencial (`J`) nos Óculos de Inspeção.

O Códice inclui capítulos próprios para Caixa de Transmissão Compacta, Esteira Mecânica, Interruptor Elétrico Industrial, Alternador Eletromagnético, Motor Elétrico, Caldeira, Motor a Vapor, Gerador Termoelétrico, Guincho Gravitacional e Tambor de Mola Helicoidal. Os capítulos estão disponíveis para consulta e indicam estudos associados e objetivos opcionais. Os textos em PT-BR e EN-US descrevem a operação, os limites e as portas. Use o livro de receitas ou o JEI para consultar a fabricação.

### Dínamo e alternador industrial

O dínamo usa ímã permanente: 12 FE por acionamento manual válido, ou produção por eixo de até 1,5 FE/t a 12 RPM. O antigo `electromagnetic_generator` é agora o Alternador Eletromagnético, sem alteração de ID: requer 24 FE de excitação no terminal elétrico, usa 1 FE/t de geração bruta para autoexcitação e fornece até 8 FE/t líquidos entre 50–60 RPM. O regulador freia o rotor conforme a rotação, de 2 a 40 UM, e segura o eixo perto da faixa ideal: 18 UM bastam para a potência máxima, sem redução por engrenagens. A proteção térmica continua para fontes mais fortes. Rede FE preservada (retificação interna). Os estudos associados incluem Excitação Eletromagnética, Corrente Alternada e Retificação, Geração Eletromagnética Industrial e Armazenamento de Energia Mecânica. Os sete componentes magnéticos e o alternador possuem receitas e capítulos no Códice. O guincho e o tambor de mola também têm receitas.

Correção local de integração: restaurados os registros de máquinas de conversão industrial, esteira, caixa de engrenagens e chave de circuito que estavam ausentes, impedindo a compilação da main.

### Abastecimento automático da caldeira

Carvão ou carvão vegetal: baú → Transportador de Itens em Puxar → tubo em Empurrar na caldeira, ou esteira. O combustível incompatível ou excedente não é consumido. Água: Transportador de Líquidos vindo de tanque ou de fonte renovável (bloco-fonte com duas fontes adjacentes horizontais), com Puxar na captação e Empurrar na caldeira. Use bomba peristáltica para elevar água. As entradas ficam nas faces não frontais; a frente entrega vapor ao duto vedado ou diretamente ao motor. A água não pode ser extraída pelo porto de entrada.

### Transportadores industriais

Itens, líquidos, gases e energia usam redes independentes. Ligue a saída frontal da caldeira à entrada traseira dos motores. Uma única caldeira produz 10 uV/t e cada motor ativo consome 10 uV/t. Ramificações dão acesso a mais motores, mas a produção limita o trabalho total sustentado.

Use os Óculos de Inspeção para conferir o conteúdo, a pressão, a temperatura e a vazão do duto e a Chave de Configuração para alterar a direção permitida por face. O [guia de transporte industrial](docs/INDUSTRIAL_TRANSPORT.md) detalha as portas, os limites e a migração.


### Engenharia Pessoal

Comece pela Bancada Portátil, pela Bolsa de Minérios e pelas ferramentas de ferro. A oficina industrial fornece chapas, engrenagens, eixos e aço para construção de equipamentos mecânicos. As novas receitas e a operação desses itens não consultam pesquisas. O Códice oferece instruções e acesso às receitas via JEI, quando instalado.

- **Mineração:** Martelo de Mineração e Escavadeira Mecânica alternam entre bloco único e 3×3. A Picareta de Impacto usa uma reserva de mola armada manualmente. O Martelo Geológico indica intensidade de amostras próximas sem marcar coordenadas.
- **Exploração:** Bolsa de Minérios com coleta opcional e nove espaços, Mochila Modular com 18 espaços expansíveis para 27, Capacete de Mineração e Gancho Retrátil. O capacete clareia a visão de quem o equipa. O gancho lança a partir do chão e tem alcance de 20 blocos.
- **Produção:** a Bancada Portátil usa a fabricação 3×3 normal. A Foice Mecânica colhe culturas maduras e pode replantar com sementes do inventário. A Serra Portátil corta troncos ou árvores reconhecidas e tem limite configurável no servidor.

Veja o [manual de Engenharia Pessoal](docs/PERSONAL_ENGINEERING.md) para controles e limites.

O refinamento acrescenta prévias de área, prospecção por famílias, controles configuráveis para mochila e capacete, remoção segura da expansão e recarga da picareta pelo Tambor de Mola.

A Serra Portátil agora tem corrente e transmissão animadas durante o corte. O Capacete de Mineração tem casco amarelo e lente que indica o estado da lâmpada.

### Torre de rádio industrial (protótipo)

Monte duas torres a até 32 blocos, em chunks carregados da mesma dimensão. Abra os consoles, selecione TX na origem e RX no destino e ajuste a mesma frequência. A intensidade de redstone na origem é reproduzida no receptor. O piloto opera sem custo de FE.

Ajuste o azimute dos dois lados em passos de 22,5°. Norte corresponde a 0° e leste a 90°. Encoste um acumulador à torre transmissora para acompanhar a carga em FE e em porcentagem pelo console receptor. Com várias transmissoras no canal, a telemetria vem da que chega com o sinal mais forte.

### Painel solar

Fabrique o painel com vidro, ferro, um sensor de luz solar e fio de cobre. Instale-o sobre o acumulador da mina e deixe o céu livre acima das células. A saída inferior entrega até 24 FE/t sob sol direto. A geração varia com a iluminação e cessa à noite ou sob cobertura opaca. O receptor na base exibe a carga do acumulador pelo rádio.

### Turbina eólica

Monte a turbina com chapas de aço, ferro, cobre e uma caixa de transmissão compacta. Deixe céu aberto e espaço livre ao redor das três pás. A saída por eixo fica à direita de quem olha na direção para a qual a turbina aponta, na altura padrão de 8 unidades do QKS. Alinhe a porta mecânica do alternador com essa saída, forneça os 24 FE de excitação inicial e ligue o acumulador ao terminal elétrico. A turbina move o alternador de dia e de noite. O vento varia ao longo do tempo e do terreno, com rajadas e influência do clima. A cauda orienta o conjunto superior para o vento e a saída mecânica segue fixa na base. Reserve uma área livre de 5×5 blocos entre o terceiro e o sétimo bloco acima da base para a rotação das pás. Um obstáculo nessa área aciona o freio. Clique na base da turbina para consultar a velocidade do vento, a direção de origem, a rajada e a força motriz.

### Usina hidrelétrica

Represe um lago, encoste a **Tomada d'Água** na água e desça o **Conduto Forçado** até a **Turbina Hidrelétrica**, com o **Gerador Hidrelétrico** em cima. A potência depende da vazão e da altura da queda, até 2.048 FE/t por turbina. O **Cabo de Alta Tensão** leva até 1.000.000 FE/t, a **Bateria de Alta Tensão** guarda 2 bilhões de FE por bloco, e a **Bomba de Enchimento** enche um vale fechado com água do rio. O lago enche com o tempo e mais depressa na chuva. O modo automático gasta só o que entra. No manual, a comporta aberta usa a reserva para dar mais força. A turbina também bombeia água de volta para guardar a sobra de outras fontes. Veja [medidas, fórmulas e testes](docs/HIDRELETRICA.md).

### Usina geotérmica do Nether

Monte a **Usina Geotérmica** sobre um mar de lava do Nether. Quanto mais lava houver embaixo, maior a potência, até 71.680 FE/t. A lava não é gasta, e a água entra uma vez só. Para usar a energia em casa, agache e clique de mãos vazias em uma **Bateria de Alta Tensão** da sua base. Ela recebe o que sobrar nas suas usinas de outras dimensões. Veja [plantas e regras](docs/DO_GRAO_AS_ESTRELAS.md#usina-geotérmica-do-nether).

### Gerador a Combustão

O gerador é um motor em V de um bloco. A polia da frente gira durante a produção de energia. O pote entre os cilindros mostra o volume de lava recebido por balde ou duto refratário, inclusive quando o motor está parado. A frente não recebe itens, líquidos nem cabos. Os outros cinco lados começam fechados e se abrem pela tela ou com a Chave de Configuração.
