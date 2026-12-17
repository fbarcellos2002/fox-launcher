# Fox Launcher 🦊

Um launcher Android minimalista, extremamente leve, sem anúncios e focado em baixo consumo de memória, inspirado na ergonomia completa da **Samsung One UI Home** — feito sob medida para uso no dia a dia.

## Recursos

- **Ícone da raposinha (Adaptive Icon):** versão colorida em laranja Fox e versão monocromática para ícones temáticos do Android 13+.
- **Home multipágina com grade livre e Drag-and-Drop:**
  - Crie até 7 páginas laterais na Tela Inicial e posicione ícones, pastas e widgets em qualquer célula livre.
  - **Segure e arraste direto da Gaveta de Apps para a Tela Inicial** (a gaveta recolhe automaticamente revelando a Home sob o seu dedo).
  - Solte um app em cima de outro para **criar uma pasta automaticamente**, arraste para as bordas para trocar/criar página, solte no Dock ou na barra superior para remover.
- **Atalhos rápidos (*App Shortcuts*):** segure qualquer app para ver e executar os atalhos nativos do Android (ex.: *Selfie*, *Wi-Fi*, conversas) direto no menu contextual.
- **Pilhas de Widgets (*Widget Stacks*) e redimensionamento:** adicione widgets nativos (`AppWidgetHost`), empilhe vários widgets no mesmo espaço deslizando lateralmente e ajuste largura/altura em células pelas alças visuais.
- **Gaveta de apps estilo One UI:**
  - Alterne entre **Gaveta Vertical contínua** e **Gaveta Horizontal Paginada**.
  - **Barra de busca no rodapé** (alcance fácil com uma mão) ou no topo.
  - **Índice lateral alfabético A–Z** na gaveta vertical com bolha indicadora flutuante.
  - **Pastas dentro da gaveta**, **ordenação Alfabética ou Personalizada** e opção de ocultar apps.
- **Badges de notificação:** bolinha ou contador numérico nos ícones e pastas (via serviço opcional de acesso a notificações).
- **Duplo toque para bloquear a tela:** dois toques em espaço livre da Home desligam a tela preservando o desbloqueio biométrico (via serviço opcional de acessibilidade).
- **Material You, Ícones Temáticos e Icon Packs:**
  - Cores dinâmicas do papel de parede ou paleta **Laranja Fox**, nos modos Sistema, Claro, Escuro e **AMOLED puro**.
  - **Ícones temáticos (*Material You*)** na Tela Inicial e Dock.
  - Suporte a **Icon Packs da Play Store** (padrão ADW / Nova / Apex / Go).
- **Atualizações via GitHub Releases:** verificador leve integrado que avisa quando sai uma nova release aqui no repositório e abre o download direto do `.apk`.
- **Uso mínimo de memória:** zero dependências pesadas (sem Retrofit, OkHttp, Coil, Room ou analytics), cache LRU compacto de ícones com limpeza automática em `onTrimMemory`, sem anúncios e com R8 + `shrinkResources`.

## Instalação no celular

1. Acesse a aba **[Releases](https://github.com/fbarcellos2002/fox-launcher/releases/latest)**.
2. Baixe o arquivo `FoxLauncher-vX.Y.Z.apk` no seu celular Android (Android 12 / API 31 ou superior).
3. Instale o APK (autorize a instalação de fontes desconhecidas se solicitado).
4. Abra o **Fox Launcher** → Configurações → **Definir como launcher padrão**.

## Como publicar novas Releases

As builds de release são compiladas e assinadas automaticamente pelo **GitHub Actions** (`.github/workflows/release.yml`), anexando o APK assinado e o arquivo `sha256.txt`:

- **Via tag Git:**
  ```bash
  git tag v1.1.0
  git push origin v1.1.0
  ```
- **Manualmente pelo GitHub:** acesse **Actions → Release APK - Fox Launcher → Run workflow**, informe a versão (ex.: `1.1.0`) e opcionalmente as notas da versão.

## Stack Tecnológica

- **Linguagem:** Kotlin 2.0
- **UI:** Jetpack Compose + Material 3
- **Persistência:** AndroidX DataStore Preferences
- **Android mínimo:** Android 12 (API 31+) • **Target:** Android 15 (API 35)
