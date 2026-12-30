# Fornalha Elétrica: medidas da tela

Referência: `design/concept-art/telas/desenho-2-planta.png`, aprovada em 26/12/2026. Medidas em unidades da interface, a partir do canto do painel. O código fica em `ElectricFurnaceMenu.Layout`, e `tests/test_panel_layout.py` confere que nada se sobrepõe.

| Nome | x | y | Largura | Altura |
| --- | --- | --- | --- | --- |
| Painel | 0 | 0 | 180 | 180 |
| Abas (largura `TAB_WIDTH`) | 179 | 9, 34, 59 | 22 | 22 |
| `TITLE` | 9 | 8 | 162 | texto |
| `ENERGY` | 9 | 22 | 11 | 44 |
| `RATE` | 9 | 69 | 60 | texto |
| `TEMPERATURE` | 74 | 27 | 60 | texto |
| `PROGRESS` | 69 | 40 | 50 | 18 |
| `INPUT` | 45 | 41 | 16 | 16 |
| `OUTPUT` | 127 | 41 | 16 | 16 |
| `HEATER` | 86 | 61 | 16 | 16 |
| `STATUS` | 68 | 83 | 103 | texto |
| `INVENTORY` | 10 | 95 | 9 × 18 | 3 × 18 |
| `HOTBAR_Y` | 10 | 153 | 9 × 18 | 18 |

Na aba de conexões, a vista 3D ocupa x 5, y 39, 170 × 112, e o inventário fica escondido.

Entrada e saída têm moldura de 22 × 22. Bobina e inventário têm moldura de 18 × 18.

## Cores

| Uso | Hexadecimal |
| --- | --- |
| Papel e quadriculado | `1C4C7A`, `1B4974`, `245784` |
| Borda e fundo dos slots | `0C2440`, `3F73A3`, `153A5E`, `183F67` |
| Lápis branco | `F3F8FC`, `E3ECF4`, `D0DEEA`, `B3C8DC` |
| Lápis fraco do inventário | `7FA3C6`, `7195BA`, `6489AE` |
| Energia | `CF2F36`, `C1272F`, `A8222B` |
| Progresso | `ECA13A`, `DD9230`, `C47E28` |

## Diferenças em relação à imagem

- Os slots de entrada e saída têm o mesmo tamanho.
- As linhas do inventário são mais fracas que as da máquina.
- O motivo de uma parada aparece à direita de "Inventário".
