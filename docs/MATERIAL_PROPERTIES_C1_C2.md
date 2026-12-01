# Ciência aplicada dos materiais · C1 e C2

`MaterialPropertyCatalog` centraliza os identificadores dos materiais instrumentais, suas formas de item reconhecidas e os valores usados pela ficha e pelo piloto elétrico. Os IDs dos 14 perfis instrumentais existentes permanecem estáveis.

## Grandezas e procedência

| Campo | Unidade e significado | Uso |
|---|---|---|
| `physicalResistivityMicroOhmMeter` | µΩ·m, referência física nominal a 20 °C | Conversão da geometria da bobina em resistência para o modelo QES |
| `gameConductivityIndex` | Índice relativo de 0 a 100 | Comparação de gameplay, separado da resistividade física |
| `hardnessIndex` | Índice relativo de gameplay | Ficha instrumental e efeitos mecânicos |
| `thermalStabilityIndex` | Índice relativo de gameplay | Ficha instrumental e efeitos térmicos |

O catálogo só publica resistividade física para cobre e constantan. O handbook do fabricante Kanthal indica 0,0172 µΩ·m para cobre CuP recozido e 0,490 µΩ·m para constantan Cuprothal CL a 20 °C. Os outros valores físicos permanecem desconhecidos. Os índices relativos vêm dos perfis instrumentais preexistentes e não representam medidas físicas.

O conversor recebe comprimento em milímetros e área em milímetros quadrados. Para esta unidade, `R_mΩ = ρ_µΩm × L_mm / A_mm²`. O resultado é arredondado para o mΩ inteiro mais próximo e limitado a pelo menos 1 mΩ. A ficha preserva quatro casas decimais para o valor de referência.

## Piloto da bobina resistiva

A Fornalha Elétrica aceita `copper_coil` ou `constantan_coil` no slot de elemento. A bobina instalada muda a carga elétrica resolvida pelo mesmo `ElectricalSolver` usado pelo modelo QES. A geometria é igual nas duas montagens, com comprimento de 100 m e área de 1 mm². A fonte usa 9 V, limite de corrente de 3 A e teto de 8 FE por tick. Esses limites pertencem ao piloto de gameplay, não às propriedades intrínsecas dos materiais.

| Bobina | Resistividade a 20 °C | Resistência | Tensão nos terminais | Corrente | Potência na bobina |
|---|---:|---:|---:|---:|---:|
| Cobre | 0,0172 µΩ·m | 1,72 Ω | 3,61 V | 2,10 A | 7,56 W |
| Constantan | 0,490 µΩ·m | 49 Ω | 8,98 V | 0,18 A | 1,65 W |

Leituras arredondadas do cliente com o buffer alimentado e uma receita de fundição na entrada. A fonte interna nominal de 9 V tem resistência de 100 mΩ e reduz a tensão quando atinge o orçamento de corrente ou potência.

Em tensão fixa, `I = V/R` e `P = V²/R`. Em corrente fixa, `V = I×R` e `P = I²×R`, então a bobina de maior resistência exige mais tensão e dissipa mais potência para a mesma corrente. Por exemplo, com corrente ideal fixa de 100 mA, o cobre dissiparia 0,0172 W e o constantan 0,49 W. A fornalha usa a fonte regulada descrita acima.

O débito segue `network.extractedFePerTick()`, que inclui a potência entregue à bobina e as perdas na resistência interna da fonte QES. A fornalha converte em calor somente `network.deliveredFePerTick()`. Assim, o buffer paga carga e perdas, e o calor nunca supera o FE debitado. O débito e o calor mantêm restos fracionários separados, quantificados por truncamento e salvos com a máquina. `heaterLastDebitFe()` e `heaterLastHeatFe()` informam as parcelas inteiras efetivamente extraída e entregue no último tick. `heaterCircuitReading()` informa o último ponto QES calculado com a disponibilidade do buffer naquele tick e é apagado quando a carga não está ativa. Sem bobina, a fornalha conserva o consumo original de 8 FE/tick e descarta os restos da carga resistiva.

O ponto QES não estima a queda de tensão de cada cabo da montagem física, pois a porta FE atual transfere energia armazenada e não expõe tensão aos receptores. A rede de cabos ainda determina a taxa e o débito real da fonte, e o harness verifica sua conservação junto com a carga e as perdas do modelo.

O slot da bobina é salvo junto com o inventário existente da fornalha e seus itens caem quando o bloco é removido. Saves antigos que não têm o campo da bobina continuam carregando um slot vazio e usam o consumo original de 8 FE/tick.

## Formas de item

O resolver compartilha perfis entre lingotes, itens brutos e pós já registrados. Também reconhece fios e bobinas de cobre, constantan, ouro e electrum, chapas de cobre e ligas e o dissipador de alumínio existente. Formas sem um perfil validado continuam sem propriedades. O dissipador de alumínio mantém seus índices desconhecidos até haver caracterização compatível.

## Referências

- [Kanthal Thermocouple Handbook, edição 2026, página 14](https://www.kanthal.com/globalassets/kanthal-global/downloads/thermocouple-handbook-2026-04-07.pdf#page=14)
- `docs/ENGINEERING_REFERENCE_ATLAS.md`, seção de energia FE e cabos
- `src/main/java/br/com/quantumindustries/energy/qes/ElectricalMath.java`
