# API Chat（Android 客户端）

一个极简的 Android 聊天客户端，跑 OpenAI 兼容的 `/chat/completions` 流式接口。
个人自用，单页面，Key 存在本地。

## 功能

- 流式输出（打字机效果）
- 多轮上下文（存在内存里，App 关掉就清空）
- 设置页可改：baseUrl、模型名、API Key、系统提示词
- 停止生成、清空对话
- 深色 / 浅色跟随系统

## 编译

1. 用 Android Studio（Hedgehog 或更新版本）打开本目录。
2. 等 Gradle Sync 完成（首次会下载依赖，需联网）。
3. 菜单 `Build > Build Bundle(s) / APK(s) > Build APK(s)`。
4. 生成的 APK 在 `app/build/outputs/apk/debug/app-debug.apk`，传到手机安装即可。

命令行也可以：

```bash
./gradlew assembleDebug
```

> 注意：本仓库不含 `gradle-wrapper.jar`（二进制文件），首次用 Android Studio 打开时会自动生成；
> 若要用命令行构建，先在 Android Studio 里 Sync 一次，或执行 `gradle wrapper`。

## 配置说明

点右上角齿轮进入设置：

| 字段 | 说明 | 示例 |
| --- | --- | --- |
| Base URL | 服务根地址，不带 `/chat/completions` | `https://api.openai.com/v1` |
| 模型名 | 任意模型标识 | `gpt-4o-mini` |
| API Key | 明文存在 SharedPreferences | `sk-...` |
| 系统提示词 | 可留空 | `你是一个简洁的助手` |

程序会自动把 baseUrl 拼成 `{baseUrl}/chat/completions`，所以结尾带不带 `/` 都行。

### 换服务商

只要对方兼容 OpenAI 的请求/响应格式（`stream: true` 返回 `data: {...}` 的 SSE），
改成对应的 baseUrl 即可，例如：

- 自建 one-api / new-api 中转：`https://你的域名/v1`
- DeepSeek：`https://api.deepseek.com/v1`，模型 `deepseek-chat`
- 其他兼容网关同理

## 代码结构

```
app/src/main/java/com/example/apichat/
├── MainActivity.kt     入口，套 MaterialTheme
├── Config.kt           本地配置读写 + URL 拼接
├── ChatModels.kt       消息数据结构
├── ChatApi.kt          OkHttp + SSE 流式解析（callbackFlow）
├── ChatViewModel.kt    对话状态、发送/停止/清空
└── ui/ChatScreen.kt    全部界面（消息列表、气泡、输入框、设置弹窗）
```

## 已知取舍

- API Key 明文存储，未加密（个人自用，按需求简化）。
- 对话不持久化，进程被杀即丢失。
- 没有 Markdown 渲染，纯文本显示（模型返回的 `**加粗**` 会原样显示）。
- 没有 token 统计、没有模型列表拉取（手填模型名）。

需要加持久化、Markdown 渲染或多会话切换，说一声可以继续。

## 用 GitHub Actions 在云端构建（不需要电脑）

本工程已带 `.github/workflows/build.yml`，推到 GitHub 后自动编译出 APK。

1. 在 GitHub 新建一个空仓库（不要勾选自动加 README）。
2. 把本目录所有文件推到仓库的 `main` 分支：

   ```bash
   git init
   git add .
   git commit -m "init"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/<仓库名>.git
   git push -u origin main
   ```

3. 打开仓库页面 → `Actions` 标签 → 等 `Build APK` 跑完（首次约 3–5 分钟）。
4. 点进那次运行，在页面底部 `Artifacts` 里下载 `ApiChat-debug-apk`，
   是个 zip，解开就是 `app-debug.apk`，传到手机上安装即可。

也可以在 Actions 页面点 `Run workflow` 手动触发。

> 以后改了代码，push 一次就自动出新包。

**关于 gradlew**：仓库里没有 `gradle-wrapper.jar`（二进制文件不放进源码包），
workflow 用的是 `gradle/actions/setup-gradle` 提供的 gradle 命令，所以不需要 wrapper 也能构建。
如果你想在本地用命令行构建，先在 Android Studio 里 Sync 一次，wrapper jar 会自动生成。
