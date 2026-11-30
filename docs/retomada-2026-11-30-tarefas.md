# Retomada — apresentação de tarefas — 30/11/2026

## Entregue

- O prazo do formulário é selecionado em um calendário. A tela exibe `dd/MM/yyyy` e mantém `yyyy-MM-dd` nos dados enviados ao Firestore.
- A lista tem as seções **Pendentes** e **Concluídas**. Cada uma mostra somente grupos com itens, usando as frequências atuais **Avulsas**, **Semanais** e **A cada 30 dias**. Os prazos seguem ordem crescente e itens sem prazo ficam ao final.
- Itens avulsos concluídos permanecem concluídos. Uma recorrência concluída aparece em **Concluídas** até a data de sua próxima ocorrência. No dia previsto, volta para **Pendentes** e sua caixa de seleção fica disponível.
- A conclusão pode ser desfeita pela mesma caixa de seleção. A transação restaura a ocorrência e o prazo que estavam abertos e remove `lastCompletion`; outro toque conclui a ocorrência novamente.
- A virada de data é calculada no fuso do espaço e a lista recalcula a data corrente a cada minuto enquanto aberta. Não foi adicionado processamento agendado ou escrita adicional no Firebase.

## Implementação

- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/features/lists/presentation/ListItemsScreen.kt` apresenta o calendário, formata datas e organiza grupos/seções.
- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/features/lists/domain/ListRepository.kt` contém o modelo do item, o marcador da última ocorrência concluída e a regra de estado na data corrente.
- `shared/src/androidMain/kotlin/space/jacksonmonteiro/ourspace/features/lists/data/FirestoreListRepository.kt` lê `lastCompletion.occurrenceId`, campo já gravado pela transação de conclusão.
- `shared/src/commonTest/kotlin/space/jacksonmonteiro/ourspace/features/lists/domain/TaskScheduleTest.kt` cobre recorrência aguardando a próxima data, recorrência ainda não concluída e tarefa avulsa concluída.
- Ao marcar, o Firestore agora guarda também o `dueDate` anterior em `lastCompletion`. Ao desmarcar, a transação confirma o ID concluído, restaura a ocorrência e remove o marcador. Em documentos antigos sem o campo, o app tenta recuperar a data recorrente mais recente até a conclusão.

## Validação e limites

- `:androidApp:assembleDebug` e `:shared:testAndroidHostTest` concluíram com sucesso.
- Os testes incluem a tarefa recorrente restaurada voltando a **Pendentes**, a preservação do prazo restaurado e o retorno da tarefa avulsa ao estado pendente.
- A seleção de data converte o instante do seletor para data ISO em UTC, preservando o dia civil escolhido.
- A virada de seção acontece pela atualização periódica da tela, com precisão de até um minuto enquanto a lista está aberta; não há tarefa de servidor ou notificação para atualizar uma tela fechada.
- O Software Engineering Hub privado não estava acessível pela consulta desta sessão. Esta entrega foi conferida com o código e a documentação locais.

## Próximo passo

As regras atualizadas estão em `firestore.rules`. Elas ainda precisam ser publicadas no projeto Firebase antes de a reversão funcionar contra o Firestore remoto. A validação pelo Emulator Suite não foi executada porque o Firebase CLI não está disponível neste ambiente. Depois de publicar as regras, conferir no Android marcar, desmarcar e marcar novamente uma tarefa avulsa e uma recorrente.
