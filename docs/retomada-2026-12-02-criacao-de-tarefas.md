# Retomada — criação de tarefas e abas

O detalhe abre em **Pendentes** e permite navegar para **Concluídas**. A ação **Criar item** abre o formulário da lista atual. Voltar preserva a aba de origem e salvar leva a Pendentes. O diálogo de edição preserva o agendamento ao alterar apenas título ou categoria.

O domínio calcula a próxima ocorrência a partir do primeiro vencimento em dias civis. A configuração personalizada aceita de 1 a 365 dias. As regras aceitam os formatos anteriores e os novos formatos sem migração. Consulte a [modelagem do Firestore](modelagem-firestore.md) e o [ADR de recorrência](adr/003-colaboracao-e-recorrencia.md).

## Verificado

- APK de depuração compilado e 14 testes do host Android aprovados com `./gradlew :androidApp:assembleDebug :shared:testAndroidHostTest --offline`.
- Suite Spark aprovada com autenticação e Firestore emulados. Cobriu operações com as recorrências antigas e novas, preservação durante edição, rejeição de intervalos inválidos e restauração da ocorrência após desfazer.
- Cálculo em JavaScript verificado com `node --test functions/recurrence.test.js`.

## Continuidade

O emulador Android travou na inicialização antes do teste de interface. Repetir a navegação pelas abas, estados vazios, validação do formulário, retorno e atualização das contagens em um aparelho ou emulador estável. Validar o build iOS em macOS e confirmar os critérios do backlog quando o Hub estiver acessível. Antes da distribuição, publicar as regras compatíveis e orientar os participantes do piloto a atualizar o app antes de criar tarefas com as novas frequências em listas compartilhadas.
