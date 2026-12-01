# 🎵 B.R.S Music Player

Um reprodutor de música avançado para Android desenvolvido em **Java** nativo, projetado para proporcionar uma experiência sonora de altíssima fidelidade, desempenho otimizado e uma interface moderna e imersiva.

---

## 🔊 Sistemas de Áudio e Recursos Oferecidos

O **B.R.S Music Player** conta com um ecossistema robusto de processamento de áudio digital (DSP) e reprodução nativa, oferecendo os seguintes recursos e diferenciais:

### 1. 🎛️ Motor DSP de Alta Fidelidade (Digital Signal Processing)
- **Equalizador Gráfico Avançado:** Permite ajustar frequências sonoras personalizadas (graves profundos, médios equilibrados e agudos cristalinos) para adaptar o som perfeitamente ao seu gosto ou fone de ouvido.
- **Amplificação de Graves (Bass Boost):** Processamento dedicado para realçar as batidas e frequências baixas sem distorção indesejada.
- **Equalização por Presets:** Perfis de áudio pré-configurados para diferentes gêneros musicais (Rock, Pop, Eletrônica, Jazz, Clássica, Hip-Hop, entre outros).
- **Virtualizador de Palco Sonoro (Surround / 3D Sound):** Ampliação da sensação de espacialidade e imersão acústica, simulando um ambiente de áudio tridimensional.

### 2. 🎶 Gerenciamento e Reprodução de Mídia
- **Leitor de Múltiplos Formatos:** Suporte completo aos principais formatos de áudio do mercado (`MP3`, `AAC`, `WAV`, `FLAC`, `OGG`, `M4A`).
- **Escaneamento Inteligente de Biblioteca:** Varredura automática do armazenamento interno do dispositivo para detectar, indexar e organizar todas as faixas de áudio disponíveis.
- **Controles de Reprodução Precisos:** Barra de progresso interativa com busca em tempo real, botões de reproduzir/pausar, faixa anterior/seguinte, modo de repetição (Loop) e reprodução aleatória (Shuffle).
- **Gerenciamento de Fila e Favoritos:** Organização dinâmica das próximas músicas a serem tocadas e marcação rápida de faixas favoritas.

### 3. 🎨 Identidade Visual e Experiência do Usuário
- **Design Exclusivo Cyber/Moderno:** Interface estilizada com identidade visual marcante e componentes em Material Design.
- **Ícone e Assets Personalizados:** Ícones vetoriais em alta resolução e paleta de cores imersiva inspirada em temas noturnos/vibrantes.
- **Desempenho Otimizado (100% Java):** Arquitetura nativa leve que consome o mínimo de bateria e memória RAM, garantindo transições suaves e inicialização instantânea.

---

## 🛠️ Tecnologias Utilizadas

- **Linguagem:** Java (Android SDK)
- **Interface Gráfica:** XML Layouts & Material Design Components
- **Processamento de Mídia:** Android `MediaPlayer`, `AudioEffect`, `Equalizer`, `BassBoost`, `PresetReverb`
- **Ferramenta de Build:** Gradle / AAPT2 / D8 Dexer

---

## 📂 Estrutura do Projeto

```text
app/src/main/
├── java/com/brsmusic/player/   # Lógica em Java (Activities, Services, DSP Engine)
├── res/
│   ├── drawable/               # Ícones, vetores e imagens customizadas
│   ├── layout/                 # Estrutura visual das telas (activity_main.xml)
│   └── values/                 # Cores, temas e strings de configuração
└── AndroidManifest.xml         # Permissões de armazenamento, áudio e metadados
```

---

## 🚀 Como Compilar e Instalar

1. Clone o repositório ou baixe o código fonte diretamente.
2. Abra a pasta do projeto no Android Studio ou em um compilador compatível com Android Gradle.
3. Sincronize as dependências do projeto.
4. Conecte um dispositivo Android via USB (com a depuração USB ativa) ou abra um emulador.
5. Execute a build para compilar e gerar o pacote `.apk` instalável.

---

Desenvolvido com dedicação por **Yukieawesonme**.
