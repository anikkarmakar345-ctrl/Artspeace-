(() => {
  const CFG = window.ARTSPACE_CONFIG || {};
  const PAGE_SIZE = 36;
  const BASE_PATH = (() => {
    const raw = document.querySelector('meta[name="artspace-base"]')?.getAttribute("content") || "";
    const trimmed = raw.trim().replace(/\/+$/, "");
    if (!trimmed || trimmed === "/") return "";
    return trimmed.startsWith("/") ? trimmed : `/${trimmed}`;
  })();

  const state = {
    catalog: [],
    catalogById: new Map(),
    filtered: [],
    selectedCategory: "All",
    search: "",
    shownCount: PAGE_SIZE
  };

  const els = {
    loadingView: document.getElementById("loadingView"),
    homeView: document.getElementById("homeView"),
    postView: document.getElementById("postView"),
    galleryGrid: document.getElementById("galleryGrid"),
    relatedGrid: document.getElementById("relatedGrid"),
    relatedSection: document.getElementById("relatedSection"),
    filterRow: document.getElementById("filterRow"),
    searchInput: document.getElementById("searchInput"),
    galleryCount: document.getElementById("galleryCount"),
    loadMoreBtn: document.getElementById("loadMoreBtn"),
    postImage: document.getElementById("postImage"),
    protectedFrame: document.getElementById("protectedFrame"),
    communityLockedStage: document.getElementById("communityLockedStage"),
    lockedPostTitle: document.getElementById("lockedPostTitle"),
    lockedPostSubtitle: document.getElementById("lockedPostSubtitle"),
    lockedBadges: document.getElementById("lockedBadges"),
    matureGate: document.getElementById("matureGate"),
    matureOpenAppBtn: document.getElementById("matureOpenAppBtn"),
    postCategory: document.getElementById("postCategory"),
    postTitle: document.getElementById("postTitle"),
    postCreator: document.getElementById("postCreator"),
    postCreatorInitial: document.getElementById("postCreatorInitial"),
    postDescription: document.getElementById("postDescription"),
    postLikes: document.getElementById("postLikes"),
    postSaves: document.getElementById("postSaves"),
    postStats: document.getElementById("postStats"),
    openInAppBtn: document.getElementById("openInAppBtn"),
    copyPostLinkBtn: document.getElementById("copyPostLinkBtn"),
    backToGalleryBtn: document.getElementById("backToGalleryBtn"),
    installModal: document.getElementById("installModal"),
    installOptionsList: document.getElementById("installOptionsList"),
    closeInstallModalBtn: document.getElementById("closeInstallModalBtn"),
    themeToggleBtn: document.getElementById("themeToggleBtn"),
    themeIconSun: document.getElementById("themeIconSun"),
    themeIconMoon: document.getElementById("themeIconMoon"),
    toast: document.getElementById("toast"),
    footerSupportWrap: document.getElementById("footerSupportWrap")
  };

  let toastTimer = null;

  function showToast(msg) {
    els.toast.textContent = msg;
    els.toast.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { els.toast.hidden = true; }, 2600);
  }

  // Prevent right-click / drag saving of protected preview artwork
  document.addEventListener("contextmenu", (e) => {
    if (e.target.closest(".protected-frame, .art-thumb-wrap")) {
      e.preventDefault();
      showToast("Open in Artspace app to save this post.");
    }
  });
  document.addEventListener("dragstart", (e) => {
    if (e.target.closest(".protected-frame, .art-thumb-wrap")) {
      e.preventDefault();
    }
  });

  // Theme management
  function applyTheme(theme) {
    document.documentElement.setAttribute("data-theme", theme);
    els.themeIconSun.hidden = theme === "light";
    els.themeIconMoon.hidden = theme === "dark";
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute("content", theme === "dark" ? "#0c0c10" : "#f6f4f2");
    try { localStorage.setItem("artspace_web_theme", theme); } catch (_) {}
  }

  function initTheme() {
    let saved = null;
    try { saved = localStorage.getItem("artspace_web_theme"); } catch (_) {}
    const prefersLight = window.matchMedia && window.matchMedia("(prefers-color-scheme: light)").matches;
    applyTheme(saved || (prefersLight ? "light" : "dark"));
    els.themeToggleBtn.addEventListener("click", () => {
      const cur = document.documentElement.getAttribute("data-theme");
      applyTheme(cur === "dark" ? "light" : "dark");
    });
  }

  // Route parsing: {BASE_PATH}/post/{id}, {BASE_PATH}/p/{id}, or ?post={id}
  function parsePostRoute() {
    let path = window.location.pathname || "/";
    if (BASE_PATH && path.startsWith(BASE_PATH)) {
      path = path.slice(BASE_PATH.length) || "/";
    }
    const params = new URLSearchParams(window.location.search);

    const match = path.match(/^\/(?:post|p)\/([^/?#]+)/i);
    if (match) {
      return {
        postId: decodeURIComponent(match[1]),
        params
      };
    }

    const qId = params.get("post");
    if (qId) {
      return { postId: qId, params };
    }
    return { postId: null, params };
  }

  function buildPostPath(id) {
    return `${BASE_PATH}/post/${encodeURIComponent(id)}`;
  }

  function buildAppDeepLink(id) {
    const scheme = CFG.appScheme || "artspace";
    return `${scheme}://post/${encodeURIComponent(id)}`;
  }

  function safeUrl(url) {
    if (!url || typeof url !== "string") return "";
    try {
      const parsed = new URL(url, window.location.origin);
      return (parsed.protocol === "https:" || parsed.protocol === "http:") ? parsed.toString() : "";
    } catch (_) {
      return "";
    }
  }

  // Install modal wired to config.js + live GitHub latest release APK lookup
  let resolvedLatestApkUrl = "";
  let latestApkFetchStarted = false;

  function fetchLatestReleaseApkUrl() {
    if (latestApkFetchStarted) return;
    latestApkFetchStarted = true;
    fetch("https://api.github.com/repos/anikkarmakar345-ctrl/Artspeace-/releases/latest", {
      headers: { Accept: "application/vnd.github+json" }
    })
      .then((res) => (res.ok ? res.json() : null))
      .then((release) => {
        if (!release || !Array.isArray(release.assets)) return;
        const apk = release.assets.find(
          (a) => typeof a.name === "string" && a.name.toLowerCase().endsWith(".apk")
        );
        const url = apk && safeUrl(apk.browser_download_url);
        if (url && url !== resolvedLatestApkUrl) {
          resolvedLatestApkUrl = url;
          renderInstallOptions();
        }
      })
      .catch(() => {});
  }

  function renderInstallOptions() {
    fetchLatestReleaseApkUrl();
    const dl = CFG.downloads || {};
    const apkUrl = resolvedLatestApkUrl || safeUrl(dl.androidApkUrl);
    const options = [
      {
        title: "Google Play Store",
        subtitle: "Recommended automatic updates for Android",
        url: safeUrl(dl.googlePlayUrl),
        tag: dl.googlePlayUrl ? "Install" : "Coming soon"
      },
      {
        title: "Direct Android APK",
        subtitle: "Install directly from Artspace releases",
        url: apkUrl,
        tag: apkUrl ? "Download APK" : "Coming soon"
      },
      {
        title: "Other Platforms",
        subtitle: "Alternative stores and future releases",
        url: safeUrl(dl.otherPlatformUrl),
        tag: dl.otherPlatformUrl ? "Open" : "Coming soon"
      }
    ];

    els.installOptionsList.innerHTML = "";
    options.forEach((opt) => {
      if (opt.url) {
        const a = document.createElement("a");
        a.className = "install-option";
        a.href = opt.url;
        a.target = "_blank";
        a.rel = "noopener noreferrer";
        a.innerHTML = `
          <div>
            <strong>${escapeHtml(opt.title)}</strong>
            <span>${escapeHtml(opt.subtitle)}</span>
          </div>
          <span class="install-tag">${escapeHtml(opt.tag)}</span>
        `;
        els.installOptionsList.appendChild(a);
      } else {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "install-option";
        btn.innerHTML = `
          <div style="text-align:left">
            <strong>${escapeHtml(opt.title)}</strong>
            <span>${escapeHtml(opt.subtitle)}</span>
          </div>
          <span class="install-tag soon">${escapeHtml(opt.tag)}</span>
        `;
        btn.addEventListener("click", () => {
          showToast(`${opt.title} link can be added in config.js once published.`);
        });
        els.installOptionsList.appendChild(btn);
      }
    });
  }

  function openInstallModal() {
    renderInstallOptions();
    els.installModal.hidden = false;
  }

  function closeInstallModal() {
    els.installModal.hidden = true;
  }

  function escapeHtml(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function createCard(item) {
    const a = document.createElement("a");
    a.className = "art-card";
    a.href = buildPostPath(item.id);
    a.addEventListener("click", (e) => {
      e.preventDefault();
      navigateToPost(item.id);
    });

    const wrap = document.createElement("div");
    wrap.className = "art-thumb-wrap";
    wrap.style.aspectRatio = String(Math.max(0.56, Math.min(1.78, Number(item.r) || 0.78)));

    const img = document.createElement("img");
    img.src = safeUrl(item.u);
    img.alt = item.t || "Artwork";
    img.loading = "lazy";
    img.decoding = "async";
    img.draggable = false;

    const shield = document.createElement("div");
    shield.className = "image-shield";

    wrap.appendChild(img);
    wrap.appendChild(shield);

    const meta = document.createElement("div");
    meta.className = "art-meta";
    const h3 = document.createElement("h3");
    h3.textContent = item.t || "Untitled Study";
    const p = document.createElement("p");
    p.textContent = `${item.c || "Artist"} · ${item.k || "Artwork"}`;
    meta.appendChild(h3);
    meta.appendChild(p);

    a.appendChild(wrap);
    a.appendChild(meta);
    return a;
  }

  function renderFilters() {
    const cats = ["All", "Sketches", "Anime Art", "Illustrations", "Wallpapers", "Digital Paintings", "Photography", "Nature Art"];
    els.filterRow.innerHTML = "";
    cats.forEach((cat) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "chip" + (state.selectedCategory === cat ? " active" : "");
      btn.textContent = cat === "Illustrations" ? "Watercolor & Illustrations" : (cat === "Anime Art" ? "Anime Wallpapers" : cat);
      btn.setAttribute("role", "tab");
      btn.setAttribute("aria-selected", String(state.selectedCategory === cat));
      btn.addEventListener("click", () => {
        state.selectedCategory = cat;
        state.shownCount = PAGE_SIZE;
        renderFilters();
        applyGalleryFilter();
      });
      els.filterRow.appendChild(btn);
    });
  }

  function applyGalleryFilter() {
    const q = state.search.trim().toLowerCase();
    state.filtered = state.catalog.filter((item) => {
      if (state.selectedCategory !== "All" && item.k !== state.selectedCategory) {
        return false;
      }
      if (!q) return true;
      const haystack = `${item.t || ""} ${item.c || ""} ${item.k || ""} ${item.d || ""}`.toLowerCase();
      return haystack.includes(q);
    });
    renderGalleryGrid();
  }

  function renderGalleryGrid() {
    const visible = state.filtered.slice(0, state.shownCount);
    els.galleryGrid.innerHTML = "";
    visible.forEach((item) => els.galleryGrid.appendChild(createCard(item)));
    els.galleryCount.textContent = `${state.filtered.length.toLocaleString()} artwork${state.filtered.length === 1 ? "" : "s"}`;
    els.loadMoreBtn.hidden = state.shownCount >= state.filtered.length;
  }

  function renderHome() {
    document.title = "Artspace — Discover, Share & Collect Art";
    els.loadingView.hidden = true;
    els.postView.hidden = true;
    els.homeView.hidden = false;
    renderFilters();
    applyGalleryFilter();
  }

  function renderPost(postId, params) {
    els.loadingView.hidden = true;
    els.homeView.hidden = true;
    els.postView.hidden = false;

    const appLink = buildAppDeepLink(postId);
    els.openInAppBtn.href = appLink;
    els.matureOpenAppBtn.onclick = () => { window.location.href = appLink; };

    const curated = state.catalogById.get(postId);

    if (curated) {
      document.title = `${curated.t} — Artspace`;
      els.protectedFrame.hidden = false;
      els.communityLockedStage.hidden = true;
      els.matureGate.hidden = true;
      els.postStats.hidden = false;

      els.postImage.src = safeUrl(curated.u);
      els.postImage.alt = curated.t || "Shared artwork";
      els.postCategory.textContent = curated.k || "Artwork";
      els.postTitle.textContent = curated.t || "Untitled Study";
      els.postCreator.textContent = curated.c || "Artist";
      els.postCreatorInitial.textContent = (curated.c || "A").trim().charAt(0).toUpperCase();
      els.postDescription.textContent = curated.d || "Shared from the Artspace curated gallery.";
      els.postLikes.textContent = Number(curated.l || 0).toLocaleString();
      els.postSaves.textContent = Number(curated.s || 0).toLocaleString();

      const related = state.catalog
        .filter((x) => x.id !== curated.id && x.k === curated.k)
        .slice(0, 8);
      if (related.length > 0) {
        els.relatedGrid.innerHTML = "";
        related.forEach((item) => els.relatedGrid.appendChild(createCard(item)));
        els.relatedSection.hidden = false;
      } else {
        els.relatedSection.hidden = true;
      }
    } else {
      // Community / user-uploaded post: never expose raw original media outside the app
      const title = (params.get("t") || "Shared Artspace Post").slice(0, 120);
      const creator = (params.get("c") || "Artspace Creator").slice(0, 60);
      const category = (params.get("k") || "Community").slice(0, 40);
      const isMature = params.get("m") === "1";
      const isVideo = params.get("v") === "1";

      document.title = `${title} — Artspace`;
      els.protectedFrame.hidden = true;
      els.communityLockedStage.hidden = false;
      els.matureGate.hidden = !isMature;
      els.postStats.hidden = true;

      els.lockedPostTitle.textContent = isVideo ? "Shared Artspace Video" : "Protected Artspace Post";
      els.lockedPostSubtitle.textContent =
        "To keep creator uploads safe, Artspace shares links instead of direct picture files. Open this link in the Artspace app to view the full post.";

      els.lockedBadges.innerHTML = "";
      const b1 = document.createElement("span");
      b1.className = "meta-badge";
      b1.textContent = category;
      els.lockedBadges.appendChild(b1);
      if (isVideo) {
        const b2 = document.createElement("span");
        b2.className = "protected-badge";
        b2.textContent = "Video Post";
        els.lockedBadges.appendChild(b2);
      }

      els.postCategory.textContent = category;
      els.postTitle.textContent = title;
      els.postCreator.textContent = creator;
      els.postCreatorInitial.textContent = creator.trim().charAt(0).toUpperCase() || "A";
      els.postDescription.textContent =
        "This post was shared by link only. Tap \"Open in Artspace App\" above, or install Artspace to view full artwork, zoom, comment, and save it to collages.";

      const featured = state.catalog.slice(0, 8);
      if (featured.length > 0) {
        els.relatedGrid.innerHTML = "";
        featured.forEach((item) => els.relatedGrid.appendChild(createCard(item)));
        els.relatedSection.hidden = false;
      } else {
        els.relatedSection.hidden = true;
      }
    }

    window.scrollTo({ top: 0, behavior: "instant" });
  }

  function navigateToPost(postId) {
    history.pushState({}, "", buildPostPath(postId));
    renderRoute();
  }

  function navigateHome() {
    history.pushState({}, "", `${BASE_PATH}/`);
    renderRoute();
  }

  function renderRoute() {
    const { postId, params } = parsePostRoute();
    if (postId) {
      renderPost(postId, params);
    } else {
      renderHome();
    }
  }

  async function loadCatalog() {
    try {
      const resp = await fetch(`${BASE_PATH}/data/curated_artworks.json`);
      if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
      const items = await resp.json();
      state.catalog = Array.isArray(items) ? items : [];
      state.catalogById = new Map(state.catalog.map((x) => [x.id, x]));
    } catch (err) {
      console.warn("Failed to load curated catalog:", err);
      state.catalog = [];
      state.catalogById = new Map();
    }
  }

  function wireEvents() {
    window.addEventListener("popstate", renderRoute);
    document.getElementById("brandHomeLink").addEventListener("click", (e) => {
      e.preventDefault();
      navigateHome();
    });
    document.getElementById("navGalleryLink").addEventListener("click", (e) => {
      e.preventDefault();
      navigateHome();
      setTimeout(() => document.getElementById("gallery")?.scrollIntoView({ behavior: "smooth" }), 50);
    });
    els.backToGalleryBtn.addEventListener("click", navigateHome);

    els.copyPostLinkBtn.addEventListener("click", async () => {
      const url = window.location.href;
      try {
        await navigator.clipboard.writeText(url);
        showToast("Post link copied!");
      } catch (_) {
        showToast("Copy the link from your browser address bar.");
      }
    });

    ["headerInstallBtn", "heroInstallBtn", "postInstallBtn", "footerInstallBtn"].forEach((id) => {
      const btn = document.getElementById(id);
      if (btn) btn.addEventListener("click", openInstallModal);
    });

    els.closeInstallModalBtn.addEventListener("click", closeInstallModal);
    els.installModal.addEventListener("click", (e) => {
      if (e.target === els.installModal) closeInstallModal();
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && !els.installModal.hidden) closeInstallModal();
    });

    let searchTimer = null;
    els.searchInput.addEventListener("input", (e) => {
      state.search = e.target.value || "";
      clearTimeout(searchTimer);
      searchTimer = setTimeout(() => {
        state.shownCount = PAGE_SIZE;
        applyGalleryFilter();
      }, 150);
    });

    els.loadMoreBtn.addEventListener("click", () => {
      state.shownCount += PAGE_SIZE;
      renderGalleryGrid();
    });

    if (CFG.supportEmail) {
      els.footerSupportWrap.hidden = false;
      els.footerSupportWrap.innerHTML = `<a class="text-link" href="mailto:${encodeURIComponent(CFG.supportEmail)}">Support</a>`;
    }
  }

  async function boot() {
    initTheme();
    wireEvents();
    await loadCatalog();
    renderRoute();
  }

  boot();
})();
