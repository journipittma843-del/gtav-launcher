package com.gtavsource.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.ZipEntry;
import rikka.shizuku.Shizuku;
import java.util.zip.ZipInputStream;

public class StoragePermissionActivity extends Activity {

    static final String[][] ROOTS = {
        {"/sdcard/Games(5)/GTAV", "Games(5)"},
        {"/sdcard/Games/GTAV", "Games"},
        {"/sdcard/Games(4)/GTAV", "Games(4)"},
    };
    static final String[] TABS = {"文件选择", "插帧", "驱动", "按键", "日志", "公告"};
    static final int REQ_PICK_ZIP = 1001, REQ_PICK_LAYOUT = 1002, REQ_PICK_DIR = 1003, REQ_SHIZUKU = 2001;
    boolean pendingBeast = false, superPending = false;

    String root;
    LinearLayout nav, content, dirList;
    View[] pages = new View[TABS.length];
    int cur = 0;

    TextView status;
    EditText rootEdit;
    Spinner spScale, spEngine, spMode, spLimit, spDriver, spSem, spLayout;
    Switch swHdr, swFog, swMenyoo, swMods, swPacing, swUnrestricted, swDeferred, swShowControls, swContext, swBeast, swSuper, swMemc, swMonster;
    Spinner spMemcRate, spStack;
    Switch swHud;
    static final String LSFG_DIR = "/sdcard/Games(5)/GTAV/LSFG";
    static final String LSFG_DLL = LSFG_DIR + "/Lossless.dll";

