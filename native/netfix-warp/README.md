# Движок Cloudflare для NetFix Mobile

Собран из [usque-app](https://github.com/GeorgeXie2333/usque-app) 0.4.0, коммит `f0358c5638929e7ad76565fcbdf3a38270498bda`. Авторы: Diniboy1123 и GeorgeXie2333, лицензия MIT, текст в `LICENSE-usque-app.md`.

- `src/lib.rs`: обёртка NetFix. Создаёт и обновляет профиль, запускает и останавливает соединение.
- `usque-app.patch`: изменения в usque-app. OpenVPN заменён заглушкой, из файла убраны пути сборки.
- `build.sh`: сборка в Git Bash на Windows.

## Сборка

Нужны Rust 1.99.1, Android NDK 30.0.14904198 и CMake 3.22.1.

1. Скачайте usque-app и перейдите на указанный коммит.
2. В его папке выполните `git apply <путь к NetFix>/native/netfix-warp/usque-app.patch`.
3. Скопируйте `Cargo.toml` и `src` отсюда в `crates/netfix-warp`.
4. Запустите `ANDROID_HOME=<Android SDK> build.sh <папка usque-app> aarch64`, затем так же `armv7`.
5. Положите `libnetfix_warp.so` в `app/src/main/jniLibsRust/arm64-v8a` и `armeabi-v7a`.

Лицензии библиотек движка: `app/src/main/assets/third_party_warp.txt`.
