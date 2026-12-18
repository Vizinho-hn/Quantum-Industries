# Caracterização de materiais e blueprints

## Como analisar quartzo

Abra uma estação de engenharia e siga **Documentos → Abrir arquivo científico → Relatório de Pesquisa → Análise de quartzo**. Os três níveis registram resultados diferentes para o mesmo material. Eles têm seu próprio histórico, separado dos 52 ensaios empíricos do [Analisador de Materiais legado](design/bancada-de-ensaio/README.md) e dos 14 perfis instrumentais.

| Nível | Equipamento e requisitos | Resultado |
| --- | --- | --- |
| MK1 | Bancada de Engenharia Mecânica ou Estação de Engenharia Industrial, com quartzo e papel | Triagem inconclusiva |
| MK2 | Estação de Engenharia Industrial, com quartzo e papel | Identificação pelo padrão de difração |
| MK3 | Estação de Engenharia Industrial, estudo **Caracterização Atômica**, quartzo, papel, diamante e fragmento de ametista | Fórmula `SiO2` e estrutura trigonal. Pureza desconhecida |

Em sobrevivência, MK1 e MK2 gastam um papel cada e preservam o quartzo. MK3 gasta um de cada insumo da operação. O estudo **Caracterização Atômica** (`atomic_characterization`) é um passo separado dentro da árvore. Pede os ensaios mecânico do quartzo e de inspeção do diamante, depende de piezoeletricidade, proteção de carga, tratamento térmico e metalurgia de ligas, e consome três quartzos, um diamante, dois fragmentos de ametista e um papel. A árvore ainda o agrupa na categoria legada **Era IV**.

Depois de concluir o MK3 e com um slot livre, use **Exportar blueprint material** na Estação de Engenharia Industrial. O servidor exige o estudo e permite uma emissão por jogador. Os estágios e o histórico de exportação ficam no dado persistente `quantum_material_characterization_v1`. O registro inconclusivo do MK1 permanece depois dos níveis seguintes. `AssayEvents.clone` copia os registros do jogador ao recriar sua entidade. O capítulo de **Caracterização Atômica** no Códice mostra o progresso individual.

## Formato do blueprint material

O **Blueprint Material** (`quantumindustries:material_blueprint`) descreve uma matéria-prima caracterizada. A versão 1 guarda ID do material, versão, proporções elementares inteiras, base atômica, estrutura, estado da pureza e ID da evidência. A **Planta Industrial** (`quantumindustries:engineering_blueprint`) vem de [um projeto de engenharia](ENGINEERING_B1.md) e representa o arranjo de uma instalação.

O fluxo de exportação disponível gera o blueprint de quartzo, com `Si: 1, O: 2` e base de três átomos por unidade de fórmula. O código também define registros de referência para grafite e diamante, ambos com `C: 1` e base de um átomo. Eles distinguem as estruturas `hexagonal_layered` e `cubic_diamond`. A pureza dos três registros permanece `unknown`.

Leitores rejeitam versões desconhecidas, fórmulas incompletas, elementos incompatíveis com o material, estruturas incorretas, bases desbalanceadas e evidências ausentes. A validação também exige que a soma dos coeficientes de uma unidade de fórmula seja igual à base declarada.

## Banco Atômico

O [banco físico de três blocos](DO_GRAO_AS_ESTRELAS.md#arquivo-de-matéria) usa os registros de material e o contrato de balanço. O Analisador de Materiais grava filmes para cobre, estanho, ferro, grafite e diamante. As análises preservam a amostra. A rota de exportação de quartzo permanece no piloto MK3.

- Estoques e proporções usam unidades inteiras normalizadas por elemento. Uma unidade representa a parcela daquele elemento na fórmula do jogo. Uma unidade de fórmula de quartzo exige um átomo de silício e dois de oxigênio.
- A entrada requer blueprint completo e versão suportada, quantidade positiva de unidades de fórmula e estoque suficiente de cada elemento. O estoque mantém os materiais excedentes.
- `MaterialBankContract.plan` valida sem alterar o estoque e recebe também o crédito de FE disponível. Blueprint incompleto ou incompatível com composição ou estrutura do ID, estoque negativo, falta de elementos, crédito insuficiente, overflow ou quantidade zero rejeitam o plano sem débito.
- O custo operacional de referência é 100 FE por átomo reconstruído, equivalente a 300 FE por unidade de fórmula de quartzo. Esse é o piso do contrato. Cada máquina cobra os FE e o tempo da receita ativa.
- Cada unidade de fórmula aprovada gera uma unidade do item de matéria-prima do blueprint. A lista aceita cobre, estanho, ferro, quartzo, pó de grafite e diamante. Itens complexos permanecem sob as receitas e máquinas industriais existentes.

`MaterialBlueprintCheck` cobre proporção, conservação de sobra, custo, crédito de FE, rejeição de dados incompletos, composição incompatível com o ID e o caso de grafite e diamante com composição igual e estrutura distinta.