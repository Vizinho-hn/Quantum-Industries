# ☄️ Quantum Industries — Roadmap Mestre até o Quantum Computer

> Este roadmap reúne as linhas de trabalho do mod e indica o que já existe no protótipo. A progressão industrial segue recursos, processos e infraestrutura. Estudos e experimentos formam um percurso científico paralelo. Veja o [documento de design](GDD_QUANTUM_INDUSTRIES.md) e a [discussão na issue #25](https://github.com/Vizinho-hn/Quantum-Industries/issues/25).

> Consulte também [Atlas Industrial](atlas-industrial/index.html) · [Roteiro narrativo](atlas-industrial/ROTEIRO.md).

A experiência parte de uma descoberta misteriosa e evolui para uma rede industrial capaz de reconstruir **matérias-primas** a partir de estoques elementares e fabricar **itens complexos pelas máquinas**, atendendo pedidos no estilo AE2.

## Legenda de acompanhamento

- `[x]` = já documentado como existente no protótipo (ainda sujeito a teste de regressão).
- `[ ]` = planejamento / implementação ou validação pendente.
- Cada caixa do GitHub é **clicável** ao editar este Markdown (ou por permissões adequadas no fluxo de issues). O diagrama Mermaid é navegável pela estrutura do documento; os checkboxes abaixo são a fonte de verdade do progresso. Não presumir que Mermaid por si armazena estado.
- [Abrir painel interativo local](../docs/ROADMAP_INTERATIVO.html) (se hospedado como site estático; links a HTML em `github.com` não executam scripts). O HTML pode ser aberto localmente para checkboxes persistentes no navegador.

## Linhas de trabalho

As setas ligam recursos e integrações previstas para as máquinas e os projetos. A introdução pelo Códice e a exploração científica podem ocorrer em paralelo.

```mermaid
flowchart TB
  INTRO["Quantum Vault e Códice"]
  BASE["Oficina, minérios e refino"] --> ENERGY["Geração, distribuição e calor"]
  BASE --> MATTER["Banco Atômico e reconstrução de matérias-primas"]
  ENERGY --> ATM["Coleta e separação atmosférica"]
  ENERGY --> CONTROL["Sinais, controle e pneumática avançada"]
  ATM --> MATTER
  QUARTZ["Piloto de caracterização de quartzo"] --> MATTER
  REDESIGN["Remodelação do Analisador de Materiais · Era 3"]
  MATTER --> COMPUTER["Quantum Computer"]
  CONTROL --> COMPUTER
  COMPUTER --> REQUEST["Pedidos, autocrafting e automação"]
  classDef current fill:#155e44,color:#fff,stroke:#68d391,stroke-width:1px
  classDef planned fill:#173250,color:#fff,stroke:#67a8dc,stroke-width:1px
  class INTRO,BASE,ENERGY,QUARTZ current
  class CONTROL,ATM,MATTER,REDESIGN,COMPUTER,REQUEST planned
```

### Fluxo de conhecimento

```mermaid
flowchart LR
  OBS["Observação ou análise"] --> EVID["Evidência positiva, negativa ou inconclusiva"]
  EVID --> RECORD["Registro individual validado pelo servidor"]
  RECORD --> STUDY["Estudo aplicado opcional"]
  RECORD --> DOC["Ficha ou dados científicos"]
  INPUTS["Ingredientes e componentes"] --> CRAFT["Fabricação"]
  CRAFT --> OPERATE["Operação com recursos e condições físicas"]
```

## 0. Prólogo e introdução — meteoro e Quantum Vault

O **Quantum Vault** já aparece perto da primeira entrada elegível no Overworld e oferece o **Códice Quantum Industries**. Também é possível fabricar o Códice. A ampliação narrativa do evento continua em planejamento.

- [ ] Definir a cena de chegada: **um meteorito cruza o céu e atinge um local seguro próximo ao spawn**, uma vez por mundo; a sequência é cosmética, sem explosão destrutiva real.
- [ ] Expandir a estrutura da **Cratera de Origem** com o cofre próprio do mod.
- [ ] Ampliar a introdução do Códice com narrativa breve, índice e uma primeira atividade opcional.
- [ ] Permitir **recompensa individual por jogador** ao interagir com o cofre compartilhado; nunca restringir o início ao primeiro jogador do servidor.
- [ ] Guiar a localização da cratera e a leitura do Códice. Apresentar receitas de oficina, transmissão e Dínamo como exemplos de uso.
- [ ] Salvar `meteor_event_generated`, posição da cratera e `player_onboarding_progress` no servidor; evento idempotente em reload e com acesso seguro ao manual.
- [ ] Proteção: não destruir construções, evitar áreas protegidas/estruturas perigosas, sem incêndio real, proteção contra duplicação e coordenadas recuperáveis.
- [ ] Mundo antigo: habilitação explícita ou estrutura alternativa, sem impacto automático em bases construídas; comando de recuperação e alternativa para livro perdido.
- [ ] Acessibilidade: efeitos visuais/sonoros opcionais, waypoint configurável, possibilidade de iniciar tutorial sem animação.
- [ ] Testar solo, servidor, duas entradas simultâneas, save/reload e mundo legado.

O primeiro recorte do prólogo propõe uma cratera com cofre e cinco etapas do tutorial. A cena do meteorito em voo fica para uma etapa de acabamento.

## 1. Oficina mecânica e transmissão

- [x] Oficina mecânica com serraria, transmissão, roda-d'água e Dínamo Manual.
- [x] Bancada de Engenharia Mecânica e Estação de Engenharia Industrial abrem em Projetos. Os estudos opcionais ficam em **Documentos → Abrir arquivo científico**.
- [ ] Validar a fabricação dos componentes, a instalação da transmissão e a primeira geração no Dínamo em sobrevivência.
- [ ] Verificar inventários, rede, acesso multiplayer e migração de saves.
- [ ] Vincular exemplos de aplicação do Códice às receitas e aos processos vigentes.

## 2. Calor, eletricidade e integração industrial

- **Ramo A — Termometria e Termodinâmica (QTS).** Recozimento, transferência de calor, hidrostática, peristáltica e processos químicos aplicados.
- **Ramo B — Eletrostática e Eletrodinâmica (QES).** Indução a partir do Dínamo Manual, armazenamento galvânico, distribuição, controle de carga, instrumentação e geração industrial.
- **Integração Industrial.** Efeito Joule associa indução, trefilação e transferência de calor a um estudo opcional sobre a Fornalha Elétrica. A faixa também reúne a Fundidora de Ligas Elétrica, a conformação eletromecânica, a piezoeletricidade e o transporte pneumático existente.

O Códice oferece leituras opcionais associadas aos estudos. Veja a [arquitetura dos sistemas físicos](PHYSICS_SYSTEMS_ARCHITECTURE.md).

- [x] Acumulador galvânico, prensa eletromecânica e início da distribuição elétrica documentados no README.
- [ ] Confirmar em gameplay geração, consumo, gargalos, redes e compatibilidade de saves.
- [ ] Introduzir ferramentas de medição para experimentos de condutividade, magnetismo e eletricidade.
- [ ] Preparar infraestrutura de alimentação para química, aquecimento e máquinas instrumentais.
- [ ] Definir padronização de consumo por operação para futuras fábricas e balanceamento.

## 2A. Linha transversal — Ciência Aplicada ao Cotidiano (Dr. Stone como inspiração)

O esforço acompanha o benefício. Melhorias cotidianas usam recursos simples. Equipamentos industriais podem exigir vários processos, e tecnologias avançadas dependem de infraestrutura. Investigações curtas e descobertas de conveniência oferecem atividades opcionais.

### Pequenas melhorias reais de gameplay

- [ ] Avaliar conteúdo opcional sobre **Moagem de Grãos**, reaproveitando o catálogo existente.
- [ ] **Moedor Manual** de início de jogo, alimentado por trabalho mecânico.
- [ ] **Farinha** como ingrediente culinário e **Pão Melhorado** com ganho de saturação ou rendimento balanceado.
- [ ] Fazer **Moedor Elétrico** apenas como evolução de velocidade/automação, sem redescobrir moagem.
- [ ] Permitir que a ciência de redução de partículas também beneficie processamento de minérios, mas exigir equipamentos adequados à matéria-prima.
- [ ] Criar lista de pequenas melhorias adicionais **somente se houver benefício concreto** (fornos, recipientes, filtros).

### Óptica e vidraria

- [ ] Vidro → lentes/prismas/vidraria → instrumentos científicos.
- [ ] Avaliar usos de lentes e vidraria em instrumentos. Os níveis do piloto de quartzo estão descritos na linha de caracterização de materiais.
- [ ] Manter material, precisão e aplicações como requisitos; evitar uma árvore enorme exclusiva de lentes.

### Experimentos com variáveis controladas, sem burocracia

- [ ] Nível básico: escolher material e método.
- [ ] Nível intermediário: variar **um parâmetro**, comparar 2–3 condições com observações claras.
- [ ] Nível avançado: poucas variáveis relevantes, com modo guiado e exploração opcional.
- [ ] Descobertas únicas por jogador; fabricação repetida ocorre pelas máquinas sem refazer experimento.
- [ ] Testar tempo médio de descoberta, clareza e desistências para evitar sistemas massivos.

### Projetos Científicos — apresentação sobre a árvore existente

- [ ] Prototipar um painel que **agrupa pesquisas e receitas existentes**, sem criar outra árvore.
- [ ] Projeto cotidiano opcional: **Primeira Padaria Mecanizada**.
- [ ] Projeto de maior duração: **Primeira Rede de Comunicação**.
- [ ] Projeto narrativo opcional: **Decifrar o Sinal do Meteorito**, revisitado com MK1/MK2/MK3/Quantum Computer.
- [ ] Reusar eventos e registros existentes, com validação do servidor.

### Rede de Descobertas legível

- [ ] Usar relações entre propriedades e aplicações como estrutura interna, **não um grafo gigantesco na tela**.
- [ ] Caderno mostra observação, uso atual e no máximo 1–2 possibilidades relevantes.
- [ ] Usos adicionais por clique, filtros e busca; mostrar informação conforme o jogador avança.
- [ ] Algumas descobertas só trazem conforto, rendimento ou conveniência — isso é um resultado válido.

## 3. Linha transversal — recursos, química e metalurgia

- [ ] Auditar receitas: dependências sem fonte de obtenção e itens sem propósito.
- [ ] Priorizar **cassiterita → estanho**, **esfalerita → zinco**, fontes de enxofre e outros minerais conforme necessidade; manter cobre/quartzo vanilla.
- [ ] Implementar cobre + estanho → **bronze** e cobre + zinco → **latão**, com proporções adequadas ao sistema de unidades do jogo.
- [ ] Definir britagem/refino/fundição como processos em etapas, ao invés de forçar tudo em forno vanilla.
- [ ] Criar líquidos/reagentes relevantes, incluindo HCl diluído para teste de carbonatos.
- [ ] Separar conceitos: fluido **de cor âmbar** não exige existência de item **âmbar**; este só entra se tiver receita e origem.
- [ ] Exibir entradas/saídas de cada processo no manual; assegurar loop de survival completo.
- [ ] Testar economia: produção, subprodutos, energia e ciclos de conversão sem duplicação.

## 4. Ondas, pneumática avançada e atmosfera

**Planejamento.** O QWS cobre ondas, ressonância, sinais e eletrônica. O QPS amplia a pneumática com pressão, vazão e compressão.

- [ ] Estender a termodinâmica a sistemas industriais com gases, pressão, volume e temperatura.
- [ ] Máquinas térmicas: compressores, trocadores, sistemas de rejeição de calor.
- [ ] Refrigeração industrial: expansão, ciclos e resfriamento.
- [ ] Desenvolver **engenharia criogênica** para liquefação e destilação. Estudos opcionais podem usar experimentos e evidências para explicar esses processos.
- [ ] Relacionar os conceitos térmicos a motores, caldeiras, turbinas, reatores e refrigeração.

### 🌫️ Coletor Atmosférico e separação

A [linha jogável inicial](DO_GRAO_AS_ESTRELAS.md#a-linha-de-ar) combina coleta e filtragem, transporta misturas em cilindros e separa lotes numa coluna de dois blocos. O resfriamento usa uma base fria e custo em FE. A simulação de pressão, pureza e vazão contínua continua no planejamento.

```mermaid
flowchart LR
  DIM["Dimensão: perfil atmosférico"] --> COLL["Coletor atmosférico"]
  COLL --> RAW["Tanque de mistura bruta"]
  RAW --> PURE["Filtragem / purificação"]
  PURE --> COMP["Compressão + refrigeração"]
  COMP --> CRYO["Separador criogênico"]
  CRYO --> GAS["Tanques de gases separados"]
  GAS --> USE["Processos químicos / industriais"]
  GAS --> DIS["Dissociação avançada"]
  DIS --> AT["Banco Atômico"]
  THERM["Infraestrutura térmica"] --> COMP
  THERM --> CRYO
```

- [x] Coletor extrai **mistura**, nunca átomos diretamente.
- [x] Perfis atmosféricos orientados a dados por dimensão (Overworld, Nether, End e dimensões modded).
- [ ] Overworld inspirado na Terra (N₂, O₂, Ar, traços de CO₂); Nether/End são **ficção declarada pelo mod**.
- [x] Tentar coletar em dimensão sem atmosfera deve exibir impedimento, não gerar gás padrão.
- [ ] Balancear **custo total maior** de operação em dimensões avançadas, com máquinas, filtros, riscos e infraestrutura; não é lei física universal.
- [ ] O separador criogênico depende de resfriamento e compressão adequados. A separação industrial de N₂ e O₂ usa níveis de temperatura e pressão próprios.
- [ ] Reservatórios, pureza, vazão, FE/t, recuperação pós-restart e testes anti-dupe.
- [ ] Dissociação molecular **posterior**: N₂ ou O₂ não são estoques de átomos livres.

## 5. Caracterização de materiais e engenharia quântica

- [x] Piloto de **quartzo** acessível em **Documentos → Abrir arquivo científico → Relatório de Pesquisa → Análise de quartzo**. O MK1 faz a triagem e registra um resultado inconclusivo. O MK2 identifica o quartzo por difração. O MK3 registra composição e estrutura, com pureza desconhecida. A Bancada de Engenharia Mecânica e a Estação de Engenharia Industrial oferecem MK1. MK2 e MK3 requerem a estação industrial, e MK3 exige **Caracterização Atômica**.
- [x] **Blueprint Material** versionado do quartzo, exportável após MK3. Grafite e diamante são casos de referência para validação de estrutura. A Planta Industrial é o documento do arranjo de uma instalação. Veja [caracterização e blueprints](MATERIAL_BLUEPRINTS.md).
- [x] **Analisador de Materiais** na Era III com ID próprio, filme de difração, cinco materiais e coexistência com o bloco legado.
- [ ] Avaliar propostas de caracterização avançada como espectroscopia óptica ou Raman, magnetismo, composição elementar e estrutura molecular ou cristalina. Esses métodos são opções de design, independentes do piloto existente.
- [ ] Modelar limites de detecção, pureza e evidência insuficiente. Preservar os registros do jogador e a compatibilidade dos IDs legados.

## 6. Matéria programável

- [ ] `MaterialRegistry` / `MaterialBlueprintRegistry` orientados a dados.
- [x] **Decompositor** recupera equivalentes de oito materiais e devolve os cilindros de oxigênio vazios.
- [x] **Banco Atômico** registra C, O, Si, Fe, Cu e Sn separadamente em unidades inteiras normalizadas pela fórmula do jogo.
- [x] **Matter Assembler** reconstrói **matérias-primas** suportadas a partir dos blueprints. A operação usa estoque, energia e tempo.
- [ ] Evitar EMC universal, matérias-primas sem limites e receitas que produzem recursos infinitos.
- [ ] Reserva/debito atômico de estoque, dados de rede sob autoridade do servidor, testes anti-duplicação e multiplayer.
- [x] Cobre em lingotes e estanho do banco passam pelo cadinho e pelo torno para formar engrenagens de bronze.

## 7. Quantum Computer e automação autônoma

- [x] `QuantumComputer` com estoque físico, saldos da rede e documentos instalados no banco.
- [x] Pedidos de 29 produtos em quatro quantidades. Planejamento da próxima unidade e seleção de rota por custo de energia.
- [x] Fila persistente e retomada após reinício. A estação retém o lote físico, consome energia por tick e guarda a produção se o cabo se partir. O planejador rejeita caminhos cíclicos.
- [ ] Medir a retomada com clientes remotos e carga parcial de regiões distantes.
- [x] [Encomenda da Bússola Estelar](DO_GRAO_AS_ESTRELAS.md#a-primeira-encomenda) executada em máquinas físicas. O Banco Atômico supre matérias-primas.
- [x] Reposição automática de uma referência e conexão com coleta, processamento, cadinho e banco.
- [ ] Integração de pedidos com tanques de fluidos e gases a granel.
- [ ] Análise instrumental integrada de alto nível, conforme a capacidade dos equipamentos e os dados disponíveis.
- [ ] Balanceamento: produção rápida de matéria-prima somente com infraestrutura e energia endgame.
- [ ] **Nota científica:** controle industrial poderia ser feito por computadores clássicos; “quântico” é identidade futurista do mod, não promessa de vantagem quântica real.

## Marcos de entrega e dependências

| Marco | Valor demonstrável | Depende de |
|---|---|---|
| MC — Ciência cotidiana | Moedor manual → farinha → pão melhorado; óptica e experimentos compactos | M1, materiais básicos |
| M0 — Prólogo vertical | Cratera + cofre + livro com primeiro tutorial | persistência, bloco, loot individual |
| M1 — Oficina mecânica | Componentes → transmissão → primeira geração no dínamo | base atual, testes |
| M2 — Recursos reais | Estanho, zinco, bronze e latão obtíveis | geradores, receitas, máquinas |
| M3 — Termodinâmica | Compressor, trocador de calor e refrigeração em operação | energia e infraestrutura |
| M4 — Atmosfera | Gás bruto → gás separado no Overworld | M3 |
| M5 — Piloto de quartzo | Quartzo inconclusivo → identificado → blueprint | estações, estudo Caracterização Atômica para MK3 |
| M6 — Banco Atômico | Decompor e reconstruir uma matéria-prima | M2, M5 |
| M7 — Rede piloto | Pedido de engrenagem usa estoque + fundição | M6, automação |
| M8 — Quantum Computer | Request multiestágio, retomável, sem duplicação | M4, M7 |

## Critérios gerais de aceite

- [ ] Registros científicos respeitam a capacidade de cada método e as evidências obtidas.
- [ ] Sem matéria universal ou criação de itens complexos pelo Banco Atômico.
- [ ] Energia, massa, vazão, composição dimensional e pureza balanceadas com consistência.
- [ ] Tutorial recuperável em multiplayer, sem destruição involuntária de saves/estruturas.
- [ ] Conhecimento é **individual**, máquinas e rede são **compartilháveis conforme permissões**.
- [ ] Verificar migração dos registros de ensaio e estudos legados e preservar IDs de bloco e item.
- [ ] Testes automatizados para reload, jobs, sincronização, quebra de blocos e tentativas de duplicação.

## Referências internas

- [README](../README.md) · [Arquitetura](ARCHITECTURE.md) · [Sistema de pesquisa](RESEARCH_SYSTEM.md)
- [Compatibilidade dos ensaios legados](design/bancada-de-ensaio/README.md) · [Integração científica](SCIENTIFIC_RESEARCH.md)
- [Discussão de progressão e banco de matéria: #25](https://github.com/Vizinho-hn/Quantum-Industries/issues/25)