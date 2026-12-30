# Oficina de biocombustível

Monte uma fonte renovável 2 × 2 sob a bomba. A descarga de cobre alimenta a entrada de água à esquerda da cuba. Na saída direita da cuba, configure o duto de vidro em Puxar. Ligue o duto ao gerador e a saída elétrica do gerador ao acumulador com cabo de cobre.

Cada semente ou polpa e 250 mB de água rendem 250 mB de combustível e um resíduo. O gerador converte 1 mB em 24 FE. O painel da cuba permite pausar, retomar e recolher o resíduo. Os roletes acompanham o volume transferido e o ponteiro do acumulador acompanha a carga.

## Ciclo com a Turbina Eólica

1. Leve o eixo da Turbina Eólica à parte de trás da Colheitadeira Mecânica.
2. Semeie até quatro blocos ao redor dela, na mesma altura. A água embaixo da máquina rega todo o campo de 9 × 9.
3. Ligue um tubo da colheitadeira ao topo da cuba.
4. Ligue outro tubo da saída de resíduo da cuba à colheitadeira, em um lado diferente.
5. Alimente a bomba com o próprio gerador. Ela precisa de uma carga inicial.

A colheitadeira replanta cada muda com uma semente da própria colheita. Se o depósito encher, ela para e deixa a planta em pé. Cada resíduo adianta um estágio de uma planta.

O cenário `-PproductionPreview=farm` mede esse ciclo com `tests/biofuel-preview.init.gradle`. Em 2.400 ticks, com o crescimento acelerado em 10 vezes, o acumulador ganhou 14.285 FE depois de pagar a bomba. A cuba devolveu 21 resíduos e as 72 plantas continuaram no campo. O rendimento com crescimento normal ainda não foi medido.

## Modelos editáveis

- [Colheitadeira](../design/mechanical/mechanical_harvester.bbmodel) e [braço](../design/mechanical/harvester_boom.bbmodel)
- [Bomba](../design/industrial/peristaltic_pump_long.bbmodel), [bomba de um bloco](../design/industrial/peristaltic_pump.bbmodel), [bomba sapo](../design/industrial/submersible_pump.bbmodel) e [acumulador](../design/industrial/lead_acid_accumulator.bbmodel)
- [Cuba](../design/mechanical/biomass_vat.bbmodel) e [gerador](../design/mechanical/biofuel_generator.bbmodel)
- [Relé](../design/industrial/load_relay.bbmodel) e [transdutor](../design/industrial/piezo_switch.bbmodel)

Use `python3 tools/export-workshop.py` para exportar os projetos. Preserve a escala de 64 × 64 e os grupos móveis. O cenário com `tests/biofuel-preview.init.gradle` e `-PbiofuelLine=true` percorre a linha e confere o balanço de líquido e energia. Passe um mundo descartável de Minecraft 26.1.2 em `-PbiofuelSeed`. Use `-PbiofuelPanels=true` em outra execução para testar cliques e abas.
