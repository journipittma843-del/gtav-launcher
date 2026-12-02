# smali 补丁说明

目标：原版 APK 中的 `classes*.dex`。以下全部为**思路与片段**，不包含原版内容。

## 1. 断掉远程强更 / 维护

`com/gtavsource/android/MaintenanceRuntime.smali`

```smali
.method private static check()V
    .registers 2
    return-void
.end method

.method private static enforce(Lcom/gtavsource/android/MaintenanceRuntime$Owner;)V
    .registers 2
    return-void
.end method

.method public static canOnline(Landroid/content/Context;)Z
    .registers 2
    const/4 p0, 0x1
    return p0
.end method

.method public static gateOnline(Landroid/app/Activity;Ljava/lang/Runnable;)V
    .registers 4
    invoke-interface {p1}, Ljava/lang/Runnable;->run()V
    return-void
.end method
```

远程策略的字段（`MaintenancePolicy` 解析）：
`announcement` / `update { enabled, versionCode, minimumVersionCode, versionName }`

## 2. 去左下角水印

`com/gtavsource/android/FreeNotice$Watermark.smali`

```smali
.method protected onDraw(Landroid/graphics/Canvas;)V
    .registers 2
    return-void
.end method
```

## 3. 关掉游戏内统计条

不是代码，是配置：

```ini
[overlay]
enabled=false
```

## 4. 替换厂商插帧层（可选）

让引擎走自建 Vulkan 栈（Khronos loader + ICD + 开源层）：

- 把 `FrameGeneration.install()` 改为空实现，避免它覆盖环境变量
- App 启动前设置：
  - `GTAV_VULKAN_LIBRARY=<files>/libvulk_loader.so`
  - `VK_ICD_FILENAMES=<files>/turnip_icd.json`
  - `VK_LAYER_PATH=<files>` / `VK_INSTANCE_LAYERS=<层名>`

层与 loader 请从各自上游获取（win-fg：MIT；Khronos loader：Apache-2.0）。
