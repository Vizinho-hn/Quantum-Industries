# Caracterização de materiais e blueprints

## Níveis de análise

Os níveis de caracterização material são independentes dos tiers da Estação de Engenharia e dos registros instrumentais atuais. Os identificadores persistidos dos 52 ensaios empíricos e dos 14 perfis instrumentais permanecem inalterados.

O piloto usa o Analisador Científico existente. MK1 pode ser executado no Tier 1 e deixa um resultado explicitamente inconclusivo. MK2 requer o Tier 2 e identifica a amostra de quartzo pelo padrão de difração característico. MK3 requer o estudo `atomic_characterization`, classificado na Era IV, além do Analisador Tier 2. O estudo pede os ensaios mecânico do quartzo e de inspeção do diamante, depende de piezoeletricidade, proteção de carga, tratamento térmico e metalurgia de ligas, e consome três quartzos, um diamante, dois fragmentos de ametista e papel.

Cada etapa pede quartzo e papel. MK1 e MK2 preservam a amostra. MK3 também consome o quartzo, um diamante de referência e um fragmento de ametista. O resultado registra `SiO2`, estrutura trigonal e pureza desconhecida. O campo de pureza permanece desconhecido porque o piloto não mede pureza.

Os estágios são mantidos separadamente no dado persistente do jogador `quantum_material_characterization_v1`. O resultado inconclusivo de MK1 continua registrado depois dos níveis seguintes. `AssayEvents.clone` copia o registro quando o jogador morre. A operação e a exportação passam pelo servidor, com validação de alcance, bloco, estudo e pagamento no menu da bancada. O capítulo de Caracterização Atômica no Códice sincroniza MK1, MK2, MK3 e a exportação com esse registro individual.

## Formato do blueprint material

O item `quantumindustries:material_blueprint` representa caracterização de matéria-prima. Ele tem um registro separado da `Planta Industrial`, que continua descrevendo uma instalação física. A versão 1 inclui ID do material, versão, mapa de proporções elementares em números inteiros, base atômica, estrutura, estado da pureza e ID da evidência que produziu a caracterização.

Para o quartzo, o mapa é `Si: 1, O: 2`, com base 3 átomos por unidade de fórmula. Grafite e diamante usam `C: 1`, base 1, e guardam respectivamente `hexagonal_layered` e `cubic_diamond`. Assim, materiais com a mesma composição e proporções têm registros estruturais diferentes. A pureza dos três blueprints permanece `unknown`.

Leitores devem rejeitar versões desconhecidas, fórmulas incompletas, elementos não reconhecidos para o material, estrutura incompatível, base desbalanceada ou evidência ausente. A validação atual também garante que o blueprint descreve uma unidade de fórmula com a soma dos coeficientes igual à base declarada.

## Contrato futuro do Banco Atômico

- Estoques e proporções usam unidades inteiras normalizadas por elemento. Uma unidade representa a parcela daquele elemento na fórmula do jogo. Uma unidade de fórmula do quartzo exige um átomo de silício e dois de oxigênio. Não há arredondamento nem unidades fracionárias.
- A entrada requer blueprint completo e versão suportada, quantidade positiva de unidades de fórmula e estoque suficiente de cada elemento. Materiais excedentes permanecem no estoque.
- A fronteira `MaterialBankContract.plan` valida sem mutação e recebe também o crédito de FE disponível. Blueprint incompleto ou incompatível com composição/estrutura do ID, estoque negativo, falta de elementos, crédito insuficiente, overflow ou quantidade zero rejeitam o plano sem débito.
- O custo operacional de referência é 100 FE por átomo reconstruído, isto é, 300 FE por unidade de fórmula de quartzo. É um parâmetro inicial de balanceamento, aplicado apenas se o Banco Atômico for implementado.
- Cada unidade de fórmula aprovada gera uma unidade do item de matéria-prima registrado no blueprint. A lista inicial aceita quartzo, pó de grafite e diamante. Itens complexos permanecem sob as receitas e máquinas industriais existentes.

`MaterialBlueprintCheck` valida proporção, conservação de sobra, custo, crédito de FE, rejeição de dados incompletos, composição incompatível com o ID e o caso de grafite e diamante com composição igual e estrutura distinta. O Banco Atômico não está implementado nesta etapa.
