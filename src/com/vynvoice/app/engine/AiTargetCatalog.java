package com.vynvoice.app.engine;

import android.content.Context;
import com.vynvoice.app.core.Prefs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 多 AI 生态目标目录：
 * 支持 Google 语音 / 圈选搜索 / Gemini / ChatGPT (语音&对话) / Muse (语音&对话) / Claude / DeepSeek / Grok /
 * 豆包(小豆) / Operit AI / Kimi / Perplexity / 通义千问 / 腾讯元宝 / Copilot。
 */
public final class AiTargetCatalog {

    public static final class AiItem {
        public final String id;
        public final String name;
        public final String shortName;
        public final String desc;
        public final List<String> candidatePackages;
        public final boolean systemBuiltIn;
        public final boolean voiceFirst;

        public AiItem(String id, String name, String shortName, String desc,
                      List<String> candidatePackages, boolean systemBuiltIn, boolean voiceFirst) {
            this.id = id;
            this.name = name;
            this.shortName = shortName;
            this.desc = desc;
            this.candidatePackages = candidatePackages;
            this.systemBuiltIn = systemBuiltIn;
            this.voiceFirst = voiceFirst;
        }

        public String findInstalledPackage(Context ctx) {
            if (candidatePackages == null || candidatePackages.isEmpty()) return "";
            for (String pkg : candidatePackages) {
                if (AssistantSetupHelper.hasPkg(ctx, pkg)) {
                    return pkg;
                }
            }
            return "";
        }

        public boolean isAvailable(Context ctx) {
            if (Prefs.TARGET_NONE.equals(id)) return true;
            if (systemBuiltIn) {
                return AssistantSetupHelper.hasPkg(ctx, AssistantSetupHelper.PKG_GOOGLE)
                        || AssistantSetupHelper.hasPkg(ctx, AssistantSetupHelper.PKG_GEMINI);
            }
            return !findInstalledPackage(ctx).isEmpty();
        }
    }

