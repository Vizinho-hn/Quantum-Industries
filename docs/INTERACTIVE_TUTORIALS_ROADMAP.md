# Tutoriais tridimensionais interativos do Códice

## Status

Implementação do piloto nativo aplicada, sem dependência do Create/Ponder. O canvas em tela cheia prioriza a composição da referência: roda-d'água média à esquerda, eixo QI horizontal à direita, suportes, canal e piso azul quadriculado. A cena inclui timeline de quatro etapas, telemetria, alvo de RPM, sentido e câmera por etapa; o overlay é enviado depois do render PiP para permanecer visível. Os modelos QKS e a física hidráulica existentes são reutilizados; a cena continua cliente-side. A validação visual final ainda precisa ser confirmada no jogo.

Decisão recomendada: criar um sistema nativo, pequeno e orientado a dados, integrado ao Códice, em vez de portar ou depender do Ponder do Create.

O piloto visual segue a referência mais recente: roda-d'água média e eixo mecânico da Era I. A serraria fica fora desta composição e pode ser demonstrada em uma cena posterior.

## 1. Objetivo

O Códice deve mostrar uma cena 3D real, isolada do mundo do jogador, com montagem animada, texto localizado, setas, destaques, controle de câmera e navegação por etapas.

O sistema precisa permitir, de forma reutilizável:

- colocar blocos e máquinas reais do Quantum Industries;
- montar uma instalação em etapas;
- explicar fluxos mecânicos, elétricos, térmicos e de fluidos;
- pausar, reiniciar e avançar ou voltar entre etapas;
- mostrar telemetria QKS e estados de funcionamento;
- conectar cada cena a uma ficha de máquina ou pesquisa;
- criar novas cenas sem duplicar renderização ou física.

As cenas são apenas apresentação. Elas não podem alterar blocos reais, inventários, progresso de pesquisa, reservas de máquina ou estados persistidos.

## 2. Investigação do Ponder

### 2.1 Arquitetura observada

O Ponder observado no branch `mc1.21.1/dev` separa:

- registro de cenas por mod;
- tags e componentes associados;
- um mundo de demonstração (`PonderLevel`);
- montagem por instruções em uma linha do tempo;
- instruções de mundo, câmera, efeitos e overlays;
- elementos de bloco, item e outros elementos visuais;
- localização por chaves de tradução.

O `PonderPlugin` registra cenas, tags e texto compartilhado. `PonderSceneRegistrationHelper` associa componentes a *storyboards*. `PonderScene` mantém um cronograma de instruções, o tempo atual/total, elementos visuais, câmera e transformações da cena. `SceneBuilder` fornece operações de atraso, câmera, base, blocos, overlays e efeitos; `PonderUI` apresenta a cena e os controles no cliente. `configureBasePlate`, `scaleSceneView` e `setSceneOffsetY` permitem manter a instalação na escala e posição corretas em relação à interface. Extensões específicas do Create usam classes de jogo como `KineticBlockEntity`, `PumpBlockEntity` e `FunnelBlockEntity` para modificar ou demonstrar a simulação.

O aprendizado visual importante não é portar essas classes: é compor a instalação em coordenadas de bloco sobre uma base comum, manter um enquadramento estável e programar a montagem na timeline. O piloto do QI usava os mesmos modelos QKS, mas os afastava por 12 unidades apesar de o cache QKS já fornecer geometria em espaço de bloco. Isso explica a aparência de miniaturas separadas observada na captura.

Fontes consultadas:

