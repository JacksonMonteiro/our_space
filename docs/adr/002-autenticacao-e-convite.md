# ADR 002 — Sessão persistente e convite por link com PIN

**Estado** — Aceito para o MVP.

## Contexto

O piloto terá duas contas provisionadas manualmente no Firebase Authentication. Cada pessoa precisa autenticar-se e entrar em um espaço privado a partir de um convite gerado pelo criador.

## Decisão

O app usa e-mail e senha e restaura a sessão ao reabrir, sem prazo próprio de expiração ou saída por inatividade. Em condições normais, a sessão termina quando a pessoa escolhe sair. O Firebase renova os tokens de acesso e pode exigir novo login se a sessão for invalidada, como por revogação ou desativação da conta. No logout, o app encerra as assinaturas de dados e limpa o estado de navegação da conta. O piloto usa contas provisionadas pela equipe, sem cadastro pelo app.

Apenas o criador do espaço pode gerar ou revogar convites. O link abre o OurSpace e mantém o contexto do convite durante o login. O PIN pertence ao espaço e é compartilhado separadamente. O prazo começa na emissão e termina em até 24 horas.

A Cloud Function de aceite verifica a conta autenticada, a validade do link pelo horário do servidor, a revogação, o uso anterior e o PIN. Após a validação, uma transação consome o convite e cria a associação. Uma tentativa com PIN incorreto não consome o link. Após a confirmação, a tela inicial inclui o espaço entre os espaços da conta. Cada link admite uma única entrada confirmada, e o criador pode gerar novos convites para outros membros.

## Alternativas e consequências

Um código digitado manualmente dispensaria o reconhecimento de links nas duas plataformas e acrescentaria uma etapa de digitação. O link com PIN exige configurar o encaminhamento para o app em Android e iOS e proteger a validação no servidor. O formato do PIN, sua política de tentativas e a configuração dos links serão definidos na implementação.

[Gerenciamento de sessões do Firebase Authentication](https://firebase.google.com/docs/auth/admin/manage-sessions) · [Transações do Firestore](https://firebase.google.com/docs/firestore/manage-data/transactions)

A política de papéis administrativos foi atualizada no [ADR 006](006-modelagem-firestore.md).

A estratégia de execução para o piloto foi atualizada no [ADR 007](007-piloto-spark.md).
