# ADR 003 — Colaboração online e conclusão transacional

**Estado** — Aceito para o MVP.

## Contexto

Qualquer membro pode concluir uma tarefa. Duas pessoas podem tentar concluir a mesma ocorrência. Uma tarefa recorrente deve manter uma única pendência mesmo quando cruza sucessivas datas em atraso.

## Decisão

Exigir conexão para consultar e alterar dados. O Firestore entrega atualizações em tempo real aos clientes conectados. Ao perder a conexão, a interface informa que é preciso reconectar para usar os dados do espaço. A leitura exige dados confirmados pelo servidor e o app não oferece uma fila de alterações offline.

As opções iniciais são tarefa avulsa, semanal no dia escolhido e a cada 30 dias a partir da primeira data programada. A ocorrência pendente passa a aparecer em atraso após o dia do vencimento. Uma nova data da regra não altera o vencimento original nem cria outra pendência. Ao concluir a ocorrência, a próxima data é a primeira prevista pela regra que seja posterior ao dia da conclusão. Uma tarefa avulsa fica concluída.

A conclusão usa uma operação autenticada no servidor. Uma transação confirma que a conta é membro e que a ocorrência solicitada ainda é a ocorrência aberta. A conclusão e a gravação da próxima data acontecem juntas. Se outro membro já concluiu a ocorrência, a operação devolve o estado atualizado sem avançar novamente a recorrência.

A pessoa também pode desfazer a conclusão exibida. A conclusão preserva o ID e o prazo anteriores em `lastCompletion`; a transação de reversão confirma esse ID, restaura a ocorrência anterior e remove o marcador de conclusão. Assim, tocar novamente conclui a mesma ocorrência pelo fluxo normal. Conclusões antigas sem prazo salvo tentam recuperar a data programada mais recente até o dia da conclusão. Se a tarefa estava em atraso por vários ciclos, o prazo original exato não pode ser reconstruído; conclusões novas sempre salvam esse dado.

No piloto, os dois usuários operam no mesmo fuso. A política para espaços com membros em fusos diferentes fica em aberto.

## Alternativas e consequências

Pré-criar cada repetição exigiria reconciliar ocorrências acumuladas. Gerar a próxima data na conclusão mantém o vencimento original durante o atraso. Uma fila offline acrescentaria regras para confirmação e conflitos. O recorte online reduz essa complexidade e exige reconexão para retomar o uso.

## Exemplo de aceite

Uma tarefa semanal vence na segunda-feira da semana 1 e continua em atraso na segunda-feira da semana 2. Se um membro a concluir na terça-feira da semana 2, a próxima data é a segunda-feira da semana 3. Se dois membros concluírem a ocorrência ao mesmo tempo, o calendário avança uma única vez.

[Transações do Firestore](https://firebase.google.com/docs/firestore/manage-data/transactions) · [Listeners do Firestore](https://firebase.google.com/docs/firestore/query-data/listen)

A estratégia de execução para o piloto foi atualizada no [ADR 007](007-piloto-spark.md).

## Ampliação das recorrências

`every60Days` usa uma âncora em `startDate`. `custom` usa a mesma âncora e registra `intervalDays` inteiro de 1 a 365. Os formatos anteriores continuam válidos e não exigem migração. A alteração de título ou categoria preserva a ocorrência e o agendamento. O cliente Spark e as Cloud Functions calculam a próxima data usando o mesmo intervalo em dias de calendário.

No rollout, publique primeiro as regras compatíveis e atualize os participantes do piloto antes de usar as novas recorrências em listas compartilhadas. Clientes antigos podem deixar de processar esses itens ao tentar concluí-los.
