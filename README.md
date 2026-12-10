# Guia do Treino

App Android simples para consultar o treino na academia: você escolhe a ficha, toca no exercício e vê o aparelho e como fazer.

## O que tem

- **Biblioteca com 91 exercícios** de academia, por grupo muscular, com busca
- **Fichas A, B, C e D** (costas e bíceps, peito e tríceps, ombros e lombar, pernas), com séries × repetições
- **Foto do aparelho**: algumas já vêm no app; as outras você tira com a câmera ou escolhe da galeria (zoom por pinça ou toque duplo)
- **Exemplo do movimento**: ilustração animada (início e fim) de 67 exercícios
- **Como fazer**: passo a passo, músculos trabalhados e dicas/erros comuns de cada exercício
- **Buscar imagem na internet** dentro do app e **recortar** qualquer foto (livre, girar)
- **Ver vídeo de exemplo**: abre vídeos do exercício no YouTube
- **Anterior / Próximo** para seguir a ficha na ordem, e **busca** por exercício, grupo ou músculo

## Como instalar

Baixe `GuiaDoTreino.apk` na página **Releases** deste repositório e instale no celular.
Cada alteração enviada para `main` gera um APK novo automaticamente.

## Editar as fichas

As fichas e os textos ficam em `app/src/main/assets/guia.json`. As fotos que já vêm no app ficam em
`app/src/main/assets/fotos/`.

## Técnico

Kotlin + Jetpack Compose (Material 3), Android 8.0+, sem internet (só o botão de vídeo usa o YouTube).

## Créditos

Ilustrações dos exercícios: [Everkinetic](https://github.com/everkinetic/data) (everkinetic.com, de Greg Priday),
licença [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). As imagens em `app/src/main/assets/exemplos/`
foram convertidas para tons de cinza e reduzidas e continuam sob a mesma licença.

Fontes: Barlow e Barlow Condensed (Jeremy Tribby), licença SIL Open Font License 1.1 — `app/src/main/assets/licencas/barlow-OFL.txt`.
