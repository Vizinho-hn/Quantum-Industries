# Economia de contexto e franquia do Codex

> Movido de `AGENTS.md`.

- Primeiro responda internamente: quais arquivos e invariantes a tarefa afeta? Abra apenas esses caminhos.
- Prefira buscas direcionadas (`rg` com caminho ou padrão específico) a dumps completos de código, logs e diretórios.
- Para logs extensos, capture o erro e algumas linhas de contexto, não milhares de linhas.
- Não repita `./gradlew build` nem previews completos sem alteração relevante ou hipótese nova.
- Divida mudanças grandes em etapas verificáveis. Peça esclarecimento se a solicitação mudar regras de gameplay, escopo ou arquitetura.
- Não gere documentação longa automaticamente; atualize apenas o documento pertinente.
- Se uma tentativa falhar repetidamente, pare, resuma a causa provável e proponha próximo diagnóstico em vez de repetir comandos.

## Formato da entrega ao colaborador
Responda de forma objetiva:
1. **O que mudou** e por quê.
2. **Arquivos alterados**.
3. **Testes executados**, resultados e limitações.
4. **Riscos/pendências** e eventual necessidade de revisão de design.

Não faça commits, push, merge, force-push nem mudanças destrutivas sem autorização explícita na tarefa. Sempre revise o diff antes de propor integração.

- Ao integrar mudanças em `ModBlocks`/`ModItems`, preserve os registros industriais e suas entidades, incluindo o interruptor no conjunto de blocos válidos de `COPPER_CABLE_ENTITY`, bem como os registros de conversão industrial, esteira, caixa de engrenagens e chave de circuito, com a chave declarada antes do tipo de Block Entity dos cabos que a inclui em seus blocos válidos. A suíte de contratos verifica essas declarações para prevenir regressões de merge.

- A gearbox usa AXIS como eixo excluído das conexões. Os três modelos visuais mantêm a caixa na vertical e adaptam apenas os mecanismos aos dois eixos permitidos; a textura dedicada é compact_gearbox.png.

- Transmissões com dois eixos podem usar uma única fase sincronizada do QKS. Aplique o sinal de cada porta ao grupo giratório em seu eixo de mundo. Separe o modelo estático da geometria móvel para evitar duplicação ou cintilação.

- Em transporte industrial, preserve os IDs de blocos e os dados de mundos existentes. Compartilhe a configuração por face, mas mantenha cada meio restrito aos próprios recursos e portas. Para vapor, confira a conservação somando os reservatórios, o que está nos dutos e os débitos dos motores em um teste com ramificação.
- Dutos de vidro exibem o volume armazenado e o fluxo confirmado pelo servidor. A sucção direta de uma fonte usa um estado visual transitório nas faces do trajeto, sem inserir líquido nos reservatórios dos trechos.

- Ao revisar capítulos de equipamentos, confira a grade de fabricação em `FoundationRecipe` e diferencie componentes de fabricação de blocos instaláveis. `FoundationRecipe.matches` compara a grade de fabricação; não o trate, por si só, como verificação de pesquisa. Se mudar custo em FE, use a mesma constante na máquina e na interface e revise as traduções e a documentação.

- Equipamentos pessoais usam receitas comuns e Códice consultivo. Preserve a validação do servidor por bloco e mantenha inventários portáteis vinculados à pilha que abriu o menu. Veja docs/PERSONAL_ENGINEERING.md.

