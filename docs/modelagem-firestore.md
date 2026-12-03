# Modelagem de dados do Firestore

Modelo aprovado para o piloto Spark, com criação de espaços, convites, listas e tarefas implementados no Android. A estratégia de acesso direto está no [ADR 007](adr/007-piloto-spark.md). A identidade vem do Firebase Authentication. O Firestore organiza os dados em documentos e subcoleções. Veja as relações no [diagrama UML](diagramas.md#modelo-de-dados) e a justificativa no [ADR 006](adr/006-modelagem-firestore.md).

## Documentos

Os identificadores entre chaves são IDs de documento. Campos de auditoria e expiração usam `Timestamp` do Firestore, preenchido pelo servidor. Datas de tarefas usam o formato `AAAA-MM-DD` e são interpretadas no fuso IANA do espaço.

| Caminho | Campos e responsabilidade |
|---|---|
| `users/{uid}` | `displayName` (texto opcional). Perfil privado, identificado pelo UID do Auth. A conta pode entrar e ver a tela vazia mesmo sem perfil ou associações. E-mail e senha ficam no Auth. |
| `users/{uid}/memberships/{spaceId}` | `joinedAt` (Timestamp) e `sourceInvite` opcional. Índice privado dos espaços da conta. O ID do documento aponta para o espaço. |
| `spaces/{spaceId}` | `name`, `timeZone` e `pin` (texto), `createdAt` e `updatedAt` (Timestamp). `status` (`active` ou `deleting`) e `createdByUid` (texto) completam o documento. O nome é editável por qualquer administrador. O fuso e o PIN ficam fixos no piloto. As regras podem consultar o PIN ao decidir o aceite. O documento do espaço é legível apenas após a associação, e seus membros podem ler o PIN como parte do documento. |
| `spaces/{spaceId}/members/{uid}` | `role` (`admin` ou `member`), `joinedAt` (Timestamp). `displayName` e `sourceInvite` opcionais. Fonte de autoridade para acesso e permissões no espaço. |
| `spaces/{spaceId}/lists/{listId}` | `title` (texto), `revision` (inteiro), `createdAt` e `updatedAt` (Timestamp). `status` (`active` ou `deleting`). O caminho identifica o espaço pai. |
| `spaces/{spaceId}/listDeletions/{listId}` | `status` (`pending` ou `completed`), `createdAt` e `completedAt` (Timestamp), mais `title` somente enquanto pendente. O marcador permanece depois da remoção do conteúdo e bloqueia a reutilização do ID. |
| `spaces/{spaceId}/lists/{listId}/categories/{categoryId}` | `name` (texto). A categoria pertence à própria lista. |
| `spaces/{spaceId}/lists/{listId}/tasks/{taskId}` | `title` (texto), `categoryId` (texto opcional), `recurrence` (mapa), `openOccurrence` e `lastCompletion` (mapas opcionais), `revision` (inteiro), `createdAt` e `updatedAt` (Timestamp). |
| `invites/{token}` | Token aleatório e difícil de adivinhar como ID. `spaceId`, `createdByUid`, `createdAt`, `revokedAt`, `acceptedAt` e `acceptedByUid`. A expiração é calculada a partir de `createdAt` do servidor, por até 24 horas. Após o login, o app pode consultar um convite individual pelo token do link. A listagem de convites exige permissão administrativa no espaço. |
| `invites/{token}/acceptance/{uid}` | Escrita auxiliar com UID e token no caminho e PIN informado no campo `pin`, com leitura negada a clientes. As regras comparam o PIN ao campo `pin` do espaço. Se aprovado, o mesmo lote consome o convite e cria a associação e o índice. O app remove o comprovante auxiliar após a confirmação. A manutenção manual pode limpar comprovantes remanescentes. |


## Prazos, recorrência e conclusão

| Mapa da tarefa | Conteúdo |
|---|---|
| `recurrence` | `type` com `once`, `weekly`, `every30Days`, `every60Days` ou `custom`. O tipo `custom` exige `intervalDays` inteiro de 1 a 365. Agendamentos recorrentes exigem `startDate`. `weekly` também exige `weekday` com valor ISO de 1 (segunda) a 7 (domingo), coerente com `startDate`. |
| `openOccurrence` | `id` (texto) e `dueDate` (data opcional para uma ocorrência avulsa). Sua ausência indica que a tarefa avulsa foi concluída. |
| `lastCompletion` | `occurrenceId`, `completedByUid` (texto), `completedAt` (Timestamp) e `dueDate` (data ISO opcional). Guarda a última conclusão e o prazo anterior para permitir desfazê-la. Para uma tarefa avulsa sem prazo, `dueDate` é nulo. Se um documento legado não tem esse campo, o app tenta recuperar a data recorrente mais recente até a conclusão. |

Uma tarefa tem no máximo uma ocorrência aberta. Uma ocorrência vencida conserva seu prazo até ser concluída. Em uma única transação, o app verifica a associação e o ID da ocorrência, registra a conclusão e o prazo anterior e remove a ocorrência avulsa ou agenda a primeira data da regra posterior ao dia da conclusão. Ao receber novamente o ID já concluído, devolve o estado atual sem avançar a recorrência outra vez. Se a pessoa desfizer a conclusão, outra transação valida esse ID, restaura a ocorrência e seu prazo e remove `lastCompletion`. O estado de atraso é calculado a partir do prazo no fuso do espaço. A categoria, quando informada, precisa existir dentro da lista da tarefa. Alterações concorrentes de lista ou tarefa usam a revisão esperada para detectar conflito.

## Consultas e permissões

- **Meus espaços.** Consulte o índice privado da conta autenticada e obtenha os espaços pelos IDs retornados. Uma consulta vazia mostra a opção de criar o primeiro espaço. O nome vem do documento do espaço, então renomear dispensa atualizar o índice de cada membro.
- **Espaço selecionado.** Leia o espaço e suas listas. Ao abrir uma lista, consulte suas categorias e observe suas tarefas. As regras autorizam os dados do espaço pela existência do documento de membro do UID autenticado. Leituras diretas de dados filhos também exigem que seus documentos pais de negócio existam.
- **Configurações.** Administradores renomeiam espaços e gerenciam convites no app. Promoção de membro e exclusão completa de espaço ficam manuais no Spark.
- **Convite pendente.** Guardar o token no dispositivo durante login e até aceitar, cancelar ou expirar. Mostrar o cartão na Home e pedir o PIN somente ao tocar em **Entrar**. O cartão pendente permite consultar o convite individual. As listas e o documento do espaço permanecem protegidos até o aceite.
- **Escritas.** O SDK do app envia lotes e transações. As regras comparam o UID autenticado, a associação, o papel e os estados antes e depois da operação. O aceite precisa vincular todas as escritas ao mesmo token, UID e espaço, exigir papel `member` para o convidado e validar prazo, revogação, uso anterior e PIN. O PIN informado fica no comprovante restrito, fora dos documentos legíveis do convite e da associação. [Regras para operações atômicas](https://firebase.google.com/docs/firestore/security/rules-conditions)

## Exemplo de evolução dos documentos

1. **Antes da criação.** As contas de exemplo `uidA` e `uidB` existem no Auth. Ambas consultam suas associações e recebem zero espaços.
2. **Criação.** A conta A cria `casa` com o nome “Nossa casa” e o fuso `America/Fortaleza`. O app grava juntos `spaces/casa`, `spaces/casa/members/uidA` com papel `admin` e `users/uidA/memberships/casa`. A seção de listas começa vazia.
3. **Lista e configurações.** A cria `spaces/casa/lists/rotina` com o título “Rotina da casa”. Ao renomear o espaço nas configurações, só o documento `spaces/casa` muda. Antes de emitir um link, o espaço precisa ter seu PIN fixo definido no documento.
4. **Convite e aceite.** A gera um link de uso único, válido por até 24 horas, e compartilha o PIN separadamente. B abre o link e autentica-se. O convite aparece na Home como pendente. Ao tocar em **Entrar**, B informa o PIN. As regras verificam o prazo, a revogação, o uso anterior e o PIN. O aceite registra o consumo e cria `spaces/casa/members/uidB` e `users/uidB/memberships/casa` na mesma transação. Uma tentativa com PIN incorreto preserva o convite. B passa a ver o espaço e a lista que A criou. Nas próximas visitas, o vínculo libera a entrada sem pedir PIN. [Transações do Firestore](https://firebase.google.com/docs/firestore/manage-data/transactions)

## Exclusão

A exclusão completa da lista ocorre pelo app em lotes de até 50 documentos. Na transição para `deleting`, o app cria o marcador de limpeza na mesma transação. Enquanto a limpeza estiver pendente, as regras permitem que membros removam filhos e bloqueiam novas criações ou edições. Após consultar as subcoleções no servidor e confirmar que estão vazias, o app remove o documento da lista e conclui o marcador em uma transação. A exclusão completa do espaço fica manual no piloto. Bloqueie o acesso pelo estado `deleting` e remova os índices dos membros, convites, subcoleções e o documento do espaço. Excluir apenas o documento pai pelo SDK preserva suas subcoleções. [Modelo de dados do Firestore](https://firebase.google.com/docs/firestore/data-model)

## Ponto de retomada

A criação de espaços e a gestão de convites, listas e itens usam o Firestore diretamente no Android. A configuração administrativa do espaço é tratada fora do gerenciamento de listas. Consulte o [guia da integração](integracao-firebase.md) e o [ADR 007](adr/007-piloto-spark.md) para retomar a validação e publicação.
