# Contribuindo

Quantum Industries é desenvolvido em colaboração. O objetivo deste documento é manter o trabalho organizado e evitar conflitos no código.

## Antes de começar
1. Leia o [README](README.md), o [Roadmap](ROADMAP.md) e os documentos em `docs/`.
2. Confirme com a equipe qual tarefa está em andamento.
3. Atualize sua branch a partir de `main` antes de começar.
4. Não adicione dependências ou altere versões do Minecraft/NeoForge sem alinhar com a equipe.

## Fluxo recomendado

- `main`: linha principal, deve permanecer compilável.
- `feat/nome-curto`: novas funcionalidades.
- `fix/nome-curto`: correções.
- `docs/nome-curto`: documentação.
- `chore/nome-curto`: manutenção de infraestrutura, CI e higiene, sem gameplay.
- Abra Pull Request para integrar mudanças em `main`.
- Prefira commits pequenos, com mensagens objetivas.
- Não faça force-push em branches compartilhadas.

## Revisão e testes
- Explique o problema e a solução no Pull Request.
- Liste os testes executados e o resultado.
- Inclua imagens ou vídeos quando mudanças visuais precisarem de contexto.
- Não declare uma tarefa concluída sem testar o comportamento relevante.

## Convenções iniciais
- Use nomes de classes e métodos em inglês, seguindo convenções Java.
- Mantenha comentários úteis e evite comentários que apenas repetem o código.
- Prefira sistemas orientados a dados quando isso reduzir duplicação.
- Não coloque regras de jogo críticas apenas no cliente.
- Não misture dados de pesquisa de jogadores diferentes.

## Segurança e segredos
- Nunca envie tokens, senhas, chaves privadas ou arquivos locais sensíveis.
- Não compartilhe credenciais GitHub entre colaboradores; cada pessoa usa sua própria conta.
- Revise `git diff` antes de cada commit.

## Integração contínua e proteção de main

A main só recebe PR com CI verde. Exija os checks estáveis `build` (Quantum Industries CI) e `integration` (Quantum Industries Integration) após a primeira execução dos workflows. O primeiro é obrigatório em todo PR; o segundo executa as suítes dedicadas quando há alterações relevantes e em pushes da main. PRs exclusivamente documentais registram explicitamente o skip das etapas pesadas. Alterações na CI também exigem integração. A verificação semanal/manual estendida é adicional, não um substituto para os checks obrigatórios. Não desabilite testes para aprovar uma alteração; uma regressão exige diagnóstico e correção.

O administrador deve habilitar as regras no GitHub: Settings → Branches → Add branch protection rule (ou Rules → Rulesets), selecionar `main`, exigir PR e status checks, selecionar os dois checks após eles aparecerem, exigir branch atualizada quando apropriado, impedir force-push e exclusão e evitar bypass indiscriminado. O arquivo YAML não ativa essas proteções. Veja [testes](docs/TESTING.md).

## Dívida de validação

Nenhuma nova máquina entra na main sem linha em [docs/VALIDATION.md](docs/VALIDATION.md). Cada item pendente deve ter uma issue vinculada; para a dívida histórica, as propostas aguardam autorização de criação. Registre responsável, escopo, SHA, data e evidência de testes. CI verde não substitui QA visual ou playtest humano quando pertinentes.
