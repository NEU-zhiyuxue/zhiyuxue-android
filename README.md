# 志于学 Android

志于学的 Android 客户端。网页版见 [NEU-zhiyuxue/zhiyuxue-blog](https://github.com/NEU-zhiyuxue/zhiyuxue-blog)，线上站点：<https://zhangjingliang.com>

[English](./README.en.md)

底部导航为首页、日程、邮箱和我。未登录可以阅读公开文章；邮箱、统计和专注记录需要登录。课表通过应用内的学校 WebVPN 登录后读取。

## 界面

以下截图来自已安装的 Android 客户端。

### 首页

![首页](./docs/images/home.png)

### 知识库

![知识库目录](./docs/images/knowledge-base.png)

### 文档

![文档阅读](./docs/images/document.png)

### 搜索

![搜索](./docs/images/search.png)

### 待办

![待办](./docs/images/todos.png)

### 课表

![课表](./docs/images/timetable.png)

### 计时

![计时](./docs/images/timer.png)

### 专注统计

![专注统计](./docs/images/focus-stats.png)

### 收件箱

![收件箱](./docs/images/mail.png)

### 写邮件

![写邮件](./docs/images/mail-compose.png)

## 环境

- Windows
- Android Studio，或仓库内的 Gradle Wrapper
- Microsoft OpenJDK 21
- Android Gradle Plugin 8.7.3，Gradle 8.9
- Kotlin 2.0.21，Jetpack Compose
- compileSdk / targetSdk 36，minSdk 26
- 当前版本 2.5.26

## 编译

```bat
set JAVA_HOME=C:\Program Files\Microsoft\jdk-21.0.12.101-hotspot
gradlew.bat :app:assembleServerDebug
```

`serverDebug` 默认连接 `https://zhangjingliang.com`。本地后端使用 `localDebug`，模拟器地址为 `http://10.0.2.2:8090`。

调试包输出路径：

```text
app/build/outputs/apk/server/debug/app-server-debug.apk
```

## 权限

- 网络：访问站点接口
- 通知、精确闹钟、前台服务、唤醒锁：专注计时和待办提醒
- 悬浮窗：横屏时在其他应用上方显示倒计时，需用户另行授权

计时服务和提醒接收器不对外导出。登录令牌和教务 Cookie 仅保存在本机，应用关闭系统备份。

## 许可证

[MIT](./LICENSE)
