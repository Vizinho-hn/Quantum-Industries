---
name: blockbench-model-architect
description: Planeje modelos cúbicos JSON, hierarquias, UVs, eixos e pivôs da oficina Quantum Industries sem abrir o Blockbench. Use antes de criar ou revisar geometria 3D.
---

# Modelos cúbicos do Quantum

Adaptação local para Linux headless. Leia [AGENTS.md](../../../AGENTS.md) e a [referência de recursos](../quantum-neoforge/references/assets-blockbench-json.md) sob as regras do [perfil headless](../quantum-neoforge/references/linux-headless.md).

- Rastreie o ID desde `design/` até blockstate, modelo de item, textura e renderizador. Preserve nomes de bones, eixos, orientação, pontos de conexão e colisões. Consulte o [padrão mecânico](../../../docs/MECHANICAL_CONNECTION_STANDARD.md).
- Esboce primeiro os volumes que definem a silhueta. Modele encaixes, molduras e dentes em relevo real. Separe a parte fixa das peças animadas, sem enviar o mesmo cubo ao renderizador e ao modelo estático.
- Para um cubo Java rotacionado, indique o pivô em `origin`, um único eixo e ângulo entre −45° e +45°. Para faces rotacionadas coincidentes, aplique microdeslocamento de 0,02 a 0,04 unidade ao longo da normal. Preserve o eixo mecânico e as dimensões das faces. Confira a folga no percurso completo.
- Nos pilotos `.bbmodel` da oficina, use atlas incorporado de 64×64, seis UVs por cubo e dois pixels por unidade. Preserve UVs espelhadas. Em geometria GeckoLib autoral `.geo.json`, use 128×128 e valide `pivot`, `origin`, `size` e UVs. Saídas derivadas da oficina herdam o atlas da fonte.
- Use a [quantum-redesign-visual](../quantum-redesign-visual/SKILL.md) para inspecionar o arquivo. A aprovação de silhueta, iluminação, cintilação e movimento depende da revisão visual local.
