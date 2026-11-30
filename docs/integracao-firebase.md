# Integração Firebase do OurSpace

## Fluxo Spark no Android

O app usa o SDK Firestore para criar espaços, emitir, revogar e aceitar convites e gerenciar listas, categorias e tarefas. O convite fica em armazenamento privado do app até a pessoa aceitar, dispensar ou sair da conta. Ao aceitar, a transação usa um comprovante de leitura bloqueada para as regras compararem o PIN. Depois da confirmação, o app solicita a remoção desse comprovante. A expiração parte do horário de criação do Firestore.

Execute o teste das regras com estes comandos.

```bash
firebase emulators:exec --project demo-ourspace --only auth,firestore 'OURSPACE_SPARK_TEST=1 node --test functions/spark-emulator.test.js'
./gradlew :androidApp:assembleDebug -PourspaceFirebaseEmulator=true
```

Use `firebase emulators:start --project demo-ourspace --only auth,firestore` durante a validação pela interface. Crie contas de teste no emulador. Gere o link com a primeira conta, saia, abra o link, faça login com a segunda e confira o cartão pendente. Teste PIN incorreto, PIN correto e entrada sem PIN após reabrir o app.

Se a rede do emulador Android bloquear `10.0.2.2`, encaminhe as portas com `adb -s <serial> reverse tcp:9099 tcp:9099` e `adb -s <serial> reverse tcp:8080 tcp:8080`. Compile adicionando `-PourspaceFirebaseReverse=true` à configuração de debug acima para usar o encaminhamento.

No projeto Spark do piloto, confira os espaços legados e configure `pin` como texto de seis dígitos para cada um que aceitará convites. Gere links novos para substituir convites legados. Após revisar as regras publicadas, publique o conteúdo de `firestore.rules` no console do Firestore ou use `firebase deploy --only firestore:rules --project <project-id>`. Distribua o APK padrão depois da publicação. O APK com a opção de emulador só deve ser usado localmente.

A migração cobre criação de espaço, convites e gerenciamento de listas e itens. As ações antigas de configuração do espaço ficam fora deste recorte. A integração iOS fica para uma entrega posterior.

### Listas, recorrência e exclusão

A ViewModel aciona o repositório com o ID da lista, a revisão ou o ID da ocorrência que a pessoa viu. Na edição, o Firestore usa uma transação para detectar uma revisão desatualizada. Ao concluir, a transação lê a ocorrência atual e o fuso do espaço. A regra no domínio calcula a próxima data, e a gravação confirma a conclusão e o avanço juntos. As regras autorizam a transição e a autoria. O cálculo exato do calendário fica no app.

A exclusão marca a lista e registra uma limpeza pendente. O app remove tarefas e categorias em lotes de até 50 registros, consulta novamente o servidor e só então remove o documento da lista. Se o app fechar ou perder conexão, abra **Listas → Exclusões pendentes → Retomar**. Qualquer membro do espaço pode continuar. Ao concluir, sobra um marcador sem título ou conteúdo para bloquear a reutilização do ID. As regras protegem os estados e o acesso, e o app verifica que as subcoleções estão vazias. Regras do Firestore não enumeram subcoleções. Se houver listas legadas em `deleting` sem marcador, a manutenção é manual no Firebase.

Para testar pela interface, crie uma lista e uma categoria, crie um item avulso, conclua-o e exclua a lista. Para a validação das regras, use a suíte Spark acima. Para mudanças em produção, publique as regras em conjunto com a distribuição do APK atualizado.

### Validação de listas e itens

A suíte de regras verificou a criação por membros, a recusa a terceiros, categorias de outra lista, revisões desatualizadas, concorrência de conclusão e exclusão completa de lista vazia ou com mais de 50 documentos, com retomada por outro membro. Os testes compartilhados cobriram item avulso, recorrência semanal e de 30 dias, cruzamento de ano e ano bissexto, e datas inválidas. O APK de teste foi instalado, mas a interface do emulador Android deixou de responder durante a abertura. A jornada pela tela segue pendente.

