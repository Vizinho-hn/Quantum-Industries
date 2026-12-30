# Usina hidrelétrica

## Montagem

1. Feche um vale com qualquer bloco e encha o lago com fontes de água, na mão ou com a [Bomba de Enchimento](#bomba-de-enchimento).
2. Coloque a Tomada d'Água no pé da barragem. A grade se vira para a água.
3. Desça o Conduto Forçado da parte de trás da tomada até a parte de trás da turbina.
4. Coloque o Gerador Hidrelétrico em cima da turbina e ligue cabos no meio de qualquer um dos quatro lados.
5. Deixe livre a frente da turbina, por onde a água sai.

A turbina ocupa 3 × 3 blocos e o gerador cobre os mesmos 3 × 3 em cima dela. Com um conduto ao lado, a turbina já se encaixa nele. Quebrar qualquer parte devolve a máquina inteira. As de um bloco só, de mundos antigos, continuam funcionando.

O trajeto do conduto pode ter até 128 blocos e deve passar abaixo do nível do lago.

## Medidas

- **Volume útil:** as fontes de água ligadas à tomada, da altura dela para cima, em até 32 blocos na horizontal e 8.192 blocos no total. Cada bloco guarda 1.000 mB.
- **Entrada:** 1 mB/t por bloco de superfície, até 1.024 blocos. A chuva dobra a entrada e a tempestade triplica.
- **Queda:** da superfície medida do lago até a turbina, com mínimo de 2 blocos. Ela diminui quando o nível baixa.
- **Potência:** `vazão × queda / 3,125`, em FE/t, com limite de 2.048 FE/t e 400 mB/t por turbina.

O lago começa vazio quando a primeira tomada é instalada e enche aos poucos. A água do mundo não é removida: só o nível medido muda. Tomadas no mesmo lago dividem uma única reserva, mesmo em alturas diferentes. A mais baixa guarda o nível. Se ela estiver em uma área descarregada, as outras esperam.

O modo automático gasta no máximo o que entra e usa menos enquanto o lago está abaixo da metade. No manual, a comporta tem dez posições. Acima da vazão de entrada ela consome a reserva. Com o gerador cheio, a comporta fecha e a água fica no lago.

## Bombeamento

O botão **Bombear** ou um sinal de redstone na turbina inverte a máquina. O gerador passa a receber FE dos cabos e a turbina devolve água ao lago. A saída da turbina precisa tocar uma fonte de água, na frente ou logo abaixo.

Subir a água custa `1,25 × vazão × queda / 3,125`, em FE/t. A descida devolve 80% do que foi gasto. O cálculo usa a turbina mais baixa ligada ao lago, para que bombear de um ponto alto e gerar em um ponto baixo não crie energia. O lago lembra de que altura a água bombeada foi paga. Se você ligar depois uma turbina mais baixa, parte dessa água sai da reserva e a energia guardada continua a mesma. A água da chuva não muda.

Use a sobra da Turbina Eólica, dos painéis ou do biocombustível para encher o lago. Depois, abra a comporta no modo manual para gastar a reserva. O modo automático usa só a entrada natural.

## Bomba de Enchimento

Coloque a bomba na borda do vale, na altura que a água deve alcançar, com o bocal virado para dentro. Leve um Conduto Forçado da parte de trás até um rio, lago ou mar. A bomba também funciona com as costas encostadas na água. Ela tem dois blocos de altura, e os cabos ligam nas laterais do corpo ou do motor.

- Ela mede o vale antes de despejar. Se houver uma abertura até a altura dela, nada é despejado. A medição se repete durante o enchimento, e a bomba para se um muro for aberto. O limite é o mesmo da tomada: 32 blocos na horizontal e 8.192 no total.
- Cada bloco de água custa 250 FE. O ritmo é de até 2 blocos por tick, do fundo para cima.
- Com o vale cheio e uma Tomada d'Água no lago, ela repõe a reserva medida. Essa água paga a subida pela mesma conta do bombeamento, então não cria energia.
- A água precisa vir de fora do vale e se renovar: a fonte deve ter outras duas fontes ao lado.
- A bomba respeita terrenos protegidos com as permissões de quem a instalou.
- Um sinal de redstone para a bomba. Clique nela para ver o que falta.
- Plantas baixas e grama caem como na água corrente. Blocos sólidos e lava contam como parede.

## Cabo de Alta Tensão

| Cabo | Limite |
|---|---:|
| Cobre nu | 32 FE/t |
| Cobre isolado | 64 FE/t |
| Alta tensão | 1.000.000 FE/t |

O limite de uma rota é o do seu trecho mais fraco. Um trecho de cobre no meio da linha reduz tudo à capacidade dele. Os três cabos também alimentam máquinas e baterias de outros mods que aceitem energia pela API do NeoForge.

## Bateria de Alta Tensão

Cada bloco guarda 2.000.000.000 FE e carrega ou descarrega a até 1.000.000 FE/t. Um Tokamak no máximo enche um bloco em cerca de 1 min 42 s, e um cubo de 3 × 3 × 3 em cerca de 46 minutos.

- Encoste várias baterias. Elas dividem a carga entre si, então um cabo em qualquer uma abastece o conjunto. A vazão cresce com cabos ligados a blocos diferentes.
- A bateria entrega às máquinas e aos equipamentos de outros mods. Ela não envia carga por cabo a outras baterias do Quantum Industries.
- As gavetas se viram para quem coloca o bloco. Os cabos ligam em qualquer outro lado, menos na frente. A chave gira a bateria.
- As quatro faixas acendem conforme a carga. Clique para ler o valor, ou use um comparador.
- Ao quebrar o bloco, a carga vai junto com o item. A bateria vazia continua empilhável.
- Agache e clique de mãos vazias para receber nela a [energia de outras dimensões](DO_GRAO_AS_ESTRELAS.md#energia-entre-dimensões).
- A receita usa dois Acumuladores Chumbo-Ácido, dois Cabos de Alta Tensão, quatro Chapas de Aço e um Filme de Grafeno.

## Escala de energia

A represa rende 16 vezes mais que na primeira versão. Os quatro reatores rendem 256 vezes mais. As máquinas, os geradores iniciais, os cabos de cobre e o custo do Computador Quântico não mudaram.

| Usina | Potência máxima |
|---|---:|
| Turbina Hidrelétrica | 2.048 FE/t cada |
| Usina Geotérmica do Nether | 71.680 FE/t |
| Reator de Cristal do End | 76.800 FE/t |
| Reator de Núcleo | 122.880 FE/t |
| Central de Fissão | 122.880 FE/t |
| Tokamak de Fusão | 983.040 FE/t |

## Projetos e teste

Os modelos ficam em `design/industrial`: `water_intake`, `penstock_core`, `penstock_side`, `penstock`, `hydro_turbine_large`, `hydro_generator_large`, `filling_pump_tall`, `high_voltage_cable_core`, `high_voltage_cable_joint`, `high_voltage_cable_side`, `high_voltage_cable` e `grid_battery`. As faixas acesas da bateria são os modelos `grid_battery_1` a `grid_battery_4`. Os modelos `hydro_turbine`, `hydro_generator` e `filling_pump` são os de um bloco só e aparecem apenas em mundos antigos.

O cenário `-PproductionPreview=hydro` monta uma barragem e confere no servidor o balanço de água e de energia, a chuva, duas turbinas no mesmo lago, a saída bloqueada, o gerador cheio e a leitura do save. Também confere a montagem e a retirada das máquinas de vários blocos, a linha de alta tensão, a recusa de um vale aberto, o enchimento completo e a conta da reposição da reserva.

O cenário `-PproductionPreview=battery` liga oito saídas de reator a oito baterias e confere a vazão, a conservação, a divisão da carga, o conjunto cheio, o save e a carga levada no item.
