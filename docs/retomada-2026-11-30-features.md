# Retomada — separação das features — 30/11/2026

## Escopo confirmado

O responsável aprovou a separação em duas features: `spaces` para espaços, membros e convites; `lists` para listas, categorias, itens e recorrências. Componentes compartilhados ficam em `common/presentation/components`. A regra permanente foi adicionada ao `AGENTS.md`.

## Estrutura entregue

- `features/spaces/presentation/SpacesScreen.kt` contém a tela de espaços e convites.
- `features/spaces/presentation/SpaceScreen.kt` contém a tela de detalhes, configurações e membros do espaço; recebe o conteúdo de listas por um slot de UI.
- `features/lists/presentation/ListsScreen.kt` contém a listagem de listas de um espaço.
- `features/lists/presentation/ListItemsScreen.kt` contém a tela de itens, agrupamento por estado e frequência, categorias e formulários de recorrência.
- `features/spaces/domain` e `features/spaces/data` contêm os contratos e a integração de espaços.
- `features/lists/domain` e `features/lists/data` contêm os contratos, regras e integração de listas e itens.
- `common/domain/ReadState.kt`, `common/time/Calendar.kt`, componentes de apresentação e utilitários Android do Firestore contêm abstrações realmente usadas pelas duas features.
- `App.kt` compõe as duas features e mantém a navegação; os ViewModels de espaços e listas mantêm operações separadas.

## Fluxo de exemplo

Ao abrir um espaço, `App.kt` entrega `ListsScreen` ao `SpaceScreen` por slot de composição. `ListsScreen` observa `ListRepository`, e tocar em um card abre `ListItemsScreen` pela rota de lista. A feature `spaces` não importa os modelos nem a apresentação de `lists`; o contador de listas recebido pela tela inicial é um fluxo simples de `ReadState<Int>`. O adaptador Android instancia os dois repositórios Firestore na raiz de composição.

## Validação e limites

- O comportamento de autenticação, convite, administração do espaço, criação e exclusão retomável de listas, categorias, recorrência e conclusão/reversão dos itens foi conservado nos novos ViewModels e telas.
- `:androidApp:assembleDebug` e `:shared:testAndroidHostTest` concluíram com sucesso; `git diff --check` também passou.
- A compilação Android validou o código comum no alvo Android. O alvo iOS e a renderização em emulador não foram validados nesta sessão.
- O emulador Android não está instalado neste ambiente, e o Software Engineering Hub privado continua inacessível pela consulta web. A estrutura foi conferida com o código local e as instruções de arquitetura.

## Próximo passo

Revisar visualmente os fluxos de navegação entre as duas features em emulador ou aparelho e compilar o alvo iOS em um ambiente com Xcode.
