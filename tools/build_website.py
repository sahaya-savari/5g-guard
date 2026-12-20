"""Validate and stage only the static 5G Guard website files."""

from html.parser import HTMLParser
from html import unescape
from pathlib import Path
from shutil import copyfile
from urllib.parse import unquote, urljoin, urlsplit
import argparse
import json
import re
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "website"
BASE = "https://sahaya-savari.github.io/5g-guard/"
PAGES = {
    "index.html": "",
    "download/index.html": "download/",
    "features/index.html": "features/",
    "faq/index.html": "faq/",
    "privacy/index.html": "privacy/",
    "terms/index.html": "terms/",
    "license/index.html": "license/",
    "project/index.html": "project/",
}
SCREENSHOTS = {
    "assets/screenshots/home-monitoring.webp",
    "assets/screenshots/activity-overview.webp",
    "assets/screenshots/app-data-usage.webp",
    "assets/screenshots/incident-history.webp",
    "assets/screenshots/speed-test.webp",
    "assets/screenshots/settings-dark.webp",
}
FILES = {*PAGES, *SCREENSHOTS, "styles.css", "clean-url.js", "site.js", "sitemap.xml", "robots.txt", "404.html",
         "privacy.html", "terms.html", "assets/app-icon.png", "assets/social-preview.png", "assets/mit-license.txt"}


class Page(HTMLParser):
    def __init__(self, source):
        super().__init__()
        self.ids = set()
        self.references = []
        self.canonicals = []
        self.descriptions = []
        self.csps = []
        self.apple_icons = []
        self.inline_scripts = 0
        self.nav_links = []
        self.footer_links = []
        self._in_nav = False
        self._in_footer_group = False
        self._in_script = False
        self._script_is_exec = False
        self.feed(source)

    def handle_starttag(self, tag, attributes):
        attrs = dict(attributes)
        if element_id := attrs.get("id"):
            if element_id in self.ids:
                raise ValueError(f"Duplicate ID: {element_id}")
            self.ids.add(element_id)
        if tag == "link" and attrs.get("rel") == "canonical":
            self.canonicals.append(attrs.get("href"))
        if tag == "link" and attrs.get("rel") == "apple-touch-icon":
            self.apple_icons.append(attrs.get("href"))
        if tag == "meta" and attrs.get("name") == "description":
            self.descriptions.append(attrs.get("content"))
        if tag == "meta" and (attrs.get("http-equiv") or "").lower() == "content-security-policy":
            self.csps.append(attrs.get("content"))
        if tag == "nav":
            cls = attrs.get("class", "").split()
            if "primary-nav" in cls:
                self._in_nav = True
            elif "footer-group" in cls:
                self._in_footer_group = True
        if tag == "a" and attrs.get("href"):
            if self._in_nav:
                self.nav_links.append(attrs["href"])
            elif self._in_footer_group:
                self.footer_links.append(attrs["href"])
        if tag == "script":
            self._in_script = True
            script_type = (attrs.get("type") or "").lower()
            self._script_is_exec = (not attrs.get("src")) and script_type in ("", "text/javascript", "application/javascript", "module")
        self.references.extend(attrs[k] for k in ("href", "src") if attrs.get(k))

    def handle_data(self, data):
        if self._in_script and self._script_is_exec and data.strip():
            self.inline_scripts += 1

    def handle_endtag(self, tag):
        if tag == "nav":
            self._in_nav = False
            self._in_footer_group = False
        if tag == "script":
            self._in_script = False
            self._script_is_exec = False


def normalize_link(page_name, href):
    if urlsplit(href).scheme or href.startswith("//"):
        return href
    resolved = urlsplit(urljoin("https://local.test/" + page_name, href))
    path = unquote(resolved.path.lstrip("/"))
    if path in ("", "index.html"):
        return "./"
    return path.rstrip("/")


