# Retomada — lista de temporizadores do Penpot

A tela **Temporizadores** segue o quadro [Temporizadores · contagens](https://design.penpot.app/?screen=workspace&team-id=7cd71457-8d32-8044-8008-54cb9e759c9b&file-id=e7ca6b81-c0d3-8029-8009-06ca5d5be480&page-id=c85c2d50-5dee-807d-8009-09834dacfe66&board-id=c85c2d50-5dee-807d-8009-0983b5eab143). O cabeçalho identifica o app e oferece saída da sessão. A tela tem botão de criação, total salvo, cartões com estado e progresso, e menu fixo com indicador da aba ativa.

`TimersScreen` calcula o progresso dividindo o tempo restante pela duração original. A ação primária corresponde ao estado real e os dados continuam sendo projetados pelo ViewModel. As mensagens de erro, permissões e o botão de parar o alarme continuam acessíveis. A barra inferior permanece na raiz autenticada, conforme o [ADR de navegação](adr/005-navegacao-compartilhada.md). A persistência e o alarme seguem o [ADR de temporizadores](adr/008-temporizadores-locais.md).

A compilação Android foi verificada. Ainda falta comparar o APK com o quadro em aparelho, incluindo os cartões em andamento e pausados, uma lista vazia e o menu com escala de fonte maior. O Hub não estava acessível para confirmar o backlog.
