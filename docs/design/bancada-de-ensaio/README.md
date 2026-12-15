# Analisador de Materiais legado

O **Analisador de Materiais** (*Material Analyzer*, `quantumindustries:empirical_assay_bench`) permanece no jogo como a antiga Bancada de Ensaio Empírico de dois blocos. Seu fluxo de bancada fica documentado para compatibilidade e está fora da jornada recomendada. A remodelação do equipamento está prevista para a **Era 3**, um marco de planejamento.

A receita que o jogo ainda oferece usa dois lingotes e uma pepita de ferro na primeira linha, três tábuas na segunda e dois troncos nas pontas da terceira.

A bancada permite **13 materiais × 4 métodos = 52 descobertas individuais**. Cada método registra uma observação qualitativa do jogo, consultável no caderno da bancada e na aba **Materiais** das estações de engenharia. Os ensaios servem como evidência em estudos opcionais. Consulte o [sistema de pesquisa](../../RESEARCH_SYSTEM.md).

## Funcionamento legado

1. Insira uma amostra aceita na bancada.
2. Prepare a ferramenta do método escolhido. Para aquecimento, encaixe o fole e use um isqueiro vanilla diretamente no bloco para acender a chama.
3. Selecione o método e acione o botão de ensaio.
4. Aguarde **100 ticks**, cerca de cinco segundos com o chunk carregado a 20 ticks por segundo.
5. Complete os quatro métodos para finalizar o ciclo do material. Consulte o caderno para ver as observações registradas, que começam em **0/4 por material** e **0/52 no catálogo**.

## Amostra e persistência

O primeiro ensaio válido retira uma unidade do slot e reserva a amostra para aquele jogador. A indicação **Reservada** na interface representa a amostra em uso. A bancada usa a mesma unidade no restante do ciclo. Se o jogador já conhece algum método, pode completar apenas os que faltam.

Uma bancada atende um pesquisador por vez enquanto sua amostra estiver reservada. Ferramentas e amostras ainda nos slots são compartilhadas entre os dois lados do bloco. Fechar a interface mantém os itens e o ensaio na bancada. Enquanto o chunk recebe ticks, o trabalho prossegue mesmo com a interface fechada ou o autor desconectado. O servidor guarda os resultados para entregar ao autor quando ele voltar. O estado da bancada persiste ao salvar e recarregar o mundo.

Ao quebrar a bancada, os quatro slots devolvem os itens físicos. A amostra já reservada fica fora dos drops. As ferramentas são reutilizáveis. Quando ocupam seus slots, lupa, fole, frasco e amostra aparecem na bancada. A amostra usa a aparência do item inserido, inclusive nas variantes de metais brutos.

As descobertas usam identificadores estáveis de material e método, em registros separados dos estudos. A migração preserva prensa e aquecimento legados. A observação `galvanic` fica no histórico com seu identificador original e o jogo registra a reação atual separadamente.

## Catálogo e ferramentas

Os materiais são cobre, ferro, ouro, carvão, diamante, quartzo, redstone, lápis-lazúli, esmeralda, ametista, estanho, zinco e chumbo. Cobre, ferro, ouro, estanho, zinco e chumbo também aceitam as respectivas variantes de metal bruto e pó. As variantes registram a observação do mesmo material.

| Método | Equipamento |
| --- | --- |
| Inspeção | Lupa (`magnifying_glass`) |
| Aquecimento | Fole manual (`manual_bellows`) e chama acesa com isqueiro |
| Reação | Frasco de ensaio (`assay_flask`) |
| Prensa mecânica | Mecanismo integrado à bancada |

A chama dura até 18.000 ticks de funcionamento da bancada, cerca de 15 minutos a 20 ticks por segundo. O isqueiro se desgasta ao acender em sobrevivência. Os pesos usados em versões antigas deixaram de ser necessários.

## Galeria

As imagens são de 2026-11-04 e registram uma versão anterior da interface. Veja também os [arquivos editáveis e o relatório visual daquele protótipo](../../../design/assay-v2/README.md).

### Bancada com itens guardados

![Captura histórica da bancada com amostra de ferro](images/bancada-ferro.png)

Trocar a amostra muda o item exibido no mundo.

![A mesma bancada com uma amostra de ouro](images/bancada-ouro.png)

### Bancada sem itens

![Bancada com slots vazios, sem lupa ou amostra fixa](images/bancada-vazia.png)

### Interface de ensaio

![HUD com amostra e ferramentas inseridas, antes de iniciar o ensaio](images/hud-inicial.png)

![Captura histórica do caderno de observações](images/hud-completa.png)

## Verificação reproduzível

Na raiz do projeto, com Java 25 e o cache Gradle configurado:

```bash
python3 -m unittest discover -s tests -v
./tools/verify-assay.sh
./gradlew build
```

O [relatório da entrega de 2026-11-04](../../../design/assay-v2/README.md) registrou 570 verificações no servidor, com quatro métodos em dez materiais. O preview opcional usa `./tools/preview-assay.sh` em Linux com Java 25, Xvfb e cache Gradle.

## Histórico de versões anteriores

Capturas e relatórios anteriores podem mostrar **0/3**, **0/30** ou **0/40**, pesos no lugar da prensa integrada ou ensaios galvânicos. Esses registros documentam etapas anteriores da bancada.