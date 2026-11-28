package dev.blflag;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {
    static final String PKG = "com.taobao.idlefish";
    static final String LOCK = "🔓";
    static final boolean MARK_TITLES = false;
    static final String TITLE_MARK = "🔓BL/ROOT ";
    static final boolean FALLBACK_TITLE = true;
    static final boolean DEBUG_HIT = true;     // показывать найденное слово в уведомлении
    static boolean SHOWN;

    static java.lang.ref.WeakReference<android.app.Activity> CUR;
    static final Map<String, Long> LAST = Collections.synchronizedMap(new HashMap<String, Long>());

    static final String[] PATTERNS = {
        "unlock(ed)?\\s*(the\\s*)?(bootloader|bl)\\b", "bootloader\\s*unlock(ed)?", "\\bunlocked\\s*bl\\b",
        "\\bbl\\s*unlock(ed)?\\b", "oem\\s*unlock", "\\broot(ed)?\\b", "custom\\s*rom", "custom\\s*firmware",
        "\\b(magisk|kernelsu|ksu|apatch|lsposed|twrp|fastboot|lineage(os)?|crdroid|pixel\\s*experience|evolution\\s*x)\\b",
        "(re)?suki\\s*su", "baka\\s*su", "ksu\\s*next", "rekernelsu",
        "flash(ed)?\\s*(rom|firmware)", "aosp\\s*rom",
        "已?解\\s*bl", "bl\\s*已?解", "解\\s*锁\\s*bl", "bl\\s*解\\s*锁", "已解\\s*(bootloader)?\\s*锁", "解bl锁", "bl锁已解",
        "不锁\\s*bl", "已?root", "root\\s*权限", "获取root", "超级用户", "面具", "刷机", "已刷", "第三方\\s*rom", "第三方系统",
        "自定义\\s*(rom|系统|固件)", "官改", "魔改", "线刷", "卡刷", "原生\\s*(系统|rom|安卓)", "刷入", "解锁\\s*(引导|bootloader)",
        "разблокированн\\S*\\s*загрузчик", "загрузчик\\s*разблокирован", "разблок\\S*\\s*(bl|бл)\\b", "открыт\\S*\\s*загрузчик",
        "загрузчик\\s*открыт", "\\bрут(ован\\S*|ом)?\\b", "\\bрут[- ]?прав\\S*", "кастомн\\S*\\s*(прошивк|ром|рома)", "прошит\\S*",
        "перепрошит\\S*", "неофициальн\\S*\\s*прошивк",
        "ブートローダー.{0,4}アンロック", "ルート化", "カスタム\\s*rom", "부트로더\\s*언락", "루팅"
    };
    static final Pattern NEG_RX = Pattern.compile("(no|not|without|never|无|未|没有|没|不是|不|без|не)\\s*$");

    static final List<Pattern> RX = new ArrayList<>();
    static { for (String p : PATTERNS) RX.add(Pattern.compile(p, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)); }

    static final Map<Object, byte[]> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!PKG.equals(lp.packageName)) return;

        try {
            XposedHelpers.findAndHookMethod(android.app.Activity.class, "onResume", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        android.app.Activity act = (android.app.Activity) p.thisObject;
                        CUR = new java.lang.ref.WeakReference<>(act);
                        if (!SHOWN) {
                            SHOWN = true;
                            android.widget.Toast.makeText(act, "BLFlag: модуль активен", android.widget.Toast.LENGTH_LONG).show();
                        }
                        attachCopyButton(act);
                    } catch (Throwable ignore) {}
                }
            });
        } catch (Throwable t) { XposedBridge.log("[BLFlag] copy hook failed: " + t); }

        try {
            XposedHelpers.findAndHookMethod("mtopsdk.mtop.domain.MtopResponse", lp.classLoader,
                "getBytedata", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            byte[] orig = (byte[]) p.getResult();
                            if (orig == null || orig.length < 2) return;
                            byte[] cached = CACHE.get(p.thisObject);
                            if (cached != null) { p.setResult(cached); return; }
                            String api = "?";
                            try { api = String.valueOf(XposedHelpers.callMethod(p.thisObject, "getApi")); } catch (Throwable ignore) {}
                            byte[] out = process(orig);
                            CACHE.put(p.thisObject, out);
                            if (orig[0] == '{') notifyIfDetail(api, new String(orig, StandardCharsets.UTF_8));
                            p.setResult(out);
                        } catch (Throwable t) { XposedBridge.log("[BLFlag] " + t); }
                    }
                });
            XposedBridge.log("[BLFlag] hooked MtopResponse.getBytedata");
        } catch (Throwable t) {
            XposedBridge.log("[BLFlag] hook failed: " + t);
        }
    }

    /** Экран товара открыт, в ответе есть его номер и нужные слова -> уведомление. */
    static void notifyIfDetail(String api, String text) {
        final android.app.Activity a = CUR == null ? null : CUR.get();
        if (a == null) return;
        String id = findItemId(a);
        if (id == null || !text.contains(id)) return;
        String hit = firstHit(valuesText(text));
        if (hit == null) return;
        long now = android.os.SystemClock.uptimeMillis();
        Long prev = LAST.get(id);
        if (prev != null && now - prev < 3000) return;   // защита от дублей
        LAST.put(id, now);
        XposedBridge.log("[BLFlag] hit=" + hit + " id=" + id + " api=" + api);
        final String msg = "bootloader unlocked 🔓" + (DEBUG_HIT ? "\n[" + hit + "]" : "");
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                android.widget.Toast.makeText(a, msg, android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    static byte[] process(byte[] raw) throws Exception {
        if (raw[0] != '{') return raw;
        String s = new String(raw, StandardCharsets.UTF_8);
        if (firstHit(valuesText(s)) == null) return raw;
        JSONObject root = new JSONObject(s);
        boolean[] changed = {false};
        walk(root, changed);
        return changed[0] ? root.toString().getBytes(StandardCharsets.UTF_8) : raw;
    }

    static final String[] TITLE_KEYS = {"title", "itemTitle", "mainTitle", "name"};

    static boolean walk(Object node, boolean[] changed) {
        boolean consumed = false;
        if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) consumed |= walk(a.opt(i), changed);
        } else if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            List<String> keys = new ArrayList<>();
            Iterator<String> it = o.keys();
            while (it.hasNext()) keys.add(it.next());
            for (String k : keys) {
                Object c = o.opt(k);
                if (c instanceof JSONObject || c instanceof JSONArray) consumed |= walk(c, changed);
            }
            if (!consumed) {
                String tk = null;
                for (String k : TITLE_KEYS) if (o.opt(k) instanceof String) { tk = k; break; }
                if (tk != null) {
                    StringBuilder sb = new StringBuilder();
                    collectVals(o, sb, 0);
                    if (firstHit(sb.toString()) != null) {
                        boolean done = markPrice(o, 0);
                        if (MARK_TITLES || (!done && FALLBACK_TITLE)) {
                            String title = o.optString(tk);
                            if (!title.startsWith(TITLE_MARK)) {
                                try { o.put(tk, TITLE_MARK + title); done = true; } catch (Throwable ignore) {}
                            }
                        }
                        if (done) changed[0] = true;
                        return true;
                    }
                }
            }
        }
        return consumed;
    }

    static String valuesText(String json) {
        try {
            StringBuilder sb = new StringBuilder();
            collectVals(new JSONObject(json), sb, 0);
            return sb.toString();
        } catch (Throwable t) { return ""; }
    }

    static void collectVals(Object n, StringBuilder sb, int depth) {
        if (depth > 8 || sb.length() > 60000) return;
        if (n instanceof String) {
            String s = (String) n;
            if (s.length() > 1 && (s.charAt(0) == '{' || s.charAt(0) == '[')) {
                try {
                    collectVals(s.charAt(0) == '{' ? new JSONObject(s) : new JSONArray(s), sb, depth + 1);
                } catch (Throwable ignore) {}
                return;
            }
            if (s.contains("://") && s.length() < 500) return;
            sb.append(s).append('\n');
        } else if (n instanceof JSONObject) {
            JSONObject o = (JSONObject) n; Iterator<String> it = o.keys();
            while (it.hasNext()) collectVals(o.opt(it.next()), sb, depth + 1);
        } else if (n instanceof JSONArray) {
            JSONArray a = (JSONArray) n;
            for (int i = 0; i < a.length(); i++) collectVals(a.opt(i), sb, depth + 1);
        }
    }

    static final Set<String> SYMBOL_KEYS = new HashSet<>(Arrays.asList(
        "pretext", "pricepre", "prefix", "pricesymbol", "currency", "currencysymbol", "symbol", "unitpre"));
    static final Set<String> PRICE_KEYS = new HashSet<>(Arrays.asList(
        "price", "pricetext", "soldprice", "displayprice", "pricedesc", "showprice", "priceinfo"));

    static boolean markPrice(Object n, int depth) {
        if (depth > 6) return false;
        if (n instanceof JSONArray) {
            JSONArray a = (JSONArray) n;
            for (int i = 0; i < a.length(); i++) if (markPrice(a.opt(i), depth + 1)) return true;
            return false;
        }
        if (!(n instanceof JSONObject)) return false;
        JSONObject o = (JSONObject) n;
        List<String> keys = new ArrayList<>();
        Iterator<String> it = o.keys();
        while (it.hasNext()) keys.add(it.next());
        for (String k : keys) {
            Object v = o.opt(k);
            if (v instanceof String && SYMBOL_KEYS.contains(k.toLowerCase(Locale.ROOT))) {
                String t = ((String) v).trim();
                if (t.equals("¥") || t.equals("￥") || t.equals("元") || t.equals("RMB")) {
                    try { o.put(k, LOCK + v); return true; } catch (Throwable ignore) {}
                }
            }
        }
        for (String k : keys) {
            Object v = o.opt(k);
            if (v instanceof String && PRICE_KEYS.contains(k.toLowerCase(Locale.ROOT))) {
                String t = (String) v;
                if (!t.isEmpty() && !t.matches("[0-9.,\\s]+") && !t.startsWith(LOCK)) {
                    try { o.put(k, LOCK + t); return true; } catch (Throwable ignore) {}
                }
            }
        }
        for (String k : keys) {
            Object v = o.opt(k);
            if ((v instanceof JSONObject || v instanceof JSONArray) && markPrice(v, depth + 1)) return true;
        }
        return false;
    }

    static String firstHit(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        for (Pattern p : RX) {
            java.util.regex.Matcher m = p.matcher(t);
            while (m.find()) {
                String before = t.substring(Math.max(0, m.start() - 6), m.start());
                if (NEG_RX.matcher(before).find()) continue;
                return m.group();
            }
        }
        return null;
    }

    static final String LINK = "https://www.goofish.com/item?id=";
    static final Pattern ID_RX = Pattern.compile("(?:itemId|item_id)[\"']?\\s*[=:]\\s*[\"']?(\\d{9,})");
    static final Pattern ID_RX2 = Pattern.compile("\\bid[\"']?\\s*[=:]\\s*[\"']?(\\d{9,})");
    static final String BTN_TAG = "blflag_copy_btn";

    static String findItemId(android.app.Activity a) {
        android.content.Intent in = a.getIntent();
        if (in == null) return null;
        StringBuilder sb = new StringBuilder();
        if (in.getDataString() != null) sb.append(in.getDataString()).append('\n');
        android.os.Bundle b = in.getExtras();
        if (b != null) for (String k : b.keySet()) {
            Object v = b.get(k);
            if (v != null) sb.append(k).append('=').append(v).append('\n');
        }
        java.util.regex.Matcher m = ID_RX.matcher(sb);
        if (m.find()) return m.group(1);
        m = ID_RX2.matcher(sb);
        return m.find() ? m.group(1) : null;
    }

    static void attachCopyButton(final android.app.Activity a) {
        android.view.ViewGroup root = (android.view.ViewGroup) a.getWindow().getDecorView();
        android.view.View old = root.findViewWithTag(BTN_TAG);
        if (old != null) root.removeView(old);
        final String id = findItemId(a);
        if (id == null) return;
        android.widget.TextView tv = new android.widget.TextView(a);
        tv.setTag(BTN_TAG);
        tv.setText("🔗");
        tv.setTextSize(20);
        tv.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        bg.setColor(0xCC000000);
        tv.setBackground(bg);
        tv.setOnClickListener(v -> {
            android.content.ClipboardManager cm =
                (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("link", LINK + id));
            android.widget.Toast.makeText(a, "Ссылка скопирована: " + LINK + id, android.widget.Toast.LENGTH_SHORT).show();
        });
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.FrameLayout.LayoutParams lp =
            new android.widget.FrameLayout.LayoutParams((int) (44 * d), (int) (44 * d),
                android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = (int) (22 * d);
        root.addView(tv, lp);
    }
}
