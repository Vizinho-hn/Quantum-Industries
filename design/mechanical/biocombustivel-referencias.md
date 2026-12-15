# Referências da linha de biocombustível

## Modelos usados no jogo

As fontes ativas de 64 × 64 são [biomass_vat.bbmodel](biomass_vat.bbmodel) e [biofuel_generator.bbmodel](biofuel_generator.bbmodel). O agitador e o rotor são grupos móveis. As medidas dos dois líquidos e os testes do jogo estão no [guia da linha](../../docs/OFICINA_BIOCOMBUSTIVEL.md). As pranchas e variantes anteriores continuam aqui para consulta.

## Estudos anteriores

A linha da Era II recebe sobras da fazenda e da serraria. A Cuba de Biomassa mistura essas sobras com água e entrega biocombustível por duto, além de resíduo orgânico pela saída de itens. O gerador injeta esse líquido e fornece FE por um terminal elétrico.

Para a modelagem inicial, as duas máquinas ocupam um bloco cada. A frente é o lado do operador. Na cuba, o funil fica em cima, a água entra à esquerda, o combustível sai à direita e a bandeja de resíduo fica na frente. No gerador, o combustível entra à esquerda, o escape fica atrás e o FE sai à direita. Isso permite montar a linha da esquerda para a direita no mundo. A porta de fluido fica centrada na face em (8, 8), com colar entre 4 e 12. O terminal FE usa o encaixe do barramento de cobre. As vistas podem orientar a geometria e a textura do Blockbench.

A cuba adota ferro fundido, latão e vidro borossilicato. O gerador adota aço rebitado, cobre e porcelana. O verde-oliva identifica o fluido nos dois blocos e no balde. As carcaças seguem a paleta da Era II.

## Revisão no Blockbench