- [PonderSceneRegistrationHelper](https://raw.githubusercontent.com/Creators-of-Create/Ponder/mc1.21.1/dev/common/src/main/java/net/createmod/ponder/api/registration/PonderSceneRegistrationHelper.java)
- [SceneBuilder](https://raw.githubusercontent.com/Creators-of-Create/Ponder/mc1.21.1/dev/common/src/main/java/net/createmod/ponder/api/scene/SceneBuilder.java)
- [CreatePonderPlugin](https://raw.githubusercontent.com/Creators-of-Create/Create/mc1.21.1/dev/src/main/java/com/simibubi/create/foundation/ponder/CreatePonderPlugin.java)
- [CreateSceneBuilder](https://raw.githubusercontent.com/Creators-of-Create/Create/mc1.21.1/dev/src/main/java/com/simibubi/create/foundation/ponder/CreateSceneBuilder.java)

Esses arquivos correspondem a Minecraft 1.21.1 e não são uma implementação compatível com Minecraft 26.1.2.

### 2.2 Licença

O código da biblioteca Ponder é MIT, conforme o [LICENSE do Ponder](https://raw.githubusercontent.com/Creators-of-Create/Ponder/mc1.21.1/dev/LICENSE).

A licença do Create diferencia:

- código MIT;
- arquivos em `src/main/resources/assets/` como All Rights Reserved.

Isso está no [LICENSE.md do Create](https://raw.githubusercontent.com/Creators-of-Create/Create/mc1.21.1/dev/LICENSE.md).

Consequências:

- copiar classes pequenas sob MIT é tecnicamente possível, desde que a licença MIT e os avisos sejam preservados;
- não reutilizar texturas, modelos, animações, cenas, sons ou outros assets do Create;
- não transportar classes do Create se dependurem de API interna ou design do Create;
- adaptar apenas ideias gerais de organização de cenas e timeline, com implementação própria.

Uma revisão jurídica formal é recomendada antes de redistribuir qualquer trecho de código extraído, por menor que seja.

### 2.3 Dependências e compatibilidade

No branch consultado, Ponder 1.21.1 usa:

- Minecraft 1.21.1;
- NeoForge 21.1;
- Java 21;
- a API Flywheel compatível com o mesmo período;
- classes e nomes MCP anteriores a 26.1.2;
- tipos antigos como `ResourceLocation`, `PonderLevel` e APIs de renderização diferentes.

O projeto atual usa Minecraft 26.1.2, NeoForge 26.1.2.125, Java 25 e Gradle 9.2.1. O Create observado declara Ponder `1.0.92` para Minecraft 1.21.1 e Java 21.

Não há evidência de que essa variante execute no ambiente atual sem:

- port para APIs 26.1.2;
- reescrita da integração Flywheel/renderização;
- adaptação de registros, world, blocos, entidades e buffers;
- adaptação do Ponder World a mudanças de cliente/servidor;
- teste de compatibilidade de dependências transitivas.

Esse port seria uma integração externa rígida, não uma simples dependência no `build.gradle`.

### 2.4 Reutilização em relação à criação nativa

| Critério | Portar Ponder | Sistema nativo |
|---|---|---|
| Compatibilidade | Remota sem port não comprovado | API 26.1.2 já conhecida |
| Dependências | Flywheel/Ponder e configuração transitiva | Nenhuma nova dependência planejada |
| Integração visual | Estrutura própria pode competir com o PiP atual | Reutiliza o renderer PiP existente como canvas de tela cheia |
| Modelos | Requer adaptação de ativos e world | Reutiliza `QksModelCache` e modelos existentes |
| Física | Vínculo com entidades e cinética externa | Reutiliza QKS e matemática pura existente |
| Multiplataforma | Fabricação comum para 1.21.1, não demonstrada | Somente NeoForge 26.1.2 |
| Isolamento | `PonderLevel` pode ser adaptado | Estrutura declarativa pode ser estritamente cliente |
| Manutenção | API externa muda por versão | Implementação controlada pelo projeto |
| Licença de assets | Create assets ARR | Apenas assets próprios |

Conclusão: o port não é viável no horizonte atual. Criar um núcleo nativo é menor, mais previsível e não introduz concorrência de renderizadores ou física.

## 3. Infraestrutura já existente

O Códice já possui:

- tela por abas em [QuantumGuidebookScreen](../src/client/java/br/com/quantumindustries/client/QuantumGuidebookScreen.java);
- catálogo de fichas em [GuidebookCatalog](../src/main/java/br/com/quantumindustries/research/GuidebookCatalog.java);
- viewport 3D recortado por Picture-in-Picture;
- renderização de máquinas reais em [CodexMachinePreviewRenderer](../src/client/java/br/com/quantumindustries/client/codex/CodexMachinePreviewRenderer.java);
- estado específico do viewport em [CodexMachinePreviewState](../src/client/java/br/com/quantumindustries/client/codex/CodexMachinePreviewState.java);
- tema visual central em [CodexTheme](../src/client/java/br/com/quantumindustries/client/codex/CodexTheme.java).

O subsistema mecânico já fornece:

- modelo compilado e cache em [QksModelCache](../src/client/java/br/com/quantumindustries/client/kinetic/QksModelCache.java);
- geometria de ossos em [QksCompiledModel](../src/client/java/br/com/quantumindustries/client/kinetic/QksCompiledModel.java);
- estado de render em [QksRenderState](../src/client/java/br/com/quantumindustries/client/kinetic/QksRenderState.java);
- telemetria do servidor em [KineticSnapshot](../src/main/java/br/com/quantumindustries/mechanical/KineticSnapshot.java);
- integração de movimento em [KineticDynamics](../src/main/java/br/com/quantumindustries/mechanical/KineticDynamics.java);
- chaves e pivôs documentados no [padrão mecânico](MECHANICAL_CONNECTION_STANDARD.md).

Os ativos reais incluem modelos `.geo.json` da roda-d'água, eixo e serraria em `src/main/resources/assets/quantumindustries/geckolib/models/block/`.

O sistema nativo deve reutilizar esses componentes. Não deve criar um segundo solver QKS, um segundo cache de geometria ou uma cópia do renderer cinético.

## 4. Arquitetura proposta

### 4.1 Responsabilidades

| Componente | Responsabilidade |
|---|---|
| `TutorialCatalog` | localiza cenas, associa capítulos e define disponibilidade |
| `TutorialSceneDefinition` | descreve modelo, montagem, câmera, etapas e ações |
| `TutorialSceneRuntime` | controla tempo, etapa, pausa e reinício |
| `TutorialSceneRenderer` | renderiza blocos, modelos QKS e efeitos no viewport |
| `TutorialStep` | texto, duração, câmera, destaques e animações |
| `TutorialKineticPreview` | calcula ângulos demonstrativos com `KineticDynamics` |
| `TutorialTelemetryAdapter` | apresenta leitura declarativa ou um `KineticSnapshot` de demonstração |

Os nomes são propostas de implementação, não contratos já existentes.

### 4.2 Modelo declarativo

Cada cena será descrita por dados, preferencialmente JSON de recursos do cliente, mais uma classe Java opcional para registrar IDs ou extensões especiais.

Campos mínimos:

```text
id
chapterId
titleKey
era
basePlate
cameraInitial
cameraBounds
placements[]
steps[]
```

Cada colocação define:

- identificação do bloco ou modelo;
- posição relativa;
- orientação;
- montagem inicial;
- momento de aparição;
- bone ou eixo móvel associado;
- estado visual permitido.

Cada etapa define:

- `titleKey` e `bodyKey`;
- duração em ticks;
- posição e alvo da câmera;
- objetos destacados;
- setas e rótulos;
- ação cinética/elétrica/térmica/hidráulica;
- telemetria opcional.

Textos não podem conter inglês embutido no Java. Todos os títulos e descrições usam `pt_br.json` e `en_us.json`.

### 4.3 Timeline e controles

O runtime mantém:

- índice da etapa;
- tempo local da etapa;
- estado tocando/pausado;
- tempo normalizado;
- transformações interpoladas;
- posição da câmera alvo e atual;
- conjuntos de peças visíveis e destacados.

Controles do Códice:

- pausa/retomar;
- reiniciar cena;
- etapa anterior;
- próxima etapa;
- alvo de RPM e inversão do sentido;
- seleção direta da etapa;
- rotação por arrasto e reset da câmera;
- atalhos de teclado não devem entrar em conflito com busca ou fechar.

O botão “Ver funcionamento” abre a primeira etapa disponível da cena. Sem uma cena associada, a interface mantém o fallback atual sem erro.

### 4.4 Renderização

A cena usa o `PictureInPictureRenderer` já registrado, mas expande seu retângulo para a área inteira da tela e oculta temporariamente a navegação do tablet. O canvas de fundo é desenhado primeiro, o render PiP da instalação é submetido em seguida e os controles são desenhados por último para que não fiquem cobertos pela cena 3D. Assim o jogador vê uma instalação em escala de bloco, com espaço azul de simulação e controles sobrepostos; voltar restaura a ficha sem fechar o menu do Códice.

Partes estáticas usam modelos vanilla já associados ao bloco. A base azul é composta por estados de bloco renderizados, não colocados em um `Level`. Partes do QKS usam `QksModelCache` e `QksCompiledModel`, com centros, eixos, orientações e posições em coordenadas de bloco. A instalação piloto orienta a roda para que seu eixo local Z coincida com o eixo mundial X e mostra cinco segmentos adjacentes do eixo mecânico nessa mesma linha; a entrada hidráulica e os suportes usam blocos Minecraft renderizados, sem inserir estados em um mundo. O enquadramento permanece estável entre as etapas.

O tutorial compartilha a submissão dos ossos QKS (`submitQksBone`) com as prévias de máquinas. Não manter uma segunda cópia da travessia de bones ou da aplicação de pivôs.

O piloto não cria `BlockEntity` reais nem carrega um `PonderLevel`. Ele usa geometria e descrições locais. Os blocos não são inseridos em `ServerLevel` nem em `ClientLevel`.

### 4.5 Isolamento e segurança

Proibições rígidas:

- não chamar `KineticNetworkManager` com o mundo real ou criar blocos de demonstração no mundo;
- não alterar `SimpleContainer`, receitas, progresso ou estado de máquina;
- não usar `BlockEntity.save*`, `setChanged`, pacotes, crafting ou autorização de pesquisa;
- não criar `FakePlayer` para a cena;
- não usar inventários reais como entrada ou saída da animação;
- não persistir o estado da cena no servidor.

A cena é completamente cliente-side. Teclas e ações não enviam pacotes de conclusão.

Qualquer telemetria apresentada precisa estar marcada como valor demonstrativo ou derivada de uma cena controlada. O estado real não é necessário para reproduzir a animação.

### 4.6 Mecânica e telemetria

O piloto não implementa uma nova física. Ele usa:

- `HydraulicTorque.evaluateRim` com amostras locais de água ao redor do eixo mundial X, alinhado à orientação da roda no canvas;
- `KineticDynamics` para avanço matemático determinístico, usando inércia e arrasto da roda média;
- `QksModelCache` e os ossos existentes da roda e do eixo;
- telemetria da simulação local, identificada como demonstração;
- estados reais somente como referência, quando houver uma API segura no futuro.

O snapshot da demonstração não deve circular pelo codec de rede e não pode ser confundido com uma leitura da máquina real.

Para animações futuras:

- elétrica: estado de portas, fluxo FE, luz e carregamento declarativos;
- térmica: temperatura, calor e mudança de cor em modelo separado;
- fluidos: partículas e preenchimento declarativos, sem criar um `FluidTank` real;
- mecanismos especiais: osso ou geometria já existente, não uma simulação geométrica nova.

### 4.7 Aba de tutoriais

O Códice ganha uma integração na aba atual de fichas:

- cinco abas existentes permanecem com conteúdo e navegação conhecidos;
- uma aba ou filtro adicional “Tutoriais” pode listar cenas disponíveis;
- uma ficha de máquina mostra os tutoriais associados;
- o botão “Abrir tutorial” abre a cena correspondente;
- cenas bloqueadas por pesquisa continuam lendo o mesmo contrato do catálogo;
- tutoriais opcionais não bloqueiam receitas ou desbloqueios.

A relação inicial é:

- `mechanical_transmission` → piloto roda-d'água/eixo;
- `rotation_principles` → etapas de eixo e sentido;
- `hydraulic_power` e `water_moves_wheels` → fluxo da roda;
- futuras máquinas → uma lista própria no catálogo.

## 5. Plano incremental

### Fase 0 — Contrato e catálogo

Entregáveis:

- documento de formato de cena;
- IDs estáveis;
- associação cena → capítulo;
- chaves PT-BR/EN-US;
- controle de disponibilidade sem alterar pesquisa.

Aceite:

- nenhuma alteração no mundo ou pesquisa;
- fallback quando uma cena não existe;
- catálogos não duplicados.

### Fase 1 — Runtime mínimo

Entregáveis:

- etapa atual;
- pausa e reinício;
- próxima e anterior;
- controle de duração;
- atualização de câmera;
- destaque por lista de peças.

Aceite:

- reiniciar volta à montagem inicial;
- pausar congela câmera e movimento;
- avançar não muta estado real;
- fechar e reabrir não deixa partículas ou estado persistido.

### Fase 2 — Piloto visual

Entregáveis:

- cena com roda-d'água média, eixo mecânico e piso/canal em blocos Minecraft;
- geometria real QKS reutilizada;
- entrada de água animada e montagem progressiva do eixo;
- texto contextual, controle de câmera e visualização de fluxo;
- velocidade-alvo, inversão de sentido, pausa e navegação entre etapas.

Sequência proposta:

1. mostrar o canal e a roda-d'água;
2. animar o torque hidráulico e a rotação do rotor;
3. montar o eixo alinhado ao cubo na altura `y=8`;
4. ajustar RPM e inverter o sentido.

Aceite visual:

- altura da transmissão conforme o [padrão mecânico](MECHANICAL_CONNECTION_STANDARD.md);
- pivôs coaxiais;
- sem peças flutuantes ou z-fighting;
- tela de simulação ocupa o viewport inteiro, sem moldura/colunas do tablet;
- roda e eixo aparecem em escala visível, alinhados em blocos adjacentes sobre piso quadriculado e canal;
- rotação e entrada hidráulica respondem ao alvo e à inversão, sem alterar um mundo real;
- câmera legível em diferentes proporções, incluindo 672×376 virtual;
- controles da cena ficam sobre o canvas e voltar retorna à mesma ficha;
- PT-BR e EN-US revisados em escala real.

### Fase 3 — Telemetria e estados

Entregáveis:

- painel compacto de RPM, torque líquido, carga, sentido e estado;
- atraso controlado pela timeline;
- estados avançando, pausado, sem fonte e sobrecarga;
- telemetria sempre identificada como demonstração.

Aceite:

- valores coerentes com `KineticDynamics`;
- parada não mostra produção;
- coasting não cria trabalho;
- nenhuma telemetria real é alterada pela cena.

### Fase 4 — Generalização

Entregáveis:

- ações de elétrico, térmico e fluido;
- itens e partículas de exemplo;
- montagem de multibloco;
- atalhos declarativos para novos tipos;
- teste de criação de uma cena sem código específico no renderer.

Aceite:

- pelo menos uma cena nova usa somente dados;
- sem duplicar caches ou solvers;
- cenas não conhecidas usam fallback seguro.

## 6. Formato de implementação recomendado

Recomenda-se começar com dados em Java/Packed JSON e evoluir para JSON apenas após estabilizar o piloto.

Ordem recomendada:

1. `TutorialCatalog` em recursos locais;
2. `TutorialSceneDefinition`;
3. runtime por tempo de etapa;
4. integração de `QksModelCache`;
5. overlays e setas no `GuiGraphicsExtractor`;
6. telemetria declarativa;
7. leitura de novos tipos por extensão controlada.

Não criar uma linguagem de script genérica antes do piloto. JSON deve representar montagem, câmera e conteúdo, não código arbitrário. Efeitos personalizados continuam em classes Java pequenas.

## 7. Integração com o Códice

O piloto integra-se ao fluxo atual do Códice:

- “Ver funcionamento” e “Abrir tutorial” iniciam a cena do capítulo de transmissão mecânica;
- o mesmo `PictureInPictureRenderer` usa limites da tela inteira enquanto a cena está ativa;
- a interface mostra telemetria no canto superior esquerdo e um dock inferior com etapa, texto contextual, slider de RPM e controles;
- os controles oferecem pausa, reinício, anterior/próxima, seleção direta da etapa, rotação por arrasto, câmera predefinida por etapa, reset da câmera, alvo de RPM e inversão;
- a cena é cliente-side; sua base é renderizada e não colocada no mundo.

O método [submit3dPreview](../src/client/java/br/com/quantumindustries/client/QuantumGuidebookScreen.java) submete a cena ao mesmo renderer PiP, usando os limites do viewport inteiro enquanto o tutorial está ativo. O piso e o canal são modelos de blocos renderizados, não colocados em um `Level`. O renderer reutiliza os modelos QKS; a timeline usa `HydraulicTorque` e `KineticDynamics` com constantes da roda média, sem criar entidades ou estado de máquina.

Ainda pendente: confirmar visualmente escala, enquadramento, alinhamento e legibilidade no jogo. Depois da revisão do piloto, mover definições de cenas para um catálogo reutilizável e expandir destaques sincronizados à timeline. A serraria permanece uma extensão posterior, não parte desta composição.

## 8. Riscos

| Risco | Mitigação |
|---|---|
| Divergência entre cena e máquina real | Usar os mesmos modelos, pivôs e estados existentes |
| Duplicação de física | Somente `KineticDynamics` ou dados declarativos no piloto |
| Duplicação de renderização | Reutilizar `submitQksBone` e o cache de modelos QKS |
| Mundo real alterado pela cena | Nenhum `Level`, entidade, inventário ou estado persistido é modificado |
| UI difícil no tablet | Proporções 672×376 e controles compactos |
| Conteúdo difícil de localizar | Chaves translatáveis para PT-BR/EN-US |
| Dependências externas incompatíveis | Não portar Ponder; nenhuma dependência nova no piloto |
| Confusão entre telemetria real e simulada | Rótulo “Demonstração” e formato exclusivo da cena |
| Escopo visual inflado | Aprovar apenas o piloto antes de padronização em lote |

## 9. Verificação proporcional

O piloto precisa de:

- teste de contrato para catálogo, etapas e isolamento;
- teste unitário da timeline;
- teste do cache/recurso da cena;
- revisão de modelos e pivôs;
- QA in-game do Códice;
- comparação PT-BR/EN-US;
- teste do caderno em mundo real, verificando que fechar a cena não modifica o mundo.

Comandos pertinentes conforme o projeto:

- `python3 -m unittest discover -s tests -p 'test_*.py' -v`
- `bash ./gradlew --no-daemon verifyLegacyResearch`
- `bash tools/verify-mechanical.sh`
- `bash ./gradlew --no-daemon build`

Para o piloto visual, executar o preview ou QA in-game só após haver implementação. O Blockbench não substitui validação dentro do Minecraft.

## 10. Critérios de decisão final

A arquitetura nativa só deve avançar além do piloto se os seguintes critérios forem atendidos:

- o usuário compreende a montagem sem abrir outra tela;
- o modelo se parece com a máquina real;
- pausa e reinício são estáveis;
- nenhuma alteração ocorre no mundo real;
- a cena reutiliza os modelos e o núcleo mecânico existentes;
- a criação da segunda cena não exige copiar renderização;
- PT-BR e EN-US têm a mesma estrutura;
- o custo de atualização da UI é aceitável em 20 TPS.

Se houver necessidade futura de importar Ponder, ela deve começar por um protótipo isolado na versão Minecraft 26.1.2. O piloto não deve depender dessa decisão.
