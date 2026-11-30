# ADR 007 — Piloto Spark com operações no aplicativo

**Estado** — Aceito para implementação.

## Decisão

Manter Firebase Authentication e Firestore no plano Spark. Executar as operações de dados no app com o SDK Firestore. As regras do Firebase continuam responsáveis por autorizar cada leitura e escrita. A decisão substitui o uso de Cloud Functions no piloto descrito nos ADRs 001, 002, 003 e 006.

O administrador cria e compartilha pelo app um link de uso único com validade de até 24 horas. O PIN fixo pertence ao documento do espaço e é compartilhado separadamente. O app preserva o convite durante o login e o mostra na Home como pendente. A solicitação do PIN acontece ao tocar em **Entrar**.

A autorização do aceite usa o UID da sessão, o PIN do espaço e o estado do convite, incluindo o prazo pelo relógio do Firestore. O aceite grava juntos o consumo do convite, o vínculo de membro e o índice da conta. Um PIN incorreto deixa o convite disponível. Nas visitas seguintes, o vínculo libera o acesso ao espaço.

## Consequências

A criação de espaços e as alterações de listas e tarefas passam a usar escritas diretas autorizadas pelas regras. O app calcula a recorrência e usa uma transação para impedir que a mesma ocorrência avance duas vezes. A integridade das operações depende de regras testadas junto com o cliente. Promoção de membros e exclusão completa de espaços ficam manuais no Firebase durante o piloto.

As regras precisam negar a leitura do espaço e das listas antes do aceite. Um membro pode ler a propriedade PIN junto com o documento do espaço. O PIN deve ser tratado como confirmação adicional do convite, e a associação é a autorização permanente. O convite continua sendo uma credencial temporária e fica fora dos logs. As regras também validam a reversão da conclusão: apenas o ID da conclusão corrente pode restaurar seu prazo e ocorrência anteriores.

A exclusão de listas usa um marcador persistente de limpeza e a transição para `deleting`. Outro membro pode retomar a remoção das subcoleções pelo app. Depois da exclusão, o marcador mantém o ID reservado.

## Validação de aceite

Testar com duas contas no Emulator Suite. A cria o espaço e compartilha o link. B abre o link sem sessão, faz login, vê o convite pendente e informa um PIN incorreto. Nada é gravado. B informa o PIN correto, vira membro e abre o espaço. B reabre o app e entra sem PIN. Uma terceira conta não consegue reutilizar o link, antecipar o acesso às listas, criar uma associação isolada ou conceder a si mesma papel de administrador.

[Planejamento do MVP](../mobile-system-design.md) · [Modelagem Firestore](../modelagem-firestore.md)