A [prancha aprovada no Google Pics](https://docs.google.com/images/d/1bSbsL7KgN4YARAzqIU3MjaKC_S_eaKzOlPuFNG1Vt9I/edit) deu origem à revisão em [biocombustivel/pics](biocombustivel/pics). A cuba usa a boca larga, a pá visível e a gaveta da prancha. O gerador usa a base grafite, o revestimento refratário e as bobinas superiores. As portas laterais foram ajustadas à grade de conexão da Era II.

Na revisão, a carcaça, o líquido da cuba e o líquido do visor do gerador são projetos independentes. Os novos intervalos do volume são Y=3,38 a 11,56 na cuba e Y=4,48 a 8,67 no gerador. O [gabarito de encaixes](biocombustivel/pics/encaixes.png) mostra o líquido colocado em altura de teste, com dutos e barramento de referência.

### Protótipo anterior

A frente desenhada é a face +Z. Na Cuba de Biomassa, a entrada de água fica em −X e a saída de combustível em +X. No gerador, o combustível entra em −X, o barramento sai em +X e o escape fica em −Z. As flanges de líquido chegam à divisa do bloco e ocupam 4 a 12 nas duas coordenadas da face. O terminal elétrico chega à divisa com seção de 5,25 a 10,75.

Cada carcaça tem sua textura de 128×128 incorporada no projeto. O vidro é transparente e o líquido está em dois projetos separados, com a base fixa e o topo móvel. O volume da cuba usa Y=4,06 a 11,18 e o visor do gerador usa Y=7,62 a 12,28. Na integração, o servidor deverá fornecer o volume e a capacidade para desenhar o topo do fluido proporcionalmente a esse intervalo. Com tanque vazio, o volume fica oculto. O vidro deve ser desenhado depois do líquido para preservar a transparência.

- [Cuba de Biomassa](biocombustivel/cuba_de_biomassa.bbmodel) · [Líquido da cuba](biocombustivel/liquido_cuba.bbmodel)
- [Gerador a Biocombustível](biocombustivel/gerador_a_biocombustivel.bbmodel) · [Líquido do visor](biocombustivel/liquido_gerador.bbmodel)
- [Gabarito dos encaixes com nível baixo](biocombustivel/encaixes_nivel_baixo.png) · [Mesmo gabarito com nível mais alto](biocombustivel/encaixes_nivel_alto.png)

## Prompt 1 · Cuba de Biomassa

> Crie uma prancha de referência para modelar no Blockbench a Cuba de Biomassa do mod Minecraft Quantum Industries, Era II. Mostre o mesmo bloco em duas vistas ortográficas na mesma prancha: isométrica dianteira direita grande e vista traseira esquerda. Fundo cinza claro neutro, sem cenário ou letras. Voxel industrial detalhado com cubo de 16 × 16 × 16 unidades, silhueta legível, pixel art nítida em rampas de cinco tons. Base e suportes de ferro fundido grafite, placas de aço rebitado, anéis de latão e tanque com janela de borossilicato. No topo, um funil quadrado baixo recebe sementes excedentes e polpa de madeira. Mostre a pá misturadora dentro do tanque, presa a um eixo vertical sob uma tampa curta. A janela mostra mistura verde-oliva assentada na parte inferior. Na face frontal, uma gaveta baixa recebe o resíduo. No lado esquerdo, mostre a entrada de água. No direito, mostre a saída de biocombustível. Cada flange é quadrada e centrada na face. Faça os encaixes legíveis para conectar dutos Minecraft. Mantenha todas as peças presas à estrutura, com volumes em degraus, texturas pixeladas e sem iluminação futurista. Coloque as duas vistas em escala equivalente.

## Prompt 2 · Gerador a Biocombustível

> Crie uma prancha de referência para modelar no Blockbench o Gerador a Biocombustível do mod Minecraft Quantum Industries, Era II. Mostre o mesmo bloco em vista isométrica dianteira direita grande e vista traseira esquerda. Fundo cinza claro neutro, sem cenário ou letras. Cubo industrial voxel de 16 × 16 × 16 unidades, base pesada de ferro fundido e carcaça rebitada de aço grafite. A silhueta frontal mostra, em abertura protegida, uma bobina de cobre em isolador de porcelana ao lado da câmara do motor. Use uma pequena tubulação interna aparente ligando o visor vertical curto de combustível verde-oliva ao injetor de latão. A porta de entrada do líquido fica centrada na face esquerda. Na face direita, um único terminal de cobre em porcelana, centrado e pronto para conectar a um barramento. Escape curto protegido na traseira, dentro da caixa do bloco. Mostre a máquina ativa por dois pequenos pixels âmbar no indicador. Use pixel art nítida em cinco valores, contraste entre cobre, vidro e aço, volumes quadrados com chanfros em degraus, sem neon, telas futuristas ou disparos de faísca. As duas vistas representam a mesma máquina em escala equivalente.

## Prompt 3 · Balde e resíduo

> Crie uma folha de referências de ícones de inventário Minecraft para Quantum Industries Era II. Dois ícones separados, igualmente espaçados, em fundo neutro e sem texto. Cada desenho precisa funcionar reduzido a 32 × 32 pixels, com contorno seletivo, cinco tons por material e sem suavização de bordas. À esquerda, balde de ferro com alça grafite, boca metálica e uma superfície verde-oliva de biocombustível, com dois pixels âmbar na borda do líquido. À direita, um pequeno torrão de resíduo orgânico, marrom escuro, com fibras de madeira claras e poucos fragmentos de casca verde-oliva. O balde é liso e metálico. O resíduo tem silhueta baixa e irregular. Use luz de cima à esquerda nas duas peças.

## Ensaio de aceitação no Minecraft

Alimentar a cuba com um lote de sobras da fazenda e outro de polpa da serraria. Medir água e biocombustível, recolher resíduo e levar combustível por duto ao gerador. Conectar o gerador por cabo a um acumulador inicialmente vazio e observar a subida de FE e a queda do combustível. Encher a reserva do gerador, confirmar a pausa do consumo e voltar a drenar FE. Conferir os volumes e o progresso após reabrir o mundo.