def validate():
    for path in FILES:
        file = SOURCE / path
        if not file.is_file() or not file.stat().st_size:
            raise ValueError(f"Missing or empty site file: {path}")

    pages = {name: Page((SOURCE / name).read_text(encoding="utf-8")) for name in PAGES}
    expected_urls = {BASE + route for route in PAGES.values()}
    descriptions = set()
    ref_nav = None
    ref_footer = None
    for name, page in pages.items():
        if page.canonicals != [BASE + PAGES[name]]:
            raise ValueError(f"Incorrect canonical URL: {name}")
        if len(page.descriptions) != 1 or not page.descriptions[0] or page.descriptions[0] in descriptions:
            raise ValueError(f"Missing or duplicate description: {name}")
        if len(page.csps) != 1 or not page.csps[0]:
            raise ValueError(f"Missing Content-Security-Policy meta tag: {name}")
        if len(page.apple_icons) != 1 or not page.apple_icons[0]:
            raise ValueError(f"Missing apple-touch-icon link: {name}")
        if page.inline_scripts:
            raise ValueError(f"Unexpected inline executable script block: {name}")
        norm_nav = [normalize_link(name, h) for h in page.nav_links]
        norm_footer = [normalize_link(name, h) for h in page.footer_links]
        if ref_nav is None:
            ref_nav = norm_nav
            ref_footer = norm_footer
        else:
            if norm_nav != ref_nav:
                raise ValueError(f"Header primary-nav mismatch on {name}: {norm_nav} != {ref_nav}")
            if norm_footer != ref_footer:
                raise ValueError(f"Footer links mismatch on {name}: {norm_footer} != {ref_footer}")
        descriptions.add(page.descriptions[0])
        for reference in page.references:
            if urlsplit(reference).scheme or reference.startswith("//"):
                continue
            if reference.startswith("/"):
                raise ValueError(f"Root-relative reference would break project hosting: {name}: {reference}")
            resolved = urlsplit(urljoin("https://local.test/" + name, reference))
            target = unquote(resolved.path.lstrip("/"))
            if resolved.path.endswith("/"):
                target += "index.html"
            elif target + "/index.html" in PAGES:
                target += "/index.html"
            if target not in FILES or (resolved.fragment and (target not in pages or resolved.fragment not in pages[target].ids)):
                raise ValueError(f"Broken site link: {name}: {reference}")

    sitemap = ET.parse(SOURCE / "sitemap.xml").getroot()
    if {node.text for node in sitemap.findall(".//{*}loc")} != expected_urls:
        raise ValueError("Sitemap URLs do not match the page canonicals")

    faq_html = (SOURCE / "faq/index.html").read_text(encoding="utf-8")
    faq_ld_match = re.search(r'<script type="application/ld\+json">(.*?)</script>', faq_html, re.S)
    if not faq_ld_match:
        raise ValueError("faq/index.html missing FAQPage JSON-LD structured data")
    faq_ld = json.loads(faq_ld_match.group(1))
    if faq_ld.get("@type") != "FAQPage":
        raise ValueError("faq/index.html JSON-LD @type must be FAQPage")
    strip_html = lambda s: unescape(re.sub(r"<[^>]+>", "", s)).strip()
    html_faqs = [(strip_html(q), strip_html(a))
                 for q, a in re.findall(r"<details><summary>(.*?)</summary><p>(.*?)</p></details>", faq_html, re.S)]
    ld_faqs = [(item["name"], item["acceptedAnswer"]["text"]) for item in faq_ld.get("mainEntity", [])]
    if ld_faqs != html_faqs:
        raise ValueError(f"faq/index.html FAQPage JSON-LD does not match visible FAQ items ({len(ld_faqs)} vs {len(html_faqs)})")

    meta_file = ROOT / "release-metadata.json"
    if not meta_file.is_file():
        raise ValueError("Missing mandatory release-metadata.json")
    meta = json.loads(meta_file.read_text(encoding="utf-8"))
    status = meta.get("releaseStatus", "published")
    if status not in ("preparing", "published"):
        raise ValueError(f"release-metadata.json invalid releaseStatus: {status!r}")
    required_str = (
        "productName", "packageId", "versionName", "tag", "releaseDate", "minAndroid",
        "license", "maintainer", "sourceCommit", "githubRepo", "gitlabRepo", "websiteUrl",
        "releaseUrl", "apkUrl", "aabUrl", "checksumsUrl", "apkSizeDisplay", "aabSizeDisplay",
        "apkSha256", "aabSha256", "certSha256",
    )
    for field in required_str:
        if not isinstance(meta.get(field), str) or not meta[field].strip():
            raise ValueError(f"release-metadata.json invalid or missing string field: {field}")
    for int_field in ("versionCode", "targetSdk"):
        if not isinstance(meta.get(int_field), int) or meta[int_field] <= 0:
            raise ValueError(f"release-metadata.json invalid integer field: {int_field}")
    for size_field in ("apkSizeBytes", "aabSizeBytes"):
        if not isinstance(meta.get(size_field), int) or (status == "published" and meta[size_field] <= 0) or meta[size_field] < 0:
            raise ValueError(f"release-metadata.json invalid size field: {size_field}")
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", meta["releaseDate"]):
        raise ValueError("release-metadata.json releaseDate must be YYYY-MM-DD")
    for url_field in ("websiteUrl", "releaseUrl", "apkUrl", "aabUrl", "checksumsUrl"):
        if not meta[url_field].startswith("https://"):
            raise ValueError(f"release-metadata.json {url_field} must use https://")
    for hex_field in ("apkSha256", "aabSha256", "certSha256"):
        val = meta[hex_field]
        if hex_field == "certSha256" or status == "published":
            if not re.fullmatch(r"[0-9a-f]{64}", val):
                raise ValueError(f"release-metadata.json {hex_field} must be 64-char lowercase hex")
        elif val != "pending" and not re.fullmatch(r"[0-9a-f]{64}", val):
            raise ValueError(f"release-metadata.json {hex_field} must be 'pending' or 64-char lowercase hex")
    if meta["tag"] != f"v{meta['versionName']}":
        raise ValueError("release-metadata.json tag must match v<versionName>")

    dl_text = (SOURCE / "download/index.html").read_text(encoding="utf-8")
    home_text = (SOURCE / "index.html").read_text(encoding="utf-8")
    readme_text = (ROOT / "README.md").read_text(encoding="utf-8")
    if status == "published":
        for key in ("versionName", "apkUrl", "apkSha256", "aabSha256", "certSha256", "apkSizeDisplay", "aabSizeDisplay"):
            val = str(meta[key])
            if val not in dl_text:
                raise ValueError(f"download/index.html missing release-metadata {key}: {val}")
        for key in ("versionName", "apkUrl", "apkSha256", "aabSha256", "certSha256"):
            val = str(meta[key])
            if val not in readme_text:
                raise ValueError(f"README.md missing release-metadata {key}: {val}")
        if str(meta["apkUrl"]) not in home_text or str(meta["versionName"]) not in home_text:
            raise ValueError("index.html missing current release-metadata version/apkUrl")
    else:
        for key in ("versionName", "certSha256"):
            val = str(meta[key])
            if val not in dl_text:
                raise ValueError(f"download/index.html missing preparing-state metadata {key}: {val}")
            if val not in readme_text:
                raise ValueError(f"README.md missing preparing-state metadata {key}: {val}")
        if str(meta["versionName"]) not in home_text:
            raise ValueError("index.html missing current versionName")
        for site_file in (ROOT / "README.md", *(SOURCE / p for p in PAGES), SOURCE / "404.html"):
            txt = site_file.read_text(encoding="utf-8")
            if "v2.0.1" in txt or "/releases/download/" in txt:
                raise ValueError(f"Stale release link or unpublished download URL while releaseStatus='preparing' in {site_file.relative_to(ROOT)}")

    not_found = (SOURCE / "404.html").read_text(encoding="utf-8")
    if f'<base href="{BASE}">' not in not_found:
        raise ValueError("404.html must include project-root <base> tag for nested GitHub Pages paths")
    nf_page = Page(not_found)
    if len(nf_page.csps) != 1 or not nf_page.csps[0]:
        raise ValueError("Missing Content-Security-Policy meta tag: 404.html")
    if len(nf_page.apple_icons) != 1 or not nf_page.apple_icons[0]:
        raise ValueError("Missing apple-touch-icon link: 404.html")
    if nf_page.inline_scripts:
        raise ValueError("Unexpected inline executable script block: 404.html")
    if [normalize_link("404.html", h) for h in nf_page.nav_links] != ref_nav:
        raise ValueError("Header primary-nav mismatch on 404.html")
    if [normalize_link("404.html", h) for h in nf_page.footer_links] != ref_footer:
        raise ValueError("Footer links mismatch on 404.html")
    robots = (SOURCE / "robots.txt").read_text(encoding="utf-8")
    if f"Sitemap: {BASE}sitemap.xml" not in robots:
        raise ValueError("robots.txt missing expected Sitemap directive")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default="build/website-dist")
    args = parser.parse_args()
    output = (ROOT / args.out).resolve()
    if output == SOURCE or ROOT not in output.parents:
        raise ValueError("Output must be a separate directory inside the repository")
    validate()
    if output.exists() and any(file.is_file() and file.relative_to(output).as_posix() not in FILES
                               for file in output.rglob("*")):
        raise ValueError("Output contains unrelated files. Choose a clean directory.")
    for relative in sorted(FILES):
        target = output / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        copyfile(SOURCE / relative, target)
    print(f"Production site ready: {len(PAGES)} pages, {len(FILES)} files, {output.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