### Validação Spark

O APK compilou e os dois testes Android do módulo compartilhado passaram. O teste de regras com três contas fictícias cobriu criação atômica, convites expirados e revogados, PIN incorreto, bloqueio de acesso antecipado e disputa pelo mesmo link. No emulador Android, uma conta criou o espaço e gerou o link pela interface. Em outro cenário, uma segunda conta abriu um convite de teste, manteve o link durante a reabertura e o login, teve o PIN incorreto rejeitado, entrou com o PIN correto e reabriu o espaço sem digitá-lo novamente. A publicação das regras e a validação com as contas reais seguem pendentes.

## Histórico da integração com Cloud Functions

O Android recebe a configuração padrão de `androidApp/google-services.json`. A camada Android adapta Firebase Authentication, Firestore e Cloud Functions aos contratos Kotlin. Em Compose Multiplatform, a sessão escolhe entre o formulário e a pilha Navigation 3. Ao sair, a sessão perde a pilha e o escopo das operações, e os listeners são removidos.

O Firestore entrega leituras confirmadas pelo servidor. As escritas usam o callable `spaceCommand` em `us-central1`. Os gatilhos `cleanupSpace` e `cleanupList` terminam a remoção de dados. Consulte [modelagem e permissões](modelagem-firestore.md).

## Emuladores

Use Node 22, a Firebase CLI e Java para o emulador Firestore.

```bash
npm --prefix functions ci
FUNCTIONS_DISCOVERY_TIMEOUT=60 firebase emulators:exec --project demo-ourspace --only auth,firestore,functions 'OURSPACE_EMULATOR_TEST=1 node --test functions/*.test.js'
```

Para validar a interface, inicie os mesmos serviços com `firebase emulators:start --project demo-ourspace --only auth,firestore,functions`, crie duas contas locais na interface do Emulator Suite e compile o Android com `./gradlew :androidApp:assembleDebug -PourspaceFirebaseEmulator=true`. O APK debug usa uma instância separada com o projeto `demo-ourspace` e conecta em `10.0.2.2`. O build padrão usa o projeto definido no JSON.

Valide login inválido e válido, restauração da sessão, logout, espaço vazio, criação de espaço e lista, item com recorrência, aceite de convite, promoção e exclusão. Convites Android do piloto usam `ourspace://invite/…`. Se o app de mensagens apresentar o link como texto, cole-o em **Meus espaços → Usar convite**. Informe o PIN separadamente.

## Preparação para o piloto

Instale as dependências das funções e confirme o projeto no Firebase Console. Se houver dados de uma versão antiga, execute `node functions/scripts/migrate-spaces.js <project-id> --dry-run` com credenciais administrativas do ambiente. O script lista quantos documentos precisam de `status` e quantos vínculos `owner` precisam virar `admin`. A opção `--apply` efetiva a migração. Faça essa transição antes de publicar regras que dependem do novo esquema.

A implantação das funções e das regras exige acesso ao projeto e faturamento compatível com Cloud Functions. Revise as regras já publicadas antes de substituí-las e valide o fluxo com as contas do piloto após implantar. O iOS ainda precisa da configuração e dos adaptadores Firebase nativos no Xcode.

## Verificações registradas

O APK debug com configuração local compilou e os dois testes Android do módulo compartilhado passaram. A suíte Firebase passou com contas fictícias. Ela cobriu permissões de leitura e escrita, convite expirado, revogado ou reutilizado, PIN incorreto, promoção, conclusão simultânea e exclusão por um administrador promovido, com remoção dos índices dos membros.

O APK foi instalado no emulador Android. A sessão de teste foi interrompida antes de confirmar o resultado da jornada pela interface. Retome pela validação de login, restauração da sessão e criação de espaço e lista no emulador. A publicação no Firebase e o teste com as contas do piloto ainda estão pendentes.
