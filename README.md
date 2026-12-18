# Fox Launcher 🦊

Desenvolvido por **Felipe Barcellos** — um launcher Android minimalista, fluido (suporte nativo a **90Hz / 120Hz+**), extremamente leve, sem anúncios e focado em baixo consumo de memória, inspirado na ergonomia da **Samsung One UI Home**.

## Recursos

- **Ícone da raposinha (Adaptive Icon):** versão colorida em laranja Fox e versão monocromática para ícones temáticos do Android 13+.
- **Home multipágina com grade livre e Drag-and-Drop:**
  - Crie até 7 páginas laterais na Tela Inicial e posicione ícones, pastas e widgets em qualquer célula livre.
  - **Segure e arraste direto da Gaveta de Apps para a Tela Inicial** (a gaveta recolhe automaticamente revelando a Home sob o seu dedo).
  - Solte um app em cima de outro para **criar uma pasta automaticamente**, arraste para as bordas para trocar/criar página, solte no Dock ou na barra superior para remover.
- **Atalhos rápidos (*App Shortcuts*):** segure qualquer app para ver e executar os atalhos nativos do Android (ex.: *Selfie*, *Wi-Fi*, conversas) direto no menu contextual.
- **Painel à esquerda configurável (Bloco de Notas & Tarefas ou Página Extra):**
  - **Bloco de Notas & Tarefas:** hub rápido para alternar/criar notas, texto livre **sem limite de caracteres** com salvamento automático, **lista de tarefas (checklist)** integrada, além de exportar em **Texto (`.txt`)**, **Documento (`.doc`)**, **PDF (`.pdf`)** e **Imprimir** nativamente.
  - **Página Extra à esquerda:** transforme o lado esquerdo em mais uma página livre da Tela Inicial (para apps, pastas e widgets) ou desative completamente.
- **Pilhas de Widgets (*Widget Stacks*) arrastáveis e redimensionáveis pelas bordas:** adicione widgets nativos (`AppWidgetHost`), segure qualquer widget para arrastá-lo livremente pela grade e entre páginas, puxe qualquer uma das 4 bordas para esticar ou diminuir (com fechamento automático ao finalizar) e empilhe vários widgets deslizando lateralmente.
- **Estúdio Próprio de Papel de Parede (Preview Lado a Lado):** compare **Tela de Bloqueio** e **Tela Inicial** lado a lado na proporção do aparelho, escolha fotos independentes (ou a mesma nas duas) direto da galeria sem abrir loja de temas de fabricante e ajuste posição (arrasto) e zoom ao vivo antes de salvar.
- **Gaveta de apps estilo One UI:**
  - Alterne entre **Gaveta Vertical contínua** e **Gaveta Horizontal Paginada**.
  - **Barra de busca no rodapé** (alcance fácil com uma mão) ou no topo.
  - **Índice lateral alfabético A–Z** na gaveta vertical com bolha indicadora flutuante.
  - **Pastas dentro da gaveta**, **ordenação Alfabética ou Personalizada** e opção de ocultar apps.
- **Badges de notificação:** bolinha ou contador numérico nos ícones e pastas (via serviço opcional de acesso a notificações).
- **Suporte a telas 90Hz / 120Hz+ e responsividade total:** seleção automática da maior taxa de atualização do aparelho e layouts adaptados para retrato e paisagem.
- **Temas, Tamanho dos Ícones e Icon Packs:**
  - Cores dinâmicas do papel de parede, **Laranja Fox**, **Amorzinho 💙** (azul) ou **Vermelho & Preto** (rubro/monocromático), nos modos Sistema, Claro, Escuro e **AMOLED puro**.
  - **Tamanho dos ícones configurável** (`65%`–`115%` com presets rápidos e ajuste fino).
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
