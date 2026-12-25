# Zhi Yu Xue Android

Android client for Zhi Yu Xue. The website is maintained at [NEU-zhiyuxue/zhiyuxue-blog](https://github.com/NEU-zhiyuxue/zhiyuxue-blog). Live site: <https://zhangjingliang.com>

[中文](./README.md)

The bottom tabs are Home, Schedule, Mail, and Me. Public notes can be read without an account. Mail, statistics, and focus history require login. The timetable is loaded after signing in through the campus WebVPN inside the app.

## Screenshots

These screenshots are from the installed Android client.

### Home

![Home](./docs/images/home.png)

### Knowledge base

![Knowledge base](./docs/images/knowledge-base.png)

### Document

![Document](./docs/images/document.png)

### Search

![Search](./docs/images/search.png)

### Todos

![Todos](./docs/images/todos.png)

### Timetable

![Timetable](./docs/images/timetable.png)

### Timer

![Timer](./docs/images/timer.png)

### Focus stats

![Focus stats](./docs/images/focus-stats.png)

### Inbox

![Inbox](./docs/images/mail.png)

### Compose mail

![Compose mail](./docs/images/mail-compose.png)

## Requirements

- Windows
- Android Studio, or the Gradle Wrapper in this repository
- Microsoft OpenJDK 21
- Android Gradle Plugin 8.7.3, Gradle 8.9
- Kotlin 2.0.21 and Jetpack Compose
- compileSdk / targetSdk 36, minSdk 26
- Current version 2.5.26

## Build

```bat
set JAVA_HOME=C:\Program Files\Microsoft\jdk-21.0.12.101-hotspot
gradlew.bat :app:assembleServerDebug
```

The `serverDebug` build talks to `https://zhangjingliang.com`. Use `localDebug` for a local backend; the emulator address is `http://10.0.2.2:8090`.

The debug APK is written to:

```text
app/build/outputs/apk/server/debug/app-server-debug.apk
```

## Permissions

- Network: access the site API
- Notifications, exact alarms, foreground service, and wake lock: focus timer and todo reminders
- Overlay: show the countdown above other apps in landscape, after the user grants the permission

The timer service and reminder receiver are not exported. Login tokens and campus cookies stay on the device. System backup is disabled.

## License

[MIT](./LICENSE)
