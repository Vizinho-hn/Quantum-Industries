# Auditoria de interfaces industriais

Base: main 95cea1b. Registro de telas em ClientMenus e de menus em ModMenuTypes. A mochila usa ChestMenu. Outros equipamentos podem ser operados diretamente no mundo.

| Interface | Classe ou provedor | Tipo e tema na base | Função e contrato preservados | Alteração necessária |
|---|---|---|---|---|
| Prensa | ElectromechanicalPressBlock, ElectromechanicalPressBlockEntity | Interação no mundo | Inserir lingotes, recolher chapas, partida a quente, energia, automação e NBT | Primeiro painel de processo ligado às duas pilhas reais |
| Termoelétrico | ThermoelectricScreen / Menu | Contêiner industrial cinza | Quatro módulos, inventário, eficiência, dois gráficos, proteção do servidor | Painel energético, vista do equipamento, escalas, legenda e diagnóstico |
| Mecânica QKS | GogglesReadings, MechanicalOverlayRenderer, HydraulicOverlayRenderer | Inspeção e overlay no mundo | RPM, carga, sentido, volante, guincho, molas, contribuições hidráulicas | Piloto mecânico e apresentação normal/avançada |
| Britador | MachineProcessingScreen / Menu | Contêiner de britagem | Insumo, produto, manivela, shift-click e progresso | Família de processo com acionamento |
| Fundidora de ligas | ElectricAlloySmelterScreen / MachineProcessingMenu | Contêiner de câmara de fundição | Dois metais, liga, energia e causas de pausa | Refeita em `PanelScreen`, com planta azul e conexões em 3D |
| Fornalha elétrica | ElectricFurnaceScreen / Menu | Contêiner térmico | Receita, inventário, calor, energia e causas de pausa | Refeita em `PanelScreen`, com planta azul e conexões em 3D |
| Serraria elétrica | ElectricSawmillScreen / Menu | Contêiner industrial | Quatro entradas, quatro saídas e reservas em curso | Processo com as duas grades 2×2 |
| Analisador da rede | ElectricalNetworkAnalyzerScreen / Menu | Painel de medição | Histórico, tendência e limites da rede | Família energética |
| Bancada empírica | EmpiricalAssayBenchScreen / Menu, AssayPictureRenderer | Instrumento científico | Quatro ensaios, amostras, ferramentas e prévia | Preservar superfícies de ensaio e legibilidade |
| Analisadores de pesquisa | ResearchTableScreen / Menu | ResearchTheme por tier | Árvore, base, receitas e relatórios | Preservar caderno, persistência e navegação |
| Engenharia | EngineeringScreen / Menu, TechnologyMap, EngineeringProjectionRenderer | Caderno ou tablet | Projetos, mapa, materiais, documentos, simulação, plantas e câmera | Preservar gestos, hitboxes, sobreposição contextual e ambos os temas |
| Códice | QuantumGuidebookScreen / Menu, CodexTheme | Tablet ciano | Busca, páginas, receitas JEI e visualizações | Reutilizar recursos e hierarquia |
| Equipamento pessoal | PersonalStorageItem.StorageMenu | ChestMenu e tela vanilla | Pilha vinculada, slots de mochila e expansão | Preservar os controles de contêiner |
| Energia e logística | GogglesReadings, ClientInspectionCache | HUD contextual | Cabo sem buffer, FE dos equipamentos, modos por face, gás, pressão, fluidos e tubos | Unificar apresentação, conservar as unidades e o alcance |
| Serraria e alternador | GogglesReadings, AlternatorDial, AlternatorInspectionHud | HUD próprio | Estado de corte, estoques visíveis, geração e transmissão | Alternador: mostrador ao lado da máquina, gráficos no Shift. Serraria: cartão de duas linhas, detalhes no Shift |
| Rede hidráulica | ClientHydraulicInspection | Snapshot sob demanda | Contribuição por roda | Manter escopo e custo da consulta |
| Configuração | ConfigurationWrenchItem, ConfigurableConduit, ConnectionModes | Item usado na face | AUTO, PUSH, PULL, NONE e persistência | Painel por face com confirmação do servidor |
| Receitas | QuantumJeiPlugin, ThermoelectricCategory | JEI | Categorias, ingredientes, resultados e navegação | Preservar área clicável e espaço de navegação |
| Tooltips | ComponentMaterialItem, HeatedIngotItem, ManualHammerItem, ScientificInstrumentItem, TestProbesItem, PhosphateFertilizerItem, EngineeringBlueprintItem, MaterialBlueprintItem, QuantumGuidebookItem, EnergyInspectionGogglesItem, ConfigurationWrenchItem e equipamentos pessoais | Texto de item | Propriedades de materiais, plantas, calibração, carga, equipamentos, instruções e idioma | Preservar Component e dados individuais |
| Outros processadores, geradores e armazenamento sem menu | MachineStatusInspectable, EnergyInspectable, FluidInspectable, ThermalInspectable e MechanicalParticipant | Mundo e óculos | Processos manuais, combustível, marteladas, torque, temperaturas e portas físicas | Aplicar somente métricas suportadas, sem criar slots virtuais |

O anel ThermalHistory registra quatro canais por segundo de máquina carregada. A leitura líquida inclui o custo dos ventiladores. O gerador tem reserva de 480 FE e transferência de até 32 FE. O valor de referência artística de 100.000 FE não representa o bloco. Na prensa, um lingote aquecido reduz a duração; um estoque incompatível ou uma pausa energética invalidam uma previsão contínua de tempo restante.
