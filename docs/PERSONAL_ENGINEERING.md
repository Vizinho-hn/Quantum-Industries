# Engenharia Pessoal

| Equipamento | Uso | Limite |
| --- | --- | --- |
| Martelo de Mineração | Clique direito alterna bloco único e 3×3. Comece pela face desejada. | Pedra e minérios compatíveis com a ferramenta. |
| Escavadeira Mecânica | Clique direito alterna bloco único e 3×3. | Blocos mineráveis com pá. |
| Picareta de Impacto | Clique direito arma a mola. Agache para alternar a assistência. | 12 unidades de carga. A aceleração escala com a carga restante; blocos mais resistentes consomem mais unidades. Continua funcionando descarregada. |
| Martelo Geológico | Clique direito em rocha para comparar indícios. | Amostra somente blocos carregados, com alcance e orçamento limitados. |
| Bolsa de Minérios | Clique direito abre. Agachado alterna coleta automática. | Nove espaços. Aceita minérios e recursos minerais das tags comuns. |
| Mochila Modular | Clique direito abre. Agache com um módulo na mão secundária para instalar. | De 18 a 27 espaços. Recipientes portáteis não podem ser aninhados. |
| Capacete de Mineração | Equipe na cabeça. Agache e clique direito com o capacete na mão para alternar a lâmpada. | Clareia a visão do usuário por efeito renovável. Outros jogadores não veem luz ambiente e o capacete não coloca blocos de luz. |
| Bancada Portátil | Clique direito com a bancada na mão. | Grade 3×3 vanilla. Os ingredientes restantes voltam ao fechar. |
| Foice Mecânica | Clique direito em cultura madura. Agache para alternar replantio. | Colhe até nove blocos, respeitando maturidade e proteção. |
| Serra Portátil | Clique direito no tronco. Agache para alternar derrubada. | Limite padrão de 32 troncos por operação, configurável no servidor. |
| Gancho Retrátil | Clique direito no chão mirando uma face sólida. Clique novamente para soltar. | 20 blocos. A retração usa movimento do jogador e para em obstruções ou se a ancoragem desaparecer. |

Os modelos editáveis ficam em `design/personal-engineering`. A mochila e o capacete usam uma camada de equipamento nativa quando vestidos. Os inventários portáteis usam componentes persistentes da pilha e menus sincronizados com o servidor. As ferramentas que quebram blocos passam pelo caminho de quebra do servidor, permitindo que a proteção de terreno cancele cada quebra.

As receitas dos equipamentos pessoais usam materiais e componentes disponíveis por fabricação e processamento. As instalações produzem conforme os próprios recursos e condições físicas. A prospecção lê os minérios já existentes no mundo.

## Controles e manutenção

- Nas opções de controles do Minecraft, vincule **Abrir mochila equipada** e **Alternar lâmpada do capacete**. As duas ações usam o equipamento realmente vestido no servidor.
- Para recuperar a expansão, segure a mochila, esvazie a terceira fileira, deixe espaço no inventário e use Shift + clique direito com a mão secundária vazia.
- Para recarregar a picareta, enrole um Tambor de Mola por eixo QKS, mude o tambor para Travado e interaja segurando a picareta. Cada operação assistida custa 3 unidades de trabalho armazenado pelo tambor, na escala de jogo.
- As partículas das ferramentas indicam candidatos. Regras de proteção ainda são decididas pelos eventos de quebra do servidor.
- O gancho mantém o estado de queda do jogador e continua representando a corda com partículas.


## Serra Portátil e Capacete de Mineração

A serra representa cada corte confirmado com uma sequência curta de aceleração, rotação dos elos e da engrenagem e frenagem. A serragem é emitida durante o corte. O modo de derrubada continua usando a busca limitada e a quebra vanilla por bloco. O item em repouso, no chão e em moldura usa a corrente parada.

O capacete tem casco amarelo, aba e lanterna frontal. A lente acompanha o estado salvo da lâmpada no inventário e ao vestir. A iluminação continua sendo visão noturna pessoal sem alterações no mapa. Ao desligar, o efeito já aplicado expira em até 13 segundos.

As fontes de ambos os modelos ficam em `design/personal-engineering`.
