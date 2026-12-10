# AnchorOS iOS 手机端 App 构建与使用指南

AnchorOS 手机端采用 **Capacitor 9（Swift Package Manager 原生壳）+ Vue 3 移动端深度适配**，直接复用 100% 全功能后端与前端能力，并针对 iPhone 进行了专属原生增强：

- **原生 iOS Xcode 工程**：位于 `frontend/ios/App/App.xcodeproj`（Bundle ID：`com.anchoros.app`）。
- **原生体验增强**：
  - 自动适配 iPhone 灵动岛 / 刘海屏顶部安全区（`safe-area-inset-top`）与底部 Home 指示条安全区（`safe-area-inset-bottom`）；
  - 集成 `@capacitor/haptics`（底部 Tab 切换轻触感震动）、`@capacitor/status-bar`（随浅色/深色主题自动切换状态栏文字颜色）、`@capacitor/keyboard`（键盘弹出平滑适配）与 `@capacitor/app`（切回前台自动刷新今日简报）；
  - 已在 `capacitor.config.json` 启用 `CapacitorHttp` 原生网络栈，并在 `Info.plist` 配置局域网访问、相机与相册权限，支持自托管 HTTP 局域网后端与照片上传。
- **App 内动态切换后端地址**：首次在 iPhone 打开 App 会自动弹出「后端服务器地址配置」（也可随时在 **我的 → 🌐 后端服务器地址** 修改并点击「测试连接」）。

---

## 方式一：在 Mac 上用 Xcode 直接安装到你的 iPhone（推荐）

无需付费苹果开发者账号，普通免费 Apple ID 即可在自己的 iPhone 上真机安装运行：

1. **安装依赖并同步最新前端代码到 iOS 工程**
   ```bash
   cd frontend
   npm install
   npm run ios:build
   ```
2. **用 Xcode 打开原生 iOS 工程**
   ```bash
   npm run ios:open
   # 或直接双击打开 frontend/ios/App/App.xcodeproj
   ```
3. **配置个人签名并运行**
   - 在 Xcode 左侧选中 `App` → `Signing & Capabilities`；
   - 勾选 `Automatically manage signing`，在 `Team` 选择你的 Apple ID（若提示 Bundle ID 冲突，可将 `com.anchoros.app` 改为如 `com.yourname.anchoros`）；
   - USB 连接 iPhone，顶部设备选择你的真机，点击 **Run (⌘R)** 即可安装；
   - 首次打开若 iPhone 提示「不受信任的开发者」，前往 iPhone **设置 → 通用 → VPN 与设备管理** 信任即可。

---

## 方式二：没有 Mac？使用 GitHub Actions 云端自动构建 `.ipa`

仓库已内置 macOS 云端构建工作流 [`.github/workflows/ios-build.yml`](../.github/workflows/ios-build.yml)：

1. 打开 GitHub 仓库的 **Actions** 页面，选择 **Build iOS App (IPA)**；
2. 点击 **Run workflow**（可选填默认后端地址 `api_base_url`，留空也可在 App 内随时填写）；
3. 等待约 3~5 分钟构建完成后，在 Artifacts 区域下载 `AnchorOS-iOS-unsigned-ipa`；
4. 使用 **Sideloadly** / **AltStore**（支持 Windows & Mac）或 **TrollStore** 将 `.ipa` 签名并安装到 iPhone。

---

## 方式三：零安装轻体验（iPhone Safari PWA）

如暂不打包原生 App，也可以直接用 iPhone Safari 打开部署好的 Web 地址，点击底部「分享 → 添加到主屏幕」，即可全屏无地址栏运行。

---

## 手机端连接后端服务器说明

1. **局域网同步（电脑跑后端 + 手机连同一 Wi-Fi）**
   - 启动 Spring Boot 后端（默认监听 `0.0.0.0:8080`）：
     ```bash
     cd backend && mvn spring-boot:run
     ```
   - 查看电脑局域网 IP（例如 `192.168.1.100`）；
   - 打开 iPhone 上的 AnchorOS App → 输入 `http://192.168.1.100:8080` → 点击「测试连接」→「保存并重新加载」。
2. **外网随时随地同步（云服务器 / Tailscale / Cloudflare Tunnel）**
   - 建议线上开启强认证环境变量：`ANCHOROS_AUTH_REQUIRED=true` 与自定义 `ANCHOROS_JWT_SECRET`；
   - 在 App 中填入你的 HTTPS 域名（如 `https://anchor.yourdomain.com`）即可安全多端同步。
