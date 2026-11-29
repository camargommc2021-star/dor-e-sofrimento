# Dor e Sofrimento

App Android para acompanhar o treino na academia. Funciona offline e guarda tudo no próprio celular.

## O que o app faz

- **Início**: próximo treino sugerido (A → B → C), sequência de semanas, calendário dos dias treinados e volume da semana
- **Fichas** com séries, reps, carga e descanso; arraste para reordenar
- **Mais de 60 exercícios já cadastrados**, com busca e filtro por grupo muscular
- **Foto do aparelho** (câmera ou galeria), com zoom por pinça ou toque duplo
- **Treino em andamento**: carga e reps do último treino já preenchidas, recordes (🏆), sugestão para subir a carga, trocar, adicionar ou remover exercício no meio do treino
- **Cronômetro de descanso** que continua com o app fechado (notificação com contagem, alarme com som e vibração)
- **Progresso**: histórico, volume por semana, peso corporal e medidas com gráfico
- **Lembretes** nos dias de treino, **widget** na tela inicial e **backup** em arquivo (.zip com fotos)
- Tema escuro com destaque laranja e vermelho (ou claro ou o do sistema)

## Como rodar no seu celular

1. Instale o **Android Studio** (gratuito): https://developer.android.com/studio
2. Descompacte este .zip e, no Android Studio, use **File → Open** na pasta `MeuTreino`
3. Espere o Gradle sincronizar. Na primeira vez ele baixa as dependências e pode levar alguns minutos
   - Se o Android Studio sugerir atualizar o Android Gradle Plugin, pode aceitar
4. No celular, ative o **modo desenvolvedor**: Configurações → Sobre o telefone → toque 7 vezes em "Número da versão"
5. Em Opções do desenvolvedor, ative a **Depuração USB** e ligue o celular no computador pelo cabo
6. No Android Studio, escolha o seu celular no topo e clique em **Run ▶**

### Gerar um APK para instalar direto

**Build → Build App Bundle(s) / APK(s) → Build APK(s)**. O arquivo sai em
`app/build/outputs/apk/debug/app-debug.apk`. Mande para o celular e instale (é preciso permitir
"instalar apps de fontes desconhecidas").

## Primeiro uso

1. Aba **Exercícios** → *Novo exercício* → dê o nome e toque em **Câmera** para fotografar o aparelho
2. Aba **Treinos** → *Nova ficha* → *Adicionar exercício* → ajuste séries, reps, carga e descanso
3. Volte e toque em **Começar**. Ao terminar, toque em **Finalizar treino**

Dica: na tela da ficha, dá para criar o exercício direto pela busca ("Criar …").

## Detalhes técnicos

- Kotlin + Jetpack Compose (Material 3), Android 8.0 ou superior (minSdk 26)
- Banco local **Room** (`meu_treino.db`)
- Fotos salvas em `files/photos/` dentro do app, reduzidas para até 1600 px (JPEG), com a rotação corrigida
- Câmera via `TakePicture` + `FileProvider` e galeria via Photo Picker, **sem pedir permissões**
- Coil para carregar as imagens

```
app/src/main/java/com/meutreino/app/
├── MainActivity.kt / TreinoApp.kt
├── data/   Entities, TreinoDao, TreinoDatabase, TreinoRepository, PhotoStorage
└── ui/     Navigation, ViewModels, Theme, Components e as telas
            (Routines, RoutineEdit, Exercises, ExerciseDetail, Session, History)
```

## Atenção

Os dados e as fotos ficam só no celular. Se desinstalar o app ou trocar de aparelho, eles se perdem.
O backup na nuvem está nas próximas ideias.

## Próximas ideias

- Backup e exportação (Google Drive ou arquivo)
- Recordes pessoais (PR) com aviso durante o treino
- Peso corporal e medidas
- Lembretes de treino
- Cronômetro em notificação, para continuar contando com o app fechado
