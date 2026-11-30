# Engenharia Pessoal

| Equipamento | Uso | Limite |
| --- | --- | --- |
| Martelo de Mineração | Clique direito alterna bloco único e 3×3. Comece pela face desejada. | Pedra e minérios compatíveis com a ferramenta. |
| Escavadeira Mecânica | Clique direito alterna bloco único e 3×3. | Blocos mineráveis com pá. |
| Picareta de Impacto | Clique direito arma a mola. Agache para alternar a assistência. | 12 operações por carga completa. Continua funcionando descarregada. |
| Martelo Geológico | Clique direito em rocha para comparar indícios. | Amostra somente blocos carregados, com alcance e orçamento limitados. |
| Bolsa de Minérios | Clique direito abre. Agachado alterna coleta automática. | Nove espaços. Aceita minérios e recursos minerais das tags comuns. |
| Mochila Modular | Clique direito abre. Agache com um módulo na mão secundária para instalar. | De 18 a 27 espaços. Recipientes portáteis não podem ser aninhados. |
| Capacete de Mineração | Equipe na cabeça. Agache e clique direito com o capacete na mão para alternar a lâmpada. | Clareia a visão do usuário por efeito renovável. Outros jogadores não veem luz ambiente e o capacete não coloca blocos de luz. |
| Bancada Portátil | Clique direito com a bancada na mão. | Grade 3×3 vanilla. Os ingredientes restantes voltam ao fechar. |
| Foice Mecânica | Clique direito em cultura madura. Agache para alternar replantio. | Colhe até nove blocos, respeitando maturidade e proteção. |
| Serra Portátil | Clique direito no tronco. Agache para alternar derrubada. | Limite padrão de 32 troncos por operação, configurável no servidor. |
| Gancho Retrátil | Clique direito no chão mirando uma face sólida. Clique novamente para soltar. | 20 blocos. A retração usa movimento do jogador e para em obstruções ou se a ancoragem desaparecer. |

Os modelos editáveis ficam em `design/personal-engineering`. A mochila e o capacete usam uma camada de equipamento nativa quando vestidos. Os inventários portáteis usam componentes persistentes da pilha e menus sincronizados com o servidor. As ferramentas que quebram blocos passam pelo caminho de quebra do servidor, permitindo que a proteção de terreno cancele cada quebra.

Nenhuma receita nova exige pesquisas. Alguns materiais industriais avançados ainda vêm de instalações antigas que exigem pesquisa para sua operação. A Epic 72 acompanha essa migração. A prospecção lê os minérios já existentes no mundo.
