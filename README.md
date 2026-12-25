# 志于学 Android

原生 Android 客户端。网页版在单独仓库：[NEU-zhiyuxue/blog](https://github.com/NEU-zhiyuxue/blog)。

线上站点：https://zhangjingliang.com

## 开发工具与环境

本仓库按下面这套环境开发、编译：

| 项 | 版本 |
| --- | --- |
| 操作系统 | Windows 10（构建于 10.0.26200） |
| 开发工具 | Android Studio；命令行使用 Gradle Wrapper |
| JDK | Microsoft OpenJDK 21.0.12 |
| Android Gradle Plugin | 8.7.3 |
| Gradle Wrapper | 8.9 |
| Kotlin | 2.0.21 |
| Compose BOM | 2024.10.01 |
| compileSdk / targetSdk | 36 |
| minSdk | 26 |
| 应用版本 | 2.5.26（versionCode 35） |

语言与结构：Kotlin、Jetpack Compose、MVVM、Room、Retrofit。

`local.properties` 只保留本机 SDK 路径，不要提交。示例见 `local.properties.example`。

## 构建

```bat
set JAVA_HOME=C:\Program Files\Microsoft\jdk-21.0.12.101-hotspot
gradlew.bat :app:assembleServerDebug
```

本地后端调试用 `localDebug`，默认请求 `http://10.0.2.2:8090`。服务器版默认请求 `https://zhangjingliang.com`。

产物：`app/build/outputs/apk/server/debug/app-server-debug.apk`

## 功能

- 首页、知识库、文章阅读
- 日程待办与专注计时
- 登录后的邮箱、统计，以及专注记录同步
- 教务课表：在应用内打开学校 WebVPN 登录后读取

## 权限

| 权限 | 用途 |
| --- | --- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 访问博客接口与课表页面 |
| `POST_NOTIFICATIONS` | 计时结束、待办提醒 |
| `POST_PROMOTED_NOTIFICATIONS` | Android 16 实时通知 / 厂商胶囊 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | 专注计时在后台继续 |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | 计时结束与待办准点提醒 |
| `WAKE_LOCK` | 计时进行中保持进度更新 |
| `SYSTEM_ALERT_WINDOW` | 横屏时的计时悬浮窗，需用户另行授权 |

清单里的计时服务和提醒接收器均为 `exported=false`。登录令牌和教务 Cookie 只存在本机，应用关闭了备份（`allowBackup=false`）。正式环境默认禁止明文 HTTP。

## 许可证

[MIT](./LICENSE)
