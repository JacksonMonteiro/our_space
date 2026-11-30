# AGENTS.md — OurSpace

Estas instruções se aplicam ao repositório inteiro. O OurSpace usa Kotlin Multiplatform e Compose Multiplatform para Android e iOS. Aplique boas práticas de Android preservando a portabilidade do código compartilhado.

## Aprovação antes de alterar

- Aguarde a aprovação explícita do responsável pelo projeto antes de modificar código, documentação, testes, dependências, configurações ou qualquer outro arquivo. A regra também vale para correções pequenas e para alterações em serviços do projeto, incluindo o hub.
- Fora dos modos de Planejamento e Objetivo, apresente primeiro um resumo breve do que você entendeu do pedido, do resultado esperado e do escopo da mudança. Pergunte se o entendimento está correto ou precisa de ajustes e aguarde a confirmação antes de editar.
- Nos modos de Planejamento e Objetivo, use o plano ou o escopo apresentado nesses fluxos como base para a aprovação. Aprontar um plano ou iniciar um objetivo por si só não autoriza alterações. Se o usuário aprovar explicitamente aquele escopo, execute-o sem pedir uma segunda confirmação.
- Antes da aprovação, você pode ler o código, consultar a documentação e preparar uma proposta. Uma vez aprovado o escopo, execute e valide o trabalho dentro dele. Se descobrir que precisa ampliá-lo, explique o motivo e aguarde aprovação para a ampliação.

## Clean Architecture com Feature First

Organize a lógica compartilhada em `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/`. Use `features/<feature>/` como unidade de organização. Crie as camadas conforme a feature precisar delas. Cada pasta de `features/` deve conter somente uma feature. Esta árvore ilustra a estrutura a adotar ao implementar as funcionalidades.

```text
ourspace/
├── features/
│   ├── auth/
│   │   ├── presentation/
│   │   ├── domain/
│   │   └── data/
│   ├── spaces/
│   │   ├── presentation/
│   │   ├── domain/
│   │   └── data/
│   └── lists/
│       ├── presentation/
│       ├── domain/
│       └── data/
└── common/
    ├── presentation/components/
    ├── domain/
    └── data/
```

- Mantenha cada feature em uma pasta própria. No OurSpace, `spaces` contém espaços, membros e convites; `lists` contém listas, categorias, itens e recorrências. Não coloque código de listas dentro de `spaces`, nem o inverso.
- Mantenha cada tela em seu próprio arquivo de apresentação. Um arquivo de tela deve declarar somente a tela e os componentes locais daquela tela; não use arquivos agregadores como `SpaceScreens.kt` para reunir telas de features diferentes.
- Coloque componentes de UI em `common/presentation/components/` somente quando forem reutilizados por duas ou mais features. Componentes usados por uma única feature permanecem dentro dela.
- Faça a composição entre features no ponto de entrada ou na navegação do app. Troque dados e ações por contratos e callbacks; não importe implementações de apresentação de uma feature dentro da outra.

- **`presentation`** contém telas Compose, contratos MVI e ViewModels. Depende dos contratos e casos de uso do domínio.
- **`domain`** contém modelos, regras de negócio, contratos de repositório e casos de uso. Mantenha essa camada independente de Android, Compose, Firebase e das implementações de dados. Use casos de uso para encapsular regras ou orquestrar operações quando isso der clareza ao fluxo.
- **`data`** contém implementações de repositório, fontes de dados e conversões entre modelos de infraestrutura e de domínio. Use o padrão Repository para definir o acesso aos dados da feature. Declare o contrato no domínio, implemente-o em dados e injete as dependências por construtor. Preserve os tipos de SDK na fronteira da integração.
- **`common`** recebe componentes realmente compartilhados entre features. Organize-os por responsabilidade e preserve as mesmas fronteiras quando houver domínio e dados compartilhados. Comece dentro da feature quando o uso for local. Evite dependências entre implementações internas de features.
- Mantenha código específico de plataforma em `androidMain` ou `iosMain`, conforme o caso. Use os pontos de entrada e a composição do app para conectar implementações aos contratos.

## Navegação compartilhada

- Use Navigation 3 para definir destinos e controlar a pilha de navegação em `commonMain`. Conecte a navegação às telas por callbacks e passe identificadores nas rotas quando o destino precisar localizar dados.

## MVI e ViewModels

- A tela renderiza um estado imutável (`UiState`) e encaminha ações do usuário (`UiAction`) à ViewModel. A ViewModel processa as ações, aciona o domínio e publica o próximo estado em um `StateFlow` somente leitura. Modele carregamento, sucesso e falha conforme o fluxo.
- Use ViewModels para manter o estado da apresentação e executar trabalho assíncrono dentro de um escopo vinculado ao seu ciclo de vida. Colete o estado respeitando o ciclo de vida na UI. Mantenha referências a `Activity`, `View` e outros objetos de UI fora da ViewModel.
- Represente condições duráveis, como a sessão autenticada, no estado observado pela UI. Quando houver uma ação pontual, defina como ela é consumida para evitar perda ou repetição indevida ao recriar a tela.
- Preserve a separação entre regras de negócio, estado de tela e chamadas ao SDK. Na validação, cubra os caminhos relevantes de sucesso, falha e recuperação. Informe quais plataformas e cenários foram efetivamente verificados.

## Documentação e continuidade

- Ao iniciar ou retomar uma tarefa, leia o [README](README.md), o [Mobile System Design](docs/mobile-system-design.md) e os [ADRs relevantes](docs/adr/README.md). Confira o código e os testes antes de assumir o que já funciona. Separe o que está planejado, implementado e validado.
- Nos arquivos Kotlin criados ou alterados, escreva ou atualize o KDoc das declarações que a mudança introduzir ou afetar. Documente responsabilidades, contratos, invariantes e efeitos relevantes. Use tags como `@param`, `@return` e `@throws` quando acrescentarem informação ao contrato.
- Inclua a atualização da documentação no escopo da tarefa. Atualize o README para mudanças de uso ou execução, o Mobile System Design e os [diagramas](docs/diagramas.md) para mudanças nos fluxos ou no sistema, e os ADRs para decisões arquiteturais relevantes.
- Registre o ponto de retomada em `docs/` junto com a entrega quando houver progresso de implementação. Indique o que foi entregue, o que foi verificado, pendências ou bloqueios e o próximo passo acordado. Inclua referências aos arquivos e decisões relevantes para que outra conversa ou agente consiga continuar com evidências.
- Consulte o [Software Engineering Hub](https://software-engineering-hub.infor-jackson324.chatgpt.site/) para entender a etapa do backlog, seus critérios e as competências que a entrega deve ajudar a desenvolver. Use essas informações nas explicações e confira a implementação no repositório. Se o hub estiver inacessível, indique essa limitação e use as fontes locais disponíveis.

## Entrega com explicação didática

Toda entrega de desenvolvimento inclui código documentado e uma explicação técnica em português. Comece pelo comportamento entregue. Mostre como um caso real percorre o código, aponte os arquivos principais e explique por que as responsabilidades foram distribuídas daquela forma. Descreva as regras aplicadas, os trade-offs relevantes e como os cenários foram verificados. Inclua as limitações de validação e as pendências que afetem a retomada.

Na etapa **Autenticação e sessão** do hub, por exemplo, explique como a ação de login por e-mail e senha passa da tela para a ViewModel e chega ao Firebase Authentication pelo repositório. Mostre como o resultado vira estado de tela, como a sessão restaurada orienta a navegação e como o logout encerra a sessão. Relacione a explicação às verificações com as contas previamente provisionadas do piloto.
