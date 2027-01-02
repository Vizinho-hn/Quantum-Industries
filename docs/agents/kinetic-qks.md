# Quantum Kinetic System — PRs 1–3 (implementação)

> Movido de `AGENTS.md`.

- Para qualquer alteração de física de rotação, eixos, rodas-d'água, engrenagens ou renderer cinético, **consulte `docs/KINETIC_ENGINE_ARCHITECTURE.md`**.
- Para geometria de portas, altura dos eixos e encaixes de transmissão em qualquer máquina, siga `docs/MECHANICAL_CONNECTION_STANDARD.md`; a topologia QKS por si só não confirma alinhamento físico.
- O PR 1 integra `KineticDynamics` à rede mecânica via `KineticNetworkManager`, com dinâmica por componente, snapshots e sincronização de chunks. O PR 2 acrescenta engrenagens, volante, polias/correias e rodas 3×3/5×5; o PR 3 entrega telemetria dos óculos, capítulos opcionais de física no Códice e `tools/verify-qks.sh`. A aceitação dedicada do PR 3 passou com `bash tools/verify-qks.sh`: fases write/read, persistência após reinício e isolamento de classes nas duas JVMs. O preview cliente verificou o HUD normal, os diagnósticos com Shift e a paginação do Códice.
- O renderer mecânico nativo é `client/kinetic/QksBlockEntityRenderer`; `ClientKineticTracker.init()` deve instalar o sink antes da entrada no mundo. O diretório legado dos assets não implica dependência da API GeckoLib. O PR 1 foi verificado em preview do cliente e suítes de servidor, incluindo serraria/dínamo, sem API GeckoLib no subsistema mecânico. Preserve essas regressões em mudanças futuras; veja `docs/adr/0001-qks-native-renderer.md`.
- A suíte QKS é opt-in (`tests/qks.init.gradle`, `tests/qks-runtime/`), usa dois servidores reais sobre um mundo isolado e audita classes carregadas. Preserve os 14 campos originais de `InspectionSnapshot` antes dos 11 campos QKS; valide o codec com `RegistryFriendlyByteBuf` e registries reais.
- Não importar RPM/torque físico em SI como se as unidades UM já fossem N·m, não duplicar energia, não bloquear pesquisas por conteúdo opcional do livro, e não trocar modelos existentes por placeholders.
