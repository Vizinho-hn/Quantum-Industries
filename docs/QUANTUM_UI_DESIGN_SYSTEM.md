# Interfaces industriais Quantum

Use `QuiMachineScreen` para menus de máquinas e `WorkshopTheme` para molduras chanfradas, cores, modelos e medidores. O cabeçalho reúne marca, nome localizado e estado. Separe o inventário do operador das portas da máquina. Cada moldura interativa corresponde a um Slot do menu.

No painel energético, apresente o equipamento, os insumos, a geração instantânea, a reserva e o histórico. Use amarelo para FE, laranja para calor e verde para operação. Acompanhe a cor com uma unidade ou estado textual. QuiGraph recebe amostras em ordem cronológica. Intervalos sem dados ficam vazios.

O Gerador Térmico aceita carvão/carvão vegetal e baldes de lava. O balde vazio fica em um slot de saída próprio. O modo Automático usa as fontes simultaneamente; Carvão e Lava restringem a entrada. A máquina aceita 4.000 mB, armazena 8.000 FE e exporta até 32 FE/t. Geração máxima: 8 FE/t com carvão, 12 FE/t com lava e 16 FE/t com ambos; o ramp-up também depende da temperatura da câmara. Cada carvão fornece 12 TU/t por 1.600 ticks (19.200 TU); cada mB de lava fornece 24 TU a cada 2 ticks. A conversão consome 1 TU por FE útil acima da reserva térmica ambiente. O histórico usa 60 médias de 100 ticks (cinco segundos cada) e reinicia ao descarregar o bloco. A recuperação térmica exibida é a parte da perda de energia do corpo térmico que virou FE; o restante foi dissipação ambiental.

Valide abertura por interação, movimentação de pilhas, persistência, portas físicas, medidas em carga e em pausa. Compare capturas reais em português e inglês nas escalas de GUI usadas pelos jogadores.

## Gerador Térmico

Parâmetros fixos: 8.000 FE de reserva, 4.000 mB de lava e 32 FE/t de exportação. Geração máxima de 8 FE/t (carvão), 12 FE/t (lava) ou 16 FE/t (fontes simultâneas), antes do ramp-up térmico. Carvão fornece 1.600 ticks × 12 TU (19.200 TU); lava fornece 24 TU/mB a cada dois ticks (24.000 TU por balde). A conversão consome 1 TU/FE acima da energia térmica equivalente à temperatura ambiente. A recuperação mostrada é `FE gerada ÷ TU total removida da câmara`, limitada a 100%; portanto, conta conversão e dissipação do corpo, não representa eficiência de Carnot nem rendimento total do combustível. O buffer cheio interrompe a alimentação de novas fontes; o calor já armazenado ainda pode gerar até a temperatura se aproximar do ambiente.

O modelo parte de [design/thermal_generator.bbmodel](../design/thermal_generator.bbmodel), editável no Blockbench sobre um atlas de 64×64. `tools/generate-thermal-generator.ps1` reproduz o atlas, os modelos Java (idle e ativo) e o bbmodel de forma determinística, com os mesmos bytes a cada execução; `./gradlew verifyThermalGeneratorModel` confere UVs, variantes, texturas, item e traduções. O Gerador Térmico integra JEI (combustíveis e devolução de balde), Códice, portas de energia/itens e tanque de lava apenas na face superior. No editor de Engenharia o bloco é posicionado como visual, sem simular a conversão de combustível. Capturas reais e limitações estão em [QA do Gerador Térmico](qa/thermal-generator.md).

## Aplicação por família

Prensa, britador, serraria elétrica, fundidora e fornalha usam a composição de processo. O Gerador a Combustão e o Termoelétrico compartilham `QuiGeneratorScreen`, com ponteiro, séries e diagnósticos. A cuba e o gerador de biocombustível usam `BiofuelScreen` com a composição de conversão. O analisador de rede mantém o mapa de condutores e gráficos sobrepostos. A bancada de ensaios mantém a superfície científica e usa abas do tablet nos controles. Engenharia, pesquisas e Códice conservam os temas aprovados. Equipamentos operados no mundo continuam apresentando telemetria nos óculos.

A tela de contêiner usa uma superfície lógica de 416 × 282. Os slots do jogador começam em (128, 200) e a barra rápida em (128, 258), com passo de 18. Transforme tanto o ponteiro quanto o desenho ao reduzir a escala. Use a fonte do Minecraft e as traduções de pt_br e en_us para títulos, comandos e diagnósticos.

O modo da face é definido no servidor. Aponte a porta em coordenadas de mundo, confira o tipo de recurso e aplique o limite físico antes da transferência. O gerador térmico exporta para a rede de cabos. Seu histórico usa 60 médias reais de 100 ticks e apresenta janelas de 30 s, 1 min e 5 min. As séries registradas são geração, energia exportada, temperatura, reserva FE, energia térmica armazenada e calor de combustível. Séries sem amostras ficam vazias; o gráfico não deve fabricar valores para preencher intervalos. O tooltip da amostra deve mostrar o valor e a unidade correspondentes ao canal selecionado.


## Leitura no chão de fábrica

Use ferro fosco, latão e cobre nas molduras, fundo de esmalte claro nos instrumentos e lâmpadas pequenas com texto. A prévia 3D do painel usa o mesmo movimento e o mesmo nível de líquido do bloco. Os óculos complementam o que já se vê na máquina. Ao segurar Shift, identifique a porta sob a mira e a função daquela face. O Códice continua com seu próprio tema.

Ao trocar de aba, chame `hideMachineSlots` sempre que um espaço de máquina desaparecer. A mudança de visibilidade é local ao menu de cada jogador. O servidor continua validando o bloco, a distância e a ação. Com os espaços ocultos, Shift + clique move apenas entre mochila e barra rápida. Ao voltar à aba principal, testar de novo a transferência para a máquina. A [linha de biocombustível](OFICINA_BIOCOMBUSTIVEL.md) inclui testes com cliques reais em duas escalas de interface.
