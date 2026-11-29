# OurSpace

O OurSpace é um app Android e iOS para casais de 20 a 35 anos organizarem a rotina doméstica em espaços compartilhados. O primeiro fluxo do MVP é a lista de tarefas da casa, com atividades como lavar roupas e limpar o banheiro.

## MVP

- A equipe provisiona as duas contas do piloto. Cada pessoa entra com e-mail e senha, e o app mantém a sessão entre aberturas até o logout manual em condições normais.
- Quem cria um espaço pode gerar e revogar um link de convite. O link é reconhecido pelo app, vale por até 24 horas e permite uma única entrada. Após o login e a validação do PIN do espaço, informado separadamente, o espaço aparece na tela inicial.
- O espaço pode reunir mais de dois membros e conter várias listas. Todos os membros podem criar, editar e excluir listas e itens, criar categorias dentro da lista e concluir tarefas. Cada tarefa pode ter uma categoria opcional da própria lista.
- As tarefas podem ser avulsas, semanais em um dia escolhido ou recorrentes a cada 30 dias. Uma tarefa recorrente mantém uma única pendência, mesmo que passe por datas futuras em atraso. Ao concluir, o app agenda a primeira data da regra posterior ao dia da conclusão. O atraso aparece na interface. Lembretes por notificação ficam para depois do MVP.
- A consulta e as alterações exigem conexão. Os dados compartilhados são atualizados em tempo real.

## Desenvolvimento

O projeto já tem uma base **Kotlin Multiplatform com Compose Multiplatform**. Firebase Authentication, Cloud Firestore e Cloud Functions compõem a stack aprovada para o MVP e serão integrados durante a implementação.

- `androidApp` e `iosApp` contêm os pontos de entrada das plataformas.
- `shared/src/commonMain` contém o código compartilhado. `androidMain` e `iosMain` acomodam integrações específicas de cada plataforma.

Para compilar a base Android, use o Android Studio com o SDK indicado no [catálogo de versões](gradle/libs.versions.toml) e o Gradle configurado para Java 21.

```bash
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
```

No macOS, abra `iosApp/iosApp.xcodeproj` no Xcode e selecione um simulador. Para executar os testes compartilhados no simulador iOS, use `./gradlew :shared:iosSimulatorArm64Test`.

## Fluxo de demonstração

O tema e a navegação com Navigation 3 são compartilhados. Na tela inicial, use um e-mail válido de exemplo, como `piloto@example.com`, e uma senha fictícia. Abra uma lista, conclua ou reabra um item e volte ao espaço para conferir a contagem. O login é local e as listas ficam em memória. Consulte o [registro da estrutura inicial](docs/estrutura-inicial.md) para retomar o trabalho.

## Decisões de arquitetura

Consulte o [índice de ADRs](docs/adr/README.md) para entender as decisões do MVP e os detalhes técnicos ainda em aberto.

Os [diagramas do MVP](docs/diagramas.md) mostram a navegação, o modelo de dados e os fluxos de colaboração.