    static final String[] SCALE = {"fit（保持比例）", "stretch（拉伸铺满）"};
    static final String[] SCALE_V = {"fit", "stretch"};
    static final String[] ENGINES = {"盖世 GSFG", "LSFG 性能版"};
    static final String[] ENGINE_V = {"gsfg", "lsfg"};
    static final String[] MODES = {"30 → 60", "45 → 60", "30 → 45", "25 → 45", "不限帧（自适应）"};
    static final String[] MODE_V = {"30to60", "45to60", "30to45", "25to45", "unlimited"};
    static final String[] LIMITS = {"60", "45", "30", "90", "不限"};
    static final String[] LIMIT_V = {"60", "45", "30", "90", "0"};
    static final String[] SEMS = {"bounded（推荐）", "platform（兼容）"};
    static final String[] SEM_V = {"bounded", "platform"};
    String[] driverNames = {"系统驱动（通用）"}, driverValues = {"system"};
    String loadedDriver = null;   // 读进来的驱动，没改就不写回，避免覆盖
    String[] layoutNames = {"builtin_touch_v2"}, layoutValues = {"builtin_touch_v2"};

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    int c(String s) { return Color.parseColor(s); }
    GradientDrawable round(String color, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(c(color)); g.setCornerRadius(dp(r)); return g; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            getWindow().setStatusBarColor(c("#0b0d12"));
            getWindow().setNavigationBarColor(c("#0b0d12"));
            if (!Environment.isExternalStorageManager()) {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))); }
                catch (Exception e) { try { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); } catch (Exception ignored) {} }
            }
            try {
                Shizuku.addRequestPermissionResultListener((id, grant) -> {
                    if (id == REQ_SHIZUKU) {
                        if (grant == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            if (superPending) runShellSuper(pendingBeast); else runShellBeast(pendingBeast);
                            superPending = false;
                        }
                        else { toast("Shizuku 授权被拒绝"); if (swBeast != null) swBeast.setChecked(false); }
                    }
                });
            } catch (Throwable ignored) {}
            buildUi();
            detectRoot();
            loadConfig();
        } catch (Throwable t) {
            StringWriter sw = new StringWriter(); t.printStackTrace(new PrintWriter(sw));
            TextView tv = new TextView(this);
            tv.setText("启动器出错：\n" + sw); tv.setTextColor(Color.WHITE); tv.setTextSize(11);
            tv.setBackgroundColor(Color.BLACK); tv.setPadding(dp(16), dp(40), dp(16), dp(16));
            setContentView(tv);
        }
    }

    // ---------------- 框架 ----------------
    void buildUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setBackgroundColor(c("#0b0d12"));

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.VERTICAL);
        nav.setBackgroundColor(c("#0f131a"));
        nav.setPadding(0, dp(24), 0, dp(12));
        outer.addView(nav, new LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.MATCH_PARENT));
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(TABS[i]);
            t.setTextSize(13);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(16), 0, dp(16));
            t.setOnClickListener(v -> show(idx));
            nav.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        outer.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(20), dp(14), dp(20));
        sv.addView(content);
        right.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button go = new Button(this);
        go.setText("▶  启动游戏"); go.setAllCaps(false);
        go.setTextColor(c("#0b0d12")); go.setTextSize(17); go.setTypeface(null, 1);
        go.setBackground(round("#f5c518", 16));
        go.setOnClickListener(v -> launchGame());
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        glp.setMargins(dp(14), dp(6), dp(14), dp(14));
        right.addView(go, glp);

        buildPages();
        setContentView(outer);
        show(0);
    }

    void buildPages() {
        pages[0] = pageFiles();
        pages[1] = pageFrames();
        pages[2] = pageDriver();
        pages[3] = pageKeys();
        pages[4] = pageLog();
        pages[5] = pageAbout();
    }

    void show(int i) {
        cur = i;
        content.removeAllViews();
        content.addView(pages[i]);
        for (int k = 0; k < nav.getChildCount(); k++) {
            TextView t = (TextView) nav.getChildAt(k);
            boolean on = k == i;
            t.setTextColor(on ? c("#f5c518") : c("#8b949e"));
            t.setTypeface(null, on ? 1 : 0);
            t.setBackgroundColor(on ? c("#161b24") : Color.TRANSPARENT);
        }
    }

    // ---------------- 组件 ----------------
    LinearLayout col() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    void title(LinearLayout p, String s) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextColor(Color.WHITE); v.setTextSize(20); v.setTypeface(null, 1);
        v.setPadding(0, 0, 0, dp(12));
        p.addView(v);
    }
    void hint(LinearLayout p, String s) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextColor(c("#6e7681")); v.setTextSize(11);
        v.setPadding(0, 0, 0, dp(10));
        p.addView(v);
    }
    void label(LinearLayout p, String s) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextColor(c("#8b949e")); v.setTextSize(11);
        v.setPadding(0, dp(14), 0, dp(4));
        p.addView(v);
    }
    Spinner spinner(LinearLayout p, String[] items) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setBackground(round("#161b24", 12));
        p.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        return s;
    }
    Switch sw(LinearLayout p, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, 0);
        TextView t = new TextView(this);
        t.setText(text); t.setTextColor(c("#d7dde5")); t.setTextSize(12);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch s = new Switch(this);
        row.addView(s);
        p.addView(row);
        return s;
    }
    Button btn(LinearLayout p, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text); b.setAllCaps(false);
        b.setTextColor(c("#e6edf3")); b.setTextSize(13);
        b.setBackground(round("#161b24", 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        lp.topMargin = dp(8);
        p.addView(b, lp);
        b.setOnClickListener(l);
        return b;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    static void dbg(String s) {
        try {
            File f = new File("/sdcard/gtav_launcher_debug.log");
            SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);
            FileOutputStream fo = new FileOutputStream(f, true);
            fo.write((fmt.format(new Date()) + "  " + s + "\n").getBytes("UTF-8"));
            fo.close();
        } catch (Throwable ignored) {}
    }

    // ---------------- 页1 文件 ----------------
    View pageFiles() {
        LinearLayout p = col();
        title(p, "文件选择");
        status = new TextView(this);
        status.setTextColor(c("#9ecbff")); status.setTextSize(12);
        status.setPadding(0, 0, 0, dp(8));
        p.addView(status);
        hint(p, "common.rpf 是一个【文件】不是文件夹。选中包含它的那个文件夹即可，下面也会自动帮你找");

        dirList = new LinearLayout(this);
        dirList.setOrientation(LinearLayout.VERTICAL);
        p.addView(dirList);

        btn(p, "重新扫描目录", v -> { scanRoots(); toast("已重新扫描"); });
        btn(p, "手动选择其他目录", v -> pickDir());
        btn(p, "备份 update.rpf + x64e.rpf", v -> backupRpfs());
        btn(p, "还原最近一次备份", v -> restoreRpfs());

        rootEdit = new EditText(this);   // 高级：保留手填，但默认隐藏
        rootEdit.setVisibility(View.GONE);
        p.addView(rootEdit);

        label(p, "画面");
        spScale = spinner(p, SCALE);
        swHdr = sw(p, "HDR10（下次启动生效）");
        swFog = sw(p, "雾天体积光（重启生效）");
        label(p, "内容");
        swMenyoo = sw(p, "内置修改器 Menyoo / ScriptHook");
        swMods = sw(p, "资源模组（Mods 目录）");
        swUnrestricted = sw(p, "解除故事模式地图边界");

        scanRoots();
        return p;
    }

    /** 扫描存储里所有含 common.rpf 的目录，列成可点的卡片 */
    void scanRoots() {
        List<String> found = new ArrayList<>();
        for (String[] r : ROOTS) if (hasCommon(r[0]) && !found.contains(new File(r[0]).getAbsolutePath())) found.add(r[0]);
        File base = new File("/storage/emulated/0");
        final int[] budget = {4000};
        walk(base, 0, 4, found, budget);
        dirList.removeAllViews();
        if (found.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("没找到含 common.rpf 的文件夹。\n请在文件管理器里找到游戏本体，进入能看到 common.rpf 文件的那一层，再点「手动选择其他目录」选它");
            t.setTextColor(c("#ff6b6b")); t.setTextSize(12);
            t.setPadding(0, dp(6), 0, dp(6));
            dirList.addView(t);
            return;
        }
        for (final String path : found) {
            boolean sel = path.equals(root);
            Button b = new Button(this);
            b.setAllCaps(false);
            b.setText((sel ? "● " : "○ ") + path);
            b.setTextSize(12);
            b.setTextColor(sel ? c("#0b0d12") : c("#e6edf3"));
            b.setBackground(round(sel ? "#f5c518" : "#161b24", 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
            lp.topMargin = dp(6);
            dirList.addView(b, lp);
            b.setOnClickListener(v -> {
                root = path;
                dbg("选择目录: " + path);
                refreshStatus();
                scanRoots();
                toast("已选择：" + path);
            });
        }
    }

    boolean hasCommon(String dir) {
        return dir != null && new File(dir, "common.rpf").isFile();
    }

    void walk(File dir, int depth, int maxDepth, List<String> out, int[] budget) {
        if (dir == null || depth > maxDepth || budget[0] <= 0) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        budget[0] -= kids.length;
        for (File k : kids) {
            if (budget[0] <= 0) return;
            if (!k.isDirectory()) continue;
            String n = k.getName();
            if (n.startsWith(".") || n.equals("Android") || n.equals("DCIM") || n.equals("Movies")
                    || n.equals("Pictures") || n.equals("Music")) continue;
            String p = k.getAbsolutePath();
            if (hasCommon(p)) {
                if (!out.contains(p)) out.add(p);
                continue;                 // 本体内不再往里钻
            }
            walk(k, depth + 1, maxDepth, out, budget);
        }
    }

    /** 选错层级时尝试纠正：往下找、往上找 */
    String locateGameRoot(String path) {
        if (hasCommon(path)) return path;
        // 往下找两层
        String deep = findDown(new File(path), 0, 3);
        if (deep != null) return deep;
        // 往上找四层（用户可能选到了子目录或上上级）
        File up = new File(path);
        for (int i = 0; i < 4 && up != null; i++) {
            up = up.getParentFile();
            if (up != null && hasCommon(up.getAbsolutePath())) return up.getAbsolutePath();
        }
        return null;
    }

    String findDown(File dir, int depth, int maxDepth) {
        if (dir == null || depth > maxDepth) return null;
        File[] kids = dir.listFiles();
        if (kids == null) return null;
        for (File k : kids) {
            if (!k.isDirectory()) continue;
            if (hasCommon(k.getAbsolutePath())) return k.getAbsolutePath();
        }
        for (File k : kids) {
            if (!k.isDirectory() || k.getName().startsWith(".")) continue;
            String r = findDown(k, depth + 1, maxDepth);
            if (r != null) return r;
        }
        return null;
    }

    String uriToPath(Uri u) {
        try {
            if (u == null) return null;
            String p = u.getPath();
            if (p == null) return null;
            int i = p.indexOf("/tree/");
            if (i < 0) return null;
            String s = Uri.decode(p.substring(i + 6));
            if (s.startsWith("primary:")) s = s.substring(8);
            if (s.startsWith("/")) return s;
            return "/storage/emulated/0/" + s;
        } catch (Throwable t) { return null; }
    }

    void pickDir() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_PICK_DIR);
        } catch (Throwable t) { toast("打不开目录选择器：" + t); }
    }

    // ---------------- 页2 插帧 ----------------
    View pageFrames() {
        LinearLayout p = col();
        title(p, "插帧");

        label(p, "帧生成栈（Vulkan 层）");
        spStack = spinner(p, new String[]{
            "原厂层（GSFG，稳定 2×）",
            "win-fg 开源重制（光学流，2–4×）",
            "LSFG-VK（AI 模型，2–4×，需 Lossless.dll）"
        });
        hint(p, "第三档走 Lossless Scaling 的 AI 模型，DLL 放在 " + LSFG_DLL);
        swHud = sw(p, "显示原版游戏内 HUD（[overlay] enabled）");
        swHud.setOnCheckedChangeListener((btn, on) -> {
            File f = ini(); if (f == null) return;
            String t = readAll(f); if (t == null) return;
            t = set(t, "overlay", "enabled", on ? "true" : "false");
            writeAll(f, t);
            toast(on ? "HUD 已开（换栈后会显示 -- ）" : "HUD 已关");
        });

        TextView beastTitle = new TextView(this);
        beastTitle.setText("暴躁模式");
        beastTitle.setTextColor(c("#ff6b6b"));
        beastTitle.setTextSize(16);
        beastTitle.setTypeface(null, 1);
        beastTitle.setPadding(0, 0, 0, dp(2));
        p.addView(beastTitle);

        TextView beastWarn = new TextView(this);
        beastWarn.setText("（谨慎启动，手机损坏本人不负责任）");
        beastWarn.setTextColor(c("#ff9a9a"));
        beastWarn.setTextSize(12);
        beastWarn.setPadding(0, 0, 0, dp(6));
        p.addView(beastWarn);

        swBeast = sw(p, "释放全部性能：解除帧率锁 + 关稳帧 + 关雾效 + 平台信号量");
        swBeast.setOnCheckedChangeListener((btn, on) -> applyBeast(on));

        TextView superTitle = new TextView(this);
        superTitle.setText("Super 模式 · iQOO");
        superTitle.setTextColor(c("#9b7bff"));
        superTitle.setTextSize(16);
        superTitle.setTypeface(null, 1);
        superTitle.setPadding(0, dp(18), 0, dp(2));
        p.addView(superTitle);

        TextView superWarn = new TextView(this);
        superWarn.setText("（真 Monster+：写 vivo 私有键，残血也拉满，谨慎启动，手机损坏本人不负责任）");
        superWarn.setTextColor(c("#c4b3ff"));
        superWarn.setTextSize(12);
        superWarn.setPadding(0, 0, 0, dp(6));
        p.addView(superWarn);

        swSuper = sw(p, "Monster+ / 144 帧 / 温控覆盖 / 鹰眼 / 触控增强（残血也不降）");
        swSuper.setOnCheckedChangeListener((btn, on) -> applySuper(on));

        hint(p, "Super 写的是 vivo 游戏空间自己的开关（power_mode_type / game_plus_mode_key / power_save_type），关闭会写回默认值。");

        hint(p, "开启后引擎会跑满，发热与耗电会明显上升；建议配合散热背夹或风冷。");

        hint(p, "插帧只影响观感，不提升真实帧率；HUD 的帧数是引擎帧，不含插帧");
        label(p, "算法");
        spEngine = spinner(p, ENGINES);
        label(p, "模式");
        spMode = spinner(p, MODES);
        label(p, "帧率上限");
        spLimit = spinner(p, LIMITS);
        swPacing = sw(p, "帧率稳定（stable pacing）");
        label(p, "调度信号量");
        spSem = spinner(p, SEMS);

        // ---- MEMC 硬件插帧（显示芯片补帧，走 Settings API 不走 shell）----
        TextView memcTitle = new TextView(this);
        memcTitle.setText("MEMC 硬件插帧 · 显示芯片补帧");
        memcTitle.setTextColor(c("#5ee0b5"));
        memcTitle.setTextSize(16);
        memcTitle.setTypeface(null, 1);
        memcTitle.setPadding(0, dp(20), 0, dp(2));
        p.addView(memcTitle);

        TextView memcHint = new TextView(this);
        memcHint.setText("走系统 MEMC，和 GSFG 无关，理论上能到 3×/4×；需要写入权限");
        memcHint.setTextColor(c("#8b949e"));
        memcHint.setTextSize(11);
        memcHint.setPadding(0, 0, 0, dp(6));
        p.addView(memcHint);

        label(p, "目标刷新率");
        spMemcRate = spinner(p, new String[]{"120Hz（30→120，4 倍）", "144Hz（48→144，3 倍）"});
        swMemc = sw(p, "开启 MEMC 插帧");
        swMemc.setOnCheckedChangeListener((btn, on) -> applyMemc(on));

        swMonster = sw(p, "Monster+（ULTRA）");
        swMonster.setOnCheckedChangeListener((btn, on) -> applyMonster(on));

        btn(p, "打开「修改系统设置」授权页", v -> {
            try {
                Intent it = new Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(it);
            } catch (Throwable t) { toast("打不开授权页：" + t); }
        });
        btn(p, "申请写入权限（Shizuku pm grant）", v -> grantWriteSettings());
        btn(p, "检测写入是否生效", v -> probeMemc());
        return p;
    }

    // ---------------- MEMC / Monster ----------------
    boolean writeSys(String key, String val) {
        try {
            android.provider.Settings.System.putString(getContentResolver(), key, val);
        } catch (Throwable t) { dbg("writeSys 异常 " + key + ": " + t); return false; }
        try {
            String back = android.provider.Settings.System.getString(getContentResolver(), key);
            return val.equals(back);
        } catch (Throwable t) { return false; }
    }

    boolean writeGlobal(String key, String val) {
        try {
            android.provider.Settings.Global.putString(getContentResolver(), key, val);
            return val.equals(android.provider.Settings.Global.getString(getContentResolver(), key));
        } catch (Throwable t) { dbg("writeGlobal 异常 " + key + ": " + t); return false; }
    }

    String memcValue(boolean on) {
        if (!on) return "0:-1:0:0:0";
        int rate = spMemcRate != null && spMemcRate.getSelectedItemPosition() == 1 ? 144 : 120;
        return rate == 144 ? "1:1:0:48:144" : "1:1:0:30:120";
    }

    void applyMemc(boolean on) {
        String v = memcValue(on);
        boolean a = writeSys("gamecube_frame_interpolation", v);
        boolean b = writeSys("nova_memc_status", on ? "1" : "0");
        boolean c = writeGlobal("game_memc_request_touch_rate", on ? "180" : "0");
        dbg("MEMC 写入: interp=" + a + " nova=" + b + " touch=" + c + " (值 " + v + ")");
        if (a || b) {
            toast(on ? "MEMC 已开：" + v : "MEMC 已关");
        } else {
            toast("写入被拒：先到「修改系统设置」授权页把开关打开");
            if (swMemc != null) swMemc.setChecked(false);
        }
    }

    void applyMonster(boolean on) {
        boolean ok = writeSys("monster_mode", on ? "ULTRA" : "0");
        dbg("Monster 写入: " + ok);
        toast(ok ? (on ? "Monster+ ULTRA 已开" : "Monster 已关") : "Monster 写入被拒，先授权");
    }

    void grantWriteSettings() {
        try {
            if (!Shizuku.pingBinder()) { toast("未检测到 Shizuku"); return; }
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                superPending = false; pendingBeast = true;
                Shizuku.requestPermission(REQ_SHIZUKU);
                toast("请先允许 Shizuku 授权，再点一次");
                return;
            }
        } catch (Throwable t) { toast("Shizuku 不可用：" + t); return; }
        runShellGrant();
    }

    void runShellGrant() {
        String cmd = "pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS; "
                   + "appops set " + getPackageName() + " android:write_settings allow";
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            java.io.InputStream is = proc.getInputStream();
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            int code = proc.waitFor();
            String out = bo.toString("UTF-8").trim();
            dbg("grant 退出码=" + code + " 输出=" + out);
            toast(code == 0 ? "权限已申请，回来试开关" : "授权失败：" + out);
            new AlertDialog.Builder(this).setTitle("pm grant 输出").setMessage(out.isEmpty() ? "（无输出）" : out)
                .setPositiveButton("好", null).show();
        } catch (Throwable t) { toast("执行失败：" + t); }
    }

    void probeMemc() {
        String interp = "", nova = "", touch = "", monster = "";
        try {
            interp = android.provider.Settings.System.getString(getContentResolver(), "gamecube_frame_interpolation");
            nova = android.provider.Settings.System.getString(getContentResolver(), "nova_memc_status");
            monster = android.provider.Settings.System.getString(getContentResolver(), "monster_mode");
            touch = android.provider.Settings.Global.getString(getContentResolver(), "game_memc_request_touch_rate");
        } catch (Throwable t) { toast("读取失败：" + t); return; }
        new AlertDialog.Builder(this)
            .setTitle("MEMC 当前状态")
            .setMessage("gamecube_frame_interpolation = " + interp
                + "\nnova_memc_status = " + nova
                + "\ngame_memc_request_touch_rate = " + touch
                + "\nmonster_mode = " + monster)
            .setPositiveButton("好", null).show();
    }

    // ---------------- 页3 驱动 ----------------
    View pageDriver() {
        LinearLayout p = col();
        title(p, "驱动");
        hint(p, "Turnip 只支持骁龙 Adreno；天玑 Mali 只能用系统驱动");
        spDriver = spinner(p, driverNames);
        btn(p, "导入驱动 ZIP（任意位置）", v -> pickZip());
        btn(p, "打开 Drivers 目录", v -> {
            File d = new File(root, "Drivers");
            new AlertDialog.Builder(this).setTitle(d.getAbsolutePath())
                .setMessage(join(d.list())).setPositiveButton("好", null).show();
        });
        btn(p, "刷新驱动列表", v -> { scanDrivers(null); toast("已刷新"); });
        swDeferred = sw(p, "延迟着色器编译（启动快、进场景卡）");
        return p;
    }

    // ---------------- 页4 按键 ----------------
    View pageKeys() {
        LinearLayout p = col();
        title(p, "按键");
        hint(p, "布局来自 Config/Controls；也可导入 ZIP 包");
        label(p, "触屏布局");
        spLayout = spinner(p, layoutNames);
        swShowControls = sw(p, "显示虚拟按键");
        swContext = sw(p, "按场景切换布局（context layouts）");
        btn(p, "导入按键布局 ZIP", v -> pickLayoutZip());
        btn(p, "刷新布局列表", v -> { scanLayouts(null); toast("已刷新"); });
        return p;
    }

    // ---------------- 页5 日志 ----------------
    View pageLog() {
        LinearLayout p = col();
        title(p, "日志");
        hint(p, "查看引擎输出与崩溃记录");
        btn(p, "查看 gtav_tty.log（尾部）", v -> showLog());
        btn(p, "查看崩溃目录", v -> {
            File d = new File(root, "Crashes");
            new AlertDialog.Builder(this).setTitle("Crashes")
                .setMessage(d.isDirectory() ? join(d.list()) : "没有崩溃记录")
                .setPositiveButton("好", null).show();
        });
        btn(p, "测量游戏实际帧率（Shizuku）", v -> measureFps());
        btn(p, "清空 DX VK 着色器缓存", v -> {
            File d = new File(root, "dxvk-cache");
            File[] fs = d.listFiles(); int n = 0;
            if (fs != null) for (File f : fs) if (f.delete()) n++;
            toast("已删除 " + n + " 个缓存文件");
        });
        return p;
    }



    void credit(LinearLayout p, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(c("#8b949e"));
        l.setTextSize(13);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(c("#e6edf3"));
        v.setTextSize(13);
        v.setTypeface(null, 1);
        row.addView(v);
        p.addView(row);
    }

    // ---------------- 页6 公告 ----------------
    View pageAbout() {
        LinearLayout p = col();
        title(p, "公告");
        TextView a = new TextView(this);
        a.setText("测试启动器，禁止外传。\n本启动器仅供学习与娱乐。");
        a.setTextColor(c("#d7dde5"));
        a.setTextSize(14);
        a.setLineSpacing(dp(8), 1f);
        a.setPadding(0, 0, 0, dp(16));
        p.addView(a);

        TextView ct = new TextView(this);
        ct.setText("版本与作者");
        ct.setTextColor(c("#f5c518"));
        ct.setTextSize(13);
        ct.setTypeface(null, 1);
        ct.setPadding(0, 0, 0, dp(8));
        p.addView(ct);

        credit(p, "1.17 以前的版本", "B站 晚星DK");
        credit(p, "1.48 以前的作者", "B站 不太行");
        credit(p, "现版本的作者", "B站 haoannn");
        credit(p, "官方QQ交流群", "640897668");

        Button copy = btn(p, "复制群号", v -> {
            try {
                android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("QQ群", "640897668"));
                toast("群号 640897668 已复制");
            } catch (Throwable t) { toast("复制失败：" + t); }
        });
        copy.setTextSize(12);

        TextView warn = new TextView(this);
        warn.setText("严禁任何人倒卖，一旦发现，直接诛九族。");
        warn.setTextColor(c("#ff6b6b"));
        warn.setTextSize(14);
        warn.setTypeface(null, 1);
        warn.setPadding(0, dp(14), 0, dp(6));
        p.addView(warn);

        return p;
    }

    static String join(String[] a) { if (a == null || a.length == 0) return "（空）"; StringBuilder s = new StringBuilder(); for (String x : a) s.append(x).append('\n'); return s.toString(); }

    // ---------------- 目录 ----------------
    void detectRoot() {
        String found = null;
        for (String[] r : ROOTS) { File f = new File(r[0]); if (f.isDirectory() && new File(f, "common.rpf").isFile()) { found = r[0]; break; } }
        if (found == null) for (String[] r : ROOTS) if (new File(r[0]).isDirectory()) { found = r[0]; break; }
        if (found != null) root = found; else if (rootEdit.getText() != null) root = rootEdit.getText().toString().trim();
        rootEdit.setText(root == null ? "" : root);
        refreshStatus();
    }

    void refreshStatus() {
        StringBuilder sb = new StringBuilder();
        if (root == null || !new File(root).isDirectory()) sb.append("✗ 没找到本体目录\n");
        else {
            File r = new File(root);
            sb.append(new File(r, "common.rpf").isFile() ? "✓ common.rpf  " : "✗ 缺 common.rpf  ");
            sb.append(new File(r, "update/update.rpf").isFile() ? "✓ update.rpf  " : "✗ update.rpf\n");
            long gb = 0; File[] fs = r.listFiles(); if (fs != null) for (File f : fs) if (f.isFile()) gb += f.length();
            sb.append("根目录文件 ≈ ").append(gb / 1024 / 1024 / 1024).append(" GB\n");
            File xe = new File(r, "x64e.rpf"), cm = new File(r, "common.rpf");
            if (xe.isFile() && cm.isFile() && xe.lastModified() - cm.lastModified() > 86400000L) sb.append("⚠ x64e.rpf 可能被画质包改过\n");
        }
        status.setText(sb.toString());
    }

    // ---------------- ini ----------------
    File ini() {
        if (root == null) return null;
        File f = new File(root, "Config/android.ini");
        if (!f.isFile()) {
            File d = f.getParentFile(); if (d != null) d.mkdirs();
            try {
                InputStream in = getAssets().open("default-android.ini");
                FileOutputStream out = new FileOutputStream(f);
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
                in.close(); out.close();
            } catch (Exception e) { writeAll(f, "[performance]\nframe_limit=60\n[vulkan]\ndriver=system\n"); }
        }
        return f;
    }
    String readAll(File f) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            FileInputStream fi = new FileInputStream(f);
            byte[] buf = new byte[8192]; int n;
            while ((n = fi.read(buf)) > 0) bo.write(buf, 0, n);
            fi.close(); return bo.toString("UTF-8");
        } catch (Exception e) { return null; }
    }
    boolean writeAll(File f, String s) {
        try { File p = f.getParentFile(); if (p != null) p.mkdirs(); FileOutputStream fo = new FileOutputStream(f); fo.write(s.getBytes("UTF-8")); fo.close(); return true; }
        catch (Exception e) { toast("写入失败：" + e.getMessage()); return false; }
    }
    static String get(String ini, String sec, String key, String def) {
        String cur = null;
        for (String line : ini.split("\n", -1)) {
            String l = line.trim();
            if (l.startsWith("[") && l.endsWith("]")) { cur = l.substring(1, l.length() - 1); continue; }
            if (cur == null || !cur.equals(sec)) continue;
            int eq = l.indexOf('=');
            if (eq > 0 && l.substring(0, eq).trim().equals(key)) return l.substring(eq + 1).trim();
        }
        return def;
    }
    static String set(String ini, String sec, String key, String val) {
        StringBuilder out = new StringBuilder(); String cur = null; boolean done = false;
        for (String line : ini.split("\n", -1)) {
            String l = line.trim();
            if (l.startsWith("[") && l.endsWith("]")) {
                if (cur != null && cur.equals(sec) && !done) { out.append(key).append('=').append(val).append('\n'); done = true; }
                cur = l.substring(1, l.length() - 1);
            } else if (cur != null && cur.equals(sec)) {
                int eq = l.indexOf('=');
                if (eq > 0 && l.substring(0, eq).trim().equals(key)) { out.append(key).append('=').append(val).append('\n'); done = true; continue; }
            }
            out.append(line).append('\n');
        }
        if (!done) out.append('[').append(sec).append("]\n").append(key).append('=').append(val).append('\n');
        return out.toString();
    }
    static int idx(String[] a, String v) { for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i; return 0; }

    void loadConfig() {
        File f = ini(); if (f == null || !f.isFile()) return;
        String s = readAll(f); if (s == null) return;
        spScale.setSelection(idx(SCALE_V, get(s, "display", "scale_mode", "fit")));
        swHdr.setChecked("true".equals(get(s, "display", "hdr", "false")));
        swFog.setChecked("true".equals(get(s, "graphics", "fog_volumes", "true")));
        if (spStack != null) {
            String stk = get(s, "performance", "framegen_stack", "stock");
            spStack.setSelection("lsfg".equals(stk) ? 2 : ("winfg".equals(stk) ? 1 : 0));
        }
        if (swHud != null) swHud.setChecked("true".equals(get(s, "overlay", "enabled", "true")));
        spEngine.setSelection(idx(ENGINE_V, get(s, "performance", "frame_generation_engine", "gsfg")));
        spMode.setSelection(idx(MODE_V, get(s, "performance", "frame_generation_mode", "unlimited")));
        spLimit.setSelection(idx(LIMIT_V, get(s, "performance", "frame_limit", "0")));
        swPacing.setChecked("true".equals(get(s, "performance", "stable_frame_pacing", "true")));
        spSem.setSelection(idx(SEM_V, get(s, "scheduling", "semaphore", "bounded")));
        swDeferred.setChecked("true".equals(get(s, "vulkan", "deferred_shader_compilation", "false")));
        swMenyoo.setChecked("true".equals(get(s, "trainer", "menyoo_enabled", "false")));
        swMods.setChecked("true".equals(get(s, "mods", "enabled", "false")));
        swUnrestricted.setChecked("true".equals(get(s, "mods", "unrestricted_map", "false")));
        swSuper.setChecked("true".equals(get(s, "performance", "super_mode", "false")));
        swBeast.setChecked("true".equals(get(s, "performance", "beast_mode", "false")));
        if (swBeast.isChecked()) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        swShowControls.setChecked("true".equals(get(s, "input", "show_controls", "true")));
        swContext.setChecked("true".equals(get(s, "input", "context_layouts", "true")));
        String iniDriver = get(s, "vulkan", "driver", "system");
        String iniDriverZip = get(s, "vulkan", "driver_zip", "");
        scanDrivers("custom".equals(iniDriver) ? iniDriverZip : "system");
        loadedDriver = driverValues[spDriver.getSelectedItemPosition()];
        scanLayouts(get(s, "input", "layout_profile", "builtin_touch_v2"));
        refreshStatus();
    }

    void scanDrivers(String sel) {
        List<String> n = new ArrayList<>(), v = new ArrayList<>();
        n.add("系统驱动（通用）"); v.add("system");
        Set<String> seen = new HashSet<>();
        List<File> dirs = new ArrayList<>();
        if (root != null) dirs.add(new File(root, "Drivers"));
        dirs.add(new File("/sdcard/Download"));
        dirs.add(new File("/sdcard/Download/QQ"));
        dirs.add(new File("/sdcard/文件"));
        for (File d : dirs) {
            File[] zs = d.listFiles(); if (zs == null) continue;
            Arrays.sort(zs);
            for (File z : zs) {
                if (!z.isFile()) continue;
                String nm = z.getName().toLowerCase();
                if (!nm.endsWith(".zip")) continue;
                if (z.length() < 200 * 1024 || z.length() > 300L * 1024 * 1024) continue;
                if (!seen.add(z.getAbsolutePath())) continue;
                n.add(z.getName() + "  ·  " + (z.length() / 1024 / 1024) + " MB");
                v.add(z.getAbsolutePath());
            }
        }
        driverNames = n.toArray(new String[0]); driverValues = v.toArray(new String[0]);
        spDriver.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, driverNames));
        int at = 0;
        if (sel != null && !sel.isEmpty() && !"system".equals(sel))
            for (int i = 0; i < driverValues.length; i++) if (driverValues[i].equals(sel) || driverValues[i].endsWith("/" + sel)) { at = i; break; }
        spDriver.setSelection(at);
    }

    void scanLayouts(String sel) {
        List<String> n = new ArrayList<>(), v = new ArrayList<>();
        n.add("builtin_touch_v2"); v.add("builtin_touch_v2");
        if (root != null) {
            File d = new File(root, "Config/Controls");
            File[] ds = d.listFiles();
            if (ds != null) { Arrays.sort(ds); for (File x : ds) if (x.isDirectory() && !x.getName().startsWith(".")) { if (!v.contains(x.getName())) { n.add(x.getName()); v.add(x.getName()); } } }
        }
        layoutNames = n.toArray(new String[0]); layoutValues = v.toArray(new String[0]);
        spLayout.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, layoutNames));
        spLayout.setSelection(idx(layoutValues, sel == null ? "builtin_touch_v2" : sel));
    }

    void applyBeast(boolean on) {
        File f = ini();
        if (f == null) { toast("先选目录"); return; }
        String s = readAll(f);
        if (s == null) return;
        if (on) {
            s = set(s, "performance", "frame_limit", "0");
            s = set(s, "performance", "stable_frame_pacing", "false");
            s = set(s, "performance", "frame_generation_2x", "true");
            s = set(s, "scheduling", "semaphore", "platform");
            s = set(s, "graphics", "fog_volumes", "false");
            s = set(s, "performance", "beast_mode", "true");
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            toast("暴躁模式已开：帧率解锁、稳帧关闭、雾效关闭");
        } else {
            s = set(s, "performance", "frame_limit", "60");
            s = set(s, "performance", "stable_frame_pacing", "true");
            s = set(s, "scheduling", "semaphore", "bounded");
            s = set(s, "graphics", "fog_volumes", "true");
            s = set(s, "performance", "beast_mode", "false");
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            toast("已恢复正常模式");
        }
        if (writeAll(f, s)) {
            if (on) shizukuBeast(true); else shizukuBeast(false);
            if (swFog != null) swFog.setChecked(!on);
            if (swPacing != null) swPacing.setChecked(!on);
            if (spSem != null) spSem.setSelection(on ? 1 : 0);
            if (spLimit != null) spLimit.setSelection(on ? 4 : 0);
            dbg("暴躁模式：" + (on ? "开" : "关"));
        }
    }

    void applySuper(boolean on) {
        File f = ini();
        if (f == null) { toast("先选目录"); return; }
        String s = readAll(f);
        if (s == null) return;
        if (on) {
            s = set(s, "performance", "frame_limit", "0");
            s = set(s, "performance", "stable_frame_pacing", "false");
            s = set(s, "graphics", "fog_volumes", "false");
            s = set(s, "scheduling", "semaphore", "platform");
            s = set(s, "performance", "super_mode", "true");
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            s = set(s, "performance", "frame_limit", "60");
            s = set(s, "performance", "stable_frame_pacing", "true");
            s = set(s, "graphics", "fog_volumes", "true");
            s = set(s, "scheduling", "semaphore", "bounded");
            s = set(s, "performance", "super_mode", "false");
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        writeAll(f, s);
        dbg("Super 模式：" + (on ? "开" : "关"));
        shizukuSuper(on);
    }

    void shizukuSuper(boolean on) {
        try {
            if (!Shizuku.pingBinder()) { toast("未检测到 Shizuku，仅应用内设置生效"); return; }
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingBeast = on;
                superPending = true;
                Shizuku.requestPermission(REQ_SHIZUKU);
                return;
            }
        } catch (Throwable t) { toast("Shizuku 不可用：" + t); return; }
        runShellSuper(on);
    }

    void runShellSuper(boolean on) {
        final String pkg = getPackageName();
        final String cmd;
        if (on) {
            cmd = "cmd power set-fixed-performance-mode-enabled true; "
                + "cmd thermalservice override-status 0; "
                + "cmd game mode performance " + pkg + "; "
                + "cmd game set --fps 144 --downscale disable " + pkg + "; "
                + "settings put global low_power 0; "
                // vivo/iQOO Monster+ （来自 origin-tweaks 的实测键）
                + "settings put secure system_property_power_mode_type 5; "
                + "settings put system game_plus_mode_key 1; "
                + "settings put system power_save_type 8; "
                + "settings put secure power_save_type 8; "
                // 目标帧率 + 鹰眼 + 触控增强
                + "settings put system gamewatch_game_target_fps 144; "
                + "settings put system gamecube_hawkeye_effective 1; "
                + "settings put system vts_game_para_adjust 0,5,5,5";
        } else {
            cmd = "cmd power set-fixed-performance-mode-enabled false; "
                + "cmd game reset " + pkg + "; "
                + "settings put global low_power 0; "
                + "settings put secure system_property_power_mode_type 1; "
                + "settings put system game_plus_mode_key 0; "
                + "settings put system power_save_type 1; "
                + "settings put secure power_save_type 1; "
                + "settings put system gamewatch_game_target_fps -1; "
                + "settings put system gamecube_hawkeye_effective 0; "
                + "settings put system vts_game_para_adjust 0,3,3,3";
        }
        dbg("Super 执行: " + cmd);
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            java.io.InputStream is = proc.getInputStream();
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            int code = proc.waitFor();
            String out = bo.toString("UTF-8").trim();
            dbg("Super 退出码=" + code + " 输出=" + out);
            boolean bad = out.toLowerCase().contains("error") || out.toLowerCase().contains("not found")
                    || out.toLowerCase().contains("exception") || out.toLowerCase().contains("denied");
            if (bad) {
                toast("Super 部分命令未生效");
                new AlertDialog.Builder(this).setTitle("Shizuku 输出（有报错）").setMessage(out)
                    .setPositiveButton("好", null).show();
            } else {
                toast(on ? "Super 已开启：Monster+ / 144 帧 / 温控覆盖" : "已恢复默认");
                if (!out.isEmpty()) {
                    new AlertDialog.Builder(this).setTitle("Shizuku 输出").setMessage(out)
                        .setPositiveButton("好", null).show();
                }
            }
        } catch (Throwable t) {
            dbg("Super 执行失败: " + t);
            toast("Super 执行失败：" + t);
        }
    }

    void measureFps() {
        try {
            if (!Shizuku.pingBinder()) { toast("需要 Shizuku"); return; }
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingBeast = true; superPending = false;
                Shizuku.requestPermission(REQ_SHIZUKU);
                toast("请先允许 Shizuku，再点一次");
                return;
            }
        } catch (Throwable t) { toast("Shizuku 不可用：" + t); return; }
        final String pkg = getPackageName();
        String cmd = "L=$(dumpsys SurfaceFlinger --list | grep -i '" + pkg + "' | head -1); "
                   + "echo \"LAYER=$L\"; dumpsys SurfaceFlinger --latency \"$L\" | head -128";
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(proc.getInputStream()));
            String line; int frames = 0; long min = Long.MAX_VALUE, max = 0;
            StringBuilder raw = new StringBuilder();
            while ((line = br.readLine()) != null) {
                if (raw.length() < 400) raw.append(line).append('\n');
                String[] p = line.trim().split("[ \t]+");
                if (p.length == 3) {
                    try {
                        long t = Long.parseLong(p[1]);
                        if (t > 0) { frames++; if (t < min) min = t; if (t > max) max = t; }
                    } catch (Throwable ignored) {}
                }
            }
            proc.waitFor();
            String result;
            if (frames > 1 && max > min) {
                double sec = (max - min) / 1e9;
                double fps = sec > 0 ? (frames - 1) / sec : 0;
                result = String.format(java.util.Locale.US, "采样 %d 帧 / %.2f 秒 => %.1f FPS", frames, sec, fps);
            } else {
                result = "没取到有效帧数据（游戏是否在前台？）";
            }
            dbg("帧率测量: " + result + "\n" + raw);
            toast(result);
            new AlertDialog.Builder(this).setTitle("实际呈现帧率").setMessage(result + "\n\n" + raw)
                .setPositiveButton("好", null).show();
        } catch (Throwable t) {
            dbg("测帧失败: " + t);
            toast("测帧失败：" + t);
        }
    }

    void shizukuBeast(boolean on) {
        try {
            if (!Shizuku.pingBinder()) {
                toast("未检测到 Shizuku，已只应用应用内设置");
                return;
            }
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingBeast = on;
                Shizuku.requestPermission(REQ_SHIZUKU);
                return;
            }
        } catch (Throwable t) {
            toast("Shizuku 不可用：" + t);
            return;
        }
        runShellBeast(on);
    }

    void runShellBeast(boolean on) {
        final String pkg = getPackageName();
        final String cmd;
        if (on) {
            cmd = "cmd power set-fixed-performance-mode-enabled true; "
                + "cmd thermalservice override-status 0; "
                + "cmd game mode performance " + pkg + "; "
                + "cmd game set --fps 120 " + pkg + "; "
                + "settings put global low_power 0";
        } else {
            cmd = "cmd power set-fixed-performance-mode-enabled false; "
                + "cmd game reset " + pkg + "; "
                + "settings put global low_power 0";
        }
        dbg("Shizuku 执行: " + cmd);
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            java.io.InputStream is = proc.getInputStream();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            int code = proc.waitFor();
            String out = bo.toString("UTF-8").trim();
            dbg("Shizuku 退出码=" + code + " 输出=" + out);
            boolean bad = out.toLowerCase().contains("error") || out.toLowerCase().contains("not found")
                    || out.toLowerCase().contains("exception");
            if (bad) {
                toast("部分命令未生效，详见弹窗");
                new AlertDialog.Builder(this).setTitle("Shizuku 输出（有报错）").setMessage(out)
                    .setPositiveButton("好", null).show();
            } else {
                toast(on ? "已通过 Shizuku 打开系统性能模式" : "已恢复系统默认");
                if (!out.isEmpty()) {
                    new AlertDialog.Builder(this).setTitle("Shizuku 输出").setMessage(out)
                        .setPositiveButton("好", null).show();
                }
            }
        } catch (Throwable t) {
            dbg("Shizuku 执行失败: " + t);
            toast("Shizuku 执行失败：" + t);
        }
    }

    String ensureDriver(String path) {
        if (path == null || "system".equals(path)) return null;
        File src = new File(path);
        if (!src.isFile()) { toast("驱动不存在：" + path); return null; }
        File dir = new File(root, "Drivers"); dir.mkdirs();
        File dst = new File(dir, src.getName());
        if (dst.getAbsolutePath().equals(src.getAbsolutePath())) return dst.getName();
        try {
            FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst);
            byte[] buf = new byte[1 << 20]; int k;
            while ((k = in.read(buf)) > 0) out.write(buf, 0, k);
            in.close(); out.close();
            toast("已导入驱动：" + dst.getName());
            return dst.getName();
        } catch (Exception e) { toast("导入失败：" + e.getMessage()); return null; }
    }

    boolean saveConfig() {
        File f = ini();
        if (f == null) { toast("先选目录"); return false; }
        String s = readAll(f);
        if (s == null) { toast("读不到 android.ini"); return false; }
        s = set(s, "display", "scale_mode", SCALE_V[spScale.getSelectedItemPosition()]);
        s = set(s, "display", "hdr", swHdr.isChecked() ? "true" : "false");
        s = set(s, "graphics", "fog_volumes", swFog.isChecked() ? "true" : "false");
        s = set(s, "performance", "frame_generation_engine", ENGINE_V[spEngine.getSelectedItemPosition()]);
        s = set(s, "performance", "frame_generation_mode", MODE_V[spMode.getSelectedItemPosition()]);
        s = set(s, "performance", "frame_limit", LIMIT_V[spLimit.getSelectedItemPosition()]);
        s = set(s, "performance", "stable_frame_pacing", swPacing.isChecked() ? "true" : "false");
        s = set(s, "scheduling", "semaphore", SEM_V[spSem.getSelectedItemPosition()]);
        s = set(s, "vulkan", "deferred_shader_compilation", swDeferred.isChecked() ? "true" : "false");
        int st = spStack == null ? 0 : spStack.getSelectedItemPosition();
        s = set(s, "performance", "framegen_stack", st == 2 ? "lsfg" : (st == 1 ? "winfg" : "stock"));
        String dv = driverValues[spDriver.getSelectedItemPosition()];
        if (loadedDriver == null || !dv.equals(loadedDriver)) {
            // 只有用户主动改过驱动选择，才写回 ini
            if ("system".equals(dv)) {
                s = set(s, "vulkan", "driver", "system");
                s = set(s, "vulkan", "driver_zip", "");
            } else {
                String name = ensureDriver(dv);
                if (name == null) return false;
                s = set(s, "vulkan", "driver", "custom");
                s = set(s, "vulkan", "driver_zip", name);
            }
            loadedDriver = dv;
        }
        s = set(s, "trainer", "menyoo_enabled", swMenyoo.isChecked() ? "true" : "false");
        s = set(s, "mods", "enabled", swMods.isChecked() ? "true" : "false");
        s = set(s, "mods", "unrestricted_map", swUnrestricted.isChecked() ? "true" : "false");
        s = set(s, "input", "layout_profile", layoutValues[spLayout.getSelectedItemPosition()]);
        s = set(s, "input", "show_controls", swShowControls.isChecked() ? "true" : "false");
        s = set(s, "input", "context_layouts", swContext.isChecked() ? "true" : "false");
        return writeAll(f, s);
    }

    // ---------------- 文件选择 ----------------
    void pickZip() { pick(REQ_PICK_ZIP, "*/*"); }
    void pickLayoutZip() { pick(REQ_PICK_LAYOUT, "application/zip"); }
    void pick(int req, String type) {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(type);
            startActivityForResult(i, req);
        } catch (Throwable t) {
            try { Intent i = new Intent(Intent.ACTION_GET_CONTENT); i.setType(type); startActivityForResult(i, req); }
            catch (Throwable t2) { toast("打不开文件选择器：" + t2); }
        }
    }

    String queryName(Uri u, String def) {
        try {
            android.database.Cursor c = getContentResolver().query(u, null, null, null, null);
            if (c != null) {
                int ci = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (ci >= 0 && c.moveToFirst()) { String n = c.getString(ci); c.close(); if (n != null && n.length() > 0) return n; }
                c.close();
            }
        } catch (Throwable ignored) {}
        return def;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try {
            if (req == REQ_PICK_DIR) {
                String path = uriToPath(u);
                if (path == null) { toast("这个目录不支持，请换一个"); return; }
                String fixed = locateGameRoot(path);
                if (fixed == null) {
                    File d = new File(path);
                    String[] ls = d.list();
                    StringBuilder sb = new StringBuilder("你选的是：\n").append(path)
                        .append("\n\n这里没有 common.rpf 文件。\n里面有：\n");
                    if (ls == null || ls.length == 0) sb.append("（空目录）");
                    else for (int k = 0; k < Math.min(ls.length, 12); k++) sb.append("· ").append(ls[k]).append("\n");
                    sb.append("\n请进入能看到 common.rpf 文件的那一层再选。");
                    new AlertDialog.Builder(this).setTitle("没找到游戏本体").setMessage(sb.toString())
                        .setPositiveButton("好", null).show();
                    return;
                }
                root = fixed;
                dbg("选择目录(选择器): " + path + " -> " + fixed);
                scanRoots();
                refreshStatus();
                toast(fixed.equals(path) ? "已选择：" + fixed : "已自动定位到：" + fixed);
            } else if (req == REQ_PICK_ZIP) {
                String name = queryName(u, "driver.zip");
                if (!name.toLowerCase().endsWith(".zip")) name += ".zip";
                File dir = new File(root, "Drivers"); dir.mkdirs();
                File dst = new File(dir, name);
                InputStream in = getContentResolver().openInputStream(u);
                FileOutputStream out = new FileOutputStream(dst);
                byte[] buf = new byte[1 << 20]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close(); out.close();
                scanDrivers(dst.getAbsolutePath());
                toast("已导入：" + name);
            } else if (req == REQ_PICK_LAYOUT) {
                String name = queryName(u, "layout.zip");
                String base = name.toLowerCase().endsWith(".zip") ? name.substring(0, name.length() - 4) : name;
                File dir = new File(root, "Config/Controls/" + base);
                dir.mkdirs();
                int n = unzip(u, dir);
                scanLayouts(base);
                toast("已导入 " + n + " 个文件到 Controls/" + base);
            }
        } catch (Throwable t) { toast("导入失败：" + t); }
    }

    int unzip(Uri u, File dir) throws Exception {
        int n = 0;
        ZipInputStream zin = new ZipInputStream(getContentResolver().openInputStream(u));
        ZipEntry e;
        byte[] buf = new byte[1 << 16];
        while ((e = zin.getNextEntry()) != null) {
            File out = new File(dir, e.getName());
            if (!out.getCanonicalPath().startsWith(dir.getCanonicalPath())) continue;
            if (e.isDirectory()) { out.mkdirs(); continue; }
            out.getParentFile().mkdirs();
            FileOutputStream fo = new FileOutputStream(out);
            int k; while ((k = zin.read(buf)) > 0) fo.write(buf, 0, k);
            fo.close(); n++;
        }
        zin.close();
        return n;
    }

    // ---------------- 启动 ----------------
    // ---- 自建 Vulkan 栈：loader + win-fg 层 + Turnip ICD ----
    File vkDir() {
        File d = new File(getFilesDir(), "vk");
        d.mkdirs();
        return d;
    }

    void prepareVulkanStack(int mode) {
        if (mode == 0) {
            try {
                String libDir = getApplicationInfo().nativeLibraryDir;
                android.system.Os.setenv("GTAV_VULKAN_LIBRARY", libDir + "/libgtav_fg.so", true);
                android.system.Os.setenv("GTAV_FRAMEGEN_ENGINE", "gsfg", true);
                android.system.Os.setenv("WIN_FG_ENABLE", "1", true);
                android.system.Os.setenv("WIN_FG_MULT", "2", true);
                android.system.Os.setenv("WIN_FG_EXTRA_IMAGES", "2", true);
                android.system.Os.setenv("WIN_FG_BASE_FPS", "30", true);
                android.system.Os.setenv("WIN_FG_TARGET_FPS", "60", true);
                android.system.Os.setenv("WIN_FG_MODEL", "4", true);
                android.system.Os.unsetenv("VK_INSTANCE_LAYERS");
                android.system.Os.unsetenv("VK_LAYER_PATH");
                android.system.Os.unsetenv("VK_ICD_FILENAMES");
                android.system.Os.unsetenv("VK_DRIVER_FILES");
                dbg("栈模式: 原厂 GSFG");
                toast("使用原厂 GSFG 层（2×）");
            } catch (Throwable t) { dbg("原厂栈 setenv 失败: " + t); }
            return;
        }
        dbg("栈模式: " + (mode == 2 ? "LSFG-VK" : "win-fg"));
        File d = vkDir();
        String[] names = {"libvulk_loader.so", "libwin_fg.so", "VkLayer_win_framegen.json",
                          "liblsfg-vk-layer.so", "VkLayer_LS_frame_generation.json"};
        for (String n : names) {
            File out = new File(d, n);
            try {
                InputStream in = getAssets().open("vk/" + n);
                FileOutputStream fo = new FileOutputStream(out);
                byte[] b = new byte[65536]; int k;
                while ((k = in.read(b)) > 0) fo.write(b, 0, k);
                in.close(); fo.close();
            } catch (Throwable t) { dbg("释放 " + n + " 失败: " + t); }
        }
        // 从驱动 zip 里解出 Turnip，并生成 ICD json
        String turnipPath = new File(d, "libvulkan_freedreno.so").getAbsolutePath();
        File turnip = new File(turnipPath);
        if (!turnip.isFile() || turnip.length() < 1000000) {
            try {
                File zip = new File(root, "Drivers/8gen3.zip");
                if (zip.isFile()) {
                    java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(new FileInputStream(zip));
                    java.util.zip.ZipEntry e;
                    byte[] buf = new byte[1 << 16];
                    while ((e = zin.getNextEntry()) != null) {
                        if (e.getName().endsWith("libvulkan_freedreno.so")) {
                            FileOutputStream fo = new FileOutputStream(turnip);
                            int k; while ((k = zin.read(buf)) > 0) fo.write(buf, 0, k);
                            fo.close(); break;
                        }
                    }
                    zin.close();
                }
            } catch (Throwable t) { dbg("解 Turnip 失败: " + t); }
        }
        try {
            String icd = "{\n  \"file_format_version\": \"1.0.0\",\n  \"ICD\": {\n    \"library_path\": \"" + turnipPath + "\",\n    \"api_version\": \"1.4.0\"\n  }\n}\n";
            FileOutputStream fo = new FileOutputStream(new File(d, "turnip_icd.json"));
            fo.write(icd.getBytes("UTF-8")); fo.close();
        } catch (Throwable t) { dbg("写 ICD 失败: " + t); }

        String dpath = d.getAbsolutePath();
        try {
        android.system.Os.setenv("GTAV_VULKAN_LIBRARY", dpath + "/libvulk_loader.so", true);
        android.system.Os.setenv("VK_DRIVER_FILES", dpath + "/turnip_icd.json", true);
        android.system.Os.setenv("VK_ICD_FILENAMES", dpath + "/turnip_icd.json", true);
        android.system.Os.setenv("VK_LAYER_PATH", dpath, true);
        android.system.Os.setenv("VK_ADD_LAYER_PATH", dpath, true);
        if (mode == 2) {
            android.system.Os.setenv("VK_INSTANCE_LAYERS", "VK_LAYER_LS_frame_generation", true);
            android.system.Os.setenv("LSFG_DLL_PATH", LSFG_DLL, true);
            android.system.Os.setenv("LSFG_MULTIPLIER", "3", true);
            android.system.Os.setenv("LSFG_FLOW_SCALE", "1.0", true);
            android.system.Os.setenv("LSFG_PERFORMANCE_MODE", "0", true);
            android.system.Os.setenv("XDG_DATA_HOME", dpath + "/data", true);
            android.system.Os.setenv("XDG_CONFIG_HOME", dpath + "/cfg", true);
            android.system.Os.setenv("DISABLE_LSFG", "0", true);
            toast("LSFG-VK（AI 3×）");
        } else {
            android.system.Os.setenv("VK_INSTANCE_LAYERS", "VK_LAYER_WIN_framegen", true);
            android.system.Os.setenv("WIN_FG_ENABLE", "1", true);
            android.system.Os.setenv("WIN_FG_MULT", "3", true);
            android.system.Os.setenv("WIN_FG_EXTRA_IMAGES", "3", true);
            android.system.Os.setenv("WIN_FG_BASE_FPS", "30", true);
            android.system.Os.setenv("WIN_FG_TARGET_FPS", "90", true);
            toast("win-fg 开源 3×");
        }
        } catch (Throwable t) { dbg("setenv 失败: " + t); }
        dbg("Vulkan 栈已配置: loader=" + dpath + " turnip=" + turnip.length());
        // 自检：10 秒后把进程里实际加载的 Vulkan 组件写进日志
        new Thread(() -> {
            try {
                Thread.sleep(10000);
                StringBuilder sb = new StringBuilder("=== Vulkan 栈自检 ===\n");
                java.io.BufferedReader br = new java.io.BufferedReader(
                        new java.io.FileReader("/proc/self/maps"));
                String line; int n = 0;
                while ((line = br.readLine()) != null) {
                    String l = line.toLowerCase();
                    if (l.contains("win_fg") || l.contains("vulk_loader")
                            || l.contains("freedreno") || l.contains("winfg")) {
                        sb.append(line.substring(Math.max(0, line.indexOf('/')))).append('\n');
                        if (++n > 12) break;
                    }
                }
                br.close();
                if (n == 0) sb.append("(未发现任何 win-fg / loader / turnip 映射)\n");
                sb.append("WIN_FG_MULT=").append(android.system.Os.getenv("WIN_FG_MULT"))
                  .append(" ENABLE=").append(android.system.Os.getenv("WIN_FG_ENABLE"))
                  .append(" LAYERS=").append(android.system.Os.getenv("VK_INSTANCE_LAYERS"))
                  .append('\n');
                dbg(sb.toString());
            } catch (Throwable t) { dbg("自检失败: " + t); }
        }).start();
    }

    void launchGame() {
        dbg("launchGame: root=" + root);
        if (root == null || !new File(root, "common.rpf").isFile()) { dbg("根目录无效"); toast("目录无效"); return; }
        if (!saveConfig()) { dbg("saveConfig 失败"); return; }
        dbg("saveConfig ok");
        // 给所有可能被本体使用的游戏目录都写一次 auto_start，避免目录不一致
        for (String[] r : ROOTS) {
            File cfg = new File(r[0], "Config/android.ini");
            if (!cfg.isFile()) continue;
            String t = readAll(cfg);
            if (t == null) continue;
            String u = set(t, "launcher", "auto_start", "true");
            if (!u.equals(t)) writeAll(cfg, u);
        }
        File f = ini(); String s = readAll(f);
        if (s != null) { s = set(s, "launcher", "auto_start", "true"); writeAll(f, s); }
        int mode = spStack == null ? 0 : spStack.getSelectedItemPosition();
        prepareVulkanStack(mode);
        try {
            // 必须走 GameMenuActivity：驱动加载、资源准备、环境变量都在它的启动流程里做，
            // 直接拉 GTAVActivity 会跳过这些初始化，表现为一点就闪退。
            // 关键：通过本体自己的 GameDirectories 登记目录（写 SharedPreferences），
        // 否则菜单里显示"选择游戏目录"，auto_start 永远不触发。
        try {
            Class<?> gd = Class.forName("com.gtavsource.android.GameDirectories");
            java.lang.reflect.Method save = gd.getDeclaredMethod("save", android.content.Context.class, File.class);
            save.setAccessible(true);
            save.invoke(null, this, new File(root));
            dbg("GameDirectories.save ok");
        } catch (Throwable t) { dbg("GameDirectories.save 失败: " + t); toast("登记游戏目录失败：" + t); }

        // 注意：不能带 game_root extra —— 原版菜单会把它当成"切换目录"，
            // 置位 directorySelectionChanged，从而否决 auto_start。
            Intent i = new Intent();
            i.setClassName(getPackageName(), "com.gtavsource.android.GameMenuActivity");
            // 把用户选中的目录带过去，GameRoot.resolve 会优先用它
            i.putExtra("game_root", root);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            dbg("已启动 GameMenuActivity");
        } catch (Throwable t) { dbg("启动菜单失败: " + t); toast("启动失败：" + t); }
    }

    // ---------------- 备份 / 日志 ----------------
    void backupRpfs() {
        if (root == null) { toast("先选目录"); return; }
        File r = new File(root);
        String ts = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        File d = new File(r, "Backup/" + ts); d.mkdirs();
        File[] src = {new File(r, "update/update.rpf"), new File(r, "x64e.rpf")};
        int ok = 0;
        for (File s : src) {
            if (!s.isFile()) continue;
            try {
                File t = new File(d, s.getName());
                FileInputStream in = new FileInputStream(s); FileOutputStream out = new FileOutputStream(t);
                byte[] buf = new byte[1 << 20]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close(); out.close(); ok++;
            } catch (Exception e) { toast("备份失败：" + s.getName()); }
        }
        toast("已备份 " + ok + " 个文件");
    }

    void restoreRpfs() {
        if (root == null) { toast("先选目录"); return; }
        File bk = new File(root, "Backup");
        String[] list = bk.list();
        if (list == null || list.length == 0) { toast("没有备份"); return; }
        Arrays.sort(list);
        final String pick = list[list.length - 1];
        new AlertDialog.Builder(this).setTitle("还原 " + pick + "？")
            .setMessage("会覆盖 update/update.rpf 与 x64e.rpf，不可撤销。")
            .setPositiveButton("还原", (d, w) -> {
                File src = new File(bk, pick); int ok = 0;
                for (File s : src.listFiles()) {
                    File t = s.getName().equals("update.rpf") ? new File(root, "update/update.rpf") : new File(root, s.getName());
                    try {
                        FileInputStream in = new FileInputStream(s); FileOutputStream out = new FileOutputStream(t);
                        byte[] buf = new byte[1 << 20]; int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        in.close(); out.close(); ok++;
                    } catch (Exception e) { toast("还原失败：" + e.getMessage()); }
                }
                toast("已还原 " + ok + " 个文件");
            }).setNegativeButton("取消", null).show();
    }

    void showLog() {
        File f = new File(root == null ? "/sdcard" : root, "gtav_tty.log");
        if (!f.isFile()) { toast("还没有日志"); return; }
        try {
            RandomAccessFile raf = new RandomAccessFile(f, "r");
            long len = raf.length(); raf.seek(Math.max(0, len - 9000));
            byte[] buf = new byte[(int) Math.min(9000, len)]; raf.readFully(buf); raf.close();
            new AlertDialog.Builder(this).setTitle("gtav_tty.log 尾部").setMessage(new String(buf, "UTF-8")).setPositiveButton("关闭", null).show();
        } catch (Exception e) { toast("读取失败"); }
    }
}
