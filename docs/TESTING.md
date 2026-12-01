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
