# ADR 006 — Modelagem de espaços e listas no Firestore

**Estado** — Aceito para o MVP.

## Contexto

Uma conta provisionada no Firebase Authentication pode participar de vários espaços ou começar sem nenhum. Cada espaço tem listas e configurações. Os membros colaboram nas listas, e administradores podem renomear ou excluir o espaço, gerenciar convites e promover membros.

## Decisão

Usar o UID do Auth para identificar a conta. Manter o vínculo que autoriza acesso sob o espaço e um índice privado sob o usuário para listar **Meus espaços**. Criar os dois documentos de associação de forma atômica na criação do espaço e no aceite de convites. Guardar o nome somente no espaço. O criador recebe `admin`, com os mesmos direitos de um membro promovido. O convidado começa como `member`. O UID do criador permanece como histórico. Na exclusão, marcar o espaço como `deleting` bloqueia o acesso enquanto um gatilho retomável limpa os documentos.

Organizar listas sob o espaço e categorias e tarefas sob a lista. A tarefa guarda a recorrência, uma ocorrência aberta quando houver e a última conclusão confirmada. Manter o material de verificação do PIN e os convites em documentos exclusivos do servidor. Aceitar o convite e registrar o novo membro na mesma transação.

O esquema e as consultas ficam na [modelagem do Firestore](../modelagem-firestore.md). As regras de sessão, convite, recorrência e colaboração seguem as [ADRs do MVP](README.md).

## Alternativas e consequências

Uma consulta global de associações poderia evitar o índice privado, mas exigiria estruturar a consulta e as permissões para descobrir os espaços de cada conta. O índice privado mantém a descoberta restrita ao UID e acrescenta uma escrita por associação, cuja consistência depende das operações atômicas no servidor.

Guardar listas e tarefas como documentos permite ler apenas o nível aberto e observar uma lista individual. O servidor precisa tratar explicitamente a limpeza de documentos filhos ao excluir uma lista.

A estratégia de execução para o piloto foi atualizada no [ADR 007](007-piloto-spark.md).
