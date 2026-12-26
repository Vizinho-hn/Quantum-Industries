# Redesign visual do mod: decisões e divisão

Pedido de 25/12/2026: refazer o design e a HUD de quase todos os blocos do mod.

## Situação atual

- São 203 blocos, 36 deles minérios. Restam 167 peças, entre máquinas, partes de multiblocos, tubos e cabos.
- Prensa, Fundidora e Fornalha são cubos quase cheios, em azul-escuro com molduras laranja. A Fornalha preenche 70% da casca do bloco, a Prensa 72% e a Fundidora 64%.
- As telas de processo e de geração usam 416 × 282 e muitos textos. Só a página principal da Fornalha mostra mais de dez.
- O Moinho de Pedra já ganhou um modelo novo na branch `visual/stone-mill-prototipo`, ainda sem merge. Ele mostra que uma silhueta própria funciona dentro de um bloco.

## Decisões do usuário

| Assunto | Decisão |
| --- | --- |
| Estilo das telas | Novo. O estilo dos mockups de 25/12, com a máquina em corte ocupando a tela, foi recusado. O motivo não foi informado. |
| Evolução das telas | Em 26/12: organização simples do estilo A com o traço à mão do B. O papel fica só nas máquinas mais antigas, e a tela evolui com as máquinas. Proposta mostrada: papel (carvão, água e vapor), planta técnica azul (elétricas), quadro-negro (atômicas) e vidro com traço de luz (quânticas). A planta azul foi aprovada para a Fornalha. |
| Conexões | Em 26/12: a própria máquina aparece na aba, e o jogador clica no lado para mudar entrada ou saída, como no Ender IO. |
| Blocos | Modelo novo por máquina: forma, textura e animação. Função, receitas, IDs, conexões e mundos salvos continuam iguais. |
| Piloto | Fornalha Elétrica completa: bloco, tela e óculos. |
| Óculos | Sem Shift, uma linha. O restante aparece com Shift. O mostrador do Alternador já está aprovado e não muda. |
| Aprovação | Imagem antes de código. O padrão só vai para outras máquinas depois do sim ao piloto. |

## Direção dos blocos

Vale a direção de 18/12/2026 em `design/concept-prompts/nanobanana-prompts.md`: mecânica com mecanismos à mostra, industrial com carcaças em camadas e avançada em metal escuro com ciano. O arquivo já tem 33 prompts, inclusive o da Fornalha (B4).

## Fora do escopo

Minérios, Códice, mesa de pesquisa, Bancada de Engenharia, Traje Quântico e o mostrador do Alternador. O terminal do Computador Quântico foi refeito e aprovado há poucos dias. Ele fica por último e só muda se o usuário pedir.

## Divisão em planos

Cada linha vira um plano próprio, escrito depois da aprovação do piloto.

| Ordem | Conjunto | Exemplos |
| --- | --- | --- |
| 1 | Estilo e piloto | Fornalha Elétrica |
| 2 | Processo elétrico | Prensa, Fundidora, Britador, Serraria Elétrica, Trefiladora |
| 3 | Energia | Geradores térmico, termoelétrico e a combustão, caldeira, motores, baterias, hidrelétrica, eólica |
| 4 | Oficina mecânica | Serraria Mecânica, moinhos, prensa de fuso, foles, eixos e engrenagens |
| 5 | Transporte e redes | Tubos, dutos, cabos, esteira, bombas, relés |
| 6 | Química e átomos | Célula eletrolítica, coluna criogênica, Banco Atômico, montador e decompositor |
| 7 | Reatores e multiblocos | Fissão, tokamak, síncrotron, geotérmica |
| 8 | Quântico e orbital | Gabinete, estações, Matriosca |

## Aceite do piloto

1. Ao lado da Prensa e da Fundidora, a Fornalha é reconhecida pela silhueta, sem ler o nome.
2. A tela informa em até três leituras se a máquina funciona, o que falta e quanto resta.
3. Nenhuma ação atual se perde: inserir, retirar, trocar a bobina, configurar faces, abrir receitas e o Códice.
4. Uma Fornalha de um mundo antigo abre com itens, progresso, temperatura e faces preservados.
