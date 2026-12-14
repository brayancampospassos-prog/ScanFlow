# ScanFlow

Scanner de documentos em Kotlin (Jetpack Compose) com OCR, seleção/edição de texto e ferramentas do Gemini.

## Como gerar o APK

### Opção 1 — sem instalar nada no PC (GitHub Actions)
1. Crie um repositório **privado** no GitHub e envie todo o conteúdo desta pasta (inclusive `.github/` e o `gradlew`).
2. Abra a aba **Actions** → **Build APK** → aguarde ~4 min (ele roda sozinho a cada push; também dá para clicar em *Run workflow*).
3. Dentro da execução concluída, baixe o artefato **ScanFlow-APK**, extraia o `ScanFlow.apk` e instale no celular.

### Opção 2 — Android Studio
Abra a pasta no Android Studio (ele já reconhece o Gradle Wrapper incluído) e use *Build > Build Bundle(s) / APK(s) > Build APK(s)*.

### Opção 3 — linha de comando (com JDK 17+ instalado)
```
./gradlew :app:assembleRelease
```
O APK assinado fica em `app/build/outputs/apk/release/app-release.apk`.

## Gemini
Abra o app → ⚙️ Configurações → cole a chave (grátis em https://aistudio.google.com/apikey). Opcional.

## Chave de assinatura
`app/scanflow.jks` (senha `scanflow123`) serve para uso pessoal. Para publicar na Play Store, gere a sua e troque em `app/build.gradle.kts`.
