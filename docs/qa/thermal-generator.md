# Gerador Térmico — validação e evidências

## Estado desta versão

O Gerador Térmico aceita carvão/carvão vegetal e lava (balde ou duto no tanque), conserva calor na câmara, gera FE conforme temperatura e fonte, armazena até 8.000 FE e exporta até 32 FE/t. A GUI QUI oferece monitoramento, combustíveis, diagnóstico e conexões; JEI, Códice, mapa tecnológico e óculos também têm integração.

## Capturas do cliente

As imagens `thermal-generator*.png` (exceto `thermal-generator-before.png`) foram atualizadas em 04/12/2026 pelo harness `tests/qui-preview` com o cliente NeoForge 26.1.2, resolução 1366×768, GUI 2 e idioma PT-BR. São capturas reais do Minecraft. O cliente foi preparado em mundo isolado de QA; a tela principal inclui a sobreposição do JEI, e por isso o espaço útil fica menor que na referência conceitual. As vistas `front`, `rear` e `off` mostram o bloco colocado em mundo limpo. A vista `before` é apenas a linha de base antiga.

| Evidência | Captura |
| --- | --- |
| Monitoramento | [thermal-generator.png](qui/thermal-generator.png) |
| Combustíveis | [thermal-generator-fuels.png](qui/thermal-generator-fuels.png) |
| Diagnóstico | [thermal-generator-diagnostics.png](qui/thermal-generator-diagnostics.png) |
| Conexões | [thermal-generator-connections.png](qui/thermal-generator-connections.png) |
| Bloco ativo, vista frontal 3/4 | [thermal-generator-front.png](qui/thermal-generator-front.png) |
| Bloco ativo, vista traseira 3/4 | [thermal-generator-rear.png](qui/thermal-generator-rear.png) |
| Bloco desligado | [thermal-generator-off.png](qui/thermal-generator-off.png) |
| Linha de base anterior | [thermal-generator-before.png](qui/thermal-generator-before.png) |

A captura confirma carregamento do cliente, apresentação da tela, alternância de páginas do menu, processamento de combustível e aparência do bloco no cenário preparado. Não representa uma sessão completa de sobrevivência nem comprova todos os comportamentos de rede.

## Verificações executadas

- `./gradlew.bat --no-daemon --no-watch-fs --max-workers=2 build`: passou, incluindo `verifyThermalSystem`, `verifyThermalGeneratorModel`, `verifyGeneratorModel`, `verifyElectricalSystem`, `verifyTransferBudget` e outras verificações Gradle do projeto.
- `runClient` com `tests/qui-preview.init.gradle`: passou após corrigir uma asserção obsoleta do harness. A validação agora confere os 1.000 mB no tanque, consumo do balde de lava e retorno do balde vazio no slot 2. A execução final produziu as capturas acima.
- `git diff --check`: passou; apenas avisos de normalização CRLF do Windows.
- `python -m unittest discover -s tests -v`: não iniciou porque o `python.exe` local aponta para o alias da Microsoft Store indisponível. Os testes Gradle continuam sendo executados.

## Limites e pendências de validação

- A referência QUI é um conceito mais largo, com composição mais densa e sem overlay do JEI; a implementação respeita a arquitetura real da GUI Minecraft e não é pixel a pixel idêntica. Os textos e controles foram ajustados para evitar sobreposição e corte nas dimensões de captura.
- A captura do item no inventário e variações de escala/idioma ainda precisam de inspeção dedicada.
- O harness não valida um ciclo de salvar e reabrir mundo, servidor dedicado/multiplayer, automação contínua de carvão e lava, nem exportação real para cabo em uma rede construída. Faça esses testes antes de declarar esses critérios aprovados.
- `verifyThermalGeneratorModel` verifica UVs, atlas, variantes de blockstate, modelo de item e traduções; sozinho, não comprova aparência ou funcionamento em jogo.
- O editor de Engenharia é uma visualização de montagem, não simula conversão de combustível em FE.