- O cenário `radio` verifica os painéis nativos da oficina pelo Wi-Fi do Quantum. Em `RemotePanel`, revalide o vínculo e a identidade do equipamento a cada ação. Preserve os limites de distância do uso local. Para máquinas externas, compare o alcance a partir do núcleo. O cabo interno e a tomada obrigatória contam em `WorkshopNetwork.cables()` mesmo sem cabo externo. O cenário `radio` testa 16/17 e 64/65 blocos, devolução e prioridade do cabo. A suíte `terminal` confere o vínculo em duas JVMs. Veja a [linha de fabricação](../DO_GRAO_AS_ESTRELAS.md#teste-da-estrela-atm).
- No terminal do computador, cada ação passa por `ComputerMenu.execute`, que confere quantidade, origem e espaço antes de mover itens. `AtomicTable` deriva as fórmulas das receitas e nunca deixa o produto valer mais átomos que os ingredientes. Ao criar receitas, rode `bash tools/verify-expansion.sh terminal`, que verifica essa regra em todas elas. O cenário de cliente é `cascade`. `TerminalHand` aciona a tela por eventos reais de mouse e teclado.
- Ao alterar o planejamento de receitas, confira o consumo real no cenário `me_routes` com `-PwithAE2`. Use o saldo ME na prévia e no plano de execução. Só considere um item disponível para despacho após a extração e a entrada no estoque físico. Preserve o limite de montagem de cada pedido misto ao replanejar e salvar.
- Redes externas de itens passam por `TerminalLink`. Na tela, some com `available` ou `combined`, pois `stock` contém só o ME. O cenário `refined` com `-PwithRefinedStorage` testa o Refined Storage. Rode também com `-PwithAE2`.
- O Computador Quântico só aceita trabalho dentro da câmara. Em testes, monte-a com `Chamber` (servidor) ou `ChamberRig.at` (cliente) e espere `workAllowed()` antes de pedir.
- No enlace orbital, preserve o limite de quatro pedidos separado dos oito trabalhos em andamento. Valide o despertar temporário do End sem jogadores, o débito no setor e a recuperação dos trabalhos no cenário `orbital`.
- No [Regulador de Rotação](../DO_GRAO_AS_ESTRELAS.md#regulador-de-rotação), o trabalho extra do eixo é pago por `MachineBoosts.Channel.draw`. Máquinas novas devem usar `claimLoadWork` em vez de contar ticks. O cenário é `governor`, e `orbital` cobre o 8×.
- No terminal do traje, `SuitTerminal` revalida o vínculo a cada ação. Use `QuantumComputer.serves` só nos menus do computador e `canUse` onde a presença é obrigatória. Consulte blocos pelo mundo do computador, nunca pelo mundo do jogador. O cenário é `suit`.
- `ChunkKeeper` mantém carregados os chunks de consoles com `keepsLoaded`. Em testes, ler uma Block Entity a cada tick também segura o chunk. Confira com `isPositionEntityTicking` antes de ler.
- Valide a câmara do Computador Quântico em `Cabinet.permits` no servidor. O cenário `cabinet` mostra o refrigerador nos três tamanhos e `terminal` verifica o bloqueio sem vidro e os reforços ME.
- No modo Quantum ×16, `Commission.parallel` igual a zero identifica pedidos comuns e de saves antigos. Preserve o débito único de insumos, taxa e pulso por lote. Um grupo só reúne receitas diretas do pedido. O cenário `quantum` cobre recarga das duas pontas, cancelamento, quebra, falta de FE, saída cheia e 256 lotes.
- No terminal quântico, use a lista de pedidos do relatório de fabricação e o número de série para priorizar ou cancelar após rolagem. O limite de admissão depende da ligação orbital. A leitura de saves deve aceitar a capacidade máxima mesmo sem o vínculo.
- Em armazenamento digital, preserve a contagem no SSD ao ejetar, salvar e quebrar o rack. No terminal, some apenas nós de suprimento autorizados. Estoques vistos por leitores também usam `STORED`, mas são apenas para consulta.
- Na [linha sem rede ME](../DO_GRAO_AS_ESTRELAS.md#linha-de-fabricação-sem-rede-me), valide devoluções simultâneas com a prateleira cheia. Em `LineStock`, simule a capacidade do conjunto antes de liberar qualquer produto. O cenário `terminal` cobre recusas e divisão entre barris.
- No ensaio orbital da [Estrela ATM](../DO_GRAO_AS_ESTRELAS.md#teste-da-estrela-atm), use `-PlineRaw=true`. Confira a construção no servidor e no cliente com `StellarProgress.FINISHED`. Meça o uso remoto pelos débitos após a montagem e pelos trabalhos simultâneos. Canais disponíveis sozinhos não comprovam execução.
- Em cenários com upgrades virtuais, reserve margem entre a soma de `MachineBoosts.cost(tier)` e a alimentação do gabinete para os despachos. Confira o estado `MISSING` antes de registrar uma parada por falta de insumo. `POWER` indica falta de FE.
- Para indexar receitas de bancada de outros mods, consulte `GridSample.all` por versão do mapa de receitas. Valide `matches`, `assemble` e as sobras com os ingredientes reais no servidor. Uma grade vazia pode invalidar receitas que leem os componentes da entrada.
- Para medir fabricação com mods externos, use o [cenário `oritech`](../DO_GRAO_AS_ESTRELAS.md#teste-de-fabricação-com-o-oritech). Mantenha o dono da rede em modo de jogo com permissão de construção durante a medição. O modo espectador suspende a CPU virtual.
- Em `IndustrialController`, use `suspend` nas interrupções temporárias. `disconnect` retira a CPU do serviço do AE2, e as peças que voltam dos montadores deixam de chegar ao trabalho em andamento.
- No Computador Quântico, preserve a carga opcional do AE2 em `MeInterface` e nos mixins `@Pseudo`. Evite `setForcedChannelMode` para bônus transitórios, pois o AE2 salva essa configuração nos nós da rede. O AE2 reconstrói a lista de CPUs quando a topologia muda. Verifique a reinscrição das CPUs virtuais após essa mudança e valide os cenários com e sem o mod. Veja [terminal e cenário ME](../QUANTUM_UI_DESIGN_SYSTEM.md#terminal-do-computador-quântico).
- Para GUIs de máquinas, consulte docs/QUANTUM_UI_DESIGN_SYSTEM.md. Janelas novas partem de `VisorScreen`, e a paleta vem de `Stage`, conforme a era do capítulo no Códice. Capture o menu pelo uso normal do bloco e valide os valores exibidos contra débitos e estoques do servidor.
- Na HUD do Gerador Térmico, use telemetria real do servidor: entrada de calor, FE gerada/exportada, temperatura, reserva e histórico não são intercambiáveis. Métrica de recuperação térmica é FE gerada dividida pelo calor removido da câmara; não a rotule como eficiência total do combustível. Ao ampliar os canais do menu, confira a faixa de sincronização de `ContainerData` e valide o painel no cliente, não apenas por compilação.

- Para máquinas com ajuste, consulte [o padrão de eficiência](../EFFICIENCY_STANDARD.md). Compartilhe a mesma equação entre a produção e os gráficos do painel, do bloco e do Códice. O servidor deve aplicar incrementos ao valor que acabou de validar. Confira cliques consecutivos antes da próxima sincronização e distinga potencial de ritmo efetivo durante uma pausa.

- No alternador, `GeneratorModel.load` freia conforme a rotação. O freio precisa crescer acima de 60 RPM mesmo com a reserva cheia. Teste a mudança de carga com `tests/workshop-preview.init.gradle`.
- Nos óculos, `GogglesReadings` mostra no máximo duas linhas sem Shift e um cartão único com Shift. Veja [leitura no chão de fábrica](../QUANTUM_UI_DESIGN_SYSTEM.md#leitura-no-chão-de-fábrica).
- Para instrumentos dos óculos presos a uma máquina, siga `AlternatorDial`. A posição vem de `GameRenderer.projectPointToScreen` e fica limitada à área livre da tela. As setas de saída consultam `EnergyPorts` e `MachineFaces`. A reserva pode ficar em zero durante a entrega, por isso confira também `lastGenerated`. O cenário é `tests/goggles-preview.init.gradle`.
- Registre blocos por `ModBlocks.BLOCKS`. Ele marca todos como sólidos, pois a água corrente destrói blocos finos, como tubos e cabos. O cenário `farm` confere isso em todos os estados.
- Na [usina hidrelétrica](../HIDRELETRICA.md), só a tomada líder guarda o volume do lago. Leia e gaste a água por `reservoir()` e `draw`. A potência vem de `HydroModel`, usado também pelo painel. O cenário é `hydro`.
- Na [energia entre dimensões](../DO_GRAO_AS_ESTRELAS.md#energia-entre-dimensões), `HomeGrid` guarda a bateria de casa por jogador, e `ServiceHatch` envia só o que os cabos locais deixaram. O débito da saída é igual ao que a bateria aceitou. O cenário é `geothermal`, no servidor e no cliente.
