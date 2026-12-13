# 大肥鱼快跑

> 电脑上的「校园跑」模拟器：高德地图选路线、按配速自动跑、实时定位，全部本地运行，**完全免费**。

![首页](screenshots/home.png)

## 功能

| 功能 | 说明 |
|---|---|
| 🐳 像素鲸鱼娘 | 首页 Canvas 逐帧动画，DeepSeek 蓝配色 |
| 🗺 高德地图 | 轨迹模式内嵌高德地图（Leaflet + 高德瓦片），点选路点生成路线 |
| 🛰 卫星模式 | 右上角「卫」一键切换卫星图 / 标准图 |
| 📍 实时定位 | 调用 Windows 定位服务，蓝点显示真实位置（拿不到时退回 IP 定位） |
| ⏱ 步频 / 配速 | 120～240 步/分，实时换算配速（X′XX″/公里） |
| 📈 配速变化 | 固定 / ±3% / ±5% / ±10%，模拟真实速度起伏 |
| 🌀 轨迹变换 | 关闭 / 轻微(±3m) / 明显(±10m)，每圈微旋转，轨迹不平铺 |
| 💙 赞赏 | 微信 / 支付宝扫码，金额自由；赞赏排行榜支持昵称与匿名 |
| 📮 邮箱绑定 / NFC / 反馈 | 本地存储，不上传服务器 |

![高德卫星图](screenshots/map-satellite.png)
![赞赏](screenshots/tip.png)
![排行榜](screenshots/leaderboard.png)

## 下载

到 [Releases](../../releases) 下载：

- `大肥鱼快跑-安装程序-vX.Y.Z.exe` —— 双击安装（当前用户，无需管理员）
- `大肥鱼快跑-便携版-vX.Y.Z.zip` —— 解压即用

> 首次运行 Windows 可能提示「未知发布者」，点「更多信息 → 仍要运行」即可（没有买代码签名证书）。

## 运行环境

- Windows 10 / 11 x64
- 系统自带 **WebView2 Runtime**（Win11 默认有；Win10 若缺会提示安装）

## 从源码构建

```powershell
# 1. 取 WebView2 托管库
Invoke-WebRequest https://www.nuget.org/api/v2/package/Microsoft.Web.WebView2/1.0.4314.35 -OutFile wv2.zip
Expand-Archive wv2.zip -DestinationPath wv2

# 2. 编译主程序
$csc = "C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
& $csc /target:winexe /platform:x64 /out:out\大肥鱼快跑.exe `
  /r:wv2\lib\net462\Microsoft.Web.WebView2.Core.dll `
  /r:wv2\lib\net462\Microsoft.Web.WebView2.WinForms.dll `
  /r:System.dll /r:System.Drawing.dll /r:System.Windows.Forms.dll `
  /win32icon:src\icon.ico src\Program.cs

# 3. 拷贝依赖 + 界面
copy wv2\lib\net462\*.dll out\
copy wv2\runtimes\win-x64\native\WebView2Loader.dll out\
copy src\index.html out\app\
copy src\qr-*.jpg out\app\
xcopy /E /I src\vendor out\app\vendor
```

安装程序：把 `out\` 打包成 `payload.zip`，用 `installer\Setup.cs` 以 `/resource:payload.zip,payload.zip` 编译即可。

## 目录结构

```
src/Program.cs        窗口宿主（WinForms + WebView2）
src/index.html        全部界面与业务逻辑（HTML/CSS/JS）
src/vendor/           Leaflet（本地引入，离线可用）
installer/Setup.cs    安装程序（解压 + 快捷方式 + 卸载项）
screenshots/          界面截图
.github/workflows/    自动打包并发布 Release
```

## 说明

- 本程序只做「路线 + 速度 + 定位展示」的本地模拟，**不会修改 Windows 系统定位**。
- 排行榜数据存在本机（localStorage），没有服务器，不做跨设备汇总。
- 赞赏完全自愿，不影响任何功能。

## License

MIT
