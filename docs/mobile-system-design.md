# Mobile System Design do OurSpace

O MVP permite que casais de 20 a 35 anos organizem tarefas de casa em um espaço privado. A primeira jornada é criar o espaço, convidar outra pessoa pelo app e compartilhar uma lista de tarefas categorizadas, avulsas ou recorrentes.

A regra de recorrência, o convite pelo app e as permissões de edição e conclusão foram definidos com o responsável pelo produto. As escolhas técnicas estão registradas como propostas nas [ADRs](adr/README.md). O repositório já tem a base Kotlin Multiplatform com Compose para Android e iOS.

## Jornada do MVP

1. Entrar com e-mail e senha. Na rodada inicial de testes, as contas são provisionadas pela equipe. O app restaura a sessão e oferece a opção de sair.
2. Criar um espaço ou entrar com um código de convite. O criador gera o código pelo app e pode compartilhá-lo pelo menu do sistema. A pessoa convidada insere o código no app e vê o espaço ao aceitar.
3. Criar e abrir uma lista no espaço. Qualquer membro pode criar, editar e concluir tarefas. A edição exige um título e uma categoria em texto. A tarefa avulsa pode ter vencimento. A recorrente exige a primeira data válida para a regra escolhida.
4. A lista mostra o vencimento e um aviso discreto de atraso. Quando uma alteração é confirmada pelo servidor, os membros conectados que estão com a lista aberta recebem a atualização.

Cadastro público e recuperação de senha pelo app, listas de mercado com comportamento próprio, lembretes por push e escrita offline ficam para depois do piloto privado. O provisionamento e a recuperação assistida precisam estar disponíveis aos participantes do piloto.

## Regra de recorrência

- **Semanal.** A pessoa escolhe o dia da semana. A primeira data deve cair nesse dia.
- **A cada 30 dias.** A primeira data é a âncora. As próximas datas caem a intervalos de 30 dias corridos.
- Cada tarefa tem no máximo uma ocorrência aberta. Ao passar do dia do vencimento no fuso do espaço, a ocorrência fica em atraso. Datas intermediárias preservam o vencimento original e não criam novas pendências.
- Ao concluir, o servidor agenda a primeira data da regra estritamente posterior ao dia da conclusão no fuso do espaço. A nova ocorrência fica programada até a data prevista.
- Exemplo de aceite. Uma tarefa vence na segunda da semana 1. Na segunda da semana 2, continua atrasada desde a semana 1. Se for concluída na terça da semana 2, a próxima data é a segunda da semana 3.
- Propostas do MVP. Alterar título ou categoria preserva a ocorrência aberta. Alterar a regra ou o vencimento reprograma explicitamente a ocorrência aberta a partir da data selecionada. Uma tarefa avulsa sem vencimento permanece pendente até ser concluída.

## Arquitetura e dados

A UI e os ViewModels ficam no módulo compartilhado. O ViewModel recebe ações e expõe estado observável. Repositórios traduzem os dados remotos e expõem operações do produto. As integrações Firebase usam os SDKs oficiais por plataforma através de adaptadores. A regra que confirma uma conclusão e calcula a próxima data pertence ao servidor. Consulte a [ADR de stack](adr/001-stack-e-arquitetura.md) e a [ADR de colaboração](adr/003-colaboracao-e-recorrencia.md).

| Dado | Identidade e campos principais |
|---|---|
| Usuário | UID do Firebase Auth e nome de exibição. O e-mail permanece no Auth. |
| Espaço | ID, nome e fuso IANA sugerido pelo dispositivo na criação. O fuso fica fixo no piloto. |
| Membro | Par espaço e UID, com papel de proprietário ou membro. Um usuário pode participar de vários espaços. |
| Convite | Espaço, hash do código, autor, expiração e estado. Um código permite um único aceite. |
| Lista | ID, espaço e título. |
| Tarefa | ID, lista, título, categoria, regra de repetição, data inicial, ID e vencimento da ocorrência atual, revisão e última conclusão confirmada. |

Estrutura Firestore proposta. `users/{uid}` guarda o perfil próprio. `spaces/{spaceId}/members/{uid}` controla acesso e `users/{uid}/memberships/{spaceId}` permite descobrir os espaços da sessão. O servidor mantém os dois em uma transação. Listas e tarefas ficam em `spaces/{spaceId}/lists/{listId}/tasks/{taskId}`, com as listas nos documentos pais. O MVP guarda a última conclusão na tarefa. O histórico completo pode ser acrescentado se virar requisito.

## Operações e acesso

| Operação | Entrada e resultado |
|---|---|
| Criar espaço | Nome e fuso. Retorna o ID do espaço e cria a associação do proprietário. |
| Criar convite | ID do espaço. Apenas o proprietário recebe o código para compartilhar. |
| Aceitar convite | Código e sessão autenticada. Retorna o ID do espaço após consumir o convite e criar a associação. |
| Criar ou editar lista e tarefa | IDs do espaço e da lista conforme a operação, campos editáveis e revisão esperada na edição. Retorna o ID e a revisão confirmada. |
| Concluir tarefa | IDs do espaço, lista, tarefa e ocorrência. Retorna a conclusão confirmada ou a ocorrência atual se o pedido ficou desatualizado. |

As operações de escrita passam por funções autenticadas. Cada função checa a associação ativa e valida os dados antes de escrever. As regras do Firestore autorizam a leitura dos dados compartilhados somente aos membros e negam escrita direta dos clientes. A listagem de espaços parte do índice privado do usuário. Convites são consultados pelo servidor. Uma rejeição por sessão, acesso, conflito ou indisponibilidade recebe uma mensagem que indica como retomar o fluxo.

## Rede, desempenho e validação

- Atualização em tempo real para a lista aberta. Cancelar o listener ao sair da tela ou perder a sessão. No piloto, usar cache em memória e manter os dados da tela apenas durante a sessão. Marcar dados sem confirmação recente como desatualizados e exigir rede para confirmar alterações.
- Metas iniciais para validar no piloto em aparelhos físicos e Wi-Fi estável. P95 de abertura a frio até o primeiro estado interativo em até 3 s e P95 de conclusão até a atualização no segundo dispositivo em até 2 s. Medir antes de estabelecer limites de memória, tamanho e bateria.
- Hipótese de dimensionamento inicial para validação. Até 50 casais no piloto, com cenário de teste de 200 tarefas por lista. Observar leituras por abertura e latência antes de introduzir paginação.
- Medir falhas de login, convite e conclusão, tempo de abertura e propagação de alterações. Excluir e-mails, códigos e conteúdo das tarefas dos eventos e logs.
- Validar em dois aparelhos Android/iOS, com contas distintas, acesso negado a terceiros, convite expirado ou reutilizado, conclusão simultânea, atraso atravessando uma renovação e reconexão. Cobrir datas e permissões com testes de domínio e Firebase Emulator Suite. A configuração atual indica Android API 24 e iOS 18.2 como mínimos. Confirmar a compatibilidade desses alvos ao integrar a stack.

## Decisões e diagramas

- [ADRs](adr/README.md)
- [Diagramas de navegação, dados e recorrência](diagramas.md)
