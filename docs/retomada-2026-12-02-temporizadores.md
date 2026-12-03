# Retomada dos temporizadores no Android

## Entrega

A sessão Android oferece as abas Espaços e Temporizadores. A lista guarda durações reutilizáveis, inclusive depois do logout. O fluxo de convite abre Espaços. A interface compartilhada continua disponível no iOS sem a aba de temporizadores.

- `features/timers/domain/Timers.kt` define a contagem e o contrato do armazenamento.
- `features/timers/presentation/` traduz ações da tela em operações e calcula o saldo exibido.
- No código Android, `AndroidTimers` guarda a coleção em DataStore e agenda cada execução; `TimerAlarmReceiver` e `TimerAlarmService` entregam e silenciam o alarme.
- A [ADR 008](adr/008-temporizadores-locais.md) explica persistência, prazo e recuperação.

O Software Engineering Hub requer autenticação e os critérios do backlog seguem sem confirmação.

## Validação e próximo passo

- `:androidApp:assembleDebug` concluiu no Linux para o APK padrão e para a variante de teste com Firebase local. `git diff --check` passou.
- No emulador API 37, o APK foi instalado e as duas abas apareceram com a sessão restaurada. O System UI ficou intermitente e a automação perdeu a hierarquia da tela antes de confirmar a criação do temporizador. A conta de teste foi criada no Firebase local, mas o fluxo de login com ela não foi executado.
- Retomar a validação em aparelho físico ou em um emulador estável. Cobrir criação, persistência offline, pausa, retomada, reinício, exclusão, temporizadores simultâneos, permissões negadas, alarme com tela bloqueada, dispensa, limite de dois minutos, reinicialização e retorno a Espaços por convite. A compilação iOS requer macOS.
