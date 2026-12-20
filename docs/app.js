(() => {
  const GITHUB_REPO = "SCARLXRD-1/AKASHI-VERSE";
  const RELEASES_PAGE = `https://github.com/${GITHUB_REPO}/releases`;
  const LATEST_RELEASE_API = `https://api.github.com/repos/${GITHUB_REPO}/releases/latest`;

  const SCREENS = {
    "home-mobile": {
      src: "./assets/screens/home-mobile.png",
      alt: "Inicio móvil de HAVEN con portada destacada, módulos de nuevos capítulos de series y anime, filtros de cristal y barra inferior flotante",
      orientation: "portrait",
      title: "Inicio móvil con módulos Bento y acceso directo a estrenos",
      description:
        "Portada destacada con contraste controlado, módulos separados para nuevos capítulos de series y anime, filtros rápidos en cápsula y barra inferior flotante con cinco destinos esenciales.",
      points: [
        "Continuar viendo siempre prioritario para retomar en el minuto exacto.",
        "Un toque en cualquier capítulo nuevo abre directamente ese episodio.",
        "Tipografía Atkinson Hyperlegible legible incluso con escala de texto al 130 %."
      ],
      meta: ["Formato: Móvil vertical", "Material: Liquid Glass estático"]
    },
    "home-tv": {
      src: "./assets/screens/home-tv.png",
      alt: "Pantalla de inicio de HAVEN en Android TV mostrando matriz 2:1, tarjetas de series y anime y borde de foco cian para control remoto",
      orientation: "landscape",
      title: "Inicio Android TV con foco D-Pad cian de alto contraste",
      description:
        "Diseñada para distancia de sofá: matriz 2:1 con accesos compactos a estrenos, tarjetas horizontales 16:9 y borde de foco instantáneo en #00E5FF para saber siempre dónde está el mando.",
      points: [
        "Sin zoom ni desenfoque en tiempo real: fluida en Xiaomi MiTV y TV Box modestos.",
        "Riel lateral colapsable que no roba el foco del contenido.",
        "Escala de texto y cabecera adaptadas para lectura cómoda en televisor."
      ],
      meta: ["Formato: Android TV 16:9", "Navegación: D-Pad nativo"]
    },
    search: {
      src: "./assets/screens/search-mobile.png",
      alt: "Buscador predictivo de HAVEN con cápsula de búsqueda de cristal, pestañas por tipo, barra de Género, Año y Filtros y sugerencias rápidas",
      orientation: "portrait",
      title: "Buscador predictivo que responde letra por letra",
      description:
        "Cápsula unificada de cristal con sugerencias rápidas, pestañas por tipo de contenido y barra compacta de Género, Año y Filtros que mantiene visibles las coincidencias mientras escribes.",
      points: [
        "Predicciones instantáneas sin limpiar toda la pantalla en cada pulsación.",
        "Filtros secundarios ordenados con objetivos táctiles amplios.",
        "Compatible con búsqueda por voz y teclado de control remoto en TV."
      ],
      meta: ["Respuesta: Debounce 250 ms", "Filtros: Tipo, género y año"]
    },
    preview: {
      src: "./assets/screens/preview-mobile.png",
      alt: "Vista previa de HAVEN mostrando portada a pantalla completa, botón Ver ahora en cian, Mi lista, Episodios y sinopsis expandible",
      orientation: "portrait",
      title: "Vista previa directa con acciones claras y sinopsis legible",
      description:
        "Arte edge-to-edge sin recortar rostros, botón principal Ver ahora en cian junto a Mi lista y Episodios, y sinopsis condensada con expansión opcional para decidir en segundos.",
      points: [
        "Temporadas y partes unificadas respetando cada episodio original.",
        "Avances verificados solo cuando coinciden exactamente con la obra.",
        "Botones accesibles de 48 dp en móvil y foco compartido en TV."
      ],
      meta: ["Acciones: Ver ahora · Mi lista · Episodios", "Contraste: WCAG AA+"]
    },
    settings: {
      src: "./assets/screens/settings-mobile.png",
      alt: "Pantalla de Ajustes Bento de HAVEN con seis módulos de cristal para Perfil, Reproducción 4K, Audio y subtítulos, Apariencia, Conexión HTTPS y Biblioteca",
      orientation: "portrait",
      title: "Ajustes Bento claros, perfiles locales y actualizaciones internas",
      description:
        "Cada apartado agrupado en un panel Bento limpio: perfiles locales aislados, techo de calidad real (hasta 4K compatible), idioma preferido por tipo, apariencia, biblioteca y actualizaciones directas desde GitHub.",
      points: [
        "Hasta cinco perfiles locales con historial y favoritos separados.",
        "Control granular de idioma, subtítulos y techo de resolución por título o general.",
        "Comprobación, descarga y verificación SHA-256 de nuevos APK dentro de la app."
      ],
      meta: ["Módulos: 7 apartados", "Privacidad: Datos 100 % locales"]
    },
    player: {
      src: "./assets/screens/player-landscape.png",
      alt: "Reproductor nativo Media3 de HAVEN en horizontal con controles de audio, subtítulos CC, velocidad, barra de progreso cian y resolución",
      orientation: "landscape",
      title: "Reproductor nativo Media3 con control total de audio y calidad",
      description:
        "Reproducción directa en ExoPlayer sin navegadores intermedios. Permite cambiar pista de audio, subtítulos, velocidad y resolución compatible manteniendo exactamente tu minuto y estado de pausa.",
      points: [
        "Resolución real detectada del stream sin prometer calidades inexistentes.",
        "Aviso de siguiente episodio a 85 segundos del final con opción de ver créditos.",
        "Temporizador de apagado y diagnóstico copiable sin exponer enlaces internos."
      ],
      meta: ["Motor: AndroidX Media3", "Formatos: HLS .m3u8 · MP4"]
    }
  };

  function setupMobileMenu() {
    const toggle = document.getElementById("menu-toggle");
    const drawer = document.getElementById("mobile-drawer");
    if (!toggle || !drawer) return;

    function setOpen(isOpen) {
      toggle.setAttribute("aria-expanded", String(isOpen));
      toggle.setAttribute("aria-label", isOpen ? "Cerrar menú de navegación" : "Abrir menú de navegación");
      drawer.hidden = !isOpen;
    }

    toggle.addEventListener("click", () => {
      const next = toggle.getAttribute("aria-expanded") !== "true";
      setOpen(next);
    });

    drawer.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", () => setOpen(false));
    });

    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && !drawer.hidden) {
        setOpen(false);
        toggle.focus();
      }
    });
  }

  function setupScreenTabs() {
    const tabs = Array.from(document.querySelectorAll('[role="tab"][data-screen]'));
    const panel = document.getElementById("panel-showcase");
    const mediaWrap = document.getElementById("showcase-media-wrap");
    const image = document.getElementById("showcase-image");
    const title = document.getElementById("showcase-title");
    const description = document.getElementById("showcase-description");
    const points = document.getElementById("showcase-points");
    const meta = document.getElementById("showcase-meta");

    if (!tabs.length || !panel || !mediaWrap || !image || !title || !description || !points || !meta) {
      return;
    }

    function activateTab(tab, shouldFocus) {
      const key = tab.getAttribute("data-screen");
      const data = key ? SCREENS[key] : null;
      if (!data) return;

      tabs.forEach((btn) => {
        const selected = btn === tab;
        btn.setAttribute("aria-selected", String(selected));
        btn.tabIndex = selected ? 0 : -1;
        btn.classList.toggle("is-active", selected);
      });

      panel.setAttribute("aria-labelledby", tab.id);
      mediaWrap.classList.toggle("is-portrait", data.orientation === "portrait");
      mediaWrap.classList.toggle("is-landscape", data.orientation === "landscape");

      image.src = data.src;
      image.alt = data.alt;
      title.textContent = data.title;
      description.textContent = data.description;

      points.replaceChildren(
        ...data.points.map((text) => {
          const li = document.createElement("li");
          li.textContent = text;
          return li;
        })
      );

      meta.replaceChildren(
        ...data.meta.map((text) => {
          const span = document.createElement("span");
          span.textContent = text;
          return span;
        })
      );

      if (shouldFocus) {
        tab.focus();
      }
    }

    tabs.forEach((tab, index) => {
      tab.addEventListener("click", () => activateTab(tab, false));
      tab.addEventListener("keydown", (event) => {
        if (event.key === "ArrowRight") {
          event.preventDefault();
          activateTab(tabs[(index + 1) % tabs.length], true);
        } else if (event.key === "ArrowLeft") {
          event.preventDefault();
          activateTab(tabs[(index - 1 + tabs.length) % tabs.length], true);
        } else if (event.key === "Home") {
          event.preventDefault();
          activateTab(tabs[0], true);
        } else if (event.key === "End") {
          event.preventDefault();
          activateTab(tabs[tabs.length - 1], true);
        }
      });
    });
  }

  function formatMegabytes(bytes) {
    if (!Number.isFinite(bytes) || bytes <= 0) return "< 30 MB";
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  function pickVariantAsset(assets, variant) {
    const apks = assets.filter((asset) =>
      typeof asset?.name === "string" && asset.name.toLowerCase().endsWith(".apk")
    );
    const matches = apks.filter((asset) => {
      const name = asset.name.toLowerCase();
      if (variant === "mobile") {
        return name.includes("mobile") && !name.includes("tv");
      }
      return (name.includes("-tv") || name.includes("_tv") || name.includes("tv-")) && !name.includes("mobile");
    });

    if (!matches.length) return null;
    const releaseMatch = matches.find((asset) => asset.name.toLowerCase().includes("release"));
    return releaseMatch || matches[0];
  }

  async function hydrateLatestRelease() {
    const statusBar = document.getElementById("release-status");
    const statusText = document.getElementById("release-status-text");
    const mobileVer = document.getElementById("mobile-version");
    const mobileSize = document.getElementById("mobile-size");
    const mobileBtn = document.getElementById("btn-download-mobile");
    const mobileHash = document.getElementById("btn-checksums-mobile");
    const tvVer = document.getElementById("tv-version");
    const tvSize = document.getElementById("tv-size");
    const tvBtn = document.getElementById("btn-download-tv");
    const tvHash = document.getElementById("btn-checksums-tv");

    if (!statusBar || !statusText) return;

    try {
      const response = await fetch(LATEST_RELEASE_API, {
        headers: { Accept: "application/vnd.github+json" }
      });

      if (response.status === 404) {
        statusBar.classList.add("is-fallback");
        statusText.textContent =
          "Aún no hay un lanzamiento publicado en GitHub Releases. Los botones abren la página de versiones del repositorio.";
        return;
      }

      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }

      const release = await response.json();
      const assets = Array.isArray(release.assets) ? release.assets : [];
      const tag = release.tag_name || release.name || "Última versión";
      const releaseUrl = release.html_url || RELEASES_PAGE;
      const mobileAsset = pickVariantAsset(assets, "mobile");
      const tvAsset = pickVariantAsset(assets, "tv");
      const checksumAsset = assets.find((asset) =>
        typeof asset?.name === "string" && asset.name.toLowerCase() === "sha256sums.txt"
      );

      if (mobileVer) mobileVer.textContent = tag;
      if (tvVer) tvVer.textContent = tag;

      if (mobileAsset && mobileBtn && mobileSize) {
        mobileBtn.href = mobileAsset.browser_download_url;
        mobileSize.textContent = formatMegabytes(mobileAsset.size);
      } else if (mobileBtn) {
        mobileBtn.href = releaseUrl;
      }

      if (tvAsset && tvBtn && tvSize) {
        tvBtn.href = tvAsset.browser_download_url;
        tvSize.textContent = formatMegabytes(tvAsset.size);
      } else if (tvBtn) {
        tvBtn.href = releaseUrl;
      }

      const checksumUrl = checksumAsset ? checksumAsset.browser_download_url : releaseUrl;
      if (mobileHash) mobileHash.href = checksumUrl;
      if (tvHash) tvHash.href = checksumUrl;

      const dateLabel = release.published_at
        ? new Date(release.published_at).toLocaleDateString("es-MX", {
            year: "numeric",
            month: "short",
            day: "numeric"
          })
        : null;

      statusBar.classList.add("is-ready");
      statusText.textContent = dateLabel
        ? `Versión disponible en GitHub Releases: ${tag} · Publicada el ${dateLabel}`
        : `Versión disponible en GitHub Releases: ${tag}`;
    } catch (_error) {
      statusBar.classList.add("is-fallback");
      statusText.textContent =
        "No se pudo consultar la API de GitHub en este momento. Puedes descargar directamente desde GitHub Releases.";
    }
  }

  setupMobileMenu();
  setupScreenTabs();
  hydrateLatestRelease();
})();
