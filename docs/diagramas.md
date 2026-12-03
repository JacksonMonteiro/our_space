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
    Convite -->|Sim| Pendente["Home · Convite pendente"]
    Pendente -->|Entrar| PIN["Informar o PIN do espaço uma vez"]
    PIN -->|Entrada confirmada| Listas["Listas do espaço"]
    Espacos["Tela inicial de espaços"]
    PIN -->|PIN incorreto| PIN
    PIN -->|Convite indisponível ou cancelado pelo convidado| Espacos
    Convite -->|Não| Espacos
    Espacos -->|Menu inferior no Android| Temporizadores["Temporizadores"]
    Listas -->|Menu inferior| Temporizadores
    Tarefas -->|Menu inferior| Temporizadores
    NovoItem -->|Menu inferior| Temporizadores
    Temporizadores -->|Espaços ou Voltar| Retomar["Retoma a tela anterior de Espaços"]
    Temporizadores -->|Criar temporizador| NovoTemporizador["Digitar horas, minutos e segundos"]
    NovoTemporizador -->|Voltar ou salvar| Temporizadores
    Temporizadores -->|Recebe convite| Pendente
    Espacos -->|Criar espaço| Criar["Criar espaço"]
    Criar --> Listas
    Espacos -->|Abrir espaço| Listas
    Espacos -->|Sair| Login
    Listas --> Config["Configurações do espaço"]
    Config -->|Administrador| Gerenciar["Renomear espaço"]
    Listas --> Membros["Membros do espaço"]
    Membros -->|Administrador| Convidar["Gerar ou revogar convite"]
    Listas -->|Qualquer membro| EditarLista["Criar, editar ou excluir lista"]
    Listas --> Tarefas["Abrir lista de tarefas"]
    Tarefas --> Pendentes["Aba Pendentes"]
    Tarefas --> Concluidas["Aba Concluídas"]
    Pendentes --> NovoItem["Tela Criar item"]
    Concluidas --> NovoItem
    NovoItem -->|Salvou| Pendentes
    NovoItem -->|Voltar| Tarefas
    Tarefas --> EditarTarefa["Criar, editar, excluir ou concluir tarefa"]
    Tarefas --> Categoria["Criar categoria na lista"]
```

O app preserva o convite durante o login. As contas do piloto são provisionadas manualmente. Uma perda de conexão interrompe o acesso aos dados do espaço.

## Modelo de dados

O [diagrama UML da modelagem Firestore](modelagem-firestore.mmd) detalha os objetos e suas cardinalidades. Consulte os [caminhos e campos dos documentos](modelagem-firestore.md).

```mermaid
classDiagram
    direction LR

    class UsuarioAuth {
        uid
    }
    class Perfil {
        displayName
    }
    class IndiceDeEspaco {
        joinedAt
    }
    class Espaco {
        name
        timeZone
        pin
        status
        createdByUid
    }
    class Membro {
        role
        joinedAt
        displayName
    }
    class Lista {
        title
        revision
        status
    }
    class ExclusaoLista {
        status
        title
        createdAt
        completedAt
    }
    class Categoria {
        name
    }
    class Tarefa {
        title
        categoryId
        revision
    }
    class Recorrencia {
        type
        startDate
        weekday
    }
    class OcorrenciaAberta {
        id
        dueDate
    }
    class UltimaConclusao {
        occurrenceId
        completedByUid
        completedAt
    }
    class Convite {
        token
        createdAt
        revokedAt
        acceptedAt
    }
    class ComprovanteAceite {
        uid
        pinInformado
    }

    UsuarioAuth "1" --> "0..1" Perfil : identifica
    UsuarioAuth "1" --> "0..*" IndiceDeEspaco : descobre
    UsuarioAuth "1" --> "0..*" Membro : participa
    IndiceDeEspaco "1" --> "1" Membro : espelha
    Espaco "1" *-- "1..*" Membro : define acesso
    Espaco "1" *-- "0..*" Lista : agrupa
    Espaco "1" *-- "0..*" ExclusaoLista : registra a limpeza
    Espaco "1" --> "0..*" Convite : recebe
    Convite "1" --> "0..1" ComprovanteAceite : valida aceite
    Lista "1" *-- "0..*" Categoria : define
    Lista "1" *-- "0..*" Tarefa : contém
    Tarefa "0..*" --> "0..1" Categoria : classifica
    Tarefa "1" *-- "1" Recorrencia : segue
    Tarefa "1" *-- "0..1" OcorrenciaAberta : mantém
    Tarefa "1" *-- "0..1" UltimaConclusao : registra
```

## Convite, revogação e entrada no espaço

```mermaid
sequenceDiagram
    actor A as Administrador
    participant D as Firestore e regras
    actor B as Convidado
    participant App as App do convidado

    A->>D: Cria o convite pelo app
    A-->>B: Compartilha o link e informa o PIN separadamente
    B->>App: Abre o link e faz login se necessário
    App-->>B: Mostra convite pendente na Home
    B->>App: Toca em Entrar e informa o PIN
    App->>D: Envia o lote de aceite
    alt Convite válido e PIN correto
        D-->>App: Consumo, associação e índice confirmados juntos
        App-->>B: Abre o espaço
    else PIN incorreto ou convite indisponível
        D-->>App: Recusa o lote
        App-->>B: Mostra o erro
    end
```

O PIN é solicitado no primeiro aceite. Nas visitas seguintes, o vínculo confirma o acesso.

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
    Recorrencia --> Concluida: Recorrente com próxima data futura
    Concluida --> Pendente: Chega a próxima data no fuso do espaço
    Concluida --> Pendente: Desfazer conclusão restaura ocorrência anterior
```

A interface mantém um aviso discreto de atraso e o vencimento original até a conclusão. Se uma tarefa vence na segunda-feira da semana 1 e é concluída na terça-feira da semana 2, a próxima data é a segunda-feira da semana 3. A regra também vale para a recorrência de 30 dias, contada a partir da primeira data programada.

Na lista, **Pendentes** e **Concluídas** são subdivididas em **Avulsas**, **Semanais** e **A cada 30 dias**, exibindo apenas grupos com itens. O estado recorrente concluído usa `lastCompletion` combinado com o vencimento futuro da próxima ocorrência. Ao chegar o dia desse vencimento, a UI volta a habilitar a conclusão sem alterar o documento no Firestore.

## Conclusão em dois dispositivos

```mermaid
sequenceDiagram
    participant A as App do membro A
    participant B as App do membro B
    participant F as Transação no Firestore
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
