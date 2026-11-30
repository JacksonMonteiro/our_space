# ADR 004 — Acesso por espaço e categorias por lista

**Estado** — Aceito para o MVP.

## Contexto

Um espaço pode reunir várias listas. A pessoa que cria o espaço administra convites, e os demais membros precisam da mesma capacidade de colaborar sobre o conteúdo.

## Decisão

A associação ao espaço dá acesso às listas e aos seus itens. Criador e convidados podem criar, editar e excluir listas e itens, criar categorias e concluir tarefas. O criador tem a permissão exclusiva de convidar e revogar convites. O MVP não estabelece limite de membros por espaço.

Cada lista possui suas próprias categorias. Uma tarefa pode ter zero ou uma categoria, cuja referência precisa pertencer à lista da tarefa.

## Alternativas e consequências

Um catálogo de categorias por espaço facilitaria a reutilização e faria as listas dependerem da mesma taxonomia. Categorias por lista permitem que cada lista tenha vocabulário próprio e exigem validar o vínculo ao atribuir uma categoria. As permissões por associação ao espaço permitem compartilhar novas listas com todos os membros sem configurar acesso lista a lista.

A política de papéis administrativos foi atualizada no [ADR 006](006-modelagem-firestore.md).
