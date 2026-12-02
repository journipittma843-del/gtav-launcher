# GTAV Android Launcher（启动器）

一个面向 **GTA V 安卓移植版** 的第三方启动器，替代原版菜单，提供目录自动识别、插帧栈管理、驱动导入、按键与日志等功能。

> 本项目**只包含启动器自身的源码与构建脚本**。
> 不含游戏本体、不含引擎库、不含任何厂商或第三方的二进制与模型权重。
> 使用前你需要自备一份可用的基础 APK。

---

## 功能

- **目录识别**：自动扫描常见路径，up/down 纠正选错的目录，显示 `common.rpf` 状态
- **插帧栈三档**（可在 UI 切换，持久化）
  - 原厂层（GSFG，2×）
  - win-fg 开源重制（光学流，2–4×，MIT）
  - LSFG-VK（Lossless Scaling 模型，2–4×，需自备 `Lossless.dll`）
- **驱动管理**：导入 Turnip ZIP，切回旧驱动，防覆盖
- **Shizuku 集成**：暴躁模式 / Super 模式 / 读取 SurfaceFlinger 真实帧率
- **日志与缓存**：启动日志、清 DXVK 缓存、测帧
- **界面**：暗色 + 金色强调，左侧分区，纯黑过渡页

---

## 构建

```bash
export BASE_APK=/path/to/your/base.apk
export ANDROID_JAR=$ANDROID_HOME/platforms/android-34/android.jar
export D8=$ANDROID_HOME/build-tools/36.0.0/d8
export KEY=testkey.pk8 CERT=testkey.pem

./tools/build.sh out.apk
apksigner sign --key "$KEY" --cert "$CERT" out.apk
```

`tools/build_apk.py` 负责：替换 `AndroidManifest.xml`（应用名、版本号、权限位、Shizuku provider）、
注入编译好的 `classes.dex`、保持 `resources.arsc` 的 STORED 与 4 字节对齐。

---

## 目录结构

```
src/            启动器 Java 源码
tools/          构建脚本（axml 改写、打包、校验）
patches/        smali 补丁说明（去 HUD / 去水印 / 断强更，见下）
docs/           使用说明与排障
```

---

## 关于 patches/

启动器之外的几处改动是通过 smali 补丁完成的（目标是原版 APK 里的方法）：

| 目标 | 改动 | 目的 |
|---|---|---|
| `MaintenanceRuntime.check()` | 空实现 | 不再拉取远程策略 |
| `MaintenanceRuntime.enforce()` | 空实现 | 不再弹强制更新 |
| `MaintenanceRuntime.gateOnline()` | 直接放行 | 不被在线闸门拦 |
| `MaintenanceRuntime.canOnline()` | 恒 true | 在线功能不受影响 |
| `FreeNotice$Watermark.onDraw()` | 空实现 | 去掉左下角水印 |
| `[overlay] enabled`（ini） | false | 关闭游戏内统计条 |

这些补丁的思路写在本目录文档里，脚本不包含原版 APK 内容。

---

## 许可与免责

- 本项目代码：**MIT**
- 游戏本体、引擎、Turnip/DXVK、Lossless Scaling 均属各自权利人，**本项目不附带**
- 仅供学习与个人使用，**请勿倒卖**
- 因使用本工具造成的任何损失，作者不承担责任

---

## 版本与作者

| | |
|---|---|
| 1.17 以前的版本 | B站 **晚星DK** |
| 1.48 以前的作者 | B站 **不太行** |
| 现版本的作者 | B站 **haoannn** |
| 官方 QQ 交流群 | **640897668** |

> 严禁任何人倒卖，一旦发现，直接诛九族。
