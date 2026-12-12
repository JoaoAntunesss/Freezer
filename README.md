# Freezer

App Android para gerir a arca congeladora: stock com validades, gastos, lista de compras, leitor de códigos de barras e IA para registar artigos por voz ou pela foto do talão. Os dados ficam guardados no Firebase.

## O que faz

- **Stock por espaço:** arcas, frigoríficos e despensa, partilhados com quem quiseres. As arcas e os frigoríficos aparecem desenhados, com cestos e prateleiras por categoria, e há também a vista em lista.
- **Validades:** cada artigo mostra quantos dias faltam, com aviso no telemóvel antes de expirar. Os expirados ficam a vermelho e podem ser registados como desperdício.
- **Receitas com o que tens:** nas Ementas, a IA sugere receitas para o almoço ou o jantar com os artigos dentro da validade, primeiro os que acabam mais cedo. Cada receita mostra o que usa, o que falta e os passos, e entra na ementa do dia com um toque.
- **Registo rápido:** código de barras (com a foto do produto da Open Food Facts), voz e leitura do talão com IA.
- **Compras e gastos:** listas de compras partilhadas, previsão do que falta comprar e gastos por espaço.

## Capturas

<p align="center"><img src="docs/capturas/espacos.webp" width="30%" alt="Os meus espaços, com a ocupação"> <img src="docs/capturas/stock.webp" width="30%" alt="Stock com validades"> <img src="docs/capturas/adicionar.webp" width="30%" alt="Adicionar um artigo"></p>

Mais na [página do Freezer](https://awdigital.pt/freezer/).

## Descarregar

A versão mais recente está em [Releases](https://github.com/JoaoAntunesss/Freezer/releases/latest): descarrega o `freezer.apk` e instala-o (o Android pede para autorizar a instalação a partir dessa origem). As versões seguintes instalam-se por cima, sem perder dados, e a própria app avisa quando há uma nova.

Requer Android 7 ou superior.

## Compilar

O GitHub Actions compila e publica o APK automaticamente a cada push no `main`. Os passos e os segredos necessários estão em [NOTAS.md](NOTAS.md).
