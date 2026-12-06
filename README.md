# NTM Cyberpunk (аддон к HBM NTM, MC 1.7.10)

Система киберимплантов по мотивам Cyberpunk 2077: оптика Kiroshi,
Sandevistan Militech, человечность и киберпсихоз.

## Сборка (на ПК, ~20 минут один раз)

1. Установи JDK 8 (например Temurin 8) и IntelliJ IDEA (Community хватит).
2. Открой папку проекта как Gradle-проект (File -> Open -> выбрать папку).
3. В терминале IDEA:
     gradlew.bat setupDecompWorkspace   (первая сборка — долго, скачает Gradle и Minecraft)
     gradlew.bat genIntellijRuns
     gradlew.bat build
4. Готовый мод: build/libs/NTMCyberpunk-0.1.0.jar
   Кинь в mods вместе с HBM NTM (для 1.7.10) и Forge 10.13.4.1614.

## Разделение работы

- for-you-artist/  — папка художника (иконки, макеты GUI, модели)
- src/main/java    — код

    gradlew.bat уже лежит в проекте и при первом запуске сам скачает
    Gradle 6.9.4 в папку .gradle-local. Отдельно Gradle ставить НЕ нужно.
    Нужны только JDK 8 и интернет.

    ## ЗАПАСНОЙ ВАРИАНТ (если gradlew.bat ругается на версию Gradle)

    Открой gradle/wrapper/gradle-wrapper.properties и замени 6.9.4 на 4.10.3,
    затем удали папку %USERPROFILE%\.gradle\wrapper\dists и запусти снова.
    Или скачай Gradle вручную с gradle.org/releases и запускай:
    C:\путь\к\gradle\bin\gradle.bat build
