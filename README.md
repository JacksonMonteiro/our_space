# Meu Espaço

Meu Espaço é um app Android e iOS para casais de 20 a 35 anos organizarem a rotina doméstica em espaços compartilhados. O primeiro fluxo do MVP é a lista de tarefas da casa, com atividades como lavar roupas e limpar o banheiro.

## MVP

- A equipe provisiona as duas contas do piloto. Cada pessoa entra com e-mail e senha, e o app mantém a sessão entre aberturas até o logout manual em condições normais.
- Administradores podem gerar e revogar um link de convite. O criador recebe esse papel ao criar o espaço. O link é reconhecido pelo app, vale por até 24 horas e permite uma única entrada. Após o login, o convite aparece na Home como pendente. O PIN, informado separadamente, é solicitado no primeiro aceite.
- O espaço pode reunir mais de dois membros e conter várias listas. Todos os membros podem criar, editar e excluir listas e itens, criar categorias dentro da lista e concluir tarefas. Cada tarefa pode ter uma categoria opcional da própria lista.
- As tarefas podem ser avulsas, semanais em um dia escolhido, recorrentes a cada 30 ou 60 dias ou personalizadas com intervalo de 1 a 365 dias. Abra **Criar item** para preencher a tarefa em uma tela própria. As abas **Pendentes** e **Concluídas** exibem suas respectivas contagens. Uma tarefa recorrente mantém uma única pendência, mesmo que passe por datas futuras em atraso. Ao concluir, o app agenda a primeira data da regra posterior ao dia da conclusão; se marcada por engano, a pessoa pode desfazer a conclusão e restaurar a ocorrência. O atraso aparece na interface. Lembretes por notificação ficam para depois do MVP.
- Na lista, tarefas aparecem em **Pendentes** e **Concluídas**, agrupadas pelas frequências já disponíveis. Prazos são escolhidos em calendário e exibidos como `dd/mm/yyyy`; a persistência mantém `yyyy-MM-dd`.
- A consulta e as alterações exigem conexão. Os dados compartilhados são atualizados em tempo real.

## Temporizadores no Android

Depois de entrar, abra **Temporizadores** no menu inferior, inclusive dentro de um espaço ou de uma lista. Toque em **Espaços** para retomar a tela anterior. Toque em **Criar temporizador** e digite horas, minutos e segundos com o teclado numérico. Salve uma duração de 1 segundo a 23h59min59s e toque em **Iniciar** na lista. Para tocar com a tela bloqueada, habilite alarmes exatos e notificações quando o app indicar. Use **Parar** na aba ou na notificação para silenciar. A lista mostra o total salvo, o estado, o tempo restante e o progresso de cada contagem. Cada duração continua na lista até ser excluída e funciona sem internet com a sessão restaurada.

## Desenvolvimento

O projeto já tem uma base **Kotlin Multiplatform com Compose Multiplatform**. Firebase Authentication, Cloud Firestore e Cloud Functions compõem a stack do MVP.

- `androidApp` e `iosApp` contêm os pontos de entrada das plataformas.
- `shared/src/commonMain` contém o código compartilhado. `androidMain` e `iosMain` acomodam integrações específicas de cada plataforma.
- O nome exibido nas plataformas é **Meu Espaço**; o Android usa um ícone adaptativo original com versões para launcher clássico e ícones temáticos.

Para compilar a base Android, use o Android Studio com o SDK indicado no [catálogo de versões](gradle/libs.versions.toml) e o Gradle configurado para Java 21.

```bash
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
```

No macOS, abra `iosApp/iosApp.xcodeproj` no Xcode e selecione um simulador. Para executar os testes compartilhados no simulador iOS, use `./gradlew :shared:iosSimulatorArm64Test`.

## Integração Firebase

O Android usa Firebase Authentication e Firestore no Spark para criar espaços, gerenciar convites, listas e itens. Consulte a [execução local, validação e implantação](docs/integracao-firebase.md). O iOS tem sua integração Firebase planejada para a próxima entrega.

## Decisões de arquitetura

Consulte o [índice de ADRs](docs/adr/README.md) para entender as decisões do MVP e os detalhes técnicos ainda em aberto.

Os [diagramas do MVP](docs/diagramas.md) mostram a navegação, o modelo de dados e os fluxos de colaboração.
