# Nothing Launcher

Launcher Android de tela única: sem ícones, sem widgets, sem páginas. Fundo sólido,
o relógio em cima, uma lista de favoritos embaixo. E uma tela à parte com os apps
abertos no sistema, só em texto.

Roda em Android 8.0 ou superior.

---

## Alpha. Leia isto antes de instalar

Isto é software de uso pessoal, em construção. Não está na Play Store e não tem
versão assinada.

O que isso significa na prática:

- **Foi testado em um aparelho só** — um Samsung com Android 13. Não há teste em
  outras marcas nem em outras versões do Android.
- **A tela de apps recentes depende do Shizuku** e de um comando de shell
  (`dumpsys`) cujo formato de saída não é uma API estável. Ela pode deixar de
  funcionar numa atualização de ROM. Não quebrou ainda, mas é o ponto mais frágil
  do app.
- **O Shizuku morre a cada reinício do aparelho** e precisa ser ligado de novo
  por ADB. Sem ele, a tela de recentes mostra um aviso e as outras duas telas
  funcionam normal.
- **Não há teste automático de interface.** São 34 testes de lógica pura (parser
  da lista, ranqueamento, guarda do "não se mate", política do arrasto lateral).
  O resto — o visual, os gestos — foi verificado à mão em um aparelho, e é o que
  pode surprising te.

Se você perde o aparelho de vez por usar isso como launcher principal, não
instale ainda.

---

## Telas

**Inicial** — o relógio, a data e os favoritos.

![Tela inicial](images/homescreen11.png)

**Busca** — o app que melhor responde ao texto, logo acima do teclado, e quantos
outros ficaram de fora. O ranqueamento aceita o nome pela metade: `gmb` acha
*Gaming Hub*, `tk` acha TikTok.

![Busca](images/searchScreen11.png)

**Apps recentes** — os apps abertos no sistema, em texto. Cada linha sai de dois
jeitos: pelo X, ou arrastando o dedo para o lado em cima dela.

![Apps recentes](images/activitScreen11.png)

### A posição da lista

A lista de favoritos fica na lateral da mão dominante, à esquerda ou à direita —
ou no meio da tela, para quem usa as duas mãos. Trocar é em *Configurações →
Posição da lista*.

O tamanho do texto tem cinco degraus, de *Mínimo* a *Muito grande*, em
*Configurações → Tamanho da fonte*. Ele muda o relógio, a data e os nomes da
lista; quantos favoritos cabem na tela é recalculado junto.

### As cores

São 11 combinações de fundo e texto, definidas em [`colors.md`](colors.md) e
[`searchScreen.md`](searchScreen.md). Trocar de cor é em *Configurações → Cor de
fundo*. O fundo da tela **é** a cor escolhida — não existe wallpaper.

As oito telas abaixo foram tiradas no aparelho de verdade. Uma ressalva: a combo
**11 (Preto OLED) só é preta à noite**. De dia o app troca o OLED por off-white
porque preto sob luz do sol é desconfortável — e de dia ela fica idêntica à 10.
Por isso as fotos da 11 são noturnas, e as da 10 são diurnas.

| Cor | Inicial | Busca | Recentes |
|---|---|---|---|
| 1. Creme + Marrom | [inicial](images/homescreen1.png) | [busca](images/searchScreen1.png) | [recentes](images/activitScreen1.png) |
| 2. Bege + Marrom escuro | [inicial](images/homescreen2.png) | [busca](images/searchScreen2.png) | [recentes](images/activitScreen2.png) |
| 3. Cinza claro + Grafite | [inicial](images/homescreen3.png) | [busca](images/searchScreen3.png) | [recentes](images/activitScreen3.png) |
| 4. Aço + Grafite frio | [inicial](images/homescreen4.png) | [busca](images/searchScreen4.png) | [recentes](images/activitScreen4.png) |
| 6. Areia + Marrom | [inicial](images/homescreen6.png) | [busca](images/searchScreen6.png) | [recentes](images/activitScreen6.png) |
| 9. Azul céu + Azul petróleo | [inicial](images/homescreen9.png) | [busca](images/searchScreen9.png) | [recentes](images/activitScreen9.png) |
| 10. Off-white + Preto suave | [inicial](images/homescreen10.png) | [busca](images/searchScreen10.png) | [recentes](images/activitScreen10.png) |
| 11. Preto OLED (padrão) | [inicial](images/homescreen11.png) | [busca](images/searchScreen11.png) | [recentes](images/activitScreen11.png) |

