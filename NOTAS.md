# Freezer — notas

## Chave da IA (Groq) — IMPORTANTE
A chave antiga estava escrita no código. Revoga-a em console.groq.com (API Keys) e cria uma nova.
Depois abre `local.properties` (na raiz do projeto, NÃO vai para o Git) e acrescenta uma linha:

    GROQ_API_KEY=gsk_a_tua_chave_nova

Faz Sync do Gradle e compila. Sem a chave, a app funciona, só a IA (voz/foto) mostra erro.

## O que mudou (visual)
- Paleta nova "gelo" (azul/turquesa) em vez do roxo/rosa neon; tema Material completo (campos, diálogos, seletores).
- Artigos com faixa de estado (verde/amarelo/vermelho), contador -/+ e menu Editar/Apagar.
- Resumo da arca em mosaicos; barra de ocupação com cores por nível.
- Ecrã de entrada novo, estados vazios, ícone da app e widgets com a nova paleta.
- Tema de arranque escuro (sem flash branco). Nome da app: "Freezer". Versão 1.1.

## 1.2 — correções (sem mexer na estrutura dos dados no Firebase)
- IA (voz, talão, sugestões de compras) voltou a funcionar: os modelos antigos do Groq foram desligados. A app agora pergunta ao Groq que modelos existem e escolhe o primeiro disponível de uma lista, por isso não volta a partir quando um modelo for retirado.
- Artigos fora da validade já não são apagados sozinhos do stock. Ficam a vermelho ("Expirado") e no menu do artigo há "Deitar fora (desperdício)", que os regista nos Gastos.
- Talão: a foto é tirada em resolução completa (antes era uma miniatura e a IA quase nunca lia os preços).
- Leitor de códigos de barras: lê uma vez e fecha (antes podia disparar várias vezes seguidas).
- Preços, litros e capacidades aceitam vírgula (1,50).
- Corrigidos fechos inesperados ao tocar duas vezes em Apagar/Guardar/Partilhar nos diálogos.
- Quantidades nunca ficam abaixo de 1; cancelar a edição de um artigo já não deixa a data presa no formulário seguinte.

## 1.3 — atualizar dentro da app
- Ao abrir, a app vê se há versão nova no GitHub (ramo `atualizacoes`: versao.json + freezer.apk) e oferece "Atualizar": descarrega, mostra o progresso e abre o instalador do Android. Os dados ficam, estão no Firebase.
- Em Definições há "Procurar atualização".
- Na primeira vez o Android pede para autorizar o Freezer a "instalar apps desconhecidas".
- (Substituído na 1.4: a publicação passou para o GitHub Actions, ver abaixo.)

## 1.4 — publicação automática nos Releases
- O APK passa a ser compilado pelo GitHub Actions (`.github/workflows/apk.yml`) a cada push no `main` e publicado em Releases como `vX.Y` (`freezer.apk` + `versao.json`).
- A app procura atualizações em `releases/latest/download/`, já não no ramo `atualizacoes`.
- Todos os APKs são assinados com a mesma chave (`freezer.jks`, guardada fora do Git), por isso cada versão instala por cima da anterior, seja qual for o PC.
- Segredos no GitHub (Settings → Secrets and variables → Actions): `KEYSTORE_B64`, `KEYSTORE_PASS`, `KEY_ALIAS`, `GOOGLE_SERVICES_JSON` e `GROQ_API_KEY` (este último é opcional).
- O SHA-1 da chave tem de estar registado no Firebase para o login com Google funcionar.
- Para publicar uma versão nova: subir `versionCode`/`versionName` em `app/build.gradle.kts` e fazer push. O `publicar.ps1` foi retirado.
- Para compilar neste PC com a mesma chave, acrescentar ao `local.properties`: `KEYSTORE=C:/Users/.../freezer.jks`, `KEYSTORE_PASS=...`, `KEY_ALIAS=freezer`.
- Passagem da 1.3 para a 1.4: a chave mudou, por isso é preciso desinstalar uma vez e instalar o APK dos Releases (os dados ficam, estão no Firebase).

## 1.9 — frigorífico e arca desenhados
- Arcas e frigoríficos abrem em "Desenho": frigorífico com prateleiras, arca com a tampa aberta e cestos (um por categoria). "Lista" mostra a vista anterior. A despensa fica em lista.
- Artigos com código de barras mostram a foto da Open Food Facts (o código é enviado a esse serviço; convém referir na política de privacidade). Sem foto, aparece uma embalagem desenhada.
- Depois de retirar uma unidade há "Anular".
- A estrutura dos dados no Firebase não mudou.
- Corrigido: ao tirar uma unidade dentro de um cesto/prateleira, a janela já não fecha sozinha.
- Ementas: "Receitas com o que tens". A IA sugere 4 receitas (almoço ou jantar) com os artigos dentro da validade, primeiro os que acabam mais cedo; os expirados ficam de fora. Cada receita mostra o que usa dos teus espaços, o que falta, os passos e se é preciso descongelar. "Pôr na ementa" guarda-a no dia escolhido. Para a IA só vão nomes, categorias, quantidades e dias de validade.

## 1.12 — espaços em 3D
- O stock abre com a arca, o frigorífico ou a despensa por dentro, em quatro níveis conforme a ocupação (`PainelEspaco.kt`, imagens em `drawable-nodpi`).
- "Usa primeiro" mostra até três artigos fora do prazo ou quase. O filtro por tipo só aparece com mais de três espaços de tipos diferentes.
- Nomes por baixo dos ícones e barra de baixo que aguenta a letra grande. Os dados no Firebase não mudaram.

## 1.13 — ementas, compras, gastos e definições mais simples
- Ementas: o mês aparece inteiro, muda-se com as setas, e cada refeição tem as ações com nome.
- Compras: tocar na lista abre-a; partilhar, widget e apagar estão nos três pontos. Dentro da lista, "Modo loja" mostra só os artigos.
- Gastos: total em grande e barras por espaço. Definições: opções agrupadas e explicadas.

## 1.14 — entrar com utilizador e palavra-passe
- Além do Google, quem tem uma conta @awdigital.pt criada no painel da AW entra com o utilizador e a palavra-passe. As contas Google não mudam.
- As regras (`database.rules.json`) têm `LISTA_KAIZEN` no lugar dos emails da equipa, que não ficam no repositório. Antes de publicar as regras, troca pela lista que está ativa no Firebase.

## 1.16 — artigos que não apareciam e mover entre espaços
- Corrigido: se a rede falhasse ao criar um espaço, os artigos lá guardados só apareciam depois de reabrir a app. Agora a leitura é repetida sozinha.
- Quando o servidor recusa gravar um artigo, a app diz porquê. Guardar sem nome também avisa.
- Nos três pontos de cada artigo há "Mover para outro espaço", com escolha de quantas unidades.
- Compras: "Guardar em casa" passa todos os comprados para um espaço de uma vez.
- As regras e a estrutura dos dados no Firebase não mudaram.

## 1.17 — mover artigos com botão à vista
- Por baixo de "Ler código" e "Dizer" há "Mover artigos para outro espaço": escolhe-se o destino e um, vários ou todos os artigos.
- A opção nos três pontos do artigo continua, para mover só parte das unidades.
