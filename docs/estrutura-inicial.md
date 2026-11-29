# Estrutura inicial multiplataforma

Android e iOS abrem o mesmo `App()` no módulo `shared`. O tema Material 3 fica em `common/theme` e usa verde `#70EE9C` para ações principais, `#111118` como base escura e `#EE4266` para destaque.

O Navigation 3 exibe três destinos compartilhados. A validação local do login troca a primeira entrada da pilha pelo espaço. Abrir uma lista adiciona seu detalhe, identificado pelo ID. Voltar remove o detalhe e mostra a contagem atualizada no espaço.

A feature `auth` mantém a validação do formulário na ViewModel e descarta a senha ao entrar. A feature `space` encaminha ações da interface pela ViewModel até o contrato `SpaceRepository`. A implementação de demonstração atualiza o espaço em memória, o que mantém a lista e sua contagem sincronizadas durante o fluxo.

## Retomada

O APK Android foi compilado e os testes locais do módulo compartilhado passaram. No emulador, foram verificados o erro de e-mail inválido, a exibição e ocultação da senha, a entrada com dados fictícios, a abertura de lista e a conclusão e reabertura de um item. A contagem no espaço mudou de 1 para 2 de 3 ao concluir e voltou para 1 de 3 ao reabrir. Foram exercitados tanto o botão da tela quanto o voltar do Android.

Se o APK debug fechar ao abrir com `ClassNotFoundException` para `AndroidContextProvider`, a validação local recuperou o empacotamento com `./gradlew :androidApp:mergeExtDexDebug --rerun :androidApp:assembleDebug --no-build-cache`.

A execução no iOS segue pendente e requer macOS com Xcode.

O próximo passo do hub é a integração com Firebase. A autenticação real, a restauração de sessão e a persistência das listas pertencem às etapas seguintes.
