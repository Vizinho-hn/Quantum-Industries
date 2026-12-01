# Dívida de validação

Base auditada: `8b9eccf` (main, PR #80). Busca direcionada de pendente, em validação, em revisão, TODO e provisório no README, docs e código indexado, complementada por leitura de guias e registros. Não é uma varredura local exaustiva: a busca remota pode omitir ocorrências. Planejamento futuro não equivale a defeito.

Evidências históricas: [CI #79](https://github.com/Vizinho-hn/Quantum-Industries/actions/runs/46574758381) e [CI #80](https://github.com/Vizinho-hn/Quantum-Industries/actions/runs/46579415498) passaram; [CI #78](https://github.com/Vizinho-hn/Quantum-Industries/actions/runs/46560623552) falhou. Última evidência consultada: 01/12/2026. Não atribuímos aprovação integral às máquinas nem à nova CI. Scripts abaixo são relativos à raiz, dentro de `tools/` quando terminam em `.sh`, salvo Jogar.sh.

| Funcionalidade | Falta validar | Script ou teste relacionado | Responsável | Estado / evidência | Issue |
|---|---|---|---|---|---|
| Esteira mecânica e rampas | Cliente, multiplayer, persistência, balanceamento | verify-qks.sh; verify-mechanical.sh | | 🧪 CI #80; aceite humano pendente | V01 — proposta |
| Caixa de transmissão compacta | Visual, quatro portas, carga e perdas, multiplayer | verify-qks.sh | | 🧪 CI #80; aceite visual pendente | V02 — proposta |
| Interruptor industrial e acumuladores | Redstone, rotas alternativas, limites agregados, persistência | verify-connections.sh; verify-qks.sh; verify-cables.sh | | 🧪 CI #80 parcial | V03 — proposta |
| Alternador e dínamo | Excitação, proteção térmica, curvas e balanceamento survival | verify-qks.sh; verify-hydraulic-dynamo.sh | | 🧪 CI #80 parcial | V04 — proposta |
| Guincho gravitacional e tambor de mola | Conservação, travamento, redstone, persistência, visual | verify-qks.sh | | 🧪 CI #80 parcial | V05 — proposta |
| Motor elétrico, caldeira e motor a vapor | Conversão, balanço energético, ramificações e multiplayer | verify-qks.sh; verify-connections.sh | | 🧪 CI #80 parcial | V06 — proposta |
| Gerador termoelétrico e QTS | Gradiente, refrigerantes, temperaturas, dissipação, visual | verify-qks.sh; testes Python | | 🧪 CI #80 parcial | V07 — proposta |
| Serraria elétrica e forno elétrico | Operação sem operador, dois clientes, saídas, reload e visual | verify-qks.sh | | 🧪 CI #79 e #80; QA humano pendente | V08 — proposta |
| Serraria mecânica e britador | Entradas/saídas, carga, rendimento, saves e survival | verify-mechanical.sh; verify-sawmill-logistics.sh; verify-qks.sh | | 🧪 CI #80 parcial | V09 — proposta |
| Moedor manual e panificação | Balde retornado, drops, saves, multiplayer, sprites e rendimento | testes Python; playtest específico a confirmar | | 🧪 Pendente | V10 — proposta |
| Metalurgia, conformação e recozimento | Receitas, rendimento, calor, custos e progressão | verify-mechanical.sh; verify-qks.sh; testes Python | | 🧪 CI #80 parcial | V11 — proposta |
| Trefiladora, prensa e fundidora elétrica | Custos, entradas, bloqueio de saída, automação e GUI | verify-qks.sh; verify-connections.sh | | 🧪 CI #80 parcial | V12 — proposta |
| Tubos de itens, fluidos, gases e bomba | Loops, bifurcações, limites, chunks, conservação, visual | verify-connections.sh; verify-qks.sh | | 🧪 CI #80 parcial | V13 — proposta |
| Cuba e química mineral | Receitas, consumo, frascos e persistência | verify-qks.sh; testes Python | | 🧪 CI #80 parcial | V14 — proposta |
| QKS e rodas hidráulicas | Canais naturais, dois clientes, CPU/GPU/rede e escalas de GUI | verify-qks.sh; verify-hydraulic-inspection.sh | | 🧪 Evidência histórica; CI #80 parcial | V15 — proposta |
| QES e instrumentação elétrica | Redes concorrentes, gargalos e telemetria, balanceamento | verify-cables.sh; verify-connections.sh; verify-qks.sh | | 🧪 CI #80 parcial | V16 — proposta |
| Bancada de ensaio e analisadores | 52 descobertas, reserva, migração, cliente e multiplayer | verify-assay.sh; verifyLegacyResearch; preview-assay.sh | | 🧪 Migração CI #80; demais a confirmar | V17 — proposta |
| Códice e relatórios | Páginas livres, traduções, compartilhamento, dados individuais | verify-localization.sh; verify-qks.sh; verifyLegacyResearch | | 🧪 CI #80 parcial | V18 — proposta |
| Engenharia pessoal | Ferramentas, mochila, duplicação, animações, dois clientes | verify-personal-engineering.sh | | 🧪 CI #80 parcial | V19 — proposta |
| Reservas minerais e bússola | Geração, remoção, reload, exploração natural e balanceamento | verify-prospecting.sh | | 🧪 CI #80 parcial | V20 — proposta |
| Progressão Fase A | Crafting livre, máquinas sem vínculo, survival desde spawn sem comandos | verify-qks.sh; verifyLegacyResearch; playtest | | 🧪 CI #79 e #80; playtest pendente | V21 — proposta |
| Documentação e contratos científicos | Divergências 40/52, autorizações obsoletas, referências a classes removidas | testes Python; revisão de código | | 🧪 Pendente | V22 — proposta |
| CI nova e lançadores | Build, YAML, headless, cache, Windows e Linux --check | ci.yml; compile.yml; bash -n Jogar.sh | | 🧪 Pendente | V23 — proposta |

## Processo

Cada identificador V acima é uma proposta de issue, não uma issue criada. Após autorização, vincular a issue correspondente, atribuir responsável e registrar critérios de aceite. Atualizar a evidência com SHA, data, execução e escopo real do teste. Não marcar validado por simples compilação. Novas máquinas exigem uma linha neste documento antes do merge.

## Fontes

[Catálogo](MACHINES.md), [testes](TESTING.md), [estabilização](ERA2_STABILIZATION.md), [oficina](ERA1_MECHANICAL.md), [QKS](KINETIC_ENGINE_ARCHITECTURE.md), [QES](ELECTRICAL_ENGINE_ARCHITECTURE.md), [QTS](THERMAL_ENGINE_ARCHITECTURE.md), [serraria elétrica](ELECTRIC_SAWMILL.md), [inspeção hidráulica](HYDRAULIC_INSPECTION.md), [referências](ENGINEERING_REFERENCE_ATLAS.md), [roadmap](../ROADMAP.md).
