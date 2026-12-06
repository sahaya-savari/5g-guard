// Static Pages hosts serve directory indexes with a trailing slash.
// Keep that directory as the link base while displaying a clean address.
(() => {
  if (location.protocol !== "http:" && location.protocol !== "https:") return;
  if (!/\/(features|faq|download|privacy|terms|license|project)\/$/.test(location.pathname)) return;

  const base = document.createElement("base");
  base.href = new URL(location.pathname, location.origin).href;
  document.head.prepend(base);
  history.replaceState(history.state, "", location.pathname.slice(0, -1) + location.search + location.hash);
})();
