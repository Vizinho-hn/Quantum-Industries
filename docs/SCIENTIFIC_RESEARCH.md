# Estudos, evidências e relatórios

Os estudos fazem parte do [sistema opcional de pesquisa](RESEARCH_SYSTEM.md). Abra **Documentos → Abrir arquivo científico** em uma das estações de engenharia. A Bancada de Engenharia Mecânica aceita os estudos de fundamentos que a interface agrupa em **Era I**. A Estação de Engenharia Industrial permite acessar também as categorias de estudos avançados. Os dois blocos podem ser fabricados antes de iniciar os estudos. O Analisador de Materiais e seus ensaios descritos nas evidências abaixo ainda existem como [compatibilidade do sistema legado](design/bancada-de-ensaio/README.md).

## Evidências utilizadas

**Observação dos Materiais** é o primeiro estudo e pede apenas uma tábua, um material de pedra aceito na fabricação e um lingote de cobre. Outros estudos podem exigir, além de recursos, uma combinação de estudos prévios e evidências. A tabela reúne estudos que fundamentam a oficina mecânica e a geração elétrica. O arquivo científico mostra a lista completa.

| Estudo | Evidência exigida |
|---|---|
| Observação dos Materiais | Nenhuma |
| Maleabilidade | Prensa mecânica de cobre, ouro ou ferro |
| Condutividade | Inspeção de cobre |
| Fabricação de Fios | Prensa mecânica de cobre |
| Conformação Manual | Requer Maleabilidade, sem evidência adicional |
| Chapas Metálicas | Prensa mecânica de ferro |
| Isolamento | Inspeção de carvão ou quartzo |
| Mecânica Fundamental | Prensa mecânica de ferro |
| Transmissão Mecânica | Requer Mecânica Fundamental, sem evidência adicional |
| Magnetismo | Inspeção de ferro |
| Bobinagem | Prensa mecânica de cobre |
| Estrutura Eletromecânica | Aquecimento de ferro ou cobre |
| Projeto do Dínamo | Requer Isolamento e Estrutura Eletromecânica, sem evidência adicional |
| Indução Eletromagnética | Geração real no Dínamo Manual, reação de redstone e reação de cobre ou lápis-lazúli |
| Acumulação Galvânica | Reação de chumbo ou lápis-lazúli e reação de cobre |
| Conformação Eletromecânica | Prensa mecânica de ferro e reação de redstone |
| Geração Eletromagnética Industrial | Registros instrumentais de cobre e ferro |
| Caracterização Atômica | Prensa mecânica de quartzo e inspeção de diamante |

Uma descoberta mecânica do cobre pode servir a **Maleabilidade**, **Fabricação de Fios** e **Bobinagem**. A consulta a uma evidência preserva o registro individual. Os quatro métodos da bancada são usados na árvore.

## Validação e interface

O servidor verifica **Observação dos Materiais**, os pré-requisitos por ID e as evidências em `WorldResearchData.canLearn` e `learn`, com exceção do próprio estudo inicial. O menu valida e debita os recursos. Se o registro falhar depois do débito, os materiais são devolvidos. Na árvore, o estado pendente por falta de evidência é distinto da falta de materiais. Passe o mouse sobre o painel de detalhes para consultar requisitos, ensaio e amostra.

A aba **Receitas e Processos** relaciona exemplos e procedimentos aos estudos. O livro de receitas do Minecraft recebe todas as receitas de fabricação do mod na sincronização. Nos registros de crafting, referências aos estudos servem para apresentar receitas no arquivo científico.

## Compartilhamento

O **Relatório de Pesquisa** é um item de **Dados de pesquisa** com o ID de um estudo conhecido pelo autor. Para escrevê-lo, deposite papel, pena e corante preto na aba de relatório. Outro jogador usa o item para aprender o estudo se cumprir os pré-requisitos e apresentar as evidências exigidas. O relatório substitui o pagamento dos materiais do estudo e é consumido quando o leitor aprende. Os relatórios legados que guardavam um índice numérico continuam legíveis pela ordem fixa de `LegacyResearch`.

A **Ficha de Observação** transmite os quatro ensaios de um material. Depois de registrar os quatro, use uma pena em uma estação de engenharia com uma amostra na mão secundária e papel no inventário. Em sobrevivência, escrever gasta a pena e o papel e preserva a amostra. O destinatário usa a ficha para registrar os quatro métodos do material. Esse registro pode então servir de evidência para estudos.

## Saves e administração

Os estudos concluídos ficam em `completed_research`, por UUID de jogador. `LegacyResearch` preserva a ordem dos bits antigos, e o armazenamento mantém o mapa legado e IDs válidos desconhecidos. A entrada moderna prevalece, mesmo vazia. O progresso global antigo só é atribuído ao anfitrião single-player identificável. Jogadores de saves antigos preservam os estudos conhecidos e também precisam de **Observação dos Materiais** para aprender novos estudos.

As descobertas empíricas, análises instrumentais e a caracterização de quartzo ficam em registros individuais separados. O resultado empírico antigo `galvanic` é preservado no histórico, enquanto `reaction` tem seu próprio registro.

`/quantum:desbloquear_pesquisas` concede estudos com privilégio administrativo. `/quantum:clear_conhecimento` limpa os estudos e preserva o perfil experimental.

## Histórico de design

O primeiro protótipo explorava uma amostra de cobre, um registro de condutividade e uma receita liberada pela pesquisa. Os esboços de relatórios previam categorias observacionais, experimentais e tecnológicas, com possível autoria, colaborações, metodologia, data e confiabilidade. O fluxo atual usa as Fichas de Observação e os Relatórios de Pesquisa descritos acima.