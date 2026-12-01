# Prospecção mineral

A receita usa uma bússola, quatro lingotes de cobre e um ferro bruto, usado como amostra ferrosa do seletor. Clique direito para atualizar. Agache e clique direito para escolher carvão, cobre, ferro, estanho ou zinco. A ponta vermelha mostra para que lado virar. Quando ela aponta para cima no mostrador, você está olhando na direção horizontal aproximada da reserva. A intensidade cresce conforme a distância diminui. Confirme indícios no terreno com o Martelo Geológico. O Martelo de Mineração e a Bolsa de Minérios continuam opcionais para extração e armazenamento.

## Ajustes iniciais

| Minério | Blocos alvo | Faixa Y | Tentativa por chunk |
|---|---|---|---|
| Carvão | 32–64 | 12 a 88 | 1/45 |
| Cobre | 32–64 | 12 a 60 | 1/44 |
| Ferro | 24–48 | −24 a 44 | 1/48 |
| Estanho (cassiterita) | 16–32 | 4 a 42 | 1/50 |
| Zinco (esfalerita) | 16–32 | −36 a 26 | 1/50 |

Cada tentativa exige pedra ou ardósia adequada. Cavernas e rochas incompatíveis podem reduzir o tamanho ou cancelar a tentativa. As raridades, altitudes, blocos e tamanhos podem ser ajustados em datapacks nas features configuradas e posicionadas de cada mineral. O alcance horizontal padrão é 128 e pode ser ajustado na configuração de servidor entre 16 e 256. O instrumento atualiza a leitura nas mãos a cada dois segundos.

## Dados do mundo

A geração suplementar ocorre na etapa de minérios dos chunks novos do Overworld. Cada lista de posições naturais é persistida no próprio chunk. Quebrar ou substituir uma posição registrada consome essa parte da reserva. Colocação de blocos não repõe a origem natural. A busca consulta somente os índices dos chunks já carregados. A ausência de sinal significa que nenhuma reserva ativa desse mineral foi encontrada nos chunks consultados. A bússola não carrega chunks e o cliente recebe apenas o setor de direção e um nível de intensidade.
