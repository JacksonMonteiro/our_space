# Retomada — identidade do app (2026-12-02)

## Entregue

- O nome exibido foi alterado para **Meu Espaço** no Android, no iOS, na tela de login e no cabeçalho compartilhado da tela de espaços.
- O ícone Android agora usa a arte gerada para este app: um símbolo geométrico de lar compartilhado em tons claros e verdes sobre fundo escuro. Foram incluídos recursos adaptativos, monocromáticos e imagens para as densidades mdpi, hdpi, xhdpi, xxhdpi e xxxhdpi.
- O identificador Android, o identificador do bundle iOS e o esquema `ourspace://invite/` foram preservados.
- README e Mobile System Design descrevem o nome e a identidade Android atuais. Nenhum ADR ou diagrama foi alterado, pois a mudança não afetou arquitetura nem fluxos.

## Arquivos principais

- `androidApp/src/main/res/values/strings.xml` — rótulo Android `app_name`.
- `androidApp/src/main/res/mipmap-anydpi-v26/` — definições adaptativa e redonda, com camada monocromática.
- `androidApp/src/main/res/drawable-nodpi/` e `androidApp/src/main/res/mipmap-*` — arte e variantes por densidade.
- `iosApp/iosApp/Info.plist` — `CFBundleDisplayName`.
- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/features/auth/presentation/LoginScreen.kt` — marca da tela de login.
- `shared/src/commonMain/kotlin/space/jacksonmonteiro/ourspace/features/spaces/presentation/SpacesScreen.kt` — marca no cabeçalho.
- `README.md` e `docs/mobile-system-design.md` — documentação atualizada.

## Verificações

- `:androidApp:assembleDebug` — **BUILD SUCCESSFUL** no build completo (5m10s) e na recompilação após alinhar a tela de login (23s); APK gerado em `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.
- Verificação estrutural confirmou o rótulo e a referência no manifesto Android, camadas foreground/monochrome nas duas definições adaptativas, PNG transparente 432×432, pares de ícones nas cinco densidades, `CFBundleDisplayName` no plist e as marcas das telas de login e espaços.
- A listagem do APK confirmou que os recursos adaptativos e todas as densidades foram empacotados.
- `git diff --check` passou. O plist iOS foi lido com `plistlib`.

## Limitações e pendências

- O Mobile System Design informa Android API 24 como mínimo. A compilação validou recursos e empacotamento, mas o app não foi instalado em um aparelho ou emulador; o corte nos formatos de launcher ainda precisa de validação visual em dispositivo.
- O ambiente é Linux e não tem `xcodebuild`; o nome do iOS foi validado no `Info.plist`, sem compilação ou execução iOS.
- O Software Engineering Hub exige login e não pôde ser consultado. A etapa e os critérios do backlog permanecem desconhecidos; README, Mobile System Design e ADR 001 foram as fontes locais consultadas.
- Próximo passo acordado: nenhum passo adicional foi informado além desta entrega. Em uma próxima validação de dispositivo, conferir o ícone em launcher adaptativo e redondo.
