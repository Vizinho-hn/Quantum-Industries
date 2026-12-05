# Interfaces industriais Quantum

Use QuiMachineScreen para menus de máquinas e QuiTheme para molduras chanfradas, cores, modelos e medidores. O cabeçalho reúne marca, nome localizado e estado. Separe o inventário do operador das portas da máquina. Cada moldura interativa corresponde a um Slot do menu.

No painel energético, apresente o equipamento, os insumos, a geração instantânea, a reserva e o histórico. Use amarelo para FE, laranja para calor e verde para operação. Acompanhe a cor com uma unidade ou estado textual. QuiGraph recebe amostras em ordem cronológica. Intervalos sem dados ficam vazios.

O Gerador Térmico aceita carvão e baldes de lava. O balde vazio fica no encaixe. No automático, carvão tem prioridade; os modos Carvão e Lava restringem a fonte. A máquina aceita 4.000 mB, armazena 16.000 FE e exporta até 32 FE/t para a rede, com geração limitada a 12 FE/t. Cada carvão adiciona 20 TU/t durante 160 ticks e cada mB de lava adiciona 24 TU. A câmara QTS dissipa calor e a conversão consome 2 TU/FE. O histórico reúne 60 médias de cinco segundos e recomeça ao carregar o bloco.

Valide abertura por interação, movimentação de pilhas, persistência, portas físicas, medidas em carga e em pausa. Compare capturas reais em português e inglês nas escalas de GUI usadas pelos jogadores.

## Gerador Térmico

Parâmetros fixos: 16.000 FE de reserva, 4.000 mB de lava, 12 FE/t de geração e 32 FE/t de exportação. Carvão fornece 160 ticks × 20 TU (3.200 TU); lava fornece 24 TU/mB. A conversão custa 2 TU/FE, o piso operacional é de 80 TU e a eficiência exibida é `2 × geração ÷ calor removido`, limitada a 100%. O buffer cheio pausa o consumo de combustível e o calor residual continua gerando até a câmara esfriar.

O modelo parte de [design/thermal_generator.bbmodel](../design/thermal_generator.bbmodel), editável no Blockbench sobre um atlas de 128×128. `tools/generate-thermal-generator.ps1` reproduz o atlas, os modelos Java (idle e ativo) e o bbmodel de forma determinística, com os mesmos bytes a cada execução; `./gradlew verifyThermalGeneratorModel` confere UVs, variantes, texturas, item e traduções. O Gerador Térmico integra JEI (combustíveis e devolução de balde), Códice, portas de energia/itens e tanque de lava apenas na face superior. No editor de Engenharia o bloco é posicionado como visual, sem simular a conversão de combustível. Capturas reais e limitações estão em [QA do Gerador Térmico](qa/thermal-generator.md).

## Aplicação por família

Prensa, britador, serraria elétrica, fundidora e fornalha usam a composição de processo. Os dois geradores têm painéis energéticos próprios. O analisador de rede mantém o mapa de condutores e gráficos sobrepostos. A bancada de ensaios mantém a superfície científica e usa abas do tablet nos controles. Engenharia, pesquisas e Códice conservam os temas aprovados. Equipamentos operados no mundo continuam apresentando telemetria nos óculos.

A tela de contêiner usa uma superfície lógica de 416 × 282. Os slots do jogador começam em (128, 200) e a barra rápida em (128, 258), com passo de 18. Transforme tanto o ponteiro quanto o desenho ao reduzir a escala. Use a fonte do Minecraft e as traduções de pt_br e en_us para títulos, comandos e diagnósticos.

O modo da face é definido no servidor. Aponte a porta em coordenadas de mundo, confira o tipo de recurso e aplique o limite físico antes da transferência. O gerador térmico exporta para a rede de cabos. O histórico representa geração bruta efetiva incluindo pausas, em FE/t. Cada ponto é a energia gerada em 100 ticks dividida por 100. A janela curta mostra um minuto e a longa cinco minutos.
