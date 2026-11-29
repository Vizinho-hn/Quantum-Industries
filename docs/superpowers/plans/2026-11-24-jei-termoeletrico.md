# Gerador termoelétrico no JEI — plano de implementação

> **Para agentes:** execute as etapas em ordem e verifique cada resultado antes de avançar.

**Objetivo:** mostrar em **U** as fontes quentes e frias e quanto cada par rende inicialmente.

**Arquitetura:** uma categoria JEI exclusiva renderiza a tabela. O servidor e o JEI compartilham os valores efetivos de contato, e o JEI calcula as estimativas com o `ThermoelectricModel` existente.

**Stack:** Java 25, Minecraft 26.1.2, NeoForge 26.1.2.125 e o JEI opcional já configurado.

**Design:** [Gerador termoelétrico no JEI](../specs/2026-11-24-jei-termoeletrico-design.md).

## Restrições

- Não mude a física, a pesquisa, as dependências ou os dados salvos da máquina.
- A porcentagem é do teto de **6 FE/t**, não eficiência termodinâmica.
- Traduza a interface para PT-BR e EN-US. Preserve alterações locais alheias. Não faça commit sem autorização.

## Implementação e verificação

- [ ] Em `tests/br/com/quantumindustries/energy/ThermoelectricModelCheck.java`, teste a estimativa inicial com fogo + gelo azul (`62500` unidades escaladas), lava + gelo azul (`0`) e o empate inicial a 20 °C entre água parada e corrente, embora só a primeira acumule calor. Execute `./gradlew --offline verifyThermoelectricModel` antes e depois da implementação.
- [ ] Em `ThermoelectricModel.java`, exponha os níveis efetivos de contato (`300`, `220`, `180`, `140`) e `initialPowerNumerator(int hot, Coolant coolant)`, delegando a `powerNumerator(hot, coolant.temperature(coolant.initialHeat()), coolant)`. Em `ThermoelectricGeneratorBlockEntity.java`, use as constantes nos mesmos ramos, sem alterar os critérios de detecção.
- [ ] Em `src/client/java/br/com/quantumindustries/client/jei/`, adicione a categoria de comparação e registre-a em `QuantumJeiPlugin.java` com o gerador como estação de fabricação para **U**. Mostre as quatro famílias quentes e os seis refrigerantes reais, excluindo `NONE`; confirme que lava aparece como superaquecimento, não como melhor opção.
- [ ] Adicione os textos nos arquivos `pt_br.json` e `en_us.json` em `src/main/resources/assets/quantumindustries/lang/`. Documente o atalho e o significado da porcentagem em `docs/ERA2_CONVERSION.md` e na seção pertinente do `README.md`.
- [ ] Execute `./gradlew --offline compileJava verifyThermoelectricModel` com JDK 25. Se houver cliente disponível, verifique **U**, ordenação, os dois tipos de água e tooltips em PT-BR; reporte separadamente se não conseguir verificar a tela no jogo.
