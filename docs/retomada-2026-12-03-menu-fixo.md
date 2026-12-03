# Retomada — menu inferior fixo no Android

`SessionNavigation` mantém a barra em todos os destinos da sessão autenticada. Ao abrir Temporizadores de um espaço, lista ou formulário, o Navigation 3 mantém os destinos de Espaços na pilha. A aba **Espaços** remove os destinos de Temporizadores e retoma a tela anterior. As abas do espaço e da lista continuam no estado salvo, e o formulário de tarefa usa o estado salvo da própria rota.

Salvar uma tarefa enquanto Temporizadores está aberto remove apenas a rota do formulário de tarefa e deixa Pendentes selecionada para o retorno à lista. A aba Espaços aguarda a confirmação durante uma gravação de temporizador. Fora de uma gravação, tocar em Espaços fecha o formulário de temporizador aberto, se houver. Convites continuam abrindo a raiz de Espaços.

A compilação do APK Android foi verificada. Resta conferir em aparelho a troca de aba a partir de uma lista e de um formulário, a navegação Voltar e um convite recebido durante a navegação. O Hub não estava acessível para confirmar o backlog.

[ADR de navegação](adr/005-navegacao-compartilhada.md) · [Diagrama](diagramas.md)
