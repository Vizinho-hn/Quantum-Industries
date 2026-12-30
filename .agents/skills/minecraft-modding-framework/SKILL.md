---
name: minecraft-modding-framework
description: Oriente mudanças em registros, eventos, persistência e rede de mods NeoForge no Quantum Industries. Use para verificar o ciclo de vida e os limites entre cliente e servidor em Linux headless.
---

# Integração NeoForge no Quantum

Esta adaptação local complementa a [quantum-neoforge](../quantum-neoforge/SKILL.md). Comece pelo [AGENTS.md](../../../AGENTS.md) e pelo [perfil headless](../quantum-neoforge/references/linux-headless.md).

1. Confirme Minecraft 26.1.2, NeoForge 26.1.2.125, Java 25 e Gradle Wrapper 9.2.1. Verifique a assinatura em uso nas fontes e nos artefatos do Gradle antes de sugerir métodos. Consulte [as diferenças de API](../quantum-neoforge/references/neoforge-26-java25.md).
2. Siga o registro existente em `br.com.quantumindustries`. Para blocos, itens, menus, receitas e capabilities, parta de [registros e entidades de bloco](../quantum-neoforge/references/registries-blockentities-gui.md). Confira o barramento correto do evento e evite registro duplicado.
3. Separe dependências gráficas do código comum. A entrada do cliente representa uma intenção. No servidor, confira autor, alcance, dimensão, chunk carregado, alvo, quantidades e permissões antes de aplicar a operação uma vez. Sincronize apenas a resposta necessária.
4. Preserve chaves, receitas, componentes e formatos de save. Use a [referência de pesquisa](../quantum-neoforge/references/research-and-multiplayer.md) para manter a leitura legada e o isolamento por jogador.
5. Em `mechanical/` (QKS), preserve o sentido dos eixos e a capacidade sem duplicação nos ciclos. Em `energy/qes/` (QES), confira conservação, perdas, limites e arredondamentos. Mantenha a simulação de transferência sem efeitos colaterais.
6. Selecione os contratos em `tests/test_*.py` e siga o perfil headless. Informe separadamente o que ainda precisa de um mundo local, como recarga de chunk, reconexão e persistência após reinício.
