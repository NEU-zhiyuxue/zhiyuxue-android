# Zhi Yu Xue Android

This is the phone client for Zhi Yu Xue. The website is a separate repository: [NEU-zhiyuxue/zhiyuxue-blog](https://github.com/NEU-zhiyuxue/zhiyuxue-blog). The live site is [zhangjingliang.com](https://zhangjingliang.com).

The bottom tabs are Home, Schedule, Mail, and Me. Public notes are readable without an account. Mail, stats, and focus history need a login. The course timetable is read after signing in through the campus WebVPN inside the app.

English | [中文](./README.md)

## Environment

I built this on Windows 10 with Android Studio. Command-line builds use the Gradle Wrapper in the repo.

- Microsoft OpenJDK 21
- Android Gradle Plugin 8.7.3, Gradle 8.9
- Kotlin 2.0.21 and Compose
- compileSdk / targetSdk 36, minSdk 26
- Current version 2.5.26

Keep `local.properties` on your own machine. See `local.properties.example`.

## Build

```bat
set JAVA_HOME=C:\Program Files\Microsoft\jdk-21.0.12.101-hotspot
gradlew.bat :app:assembleServerDebug
```

The server flavor talks to `https://zhangjingliang.com`. Use `localDebug` when the backend is on the emulator host at `http://10.0.2.2:8090`.

## License

[MIT](./LICENSE)
