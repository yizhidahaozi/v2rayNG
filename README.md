# v2rayNG（My代理）

A V2Ray client for Android, support [Xray core](https://github.com/XTLS/Xray-core) and [v2fly core](https://github.com/v2fly/v2ray-core)

> **上游作者 / Upstream author**
> 本项目 Fork 自 [2dust/v2rayNG](https://github.com/2dust/v2rayNG)，原作者为 **2dust** 及其贡献者。
> 感谢上游项目及 Xray-core、v2fly、AndroidLibXrayLite 等开源项目。
> This project is a fork of [2dust/v2rayNG](https://github.com/2dust/v2rayNG); credit to the original author **2dust** and all contributors.

[![API](https://img.shields.io/badge/API-24%2B-yellow.svg?style=flat)](https://developer.android.com/about/versions/lollipop)
[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.4.0-blue.svg)](https://kotlinlang.org)
[![GitHub commit activity](https://img.shields.io/github/commit-activity/m/yizhidahaozi/v2rayNG)](https://github.com/yizhidahaozi/v2rayNG/commits/master)
[![GitHub Releases](https://img.shields.io/github/downloads/yizhidahaozi/v2rayNG/latest/total?logo=github)](https://github.com/yizhidahaozi/v2rayNG/releases)
[![Chat on Telegram](https://img.shields.io/badge/Chat%20on-Telegram-brightgreen.svg)](https://t.me/v2rayn)

---

## 本分支特性 / Fork Highlights

- **内置 vless Warp 订阅**：首次启动自动添加 `vless Warp（WireGuard）` 订阅，包含 50 条 Cloudflare WARP 节点，默认每 24 小时自动更新，节点显示为中文名「Warp 节点 1～50」。删除该订阅后不会自动恢复，也可以照常添加其他订阅。
  Built-in `vless Warp (WireGuard)` subscription added on first launch with 50 Cloudflare WARP nodes, auto-updated every 24 hours and displayed with localized names. Removing it will not re-add it.
- **应用内更新**：从 v2.4.7-17 起，点「立即更新」会在应用内直接下载并调起系统安装，不再跳转浏览器；自动探测直连与 `gh-proxy.com` 镜像速度，主线路失败自动切换重试；安装前校验包名、签名指纹与版本号。
- **独立包名与签名**：`com.myproxy.ang`（F-Droid 版 `com.myproxy.ang.fdroid`）与独立签名密钥，可与上游原版 `com.v2ray.ang` 同时安装、互不覆盖。
- **Android TV / 遥控器界面**：与手机共用同一个 APK，应用内自带遥控器界面。

## Download / 下载

本分支（My代理）的最新版本：

[https://github.com/yizhidahaozi/v2rayNG/releases](https://github.com/yizhidahaozi/v2rayNG/releases)

**手动下载 / 国内加速**：每个 Release 的说明里都有「国内加速下载」直链；也可以把任意资产直链前面加上
`https://gh-proxy.com/`，例如：

`https://gh-proxy.com/https://github.com/yizhidahaozi/v2rayNG/releases/download/<tag>/MyProxy_2.4.7_arm64-v8a.apk`

推荐 `arm64-v8a`（绝大多数现代手机）。

**安装包怎么选**（全部是 Android 安装包，电脑不能安装，电脑请用 [v2rayN](https://github.com/2dust/v2rayN)）：

| 文件名关键字 | 适用于 |
| --- | --- |
| `arm64-v8a` | 绝大多数安卓手机、Android TV 盒子（首选） |
| `armeabi-v7a` | 老旧 32 位安卓手机、老电视盒子 |
| `universal` | 不确定架构时的全架构通用包（体积较大） |
| `x86_64` / `x86` | 安卓模拟器、x86 平板/盒子、部分 Chromebook |
| 带 `-fdroid` 前缀 | F-Droid 分发版，包名不同可共存，普通用户不用选 |

> 没有单独的电视包：Android TV / 电视盒子装和手机同一个 APK（应用内自带遥控器界面）。源码 zip/tar.gz 仅供开发使用。

**包名与签名隔离**：本分支使用独立包名 `com.myproxy.ang`（F-Droid 版为 `com.myproxy.ang.fdroid`）与独立签名密钥，
可与上游原版 `com.v2ray.ang` 同时安装、互不覆盖，也不会被原版自动替换。升级时请始终安装本分支的签名包，
不要混用 CI 发布包与本地自编译包（两者密钥不同，需先卸载再切换）。

> [!TIP]
> v2rayNG is the mobile version. For the desktop version, please visit the v2rayN \
> v2rayNG 是手机版，电脑版请访问 v2rayN
>
> https://github.com/2dust/v2rayN

---

### Geoip and Geosite

- geoip.dat and geosite.dat files are in `Android/data/com.myproxy.ang/files/assets` (upstream uses `com.v2ray.ang`; path may differ on some Android device)
- download feature will get enhanced version in this [repo](https://github.com/Loyalsoldier/v2ray-rules-dat) (note: it needs a working proxy)
- latest official [domain list](https://github.com/Loyalsoldier/v2ray-rules-dat) and [ip list](https://github.com/Loyalsoldier/geoip) can be imported manually
- possible to use a third-party dat file in the same folder, like [h2y](https://guide.v2fly.org/routing/sitedata.html#%E5%A4%96%E7%BD%AE%E7%9A%84%E5%9F%9F%E5%90%8D%E6%96%87%E4%BB%B6)

More in our [wiki](https://github.com/2dust/v2rayNG/wiki)

### Geoip 与 Geosite

- geoip.dat 和 geosite.dat 文件位于 `Android/data/com.myproxy.ang/files/assets`（上游原版为 `com.v2ray.ang`，部分设备路径可能不同）
- 下载功能将获取该 [仓库](https://github.com/Loyalsoldier/v2ray-rules-dat) 中的增强版本（注意：此功能需要一个可用的代理）
- 最新官方 [域名列表](https://github.com/Loyalsoldier/v2ray-rules-dat) 和 [IP 列表](https://github.com/Loyalsoldier/geoip) 可手动导入
- 也可在同一文件夹中使用第三方 dat 文件，例如 [h2y](https://guide.v2fly.org/routing/sitedata.html#%E5%A4%96%E7%BD%AE%E7%9A%84%E5%9F%9F%E5%90%8D%E6%96%87%E4%BB%B6)

更多内容请见我们的 [wiki](https://github.com/2dust/v2rayNG/wiki)

---

## Development guide / 开发指南

### Note

- Android project under the V2rayNG folder can be compiled directly in Android Studio, or using the Gradle wrapper. But the v2ray core inside the aar is (probably) outdated.
- The aar can be compiled from the Golang project [AndroidLibV2rayLite](https://github.com/2dust/AndroidLibV2rayLite) or [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite). For a quick start, read the guides for [Go Mobile](https://github.com/golang/go/wiki/Mobile) and [Makefiles for Go Developers](https://tutorialedge.net/golang/makefiles-for-go-developers/).
- v2rayNG can run on Android Emulators. For WSA, VPN permission needs to be granted via `appops set [package name] ACTIVATE_VPN allow`.

### 提示

- V2rayNG 文件夹下的 Android 项目可直接在 Android Studio 中编译，或使用 Gradle wrapper 编译。但 aar 内置的 v2ray core（可能）已过时。
- aar 可由 Golang 项目 [AndroidLibV2rayLite](https://github.com/2dust/AndroidLibV2rayLite) 或 [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite) 编译而成。快速入门可参考 [Go Mobile](https://github.com/golang/go/wiki/Mobile) 指南和 [Makefiles for Go Developers](https://tutorialedge.net/golang/makefiles-for-go-developers/)。
- v2rayNG 可在 Android 模拟器上运行。对于 WSA，需要通过 `appops set [package name] ACTIVATE_VPN allow` 授予 VPN 权限。

---

## GPG Verification / GPG 签名校验

> 以下 GPG 公钥指纹属于上游 [2dust/v2rayNG](https://github.com/2dust/v2rayNG) 的发布文件，仅用于校验上游原版 Release。
> 本分支（My代理）使用独立 APK 签名密钥发布，不使用该 GPG 签名；校验本分支安装包请认准包名 `com.myproxy.ang` 与发布页信息，应用内更新还会额外校验包名、签名指纹与版本号。
>
> The GPG fingerprint below belongs to upstream [2dust/v2rayNG](https://github.com/2dust/v2rayNG) releases only. This fork signs APKs with its own key; verify the package name `com.myproxy.ang` and release details instead.

Release files are signed with GPG to verify authenticity and integrity, helping prevent mirror, ISP, or CDN hijacking.

发布文件已使用 GPG 签名，可用于校验文件真实性与完整性，预防镜像站、运营商或 CDN 劫持。

### Fingerprint / 公钥指纹

```text
7694 5E9F 3E9A 168F 8070 F195 805D 661C
134D FAF6 8903 C199 463C 31E5 AE90 3AE0
```

---

## Community / 社区

Telegram Group / Telegram 群组：

[https://t.me/v2rayN](https://t.me/v2rayN)

Telegram Channel / Telegram 频道：

[https://t.me/github_2dust](https://t.me/github_2dust)
