# VynVoice（灵语）官方网站

基于 **Astro + TypeScript + Tailwind CSS** 构建，自动部署至 GitHub Pages：

- 默认地址：https://lcy040109.github.io/VynVoice/
- 自动联动：`build-release.yml` 与 `sync-upstream.yml` 发布新版本后自动触发 `deploy-website.yml` 重新构建，同时前端下载中心实时同步 GitHub Releases API。

## 绑定自定义域名指南（已预留）

1. 在 `website/public/` 下新建 `CNAME` 文件，内容填写您的自定义域名（如 `vynvoice.example.com`）。
2. 在 GitHub 仓库 **Settings → Secrets and variables → Actions → Variables** 中新增两项变量：
   - `SITE_URL`：`https://vynvoice.example.com`
   - `BASE_PATH`：`/`
3. 在域名 DNS 服务商添加 `CNAME` 记录指向 `lcy040109.github.io`，并在仓库 **Settings → Pages** 中启用 Enforce HTTPS。

## 本地开发

```bash
cd website
npm install
npm run dev
npm run build
```
