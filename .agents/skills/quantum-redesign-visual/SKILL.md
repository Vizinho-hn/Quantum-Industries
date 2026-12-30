---
name: quantum-redesign-visual
description: Prepare um piloto 3D do Quantum Industries e confira sua geometria, atlas, escala de pixel e UVs por meio dos scripts Python headless. Use para revisar fontes .bbmodel e .geo.json autorais antes da integração.
---

# Redesign visual no Linux headless

Este é um equivalente local para inspeção estática. Consulte [AGENTS.md](../../../AGENTS.md), [quantum-visual-design](../quantum-visual-design/SKILL.md) e [blockbench-model-architect](../blockbench-model-architect/SKILL.md). Escolha uma peça piloto e preserve a referência original.

1. Localize a fonte, o exportador, os recursos gerados e os consumidores do atlas. Identifique as peças fixas e móveis, o eixo real e as conexões com o QKS.
2. Modele volumes distintos para base, carcaça e partes móveis. Em faces coincidentes de peças giradas, desloque a superfície entre 0,02 e 0,04 unidade sem mudar o pivô. A leitura estática não determina se há cintilação em jogo.
3. Inspecione a fonte. Em `.bbmodel` da oficina, verifique 64×64, seis faces, espessura mínima de meia unidade, UVs inteiras e dois pixels por unidade conforme `test_pixel_scale`. Em `.geo.json` autoral, verifique 128×128. Para uma saída gerada por [export-workshop.py](../../../tools/export-workshop.py), inspecione o `.bbmodel` de origem. A exportação é verificada por [test_workshop_visuals.py](../../../tests/test_workshop_visuals.py).
4. Siga o [perfil headless](../quantum-neoforge/references/linux-headless.md). Reserve a inspeção final de relevo, movimento e iluminação para o ambiente gráfico local.

## Scripts

[mk.py](scripts/mk.py) lê um modelo por vez. [pecas.py](scripts/pecas.py) confere cubos, pivôs e rotações. [folha.py](scripts/folha.py) verifica a folha de textura PNG. [tamanho.py](scripts/tamanho.py) verifica dimensões e UVs. Os quatro trabalham em memória. O inspetor não exporta, corrige nem substitui recursos.

Exemplos de uso a partir da raiz, com o perfil ativado por `source tools/quantum-headless.sh`

```bash
inspector=.agents/skills/quantum-redesign-visual/scripts/mk.py
assets=src/main/resources/assets/quantumindustries
python3 "$inspector" design/mechanical/screw_press.bbmodel
python3 "$inspector" "$assets/geckolib/models/block/compact_gearbox_x.geo.json" \
    --textura "$assets/textures/block/compact_gearbox.png"
```

Em GeckoLib, omitir `--textura` verifica apenas o JSON. O comando encerra com erro em caso de incompatibilidade. A contagem de cubos confirmada pelo inspetor não comprova o resultado visual.
