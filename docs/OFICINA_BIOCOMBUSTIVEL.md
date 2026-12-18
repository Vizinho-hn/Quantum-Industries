# Oficina de biocombustível

Monte uma fonte renovável 2 × 2 sob a bomba. A descarga de cobre alimenta a entrada de água à esquerda da cuba. Na saída direita da cuba, configure o duto de vidro em Puxar. Ligue o duto ao gerador e a saída elétrica do gerador ao acumulador com cabo de cobre.

Cada semente ou polpa e 250 mB de água rendem 250 mB de combustível e um resíduo. O gerador converte 1 mB em 6 FE. O painel da cuba permite pausar, retomar e recolher o resíduo. Os roletes acompanham o volume transferido e o ponteiro do acumulador acompanha a carga.

## Modelos editáveis

- [Bomba](../design/industrial/peristaltic_pump.bbmodel) e [acumulador](../design/industrial/lead_acid_accumulator.bbmodel)
- [Cuba](../design/mechanical/biomass_vat.bbmodel) e [gerador](../design/mechanical/biofuel_generator.bbmodel)
- [Relé](../design/industrial/load_relay.bbmodel) e [transdutor](../design/industrial/piezo_switch.bbmodel)

Use `python3 tools/export-workshop.py` para exportar os projetos. Preserve a escala de 64 × 64 e os grupos móveis. O cenário com `tests/biofuel-preview.init.gradle` e `-PbiofuelLine=true` percorre a linha e confere o balanço de líquido e energia. Passe um mundo descartável de Minecraft 26.1.2 em `-PbiofuelSeed`. Use `-PbiofuelPanels=true` em outra execução para testar cliques e abas.
