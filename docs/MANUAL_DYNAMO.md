# Dínamo — acionamento manual e mecânico

O bloco mantém o ID `manual_dynamo`. Os blocos antigos começam sem manivela e
com 0 FE: o antigo sinal de redstone não representa energia acumulada.

- Instale uma `hand_crank` com o botão direito. Em sobrevivência o encaixe usa
  um item; um encaixe de criativo não gera um item de volta.
- Clique no dínamo para girar. Cada giro
  aceito gera 12 FE, com intervalo mínimo de 8 ticks e capacidade de 240 FE.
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
antes da conexão. O dínamo funciona assim que recebe movimento.
O giro manual registra a evidência no perfil de quem girou. Com eixo, o dínamo
credita a produção ao jogador que o colocou ou interagiu com ele, quando houver.

A carga é **6 UM** e a geração é **12 FE por 8 ticks de movimento válido**,
equivalente a 1,5 FE/t. O dínamo divide a capacidade da roda com as demais
máquinas da rede. Sobrecarregar a rede, retirar o eixo ou interromper o fluxo
de água suspende a geração e zera o ciclo parcial. O buffer cheio para o rotor
até haver espaço. A energia guardada permanece disponível na porta elétrica.
Os óculos indicam se o acionamento é manual ou mecânico.

A verificação dedicada pode ser executada por `bash tools/verify-hydraulic-dynamo.sh`.
Ela usa `tests/hydraulic-dynamo.init.gradle`, com
`-PhydraulicRunDir=build/hydraulic-dynamo/runs/<execucao>`. Prepare `world/`
com EULA aceita e servidor local de teste, `pause-when-empty-seconds=0`, e rode
`runServer` duas vezes com esse init script. Confira `result.txt` em cada fase
e `complete.txt` ao final. São verificados geração sem estudos, água/eixo, orientação,
sobrecarga, operação manual, buffer cheio, saves antigos, reinício real e
transferência ao acumulador. Os saves normais ficam fora desse roteiro.

A verificação manual preexistente em servidor usa `tests/dynamo.init.gradle` e o diretório
isolado `build/dynamo-verification/world`. Crie esse diretório, aceite a
EULA do Minecraft no arquivo `eula.txt` e configure um servidor de teste
local em `server.properties` com `server-ip=127.0.0.1`, `online-mode=false`
e uma porta livre. Execute `./gradlew --init-script tests/dynamo.init.gradle runServer`
e confira o resultado em `build/dynamo-verification/result.txt`. A captura local usa
`tests/dynamo-preview.init.gradle` e um save de teste chamado `DynamoQA` em
`build/dynamo-preview/saves`. As classes desses testes não entram no JAR normal.

## Roteiro de sobrevivência da Era I

1. Monte a Bancada de Conformação e use um martelo para produzir chapas de ferro.
2. Fabrique as engrenagens, o eixo, os fios isolados, as bobinas e a manivela.
3. Monte a Estrutura Eletromecânica e o Núcleo Mecânico Primitivo. Para o núcleo, use chapa / engrenagem / chapa, pepita / estrutura / pepita, vazio / eixo / vazio.
4. Fabrique o dínamo com bobina / ímã permanente / bobina, chapa / núcleo / chapa, fio isolado / eixo / fio isolado.
5. Instale a manivela, gire e confira a carga com os óculos. Salve e reabra o mundo. Em multiplayer, confira se os dois jogadores podem fabricar e operar e se cada um mantém seu registro científico.

O conjunto magnético interno gira em relação às bobinas. A geração pode servir como evidência do estudo opcional de Indução Eletromagnética.
