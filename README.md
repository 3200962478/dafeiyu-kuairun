# 大肥鱼快跑

> 校园跑模拟器 · 电脑端（Windows）与安卓端双版本。高德地图选路线、按步频配速自动跑、实时定位，**完全免费**。

![首页](screenshots/home.png)

## 功能

| 功能 | 说明 |
|---|---|
| 🐳 像素鲸鱼娘 | DeepSeek 蓝配色，Canvas 逐帧动画 |
| 🗺 高德地图 | 轨迹模式内嵌高德地图（Leaflet + 高德瓦片），点选路点生成路线 |
| 🛰 卫星模式 | 右上角「卫」一键切换卫星图 / 标准图 |
| 📍 实时定位 | Windows 用系统定位服务，安卓用 GPS；拿不到时退回 IP 定位 |
| ⏱ 步频 / 配速 | 120～240 步/分，实时换算配速（X′XX″/公里） |
| 📈 配速变化 | 固定 / ±3% / ±5% / ±10%，模拟真实速度起伏 |
| 🌀 轨迹变换 | 关闭 / 轻微(±3m) / 明显(±10m)，每圈微旋转，轨迹不平铺 |
| 💙 赞赏 | 微信 / 支付宝扫码，金额自由；赞赏排行榜支持昵称与匿名 |
| 🆓 无账号 | 不用注册、不用绑定邮箱，打开就能跑 |

![高德卫星图](screenshots/map-satellite.png)
![赞赏](screenshots/tip.png)

## 在线版（iPhone / iPad 直接可用）

**https://3200962478.github.io/dafeiyu-kuairun/**

用 Safari 打开 → 点底部「分享」→「添加到主屏幕」，就会像 App 一样全屏运行（PWA，支持离线）。
安卓 Chrome / 微信浏览器也能直接打开。

> iOS 不允许网页修改系统定位，所以在线版只做「路线 + 配速 + 定位展示」的本地模拟；
> 想真正替换定位，只有越狱或系统级方案，App Store 也不会允许。

## 下载

到 [Releases](../../releases/latest) 下载最新版：

| 文件 | 平台 | 说明 |
|---|---|---|
| `dafeiyu-setup-v1.1.0.exe` | Windows | 双击安装，自动建快捷方式，控制面板可卸载 |
| `dafeiyu-portable-v1.1.0.zip` | Windows | 解压即用，不写注册表 |
| `dafeiyu-android-v1.1.0.apk` | Android 8.0+ | 手机直接安装（允许「未知来源」） |

> Windows 首次运行可能提示「未知发布者」，点「更多信息 → 仍要运行」（没有代码签名证书）。
> 安卓安装时如提示风险，选择「仍要安装」即可（个人签名包）。

## 运行环境

- Windows 10 / 11 x64，系统自带 WebView2 Runtime（Win11 默认有）
- Android 8.0 及以上

## 目录结构

```
src/Program.cs          Windows 宿主（WinForms + WebView2）
src/index.html          全部界面与业务逻辑（PC / 安卓共用同一套）
src/vendor/             Leaflet（本地引入，离线可用）
installer/Setup.cs      Windows 安装程序
android/                安卓壳（WebView 加载同一份 index.html）
docs/                   发布说明、CI 工作流模板
screenshots/            界面截图
```

## 从源码构建

**Windows**（需要 .NET Framework 4.8 的 csc）：

```powershell
Invoke-WebRequest https://www.nuget.org/api/v2/package/Microsoft.Web.WebView2/1.0.4314.35 -OutFile wv2.zip
Expand-Archive wv2.zip -DestinationPath wv2
$csc = "C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
& $csc /target:winexe /platform:x64 /out:out\大肥鱼快跑.exe `
  /r:wv2\lib\net462\Microsoft.Web.WebView2.Core.dll `
  /r:wv2\lib\net462\Microsoft.Web.WebView2.WinForms.dll `
  /r:System.dll /r:System.Drawing.dll /r:System.Windows.Forms.dll `
  /win32icon:src\icon.ico src\Program.cs
```

**安卓**：`android\build.ps1`（用 Android SDK 的 aapt2 + d8 + apksigner，把 `src\` 拷进 `assets\` 后打包）。

## CI

`docs/build-workflow.yml` 是 GitHub Actions 模板：复制到 `.github/workflows/build.yml` 后，
推送 `v*` 标签就会在 GitHub 的 Windows 机器上自动编译并发布 Release。
（用 API 推送这个文件需要 token 带 `workflow` 权限。）

## 说明

- 本程序只做「路线 + 速度 + 定位展示」的本地模拟，**不会修改系统定位**。
- 排行榜数据存在本机，没有服务器，不做跨设备汇总。
- 赞赏完全自愿，不影响任何功能。

## License

MIT