    private static final List<AiItem> ALL = Arrays.asList(
            new AiItem(Prefs.TARGET_NONE, "关闭（不触发）", "关闭",
                    "保持该按键系统原生行为", Arrays.asList(), true, false),
            new AiItem(Prefs.TARGET_GOOGLE_VOICE, "Google 语音 / Gemini 浮层", "Google 语音",
                    "四层引擎智能唤起 Google 语音或 Gemini 浮层",
                    Arrays.asList(AssistantSetupHelper.PKG_GOOGLE, AssistantSetupHelper.PKG_GEMINI), true, true),
            new AiItem(Prefs.TARGET_CTS, "谷歌圈搜 (Circle to Search)", "谷歌圈搜",
                    "直接唤起 Google 圈选搜索识屏",
                    Arrays.asList(AssistantSetupHelper.PKG_GOOGLE), true, false),
            new AiItem(Prefs.TARGET_GEMINI_APP, "Gemini 独立应用", "Gemini",
                    "直接打开 Google Gemini App 对话/语音",
                    Arrays.asList(AssistantSetupHelper.PKG_GEMINI), false, true),
            new AiItem(Prefs.TARGET_CHATGPT_VOICE, "ChatGPT 语音对话", "ChatGPT 语音",
                    "优先直达 ChatGPT Voice 模式（不可用时自动进主界面）",
                    Arrays.asList("com.openai.chatgpt"), false, true),
            new AiItem(Prefs.TARGET_CHATGPT_CHAT, "ChatGPT 文字对话", "ChatGPT",
                    "快速打开 ChatGPT 应用",
                    Arrays.asList("com.openai.chatgpt"), false, false),
            new AiItem(Prefs.TARGET_MUSE_VOICE, "Muse 语音对话", "Muse 语音",
                    "多级探测直达 Meta Muse 语音通话（不可用时自动兜底进主界面）",
                    Arrays.asList(AssistantSetupHelper.PKG_MUSE), false, true),
            new AiItem(Prefs.TARGET_MUSE, "Muse 文字对话", "Muse",
                    "快速打开 Meta Muse 主界面",
                    Arrays.asList(AssistantSetupHelper.PKG_MUSE), false, false),
            new AiItem(Prefs.TARGET_CLAUDE, "Claude", "Claude",
                    "快速打开 Anthropic Claude",
                    Arrays.asList("com.anthropic.claude"), false, false),
            new AiItem(Prefs.TARGET_DEEPSEEK, "DeepSeek", "DeepSeek",
                    "快速打开 DeepSeek 对话",
                    Arrays.asList("com.deepseek.chat"), false, false),
            new AiItem(Prefs.TARGET_GROK_VOICE, "Grok 语音对话", "Grok 语音",
                    "多级探测直达 xAI Grok 语音模式（支持默认助理热切与兜底进主界面）",
                    Arrays.asList("ai.x.grok", "ai.x.grok.bot"), false, true),
            new AiItem(Prefs.TARGET_GROK, "Grok", "Grok",
                    "快速打开 xAI Grok 应用主界面",
                    Arrays.asList("ai.x.grok", "ai.x.grok.bot"), false, false),
            new AiItem(Prefs.TARGET_DOUBAO, "豆包 / 小豆", "豆包",
                    "自动兼容豆包与小豆客户端",
                    Arrays.asList("com.larus.nova", "com.larus.doubaom"), false, true),
            new AiItem(Prefs.TARGET_OPERIT, "Operit AI", "Operit AI",
                    "快速打开 Operit AI 助手",
                    Arrays.asList("com.ai.assistance.operit"), false, false),
            new AiItem(Prefs.TARGET_KIMI, "Kimi 智能助手", "Kimi",
                    "快速打开 Moonshot Kimi",
                    Arrays.asList("com.moonshot.kimichat"), false, false),
            new AiItem(Prefs.TARGET_PERPLEXITY, "Perplexity", "Perplexity",
                    "快速打开 Perplexity AI 搜索",
                    Arrays.asList("ai.perplexity.app.android"), false, true),
            new AiItem(Prefs.TARGET_QWEN, "通义千问 / Qwen", "通义 / Qwen",
                    "自动兼容通义与国际版 Qwen",
                    Arrays.asList("com.aliyun.tongyi", "ai.qwenlm.chat.android"), false, false),
            new AiItem(Prefs.TARGET_YUANBAO, "腾讯元宝", "腾讯元宝",
                    "快速打开腾讯元宝 AI",
                    Arrays.asList("com.tencent.hunyuan.app.chat"), false, false),
            new AiItem(Prefs.TARGET_COPILOT, "Microsoft Copilot", "Copilot",
                    "快速打开 Microsoft Copilot",
                    Arrays.asList("com.microsoft.copilot"), false, true)
    );

    private AiTargetCatalog() {}

    public static AiItem find(String id) {
        if (id != null) {
            for (AiItem item : ALL) {
                if (item.id.equals(id)) return item;
            }
        }
        return ALL.get(0);
    }

    public static String shortName(String id) {
        return find(id).shortName;
    }

    public static String fullName(String id) {
        return find(id).name;
    }

    /**
     * 按本机安装状态排序返回：内置核心 & 已安装 AI 排前面，未安装的排后面。
     */
    public static List<AiItem> sortedList(Context ctx, boolean includeNone) {
        List<AiItem> installed = new ArrayList<>();
        List<AiItem> others = new ArrayList<>();
        for (AiItem item : ALL) {
            if (!includeNone && Prefs.TARGET_NONE.equals(item.id)) continue;
            if (Prefs.TARGET_NONE.equals(item.id) || item.isAvailable(ctx)) {
                installed.add(item);
            } else {
                others.add(item);
            }
        }
        installed.addAll(others);
        return installed;
    }

    public static List<AiItem> installedQuickList(Context ctx) {
        List<AiItem> out = new ArrayList<>();
        for (AiItem item : ALL) {
            if (Prefs.TARGET_NONE.equals(item.id)) continue;
            if (item.isAvailable(ctx)) {
                out.add(item);
            }
        }
        return out;
    }
}
