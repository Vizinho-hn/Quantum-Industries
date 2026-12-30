# Quantum Industries no Linux headless

Comece pelo [AGENTS.md](../../../../AGENTS.md) e pela [quantum-neoforge](../SKILL.md). Este perfil cobre as tarefas do plugin local `quantum-industries` que funcionam sem interface gráfica.

## Ativação

Use Bash, um JDK 25 completo e Python 3 com `venv` e `pip`. Na raiz do projeto, execute `./tools/quantum-headless.sh`. O script mostra a versão do Java, prepara um ambiente virtual com pytest e Pillow, usa o wrapper do projeto e executa as duas verificações abaixo. Ele para no primeiro erro. A primeira execução pode precisar de rede.

Para manter as ferramentas ativas no terminal atual e rodar cada etapa manualmente, use

```bash
source tools/quantum-headless.sh
./gradlew :compileJava :verifyMechanicalFoundation
python3 -m pytest tests/test_*.py
```

- A detecção procura um JDK 25 em `JAVA_HOME`, no link opcional `.gradle/quantum-headless/jdk`, no `javac` do PATH e em `/usr/lib/jvm`. Se necessário, aponte `JAVA_HOME` para a raiz do JDK 25 antes de ativar.
- O ambiente virtual e o cache padrão ficam em `.gradle/quantum-headless/`, ignorado pelo Git. Para reutilizar um cache, defina `GRADLE_USER_HOME` ou aponte o link opcional `gradle-home` nessa pasta para o cache existente.
- Em redes com proxy, o perfil reconhece `HTTPS_PROXY` e `HTTP_PROXY` no formato `http://host:porta`, inclusive em minúsculas. Mantém as opções explícitas da JVM e usa o repositório de certificados Java do sistema quando disponível. Não coloque segredos em `JAVA_TOOL_OPTIONS`, pois a JVM imprime seu conteúdo.
- A JVM e o Gradle usam dois processadores e dois workers por padrão para respeitar a capacidade da VM. O script respeita os limites já definidos em `JAVA_TOOL_OPTIONS` e `GRADLE_OPTS`.
- Node.js e jq são opcionais para outras ferramentas. Os dois checks acima usam o wrapper e o Python. Feche o terminal após usar `source` para voltar ao ambiente anterior.

Confira as versões em [gradle.properties](../../../../gradle.properties), [build.gradle](../../../../build.gradle) e [gradle-wrapper.properties](../../../../gradle/wrapper/gradle-wrapper.properties). Para consultar assinaturas, use as fontes do projeto e os artefatos locais de Minecraft 26.1.2 e NeoForge 26.1.2.125, inclusive os do cache do Gradle.

## Escolha de skills

Use as três adaptações do repositório para tarefas específicas. Os scripts são equivalentes para trabalho headless e têm interface própria.

| Skill local | Uso |
| --- | --- |
| [quantum-redesign-visual](../../quantum-redesign-visual/SKILL.md) | Conferir um piloto 3D, seus cubos, atlas e escala antes da integração |
| [blockbench-model-architect](../../blockbench-model-architect/SKILL.md) | Planejar volumes, encaixes, pivôs e UVs em JSON |
| [minecraft-modding-framework](../../minecraft-modding-framework/SKILL.md) | Conferir ciclo de vida, registro e sincronização no NeoForge |

As seis skills seguintes estão disponíveis no catálogo da nuvem. Consulte só as que se aplicam à tarefa. As regras de versão e de segurança do projeto continuam valendo.

| Skill da nuvem | Aplicação no Quantum |
| --- | --- |
| `quantum-mod-development` | Preservar QKS, QES e a autoridade do servidor sobre inventários, custos, energia, fluidos, gases, descobertas e pesquisas. Isolar descobertas e pesquisas por jogador. |
| `minecraft-modding` | Verificar APIs, eventos e dependências nos artefatos da versão instalada. |
| `minecraft-testing` | Escolher contratos Python e conferir o resultado de `verifyMechanicalFoundation`, que chama `QksGeometrySelfCheck.verifyAll()`. |
| `minecraft-resource-pack` | Revisar referências de modelos, texturas, blockstates, definições de itens e traduções. |
| `minecraft-world-generation` | Revisar estaticamente chaves, dimensões, biomas e referências de dados sem abrir um mundo. |
| `minecraft-ci-release` | Conferir a compatibilidade com a CI, sem publicar artefatos nem alterar versões. |

Preserve IDs, receitas, saves e testes. Se um redesenho tornar inválida uma premissa de geometria antiga, mova apenas o exemplo antigo para uma fixture dedicada, mantenha a cobertura matemática e teste também o novo encaixe. Não faça commit, push, PR ou merge sem pedido explícito.

## Limites da verificação

Este perfil ignora `quantum-blockbench`, `quantum-blender`, `quantum-minecraft-live` e `quantum-mcdev`. Não instale os aplicativos ou conectores gráficos na nuvem. O script não inicia cliente nem servidor.

As fotos no Minecraft com `hideGui = true` e a validação visual no Blockbench e no Blender ficam para o ambiente local. Os testes headless verificam contratos e geometria, sem certificar a aparência em jogo.
