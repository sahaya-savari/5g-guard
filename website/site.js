// Shared progressive enhancement for 5G Guard static pages.
(() => {
  // Homepage screenshot lightbox
  const initLightbox = () => {
    const dialog = document.getElementById("shot-lightbox");
    const cards = Array.from(document.querySelectorAll(".shot-card"));
    if (!dialog || typeof dialog.showModal !== "function" || !cards.length) return;
    const stageEl = document.getElementById("lightbox-stage");
    const titleEl = document.getElementById("lightbox-title");
    const descEl = document.getElementById("lightbox-desc");
    const countEl = document.getElementById("lightbox-count");
    let current = 0;

    const show = (index) => {
      current = (index + cards.length) % cards.length;
      const card = cards[current];
      const img = card.querySelector("img");
      const title = card.querySelector("h3");
      const desc = card.querySelector("figcaption p");
      const preview = document.createElement("img");
      preview.className = "lightbox-img";
      preview.src = img.currentSrc || img.src;
      preview.alt = img.alt;
      stageEl.replaceChildren(preview);
      titleEl.textContent = title ? title.textContent : "";
      descEl.textContent = desc ? desc.textContent : "";
      countEl.textContent = `${current + 1} / ${cards.length}`;
    };

    cards.forEach((card, idx) => {
      const img = card.querySelector("img");
      if (!img) return;
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "shot-trigger";
      const label = card.querySelector("h3")?.textContent || "screenshot";
      btn.setAttribute("aria-label", `Inspect ${label} larger`);
      img.parentNode.insertBefore(btn, img);
      btn.appendChild(img);
      btn.addEventListener("click", () => {
        show(idx);
        dialog.showModal();
      });
    });

    document.getElementById("lightbox-close")?.addEventListener("click", () => dialog.close());
    document.getElementById("lightbox-prev")?.addEventListener("click", () => show(current - 1));
    document.getElementById("lightbox-next")?.addEventListener("click", () => show(current + 1));
    dialog.addEventListener("click", (e) => {
      if (e.target === dialog) dialog.close();
    });
    dialog.addEventListener("keydown", (e) => {
      if (e.key === "ArrowLeft") {
        e.preventDefault();
        show(current - 1);
      } else if (e.key === "ArrowRight") {
        e.preventDefault();
        show(current + 1);
      }
    });
  };

  // Download page copy buttons with accurate per-button feedback
  const initCopyButtons = () => {
    const status = document.getElementById("copy-status");
    const buttons = document.querySelectorAll("[data-copy-target]");
    if (!buttons.length || !status) return;
    buttons.forEach((btn) => {
      const originalLabel = btn.textContent;
      const itemLabel = btn.getAttribute("data-copy-label") || "Value";
      let resetTimer;
      btn.addEventListener("click", async () => {
        const el = document.getElementById(btn.getAttribute("data-copy-target"));
        if (!el) return;
        clearTimeout(resetTimer);
        try {
          await navigator.clipboard.writeText(el.textContent.trim());
          status.textContent = `${itemLabel} copied to clipboard.`;
          btn.dataset.copied = "true";
          btn.textContent = "Copied";
          resetTimer = setTimeout(() => {
            delete btn.dataset.copied;
            btn.textContent = originalLabel;
          }, 2500);
        } catch {
          status.textContent = itemLabel.includes("SHA-256")
            ? "Select and copy the SHA-256 text above."
            : `Select and copy the ${itemLabel} above.`;
        }
      });
    });
  };

  // FAQ live search with open/closed state restoration on clear
  const initFaq = () => {
    const input = document.getElementById("faq-search");
    const toggleBtn = document.getElementById("faq-toggle-all");
    const clearBtn = document.getElementById("faq-clear");
    const count = document.getElementById("faq-count");
    const empty = document.getElementById("faq-empty");
    const items = Array.from(document.querySelectorAll(".faq-list details"));
    if (!input || !items.length) return;

    let wasSearching = false;
    let savedOpenState = items.map((d) => d.open);

    const updateToggle = () => {
      const visible = items.filter((d) => !d.hidden);
      const allOpen = visible.length > 0 && visible.every((d) => d.open);
      toggleBtn.textContent = allOpen ? "Collapse all" : "Expand all";
      toggleBtn.disabled = visible.length === 0;
    };

    const filter = () => {
      const q = input.value.trim().toLowerCase();
      const isSearching = q.length > 0;

      if (isSearching && !wasSearching) {
        savedOpenState = items.map((d) => d.open);
      }

      let shown = 0;
      items.forEach((d, idx) => {
        const hit = !isSearching || d.textContent.toLowerCase().includes(q);
        d.hidden = !hit;
        if (hit) {
          shown++;
          if (isSearching) d.open = true;
        }
        if (!isSearching && wasSearching) {
          d.open = savedOpenState[idx];
        }
      });

      wasSearching = isSearching;
      clearBtn.hidden = !isSearching;
      empty.hidden = shown > 0;
      count.textContent = isSearching
        ? `Showing ${shown} of ${items.length} questions`
        : `Showing ${items.length} questions`;
      updateToggle();
    };

    input.addEventListener("input", filter);
    clearBtn.addEventListener("click", () => {
      input.value = "";
      filter();
      input.focus();
    });
    toggleBtn.addEventListener("click", () => {
      const visible = items.filter((d) => !d.hidden);
      const openNext = !visible.every((d) => d.open);
      visible.forEach((d) => {
        d.open = openNext;
      });
      if (!wasSearching) {
        savedOpenState = items.map((d) => d.open);
      }
      updateToggle();
    });
    items.forEach((d) => d.addEventListener("toggle", updateToggle));
  };

  // Features category filter pills
  const initFeatureFilters = () => {
    const pills = document.querySelectorAll(".filter-pill");
    const cards = document.querySelectorAll(".feature-card[data-category]");
    if (!pills.length || !cards.length) return;
    pills.forEach((pill) => {
      pill.addEventListener("click", () => {
        const cat = pill.getAttribute("data-filter");
        pills.forEach((p) => p.setAttribute("aria-pressed", String(p === pill)));
        cards.forEach((c) => {
          c.hidden = cat !== "all" && c.getAttribute("data-category") !== cat;
        });
      });
    });
  };

  initLightbox();
  initCopyButtons();
  initFaq();
  initFeatureFilters();
})();
