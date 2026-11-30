# ADR 001 — Kotlin Multiplatform e Firebase

**Estado** — Aceito para o MVP.

## Contexto

O projeto já usa Kotlin Multiplatform e Compose Multiplatform para Android e iOS. O piloto precisa de identidade por usuário, acesso privado aos espaços e atualizações em tempo real entre dispositivos conectados.

## Decisão

Manter Kotlin Multiplatform e Compose Multiplatform. Usar Firebase Authentication para autenticação, Cloud Firestore para dados compartilhados e leituras em tempo real, e Cloud Functions para operações que exigem validação no servidor, como o aceite do convite e a conclusão recorrente.

As regras do Firestore autorizam o acesso aos dados do espaço conforme a associação da conta autenticada. As funções com acesso administrativo verificam a identidade e a permissão da conta antes de executar cada operação. O cliente não pode criar sua própria associação nem acessar o material de validação do PIN e do convite.

## Alternativas e consequências

Um backend próprio permite controlar a infraestrutura e os contratos de ponta a ponta, com mais trabalho para entregar e operar autenticação e tempo real. O Firebase reduz esse trabalho inicial e exige validar a integração nas duas plataformas. A escolha dos adaptadores, da linguagem das funções e da organização interna da apresentação fica para a integração.

[Regras de segurança do Firestore](https://firebase.google.com/docs/firestore/security/get-started) · [Cloud Functions chamáveis](https://firebase.google.com/docs/functions/callable)

A estratégia de execução para o piloto foi atualizada no [ADR 007](007-piloto-spark.md).
