# Mobile System Design do Meu Espaço

O MVP do Meu Espaço permite que casais de 20 a 35 anos organizem tarefas de casa em um espaço privado. A primeira jornada é criar o espaço, convidar outra pessoa pelo app e compartilhar uma lista de tarefas categorizadas, avulsas ou recorrentes.

A regra de recorrência, o convite pelo app e as permissões de edição e conclusão foram definidos com o responsável pelo produto. As escolhas técnicas estão registradas nas [ADRs](adr/README.md). O repositório já tem a base Kotlin Multiplatform com Compose para Android e iOS.

## Identidade da aplicação

- O nome exibido no launcher e nas informações do app é **Meu Espaço** no Android e no iOS.
- O ícone Android usa um símbolo geométrico de lar compartilhado, com fundo escuro e formas claras e verdes. A versão adaptativa inclui uma camada monocromática para os launchers que oferecem ícones temáticos; recursos por densidade cobrem versões anteriores.
- O ícone do iOS permanece o recurso existente, pois a criação de ícone nesta entrega foi solicitada para Android.

## Jornada do MVP

1. Entrar com e-mail e senha. Na rodada inicial de testes, as contas são provisionadas pela equipe. O app restaura a sessão e oferece a opção de sair.
2. Ver **Meus espaços**. Uma conta sem espaços pode criar o primeiro. Ao abrir um link, o app preserva o convite durante o login e exibe um cartão **Convite pendente** na Home.
3. Tocar em **Entrar** no cartão e digitar o PIN fixo recebido separadamente. Um aceite confirmado abre o espaço e substitui o convite pendente pela associação permanente. Nas visitas seguintes, a conta abre o espaço diretamente. Dentro do espaço, **Listas** reúne as listas e tarefas, **Configurações** permite renomear o espaço e **Membros** reúne a gestão de convites. Promoção e exclusão de espaços ficam como operações manuais no piloto Spark.
4. A lista mostra o vencimento e um aviso discreto de atraso. Quando uma alteração é confirmada pelo servidor, os membros conectados que estão com a lista aberta recebem a atualização.

Cadastro público e recuperação de senha pelo app, listas de mercado com comportamento próprio, lembretes por push e escrita offline ficam para depois do piloto privado. O provisionamento e a recuperação assistida precisam estar disponíveis aos participantes do piloto.

## Temporizadores no Android

