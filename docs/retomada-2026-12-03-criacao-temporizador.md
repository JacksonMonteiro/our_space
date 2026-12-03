# Retomada — tela de criação do temporizador

A aba **Temporizadores** abre uma tela própria baseada no [quadro do Penpot](https://design.penpot.app/?screen=workspace&team-id=7cd71457-8d32-8044-8008-54cb9e759c9b&file-id=e7ca6b81-c0d3-8029-8009-06ca5d5be480&page-id=c85c2d50-5dee-807d-8009-09834dacfe66&board-id=be4a768d-9e70-8005-8009-0a699df39831). Os campos de horas, minutos e segundos abrem o teclado numérico e aceitam até dois dígitos cada. O nome é opcional. Salvar grava a duração localmente e volta à lista. A contagem começa ao tocar em **Iniciar**.

`CreateTimerScreen` conserva o rascunho ao recriar a tela e mostra erros de duração ou gravação. `TimersViewModel.create` impede envios simultâneos e confirma a persistência antes de voltar pelo Navigation 3. A gravação segue o [ADR de temporizadores locais](adr/008-temporizadores-locais.md).

**Verificado:** compilação do APK Android com `./gradlew :androidApp:assembleDebug --offline`. O Hub não estava acessível para confirmar o backlog.

**Pendente:** conferir em aparelho o foco entre os campos, o teclado numérico e o fluxo completo de salvar e voltar.
