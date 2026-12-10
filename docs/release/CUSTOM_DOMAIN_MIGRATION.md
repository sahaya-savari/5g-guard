# Optional Custom Domain Migration Plan (`5gguard.sahayasavari.dev`)

This document describes how to optionally migrate the official website from `https://sahaya-savari.github.io/5g-guard/` to `https://5gguard.sahayasavari.dev/` (under `sahayasavari.dev`) when explicitly approved. **Do not activate DNS or custom domain settings without approval.**

## 1. Cloudflare DNS
1. Add a `CNAME` record in Cloudflare DNS for `5gguard` pointing to `sahaya-savari.github.io`.
2. Set SSL/TLS mode to **Full (strict)** once GitHub Pages provisions the TLS certificate.
3. Keep DNS-only (grey cloud) initially during GitHub domain verification, then enable proxying if desired.

## 2. GitHub Pages Configuration
1. Add `website/CNAME` containing `5gguard.sahayasavari.dev` and include `CNAME` in `tools/build_website.py`'s `FILES` set.
2. In **Repository Settings > Pages**, set Custom domain to `5gguard.sahayasavari.dev` and enable **Enforce HTTPS**.

## 3. Website, SEO & Redirect Compatibility
1. Update `BASE` in `tools/build_website.py` to `https://5gguard.sahayasavari.dev/`.
2. Update `<link rel="canonical">`, `og:url`, `og:image`, `schema.org` `SoftwareApplication` URLs, `website/sitemap.xml`, and `website/robots.txt` to `https://5gguard.sahayasavari.dev/`.
3. Update `README.md` website links and `gh repo edit --homepage "https://5gguard.sahayasavari.dev/"`.
4. GitHub Pages automatically redirects `https://sahaya-savari.github.io/5g-guard/*` to `https://5gguard.sahayasavari.dev/*` once the custom domain is active, preserving existing links.
5. Re-verify the site in Google Search Console under the new `5gguard.sahayasavari.dev` property and submit the updated `sitemap.xml`.
