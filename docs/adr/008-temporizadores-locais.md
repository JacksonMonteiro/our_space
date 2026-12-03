# ADR 008 — Temporizadores locais no Android

**Estado** — Aceito.

## Decisão

Guardar a coleção em um Preferences DataStore no diretório privado excluído de backup, compartilhado pela UI e pelos componentes de alarme. A coleção pertence à instalação, e cada edição substitui a coleção de forma atômica. Um prazo persistido e o identificador de execução permitem calcular o saldo e descartar alarmes cancelados ou substituídos.

Usar AlarmManager para disparar mesmo em segundo plano e um serviço Android de reprodução em primeiro plano para manter o áudio e a ação de parada. A lógica de tela e os contratos ficam em Kotlin compartilhado. A composição Android fornece os adaptadores.

## Consequências

A entrega depende da autorização para alarmes exatos e da disponibilidade de notificações. Alterações no relógio civil afetam contagens ativas. O relógio visual usa o prazo persistido, sem escrever a cada segundo. Na reinicialização, prazos já vencidos ficam concluídos sem toque. A recuperação após parada forçada ocorre ao voltar ao aplicativo.

[Alarmes exatos no Android](https://developer.android.com/develop/background-work/services/alarms)
