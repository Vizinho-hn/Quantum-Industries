# Estações de engenharia e arquivo científico

Os dois blocos antes tratados como Mesa de Pesquisa ou Analisador Científico agora são a **Bancada de Engenharia Mecânica** (*Mechanical Engineering Bench*, `quantumindustries:scientific_analyzer_tier_1`) e a **Estação de Engenharia Industrial** (*Industrial Engineering Station*, `quantumindustries:scientific_analyzer`). O **Analisador de Materiais** permanece em um bloco separado com a [implementação legada da Bancada de Ensaio Empírico](../bancada-de-ensaio/README.md).

## Interface e uso

A interação normal com qualquer uma das duas estações abre **Projetos**. Consulte o **Mapa Tecnológico** para ver máquinas, relações físicas e receitas. A aba **Materiais** mostra observações empíricas já registradas pelo jogador.

Em **Documentos → Abrir arquivo científico**, ficam a árvore de estudos, a **Base de Conhecimento**, **Receitas e Processos** e o **Relatório de Pesquisa**. A bancada mecânica aceita os estudos de fundamentos da categoria legada **Era I**. A estação industrial dá acesso aos demais estudos e à análise instrumental. O botão **Análise de quartzo** fica em **Relatório de Pesquisa** nos dois arquivos.

Estudos e descobertas são individuais. O servidor valida os requisitos antes de registrar estudos ou análises. O arquivo guarda papel, pena e corante preto para escrever relatórios sobre estudos conhecidos. Veja [evidências e compartilhamento](../../SCIENTIFIC_RESEARCH.md) e [projetos, simulação e plantas](../../ENGINEERING_B1.md).

## Modelos e arquivos

- [Fonte da bancada mecânica](../../../design/research_table_drafting_desk.bbmodel) e [modelo exportado](../../../src/main/resources/assets/quantumindustries/models/block/research_table_drafting_desk.json).
- [Fonte da estação industrial](../../../design/quantum_research_table.bbmodel), [modelo exportado](../../../src/main/resources/assets/quantumindustries/models/block/research_table.json) e [textura](../../../src/main/resources/assets/quantumindustries/textures/block/research_table.png).
- [Tela do arquivo científico](../../../src/client/java/br/com/quantumindustries/client/ResearchTableScreen.java) e [tela de engenharia](../../../src/client/java/br/com/quantumindustries/client/engineering/EngineeringScreen.java).

O modelo da estação industrial combina madeira, base industrial, detalhes em azul-ciano, símbolo de átomo, livros e monitor. Para referências visuais anteriores, veja o [estudo da antiga bancada Tier 1](../../../design/research_table_tier_1.md) e o [conceito histórico da interface](../../../design/research_ui_concept.png). A [galeria do Analisador de Materiais](../bancada-de-ensaio/README.md#galeria) documenta a evolução do outro equipamento.