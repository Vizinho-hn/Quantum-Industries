# Gerador Térmico — evidências de QA

Capturas reais do cliente, obtidas com o harness `tests/qui-preview` em 1366×768, escala de GUI 2 e idioma `pt_br`. O harness abre a máquina, abastece carvão e lava, percorre as abas e fotografa o bloco ativo, a traseira e o estado desligado.

## HUD

![Monitor com carvão e lava](qui/thermal-generator.png)

Monitor: preview do bloco, geração instantânea, reserva, histórico de cinco minutos, painéis de carvão e lava e eficiência.

![Aba de combustíveis](qui/thermal-generator-fuels.png)

Combustíveis: autonomia por carvão e por lava, prioridade do modo selecionado e avisos de calor residual e reserva cheia.

![Aba de diagnóstico](qui/thermal-generator-diagnostics.png)

Diagnóstico: estado, modo, geração, temperatura, energia térmica, dissipação, eficiência, autonomia, reserva e janela do histórico.

![Conexões do Gerador Térmico](qui/thermal-generator-connections.png)

Conexões: portas físicas de energia e itens. O tanque de lava aceita fluido apenas pela face superior.

![HUD anterior, para comparação](qui/thermal-generator-before.png)

HUD anterior preservada como referência de antes/depois.

## Bloco

![Face frontal ativa](qui/thermal-generator-front.png)

Face frontal com a câmara de combustão acesa e o indicador de operação.

![Face traseira ativa](qui/thermal-generator-rear.png)

Face traseira com o soquete de energia, contatos e venezianas.

![Bloco desligado](qui/thermal-generator-off.png)

Mesmo bloco sem combustível: modelo inativo, sem brilho na câmara.

## Validação

- `./gradlew build` conclui com `BUILD SUCCESSFUL` e executa `verifyThermalSystem`, `verifyThermalGeneratorModel`, `verifyGeneratorModel` e `verifyElectricalSystem`.
- `verifyThermalGeneratorModel` confere 50 elementos, 300 faces com quatro UVs dentro de 0..16, atlas de 128×128, oito variantes de blockstate, modelo de item e paridade das traduções.
- `tools/generate-thermal-generator.ps1` é determinístico: duas execuções produzem os mesmos bytes para atlas, modelos e `design/thermal_generator.bbmodel`.
- O harness valida a devolução do balde, a geração por lava e por carvão e o consumo de pilhas antes das capturas.
- A paleta aprovada foi medida na captura do monitor: fundo, painel, secundário, borda, destaque, texto, calor e energia aparecem no HUD.

## Limitações conhecidas

- As imagens de referência visual não puderam ser abertas pelo agente durante a implementação; a fidelidade ao conceito depende de revisão humana das capturas acima.
- O `runClient` do harness termina com código 1 após o desligamento limpo do cliente, apesar de `BUILD SUCCESSFUL` e de `capture-complete.txt`; as capturas são gravadas antes do encerramento.
- No editor de Engenharia o Gerador Térmico é posicionado como elemento visual; a conversão de combustível em FE não é simulada nesse editor.
