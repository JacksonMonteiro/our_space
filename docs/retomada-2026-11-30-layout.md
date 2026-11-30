# Retomada — migração do layout aprovado — 30/11/2026

## Escopo

Migração da apresentação das telas de espaços, listas e itens para o layout aprovado no [Penpot](https://design.penpot.app/?screen=workspace&team-id=7cd71457-8d32-8044-8008-54cb9e759c9b&file-id=e7ca6b81-c0d3-8029-8009-06ca5d5be480&page-id=e7ca6b81-c0d3-8029-8009-06ca5d5be481). O escopo conserva os fluxos, operações, ViewModel e repositório do piloto.

## Entregue

- A tela **Meus espaços** usa hierarquia visual Material 3, estado vazio em card, card por espaço com total de listas ativas, estado do convite em card e ações para usar convite ou criar espaço.
- A tela do espaço mantém as abas **Listas**, **Configurações** e **Membros**. Os cards de lista mostram totais de tarefas pendentes para a data do espaço. Exclusões pendentes continuam retomáveis e ações existentes seguem nos mesmos handlers.
- A tela da lista organiza tarefas em cards com checkbox, categoria, prazo/atraso, recorrência e menu de edição/exclusão. Totais de itens pendentes e concluídos acompanham os grupos de frequência; o botão flutuante cria itens.
- Cards usam borda fina e cantos arredondados; o conteúdo adapta a largura até 680 dp na tela inicial e 800 dp nas telas internas. Formulários de espaço, convite, categoria, lista e tarefa, além de exclusões e conclusão/reversão, permanecem ligados ao fluxo existente.
- Totais só são mostrados quando as consultas do repositório estão em `Ready`; falha, acesso negado e ausência de rede não viram um zero enganoso. As datas e a separação entre pendentes e concluídas continuam usando a data civil do fuso do espaço.

## Caminho dos dados

Ao abrir um espaço, `ListsScreen` coleta as listas pelo repositório de listas. Cada card observa as tarefas da lista para exibir o total pendente. Ao abrir uma lista, `ListItemsScreen` usa `SpaceTask.isCompletedOn(today)` para separar as seções e seus badges. A data é atualizada a cada minuto enquanto a tela está aberta, para refletir a recorrência no fuso do espaço.

O layout não introduz novos campos, gravações, rotas ou contratos de persistência. A observação de tarefas para subtotais pode aumentar leituras conforme a quantidade de listas compostas na tela; acompanhar isso no piloto.

## Arquivos

- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/features/spaces/presentation/SpacesScreen.kt` e `SpaceScreen.kt` — telas de espaços e detalhes.
- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/features/lists/presentation/ListsScreen.kt` e `ListItemsScreen.kt` — telas de listas e itens.
- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/common/presentation/components/` — componentes de apresentação reutilizados.
- `docs/mobile-system-design.md` — apresentação, comportamento dos totais e considerações de leitura.
- `docs/retomada-2026-11-30-layout.md` — este ponto de continuidade.

## Validação e limites

- `:androidApp:assembleDebug` e `:shared:testAndroidHostTest` concluíram com sucesso antes da separação de features; a validação após a separação está registrada em [retomada da separação por feature](retomada-2026-11-30-features.md).
- `git diff --check` passou nos arquivos alterados nesta migração.
- Não houve inspeção visual em emulador Android ou simulador iOS nesta sessão. O emulador não está disponível neste ambiente e o ADB não conseguiu iniciar seu daemon sob as restrições de socket. A conferência visual em aparelho e a revisão da acessibilidade continuam pendentes.
- O Software Engineering Hub privado não estava acessível na consulta anterior desta tarefa; a migração foi conferida com as fontes locais e o layout aprovado no Penpot.

## Próximo passo

Revisar as três telas em tamanhos de telefone e tablet e confirmar o custo de leitura dos subtotais com várias listas. Ajustes posteriores no layout podem ser feitos manualmente no arquivo Penpot aprovado.
