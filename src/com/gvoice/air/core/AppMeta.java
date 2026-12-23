package com.gvoice.air.core;

/**
 * GVoice Air 统一版本、作者与 GitHub 发布通道元信息。
 */
public final class AppMeta {
    public static final String APP_NAME = "GVoice Air";
    public static final String PACKAGE_NAME = "com.gvoice.air";
    public static final String VERSION_NAME = "1.8.0";
    public static final int VERSION_CODE = 180;
    public static final String DOUYIN_ID = "KeYanken";

    public static final String GITHUB_OWNER = "ken-0819";
    public static final String GITHUB_REPO = "GVoice-Air";
    public static final String GITHUB_REPO_URL = "https://github.com/" + GITHUB_OWNER + "/" + GITHUB_REPO;
    public static final String GITHUB_RELEASES_URL = GITHUB_REPO_URL + "/releases";
    public static final String GITHUB_API_LATEST_RELEASE =
            "https://api.github.com/repos/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases/latest";
    public static final String GITHUB_WEB_LATEST_RELEASE = GITHUB_RELEASES_URL + "/latest";

    private AppMeta() {}
}
