# ADR 005 — Navegação compartilhada com Navigation 3

**Estado** — Aceito.

## Decisão

Usar Navigation 3 no módulo compartilhado para apresentar os mesmos destinos no Android e no iOS. A raiz do aplicativo é responsável pela pilha e liga a navegação às telas por callbacks. A rota de detalhe leva apenas o ID da lista, que é consultado no estado do espaço.

## Consequências

O fluxo de demonstração mantém a pilha em memória. Ao fechar o processo, o aplicativo volta ao formulário inicial. Quando a restauração de sessão for integrada, a sessão real deverá determinar o destino inicial. Se a pilha também precisar ser restaurada, use chaves serializáveis compatíveis com os dois targets.
