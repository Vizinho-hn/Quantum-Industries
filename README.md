# Quantum Industries

Mod de Minecraft dedicado à ciência, engenharia e automação industrial. A progressão depende de materiais, energia, processos e infraestrutura; estudos e ensaios são opcionais.

![Bancada de Ensaio Empírico](docs/design/bancada-de-ensaio/images/bancada-ferro.png)

## Estado do projeto

Protótipo jogável em desenvolvimento. Integração não significa validação completa; consulte a [dívida de validação](docs/VALIDATION.md).

| Era | Tema | Estado |
|---|---|---|
| I | Engenharia Mecânica e Ciência Empírica | Integrada, em estabilização |
| II | Revolução Elétrica e Ciências Térmicas | Integrada parcialmente, em desenvolvimento |
| III | Ondas Eletromagnéticas e Tecnologia Moderna | Planejada |
| IV | Engenharia Quântica | Planejada |
| V | Inteligência Artificial e Automação Autônoma | Planejada |

## Pilares

- Indústria: produzir, processar e automatizar.
- Ciência: observar, experimentar e documentar fenômenos.
- Engenharia: planejar e otimizar instalações.
- Multiplayer: conhecimento individual, máquinas compartilháveis.

## Motores físicos

| Motor | Responsabilidade |
|---|---|
| [QKS](docs/KINETIC_ENGINE_ARCHITECTURE.md) | Movimento e redes cinéticas |
| [QES](docs/ELECTRICAL_ENGINE_ARCHITECTURE.md) | Redes elétricas, armazenamento e perdas |
| [QTS](docs/THERMAL_ENGINE_ARCHITECTURE.md) | Energia térmica, temperatura e dissipação |

[Arquitetura integrada e conservação](docs/PHYSICS_SYSTEMS_ARCHITECTURE.md).

## Unidades

| Unidade | Significado |
|---|---|
| UM | Unidade de capacidade/carga mecânica do QKS |
| FE | Forge Energy, unidade elétrica do mod |
| TU | Unidade de energia térmica armazenada |
| uV | Unidade de vapor do mod |

FE/t e uV/t expressam taxas por tick. As unidades de gameplay não equivalem automaticamente a unidades SI.

## Como jogar

Requer Minecraft 26.1.2, NeoForge 26.1.2.125 e Java 25. Use o JAR compilado na instalação compatível. Consulte o Códice do Quantum Vault e o [catálogo de máquinas](docs/MACHINES.md). JEI é útil para consultar receitas.

Para abrir o cliente de desenvolvimento, use `./Jogar.sh` no Linux ou `Jogar.bat` no Windows.

## Desenvolvimento

Java 25, Gradle Wrapper 9.2.1. Internet necessária no primeiro build.

```bash
git clone https://github.com/Vizinho-hn/Quantum-Industries.git
cd Quantum-Industries
./gradlew build
./gradlew runClient
./gradlew runServer
```

No Windows, use `gradlew.bat`. Veja [testes e lançadores](docs/TESTING.md) e [contribuição](CONTRIBUTING.md).

## Documentação

- [Roadmap](ROADMAP.md)
- [Catálogo de máquinas](docs/MACHINES.md) e [itens](docs/ITEMS.md)
- [Arquitetura](docs/ARCHITECTURE.md)
- [Ciência e pesquisa](docs/SCIENTIFIC_RESEARCH.md)
- [Bancada de ensaio](docs/design/bancada-de-ensaio/README.md)
- [Prospecção mineral](docs/MINERAL_PROSPECTING.md)
- [Testes](docs/TESTING.md) e [validação](docs/VALIDATION.md)
- [Contribuição](CONTRIBUTING.md) e [instruções para agentes](AGENTS.md)

## Licença

**Todos os direitos reservados (© 2026 Hian e Guilherme).** A concepção e a idealização do Quantum Industries são atribuídas a Hian e Guilherme. O acesso público ao repositório não concede licença para copiar, modificar, redistribuir ou explorar os conteúdos originais do projeto. Consulte o arquivo [LICENSE](LICENSE) para os termos completos, respeitados os direitos e licenças de terceiros.
