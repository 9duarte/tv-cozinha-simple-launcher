# Tv Cozinha

Menu simples para uma Android TV, pensado para pessoas com pouca experiência com tecnologia.
Ao ligar a TV aparecem dois quadrados grandes, com letras grandes e números:

| Tecla | Quadrado | Abre |
|-------|----------|------|
| **1** | CÂMARA | Xiaomi Home (vê a câmara em direto) |
| **2** | TELEVISÃO | Vodafone TV |

Também se pode navegar com as **setas** e carregar em **OK**.

## Capturas de ecrã

**Menu principal**

![Menu principal com os quadrados da câmara e da televisão](docs/menu.png)

**Todas as aplicações** (tecla `0`)

![Lista com todas as aplicações instaladas](docs/todas-as-apps.png)

## Funcionalidades

- **Ecrã inicial próprio:** a app substitui o ecrã inicial da TV. O botão da casa, dentro de uma app, volta ao menu (ou à lista de apps, se foi de lá que a app foi aberta).
- **Ícones reais:** os ícones e o nome das apps são lidos das apps instaladas.
- **Teclas limitadas:** no menu só funcionam setas, OK, `0`, `1`, `2` e ligar/desligar. As restantes teclas do comando são ignoradas.
- **Lista de todas as apps:** a tecla `0` abre uma grelha com todas as apps instaladas e um botão para as Definições. O botão "Voltar ao menu", a tecla `0` ou o Voltar do comando regressam ao menu.
- **Câmara direta:** um serviço de acessibilidade, restrito à Xiaomi Home, escolhe sozinho o primeiro dispositivo para não aparecer o ecrã de seleção.
- **Volume automático:** a câmara abre com o volume a 0 (sem mute) e a Vodafone com o volume a 23.

## Requisitos

- Android TV com Android 9 (API 28) ou superior. Testado numa UD Smart TV com Android TV 14.
- Xiaomi Home para TV e Vodafone TV instaladas.
- Android Studio e `adb` no computador, com a depuração sem fios ativa na TV.

## Instalar

1. Compila e instala a app (Android Studio ou `./gradlew :app:installDebug`).
2. Liga à TV: `adb connect IP_DA_TV:PORTA`.
3. Define a app como ecrã inicial. O Android TV da Google tem prioridade sobre apps normais, por isso é preciso desativar o launcher original e o assistente de configuração, que também se declara como ecrã inicial:

   ```
   adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
   adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
   adb shell cmd package set-home-activity com.example.tvcozinha/.MainActivity
   ```

4. Ativa o serviço de acessibilidade que abre a câmara sozinho:

   ```
   adb shell settings put secure enabled_accessibility_services com.example.tvcozinha/com.example.tvcozinha.XiaomiAutoOpenService
   adb shell settings put secure accessibility_enabled 1
   ```

5. Opcional: desliga o protetor de ecrã.

   ```
   adb shell settings put secure screensaver_enabled 0
   ```

Os nomes dos pacotes do launcher e do assistente de configuração (`com.google.android.apps.tv.launcherx`, `com.google.android.tungsten.setupwraith`) podem variar de TV para TV. Confirma com `adb shell pm query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME`.

## Reverter

```
adb shell pm enable com.google.android.apps.tv.launcherx
adb shell pm enable com.google.android.tungsten.setupwraith
adb shell settings delete secure enabled_accessibility_services
adb shell settings put secure accessibility_enabled 0
adb shell settings put secure screensaver_enabled 1
```

Desinstalar a app também remove o serviço de acessibilidade. Um reset de fábrica repõe tudo.

## Personalizar

Tudo está em [`MainActivity.kt`](app/src/main/java/com/example/tvcozinha/MainActivity.kt):

- **Apps:** `CAMERA_SPEC` e `TV_SPEC` indicam o pacote e palavras do nome com que cada app é encontrada.
- **Volumes:** `CAMERA_VOLUME` e `TV_VOLUME`.
- **Teclas permitidas:** `MENU_ALLOWED_KEYS`.
- **Cores e textos:** nos composables `AppTile` e `MenuScreen`.

O comportamento do serviço de acessibilidade está em [`XiaomiAutoOpenService.kt`](app/src/main/java/com/example/tvcozinha/XiaomiAutoOpenService.kt) e a sua configuração em [`xiaomi_auto_open_service.xml`](app/src/main/res/xml/xiaomi_auto_open_service.xml).

## Limitações

- O botão da casa não pode ser detetado quando já se está no ecrã da lista de apps, por isso existe o botão "Voltar ao menu".
- Teclas que o sistema trata antes de chegarem à app (por exemplo, botões de atalho para serviços de streaming) podem não ser bloqueáveis.
- O serviço de acessibilidade depende do layout da Xiaomi Home. Uma atualização dessa app pode fazer com que volte a aparecer o ecrã de seleção do dispositivo.
- Desativar o launcher da Google remove os recomendados e a página inicial normais da TV.

## Tecnologias

Kotlin, Jetpack Compose e Compose para TV (`androidx.tv`).
