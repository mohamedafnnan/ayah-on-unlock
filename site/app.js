(function () {
  const root = document.documentElement;
  const savedTheme = localStorage.getItem("ayah-site-theme");
  const prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
  root.setAttribute("data-theme", savedTheme || (prefersDark ? "dark" : "light"));

  const themeToggle = document.getElementById("themeToggle");
  if (themeToggle) {
    themeToggle.addEventListener("click", () => {
      const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
      root.setAttribute("data-theme", next);
      localStorage.setItem("ayah-site-theme", next);
    });
  }

  // Interactive phone wallpaper preview
  const phoneScreen = document.getElementById("phoneScreen");
  const swatches = document.querySelectorAll(".swatch");
  swatches.forEach((btn) => {
    btn.addEventListener("click", () => {
      const preset = btn.getAttribute("data-preset");
      if (phoneScreen && preset) {
        phoneScreen.setAttribute("data-preset", preset);
      }
      swatches.forEach((s) => {
        const active = s === btn;
        s.classList.toggle("is-active", active);
        s.setAttribute("aria-pressed", String(active));
      });
    });
  });

  const translations = {
    en: "In the name of Allah, the Entirely Merciful, the Especially Merciful.",
    ml: "പരമകാരുണികനും കരുണാനിധിയുമായ അല്ലാഹുവിന്റെ തിരുനാമത്തില്‍"
  };
  const previewText = document.getElementById("previewTranslation");
  const langButtons = document.querySelectorAll(".lang-btn");
  langButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const lang = btn.getAttribute("data-lang") || "en";
      if (previewText) {
        previewText.textContent = translations[lang] || translations.en;
        previewText.classList.toggle("is-ml", lang === "ml");
      }
      langButtons.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", String(active));
      });
    });
  });

  // Install guide tab switcher
  const installTabs = document.querySelectorAll(".install-tab");
  const panels = {
    android: document.getElementById("panel-android"),
    ios: document.getElementById("panel-ios")
  };
  installTabs.forEach((tab) => {
    tab.addEventListener("click", () => {
      const target = tab.getAttribute("data-platform");
      installTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle("is-active", active);
        t.setAttribute("aria-selected", String(active));
      });
      Object.entries(panels).forEach(([key, panel]) => {
        if (!panel) return;
        const active = key === target;
        panel.hidden = !active;
        panel.classList.toggle("is-active", active);
      });
    });
  });

  // Hydrate latest GitHub Release sizes & timestamps
  const metaEl = document.getElementById("releaseMeta");
  const apkBtn = document.getElementById("apkDownloadBtn");
  const ipaBtn = document.getElementById("ipaDownloadBtn");

  function fmtSize(bytes) {
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  fetch("https://api.github.com/repos/mohamedafnnan/ayah-on-unlock/releases/tags/latest")
    .then((res) => (res.ok ? res.json() : null))
    .then((release) => {
      if (!release || !Array.isArray(release.assets)) return;
      const apk = release.assets.find((a) => a.name.endsWith(".apk"));
      const ipa = release.assets.find((a) => a.name.endsWith(".ipa"));
      const parts = [];
      if (apk) {
        if (apkBtn) apkBtn.href = apk.browser_download_url;
        parts.push(`Android ${fmtSize(apk.size)}`);
      }
      if (ipa) {
        if (ipaBtn) ipaBtn.href = ipa.browser_download_url;
        parts.push(`iOS ${fmtSize(ipa.size)}`);
      }
      if (release.published_at) {
        const date = new Date(release.published_at).toLocaleDateString(undefined, {
          year: "numeric",
          month: "short",
          day: "numeric"
        });
        parts.push(`Updated ${date}`);
      }
      if (metaEl && parts.length > 0) {
        metaEl.innerHTML = `${parts.join(" · ")} · <a href="${release.html_url}">Release page</a> · <a href="https://github.com/mohamedafnnan/ayah-on-unlock/actions">Build status</a>`;
      }
    })
    .catch(() => {
      // Keep default direct release URLs quietly
    });
})();
