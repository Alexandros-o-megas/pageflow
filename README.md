# 📖 PageFlow

> Leitor minimalista de livros em tela cheia para Android, com suporte a PDF, EPUB e TXT, anotações inteligentes e temas personalizáveis.

---

## ✨ Funcionalidades

- **Leitura em tela cheia** — Interface limpa e sem distrações
- **Suporte a múltiplos formatos** — PDF, EPUB e TXT
- **Anotações** — Adicione e gerencie anotações em qualquer livro
- **Biblioteca pessoal** — Organize e acompanhe sua coleção de livros
- **Temas personalizáveis** — Adapte a aparência à sua preferência de leitura
- **Integração com Gemini AI** — Recursos inteligentes via Firebase AI Logic

---

## 🛠️ Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Banco de Dados | Room (SQLite) |
| IA | Firebase AI Logic (Gemini) |
| Rede | Retrofit + OkHttp + Moshi |
| Segurança | Firebase App Check (reCAPTCHA) |

---

## 🚀 Como executar localmente

### Pré-requisitos

- [Android Studio](https://developer.android.com/studio) (versão recente)
- Chave de API do Gemini

### Passos

1. **Clone ou abra o projeto** no Android Studio via **File → Open**
2. Aguarde o Android Studio sincronizar as dependências Gradle
3. Crie um arquivo `.env` na raiz do projeto com sua chave de API:
   ```
   GEMINI_API_KEY=sua_chave_aqui
   ```
   > Veja `.env.example` para referência
4. No arquivo `app/build.gradle.kts`, remova a linha abaixo caso apareça erro de keystore:
   ```
   signingConfig = signingConfigs.getByName("debugConfig")
   ```
5. Selecione um emulador ou dispositivo físico (API 24+) e clique em **Run ▶**

---

## 🗂️ Estrutura do Projeto

```
pageflow/
├── app/
│   └── src/main/
│       ├── java/com/example/
│       │   ├── MainActivity.kt          # Ponto de entrada
│       │   ├── data/
│       │   │   ├── db/                  # Entidades e DAOs do Room
│       │   │   └── repository/          # Repositórios de dados
│       │   ├── reader/
│       │   │   └── BookReaderEngine.kt  # Motor de leitura (PDF/EPUB/TXT)
│       │   └── ui/
│       │       ├── screens/
│       │       │   ├── LibraryScreen.kt # Tela da biblioteca
│       │       │   └── ReaderScreen.kt  # Tela do leitor
│       │       ├── theme/               # Temas e estilo
│       │       └── viewmodel/           # ViewModels
│       └── res/                         # Recursos (ícones, strings, etc.)
└── .env.example                         # Exemplo de variáveis de ambiente
```

---

## 📋 Requisitos do Sistema

- **Android mínimo:** API 24 (Android 7.0 Nougat)
- **Android alvo:** API 36
