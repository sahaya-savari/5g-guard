# Google Search Console Verification & Sitemap Guide

Follow these steps manually when you have Google Search Console access for `https://sahaya-savari.github.io/5g-guard/`:

1. Open [Google Search Console](https://search.google.com/search-console) and select **Add property** -> **URL prefix**: `https://sahaya-savari.github.io/5g-guard/`.
2. Choose **HTML tag** or **HTML file** verification:
   - If using **HTML tag**, add the `<meta name="google-site-verification" content="..." />` tag to `website/index.html` and deploy via `website-pages.yml`.
   - If using **HTML file**, add the verification file to `website/` and add its filename to `FILES` in `tools/build_website.py`.
3. After ownership is verified, open **Sitemaps** in Search Console and submit:
   `https://sahaya-savari.github.io/5g-guard/sitemap.xml`
4. Use **URL Inspection** on the homepage and `/download/` to confirm canonical URLs (`https://sahaya-savari.github.io/5g-guard/` and `.../download/`) and `SoftwareApplication` structured data are recognized without errors.
