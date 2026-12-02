# Interfaces industriais Quantum

Use QuiMachineScreen para menus de máquinas e QuiTheme para molduras chanfradas, cores, modelos e medidores. O cabeçalho reúne marca, nome localizado e estado. Separe o inventário do operador das portas da máquina. Cada moldura interativa corresponde a um Slot do menu.

No painel energético, apresente o equipamento, os insumos, a geração instantânea, a reserva e o histórico. Use amarelo para FE, laranja para calor e verde para operação. Acompanhe a cor com uma unidade ou estado textual. QuiGraph recebe amostras em ordem cronológica. Intervalos sem dados ficam vazios.

O Gerador Térmico aceita carvão e baldes de lava. O balde vazio fica no encaixe. Carvão tem prioridade e cada unidade fornece 160 ticks a 10 FE/t. Lava fornece um tick por mB. A geração pausa quando faltam 10 FE livres. O histórico reúne 60 médias de cinco segundos e recomeça ao carregar o bloco.

Valide abertura por interação, movimentação de pilhas, persistência, portas físicas, medidas em carga e em pausa. Compare capturas reais em português e inglês nas escalas de GUI usadas pelos jogadores.
## Aplicação por família

Prensa, britador, serraria elétrica, fundidora e fornalha usam a composição de processo. Os dois geradores têm painéis energéticos próprios. O analisador de rede mantém o mapa de condutores e gráficos sobrepostos. A bancada de ensaios mantém a superfície científica e usa abas do tablet nos controles. Engenharia, pesquisas e Códice conservam os temas aprovados. Equipamentos operados no mundo continuam apresentando telemetria nos óculos.

A tela de contêiner usa uma superfície lógica de 416 × 282. Os slots do jogador começam em (128, 200) e a barra rápida em (128, 258), com passo de 18. Transforme tanto o ponteiro quanto o desenho ao reduzir a escala. Use a fonte do Minecraft e as traduções de pt_br e en_us para títulos, comandos e diagnósticos.

O modo da face é definido no servidor. Aponte a porta em coordenadas de mundo, confira o tipo de recurso e aplique o limite físico antes da transferência. O gerador térmico exporta para a rede de cabos. O histórico representa geração bruta efetiva incluindo pausas, em FE/t. Cada ponto é a energia gerada em 100 ticks dividida por 100. A janela curta mostra um minuto e a longa cinco minutos.