As prints se tiram de novo com `./shots.sh`, e `conferir_cores.py` mede a cor de
cada arquivo e compara com a paleta — um print de cor errada passaria batido.

---

## Para rodar

### O que precisa

| Item | Versão |
|---|---|
| JDK | 17 ou superior (o build foi feito com 27) |
| Android SDK | platform **android-37** e build-tools compatível |
| Gradle | 9.8 ou superior — o plugin do Android usado aqui é o **9.4.1** |

O **Android Studio** já vem com JDK, Gradle e SDK Manager, então se você o tem
instalado ele é o caminho mais curto: abra a pasta do projeto e espere o sync.

Pelo terminal, o passo que assombra é o Gradle. **O repositório não tem o
`gradlew`** — a pasta `gradle/wrapper/` tem só o `gradle-wrapper.properties`, sem
o `gradlew` nem o `gradle-wrapper.jar` que fariam o build se instalar sozinho.
Ou seja: o Gradle 9.8+ precisa estar no `PATH` da sua máquina.

| Sistema | Como ficar com o Gradle |
|---|---|
| Linux | `sdk install gradle 9.8.1` (SDKMAN) ou o pacote da sua distro |
| macOS | `brew install gradle`, ou o `.zip` de [gradle.org](https://gradle.org/install/) |
| Windows | o `.zip` de [gradle.org](https://gradle.org/install/), descompactado, com a pasta `bin` dentro no `PATH` |

Confira com `gradle --version`.

### Compilar

No Linux e no macOS:

```bash
cd ~/Projects/launcher
gradle assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

No Windows, no Prompt de comando (o `~` não existe lá — use o caminho inteiro):

```bat
cd C:\Users\voce\Projetos\launcher
gradle assembleDebug
```

### Onde o Android SDK está

O Gradle procura o SDK em três lugares, nessa ordem: a propriedade `sdk.dir` do
`local.properties`, a variável `ANDROID_HOME` e o caminho padrão da plataforma.
Qualquer um dos dois primeiros resolve, e eles servem para qualquer sistema
operacional.

**Jeito 1 — variável de ambiente** (vale para os três, e é o que o Android Studio
e qualquer CI usam):

```bash
export ANDROID_HOME=/caminho/do/seu/Android/Sdk   # Linux e macOS
setx ANDROID_HOME "C:\Users\voce\AppData\Local\Android\Sdk"   # Windows, no PowerShell
```

**Jeito 2 — arquivo `local.properties`** na raiz do projeto. Ele é específico da
sua máquina e está no `.gitignore` de propósito:

```properties
# Linux
sdk.dir=/home/voce/Android/Sdk

# macOS
sdk.dir=/Users/voce/Library/Android/sdk

# Windows
sdk.dir=C\:\\Users\\voce\\AppData\\Local\\Android\\Sdk
```

No Windows as barras precisam de escape porque o `:` do `C:` seria lido como
separador de propriedade. A forma que quase nunca erra é usar barra normal:

```properties
sdk.dir=C:/Users/voce/AppData/Local/Android/Sdk
```

### Instalar

Pelo terminal, com o aparelho em modo USB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Definir como launcher padrão

Pelo terminal:

```bash
adb shell cmd package set-home-activity com.minimal.launcher/.HomeActivity
```

Ou pelo aparelho: **Configurações → Apps → Apps padrão → App de início →
Nothing Launcher**.

---

## Shizuku: obrigatório para a tela de apps recentes

Um app comum não consegue ver os apps abertos no sistema. Android não dá essa
informação — nem para o launcher anterior, nem para o seu. O Shizuku empresta os
privilégios de shell do sistema para o app, e é com ele que a lista é montada.

**Sem Shizuku, nada quebra**: a tela inicial, a busca e as configurações funcionam
igual. A tela de recentes mostra um aviso explicando o que falta.

Como instalar:

1. Baixe o [Shizuku](https://github.com/RikkaApps/Shizuku/releases) (arquivo
   `.apk`) e instale.
2. **Ative a depuração por USB** (ou depuração sem fio, em *Opções do
   desenvolvedor*).
3. Ligue o Shizuku por ADB — o script [`shizuku.sh`](shizuku.sh) faz isso:

   ```bash
   ./shizuku.sh            # o aparelho USB conectado
   ./shizuku.sh SERIAL     # com mais de um aparelho
   ```

   O script acha o Shizuku instalado, sobe o servidor e confere que ele ficou
   no ar. Em Windows, rode no WSL ou no Git Bash.
4. Abra o Shizuku, autorize o Nothing Launcher, e volte ao launcher.

O caminho do script é o do Shizuku 13, em que o servidor é o binário do próprio
app (`libshizuku.so`), e não o `start.sh` do app de ferramentas — que saiu de
circulação. O script ainda funciona se o aparelho tiver as libs nativas guardadas
dentro do APK em vez de extraídas: nesse caso ele tira o binário de lá e manda
para o aparelho.

**Depois de reiniciar o aparelho, repita o passo 3.** O Shizuku não sobrevive ao
boot — e o Samsung reinicia o aparelho sozinho, uma vez por mês, quando instala
a atualização de segurança. É o mesmo script, rodando de novo.

---

## Cópia de segurança

As configurações moram num arquivo só, dentro do app. Duas coisas as
protegem:

- **Exportar** — *Configurações → Exportar configurações* grava uma cópia num
  arquivo que você escolhe (Drive, Downloads, onde for). O arquivo é texto
  simples, e serve para levar as configurações para outro aparelho.
- **Importar** — *Configurações → Importar configurações* troca as
  configurações atuais pelas do arquivo.

Dentro do app, as preferências são copiadas para um espelho a cada mudança. Se o
arquivo de preferências aparecer vazio numa largada — o caso de um aparelho que
volta de alguma limpeza — o espelho devolve tudo sozinho.

Uma linha de log por largada, em `logcat -s LAUNCHER`, registra o número do
usuário e as preferências lidas. O número do usuário importa: cada perfil do
aparelho tem as suas preferências, e uma tela "virgem" de manhã pode ser a de
outro perfil.

---

## Gestos

| Gesto | Resultado |
|---|---|
| Tocar no nome | Abre o app |
| Toque longo no nome | Favoritar, informações do app, desinstalar |
| Toque longo na área vazia | Abre a busca |
| Toque longo no relógio ou na data | Abre as configurações |
| Arrastar para cima | Abre a busca |
| Arrastar para o lado | Abre a tela de apps recentes |
| Arrastar para baixo | Fecha a tela de busca e a de recentes |
| Arrastar para o lado, na tela de recentes | Fecha a tela, se o dedo começou fora dos apps |
| Arrastar para o lado, em cima de um app | Tira aquele app da lista |

O arrasto lateral vale **em qualquer lugar da tela e para os dois lados** — ele é
ambidestro e não depende da mão configurada. Precisa percorrer 8% da largura da
tela, o que dá um arrasto curto de polegar.

Na tela de apps recentes o mesmo arrasto significa duas coisas, e quem decide é
só **de onde o dedo partiu**: em cima de uma linha ele apaga aquele app, e fora
das linhas ele fecha a tela. Fora das linhas é o vazio que sobra acima da lista
(ela cresce de baixo para cima), as margens laterais e a faixa do rodapé. Com a
lista cheia em cima da tela, sobra o **botão voltar do sistema**, que fecha igual
e ainda sai deslizando pelo lado em que a tela entrou.

O X e o arrasto fazem a mesma coisa e existem os dois de propósito: o X é o alvo
que o dedo acha sem olhar, e o arrasto é o gesto curto para quem já sabe que a
linha está ali. O arrasto apaga a partir de um terço da largura da linha, bem
menos que a metade que seria o padrão — apagar é uma ação de leitura, a pessoa
já decidiu e o dedo só confirma.

A tela de apps recentes entra deslizando pelo lado **oposto** ao do dedo e sai
indo **com** ele, em 200ms — o suficiente para o olho acompanhar sem virar espera.

Ele não dispara em arrasto vertical, que é de quem rola a lista ou puxa a busca
para cima. A trava de eixo existe para isso.

---

## O que ele pede ao sistema

Três permissões, todas no manifesto e nenhuma com diálogo:

| Permissão | Para quê |
|---|---|
| `QUERY_ALL_PACKAGES` | Ler a lista de apps instalados, para a busca e os favoritos |
| `moe.shizuku.manager.permission.API_V23` | Poder pedir autorização ao Shizuku |
| `SET_WALLPAPER` | Pintar o wallpaper do aparelho, se a pessoa ligar o item das configurações |

Não pede acesso a notificações, não usa serviço de acessibilidade, não usa
serviço em segundo plano e não faz rede. Nada disso existe no app.

O launcher apenas esconde as barras do sistema e deixa você puxá-las quando
quiser; as notificações continuam funcionando como sempre.

### O wallpaper na cor do app

Em *Configurações → Fundo do sistema na cor do app*. Ligado, o app pinta o
wallpaper do aparelho com a cor atual da tela, e ele acompanha as trocas de cor.
Desligado, ele para de mexer.

Isso não é vaidade: resolve os vãos que **não são do app**. O bloqueio, a janela
de recents do sistema e a transição entre apps são telas do sistema, e nenhum app
de terceiro pode tomá-las — o bloqueio exige permissão restrita e o recents mora
dentro do SystemUI. São exatamente os lugares onde a imagem do aparelho aparecia
atravessando o launcher. Trocar o wallpaper é a única alavanca que o app tem
sobre eles: não conserta o desenho, conserta o que aparece quando o desenho não
chega.

O item vem desligado. O Android pode pedir confirmação ao trocar o wallpaper — **no
aparelho testado o launcher é dispensado do diálogo** e a troca é imediata.

---

## O que ele ainda não faz

- **Não substitui a tela de recents do Android.** A tela de recents mora dentro do
  SystemUI e não tem API pública para um app de terceiros substituir. Esta é uma
  tela à parte.
- **Não tem ícone, miniatura, imagem nem animação de transição.** Por projeto.
- **Não sabe de app aberto por notificação ou link** — a lista é a de apps com tela
  aberta, não histórico de uso.
- **O gesto do sistema não é substituído.** Trocar o gesto oficial de recents por
  este é o próximo alvo, e ainda não foi feito.
- **Sem build assinado.** `assembleRelease` precisa de uma chave que não está no
  repositório.

---

## Estrutura

```
app/src/main/java/com/minimal/launcher/
├── HomeActivity.java        tela inicial: relógio + favoritos
├── SearchActivity.java      busca
├── EdgeGestureLayout.java   resolve o conflito entre gesto e rolagem
├── ThemeHelper.java         cores, inversão noturna, insets
├── ColorCombo.java          as 11 combinações de cor
├── FontCombo.java           as 8 combinações de fonte
├── Prefs.java               preferências
├── apps/                    lista de apps, favoritos, busca
├── recents/                 tela de apps recentes (lista real, via Shizuku)
└── settings/                configurações
```

O porquê de cada decisão está em
[`docs/superpowers/specs/`](docs/superpowers/specs/). As notas técnicas de cada
armadilha encontrada estão em [`docs/notas-tecnicas.md`](docs/notas-tecnicas.md).

## Testes

```bash
gradle :app:testDebugUnitTest    # 34 testes de lógica pura
gradle :app:lintDebug            # análise estática
```

Os testes cobrem o parser da lista de apps abertos, a regra de dispensa por
instante, a guarda que impede o app de se encerrar e a política do arrasto
lateral — incluindo quem fica com o gesto quando ele nasce em cima de um app. Não
cobrem interface.