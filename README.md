# Fox Launcher 🦊

Um launcher Android minimalista, extremamente leve, sem anúncios e focado em baixo consumo de memória, inspirado na ergonomia limpa da **Samsung One UI Home** — feito sob medida para uso no dia a dia.

## Recursos

- **Ícone da raposinha (Adaptive Icon):** versão colorida com detalhes em laranja Fox e versão monocromática para ícones temáticos do Android 13+.
- **Visual limpo estilo One UI:** ícones em formato *Squircle* (superelipse), papel de parede nativo do sistema (`windowShowWallpaper`) e desfoque (*blur*) suave acelerado por GPU no Android 12+.
- **Gaveta de apps flexível:** alterne em 1 toque entre **Gaveta Vertical contínua** e **Gaveta Horizontal Paginada (One UI)**, com busca rápida local e opção de ocultar apps.
- **Suporte real a Widgets:** adicione, redimensione a altura e remova widgets nativos do Android (`AppWidgetHost`) diretamente na tela inicial.
- **Pastas estilo One UI:** card centralizado com título grande editável e grade de ícones.
- **Gestos práticos:**
  - Deslizar para cima na Home → abre a Gaveta de Apps.
  - Deslizar para baixo na Home → expande a barra de notificações.
  - Segurar em espaço vazio da Home → menu rápido (Widgets, Ajustar widgets, Papel de parede, Configurações).
  - Segurar qualquer app → adicionar/remover da Home, reordenar, fixar no Dock, organizar em pastas, ocultar, ver info ou desinstalar.
- **Material You + Laranja Fox + AMOLED:** cores dinâmicas do papel de parede ou paleta Laranja Fox, com modos Sistema, Claro, Escuro e AMOLED puro.
- **Atualizações via GitHub Releases:** verificador leve integrado que avisa quando sai uma nova release aqui no repositório e abre o download direto do `.apk`.
- **Uso mínimo de memória:** zero bibliotecas pesadas (sem Retrofit, OkHttp, Coil, Room ou analytics), cache LRU de ícones limitado e limpeza automática em `onTrimMemory`, além de R8/shrinkResources ativados na release.

## Instalação no celular

1. Acesse a aba **[Releases](https://github.com/fbarcellos2002/fox-launcher/releases/latest)**.
2. Baixe o arquivo `FoxLauncher-vX.Y.Z.apk` no seu celular Android (Android 12 / API 31 ou superior).
3. Instale o APK (autorize a instalação de fontes desconhecidas se solicitado).
4. Abra o **Fox Launcher** → toque nas configurações → **Definir como launcher padrão**.

## Como publicar novas Releases

As builds de release são compiladas e assinadas automaticamente pelo **GitHub Actions** (`.github/workflows/release.yml`), anexando o APK assinado e o arquivo `sha256.txt`:

- **Via tag Git:**
  ```bash
  git tag v1.0.1
  git push origin v1.0.1
  ```
- **Manualmente pelo GitHub:** acesse **Actions → Release APK - Fox Launcher → Run workflow**, informe a versão (ex.: `1.0.1`) e opcionalmente as notas da versão.

## Stack Tecnológica

- **Linguagem:** Kotlin 2.0
- **UI:** Jetpack Compose + Material 3
- **Persistência:** AndroidX DataStore Preferences
- **Android mínimo:** Android 12 (API 31+) • **Target:** Android 15 (API 35)
