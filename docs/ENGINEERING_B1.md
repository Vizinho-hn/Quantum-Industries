# Bancada de Engenharia — Fase B1

## Etapa 1 — Projetos compartilhados

Aponte para qualquer Analisador Científico existente, ao alcance, e abra o chat. Os comandos funcionam em survival e respeitam as permissões normais do servidor.

    /quantum:engenharia novo 8 4 8 Oficina Hidráulica

Clique no ID exibido no chat para copiá-lo. Use o seguinte comando para inserir um bloco virtual orientado, substituindo ID pelo número copiado. As coordenadas são locais e começam em zero.

    /quantum:engenharia colocar ID 1 2 3 minecraft:oak_log[axis=x]
    /quantum:engenharia catalogo mechanical_sawmill
    /quantum:engenharia abrir ID

Abrir mostra o resumo e a lista de materiais, incluindo o estoque do jogador. O catálogo busca por ID e distingue blocos posicionáveis de recursos. As alterações são salvas automaticamente. Outros subcomandos são projetos, renomear ID NOME, remover ID X Y Z, copiar ID NOME e excluir ID confirmar.

Compartilhar ID JOGADOR concede leitura a um jogador online. Ele pode copiar o projeto para edição privada. Revogar ID JOGADOR remove a leitura na origem. As cópias existentes são independentes.

O servidor armazena projetos no Overworld com SavedData. Cada documento tem UUID, autor e formato versionado. A planta armazena IDs e propriedades de bloco em coordenadas locais. O documento é independente do tier e das máquinas no mundo. Blocos de mods removidos permanecem como IDs e são indicados na lista de materiais. Somente o autor escreve no original. Limites iniciais de 32 por eixo, 256 blocos, 16 leitores, 8 projetos por autor e 128 por mundo.

Os menus científicos existentes continuam ativos. O catálogo gráfico, os editores, a configuração de portas e recursos, a planta física, a simulação e a projeção assistida ficam nas etapas seguintes.

## Integração planejada

- **Tier 1.** Planta por camadas, busca localizada no cliente, edição incremental e validação estática. Use a orientação do bloco para verificar conexões. Marque o resultado como indeterminado para equipamentos sem regras suficientes.
- **Tier 2.** Reaproveitar o visor de modelos reais do Códice e os modelos cinéticos com adaptadores de estado virtual. Separar topologia, documento, câmera e estado temporário. Alterações estruturais invalidam a topologia e devem pausar a simulação.
- **Mecânica.** Reutilizar os cálculos puros de KineticDynamics e HydraulicTorque. KineticNetworkManager depende do mundo real e precisa de uma fonte de topologia independente.
- **Eletricidade.** Reutilizar TransferBudget e as regras de resolução da rede. Adaptar os pontos em que a implementação consulta Block Entities e capacidades NeoForge.
- **Transporte e processamento.** Reutilizar receitas e limites de transferência. ItemRouting e os transportes de fluido e gás consultam chunks ou handlers reais. Use handlers virtuais isolados. Redes térmicas, gás e fluido serão avaliadas após mecânica, eletricidade e itens.
- **Projeção.** Considerar após estabilizar editor e simulação, para guiar construção manual.

## Eras futuras

- **Era III.** Terminal digital, sensores, RF e QWS, monitoramento remoto, gêmeos digitais, histórico, gráficos e diagnóstico.
- **Era IV.** Projeções holográficas, maquetes compartilhadas, simulação avançada, comparação de cenários, otimização e construção semiautomatizada.
- **Era V.** Núcleo autônomo, geração de projetos por objetivo, dimensionamento, manutenção, robôs construtores e execução com recursos reais.

## Validação

Execute **bash tools/verify-engineering.sh** com Java 25 para testar criação via comando, autorização, estados, catálogo, cópia, serialização e reabertura entre tiers após reiniciar o servidor. O roteiro usa jogadores simulados e um mundo isolado.
