# Diagramas do OurSpace

Os diagramas descrevem o MVP conforme as [decisões de arquitetura aprovadas](adr/README.md).

## Navegação

```mermaid
flowchart TD
    Inicio["Abrir o app ou um link de convite"] --> Sessao{"Sessão válida?"}
    Sessao -->|Não| Login["Entrar com e-mail e senha"]
    Login -->|Credenciais inválidas| Login
    Login -->|Login confirmado| Convite
    Sessao -->|Sim| Convite{"Há um convite a confirmar?"}
    Convite -->|Sim| PIN["Informar o PIN do espaço"]
    PIN -->|Entrada confirmada| Espacos["Tela inicial de espaços"]
    PIN -->|PIN incorreto| PIN
    PIN -->|Convite indisponível ou cancelado pelo convidado| Espacos
    Convite -->|Não| Espacos
    Espacos -->|Criar espaço| Criar["Criar espaço"]
    Criar --> Listas["Listas do espaço"]
    Espacos -->|Abrir espaço| Listas
    Espacos -->|Sair| Login
    Listas -->|Somente o criador| Gerenciar["Gerar ou revogar convite"]
    Listas -->|Qualquer membro| EditarLista["Criar, editar ou excluir lista"]
    Listas --> Tarefas["Abrir lista de tarefas"]
    Tarefas --> EditarTarefa["Criar, editar, excluir ou concluir tarefa"]
    Tarefas --> Categoria["Criar categoria na lista"]
```

O app preserva o convite durante o login. As contas do piloto são provisionadas manualmente. Uma perda de conexão interrompe o acesso aos dados do espaço.

## Modelo de dados

```mermaid
erDiagram
    USUARIO ||--o{ MEMBRO : possui
    ESPACO ||--|{ MEMBRO : inclui
    ESPACO ||--o{ CONVITE : oferece
    MEMBRO ||--o{ CONVITE : emite
    ESPACO ||--o{ LISTA : agrupa
    LISTA ||--o{ CATEGORIA : define
    LISTA ||--o{ TAREFA : contem
    CATEGORIA o|--o{ TAREFA : classifica
```

O modelo é lógico. O criador também é membro e tem a permissão exclusiva de emitir e revogar convites. Cada tarefa pode ter uma categoria da própria lista. A tarefa recorrente tem uma regra, uma data inicial e no máximo uma ocorrência aberta.

## Convite, revogação e entrada no espaço

```mermaid
sequenceDiagram
    actor C as Criador
    participant F as Cloud Functions
    participant D as Firestore
    actor M as Convidado
    participant A as App do convidado
    participant S as Firebase Authentication

    C->>F: Solicita link para o espaço
    F->>D: Confirma criador e registra convite com validade de até 24 h
    F-->>C: Entrega link de uso único
    C-->>M: Envia o link e informa o PIN separadamente
    opt Criador revoga o convite antes do aceite
        C->>F: Solicita revogação
        F->>D: Confirma criador e revoga o convite
    end
    M->>A: Abre o link
    opt Sem sessão válida
        M->>A: Informa e-mail e senha
        A->>S: Autentica a conta provisionada
        S-->>A: Confirma a sessão
    end
    M->>A: Informa o PIN do espaço
    A->>F: Envia referência do convite e PIN com sessão autenticada
    F->>D: Lê os dados do convite e do espaço na transação
    alt Link válido e PIN correto
        F->>D: Consome convite e cria associação na mesma transação
        F-->>A: Confirma entrada
        A-->>M: Mostra o espaço na tela inicial
    else Convite indisponível ou PIN incorreto
        F-->>A: Recusa a operação
        A-->>M: Informa que não foi possível entrar
    end
```

O PIN pertence ao espaço. Uma tentativa com PIN incorreto não consome o convite.

## Estados da tarefa

```mermaid
stateDiagram-v2
    state "Programada" as Programada
    state "Pendente" as Pendente
    state "Em atraso" as Atrasada
    state "Concluída" as Concluida
    state Recorrencia <<choice>>

    [*] --> Programada: Vencimento futuro
    [*] --> Pendente: Vence hoje ou tarefa avulsa sem vencimento
    Programada --> Pendente: Chega o dia previsto
    Pendente --> Atrasada: Termina o dia do vencimento
    Atrasada --> Atrasada: Chega outra data da regra
    Pendente --> Recorrencia: Conclusão confirmada
    Atrasada --> Recorrencia: Conclusão confirmada
    Recorrencia --> Concluida: Tarefa avulsa
    Recorrencia --> Programada: Primeira data da regra após a conclusão
```

A interface mantém um aviso discreto de atraso e o vencimento original até a conclusão. Se uma tarefa vence na segunda-feira da semana 1 e é concluída na terça-feira da semana 2, a próxima data é a segunda-feira da semana 3. A regra também vale para a recorrência de 30 dias, contada a partir da primeira data programada.

## Conclusão em dois dispositivos

```mermaid
sequenceDiagram
    participant A as App do membro A
    participant B as App do membro B
    participant F as Cloud Function
    participant D as Firestore

    A->>D: Observa a lista aberta
    B->>D: Observa a mesma lista
    par Membro A conclui
        A->>F: Envia o ID da ocorrência
    and Membro B conclui
        B->>F: Envia o mesmo ID
    end
    Note over F,D: Cada transação verifica a associação e o ID da ocorrência aberta
    F->>D: Confirma a primeira conclusão e grava a próxima data
    D-->>F: Confirma a transação
    F-->>A: Retorna a conclusão confirmada
    F->>D: Reavalia a segunda solicitação com o estado atualizado
    D-->>F: A ocorrência original já foi concluída
    F-->>B: Retorna o estado atualizado sem avançar de novo
    D-->>A: Entrega a atualização em tempo real
    D-->>B: Entrega a atualização em tempo real
```

O membro A vence a disputa neste exemplo. A mesma regra se aplica se a solicitação de B for confirmada primeiro.

## Perda e retorno da conexão

```mermaid
flowchart TD
    Abrir["Acessar dados do espaço"] --> Remoto{"Servidor confirmou os dados?"}
    Remoto -->|Sim| Uso["Consultar e alterar dados em tempo real"]
    Remoto -->|Sem conexão| Indisponivel["Mostrar que é preciso reconectar"]
    Uso -->|Perda de conexão| Indisponivel
    Indisponivel -->|Conexão restabelecida| Atualizar["Atualizar dados com o servidor"]
    Atualizar --> Remoto
```

Uma alteração só aparece como confirmada após o retorno do servidor. O MVP não oferece consulta ou fila de alterações offline.
