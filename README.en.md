# Zhi Yu Xue Android

Native Android client. The web version lives in a separate repository: [NEU-zhiyuxue/blog](https://github.com/NEU-zhiyuxue/blog).

Live site: https://zhangjingliang.com

English | [中文](./README.md)

## Tools and environment

| Item | Version |
| --- | --- |
| OS | Windows 10 (build 10.0.26200) |
| Tools | Android Studio; command-line builds use the Gradle Wrapper |
| JDK | Microsoft OpenJDK 21.0.12 |
| Android Gradle Plugin | 8.7.3 |
| Gradle Wrapper | 8.9 |
| Kotlin | 2.0.21 |
| Compose BOM | 2024.10.01 |
| compileSdk / targetSdk | 36 |
| minSdk | 26 |
| App version | 2.5.26 (versionCode 35) |

Stack: Kotlin, Jetpack Compose, MVVM, Room, Retrofit.

Do not commit `local.properties`. See `local.properties.example`.

## Build

```bat
set JAVA_HOME=C:\Program Files\Microsoft\jdk-21.0.12.101-hotspot
gradlew.bat :app:assembleServerDebug
```

Use `localDebug` for a local backend at `http://10.0.2.2:8090`. The server flavor defaults to `https://zhangjingliang.com`.

## License

[MIT](./LICENSE)
