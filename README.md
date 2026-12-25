# 志于学 Android

这是志于学的手机客户端。网页版不在这个仓库，在 [NEU-zhiyuxue/zhiyuxue-blog](https://github.com/NEU-zhiyuxue/zhiyuxue-blog)。线上站点是 [zhangjingliang.com](https://zhangjingliang.com)。

打开之后底下四栏：首页、日程、邮箱、我。没登录也能看公开文章；邮箱、统计和专注记录要登录。课表是在应用里打开学校的 WebVPN，登录后再读。

## 开发环境

我是在 Windows 10 上做的，编辑器用 Android Studio，命令行就跑仓库里的 Gradle Wrapper。

- JDK：Microsoft OpenJDK 21
- Android Gradle Plugin 8.7.3，Gradle 8.9
- Kotlin 2.0.21，Compose
- compileSdk / targetSdk 36，最低 Android 8.0
- 当前版本 2.5.26

`local.properties` 只写本机 SDK 路径，不要提交。格式看 `local.properties.example`。

## 编译

```bat
set JAVA_HOME=C:\Program Files\Microsoft\jdk-21.0.12.101-hotspot
gradlew.bat :app:assembleServerDebug
```

服务器版默认连 `https://zhangjingliang.com`。本地后端用 `localDebug`，模拟器地址是 `http://10.0.2.2:8090`。

装到手机上的包在 `app/build/outputs/apk/server/debug/app-server-debug.apk`。

## 权限

网络用来读站点。通知、精确闹钟、前台服务和唤醒锁是给专注计时、待办提醒用的。横屏时如果要在别的应用上面显示倒计时，还要另外打开悬浮窗权限。

计时服务和提醒接收器不对外导出。登录令牌和教务 Cookie 只留在这台手机上，应用也不做系统备份。

## 协议

[MIT](./LICENSE)
