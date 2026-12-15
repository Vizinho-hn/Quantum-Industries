# Dínamo — acionamento manual e mecânico

O bloco mantém o ID `manual_dynamo`. Os blocos antigos começam sem manivela e
com 0 FE: o antigo sinal de redstone não representa energia acumulada.

- Instale uma `hand_crank` com o botão direito. Em sobrevivência o encaixe usa
  um item; um encaixe de criativo não gera um item de volta.
- Clique com a mão vazia no dínamo para girar. Cada giro aceito gera até 12 FE, com intervalo mínimo de 8 ticks e capacidade de 240 FE.
- Agache e clique com as duas mãos vazias para retirar a manivela. A energia
  continua no bloco. Quebrar o bloco também devolve a manivela paga.
- Equipe os óculos na cabeça e mire no dínamo a até seis blocos para ver a carga.
  Receita: cobre / fio de cobre / cobre na primeira linha e vidro / couro /
  vidro na segunda.

O armazenamento usa `SimpleEnergyHandler` e uma transação do NeoForge. O bloco
envia o estado da Block Entity quando ele muda e quando o chunk começa a ser
observado. O giro sincronizado e o estado mecânico dirigem a animação.
A energia acumulada pode alimentar cabos e máquinas pela porta elétrica lateral.

## Acionamento por roda-d'água

O mesmo bloco, exibido como **Dínamo**, recebe movimento pelo encaixe lateral
da manivela. Conecte uma roda-d'água a eixos alinhados e termine o eixo nesse
encaixe. A saída elétrica está na face oposta. A manivela deve ser retirada
antes da conexão. O dínamo começa a gerar com ligação válida e potência mecânica disponível. O bloco registra quem o colocou ou interagiu com ele para atribuir a evidência científica quando há geração efetiva. O registro do operador persiste em saves.

A carga é **6 UM**. A geração mecânica chega a **1,5 FE/t** conforme a rotação e o trabalho entregue pelo QKS. O dínamo divide a capacidade da roda com as demais
máquinas da rede. Sobrecarregar a rede, retirar o eixo ou interromper o fluxo
de água suspende a geração e zera o ciclo parcial. O buffer cheio para o rotor
até haver espaço. A energia guardada permanece disponível na porta elétrica.
Os óculos indicam se o acionamento é manual ou mecânico.

A verificação dedicada pode ser executada por `bash tools/verify-hydraulic-dynamo.sh`.
Ela usa `tests/hydraulic-dynamo.init.gradle`, com
`-PhydraulicRunDir=build/hydraulic-dynamo/runs/<execucao>`. Prepare `world/`
com EULA aceita e servidor local de teste, `pause-when-empty-seconds=0`, e rode
`runServer` duas vezes com esse init script. Confira `result.txt` em cada fase
e `complete.txt` ao final. O roteiro inclui geração hidráulica antes de atribuir um operador, evidência individual, água/eixo, orientação,
sobrecarga, operação manual, buffer cheio, saves antigos, reinício real e
transferência ao acumulador. Os saves normais ficam fora desse roteiro.

O roteiro histórico de verificação manual em servidor usa `tests/dynamo.init.gradle` e o diretório
isolado `build/dynamo-verification/world`. Crie esse diretório, aceite a
EULA do Minecraft no arquivo `eula.txt` e configure um servidor de teste
local em `server.properties` com `server-ip=127.0.0.1`, `online-mode=false`
e uma porta livre. Execute `./gradlew --init-script tests/dynamo.init.gradle runServer`
e confira o resultado em `build/dynamo-verification/result.txt`. A captura local usa
`tests/dynamo-preview.init.gradle` e um save de teste chamado `DynamoQA` em
`build/dynamo-preview/saves`. As classes desses testes não entram no JAR normal.

## Fabricar e instalar

1. Fabrique a Bancada de Conformação e o Martelo Manual para produzir chapas de ferro. Separe os eixos, uma engrenagem, duas bobinas, dois fios isolados e um ímã permanente.
2. Fabrique a Estrutura Eletromecânica e monte o Núcleo Mecânico Primitivo.

   | Chapa de ferro | Engrenagem de ferro | Chapa de ferro |
   |---|---|---|
   | Pepita de ferro | Estrutura Eletromecânica | Pepita de ferro |
   | Vazio | Eixo Mecânico | Vazio |

3. Monte o Dínamo com o ímã permanente entre as bobinas.

   | Bobina de cobre | Ímã permanente | Bobina de cobre |
   |---|---|---|
   | Chapa de ferro | Núcleo Mecânico Primitivo | Chapa de ferro |
   | Fio de cobre isolado | Eixo Mecânico | Fio de cobre isolado |

4. Instale a manivela para gerar manualmente ou conecte um eixo a uma fonte mecânica. Use os Óculos de Inspeção para conferir o modo de acionamento e a carga. Ligue a porta elétrica a uma máquina, cabo ou acumulador compatível.

**Projeto do Dínamo** e **Indução Eletromagnética** permanecem no arquivo científico como estudos opcionais. Para Indução, o servidor considera geração real, junto com os outros requisitos. Veja [estudos e evidências](SCIENTIFIC_RESEARCH.md).