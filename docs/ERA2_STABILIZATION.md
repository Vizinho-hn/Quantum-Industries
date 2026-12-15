# Estabilização: autorização, energia e ciência instrumental

## Operação e compatibilidade

- A Fase A da Issue #72 remove os requisitos científicos de fabricação e operação. As máquinas existentes mantêm seus inventários, energia e dados de operador. Tubos e máquinas respeitam espaço, material, lado e condições físicas.
- Estudos e relatórios estão disponíveis como atividades opcionais. O JEI, o livro de receitas e o Códice podem ser consultados desde o início. Os ensaios do Analisador de Materiais permanecem como [compatibilidade do fluxo legado](design/bancada-de-ensaio/README.md).

## Energia
- Cabos contabilizam a quantidade extraída incluindo perdas na vazão de cada segmento; telemetria separa injeção, entrega e dissipação. Quatro barramentos nus: até 32 FE extraídos, 31 entregues e 1 dissipado por transferência saturada.
- QKS registra trabalho resistente por participante a partir da resistência efetivamente usada pelo solver e deslocamento angular conservador. Cada posição pode reivindicar esse trabalho uma vez por tick; refreshes no mesmo tick não apagam a allowance de outras redes.
- Dínamo e alternador limitam a curva de geração ao trabalho resistente contabilizado. A escala de gameplay é 2 FE por unidade de trabalho mecânico para o motor e 1,8 FE por unidade para conversão geradora. Com torque 18, velocidade limitada a 12 rad/s e 0,05 s, o motor tem trabalho nominal máximo equivalente a 21,6 FE por tick, inferior aos 24 FE pagos antecipadamente. O cálculo é conservador e não é calibração SI. As curvas anteriores são tetos, não promessas de geração; pouca carga, baixa velocidade e perdas reduzem a produção. A prova de conservação global depende ainda da dinâmica do solver, das topologias e dos testes de runtime.
- Não alterar indiscriminadamente capacidades de baterias e cabos. Os limites agregados dos sete equipamentos revisados estão na [tabela de energia e transporte](../README.md#energia-e-transporte-na-oficina). Ainda falta medir o efeito em uma fábrica survival prolongada.

## Análise instrumental

Na **Estação de Engenharia Industrial**, siga **Documentos → Abrir arquivo científico → Base de Conhecimento → Análise instrumental**. Clique na linha com o lingote correspondente e papel no inventário. O servidor valida o menu e o acesso ao bloco e registra os índices relativos, consumindo um papel na primeira análise em sobrevivência. O atalho é agachar e usar o lingote na estação com papel na outra mão.

Os registros de cobre e ferro servem como evidência de **Geração Eletromagnética Industrial**. A fabricação dos lingotes e da estação segue as respectivas receitas. A caracterização de quartzo é [uma função separada](MATERIAL_BLUEPRINTS.md).

## Validação
- Executado localmente com JDK 21: GeneratorModelCheck, com GeneratorModel.java e GeneratorModelCheck.java conferidos por Git blob SHA (7866e4aa49864409f5fc53eb34e505bbea4c3e2d e f85037b1fa6580f67deca21fb2cb55812c78a2f2). PASS: curvas de geração, limite de trabalho, pagamento do motor e partilha teórica entre 1–64 geradores e 1–16 motores.
- Reproduzir: `javac -d /tmp/qi-energy-check src/main/java/br/com/quantumindustries/energy/GeneratorModel.java tests/br/com/quantumindustries/energy/GeneratorModelCheck.java`; `java -cp /tmp/qi-energy-check br.com.quantumindustries.energy.GeneratorModelCheck`.
- A execução Actions 45337018146 identificou import HashSet ausente, corrigido em cf54e616. Execução 45337339108 passou contratos/recursos e compilação/migração de pesquisa nessa revisão anterior. Não extrapolar resultados para o head posterior.
- Os testes de servidor da revisão original incluíam as regras de autorização por pesquisa vigentes naquela entrega, além de reinício, perdas, vazão e evidências instrumentais.
- QKS: fixture de dois motores, dois alternadores, caixa de transmissão e volante, com entradas FE contabilizadas, verificação de output positivo e reivindicação única de trabalho.
- CI roda Java 25, verificações de conexão, QKS, hidráulica e persistência. Consultar resultados do head do PR antes de aprovar. Os testes adicionados ainda precisam de resultado final confirmado; não equivalem a prova global de conservação.
- Ambiente local: JDK21; tentativa de git ls-remote falhou por DNS. Não foi possível executar cliente Minecraft e playtest de coleta real, sem comandos, nem multiplayer humano. Os testes de servidor com suprimentos e pesquisas preparados não substituem esse playtest.

## Aceitação restante
Aprovar somente após CI verde no head, validar visual/escala da GUI no cliente e jogar as cadeias mecânicas e elétricas em sobrevivência, com coleta real de recursos. Validar desempenho e balanceamento de trabalho/FE, múltiplas redes, reconfiguração de engrenagens e persistência.