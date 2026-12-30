# Padrão de eficiência — a ciência melhora a máquina

> Decidido em 18/12/2026. Vale para toda máquina nova e para toda máquina revisada.

## 1. A regra

**Toda receita é liberada. A ciência não destrava a máquina: ela faz a máquina render mais.**

O bloqueio de máquinas por pesquisa foi retirado porque, jogando, ficou chato. Agora o jogador fabrica e usa qualquer máquina com a receita normal. Quem entende a física, a química ou a ciência dos materiais por trás dela consegue montar o setup certo e chegar perto do rendimento máximo.

O objetivo é **fácil de começar, difícil de aperfeiçoar**. Fazer a primeira máquina funcionar é simples. Otimizar uma linha inteira exige entender as variáveis e como elas interagem, assim como no Applied Energistics fazer o primeiro autocrafting é fácil, mas escalar exige lidar com canais.

## 2. Os três níveis de toda máquina

| Nível | O que o jogador faz | Rendimento-alvo |
|---|---|---|
| **Funciona** | Coloca a máquina, dá energia e insumo. Nenhum conhecimento exigido. | **60–70 %** do máximo |
| **Bem ajustada** | Acerta a variável principal (ex.: RPM na faixa certa, temperatura certa). | **85–95 %** |
| **Otimizada** | Combina duas ou mais variáveis e o setup ao redor (materiais, resfriamento, proporções). | **100 %**, e em casos raros um pequeno bônus |

- O nível "Funciona" nunca pode parecer quebrado. Abaixo de ~50 % o jogador acha que é bug.
- Errar muito pode custar caro (superaquecer, desarmar, desperdiçar insumo), mas sempre com aviso legível antes.

## 3. A variável científica

Cada máquina tem **uma variável principal** real e mensurável:

| Área | Exemplos de variável |
|---|---|
| Mecânica | RPM, torque, relação de engrenagens, inércia do volante |
| Termometria e calor | temperatura da câmara, gradiente térmico, resfriamento |
| Eletricidade | tensão/excitação, carga, perdas no cabo |
| Ciência dos materiais | pureza, liga escolhida, material do eletrodo ou do molde |
| Química | proporção dos reagentes, concentração, pressão |
| Matemática | razão de transmissão, ponto ótimo de uma curva |

- **Início do jogo:** uma variável por máquina.
- **Mais adiante:** duas ou três variáveis que interagem entre si. É aqui que mora a profundidade.
- A curva tem que ser **fisicamente honesta**: a forma do pico vem da ciência real, simplificada, e não de um número inventado.

**Exemplo que já existe e segue o padrão:** o Alternador Eletromagnético gera em qualquer rotação, rende o máximo entre 50 e 60 RPM, aquece acima de 65 RPM e para de gerar em 90 RPM. O regulador aumenta a carga conforme a rotação e segura o eixo perto da faixa ideal.

## 4. Mostrar a eficiência: o gráfico é o professor

Sem bloqueio, o jogador só vai estudar se **perceber que existe um ponto melhor**. Por isso a máquina precisa mostrar isso sem que ele procure.

1. **Na tela da máquina:** um widget pequeno com a curva da variável principal e um marcador "você está aqui". Basta ver o gráfico para saber se há espaço para melhorar.
2. **No próprio mundo (máquinas avançadas):** uma tela ao vivo na frente da máquina com o mesmo gráfico, para ler sem abrir menu.
3. **No Códice:** o porquê. A explicação científica, um experimento curto e o que muda no setup.

Regras de interface:
- **Perto do Minecraft:** telas com painel e slots no estilo vanilla. Nada de HUD que pareça de outro jogo.
- **Um gráfico por tela**, simples: eixo, curva, marcador e o número de eficiência em %.
- Mensagens de estado curtas e acionáveis: "RPM alto: a bobina está aquecendo", não só "erro".

## 5. Checklist para máquina nova ou revisada

- [ ] Funciona com a receita normal, sem pesquisa obrigatória.
- [ ] Rendimento no nível "Funciona" entre 60 e 70 %.
- [ ] Tem uma variável principal real, mensurável e documentada.
- [ ] A curva de eficiência tem base científica e está descrita no Códice.
- [ ] A tela da máquina mostra a curva, o ponto atual e a eficiência em %.
- [ ] Errar a variável dá aviso legível antes de qualquer penalidade.
- [ ] Há teste automatizado cobrindo os pontos da curva (mínimo, pico, limite).

## Referências

- [GDD](GDD_QUANTUM_INDUSTRIES.md), princípio "Preservação do Minecraft" e seção 5A.
- [Direção artística](ART_DIRECTION.md) e [referências de mods](MOD_REFERENCES.md).
