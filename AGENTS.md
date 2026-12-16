# Mimo — памятка для агента

## Что в репозитории
- `app/` — Android-приложение Mimo (Kotlin, Jetpack Compose, Material 3 Expressive), `app.mimo.notes`.
- `docs/` — GitHub Pages: лендинг Mimo (`index.html`), страница Mimo Browser (`browser.html`), скриншоты, `docs/download/mimo-release.apk`.
- `promo/` — Remotion-проект ролика и готовые видео.
- `keys/` — ключ подписи `mimo-release.jks`, `keystore.properties`, `mimo-lineage.bin`. **Не коммитить, не выводить пароли и не удалять.**
- `local.properties`, `build/`, `.gradle/` — локальные, в git не входят.
- В репозитории нет git-хуков; сначала смотри `git status`, не добавляй в коммит посторонние изменения (`gradlew` может показывать смену filemode на Windows, `promo/remotion/.claude/skills` может быть удалён локально).

## Сборка и проверки на Windows
- JDK: `C:\Program Files\Android\Android Studio\jbr`; SDK: `C:\Users\dqoke\AppData\Local\Android\Sdk`.
  В новых терминалах `JAVA_HOME`/`ANDROID_HOME` уже заданы в пользовательских переменных.
- Путь проекта содержит кириллицу: AGP ругается на non-ASCII path. В `%USERPROFILE%\.gradle\gradle.properties` стоит `android.overridePathCheck=true` — с ним `assembleDebug`/`assembleRelease` работают из папки напрямую.
- **Юнит-тесты на Windows из кириллического пути не запускаются** (Gradle не может выполнить тестовые классы). Для тестов используй ASCII-букву диска:
  ```powershell
  subst M: "<путь к проекту>"
  Set-Location M:\
  .\gradlew.bat :app:testDebugUnitTest --console=plain
  subst M: /D
  ```
- Эмулятор: `emulator -avd Medium_Phone_API_37.0` (Android 17, API 37); `adb` — в `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`.
- Release-сборка в Gradle не подписана: `assembleRelease` даёт `app/build/outputs/apk/release/app-release-unsigned.apk`, подпись — только через `apksigner` (это делает CI, см. ниже).

## Автоматическая публикация релиза
Workflow: `.github/workflows/release.yml` («Release Mimo»), запускается на push в `main`, если изменён `app/build.gradle.kts` или сам workflow (плюс ручной `workflow_dispatch`).

Алгоритм CI:
1. Читает `versionName` и `versionCode` из `app/build.gradle.kts`.
2. Если GitHub Release с тегом `v<versionName>` уже существует — завершается без публикации.
3. Иначе: `:app:testDebugUnitTest` и `:app:assembleRelease`, подпись `apksigner` ключом из GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Сертификат должен совпадать с `CN=Mimo` (`SHA-256 41364615c862de419b59696b5fac3bdee4fc0b367234bb15e7e72e520e29a395`).
4. Создаёт GitHub Release с тегом `v<versionName>`, заголовком `Mimo <versionName>` и ассетом **`mimo-release.apk`**. Описание берётся из `release-notes.md` (если файл есть), иначе генерируется GitHub.
5. Копирует подписанный APK в `docs/download/mimo-release.apk` и коммитит в `main` («Publish Mimo <version> APK on the site»).

Встроенный апдейтер (`UpdateChecker.kt`) читает `releases/latest`, тег `vX.Y.Z`, ассет `mimo-release.apk` и `digest` SHA-256 — поэтому имя ассета и формат тега менять нельзя.

### Как выпустить новую версию
1. Убедись, что все изменения для релиза закоммичены и проходят тесты.
2. Запусти релизный скрипт (поднимает `versionCode`, меняет `versionName`, пишет `release-notes.md`, коммитит и пушит в `main`):
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts/release.ps1 -Version 1.14.1 -Notes @"
   ## Mimo 1.14.1
   - Что исправлено/добавлено (по-русски, списком).
   "@
   ```
   Либо `-NotesFile путь\к\notes.md`, либо `-NoPush` чтобы только создать коммит.
3. Дождись workflow и проверь:
   ```powershell
   & 'C:\Program Files\GitHub CLI\gh.exe' run list --repo dokmoshen/mimo --workflow "Release Mimo" --limit 3
   & 'C:\Program Files\GitHub CLI\gh.exe' run watch <run-id> --repo dokmoshen/mimo
   & 'C:\Program Files\GitHub CLI\gh.exe' release view v1.14.1 --repo dokmoshen/mimo
   ```
4. Не создавай теги вручную и не пушь в `main` коммиты с уже выпущенной версией без нужды: workflow может перезапуститься и опубликовать релиз, если тега ещё нет.

Описание релиза (`release-notes.md`) показывается пользователям в диалоге обновления приложения — пиши его по-русски, кратко и по делу.

## Прочее
- Git и GitHub CLI установлены: `C:\Program Files\Git\cmd\git.exe`, `C:\Program Files\GitHub CLI\gh.exe`; `gh` авторизован под `dokmoshen` (если в текущем процессе их нет в PATH — используй полные пути).
- Сеть приложения: только проверка обновлений и опциональный онлайн-ИИ по кнопке.
- Сайт (`docs/`) обновляется в том же `main`; workflow публикации APK трогает только `docs/download/mimo-release.apk`.