O menu inferior do Android fica visível em toda a sessão autenticada. Temporizadores abre sobre o caminho de Espaços. A aba Espaços ou o botão Voltar na raiz de Temporizadores retoma a tela e a aba da lista em que a pessoa estava. Um convite ainda leva à tela inicial de Espaços. A lista abre um destino próprio de criação, com duração digitável em três campos e nome opcional. O app retorna à lista após salvar e a contagem começa com uma ação explícita. Na lista, o temporizador pode ser iniciado, pausado, retomado, reiniciado ou excluído. A lista mostra o total salvo e os cartões apresentam a fase atual, a duração restante e sua proporção em relação à duração original, seguindo o [quadro Temporizadores · contagens](https://design.penpot.app/?screen=workspace&team-id=7cd71457-8d32-8044-8008-54cb9e759c9b&file-id=e7ca6b81-c0d3-8029-8009-06ca5d5be480&page-id=c85c2d50-5dee-807d-8009-09834dacfe66&board-id=c85c2d50-5dee-807d-8009-0983b5eab143). Formulário, estado e regras ficam na feature compartilhada. A composição Android fornece o DataStore e o alarme do sistema.

A duração e o prazo ficam no aparelho, mesmo após logout. O alarme toca até a pessoa dispensá-lo ou por até dois minutos. Alarmes e notificações precisam de autorização do sistema. Após reinicialização do aparelho, prazos futuros são restaurados e os vencidos são concluídos em silêncio. Consulte a [decisão de persistência local](adr/008-temporizadores-locais.md).

## Regra de recorrência

- **Semanal.** A pessoa escolhe o dia da semana. A primeira data deve cair nesse dia.
- **A cada 30 ou 60 dias e personalizada.** O primeiro vencimento ancora a série. O intervalo personalizado vai de 1 a 365 dias corridos.
- Cada tarefa tem no máximo uma ocorrência aberta. Ao passar do dia do vencimento no fuso do espaço, a ocorrência fica em atraso. Datas intermediárias preservam o vencimento original e não criam novas pendências.
- Ao concluir, o app agenda a primeira data da regra estritamente posterior ao dia da conclusão no fuso do espaço. A nova ocorrência fica programada até a data prevista.
- Exemplo de aceite. Uma tarefa vence na segunda da semana 1. Na segunda da semana 2, continua atrasada desde a semana 1. Se for concluída na terça da semana 2, a próxima data é a segunda da semana 3.
- Propostas do MVP. Alterar título ou categoria preserva a ocorrência aberta. Alterar a regra ou o vencimento reprograma explicitamente a ocorrência aberta a partir da data selecionada. Uma tarefa avulsa sem vencimento permanece pendente até ser concluída.

## Apresentação das tarefas

- A lista abre em **Pendentes** e oferece a aba **Concluídas**, com contagem e estado vazio para cada uma. Cada aba mostra apenas os grupos de recorrência que contêm itens. Os prazos são ordenados dentro de cada grupo, com itens sem data no fim.
- Tarefas avulsas concluídas permanecem em **Concluídas**. Para recorrências, a conclusão grava `lastCompletion` e cria a próxima `openOccurrence`; a UI mantém a tarefa em **Concluídas** enquanto a próxima data ainda é futura no fuso do espaço. No próprio dia previsto, ela passa a **Pendentes** e pode ser concluída novamente.
- A caixa de seleção também permite desfazer uma conclusão. O app restaura o ID e o prazo da ocorrência anterior por transação, removendo `lastCompletion`. O próximo toque conclui a ocorrência restaurada. Conclusões novas guardam o prazo anterior para que a reversão preserve a data original.
- **Criar item** abre uma tela própria a partir de qualquer aba. Voltar mantém a aba anterior e salvar retorna a Pendentes. O formulário mostra o campo de dias ao escolher Personalizada.
- O prazo é escolhido por calendário. A interface mostra `dd/MM/yyyy`, enquanto o Firestore conserva a data civil ISO `yyyy-MM-dd`; a conversão do seletor usa UTC para não deslocar o dia por fuso horário.
- A tela atualiza a data do espaço periodicamente enquanto está aberta. Isso aplica a mudança de seção sem gravação agendada no servidor, preservando o funcionamento no plano Spark.

## Apresentação das telas

- As telas de espaços, listas e itens seguem o arquivo aprovado no [Penpot](https://design.penpot.app/?screen=workspace&team-id=7cd71457-8d32-8044-8008-54cb9e759c9b&file-id=e7ca6b81-c0d3-8029-8009-06ca5d5be480&page-id=e7ca6b81-c0d3-8029-8009-06ca5d5be481), aplicando os tokens de cor já definidos pelo tema do app e componentes Material 3.
- A apresentação prioriza cards com contorno fino, cantos arredondados, hierarquia tipográfica, espaçamento lateral de 20 dp, áreas de conteúdo limitadas em telas largas e ações primárias em botões flutuantes estendidos. A navegação por abas, configurações, membros, convites e formulários existentes permanece nos fluxos atuais.
- Os cards de espaço mostram a quantidade de listas ativas após a consulta ficar pronta. Os cards de lista mostram tarefas pendentes pela regra de ocorrência no fuso do espaço. A lista aberta mostra totais de pendentes e concluídas e mantém os grupos por frequência.
- Contadores só exibem números confirmados em `ReadState.Ready`; durante carregamento, sem conexão ou em falha, a interface comunica o estado em vez de apresentar zero. A lista/tarefas já são consultas observáveis do repositório; a contagem não altera documentos ou regras do Firestore.
- A tela de listas coleta tarefas das listas visíveis para atualizar seus subtotais. Observar a quantidade de leituras no piloto conforme o número de listas por espaço.
- As telas e regras seguem a separação por feature: `spaces` cuida de espaços, membros e convites; `lists` cuida de listas, categorias, itens e recorrências. O app conecta essas telas na raiz da navegação por slots e callbacks. Componentes usados nas duas features ficam em `common/presentation/components`; componentes de uso local permanecem junto da tela.

## Arquitetura e dados

A UI e os ViewModels ficam no módulo compartilhado, organizados por feature em `features/spaces` e `features/lists`. Cada feature mantém seus próprios modelos de domínio, contratos de repositório, ViewModels, telas e adaptadores de dados. O app compõe as duas features no ponto de navegação; componentes visuais realmente reutilizados ficam em `common/presentation/components`. Os repositórios traduzem os dados remotos e expõem operações do produto. As integrações Firebase usam os SDKs oficiais por plataforma através de adaptadores. No piloto Spark, o app calcula a próxima ocorrência e executa as operações diretamente no Firestore. As regras de segurança do Firestore autorizam as leituras e escritas. Consulte a [ADR de stack](adr/001-stack-e-arquitetura.md) e a [ADR de colaboração](adr/003-colaboracao-e-recorrencia.md).

O [modelo do Firestore](modelagem-firestore.md) define documentos, campos, consultas e transações. O [UML](modelagem-firestore.mmd) mostra as relações entre os objetos do banco.

## Operações e acesso

| Operação | Comportamento no piloto Spark |
|---|---|
| Criar espaço | O app grava espaço, vínculo de administrador e índice privado em uma escrita atômica. |
| Renomear espaço | O administrador atualiza o nome direto pelo app. |
| Criar ou revogar convite | O administrador gerencia o link no app. O token aleatório identifica o convite de uso único, válido por até 24 horas. |
| Aceitar convite | O convidado autenticado informa o PIN ao tocar em **Entrar**. As regras verificam o PIN e o convite. A gravação cria o vínculo e o índice e consome o convite de uma vez. |
| Gerenciar listas e tarefas | Membros operam dentro do espaço. Concluir ou desfazer a conclusão usa transações que conferem o ID e atualizam a ocorrência junto com o marcador de conclusão. |
| Promover membro ou excluir espaço | Operação manual no Firebase, incluindo remoção de subcoleções e associações quando aplicável. |

Criação de espaço, convites e gerenciamento de listas e itens usam o SDK Firestore no Android. A exclusão da lista é retomável pelo app e remove tarefas e categorias antes do documento pai. Veja o [ADR 007](adr/007-piloto-spark.md).

## Rede, desempenho e validação

- Atualização em tempo real para a lista aberta. Cancelar o listener ao sair da tela ou perder a sessão. No piloto, usar cache em memória e manter os dados da tela apenas durante a sessão. Marcar dados sem confirmação recente como desatualizados e exigir rede para confirmar alterações.
- Metas iniciais para validar no piloto em aparelhos físicos e Wi-Fi estável. P95 de abertura a frio até o primeiro estado interativo em até 3 s e P95 de conclusão até a atualização no segundo dispositivo em até 2 s. Medir antes de estabelecer limites de memória, tamanho e bateria.
- Hipótese de dimensionamento inicial para validação. Até 50 casais no piloto, com cenário de teste de 200 tarefas por lista. Observar leituras por abertura e latência antes de introduzir paginação.
- Medir falhas de login, convite e conclusão, tempo de abertura e propagação de alterações. Excluir e-mails, códigos e conteúdo das tarefas dos eventos e logs.
- Validar em dois aparelhos Android/iOS, com contas distintas, acesso negado a terceiros, convite expirado ou reutilizado, conclusão simultânea, atraso atravessando uma renovação e reconexão. Cobrir datas e permissões com testes de domínio e Firebase Emulator Suite. A configuração atual indica Android API 24 e iOS 18.2 como mínimos. Confirmar a compatibilidade desses alvos ao integrar a stack.

## Decisões e diagramas

- [ADRs](adr/README.md)
- [Diagramas de navegação, dados e recorrência](diagramas.md)
- [Ponto de retomada da apresentação de tarefas](retomada-2026-11-30-tarefas.md)
- [Ponto de retomada da migração do layout](retomada-2026-11-30-layout.md)
- [Ponto de retomada da separação por feature](retomada-2026-11-30-features.md)
- [Ponto de retomada da identidade do app](retomada-2026-12-02-identidade-app.md)
- [Ponto de retomada dos temporizadores no Android](retomada-2026-12-02-temporizadores.md)
