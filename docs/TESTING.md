# Testes e desenvolvimento

A suíte `bash tools/verify-qks.sh` usa duas inicializações de servidor dedicado para
verificar física, produção, transmissões, persistência e isolamento de classes cliente.
A aceitação dedicada do PR 3 passou nas fases write/read, incluindo persistência após
reinício completo (`read assertions=30`) e isolamento de classes nas duas JVMs.
O preview cliente verificou o HUD normal, os diagnósticos com Shift e a paginação do
Códice com telemetria recebida do servidor. Consulte [evidências e limites da verificação](KINETIC_ENGINE_ARCHITECTURE.md).

## Como verificar

O CI executa a migração de pesquisas com `./gradlew verifyLegacyResearch`, usando
as dependências do Minecraft/NeoForge configuradas no projeto.

```bash
# Contratos e recursos
python3 -m unittest discover -s tests -v

# Integração da Bancada de Ensaio em um mundo isolado
./tools/verify-assay.sh

# Integração da Era I, receitas, relatórios, comandos e dínamo
./gradlew --init-script tests/dynamo.init.gradle runServer

# Compilação normal
./gradlew build

# Preview automatizado da interface (Linux com Xvfb e cache Gradle preenchido)
./tools/preview-assay.sh
```

O preview usa um mundo separado em `build/assay-preview` e captura oito estados
da interface e dos itens exibidos na bancada. O limite de 30 FPS e as distâncias reduzidas pertencem a esse
procedimento de verificação. Para jogar manualmente, use `./gradlew runClient`.
As classes de verificação e preview ficam fora do JAR normal. Para preparar o
servidor de teste do dínamo, consulte [Dínamo Manual V1](MANUAL_DYNAMO.md).

## Verificações dedicadas

```bash
bash tools/verify-qks.sh
bash tools/verify-assay.sh
bash tools/verify-cables.sh
bash tools/verify-connections.sh
bash tools/verify-localization.sh
bash tools/verify-mechanical.sh
bash tools/verify-hydraulic-dynamo.sh
bash tools/verify-personal-engineering.sh
bash tools/verify-prospecting.sh
```

Não confunda teste histórico com aprovação no commit atual. Registre evidências por commit. Os previews gráficos exigem ambiente apropriado; não execute em saves de jogadores.

## Lançadores

## Abrir o jogo pelo atalho

- **Linux:** abra **Quantum Industries** no menu de aplicativos ou use o atalho
  na área de trabalho deste computador. No terminal, execute `./Jogar.sh`.
- **Windows:** dê dois cliques em `Jogar.bat` na raiz do repositório. O
  `Jogar.exe` existente também continua disponível.

É necessário ter JDK 25. O lançador usa o Gradle Wrapper e abre o cliente normal,
sem entrar no mundo de preview, automatizar cliques ou impor limite de FPS.
Na primeira execução, o Gradle pode baixar dependências. No Linux, o script usa
`/mnt/dados/cache/quantum-gradle` quando esse volume existe e evita abrir outra
instância do cliente do projeto. `./Jogar.sh --check` verifica os pré-requisitos
sem abrir o Minecraft. Feche e reabra o jogo para carregar alterações no código.

## GitHub Actions

- [.github/workflows/ci.yml](../.github/workflows/ci.yml): push na main e todo pull request; checkout, Temurin 25, cache do Gradle, Python, build, migração de estudos, JAR de teste e relatórios de falha.
- [.github/workflows/compile.yml](../.github/workflows/compile.yml): reutiliza a definição de integração existente (sem remover o arquivo). Executa as seis suítes anteriormente obrigatórias: mecânica, dínamo hidráulico, conexões, QKS, engenharia pessoal e prospecção. Em PR apenas documental, o check `integration` permanece presente e relata que o escopo não requer servidor. Em push na main, execução manual e agendamento, a suíte roda integralmente.
- O job `extended-server` é adicional, semanal (segunda-feira às 06:00 UTC) e manual, com ensaio, cabos e localização. QKS e conexões já rodam no job integration nesses mesmos eventos, sem duplicar execuções.
- Os três harnesses adicionais usam `runServer` e mundos isolados; a inspeção estática não substitui teste headless. O ambiente de edição não permitiu execução local (Java 21 e clonagem indisponível). O job adicional está habilitado como validação experimental não obrigatória; se falhar, registre e corrija a causa antes de torná-lo um check obrigatório. Não há evidência de incompatibilidade gráfica que justifique comentar os scripts.
- Os previews de cliente continuam separados e não fazem parte das suítes headless. Não envie saves, tokens nem logs sensíveis como artefatos.

### Evidência histórica recente

- [PR #78, execução 241](https://github.com/Vizinho-hn/Quantum-Industries/actions/runs/46560623552): falha QKS, bloqueio residual da serraria elétrica.
- [PR #79, execução 245](https://github.com/Vizinho-hn/Quantum-Industries/actions/runs/46574758381): sucesso.
- [PR #80, execução 251](https://github.com/Vizinho-hn/Quantum-Industries/actions/runs/46579415498): sucesso.

Esses resultados pertencem aos heads dos PRs anteriores, não à nova configuração de CI. A nova configuração exige sua própria execução.

## Cache dos lançadores

Prioridade: `GRADLE_USER_HOME` já definido, depois `QI_GRADLE_CACHE`, depois o fallback anterior (`/mnt/dados/cache/quantum-gradle` no Linux se o volume existir, caso contrário `.local/gradle`; Windows usa `.local\\gradle`). `./Jogar.sh --check` continua verificando Java 25 e wrapper sem abrir o cliente.

## Higiene proposta (não executada)

- `Jogar.exe`: manter versionado até aprovação; distribuir binário de lançamento pelo GitHub Releases, com origem e checksum documentados. Os scripts continuam disponíveis.
- `graphify-out/graph.json` e `graphify-out/GRAPH_REPORT.md`: manter até aprovação; hoje são referências compartilhadas em AGENTS.md. Antes de retirar, documentar geração local reproduzível e revisar links. Após aprovação, `git rm --cached Jogar.exe` e `git rm -r --cached graphify-out/` retiram os arquivos do índice, não do disco. Ajustar .gitignore para ignorar os caminhos removidos (retirar exceções atuais). O histórico permanece intacto.
- Limpeza retroativa é operação separada e destrutiva: em clone dedicado e com backup, `git filter-repo --path Jogar.exe --path graphify-out/ --invert-paths` reescreve commits. Exige alinhamento da equipe, revisão de tags/branches, publicação forçada explicitamente autorizada e novos clones. Não executar nesta tarefa.
