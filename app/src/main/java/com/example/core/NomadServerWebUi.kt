package com.example.core

/**
 * Self-contained responsive mobile + desktop web interface served by NOMAD Field Server.
 * Matches the app's Expedition Dark / Daylight Parchment aesthetic, amber accents,
 * serif field-manual reader (diagrams, callouts, numbered steps, chapters, find-in-page,
 * offline TTS, multi-language guides, HTML view), native white-paper PDF viewer with
 * left thumbnail rail + fullscreen auto-hide chrome, EPUB chapter reader, OpenZIM browser,
 * instant downloads, and optional file upload/sharing.
 * All dynamic text is escaped before DOM insertion and URLs are restricted to relative paths.
 */
object NomadServerWebUi {
    val INDEX_HTML: String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
<title>Campo Libre Server</title>
<style>
:root{
  color-scheme:dark;
  --bg:#0e1113;--surface:#161b1e;--surface2:#1e2529;--border:#2b343a;
  --text:#ecf0f2;--muted:#9aa7b0;--accent:#e89d3c;--accent-bg:rgba(232,157,60,.16);
  --ok:#4ecb71;--ok-bg:rgba(78,203,113,.15);--err:#ef6a6a;--err-bg:rgba(239,106,106,.15);
  --kol:#ab47bc;--kol-bg:rgba(171,71,188,.16);
  --mark-bg:#573b12;
  --radius:14px;--mono:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
  --serif:Georgia,"Iowan Old Style","Palatino Linotype",serif;
}
[data-theme="light"]{
  color-scheme:light;
  --bg:#f4efe4;--surface:#fbf8f1;--surface2:#ece5d5;--border:#d4c9b2;
  --text:#1c1b18;--muted:#5e594f;--accent:#b86b11;--accent-bg:rgba(184,107,17,.12);
  --ok:#1f7a3d;--ok-bg:rgba(31,122,61,.12);--err:#b3261e;--err-bg:rgba(179,38,30,.12);
  --kol:#7b1fa2;--kol-bg:rgba(123,31,162,.11);
  --mark-bg:#f8dfbb;
}
*{box-sizing:border-box;margin:0;padding:0}
body{background:var(--bg);color:var(--text);font:15px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;min-height:100vh}
.topbar{position:sticky;top:0;z-index:20;background:var(--surface);border-bottom:1px solid var(--border);padding:12px 16px;display:flex;align-items:center;gap:12px;flex-wrap:wrap}
.brand{display:flex;align-items:center;gap:10px;font-weight:700;font-size:17px;letter-spacing:.3px;min-width:0}
.logo{width:34px;height:34px;border-radius:10px;background:linear-gradient(135deg,var(--accent),#8f5412);display:grid;place-items:center;color:#0e1113;font-weight:900;font-size:16px;flex-shrink:0}
[data-theme="light"] .logo{color:#fff}
.brand-sub{font:11px/1.2 var(--mono);color:var(--muted);font-weight:500;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.spacer{flex:1}
.btn{appearance:none;border:1px solid var(--border);background:var(--surface2);color:var(--text);border-radius:10px;padding:8px 13px;font:600 13px/1 inherit;cursor:pointer;display:inline-flex;align-items:center;justify-content:center;gap:6px;text-decoration:none;transition:.15s;min-height:36px;white-space:nowrap}
.btn:hover{border-color:var(--accent)}
.btn:disabled{opacity:.42;cursor:not-allowed}
.btn-primary{background:var(--accent);border-color:var(--accent);color:#111}
[data-theme="light"] .btn-primary{color:#fff}
.btn-primary:hover{filter:brightness(1.06)}
.btn-ok{background:var(--ok-bg);border-color:rgba(78,203,113,.45);color:var(--ok)}
.btn-sm{padding:6px 10px;font-size:12px;border-radius:8px;min-height:34px}
.icon-btn{appearance:none;border:1px solid transparent;background:transparent;color:var(--text);border-radius:10px;width:40px;height:40px;display:inline-grid;place-items:center;cursor:pointer;font-size:18px;line-height:1;flex-shrink:0;transition:background .15s,border-color .15s}
.icon-btn:hover{background:var(--surface2);border-color:var(--border)}
.icon-btn:disabled{opacity:.38;cursor:not-allowed}
.icon-btn.active{color:var(--accent);background:var(--accent-bg);border-color:rgba(232,157,60,.35)}
.container{max-width:1180px;margin:0 auto;padding:18px 16px 48px}
.hero{background:linear-gradient(135deg,var(--surface),var(--surface2));border:1px solid var(--border);border-radius:18px;padding:18px 20px;margin-bottom:16px;display:flex;gap:14px;align-items:center;justify-content:space-between;flex-wrap:wrap}
.hero h1{font-size:20px;margin-bottom:4px}
.hero p{color:var(--muted);font-size:13px}
.stats{display:flex;gap:8px;flex-wrap:wrap}
.pill{font:600 11px/1 var(--mono);padding:6px 10px;border-radius:999px;background:var(--accent-bg);color:var(--accent);border:1px solid rgba(232,157,60,.3);display:inline-flex;align-items:center;gap:5px}
.pill-ok{background:var(--ok-bg);color:var(--ok);border-color:rgba(78,203,113,.3)}
.controls{display:flex;gap:10px;flex-wrap:wrap;margin-bottom:12px;align-items:center}
.search{flex:1;min-width:200px;background:var(--surface);border:1px solid var(--border);color:var(--text);border-radius:999px;padding:10px 16px;font:inherit;outline:none}
.search:focus{border-color:var(--accent)}
.chips{display:flex;gap:8px;overflow-x:auto;padding-bottom:6px;margin-bottom:14px}
.chip{border:1px solid var(--border);background:var(--surface);color:var(--muted);padding:7px 14px;border-radius:999px;font:600 12px/1 inherit;cursor:pointer;white-space:nowrap}
.chip.active{background:var(--accent-bg);color:var(--accent);border-color:var(--accent)}
.section-label{font:700 11px/1 var(--mono);letter-spacing:.8px;color:var(--accent);text-transform:uppercase;margin:18px 0 10px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(290px,1fr));gap:12px}
.card{background:var(--surface);border:1px solid var(--border);border-radius:var(--radius);padding:14px;display:flex;flex-direction:column;gap:10px;transition:border-color .15s}
.card:hover{border-color:var(--accent)}
.card-top{display:flex;align-items:flex-start;gap:12px;cursor:pointer}
.thumb{width:46px;height:58px;border-radius:9px;background:var(--surface2);border:1px solid var(--border);display:grid;place-items:center;font:700 10px/1.1 var(--mono);color:var(--accent);flex-shrink:0;position:relative;text-transform:uppercase;overflow:hidden}
.thumb img{width:100%;height:100%;object-fit:cover;display:block}
.thumb.zim{border-color:rgba(78,203,113,.5);color:var(--ok)}
.thumb.kol{border-color:rgba(171,71,188,.5);color:var(--kol)}
.share-dot{position:absolute;left:-4px;bottom:-4px;width:18px;height:18px;border-radius:999px;background:var(--accent);color:#111;display:grid;place-items:center;font-size:10px;font-weight:900;border:2px solid var(--surface);z-index:2}
[data-theme="light"] .share-dot{color:#fff}
.card-title{font-size:15px;font-weight:650;line-height:1.3;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.card-meta{font:11px/1.3 var(--mono);color:var(--muted);margin-top:4px}
.card-actions{display:flex;gap:8px;margin-top:auto;flex-wrap:wrap}
.upload-box{margin-top:20px;border:1.5px dashed var(--border);background:var(--surface);border-radius:16px;padding:18px;text-align:center;display:flex;flex-direction:column;align-items:center;gap:8px}
.upload-box.drag{border-color:var(--accent);background:var(--accent-bg)}
.login-wrap{min-height:calc(100vh - 64px);display:grid;place-items:center;padding:24px}
.login-card{width:100%;max-width:380px;background:var(--surface);border:1px solid var(--border);border-radius:18px;padding:24px;display:flex;flex-direction:column;gap:12px}
.input,.select{background:var(--bg);border:1px solid var(--border);color:var(--text);border-radius:10px;padding:9px 12px;font:inherit;outline:none}
.input{width:100%}
.input:focus,.select:focus{border-color:var(--accent)}
.err{color:var(--err);background:var(--err-bg);border:1px solid rgba(239,106,106,.3);padding:8px 12px;border-radius:10px;font-size:13px}
.ok{color:var(--ok);background:var(--ok-bg);border:1px solid rgba(78,203,113,.3);padding:8px 12px;border-radius:10px;font-size:13px}

/* Modals & Reader Chrome */
.modal-bg{position:fixed;inset:0;z-index:50;background:rgba(0,0,0,.76);display:none;align-items:center;justify-content:center;padding:10px}
[data-theme="light"] .modal-bg{background:rgba(28,27,24,.48)}
.modal-bg.open{display:flex}
.modal-bg.fullscreen{padding:0}
.modal{width:100%;max-width:920px;max-height:94vh;background:var(--surface);border:1px solid var(--border);border-radius:18px;display:flex;flex-direction:column;overflow:hidden;position:relative}
.modal.modal-wide{max-width:1280px;height:94vh}
.modal.modal-fullscreen{max-width:100vw !important;width:100vw !important;height:100vh !important;max-height:100vh !important;border-radius:0 !important;border:0 !important}
.modal-head{padding:8px 10px;border-bottom:1px solid var(--border);display:flex;align-items:center;gap:6px;flex-shrink:0;background:var(--surface);position:relative;z-index:12;transition:transform .2s ease,opacity .2s ease}
.modal-head-title{min-width:0;flex:1;overflow:hidden}
.modal-head-title .t{font-weight:700;font-size:15px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.progress-track{height:2px;width:100%;background:var(--surface2);flex-shrink:0;overflow:hidden}
.progress-fill{height:100%;width:0%;background:var(--accent);transition:width .18s ease}

/* Dropdown menu next to title */
.menu-anchor{position:relative;flex-shrink:0}
.dropdown-menu{position:absolute;top:calc(100% + 4px);right:0;min-width:248px;max-width:min(310px,90vw);max-height:72vh;overflow-y:auto;background:var(--surface2);border:1px solid var(--border);border-radius:14px;padding:6px;box-shadow:0 14px 36px rgba(0,0,0,.45);z-index:40;display:none}
[data-theme="light"] .dropdown-menu{box-shadow:0 12px 28px rgba(28,27,24,.16)}
.dropdown-menu.open{display:block}
.menu-item{width:100%;appearance:none;border:0;background:transparent;color:var(--text);padding:10px 12px;border-radius:10px;font:500 13.5px/1.25 inherit;text-align:left;cursor:pointer;display:flex;align-items:center;gap:10px;text-decoration:none}
.menu-item:hover{background:var(--surface)}
.menu-item.active{color:var(--accent);font-weight:650}
.menu-item .mi-ic{width:20px;text-align:center;font-family:var(--mono);font-size:13px;flex-shrink:0;color:var(--muted)}
.menu-item.active .mi-ic{color:var(--accent)}
.menu-item .mi-sub{display:block;font-size:11px;color:var(--muted);margin-top:2px}
.menu-sep{height:1px;background:var(--border);margin:5px 4px}

/* Find in article bar */
.find-bar{padding:8px 12px;background:var(--surface);border-bottom:1px solid var(--border);display:flex;align-items:center;gap:8px;flex-shrink:0}
.find-bar .input{padding:7px 11px;font-size:13px}
.find-hits{font:600 11px/1 var(--mono);white-space:nowrap}

/* Reader Body & Field Guide Blocks */
.modal-body{padding:18px 20px 36px;overflow-y:auto;font-family:var(--serif);font-size:16px;line-height:1.72;flex:1;scroll-behavior:smooth}
.reader-doc-wrap{max-width:760px;margin:0 auto}
.reader-doc-wrap h3{font-family:system-ui,sans-serif;font-size:17px;font-weight:700;color:var(--accent);margin:24px 0 10px;padding-bottom:5px;border-bottom:1px solid var(--border)}
.reader-doc-wrap p{margin-bottom:12px;white-space:pre-wrap}
.reader-doc-wrap mark{background:var(--mark-bg);color:var(--text);padding:0 3px;border-radius:3px}
.sha-pill{display:inline-block;font:600 11px/1 var(--mono);color:var(--ok);background:var(--surface2);border:1px solid var(--border);border-radius:8px;padding:6px 10px;margin-bottom:10px}
.fg-figure{margin:14px 0;padding:12px;border:1px solid var(--border);border-radius:14px;background:var(--surface2)}
.fg-figure-media{width:100%;border-radius:10px;overflow:hidden;border:1px solid var(--border);background:var(--bg);cursor:zoom-in;display:block}
.fg-figure-media img{width:100%;height:auto;display:block}
.fg-figure-foot{display:flex;align-items:flex-start;justify-content:space-between;gap:10px;margin-top:10px;font-family:system-ui,sans-serif}
.fg-figure-title{font-weight:700;font-size:13px;color:var(--accent);margin-bottom:3px}
.fg-figure-legend{font-size:12.5px;color:var(--muted);line-height:1.45}
.fg-callout{margin:12px 0;padding:12px 14px;border-radius:12px;border:1px solid var(--border);background:var(--surface2);font-family:system-ui,sans-serif;font-size:14px;line-height:1.55}
.fg-callout.warn{border-color:rgba(239,106,106,.55);background:var(--err-bg)}
.fg-callout.ok{border-color:rgba(78,203,113,.5);background:var(--ok-bg)}
.fg-callout.tip{border-color:rgba(232,157,60,.55);background:var(--accent-bg)}
.fg-callout-lbl{font:700 11px/1 var(--mono);letter-spacing:.7px;margin-bottom:6px;display:flex;align-items:center;gap:6px}
.fg-callout.warn .fg-callout-lbl{color:var(--err)}
.fg-callout.ok .fg-callout-lbl{color:var(--ok)}
.fg-callout.tip .fg-callout-lbl{color:var(--accent)}
.fg-step{display:flex;gap:10px;align-items:flex-start;margin:10px 0}
.fg-step-num{flex-shrink:0;min-width:30px;height:24px;border-radius:8px;background:var(--accent-bg);border:1px solid rgba(232,157,60,.45);color:var(--accent);font:700 12px/22px var(--mono);text-align:center}
.related-box{margin-top:26px;padding-top:16px;border-top:1px solid var(--border);font-family:system-ui,sans-serif}
.related-title{font:700 11px/1 var(--mono);letter-spacing:.7px;text-transform:uppercase;color:var(--muted);margin-bottom:10px}
.related-list{display:flex;flex-wrap:wrap;gap:8px}
.related-chip{appearance:none;border:1px solid var(--border);background:var(--surface2);color:var(--text);border-radius:10px;padding:8px 12px;font:600 12.5px/1.3 inherit;cursor:pointer;text-align:left}
.related-chip:hover{border-color:var(--accent);color:var(--accent)}

/* Sandboxed HTML subview */
.sandbox-banner{padding:6px 12px;background:var(--ok-bg);border-bottom:1px solid rgba(78,203,113,.35);color:var(--ok);font:600 11px/1.3 var(--mono);display:flex;align-items:center;gap:8px;flex-shrink:0}
.modal-frame-wrap{flex:1;display:flex;flex-direction:column;min-height:0;background:var(--bg);position:relative;overflow:hidden}
.viewer-frame{width:100%;height:100%;border:0;background:var(--bg);flex:1}
.media-stage{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:16px;gap:14px;overflow:auto;background:var(--bg)}
.media-stage img{max-width:100%;max-height:78vh;border-radius:10px;border:1px solid var(--border)}
.media-stage video{max-width:100%;max-height:76vh;border-radius:10px;background:#000}
.media-stage audio{width:100%;max-width:480px}

/* Native PDF Viewer (white paper default + left preview rail + fullscreen auto-hide chrome) */
.pdf-shell{flex:1;display:flex;min-height:0;position:relative;background:var(--bg);overflow:hidden}
.pdf-rail{width:96px;flex-shrink:0;border-right:1px solid var(--border);background:var(--surface);overflow-y:auto;padding:8px 6px;display:flex;flex-direction:column;gap:8px}
.pdf-thumb-btn{appearance:none;width:100%;border:1px solid var(--border);background:var(--surface2);border-radius:9px;padding:4px;cursor:pointer;display:flex;flex-direction:column;align-items:center;gap:4px;color:var(--muted)}
.pdf-thumb-btn:hover{border-color:var(--accent)}
.pdf-thumb-btn.active{border:2px solid var(--accent);background:var(--accent-bg);color:var(--accent)}
.pdf-thumb-paper{width:100%;aspect-ratio:0.74;border-radius:5px;background:#fff;overflow:hidden;position:relative;display:grid;place-items:center;font:600 10px var(--mono);color:#555}
.pdf-thumb-paper img{width:100%;height:100%;object-fit:contain;display:block;background:#fff}
.pdf-thumb-paper.inverted img{filter:invert(1) hue-rotate(180deg)}
.pdf-thumb-num{font:700 10px/1 var(--mono)}
.pdf-viewport{flex:1;overflow:auto;padding:12px;display:flex;flex-direction:column;align-items:center;gap:14px;position:relative}
.pdf-page-card{background:#fff;border-radius:10px;border:1px solid var(--border);box-shadow:0 6px 20px rgba(0,0,0,.22);overflow:hidden;position:relative;flex-shrink:0;display:grid;place-items:center}
.pdf-page-card.inverted{background:#121416}
.pdf-page-card img{width:100%;height:auto;display:block;background:#fff}
.pdf-page-card.inverted img{filter:invert(1) hue-rotate(180deg)}
.pdf-page-badge{position:absolute;right:8px;bottom:8px;padding:3px 8px;border-radius:6px;background:rgba(17,20,24,.78);color:#fff;font:600 10px/1.2 var(--mono);pointer-events:none}
.pdf-footer{padding:6px 10px;border-top:1px solid var(--border);background:var(--surface);display:flex;align-items:center;justify-content:space-between;gap:8px;flex-shrink:0;z-index:12;transition:transform .2s ease,opacity .2s ease}
.pdf-footer-group{display:flex;align-items:center;gap:4px}
.pdf-page-counter,.pdf-zoom-label{font:600 13px/1 var(--mono);min-width:54px;text-align:center}

/* Fullscreen floating chrome auto-hide */
.modal.modal-fullscreen.fs-pdf-mode .modal-head-wrap{position:absolute;top:0;left:0;right:0;z-index:20;background:rgba(22,27,30,.94);backdrop-filter:blur(8px);transition:transform .22s ease,opacity .22s ease}
[data-theme="light"] .modal.modal-fullscreen.fs-pdf-mode .modal-head-wrap{background:rgba(251,248,241,.94)}
.modal.modal-fullscreen.fs-pdf-mode .pdf-footer{position:absolute;bottom:0;left:0;right:0;z-index:20;background:rgba(22,27,30,.94);backdrop-filter:blur(8px)}
[data-theme="light"] .modal.modal-fullscreen.fs-pdf-mode .pdf-footer{background:rgba(251,248,241,.94)}
.modal.modal-fullscreen.fs-pdf-mode.chrome-hidden .modal-head-wrap{transform:translateY(-105%);opacity:0;pointer-events:none}
.modal.modal-fullscreen.fs-pdf-mode.chrome-hidden .pdf-footer{transform:translateY(105%);opacity:0;pointer-events:none}

/* EPUB chapter bar */
.epub-bar{padding:10px 14px;background:var(--surface2);border-bottom:1px solid var(--border);display:flex;align-items:center;gap:8px;flex-wrap:wrap;flex-shrink:0}
.epub-bar .select{flex:1;min-width:160px;font-size:13px;padding:7px 10px}

/* Chapters & Lightbox sub-modals */
.submodal-bg{position:fixed;inset:0;z-index:70;background:rgba(0,0,0,.82);display:none;align-items:center;justify-content:center;padding:16px}
.submodal-bg.open{display:flex}
.submodal{width:100%;max-width:460px;max-height:80vh;background:var(--surface);border:1px solid var(--border);border-radius:18px;display:flex;flex-direction:column;overflow:hidden}
.submodal-head{padding:14px 16px;border-bottom:1px solid var(--border);display:flex;align-items:center;justify-content:space-between;gap:10px}
.submodal-list{overflow-y:auto;padding:10px;display:flex;flex-direction:column;gap:6px}
.chapter-btn{appearance:none;width:100%;text-align:left;border:1px solid var(--border);background:var(--surface2);color:var(--text);border-radius:10px;padding:10px 12px;cursor:pointer;display:flex;align-items:center;gap:10px;font:500 13.5px/1.35 inherit}
.chapter-btn:hover{border-color:var(--accent)}
.chapter-num{font:700 12px/1 var(--mono);color:var(--accent);flex-shrink:0}
.lightbox-card{width:100%;max-width:960px;max-height:94vh;background:var(--surface);border:1px solid var(--border);border-radius:18px;display:flex;flex-direction:column;overflow:hidden}
.lightbox-stage{flex:1;overflow:auto;padding:16px;display:grid;place-items:center;background:var(--bg);min-height:280px}
.lightbox-stage img{transform-origin:center center;transition:transform .15s ease;border-radius:10px;max-width:100%;height:auto}
.lightbox-foot{padding:12px 16px;border-top:1px solid var(--border);font-size:13px;color:var(--muted)}

/* ZIM browser split layout */
.zim-shell{flex:1;display:flex;min-height:0;position:relative;overflow:hidden}
.zim-sidebar{width:300px;max-width:100%;border-right:1px solid var(--border);background:var(--surface);display:flex;flex-direction:column;min-height:0;flex-shrink:0}
.zim-search-box{padding:10px;border-bottom:1px solid var(--border);display:flex;flex-direction:column;gap:8px}
.zim-list{flex:1;overflow-y:auto;padding:6px}
.zim-item{width:100%;text-align:left;background:transparent;border:1px solid transparent;border-radius:10px;padding:8px 10px;color:var(--text);cursor:pointer;display:flex;align-items:center;gap:10px}
.zim-item:hover,.zim-item.active{background:var(--surface2);border-color:var(--accent)}
.zim-thumb{width:38px;height:38px;border-radius:8px;background:var(--surface2);border:1px solid var(--border);display:grid;place-items:center;font:700 13px/1 inherit;color:var(--accent);position:relative;overflow:hidden;flex-shrink:0}
.zim-thumb img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;display:block}
.zim-item-meta{min-width:0;flex:1;display:flex;flex-direction:column;gap:2px}
.zim-item .zt{font-size:13.5px;font-weight:600;line-height:1.3;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.zim-item .zu{font:10.5px/1.2 var(--mono);color:var(--muted);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.zim-main{flex:1;display:flex;flex-direction:column;min-width:0;min-height:0;background:var(--bg)}
.zim-empty{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:24px;text-align:center;color:var(--muted);gap:10px}

.hidden{display:none !important}
.empty{color:var(--muted);padding:32px 16px;text-align:center;background:var(--surface);border:1px solid var(--border);border-radius:var(--radius)}

.pill-kol{background:var(--kol-bg);color:var(--kol);border-color:rgba(171,71,188,.35)}
.zim-item .zs{font-size:11.5px;color:var(--muted);line-height:1.35;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.zim-item .zs mark{background:var(--mark-bg);color:var(--text);padding:0 2px;border-radius:3px}
.match-badge{display:inline-block;font:700 9.5px/1 var(--mono);padding:2px 5px;border-radius:4px;background:var(--accent-bg);color:var(--accent);margin-right:4px;text-transform:uppercase}
.match-badge.kol{background:var(--kol-bg);color:var(--kol)}
.match-badge.ok{background:var(--ok-bg);color:var(--ok)}
.deep-list{display:flex;flex-direction:column;gap:8px;margin-bottom:14px}
.deep-hit{appearance:none;width:100%;text-align:left;background:var(--surface);border:1px solid var(--border);border-radius:12px;padding:11px 14px;color:var(--text);cursor:pointer;display:flex;flex-direction:column;gap:4px;transition:border-color .15s}
.deep-hit:hover{border-color:var(--accent)}
.deep-hit-top{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.deep-hit-title{font-weight:650;font-size:14px}
.deep-hit-sub{font:11px/1.2 var(--mono);color:var(--muted)}
.deep-hit-snip{font-size:13px;color:var(--muted);line-height:1.45}
.deep-hit-snip mark{background:var(--mark-bg);color:var(--text);padding:0 3px;border-radius:3px}
.pdf-search-results{max-height:180px;overflow-y:auto;background:var(--surface);border-bottom:1px solid var(--border);padding:8px 12px;display:flex;flex-direction:column;gap:6px;flex-shrink:0}
.pdf-search-hit{appearance:none;width:100%;text-align:left;border:1px solid var(--border);background:var(--surface2);color:var(--text);border-radius:9px;padding:7px 10px;cursor:pointer;font-size:12.5px}
.pdf-search-hit:hover{border-color:var(--accent)}
.pdf-search-hit mark{background:var(--mark-bg);color:var(--text);padding:0 2px;border-radius:3px}
.kol-shell{flex:1;display:flex;flex-direction:column;min-height:0;background:var(--bg);overflow:hidden}
.kol-toolbar{padding:10px 14px;border-bottom:1px solid var(--border);background:var(--surface);display:flex;flex-direction:column;gap:8px;flex-shrink:0}
.kol-crumbs{display:flex;align-items:center;gap:4px;flex-wrap:wrap;font-size:12px}
.kol-crumb{appearance:none;border:0;background:var(--surface2);color:var(--text);padding:4px 9px;border-radius:999px;font:600 11.5px/1 inherit;cursor:pointer}
.kol-crumb:hover{color:var(--accent)}
.kol-list{flex:1;overflow-y:auto;padding:12px 14px;display:flex;flex-direction:column;gap:8px}
.kol-row{appearance:none;width:100%;text-align:left;border:1px solid var(--border);background:var(--surface);color:var(--text);border-radius:12px;padding:11px 13px;display:flex;align-items:center;gap:12px;cursor:pointer;transition:border-color .15s}
.kol-row:hover{border-color:var(--kol)}
.kol-ic{width:38px;height:38px;border-radius:10px;background:var(--kol-bg);color:var(--kol);display:grid;place-items:center;font:700 11px/1 var(--mono);flex-shrink:0;text-transform:uppercase}
.kol-ic.topic{background:var(--accent-bg);color:var(--accent)}
.kol-row-body{min-width:0;flex:1}
.kol-row-title{font-weight:650;font-size:14px;line-height:1.3}
.kol-row-meta{font:11px/1.3 var(--mono);color:var(--muted);margin-top:2px}
.kol-viewer{flex:1;display:flex;flex-direction:column;min-height:0;background:var(--bg);overflow:hidden}

@media(max-width:760px){
  .modal-bg{padding:0}
  .modal,.modal.modal-wide{max-width:100%;height:100vh;max-height:100vh;border-radius:0;border:0}
  .zim-sidebar{position:absolute;inset:0;width:100%;z-index:5;border-right:0}
  .zim-sidebar.mobile-hidden{display:none}
  .pdf-rail{width:84px}
  .hide-sm{display:none}
}
</style>
</head>
<body>
<header class="topbar">
  <div class="brand">
    <div class="logo">C</div>
    <div>
      <div id="serverTitle">Campo Libre Server</div>
      <div class="brand-sub" id="serverSub">Local Wi-Fi Library</div>
    </div>
  </div>
  <div class="spacer"></div>
  <button class="btn btn-sm" id="uploadToggleBtn" onclick="toggleUploadPanel()" title="Send files to this device">Upload</button>
  <button class="btn btn-sm" onclick="toggleTheme()" id="themeBtn">Light</button>
  <button class="btn btn-sm hidden" id="logoutBtn" onclick="logout()">Lock</button>
</header>

<div id="loginView" class="login-wrap hidden">
  <form class="login-card" onsubmit="submitPassword(event)">
    <div class="brand"><div class="logo">N</div><div><strong>Server Locked</strong><div class="brand-sub">Enter Wi-Fi library password</div></div></div>
    <input class="input" id="pwInput" type="password" placeholder="Password" autocomplete="current-password" required />
    <div id="pwErr" class="err hidden"></div>
    <button class="btn btn-primary" type="submit" style="justify-content:center">Unlock Library</button>
  </form>
</div>

<main id="appView" class="container hidden">
  <section class="hero">
    <div>
      <h1 id="heroTitle">Shared Field Library</h1>
      <p>Open OpenZIM encyclopedias, PDFs, illustrated field guides, EPUBs &amp; media directly in your browser — or download them over Wi-Fi.</p>
    </div>
    <div class="stats">
      <span class="pill" id="statDocs">0 docs</span>
      <span class="pill pill-ok" id="statPacks">0 packs</span>
      <span class="pill pill-kol hidden" id="statKolibri">0 kolibri</span>
    </div>
  </section>

  <div class="controls">
    <input class="search" id="searchInput" type="search" placeholder="Search titles &amp; inside files, ZIM archives, Kolibri…" oninput="onGlobalSearchInput()" />
    <button class="btn" onclick="loadLibrary()">Refresh</button>
  </div>
  <div class="chips" id="chipRow"></div>

  <div id="uploadPanel" class="upload-box hidden">
    <strong>Send a book or guide to this device</strong>
    <p style="color:var(--muted);font-size:13px">Drop PDF, EPUB, TXT, MD, or HTML (max 50 MB). It will be indexed directly into the host Library.</p>
    <input type="file" id="fileInput" accept=".pdf,.epub,.txt,.md,.html,.htm" onchange="uploadSelected(this.files)" />
    <div id="uploadMsg" class="hidden" style="width:100%;max-width:420px"></div>
  </div>

  <div id="deepSearchSection" class="hidden">
    <div class="section-label" id="deepSearchLabel">Matches Inside Files &amp; Archives</div>
    <div class="deep-list" id="deepSearchList"></div>
  </div>

  <div id="packsSection" class="hidden">
    <div class="section-label">Offline OpenZIM Archives</div>
    <div class="grid" id="packsGrid"></div>
  </div>

  <div id="kolibriSection" class="hidden">
    <div class="section-label">Kolibri Learning Channels</div>
    <div class="grid" id="kolibriGrid"></div>
  </div>

  <div id="docsSectionLabel" class="section-label">Books, Guides, PDFs &amp; Assets</div>
  <div class="grid" id="docsGrid"></div>
  <div id="emptyState" class="empty hidden">No matching items in this shared library.</div>
</main>

<!-- Unified Document & PDF Reader Modal -->
<div id="readerModal" class="modal-bg" onclick="if(event.target===this)closeReader()">
  <div class="modal" id="readerDialog">
    <div class="modal-head-wrap" id="readerHeadWrap">
      <div class="modal-head">
        <button class="icon-btn" id="readerBackBtn" onclick="onReaderBack()" title="Back to library">&#8592;</button>
        <div class="modal-head-title">
          <div id="readerTitle" class="t"></div>
          <div id="readerMeta" class="brand-sub"></div>
        </div>
        <div class="menu-anchor" id="readerMenuAnchor">
          <button class="icon-btn" id="readerMenuBtn" onclick="toggleReaderMenu(event)" title="Document tools and options">&#9662;</button>
          <div class="dropdown-menu" id="readerDropdown"></div>
        </div>
      </div>
      <div class="progress-track" id="readerProgressTrack">
        <div class="progress-fill" id="readerProgressFill"></div>
      </div>
      <div class="find-bar hidden" id="readerFindBar">
        <input class="input" id="readerFindInput" type="search" placeholder="Find inside…" oninput="onReaderFindInput()" />
        <span class="find-hits hidden" id="readerFindHits">0 hits</span>
        <button class="icon-btn hidden" id="readerFindPrevBtn" onclick="stepReaderFind(-1)" title="Previous match">&#8249;</button>
        <button class="icon-btn hidden" id="readerFindNextBtn" onclick="stepReaderFind(1)" title="Next match">&#8250;</button>
        <button class="icon-btn" onclick="closeFindBar()" title="Close find bar">&#10005;</button>
      </div>
      <div class="pdf-search-results hidden" id="pdfSearchResults"></div>
    </div>

    <div id="epubBar" class="epub-bar hidden">
      <button class="btn btn-sm" id="epubPrevBtn" onclick="stepEpubChapter(-1)">Prev</button>
      <select class="select" id="epubSelect" onchange="selectEpubChapter(this.value)"></select>
      <button class="btn btn-sm" id="epubNextBtn" onclick="stepEpubChapter(1)">Next</button>
    </div>

    <div class="modal-body" id="readerBody" onscroll="onReaderBodyScroll()"></div>
    <div class="modal-frame-wrap hidden" id="readerFrameWrap"></div>

    <!-- Native PDF Viewport + Left Page Previews Rail + Bottom Bar (no slider) -->
    <div class="pdf-shell hidden" id="pdfShell">
      <aside class="pdf-rail hidden" id="pdfPreviewRail"></aside>
      <div class="pdf-viewport" id="pdfViewport"></div>
    </div>
    <div class="pdf-footer hidden" id="pdfFooter">
      <div class="pdf-footer-group">
        <button class="icon-btn" id="pdfPrevBtn" onclick="stepPdfPage(-1)" title="Previous page">&#8249;</button>
        <span class="pdf-page-counter" id="pdfPageCounter">1 / 1</span>
        <button class="icon-btn" id="pdfNextBtn" onclick="stepPdfPage(1)" title="Next page">&#8250;</button>
      </div>
      <div class="pdf-footer-group">
        <button class="icon-btn" id="pdfZoomOutBtn" onclick="stepPdfZoom(-0.25)" title="Zoom out">&#8722;</button>
        <span class="pdf-zoom-label" id="pdfZoomLabel">100%</span>
        <button class="icon-btn" id="pdfZoomInBtn" onclick="stepPdfZoom(0.25)" title="Zoom in">&#43;</button>
      </div>
    </div>
  </div>
</div>

<!-- Chapters & Sections Dialog -->
<div id="chaptersModal" class="submodal-bg" onclick="if(event.target===this)closeChaptersModal()">
  <div class="submodal">
    <div class="submodal-head">
      <strong>Chapters &amp; sections</strong>
      <button class="btn btn-sm" onclick="closeChaptersModal()">Close</button>
    </div>
    <div class="submodal-list" id="chaptersList"></div>
  </div>
</div>

<!-- Field Guide Figure Inspection Lightbox -->
<div id="figureModal" class="submodal-bg" onclick="if(event.target===this)closeFigureModal()">
  <div class="lightbox-card">
    <div class="submodal-head">
      <strong id="figureModalTitle" style="font-size:14px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">Figure</strong>
      <div style="display:flex;gap:6px;align-items:center">
        <button class="btn btn-sm" onclick="stepFigureZoom(-0.35)">&#8722;</button>
        <span id="figureZoomBadge" class="brand-sub">100%</span>
        <button class="btn btn-sm" onclick="stepFigureZoom(0.35)">&#43;</button>
        <button class="btn btn-sm" onclick="closeFigureModal()">Close</button>
      </div>
    </div>
    <div class="lightbox-stage" id="figureStage">
      <img id="figureModalImg" src="" alt="" />
    </div>
    <div class="lightbox-foot" id="figureModalLegend"></div>
  </div>
</div>

<!-- Native OpenZIM Browser Modal -->
<div id="zimModal" class="modal-bg" onclick="if(event.target===this)closeZim()">
  <div class="modal modal-wide">
    <div class="modal-head">
      <button class="icon-btn" id="zimBackBtn" onclick="zimBack()" title="Back or close archive">&#8592;</button>
      <div class="modal-head-title">
        <div id="zimTitle" class="t">OpenZIM Archive</div>
        <div id="zimMeta" class="brand-sub">Loading…</div>
      </div>
      <div class="menu-anchor" id="zimMenuAnchor">
        <button class="icon-btn" id="zimMenuBtn" onclick="toggleZimMenu(event)" title="Archive tools and options">&#8942;</button>
        <div class="dropdown-menu" id="zimDropdown"></div>
      </div>
    </div>
    <div class="find-bar hidden" id="zimFindBar">
      <input class="input" id="zimFindInput" type="search" placeholder="Find inside current article…" oninput="scheduleZimArticleFind()" />
      <span class="find-hits hidden" id="zimFindHits">0 hits</span>
      <button class="icon-btn" onclick="stepZimFind(-1)" title="Previous match">&#8249;</button>
      <button class="icon-btn" onclick="stepZimFind(1)" title="Next match">&#8250;</button>
      <button class="icon-btn" onclick="closeZimFindBar()" title="Close find bar">&#10005;</button>
    </div>
    <div class="zim-shell">
      <aside class="zim-sidebar" id="zimSidebar">
        <div class="zim-search-box">
          <input class="input" id="zimSearchInput" type="search" placeholder="Search titles &amp; text inside archive…" oninput="scheduleZimSearch()" />
          <div style="display:flex;gap:6px">
            <button class="btn btn-ok btn-sm" style="flex:1" onclick="zimHome()">Main Page</button>
            <button class="btn btn-sm" onclick="zimIndex()">Index</button>
            <button class="btn btn-sm" onclick="clearZimSearch()">Browse</button>
          </div>
        </div>
        <div class="zim-list" id="zimArticleList"></div>
      </aside>
      <section class="zim-main">
        <div id="zimEmpty" class="zim-empty">
          <strong style="color:var(--text);font-size:17px">Browse Offline Archive</strong>
          <p style="max-width:340px;font-size:13px">Pick an article from the index list, search any topic, or open the archive directory.</p>
          <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:center">
            <button class="btn btn-primary" onclick="zimHome()">Open Main Page</button>
            <button class="btn" onclick="zimIndex()">Browse Index</button>
          </div>
        </div>
        <iframe id="zimFrame" class="viewer-frame hidden" sandbox="allow-same-origin" referrerpolicy="no-referrer" title="OpenZIM Article" onload="onZimFrameLoad()"></iframe>
      </section>
    </div>
  </div>
</div>

<!-- Native Kolibri Channel Browser Modal -->
<div id="kolibriModal" class="modal-bg" onclick="if(event.target===this)closeKolibri()">
  <div class="modal modal-wide">
    <div class="modal-head">
      <button class="icon-btn" onclick="kolibriBack()" title="Back or close channel">&#8592;</button>
      <div class="modal-head-title">
        <div id="kolTitle" class="t">Kolibri Channel</div>
        <div id="kolMeta" class="brand-sub">Browse topics &amp; lessons</div>
      </div>
      <a class="btn btn-sm hidden" id="kolDownloadBtn" href="#" download>Download</a>
      <button class="icon-btn" onclick="closeKolibri()" title="Close channel">&#10005;</button>
    </div>
    <div class="kol-shell">
      <div class="kol-toolbar" id="kolToolbar">
        <div style="display:flex;gap:8px;align-items:center">
          <input class="input" id="kolSearchInput" type="search" placeholder="Search lessons &amp; topics in this channel…" oninput="scheduleKolibriSearch()" />
          <button class="btn btn-sm" onclick="clearKolibriSearch()">Browse</button>
        </div>
        <div class="kol-crumbs" id="kolCrumbs"></div>
      </div>
      <div class="kol-list" id="kolList"></div>
      <div class="kol-viewer hidden" id="kolViewer"></div>
    </div>
  </div>
</div>

<script>
const state = {
  docs: [],
  packs: [],
  kolibriPacks: [],
  filter: 'All',
  authRequired: false,
  allowUploads: false,
  token: '',
  doc: null,
  docUseHtml: false,
  docFindVisible: false,
  docFindQuery: '',
  docLangSubmenu: false,
  docProgress: 0,
  isSpeaking: false,
  pdfPageCount: 0,
  pdfAspectRatios: [],
  pdfPageIndex: 0,
  pdfZoom: 1,
  pdfInvert: false,
  pdfPreviews: false,
  pdfFullscreen: false,
  pdfChromeTimer: null,
  pdfIo: null,
  pdfSearchTimer: null,
  figureZoom: 1,
  epub: null,
  epubIdx: 0,
  epubMatchChapters: [],
  epubMatchCursor: -1,
  zim: null,
  zimInfo: null,
  zimCurrentUrl: '',
  zimHomeUrl: '',
  zimHistory: [],
  zimSpeaking: false,
  zimFindVisible: false,
  zimFindMatches: [],
  zimFindIdx: -1,
  zimFindTimer: null,
  _zimSkipNextHistory: false,
  zimTimer: null,
  deepSearchTimer: null,
  deepSearchSeq: 0,
  kol: null,
  kolStack: [],
  kolViewingAsset: false,
  kolSearchTimer: null
};

const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const safeLocalUrl = u => {
  const s = String(u || '');
  return s.startsWith('/') && !s.startsWith('//') ? s : '#';
};
const withToken = u => {
  const s = safeLocalUrl(u);
  if (s === '#' || !state.token || s.includes('token=')) return s;
  return s + (s.includes('?') ? '&' : '?') + 'token=' + encodeURIComponent(state.token);
};
const withThemeParam = (u, t) => {
  const s = safeLocalUrl(u);
  if (s === '#') return s;
  const clean = t === 'light' ? 'light' : 'dark';
  const base = s.replace(/([?&])theme=(light|dark)(&|$)/, (m, p1, p2, p3) => p3 ? p1 : '').replace(/[?&]$/, '');
  return base + (base.includes('?') ? '&' : '?') + 'theme=' + clean;
};
const currentTheme = () => document.documentElement.getAttribute('data-theme') === 'light' ? 'light' : 'dark';
const safeGetStorage = k => { try { return window.localStorage.getItem(k); } catch (_) { return null; } };
const safeSetStorage = (k, v) => { try { window.localStorage.setItem(k, v); } catch (_) {} };
const getCookie = name => {
  try {
    const m = document.cookie.match(new RegExp('(?:^|;\\s*)' + name + '=([^;]*)'));
    return m ? decodeURIComponent(m[1]) : null;
  } catch (_) { return null; }
};
const fmtSize = b => {
  b = Number(b || 0);
  if (b >= 1073741824) return (b/1073741824).toFixed(2)+' GB';
  if (b >= 1048576) return (b/1048576).toFixed(1)+' MB';
  if (b >= 1024) return Math.round(b/1024)+' KB';
  return b > 0 ? b+' B' : 'Text';
};
const authHeaders = () => state.token ? {'Authorization':'Bearer '+state.token} : {};
const isMobile = () => window.matchMedia && window.matchMedia('(max-width: 760px)').matches;

function applyTheme(t, persist){
  const clean = t === 'light' ? 'light' : 'dark';
  document.documentElement.setAttribute('data-theme', clean);
  const btn = document.getElementById('themeBtn');
  if (btn) btn.textContent = clean === 'light' ? '\u263E Dark' : '\u2600 Light';
  if (persist !== false) {
    safeSetStorage('nomad_theme', clean);
    try { document.cookie = 'nomad_theme=' + clean + '; Path=/; SameSite=Lax; Max-Age=31536000'; } catch (_) {}
  }
  const zf = document.getElementById('zimFrame');
  if (zf && !zf.classList.contains('hidden') && state.zimCurrentUrl) {
    const nextUrl = withThemeParam(withToken(state.zimCurrentUrl), clean);
    state._zimSkipNextHistory = true;
    state.zimCurrentUrl = nextUrl;
    zf.src = nextUrl;
  }
  if (state.doc && state.doc.viewKind === 'text' && document.getElementById('readerModal').classList.contains('open')) {
    if (state.docUseHtml) renderDocHtmlSandbox();
    else renderRichDocBody();
  }
}
function toggleTheme(){ applyTheme(currentTheme() === 'light' ? 'dark' : 'light', true); }
(function initTheme(){
  const saved = safeGetStorage('nomad_theme');
  const cookie = getCookie('nomad_theme');
  const serverAttr = document.documentElement.getAttribute('data-theme');
  const prefersLight = window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches;
  const initial = (saved === 'light' || saved === 'dark') ? saved
    : (cookie === 'light' || cookie === 'dark') ? cookie
    : (serverAttr === 'light' || serverAttr === 'dark') ? serverAttr
    : (prefersLight ? 'light' : 'dark');
  applyTheme(initial, saved === 'light' || saved === 'dark' || cookie === 'light' || cookie === 'dark');
})();

function toggleUploadPanel(){
  if (!state.allowUploads) return;
  document.getElementById('uploadPanel').classList.toggle('hidden');
}

async function init(){
  try{
    const res = await fetch('/api/info');
    const info = await res.json();
    document.getElementById('serverTitle').textContent = info.serverName || 'Campo Libre Server';
    document.getElementById('heroTitle').textContent = info.serverName || 'Shared Field Library';
    document.getElementById('serverSub').textContent = (info.authRequired ? 'Password Protected · ' : 'Open Wi-Fi · ') + 'v' + (info.version || '1.2');
    state.authRequired = !!info.authRequired;
    state.allowUploads = !!info.allowUploads;
    if (!safeGetStorage('nomad_theme') && !getCookie('nomad_theme') && (info.defaultTheme === 'light' || info.defaultTheme === 'dark')) {
      applyTheme(info.defaultTheme, false);
    }
    document.getElementById('uploadToggleBtn').classList.toggle('hidden', !state.allowUploads);
    document.getElementById('logoutBtn').classList.toggle('hidden', !state.authRequired);
    await loadLibrary();
  } catch (e) {
    document.getElementById('appView').classList.remove('hidden');
    document.getElementById('docsGrid').innerHTML = '<div class="err">Unable to reach Campo Libre Server.</div>';
  }
}

async function submitPassword(ev){
  ev.preventDefault();
  const pw = document.getElementById('pwInput').value;
  const errEl = document.getElementById('pwErr');
  errEl.classList.add('hidden');
  const res = await fetch('/api/auth', { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({password: pw}) });
  if (!res.ok) {
    errEl.textContent = 'Incorrect password.';
    errEl.classList.remove('hidden');
    return;
  }
  const data = await res.json();
  state.token = data.token || '';
  document.getElementById('pwInput').value = '';
  await loadLibrary();
}

function logout(){
  state.token = '';
  closeReader();
  closeZim();
  closeKolibri();
  document.cookie = 'nomad_session=; Max-Age=0; path=/';
  document.getElementById('appView').classList.add('hidden');
  document.getElementById('loginView').classList.remove('hidden');
}

async function loadLibrary(){
  const res = await fetch('/api/library', { headers: authHeaders() });
  if (res.status === 401) {
    document.getElementById('appView').classList.add('hidden');
    document.getElementById('loginView').classList.remove('hidden');
    return;
  }
  const data = await res.json();
  document.getElementById('loginView').classList.add('hidden');
  document.getElementById('appView').classList.remove('hidden');
  state.docs = data.docs || [];
  state.packs = data.packs || [];
  state.kolibriPacks = data.kolibriPacks || [];
  document.getElementById('statDocs').textContent = state.docs.length + ' docs';
  document.getElementById('statPacks').textContent = state.packs.length + ' packs';
  const kStat = document.getElementById('statKolibri');
  kStat.textContent = state.kolibriPacks.length + ' kolibri';
  kStat.classList.toggle('hidden', state.kolibriPacks.length === 0);
  renderChips();
  render();
}

function renderChips(){
  const hasMedia = state.docs.some(d => ['image','audio','video'].includes(d.viewKind));
  const cats = ['All','OpenZIM'];
  if (state.kolibriPacks.length) cats.push('Kolibri');
  cats.push('PDF','EPUB','Wikipedia','Field Guide');
  if (hasMedia) cats.push('Media');
  document.getElementById('chipRow').innerHTML = cats.map(c =>
    '<button class="chip '+(state.filter===c?'active':'')+'" onclick="setFilter(\''+c+'\')">'+esc(c)+'</button>'
  ).join('');
}
function setFilter(f){ state.filter = f; renderChips(); render(); }

function onGlobalSearchInput(){
  render();
  clearTimeout(state.deepSearchTimer);
  const q = (document.getElementById('searchInput').value || '').trim();
  if (q.length < 2) {
    document.getElementById('deepSearchSection').classList.add('hidden');
    document.getElementById('deepSearchList').innerHTML = '';
    return;
  }
  state.deepSearchTimer = setTimeout(() => runGlobalDeepSearch(q), 260);
}

async function runGlobalDeepSearch(query){
  const seq = ++state.deepSearchSeq;
  const sec = document.getElementById('deepSearchSection');
  const listEl = document.getElementById('deepSearchList');
  const lbl = document.getElementById('deepSearchLabel');
  try {
    const res = await fetch('/api/search?limit=30&q=' + encodeURIComponent(query), { headers: authHeaders() });
    if (seq !== state.deepSearchSeq || !res.ok) return;
    const data = await res.json();
    const docHits = data.docHits || [];
    const zimHits = data.zimHits || [];
    const kolHits = data.kolibriHits || [];
    const total = docHits.length + zimHits.length + kolHits.length;
    if (!total) {
      sec.classList.add('hidden');
      listEl.innerHTML = '';
      return;
    }
    lbl.textContent = 'Matches Inside Files & Archives (' + total + ')';
    state._deepHits = { query, docHits, zimHits, kolHits };
    let html = '';
    docHits.forEach((h, i) => {
      html += '<button class="deep-hit" onclick="openDeepDocHit('+i+')">' +
        '<div class="deep-hit-top"><span class="match-badge">FILE</span><span class="deep-hit-title">'+esc(h.title)+'</span>' +
        '<span class="deep-hit-sub">'+esc(h.category || '')+(h.heading ? ' · '+esc(h.heading) : '')+'</span></div>' +
        (h.snippet ? '<div class="deep-hit-snip">'+highlightEscaped(h.snippet, query)+'</div>' : '') + '</button>';
    });
    zimHits.forEach((h, i) => {
      html += '<button class="deep-hit" onclick="openDeepZimHit('+i+')">' +
        '<div class="deep-hit-top"><span class="match-badge ok">ZIM '+(h.matchKind==='BODY'?'TEXT':'TITLE')+'</span>' +
        '<span class="deep-hit-title">'+esc(h.title)+'</span><span class="deep-hit-sub">'+esc(h.packTitle || '')+'</span></div>' +
        (h.snippet ? '<div class="deep-hit-snip">'+highlightEscaped(h.snippet, query)+'</div>' : '') + '</button>';
    });
    kolHits.forEach((h, i) => {
      html += '<button class="deep-hit" onclick="openDeepKolibriHit('+i+')">' +
        '<div class="deep-hit-top"><span class="match-badge kol">KOLIBRI</span>' +
        '<span class="deep-hit-title">'+esc(h.title)+'</span><span class="deep-hit-sub">'+esc(h.packTitle || '')+' · '+esc(h.ext || h.kind)+'</span></div>' +
        (h.description ? '<div class="deep-hit-snip">'+highlightEscaped(h.description, query)+'</div>' : '') + '</button>';
    });
    listEl.innerHTML = html;
    sec.classList.remove('hidden');
  } catch (_) {}
}

async function openDeepDocHit(i){
  const ds = state._deepHits;
  if (!ds || !ds.docHits[i]) return;
  const h = ds.docHits[i];
  await openDoc(h.docId, null, ds.query);
}

async function openDeepZimHit(i){
  const ds = state._deepHits;
  if (!ds || !ds.zimHits[i]) return;
  const h = ds.zimHits[i];
  const pIdx = state.packs.findIndex(p => p.id === h.packId);
  if (pIdx < 0) return;
  state._visiblePacks = state.packs;
  await openZim(pIdx, h.viewUrl, ds.query);
}

async function openDeepKolibriHit(i){
  const ds = state._deepHits;
  if (!ds || !ds.kolibriHits[i]) return;
  const h = ds.kolibriHits[i];
  const k = state.kolibriPacks.find(p => p.id === h.packId);
  if (!k) return;
  await openKolibri(k, ds.query);
}

function openActionLabel(d){
  switch (d.viewKind) {
    case 'pdf': return 'Open PDF';
    case 'image': return 'View';
    case 'audio':
    case 'video': return 'Play';
    case 'html':
    case 'file': return 'Open';
    default: return 'Read';
  }
}

function docBadgeText(d){
  if (d.fileExt) return d.fileExt.slice(0,4);
  if (d.sourceKind === 'USER_PDF') return 'PDF';
  if (d.sourceKind === 'USER_EPUB') return 'EPUB';
  return (d.category || 'DOC').slice(0,4);
}

function render(){
  const q = (document.getElementById('searchInput').value || '').trim().toLowerCase();
  const packs = state.filter === 'All' || state.filter === 'OpenZIM'
    ? state.packs.filter(p => !q || (p.title+' '+p.summary).toLowerCase().includes(q)) : [];
  const kPacks = state.filter === 'All' || state.filter === 'Kolibri'
    ? state.kolibriPacks.filter(k => !q || (k.title+' '+k.summary).toLowerCase().includes(q)) : [];
  const docs = (state.filter === 'OpenZIM' || state.filter === 'Kolibri') ? [] : state.docs.filter(d => {
    const matchQ = !q || (d.title+' '+d.category+' '+d.license+' '+(d.fileExt||'')).toLowerCase().includes(q);
    if (!matchQ) return false;
    if (state.filter === 'All') return true;
    if (state.filter === 'PDF') return d.viewKind === 'pdf' || d.sourceKind === 'USER_PDF';
    if (state.filter === 'EPUB') return d.viewKind === 'epub' || d.sourceKind === 'USER_EPUB';
    if (state.filter === 'Wikipedia') return (d.category||'').toLowerCase() === 'wikipedia';
    if (state.filter === 'Field Guide') return d.sourceKind === 'FIELD_GUIDE';
    if (state.filter === 'Media') return ['image','audio','video'].includes(d.viewKind);
    return true;
  });

  const pSec = document.getElementById('packsSection');
  pSec.classList.toggle('hidden', packs.length === 0);
  document.getElementById('packsGrid').innerHTML = packs.map((p, idx) => {
    const iconSrc = withToken(p.iconUrl);
    const dlUrl = withToken(p.downloadUrl);
    return '<article class="card"><div class="card-top" onclick="openZim('+idx+')"><div class="thumb zim">' +
      '<span>ZIM</span><img src="'+esc(iconSrc)+'" alt="" style="position:absolute;inset:0;width:100%;height:100%;object-fit:cover" onerror="this.remove()" />' +
      '<span class="share-dot">&#8599;</span></div><div style="min-width:0;flex:1">' +
      '<div class="card-title">'+esc(p.title)+'</div><div class="card-meta">'+esc(fmtSize(p.byteSize))+' · '+esc(p.license||'OpenZIM')+'</div></div></div>' +
      '<p style="font-size:13px;color:var(--muted);display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden">'+esc(p.summary||'')+'</p>' +
      '<div class="card-actions">' +
      '<button class="btn btn-primary btn-sm" onclick="openZim('+idx+')">Open Archive</button>' +
      '<a class="btn btn-sm" href="'+esc(dlUrl)+'" download>Download</a></div></article>';
  }).join('');
  state._visiblePacks = packs;

  const kSec = document.getElementById('kolibriSection');
  kSec.classList.toggle('hidden', kPacks.length === 0);
  state._visibleKolibri = kPacks;
  document.getElementById('kolibriGrid').innerHTML = kPacks.map((k, idx) => {
    const dlUrl = withToken(k.downloadUrl);
    return '<article class="card"><div class="card-top" onclick="openKolibriByIdx('+idx+')"><div class="thumb kol">' +
      '<span>KOL</span><span class="share-dot">&#8599;</span></div><div style="min-width:0;flex:1">' +
      '<div class="card-title">'+esc(k.title)+'</div><div class="card-meta">'+esc(fmtSize(k.byteSize))+' index · v'+esc(k.version || 1)+' · Kolibri</div></div></div>' +
      '<p style="font-size:13px;color:var(--muted);display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden">'+esc(k.summary||'Interactive learning channel with topics, docs, videos & HTML5 apps.')+'</p>' +
      '<div class="card-actions">' +
      '<button class="btn btn-primary btn-sm" onclick="openKolibriByIdx('+idx+')">Browse Channel</button>' +
      '<a class="btn btn-sm" href="'+esc(dlUrl)+'" download>Download .sqlite3</a></div></article>';
  }).join('');

  document.getElementById('docsSectionLabel').classList.toggle('hidden', docs.length === 0);
  document.getElementById('docsGrid').innerHTML = docs.map(d => {
    const badge = docBadgeText(d);
    const dlUrl = withToken(d.downloadUrl);
    const thumbSrc = d.thumbUrl ? withToken(d.thumbUrl) : '';
    const thumbImg = thumbSrc ? '<img src="'+esc(thumbSrc)+'" alt="" loading="lazy" style="position:absolute;inset:0;width:100%;height:100%;object-fit:cover" onerror="this.remove()" />' : '';
    const label = openActionLabel(d);
    return '<article class="card"><div class="card-top" onclick="openDoc('+Number(d.id)+')"><div class="thumb"><span>'+esc(badge)+'</span>'+thumbImg+'<span class="share-dot">&#8599;</span></div><div style="min-width:0;flex:1">' +
      '<div class="card-title">'+esc(d.title)+'</div><div class="card-meta">'+esc(d.category)+' · '+esc(fmtSize(d.byteSize))+' · '+esc(d.license||'')+'</div></div></div>' +
      '<div class="card-actions"><button class="btn btn-primary btn-sm" onclick="openDoc('+Number(d.id)+')">'+esc(label)+'</button>' +
      '<a class="btn btn-sm" href="'+esc(dlUrl)+'" download>Download</a></div></article>';
  }).join('');

  const hasDeep = !document.getElementById('deepSearchSection').classList.contains('hidden');
  document.getElementById('emptyState').classList.toggle('hidden', packs.length + kPacks.length + docs.length > 0 || hasDeep);
}

/* ---------- Unified Document & PDF Reader ---------- */
function stopSpeech(){
  if ('speechSynthesis' in window) {
    try { window.speechSynthesis.cancel(); } catch (_) {}
  }
  state.isSpeaking = false;
  state.zimSpeaking = false;
}

function resetReaderSurface(){
  stopSpeech();
  clearTimeout(state.pdfChromeTimer);
  if (state.pdfIo) { state.pdfIo.disconnect(); state.pdfIo = null; }
  if (document.fullscreenElement && document.exitFullscreen) {
    try { document.exitFullscreen(); } catch (_) {}
  }
  const modalBg = document.getElementById('readerModal');
  const dialog = document.getElementById('readerDialog');
  modalBg.classList.remove('fullscreen');
  dialog.classList.remove('modal-wide', 'modal-fullscreen', 'fs-pdf-mode', 'chrome-hidden');
  document.getElementById('readerDropdown').classList.remove('open');
  document.getElementById('epubBar').classList.add('hidden');
  document.getElementById('readerFindBar').classList.add('hidden');
  document.getElementById('readerFindInput').value = '';
  document.getElementById('readerFindHits').classList.add('hidden');
  document.getElementById('readerProgressFill').style.width = '0%';
  document.getElementById('readerProgressTrack').classList.remove('hidden');
  const body = document.getElementById('readerBody');
  const frameWrap = document.getElementById('readerFrameWrap');
  const pdfShell = document.getElementById('pdfShell');
  const pdfFooter = document.getElementById('pdfFooter');
  body.classList.remove('hidden');
  body.innerHTML = '';
  body.removeAttribute('dir');
  frameWrap.classList.add('hidden');
  frameWrap.innerHTML = '';
  pdfShell.classList.add('hidden');
  pdfFooter.classList.add('hidden');
  document.getElementById('pdfPreviewRail').classList.add('hidden');
  document.getElementById('pdfPreviewRail').innerHTML = '';
  document.getElementById('pdfViewport').innerHTML = '';

  clearTimeout(state.pdfSearchTimer);
  document.getElementById('pdfSearchResults').classList.add('hidden');
  document.getElementById('pdfSearchResults').innerHTML = '';
  document.getElementById('readerFindPrevBtn').classList.add('hidden');
  document.getElementById('readerFindNextBtn').classList.add('hidden');
  state.doc = null;
  state.docUseHtml = false;
  state.docFindVisible = false;
  state.docFindQuery = '';
  state.docLangSubmenu = false;
  state.docProgress = 0;
  state.pdfPageCount = 0;
  state.pdfAspectRatios = [];
  state.pdfPageIndex = 0;
  state.pdfZoom = 1;
  state.pdfInvert = false;
  state.pdfPreviews = false;
  state.pdfFullscreen = false;
  state.epub = null;
  state.epubIdx = 0;
  state.epubMatchChapters = [];
  state.epubMatchCursor = -1;
}

async function openDoc(id, langCode, initialFindQuery){
  const qLang = langCode ? ('?lang=' + encodeURIComponent(langCode)) : '';
  const res = await fetch('/api/doc/' + id + qLang, { headers: authHeaders() });
  if (res.status === 401) { logout(); return; }
  if (!res.ok) return;
  const doc = await res.json();

  // If switching language on the same open document, preserve view mode (serif/html) & find bar
  const sameDocLangSwitch = !!(state.doc && state.doc.id === doc.id && langCode);
  const prevUseHtml = state.docUseHtml;
  const prevFindVis = state.docFindVisible;
  const prevFindQ = state.docFindQuery;

  if (!sameDocLangSwitch) {
    resetReaderSurface();
  } else {
    stopSpeech();
    state.docLangSubmenu = false;
  }

  state.doc = doc;
  if (sameDocLangSwitch) {
    state.docUseHtml = prevUseHtml;
    state.docFindVisible = prevFindVis;
    state.docFindQuery = prevFindQ;
  } else {
    state.docProgress = Number(doc.readProgressPct || 0);
    if (initialFindQuery && initialFindQuery.trim().length >= 2) {
      state.docFindVisible = true;
      state.docFindQuery = initialFindQuery.trim();
      document.getElementById('readerFindInput').value = state.docFindQuery;
    }
  }

  document.getElementById('readerTitle').textContent = doc.title || 'Document';
  updateReaderSubtitle();
  renderReaderDropdown();

  const viewUrl = withToken(doc.viewUrl || ('/api/view/doc/' + id));
  const body = document.getElementById('readerBody');
  const frameWrap = document.getElementById('readerFrameWrap');
  const dialog = document.getElementById('readerDialog');

  if (doc.viewKind === 'pdf') {
    dialog.classList.add('modal-wide');
    body.classList.add('hidden');
    document.getElementById('pdfShell').classList.remove('hidden');
    document.getElementById('pdfFooter').classList.remove('hidden');
    document.getElementById('readerModal').classList.add('open');
    await initPdfViewer(doc);
    if (state.docFindVisible && state.docFindQuery) {
      updateFindUi();
      runPdfContentSearch(state.docFindQuery);
    }
    return;
  }

  if (doc.viewKind === 'epub') {
    body.innerHTML = '<div class="empty">Loading EPUB chapters…</div>';
    document.getElementById('readerModal').classList.add('open');
    const epRes = await fetch('/api/doc/' + id + '/epub', { headers: authHeaders() });
    if (epRes.ok) {
      const ep = await epRes.json();
      if (ep.chapters && ep.chapters.length) {
        state.epub = ep;
        state.epubIdx = 0;
        if (ep.author) {
          document.getElementById('readerMeta').textContent = ep.author + ' · ' + ep.chapters.length + ' chapters';
        }
        const sel = document.getElementById('epubSelect');
        sel.innerHTML = ep.chapters.map((c, i) => '<option value="'+i+'">'+esc((i+1)+'. '+c.title)+'</option>').join('');
        document.getElementById('epubBar').classList.remove('hidden');
        if (state.docFindVisible && state.docFindQuery) {
          updateFindUi();
          if (state.epubMatchChapters.length) state.epubIdx = state.epubMatchChapters[0];
        }
        renderEpubChapter();
        renderReaderDropdown();
        return;
      }
    }
    renderRichDocBody();
    return;
  }

  if (doc.viewKind === 'image') {
    dialog.classList.add('modal-wide');
    body.classList.add('hidden');
    frameWrap.classList.remove('hidden');
    frameWrap.innerHTML = '<div class="media-stage"><img src="'+esc(viewUrl)+'" alt="'+esc(doc.title)+'" /></div>';
    document.getElementById('readerModal').classList.add('open');
    return;
  }

  if (doc.viewKind === 'audio') {
    body.classList.add('hidden');
    frameWrap.classList.remove('hidden');
    frameWrap.innerHTML = '<div class="media-stage"><strong style="font-size:17px">'+esc(doc.title)+'</strong>' +
      '<audio controls autoplay preload="metadata" src="'+esc(viewUrl)+'"></audio></div>';
    document.getElementById('readerModal').classList.add('open');
    return;
  }

  if (doc.viewKind === 'video') {
    dialog.classList.add('modal-wide');
    body.classList.add('hidden');
    frameWrap.classList.remove('hidden');
    frameWrap.innerHTML = '<div class="media-stage"><video controls preload="metadata" src="'+esc(viewUrl)+'"></video></div>';
    document.getElementById('readerModal').classList.add('open');
    return;
  }

  if (doc.viewKind === 'html') {
    dialog.classList.add('modal-wide');
    body.classList.add('hidden');
    frameWrap.classList.remove('hidden');
    frameWrap.innerHTML = '<iframe class="viewer-frame" sandbox="" referrerpolicy="no-referrer" src="'+esc(viewUrl)+'" title="'+esc(doc.title)+'"></iframe>';
    document.getElementById('readerModal').classList.add('open');
    return;
  }

  if (doc.viewKind === 'file') {
    const dlUrl = withToken(doc.downloadUrl);
    body.innerHTML = '<div class="empty"><p style="margin-bottom:14px">Open this file directly in your browser or save a local copy.</p>' +
      '<div style="display:flex;gap:8px;justify-content:center;flex-wrap:wrap">' +
      '<a class="btn btn-primary" href="'+esc(viewUrl)+'" target="_blank" rel="noopener">Open in Browser</a>' +
      '<a class="btn" href="'+esc(dlUrl)+'" download>Download File</a></div></div>';
    document.getElementById('readerModal').classList.add('open');
    return;
  }

  // Rich Article / Field Guide Reader
  document.getElementById('readerModal').classList.add('open');
  if (state.docUseHtml) renderDocHtmlSandbox();
  else renderRichDocBody();
  updateFindUi();
}

function updateReaderSubtitle(){
  const d = state.doc;
  if (!d) return;
  const metaEl = document.getElementById('readerMeta');
  const fillEl = document.getElementById('readerProgressFill');
  if (d.viewKind === 'pdf') {
    const total = state.pdfPageCount;
    const pct = total > 0 ? Math.round(((state.pdfPageIndex + 1) / total) * 100) : 0;
    metaEl.textContent = total > 0
      ? ('PDF · Page ' + (state.pdfPageIndex + 1) + '/' + total + ' · ' + fmtSize(d.byteSize))
      : ('PDF · ' + fmtSize(d.byteSize));
    fillEl.style.width = pct + '%';
    return;
  }
  const pct = Math.max(Number(d.readProgressPct || 0), state.docProgress);
  fillEl.style.width = Math.min(100, Math.max(0, pct)) + '%';
  let sub = (d.category || '') + (d.license ? ' · ' + d.license : '') + ' · ' + pct + '% read';
  if (d.sourceKind === 'FIELD_GUIDE' && d.langOption && d.langOption.shortBadge) {
    sub += ' · ' + d.langOption.shortBadge;
  }
  metaEl.textContent = sub;
}

function toggleReaderMenu(ev){
  if (ev) ev.stopPropagation();
  const dd = document.getElementById('readerDropdown');
  const willOpen = !dd.classList.contains('open');
  if (willOpen) {
    state.docLangSubmenu = false;
    renderReaderDropdown();
    dd.classList.add('open');
    if (state.pdfFullscreen) revealPdfChrome(false);
  } else {
    dd.classList.remove('open');
  }
}

function closeReaderMenu(){
  document.getElementById('readerDropdown').classList.remove('open');
}

document.addEventListener('click', ev => {
  const anchor = document.getElementById('readerMenuAnchor');
  if (anchor && !anchor.contains(ev.target)) {
    closeReaderMenu();
  }
  const zimAnchor = document.getElementById('zimMenuAnchor');
  if (zimAnchor && !zimAnchor.contains(ev.target)) {
    closeZimMenu();
  }
});

function renderReaderDropdown(){
  const d = state.doc;
  const dd = document.getElementById('readerDropdown');
  if (!d) { dd.innerHTML = ''; return; }
  const dlUrl = withToken(d.downloadUrl);
  const viewUrl = withToken(d.viewUrl || ('/api/view/doc/' + d.id));

  if (d.viewKind === 'pdf') {
    let html = '';
    html += '<button class="menu-item '+(state.docFindVisible?'active':'')+'" onclick="toggleFindBar()">' +
      '<span class="mi-ic">&#8981;</span><span>'+esc(state.docFindVisible ? 'Hide search bar' : 'Search inside PDF')+'</span></button>';
    html += '<button class="menu-item '+(state.pdfFullscreen?'active':'')+'" onclick="togglePdfFullscreen()">' +
      '<span class="mi-ic">[ ]</span><span>'+esc(state.pdfFullscreen ? 'Exit fullscreen' : 'Fullscreen mode')+'</span></button>';
    if (state.pdfPageCount > 0) {
      html += '<button class="menu-item '+(state.pdfPreviews?'active':'')+'" onclick="togglePdfPreviews()">' +
        '<span class="mi-ic">&#9638;</span><span>'+esc(state.pdfPreviews ? 'Hide page previews' : 'Show page previews')+'</span></button>';
    }
    html += '<button class="menu-item '+(state.pdfInvert?'active':'')+'" onclick="togglePdfInvert()">' +
      '<span class="mi-ic">&#9788;</span><span>'+esc(state.pdfInvert ? 'Switch to light paper' : 'Switch to dark paper')+'</span></button>';
    html += '<div class="menu-sep"></div>';
    html += '<a class="menu-item" href="'+esc(viewUrl)+'" target="_blank" rel="noopener" onclick="closeReaderMenu()">' +
      '<span class="mi-ic">&#8599;</span><span>Open in new tab</span></a>';
    html += '<a class="menu-item" href="'+esc(dlUrl)+'" download onclick="closeReaderMenu()">' +
      '<span class="mi-ic">&#8595;</span><span>Download PDF</span></a>';
    dd.innerHTML = html;
    return;
  }

  if (state.docLangSubmenu && d.supportedLanguages && d.supportedLanguages.length) {
    let html = '<button class="menu-item" onclick="setDocLangSubmenu(false)">' +
      '<span class="mi-ic">&#8592;</span><span>Back to tools</span></button><div class="menu-sep"></div>';
    html += d.supportedLanguages.map(opt => {
      const active = opt.code === d.guideLanguageCode;
      return '<button class="menu-item '+(active?'active':'')+'" onclick="selectGuideLanguage(\''+esc(opt.code)+'\')">' +
        '<span class="mi-ic">'+esc(opt.shortBadge)+'</span>' +
        '<span style="flex:1"><span>'+esc(opt.nativeName)+'</span>' +
        (opt.nativeName !== opt.englishName ? '<span class="mi-sub">'+esc(opt.englishName)+'</span>' : '') +
        '</span>' + (active ? '<span class="mi-ic">&#10003;</span>' : '') + '</button>';
    }).join('');
    dd.innerHTML = html;
    return;
  }

  let html = '';
  const chunks = (d.chunks || []);
  if (d.viewKind === 'text' || d.viewKind === 'epub') {
    if ('speechSynthesis' in window) {
      html += '<button class="menu-item '+(state.isSpeaking?'active':'')+'" onclick="toggleSpeakDoc()">' +
        '<span class="mi-ic">&#9834;</span><span>'+esc(state.isSpeaking ? 'Stop listening' : 'Listen offline')+'</span></button>';
    }
    if (d.viewKind === 'text' && chunks.length >= 2) {
      html += '<button class="menu-item" onclick="openChaptersModal()">' +
        '<span class="mi-ic">&#9776;</span><span>Chapters &amp; sections</span></button>';
    }
    html += '<button class="menu-item '+(state.docFindVisible?'active':'')+'" onclick="toggleFindBar()">' +
      '<span class="mi-ic">&#8981;</span><span>'+esc(state.docFindVisible ? 'Hide find bar' : (d.viewKind === 'epub' ? 'Find in book' : 'Find in article'))+'</span></button>';
    if (d.viewKind === 'text') {
      html += '<button class="menu-item '+(state.docUseHtml?'active':'')+'" onclick="toggleDocHtmlMode()">' +
        '<span class="mi-ic">&lt;/&gt;</span><span>'+esc(state.docUseHtml ? 'Switch to serif reader' : 'Switch to HTML view')+'</span></button>';
    }
    if (d.supportedLanguages && d.supportedLanguages.length) {
      const badge = (d.langOption && d.langOption.shortBadge) ? d.langOption.shortBadge : 'EN';
      const nat = (d.langOption && d.langOption.nativeName) ? d.langOption.nativeName : 'English';
      html += '<button class="menu-item" onclick="setDocLangSubmenu(true)">' +
        '<span class="mi-ic">&#9672;</span><span style="flex:1"><span>Guide language</span><span class="mi-sub">'+esc(badge+' · '+nat)+'</span></span><span class="mi-ic">&#8250;</span></button>';
    }
    html += '<div class="menu-sep"></div>';
  }
  html += '<a class="menu-item" href="'+esc(viewUrl)+'" target="_blank" rel="noopener" onclick="closeReaderMenu()">' +
    '<span class="mi-ic">&#8599;</span><span>Open in new tab</span></a>';
  html += '<a class="menu-item" href="'+esc(dlUrl)+'" download onclick="closeReaderMenu()">' +
    '<span class="mi-ic">&#8595;</span><span>Download</span></a>';
  dd.innerHTML = html;
}

function setDocLangSubmenu(show){
  state.docLangSubmenu = !!show;
  renderReaderDropdown();
}

function selectGuideLanguage(code){
  if (!state.doc) return;
  closeReaderMenu();
  openDoc(state.doc.id, code);
}

function onReaderBack(){
  if (state.doc && state.doc.viewKind === 'pdf' && state.pdfFullscreen) {
    setPdfFullscreen(false);
    return;
  }
  closeReader();
}

/* ---------- Document / Field Guide Rich Rendering ---------- */
const FIG_RE = /^\[figure:([a-zA-Z0-9_]+)\|([^\]]*)\]$/;
const STEP_RE = /^(\d{1,2})\.\s+(.+)$/;

function highlightEscaped(text, query){
  const escaped = esc(text);
  const q = (query || '').trim();
  if (q.length < 2) return escaped;
  const qEsc = esc(q).replace(/[.*+?^$|()\[\]\\{}]/g, '\\' + '$&');
  return escaped.replace(new RegExp(qEsc, 'gi'), m => '<mark>' + m + '</mark>');
}

function renderRichDocBody(){
  const d = state.doc;
  const body = document.getElementById('readerBody');
  const frameWrap = document.getElementById('readerFrameWrap');
  frameWrap.classList.add('hidden');
  frameWrap.innerHTML = '';
  body.classList.remove('hidden');

  const isRtl = d && d.guideLanguageCode === 'ar';
  body.setAttribute('dir', isRtl ? 'rtl' : 'ltr');

  const chunks = (d && d.chunks) || [];
  if (!chunks.length) {
    body.innerHTML = '<div class="empty">No text preview available — use New Tab or Download.</div>';
    return;
  }

  const langOpt = (d && d.langOption) || { warningLabel:'FIELD WARNING', checklistLabel:'GEAR CHECKLIST', tipLabel:'FIELD TIP' };
  const figuresMap = (d && d.figures) || {};
  const q = state.docFindQuery || '';
  const theme = currentTheme();

  let html = '<div class="reader-doc-wrap">';
  if (d.sha256) {
    html += '<div class="sha-pill">SHA-256: ' + esc(String(d.sha256).slice(0, 24)) + '…</div>';
  }

  chunks.forEach((c, idx) => {
    html += '<section id="doc-sec-'+idx+'">';
    if (c.heading) {
      html += '<h3>' + highlightEscaped(c.heading, q) + '</h3>';
    }
    const cleaned = String(c.content || '').replace(/^#+\s*.*\n?/gm, '').trim() || String(c.content || '');
    const lines = cleaned.split(/\r?\n/).map(s => s.trim()).filter(Boolean);
    lines.forEach(line => {
      const figMatch = FIG_RE.exec(line);
      if (figMatch) {
        const key = figMatch[1];
        const caption = figMatch[2] || '';
        const spec = figuresMap[key] || { title: key, legend: '' };
        const displayTitle = caption || spec.title || key;
        const figUrl = withToken('/api/guide-figure/' + encodeURIComponent(key) + '?theme=' + theme);
        html += '<figure class="fg-figure">' +
          '<div class="fg-figure-media" onclick="openFigureModal(\''+esc(key)+'\',\''+esc(displayTitle)+'\')">' +
          '<img src="'+esc(figUrl)+'" alt="'+esc(displayTitle)+'" loading="lazy" /></div>' +
          '<div class="fg-figure-foot"><div style="min-width:0;flex:1">' +
          '<div class="fg-figure-title">'+esc(displayTitle)+'</div>' +
          (spec.legend ? '<div class="fg-figure-legend">'+esc(spec.legend)+'</div>' : '') +
          '</div><button class="btn btn-sm" onclick="openFigureModal(\''+esc(key)+'\',\''+esc(displayTitle)+'\')">Zoom</button></div></figure>';
        return;
      }
      const upper = line.toUpperCase();
      if (upper.startsWith('WARNING:')) {
        const msg = line.slice(line.indexOf(':') + 1).trim();
        html += '<div class="fg-callout warn"><div class="fg-callout-lbl">&#9888; '+esc(langOpt.warningLabel || 'FIELD WARNING')+'</div><div>'+highlightEscaped(msg, q)+'</div></div>';
        return;
      }
      if (upper.startsWith('CHECKLIST:')) {
        const msg = line.slice(line.indexOf(':') + 1).trim();
        html += '<div class="fg-callout ok"><div class="fg-callout-lbl">&#9745; '+esc(langOpt.checklistLabel || 'GEAR CHECKLIST')+'</div><div>'+highlightEscaped(msg, q)+'</div></div>';
        return;
      }
      if (upper.startsWith('TIP:')) {
        const msg = line.slice(line.indexOf(':') + 1).trim();
        html += '<div class="fg-callout tip"><div class="fg-callout-lbl">&#9733; '+esc(langOpt.tipLabel || 'FIELD TIP')+'</div><div>'+highlightEscaped(msg, q)+'</div></div>';
        return;
      }
      const stepMatch = STEP_RE.exec(line);
      if (stepMatch) {
        const num = String(stepMatch[1]).padStart(2, '0');
        html += '<div class="fg-step"><span class="fg-step-num">'+esc(num)+'</span><div>'+highlightEscaped(stepMatch[2], q)+'</div></div>';
        return;
      }
      html += '<p>' + highlightEscaped(line, q) + '</p>';
    });
    html += '</section>';
  });

  if (d.relatedDocs && d.relatedDocs.length) {
    html += '<div class="related-box"><div class="related-title">Cross-linked offline articles</div><div class="related-list">';
    d.relatedDocs.forEach(rel => {
      html += '<button class="related-chip" onclick="openDoc('+Number(rel.id)+')">' +
        '<div>'+esc(rel.title)+'</div><div class="brand-sub">'+esc(rel.category)+'</div></button>';
    });
    html += '</div></div>';
  }
  html += '</div>';
  body.innerHTML = html;
}

function renderDocHtmlSandbox(){
  const d = state.doc;
  if (!d) return;
  const body = document.getElementById('readerBody');
  const frameWrap = document.getElementById('readerFrameWrap');
  body.classList.add('hidden');
  frameWrap.classList.remove('hidden');
  let url = withToken(d.viewUrl || ('/api/view/doc/' + d.id));
  if (state.docFindQuery && state.docFindQuery.trim().length >= 2) {
    url += (url.includes('?') ? '&' : '?') + 'q=' + encodeURIComponent(state.docFindQuery.trim());
  }
  url += (url.includes('?') ? '&' : '?') + 'theme=' + currentTheme();
  frameWrap.innerHTML = '<div class="sandbox-banner">&#128737; SANDBOXED HTML VIEW · JS OFF · CSP LOCKED</div>' +
    '<iframe class="viewer-frame" sandbox="" referrerpolicy="no-referrer" src="'+esc(url)+'" title="'+esc(d.title)+'"></iframe>';
}

function toggleDocHtmlMode(){
  closeReaderMenu();
  state.docUseHtml = !state.docUseHtml;
  renderReaderDropdown();
  if (state.docUseHtml) renderDocHtmlSandbox();
  else renderRichDocBody();
}

function toggleFindBar(){
  closeReaderMenu();
  state.docFindVisible = !state.docFindVisible;
  updateFindUi();
  if (state.docFindVisible) {
    setTimeout(() => document.getElementById('readerFindInput').focus(), 40);
  } else {
    state.docFindQuery = '';
    document.getElementById('readerFindInput').value = '';
    document.getElementById('pdfSearchResults').classList.add('hidden');
    if (state.doc && state.doc.viewKind === 'epub') renderEpubChapter();
    else if (state.doc && state.doc.viewKind === 'text') {
      if (state.docUseHtml) renderDocHtmlSandbox(); else renderRichDocBody();
    }
  }
}

function closeFindBar(){
  state.docFindVisible = false;
  state.docFindQuery = '';
  document.getElementById('readerFindInput').value = '';
  document.getElementById('pdfSearchResults').classList.add('hidden');
  updateFindUi();
  renderReaderDropdown();
  if (state.doc && state.doc.viewKind === 'epub') renderEpubChapter();
  else if (state.doc && state.doc.viewKind === 'text') {
    if (state.docUseHtml) renderDocHtmlSandbox(); else renderRichDocBody();
  }
}

function onReaderFindInput(){
  state.docFindQuery = document.getElementById('readerFindInput').value || '';
  updateFindUi();
  if (!state.doc) return;
  if (state.doc.viewKind === 'pdf') {
    clearTimeout(state.pdfSearchTimer);
    const q = state.docFindQuery.trim();
    if (q.length < 2) {
      document.getElementById('pdfSearchResults').classList.add('hidden');
      return;
    }
    state.pdfSearchTimer = setTimeout(() => runPdfContentSearch(q), 220);
  } else if (state.doc.viewKind === 'epub') {
    if (state.epubMatchChapters.length && !state.epubMatchChapters.includes(state.epubIdx)) {
      state.epubIdx = state.epubMatchChapters[0];
      state.epubMatchCursor = 0;
    }
    renderEpubChapter();
  } else {
    if (state.docUseHtml) renderDocHtmlSandbox(); else renderRichDocBody();
  }
}

function stepReaderFind(delta){
  if (!state.doc || state.doc.viewKind !== 'epub' || !state.epubMatchChapters.length) return;
  const len = state.epubMatchChapters.length;
  state.epubMatchCursor = (state.epubMatchCursor + delta + len) % len;
  state.epubIdx = state.epubMatchChapters[state.epubMatchCursor];
  renderEpubChapter();
  updateFindUi();
}

async function runPdfContentSearch(q){
  if (!state.doc || state.doc.viewKind !== 'pdf') return;
  const resEl = document.getElementById('pdfSearchResults');
  const hitsEl = document.getElementById('readerFindHits');
  try {
    const res = await fetch('/api/doc/' + state.doc.id + '/search?q=' + encodeURIComponent(q), { headers: authHeaders() });
    if (!res.ok) return;
    const data = await res.json();
    const hits = data.hits || [];
    hitsEl.textContent = hits.length + (hits.length === 1 ? ' match' : ' matches');
    hitsEl.style.color = hits.length > 0 ? 'var(--ok)' : 'var(--err)';
    hitsEl.classList.remove('hidden');
    if (!hits.length) {
      resEl.innerHTML = '<div style="font-size:12px;color:var(--muted)">No text matches found in indexed PDF sections.</div>';
      resEl.classList.remove('hidden');
      return;
    }
    resEl.innerHTML = hits.map(h => {
      const m = (h.heading || '').match(/page\s*(\d+)/i);
      const pg = m ? Math.max(0, Number(m[1]) - 1) : -1;
      const action = pg >= 0 && pg < state.pdfPageCount ? 'onclick="jumpPdfPage('+pg+')"' : '';
      return '<button class="pdf-search-hit" '+action+'><strong>'+esc(h.heading || 'Match')+'</strong><div style="color:var(--muted);margin-top:2px">'+highlightEscaped(h.snippet || '', q)+'</div></button>';
    }).join('');
    resEl.classList.remove('hidden');
  } catch (_) {}
}

function updateFindUi(){
  const bar = document.getElementById('readerFindBar');
  bar.classList.toggle('hidden', !state.docFindVisible);
  const hitsEl = document.getElementById('readerFindHits');
  const prevBtn = document.getElementById('readerFindPrevBtn');
  const nextBtn = document.getElementById('readerFindNextBtn');
  const isEpub = !!(state.doc && state.doc.viewKind === 'epub');
  prevBtn.classList.toggle('hidden', !isEpub);
  nextBtn.classList.toggle('hidden', !isEpub);
  const q = (state.docFindQuery || '').trim();
  if (!state.docFindVisible || q.length < 2 || !state.doc) {
    hitsEl.classList.add('hidden');
    state.epubMatchChapters = [];
    state.epubMatchCursor = -1;
    return;
  }
  if (state.doc.viewKind === 'pdf') return;
  const qEsc = q.replace(/[.*+?^$|()\[\]\\{}]/g, '\\' + '$&');
  const re = new RegExp(qEsc, 'gi');
  if (isEpub && state.epub && state.epub.chapters) {
    const matchingCh = [];
    let total = 0;
    state.epub.chapters.forEach((ch, idx) => {
      const m = ((ch.title || '') + ' ' + (ch.text || '')).match(re);
      if (m && m.length) { matchingCh.push(idx); total += m.length; }
    });
    state.epubMatchChapters = matchingCh;
    const pos = matchingCh.indexOf(state.epubIdx);
    state.epubMatchCursor = pos >= 0 ? pos : 0;
    hitsEl.textContent = total + ' in ' + matchingCh.length + ' ch';
    hitsEl.style.color = total > 0 ? 'var(--ok)' : 'var(--err)';
    hitsEl.classList.remove('hidden');
    return;
  }
  let count = 0;
  (state.doc.chunks || []).forEach(c => {
    const txt = (c.heading || '') + ' ' + (c.content || '');
    const m = txt.match(re);
    if (m) count += m.length;
  });
  hitsEl.textContent = count + (count === 1 ? ' hit' : ' hits');
  hitsEl.style.color = count > 0 ? 'var(--ok)' : 'var(--err)';
  hitsEl.classList.remove('hidden');
}

function onReaderBodyScroll(){
  const d = state.doc;
  if (!d || d.viewKind === 'pdf' || d.viewKind === 'epub') return;
  const body = document.getElementById('readerBody');
  const maxScroll = Math.max(1, body.scrollHeight - body.clientHeight);
  const pct = Math.min(100, Math.max(0, Math.round((body.scrollTop / maxScroll) * 100)));
  if (pct > state.docProgress) {
    state.docProgress = pct;
    updateReaderSubtitle();
  }
}

function openChaptersModal(){
  closeReaderMenu();
  const chunks = (state.doc && state.doc.chunks) || [];
  document.getElementById('chaptersList').innerHTML = chunks.map((c, idx) =>
    '<button class="chapter-btn" onclick="jumpToDocSection('+idx+')">' +
    '<span class="chapter-num">'+String(idx+1).padStart(2,'0')+'</span>' +
    '<span>'+esc(c.heading || ('Section '+(idx+1)))+'</span></button>'
  ).join('');
  document.getElementById('chaptersModal').classList.add('open');
}
function closeChaptersModal(){ document.getElementById('chaptersModal').classList.remove('open'); }
function jumpToDocSection(idx){
  closeChaptersModal();
  if (state.docUseHtml) {
    state.docUseHtml = false;
    renderReaderDropdown();
    renderRichDocBody();
  }
  const el = document.getElementById('doc-sec-' + idx);
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

function openFigureModal(key, title){
  const figuresMap = (state.doc && state.doc.figures) || {};
  const spec = figuresMap[key] || { title: title, legend: '' };
  const figUrl = withToken('/api/guide-figure/' + encodeURIComponent(key) + '?theme=' + currentTheme());
  state.figureZoom = 1;
  document.getElementById('figureModalTitle').textContent = title || spec.title || 'Figure';
  const img = document.getElementById('figureModalImg');
  img.src = figUrl;
  img.style.transform = 'scale(1)';
  document.getElementById('figureZoomBadge').textContent = '100%';
  document.getElementById('figureModalLegend').textContent = spec.legend || '';
  document.getElementById('figureModal').classList.add('open');
}
function stepFigureZoom(delta){
  state.figureZoom = Math.min(3, Math.max(1, Number((state.figureZoom + delta).toFixed(2))));
  document.getElementById('figureModalImg').style.transform = 'scale(' + state.figureZoom + ')';
  document.getElementById('figureZoomBadge').textContent = Math.round(state.figureZoom * 100) + '%';
}
function closeFigureModal(){ document.getElementById('figureModal').classList.remove('open'); }

function toggleSpeakDoc(){
  closeReaderMenu();
  if (!('speechSynthesis' in window) || !state.doc) return;
  if (state.isSpeaking) {
    stopSpeech();
    renderReaderDropdown();
    return;
  }
  let text = '';
  if (state.epub && state.epub.chapters && state.epub.chapters[state.epubIdx]) {
    const ch = state.epub.chapters[state.epubIdx];
    text = ch.title + '. ' + ch.text;
  } else {
    text = (state.doc.chunks || []).map(c => (c.heading || '') + '. ' + (c.content || '').replace(/\[figure:[^\]]*\]/g, '')).join('\n\n');
  }
  if (!text.trim()) return;
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text.slice(0, 12000));
    if (state.doc.guideLanguageCode) utter.lang = state.doc.guideLanguageCode;
    utter.onend = () => { state.isSpeaking = false; renderReaderDropdown(); };
    utter.onerror = () => { state.isSpeaking = false; renderReaderDropdown(); };
    state.isSpeaking = true;
    renderReaderDropdown();
    window.speechSynthesis.speak(utter);
  } catch (_) {
    state.isSpeaking = false;
  }
}

/* ---------- Native PDF Viewer (White Paper + Left Rail + Fullscreen Auto-Hide) ---------- */
async function initPdfViewer(doc){
  const viewport = document.getElementById('pdfViewport');
  viewport.innerHTML = '<div class="empty">Rendering offline PDF pages…</div>';
  const res = await fetch('/api/doc/' + doc.id + '/pdf-info', { headers: authHeaders() });
  if (res.status === 401) { logout(); return; }
  if (!res.ok) {
    viewport.innerHTML = '<div class="err">Could not inspect PDF file. <a style="color:var(--accent)" href="'+esc(withToken(doc.downloadUrl))+'" download>Download PDF</a></div>';
    return;
  }
  const info = await res.json();
  state.pdfPageCount = Number(info.pageCount || 0);
  state.pdfAspectRatios = info.aspectRatios || [];
  state.pdfPageIndex = 0;
  state.pdfZoom = 1;
  state.pdfInvert = false;
  state.pdfPreviews = false;

  updateReaderSubtitle();
  renderReaderDropdown();
  updatePdfFooter();

  if (state.pdfPageCount <= 0) {
    viewport.innerHTML = '<div class="empty">PDF contains 0 pages.</div>';
    return;
  }

  // Build page slots (white paper by default)
  let pagesHtml = '';
  for (let i = 0; i < state.pdfPageCount; i++) {
    const ratio = state.pdfAspectRatios[i] || 0.75;
    const pageUrl = withToken('/api/doc/' + doc.id + '/pdf-page?page=' + i + '&width=1080');
    pagesHtml += '<div class="pdf-page-card" id="pdf-page-'+i+'" data-page="'+i+'" style="aspect-ratio:'+ratio+';width:min(100%,860px)">' +
      '<img data-src="'+esc(pageUrl)+'" alt="Page '+(i+1)+'" '+(i < 3 ? 'src="'+esc(pageUrl)+'"' : '')+' />' +
      '<span class="pdf-page-badge">'+(i+1)+'</span></div>';
  }
  viewport.innerHTML = pagesHtml;
  applyPdfZoomAndPaperStyles();

  // Left preview thumbnail rail
  let railHtml = '';
  for (let i = 0; i < state.pdfPageCount; i++) {
    const thumbUrl = withToken('/api/doc/' + doc.id + '/pdf-thumb?page=' + i);
    railHtml += '<button class="pdf-thumb-btn '+(i===0?'active':'')+'" id="pdf-thumb-'+i+'" onclick="jumpPdfPage('+i+')">' +
      '<div class="pdf-thumb-paper"><img loading="lazy" src="'+esc(thumbUrl)+'" alt="Page '+(i+1)+' preview" /></div>' +
      '<span class="pdf-thumb-num">'+(i+1)+'</span></button>';
  }
  document.getElementById('pdfPreviewRail').innerHTML = railHtml;

  // Lazy load page images + track current visible page
  if (state.pdfIo) state.pdfIo.disconnect();
  state.pdfIo = new IntersectionObserver(entries => {
    let bestIdx = state.pdfPageIndex;
    let bestRatio = -1;
    entries.forEach(en => {
      const idx = Number(en.target.getAttribute('data-page'));
      if (en.isIntersecting) {
        const img = en.target.querySelector('img');
        if (img && !img.getAttribute('src')) {
          img.setAttribute('src', img.getAttribute('data-src'));
        }
        if (en.intersectionRatio > bestRatio) {
          bestRatio = en.intersectionRatio;
          bestIdx = idx;
        }
      }
    });
    if (bestRatio > 0 && bestIdx !== state.pdfPageIndex) {
      setActivePdfPage(bestIdx);
    }
  }, { root: viewport, threshold: [0.1, 0.45, 0.75] });

  document.querySelectorAll('#pdfViewport .pdf-page-card').forEach(el => state.pdfIo.observe(el));
}

function setActivePdfPage(idx){
  state.pdfPageIndex = idx;
  updateReaderSubtitle();
  updatePdfFooter();
  document.querySelectorAll('#pdfPreviewRail .pdf-thumb-btn').forEach((btn, i) => {
    btn.classList.toggle('active', i === idx);
  });
  const activeThumb = document.getElementById('pdf-thumb-' + idx);
  if (activeThumb && state.pdfPreviews) {
    activeThumb.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }
}

function jumpPdfPage(idx){
  const clamped = Math.min(state.pdfPageCount - 1, Math.max(0, idx));
  setActivePdfPage(clamped);
  const el = document.getElementById('pdf-page-' + clamped);
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
  if (state.pdfFullscreen) revealPdfChrome(true);
}

function stepPdfPage(delta){ jumpPdfPage(state.pdfPageIndex + delta); }

function stepPdfZoom(delta){
  state.pdfZoom = Math.min(2.5, Math.max(1, Number((state.pdfZoom + delta).toFixed(2))));
  applyPdfZoomAndPaperStyles();
  updatePdfFooter();
  if (state.pdfFullscreen) revealPdfChrome(true);
}

function applyPdfZoomAndPaperStyles(){
  const pctWidth = Math.round(state.pdfZoom * 100);
  document.querySelectorAll('#pdfViewport .pdf-page-card').forEach(card => {
    card.classList.toggle('inverted', state.pdfInvert);
    if (state.pdfZoom <= 1.01) {
      card.style.width = 'min(100%, 860px)';
    } else {
      card.style.width = 'calc(' + pctWidth + '% - 12px)';
    }
  });
  document.querySelectorAll('#pdfPreviewRail .pdf-thumb-paper').forEach(p => {
    p.classList.toggle('inverted', state.pdfInvert);
  });
}

function updatePdfFooter(){
  document.getElementById('pdfPageCounter').textContent = (state.pdfPageIndex + 1) + ' / ' + Math.max(1, state.pdfPageCount);
  document.getElementById('pdfPrevBtn').disabled = state.pdfPageIndex <= 0;
  document.getElementById('pdfNextBtn').disabled = state.pdfPageIndex >= state.pdfPageCount - 1;
  document.getElementById('pdfZoomLabel').textContent = Math.round(state.pdfZoom * 100) + '%';
  document.getElementById('pdfZoomOutBtn').disabled = state.pdfZoom <= 1.01;
  document.getElementById('pdfZoomInBtn').disabled = state.pdfZoom >= 2.49;
}

function togglePdfPreviews(){
  closeReaderMenu();
  state.pdfPreviews = !state.pdfPreviews;
  document.getElementById('pdfPreviewRail').classList.toggle('hidden', !state.pdfPreviews);
  renderReaderDropdown();
  if (state.pdfPreviews) {
    const activeThumb = document.getElementById('pdf-thumb-' + state.pdfPageIndex);
    if (activeThumb) activeThumb.scrollIntoView({ block: 'center' });
  }
}

function togglePdfInvert(){
  closeReaderMenu();
  state.pdfInvert = !state.pdfInvert;
  applyPdfZoomAndPaperStyles();
  renderReaderDropdown();
}

function togglePdfFullscreen(){
  closeReaderMenu();
  setPdfFullscreen(!state.pdfFullscreen);
}

function setPdfFullscreen(enabled){
  state.pdfFullscreen = !!enabled;
  const bg = document.getElementById('readerModal');
  const dlg = document.getElementById('readerDialog');
  bg.classList.toggle('fullscreen', state.pdfFullscreen);
  dlg.classList.toggle('modal-fullscreen', state.pdfFullscreen);
  dlg.classList.toggle('fs-pdf-mode', state.pdfFullscreen);
  clearTimeout(state.pdfChromeTimer);
  if (state.pdfFullscreen) {
    dlg.classList.add('chrome-hidden');
    if (dlg.requestFullscreen && !document.fullscreenElement) {
      try { dlg.requestFullscreen().catch(() => {}); } catch (_) {}
    }
  } else {
    dlg.classList.remove('chrome-hidden');
    if (document.fullscreenElement && document.exitFullscreen) {
      try { document.exitFullscreen().catch(() => {}); } catch (_) {}
    }
  }
  renderReaderDropdown();
}

function revealPdfChrome(autoHide){
  if (!state.pdfFullscreen) return;
  const dlg = document.getElementById('readerDialog');
  dlg.classList.remove('chrome-hidden');
  clearTimeout(state.pdfChromeTimer);
  if (autoHide !== false) {
    state.pdfChromeTimer = setTimeout(() => {
      if (state.pdfFullscreen && !document.getElementById('readerDropdown').classList.contains('open')) {
        dlg.classList.add('chrome-hidden');
      }
    }, 3200);
  }
}

(function bindPdfFullscreenChromeReveal(){
  const vp = document.getElementById('pdfViewport');
  vp.addEventListener('scroll', () => {
    if (state.pdfFullscreen) revealPdfChrome(true);
  }, { passive: true });
  vp.addEventListener('click', ev => {
    if (!state.pdfFullscreen) return;
    if (ev.target.closest('button, a, input')) return;
    const dlg = document.getElementById('readerDialog');
    if (dlg.classList.contains('chrome-hidden')) {
      revealPdfChrome(true);
    } else {
      clearTimeout(state.pdfChromeTimer);
      dlg.classList.add('chrome-hidden');
    }
  });
})();

/* ---------- EPUB Helpers ---------- */
function renderEpubChapter(){
  const ep = state.epub;
  if (!ep || !ep.chapters || !ep.chapters.length) return;
  const ch = ep.chapters[state.epubIdx];
  document.getElementById('epubSelect').value = String(state.epubIdx);
  document.getElementById('epubPrevBtn').disabled = state.epubIdx <= 0;
  document.getElementById('epubNextBtn').disabled = state.epubIdx >= ep.chapters.length - 1;
  const body = document.getElementById('readerBody');
  const q = state.docFindVisible ? (state.docFindQuery || '').trim() : '';
  const renderedTitle = q.length >= 2 ? highlightEscaped(ch.title, q) : esc(ch.title);
  const renderedText = q.length >= 2 ? highlightEscaped(ch.text, q) : esc(ch.text);
  body.innerHTML = '<div class="reader-doc-wrap"><h3>'+renderedTitle+'</h3><p>'+renderedText+'</p></div>';
  const firstMark = body.querySelector('mark');
  if (firstMark) firstMark.scrollIntoView({ behavior: 'smooth', block: 'center' });
  else body.scrollTop = 0;
}
function selectEpubChapter(v){ state.epubIdx = Math.max(0, Number(v) || 0); renderEpubChapter(); }
function stepEpubChapter(delta){
  if (!state.epub) return;
  state.epubIdx = Math.min(state.epub.chapters.length - 1, Math.max(0, state.epubIdx + delta));
  renderEpubChapter();
}

function closeReader(){
  resetReaderSurface();
  document.getElementById('readerModal').classList.remove('open');
}

/* ---------- Native OpenZIM Archive Browser (Unified Three-Dot Menu + Main-Page Back) ---------- */
function toggleZimMenu(ev){
  if (ev) ev.stopPropagation();
  const dd = document.getElementById('zimDropdown');
  const willOpen = !dd.classList.contains('open');
  if (willOpen) {
    renderZimDropdown();
    dd.classList.add('open');
  } else {
    dd.classList.remove('open');
  }
}

function closeZimMenu(){
  const dd = document.getElementById('zimDropdown');
  if (dd) dd.classList.remove('open');
}

function renderZimDropdown(){
  const dd = document.getElementById('zimDropdown');
  if (!dd) return;
  const p = state.zim;
  if (!p) { dd.innerHTML = ''; return; }
  const frameVisible = !document.getElementById('zimFrame').classList.contains('hidden');
  const sidebarHidden = document.getElementById('zimSidebar').classList.contains('mobile-hidden');
  const dlUrl = withToken(p.downloadUrl);
  const tabUrl = withToken(state.zimCurrentUrl || p.viewUrl);

  let html = '';
  if (frameVisible) {
    html += '<button class="menu-item '+(state.zimFindVisible?'active':'')+'" onclick="toggleZimFindBar()">' +
      '<span class="mi-ic">&#8981;</span><span>'+esc(state.zimFindVisible ? 'Hide find bar' : 'Find in article')+'</span></button>';
  }
  if (frameVisible && 'speechSynthesis' in window) {
    html += '<button class="menu-item '+(state.zimSpeaking?'active':'')+'" onclick="toggleSpeakZim()">' +
      '<span class="mi-ic">&#9834;</span><span>'+esc(state.zimSpeaking ? 'Stop listening' : 'Listen offline')+'</span></button>';
  }
  html += '<button class="menu-item" onclick="toggleZimSidebarFromMenu()">' +
    '<span class="mi-ic">&#9776;</span><span>'+esc(sidebarHidden ? 'Show article list' : 'Toggle article list')+'</span></button>';
  html += '<button class="menu-item" onclick="zimHome();closeZimMenu()">' +
    '<span class="mi-ic">&#8962;</span><span>Main Page</span></button>';
  html += '<button class="menu-item" onclick="zimIndex();closeZimMenu()">' +
    '<span class="mi-ic">&#9638;</span><span>Browse Index</span></button>';
  html += '<div class="menu-sep"></div>';
  if (tabUrl && tabUrl !== '#') {
    html += '<a class="menu-item" href="'+esc(tabUrl)+'" target="_blank" rel="noopener" onclick="closeZimMenu()">' +
      '<span class="mi-ic">&#8599;</span><span>Open in New Tab</span></a>';
  }
  html += '<a class="menu-item" href="'+esc(dlUrl)+'" download onclick="closeZimMenu()">' +
    '<span class="mi-ic">&#8595;</span><span>Download .zim</span></a>';
  html += '<div class="menu-sep"></div>';
  html += '<button class="menu-item" onclick="closeZim()">' +
    '<span class="mi-ic">&#10005;</span><span>Close Archive</span></button>';
  dd.innerHTML = html;
}

function toggleZimSidebarFromMenu(){
  closeZimMenu();
  toggleZimSidebar();
}

function toggleSpeakZim(){
  closeZimMenu();
  if (!('speechSynthesis' in window)) return;
  if (state.zimSpeaking) {
    stopSpeech();
    renderZimDropdown();
    return;
  }
  const frame = document.getElementById('zimFrame');
  let text = '';
  try {
    const doc = frame.contentDocument;
    if (doc && doc.body) {
      text = (doc.title ? doc.title + '. ' : '') + (doc.body.innerText || doc.body.textContent || '');
    }
  } catch (_) {}
  if (!text.trim()) return;
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text.trim().slice(0, 12000));
    utter.onend = () => { state.zimSpeaking = false; renderZimDropdown(); };
    utter.onerror = () => { state.zimSpeaking = false; renderZimDropdown(); };
    state.zimSpeaking = true;
    renderZimDropdown();
    window.speechSynthesis.speak(utter);
  } catch (_) {
    state.zimSpeaking = false;
  }
}

async function openZim(idx, initialArticleUrl, initialSearchQuery){
  const p = (state._visiblePacks || state.packs)[idx];
  if (!p) return;
  stopSpeech();
  closeZimMenu();
  closeZimFindBar();
  state.zim = p;
  state.zimInfo = null;
  state.zimCurrentUrl = '';
  state.zimHomeUrl = '';
  state.zimHistory = [];
  state._zimSkipNextHistory = false;
  document.getElementById('zimTitle').textContent = p.title || 'OpenZIM Archive';
  document.getElementById('zimMeta').textContent = 'Opening archive…';
  document.getElementById('zimSearchInput').value = initialSearchQuery || '';
  document.getElementById('zimFrame').classList.add('hidden');
  document.getElementById('zimFrame').src = 'about:blank';
  document.getElementById('zimEmpty').classList.remove('hidden');
  document.getElementById('zimArticleList').innerHTML = '<div style="padding:14px;color:var(--muted);font-size:13px">Loading index…</div>';
  document.getElementById('zimSidebar').classList.remove('mobile-hidden');
  renderZimDropdown();
  document.getElementById('zimModal').classList.add('open');

  const infoRes = await fetch(safeLocalUrl(p.infoUrl), { headers: authHeaders() });
  if (infoRes.status === 401) { logout(); return; }
  if (infoRes.ok) {
    const info = await infoRes.json();
    state.zimInfo = info;
    document.getElementById('zimMeta').textContent = Number(info.articleCount || 0).toLocaleString() + ' entries · ' + fmtSize(info.byteSize) + ' · Offline ZIM';
    const startTarget = initialArticleUrl || ((info.hasMainPage && info.mainUrl) ? info.mainUrl : (info.indexUrl || p.viewUrl));
    state.zimHomeUrl = (info.hasMainPage && info.mainUrl) ? withThemeParam(withToken(info.mainUrl), currentTheme()) : (info.indexUrl ? withThemeParam(withToken(info.indexUrl), currentTheme()) : '');
    if (initialArticleUrl) {
      state.zimFindVisible = !!(initialSearchQuery && initialSearchQuery.trim().length >= 2);
      if (state.zimFindVisible) {
        document.getElementById('zimFindBar').classList.remove('hidden');
        document.getElementById('zimFindInput').value = initialSearchQuery.trim();
      }
      loadZimUrl(initialArticleUrl, true, false);
    } else if (!isMobile() && startTarget) {
      loadZimUrl(startTarget, false, false);
    }
    renderZimDropdown();
  } else {
    document.getElementById('zimMeta').textContent = 'Offline OpenZIM';
  }
  await fetchZimArticles(initialSearchQuery || '');
}

async function fetchZimArticles(query){
  if (!state.zim) return;
  const listEl = document.getElementById('zimArticleList');
  const q = (query || '').trim();
  const url = safeLocalUrl(state.zim.articlesUrl) + '?limit=60&q=' + encodeURIComponent(q);
  const res = await fetch(url, { headers: authHeaders() });
  if (!res.ok) {
    listEl.innerHTML = '<div class="err" style="margin:8px">Could not read archive index.</div>';
    return;
  }
  const data = await res.json();
  const items = data.articles || [];
  if (!items.length) {
    listEl.innerHTML = '<div style="padding:14px;color:var(--muted);font-size:13px">No matching articles.</div>';
    return;
  }
  state._zimArticles = items;
  listEl.innerHTML = items.map((a, i) => {
    const ch = esc((String(a.title || a.url || '•').trim().charAt(0) || '•').toUpperCase());
    const tSrc = a.thumbUrl ? withToken(a.thumbUrl) : '';
    const tImg = tSrc ? '<img src="'+esc(tSrc)+'" alt="" loading="lazy" onerror="this.remove()" />' : '';
    const badge = a.matchKind === 'BODY' ? '<span class="match-badge ok">TEXT</span>' : '';
    const snip = a.snippet ? '<span class="zs">'+highlightEscaped(a.snippet, q)+'</span>' : '<span class="zu">'+esc(a.url)+'</span>';
    return '<button class="zim-item" onclick="openZimArticle('+i+')">' +
      '<div class="zim-thumb"><span>'+ch+'</span>'+tImg+'</div>' +
      '<div class="zim-item-meta"><span class="zt">'+badge+esc(a.title || a.url)+'</span>'+snip+'</div></button>';
  }).join('');
}

function toggleZimFindBar(){
  closeZimMenu();
  state.zimFindVisible = !state.zimFindVisible;
  document.getElementById('zimFindBar').classList.toggle('hidden', !state.zimFindVisible);
  if (state.zimFindVisible) {
    setTimeout(() => document.getElementById('zimFindInput').focus(), 40);
  } else {
    clearZimHighlights();
  }
}
function closeZimFindBar(){
  state.zimFindVisible = false;
  state.zimFindMatches = [];
  state.zimFindIdx = -1;
  document.getElementById('zimFindBar').classList.add('hidden');
  document.getElementById('zimFindInput').value = '';
  document.getElementById('zimFindHits').classList.add('hidden');
  clearZimHighlights();
}
function scheduleZimArticleFind(){
  clearTimeout(state.zimFindTimer);
  state.zimFindTimer = setTimeout(() => applyZimHighlights(document.getElementById('zimFindInput').value || ''), 180);
}
function clearZimHighlights(){
  const frame = document.getElementById('zimFrame');
  try {
    const doc = frame && frame.contentDocument;
    if (!doc) return;
    doc.querySelectorAll('mark.nomad-zim-hl').forEach(m => {
      const parent = m.parentNode;
      if (parent) { parent.replaceChild(doc.createTextNode(m.textContent), m); parent.normalize(); }
    });
  } catch (_) {}
  state.zimFindMatches = [];
  state.zimFindIdx = -1;
}
function applyZimHighlights(rawQ){
  clearZimHighlights();
  const q = (rawQ || '').trim();
  const hitsEl = document.getElementById('zimFindHits');
  if (q.length < 2) { hitsEl.classList.add('hidden'); return; }
  const frame = document.getElementById('zimFrame');
  try {
    const doc = frame && frame.contentDocument;
    if (!doc || !doc.body) return;
    if (!doc.getElementById('nomad-hl-style')) {
      const st = doc.createElement('style');
      st.id = 'nomad-hl-style';
      st.textContent = 'mark.nomad-zim-hl{background:#f8dfbb;color:#111;padding:0 2px;border-radius:3px}mark.nomad-zim-hl.active{background:#e89d3c;color:#111;outline:2px solid #b86b11}';
      (doc.head || doc.body).appendChild(st);
    }
    const qLower = q.toLowerCase();
    const walker = doc.createTreeWalker(doc.body, NodeFilter.SHOW_TEXT, null);
    const nodes = [];
    let node;
    while ((node = walker.nextNode())) {
      const tag = node.parentNode && node.parentNode.tagName;
      if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'MARK') continue;
      if (node.nodeValue && node.nodeValue.toLowerCase().includes(qLower)) nodes.push(node);
    }
    const matches = [];
    nodes.forEach(n => {
      const text = n.nodeValue;
      const lower = text.toLowerCase();
      let idx = 0, last = 0;
      const frag = doc.createDocumentFragment();
      while ((idx = lower.indexOf(qLower, last)) !== -1 && matches.length < 200) {
        if (idx > last) frag.appendChild(doc.createTextNode(text.slice(last, idx)));
        const mk = doc.createElement('mark');
        mk.className = 'nomad-zim-hl';
        mk.textContent = text.slice(idx, idx + q.length);
        frag.appendChild(mk);
        matches.push(mk);
        last = idx + q.length;
      }
      if (last < text.length) frag.appendChild(doc.createTextNode(text.slice(last)));
      n.parentNode.replaceChild(frag, n);
    });
    state.zimFindMatches = matches;
    state.zimFindIdx = matches.length ? 0 : -1;
    hitsEl.textContent = matches.length + (matches.length === 1 ? ' hit' : ' hits');
    hitsEl.style.color = matches.length ? 'var(--ok)' : 'var(--err)';
    hitsEl.classList.remove('hidden');
    if (matches.length) focusZimMatch(0);
  } catch (_) {}
}
function focusZimMatch(i){
  const list = state.zimFindMatches || [];
  if (!list.length) return;
  list.forEach(m => m.classList.remove('active'));
  state.zimFindIdx = (i + list.length) % list.length;
  const target = list[state.zimFindIdx];
  target.classList.add('active');
  target.scrollIntoView({ behavior: 'smooth', block: 'center' });
  document.getElementById('zimFindHits').textContent = (state.zimFindIdx + 1) + ' / ' + list.length;
}
function stepZimFind(delta){
  if (!state.zimFindMatches.length) return;
  focusZimMatch(state.zimFindIdx + delta);
}

function scheduleZimSearch(){
  clearTimeout(state.zimTimer);
  const q = (document.getElementById('zimSearchInput').value || '').trim();
  state.zimTimer = setTimeout(() => fetchZimArticles(q), 220);
}
function clearZimSearch(){
  document.getElementById('zimSearchInput').value = '';
  fetchZimArticles('');
}
function openZimArticle(i){
  const a = (state._zimArticles || [])[i];
  if (!a || !a.viewUrl) return;
  loadZimUrl(a.viewUrl, true, true);
}
function zimHome(){
  const target = (state.zimInfo && state.zimInfo.mainUrl) || (state.zim && state.zim.viewUrl);
  state.zimHistory = [];
  if (target) {
    state._zimSkipNextHistory = true;
    loadZimUrl(target, true, false);
  }
}
function zimIndex(){
  const target = (state.zimInfo && state.zimInfo.indexUrl) || (state.zim && (state.zim.viewUrl + '_index'));
  if (target) loadZimUrl(target, true, true);
}
function loadZimUrl(url, hideSidebarOnMobile, pushHistory){
  const safe = withThemeParam(withToken(url), currentTheme());
  if (safe === '#') return;
  if (pushHistory !== false && state.zimCurrentUrl && state.zimCurrentUrl !== safe) {
    state.zimHistory.push(state.zimCurrentUrl);
  }
  if (state.zimSpeaking) stopSpeech();
  state.zimCurrentUrl = safe;
  state._zimSkipNextHistory = true;
  const frame = document.getElementById('zimFrame');
  document.getElementById('zimEmpty').classList.add('hidden');
  frame.classList.remove('hidden');
  frame.src = safe;
  renderZimDropdown();
  if (hideSidebarOnMobile && isMobile()) {
    document.getElementById('zimSidebar').classList.add('mobile-hidden');
  }
}
function onZimFrameLoad(){
  const frame = document.getElementById('zimFrame');
  if (!frame || frame.classList.contains('hidden')) return;
  try {
    const loc = frame.contentWindow.location;
    const full = (loc.pathname || '') + (loc.search || '');
    if (!full || full === 'blank') return;
    if (!state._zimSkipNextHistory && state.zimCurrentUrl && state.zimCurrentUrl !== full) {
      state.zimHistory.push(state.zimCurrentUrl);
    }
    state._zimSkipNextHistory = false;
    state.zimCurrentUrl = full;
    const docTitle = (frame.contentDocument && frame.contentDocument.title || '').trim();
    if (docTitle) {
      document.getElementById('zimTitle').textContent = docTitle;
    } else if (state.zim) {
      document.getElementById('zimTitle').textContent = state.zim.title || 'OpenZIM Archive';
    }
    if (state.zimFindVisible) {
      const fq = (document.getElementById('zimFindInput').value || '').trim();
      if (fq.length >= 2) applyZimHighlights(fq);
    }
    renderZimDropdown();
  } catch (_) {
    state._zimSkipNextHistory = false;
  }
}
function toggleZimSidebar(){
  document.getElementById('zimSidebar').classList.toggle('mobile-hidden');
}
function zimBack(){
  closeZimMenu();
  const frame = document.getElementById('zimFrame');
  if (frame.classList.contains('hidden')) {
    closeZim();
    return;
  }
  if (state.zimHistory.length) {
    const prev = state.zimHistory.pop();
    state._zimSkipNextHistory = true;
    loadZimUrl(prev, false, false);
    return;
  }
  if (isMobile()) {
    stopSpeech();
    frame.classList.add('hidden');
    frame.src = 'about:blank';
    document.getElementById('zimEmpty').classList.remove('hidden');
    document.getElementById('zimSidebar').classList.remove('mobile-hidden');
    state.zimCurrentUrl = '';
    document.getElementById('zimTitle').textContent = (state.zim && state.zim.title) || 'OpenZIM Archive';
    renderZimDropdown();
    return;
  }
  if (state.zimHomeUrl && state.zimCurrentUrl !== state.zimHomeUrl) {
    state._zimSkipNextHistory = true;
    loadZimUrl(state.zimHomeUrl, false, false);
    return;
  }
  closeZim();
}
function closeZim(){
  stopSpeech();
  closeZimMenu();
  closeZimFindBar();
  clearTimeout(state.zimTimer);
  document.getElementById('zimModal').classList.remove('open');
  document.getElementById('zimFrame').src = 'about:blank';
  state.zim = null;
  state.zimInfo = null;
  state.zimCurrentUrl = '';
  state.zimHomeUrl = '';
  state.zimHistory = [];
  state._zimSkipNextHistory = false;
}

/* ---------- Native Kolibri Channel Browser ---------- */
function openKolibriByIdx(idx){
  const k = (state._visibleKolibri || state.kolibriPacks)[idx];
  if (k) openKolibri(k, '');
}
async function openKolibri(channel, initialSearch){
  state.kol = channel;
  state.kolStack = [{ id: null, title: channel.title || 'Root' }];
  state.kolViewingAsset = false;
  document.getElementById('kolTitle').textContent = channel.title || 'Kolibri Channel';
  document.getElementById('kolMeta').textContent = fmtSize(channel.byteSize) + ' index · v' + (channel.version || 1);
  document.getElementById('kolSearchInput').value = initialSearch || '';
  document.getElementById('kolDownloadBtn').classList.add('hidden');
  document.getElementById('kolViewer').classList.add('hidden');
  document.getElementById('kolViewer').innerHTML = '';
  document.getElementById('kolToolbar').classList.remove('hidden');
  document.getElementById('kolList').classList.remove('hidden');
  document.getElementById('kolibriModal').classList.add('open');
  renderKolibriCrumbs();
  if (initialSearch && initialSearch.trim().length >= 2) {
    await runKolibriSearch(initialSearch.trim());
  } else {
    await loadKolibriNodes(null);
  }
}
function renderKolibriCrumbs(){
  document.getElementById('kolCrumbs').innerHTML = state.kolStack.map((c, idx) =>
    (idx > 0 ? '<span style="color:var(--muted)">&#8250;</span>' : '') +
    '<button class="kol-crumb" onclick="jumpKolibriCrumb('+idx+')">'+esc(c.title)+'</button>'
  ).join('');
}
async function jumpKolibriCrumb(idx){
  state.kolStack = state.kolStack.slice(0, idx + 1);
  state.kolViewingAsset = false;
  document.getElementById('kolDownloadBtn').classList.add('hidden');
  document.getElementById('kolViewer').classList.add('hidden');
  document.getElementById('kolViewer').innerHTML = '';
  document.getElementById('kolToolbar').classList.remove('hidden');
  document.getElementById('kolList').classList.remove('hidden');
  document.getElementById('kolSearchInput').value = '';
  renderKolibriCrumbs();
  const top = state.kolStack[state.kolStack.length - 1];
  await loadKolibriNodes(top ? top.id : null);
}
async function loadKolibriNodes(parentId){
  if (!state.kol) return;
  const listEl = document.getElementById('kolList');
  listEl.innerHTML = '<div style="padding:18px;color:var(--muted)">Loading channel contents…</div>';
  const url = safeLocalUrl(state.kol.nodesUrl) + (parentId ? '?parentId=' + encodeURIComponent(parentId) : '');
  const res = await fetch(url, { headers: authHeaders() });
  if (!res.ok) { listEl.innerHTML = '<div class="err">Could not read Kolibri channel database.</div>'; return; }
  const data = await res.json();
  renderKolibriList(data.nodes || [], '');
}
function scheduleKolibriSearch(){
  clearTimeout(state.kolSearchTimer);
  const q = (document.getElementById('kolSearchInput').value || '').trim();
  state.kolSearchTimer = setTimeout(() => {
    if (q.length < 2) {
      const top = state.kolStack[state.kolStack.length - 1];
      loadKolibriNodes(top ? top.id : null);
    } else runKolibriSearch(q);
  }, 240);
}
function clearKolibriSearch(){
  document.getElementById('kolSearchInput').value = '';
  const top = state.kolStack[state.kolStack.length - 1];
  loadKolibriNodes(top ? top.id : null);
}
async function runKolibriSearch(q){
  if (!state.kol) return;
  const listEl = document.getElementById('kolList');
  listEl.innerHTML = '<div style="padding:18px;color:var(--muted)">Searching channel…</div>';
  const res = await fetch(safeLocalUrl(state.kol.searchUrl) + '?limit=60&q=' + encodeURIComponent(q), { headers: authHeaders() });
  if (!res.ok) { listEl.innerHTML = '<div class="err">Search failed.</div>'; return; }
  const data = await res.json();
  renderKolibriList(data.nodes || [], q);
}
function renderKolibriList(nodes, q){
  const listEl = document.getElementById('kolList');
  state._kolNodes = nodes;
  if (!nodes.length) {
    listEl.innerHTML = '<div style="padding:18px;color:var(--muted)">No topics or lessons found.</div>';
    return;
  }
  listEl.innerHTML = nodes.map((n, i) => {
    const isTopic = !!n.isTopic;
    const ic = isTopic ? 'DIR' : (n.primaryExt || n.kind || 'DOC').slice(0, 4);
    const meta = isTopic ? (n.childCount + ' items · folder') : ((n.primaryExt ? n.primaryExt.toUpperCase() : n.kind) + (n.sizeLabel ? ' · ' + n.sizeLabel : '') + (n.cached ? ' · Cached offline' : ' · Streams & caches'));
    return '<button class="kol-row" onclick="openKolibriNode('+i+')">' +
      '<div class="kol-ic '+(isTopic?'topic':'')+'">'+esc(ic)+'</div>' +
      '<div class="kol-row-body"><div class="kol-row-title">'+(q ? highlightEscaped(n.title, q) : esc(n.title))+'</div>' +
      '<div class="kol-row-meta">'+esc(meta)+'</div></div>' +
      '<span style="color:var(--muted)">&#8250;</span></button>';
  }).join('');
}
async function openKolibriNode(idx){
  const n = (state._kolNodes || [])[idx];
  if (!n) return;
  if (n.isTopic) {
    state.kolStack.push({ id: n.id, title: n.title });
    document.getElementById('kolSearchInput').value = '';
    renderKolibriCrumbs();
    await loadKolibriNodes(n.id);
    return;
  }
  const viewer = document.getElementById('kolViewer');
  const dlBtn = document.getElementById('kolDownloadBtn');
  state.kolViewingAsset = true;
  document.getElementById('kolToolbar').classList.add('hidden');
  document.getElementById('kolList').classList.add('hidden');
  viewer.classList.remove('hidden');
  viewer.innerHTML = '<div class="empty" style="margin:24px">Fetching lesson asset…</div>';
  document.getElementById('kolTitle').textContent = n.title;
  document.getElementById('kolMeta').textContent = (n.primaryExt || n.kind).toUpperCase() + (n.sizeLabel ? ' · ' + n.sizeLabel : '');

  const res = await fetch(safeLocalUrl(n.filesUrl), { headers: authHeaders() });
  if (!res.ok) { viewer.innerHTML = '<div class="err" style="margin:24px">Could not resolve lesson files.</div>'; return; }
  const data = await res.json();
  const file = (data.files || [])[0];
  if (!file) { viewer.innerHTML = '<div class="empty" style="margin:24px">No playable or downloadable files attached to this item.</div>'; return; }
  const assetUrl = withToken(file.assetUrl);
  const dlUrl = withToken(file.downloadUrl + '&name=' + encodeURIComponent(n.title || 'lesson'));
  dlBtn.href = dlUrl;
  dlBtn.classList.remove('hidden');
  const ext = (file.extension || '').toLowerCase();
  if (['mp4','webm','mov','m4v'].includes(ext)) {
    viewer.innerHTML = '<div class="media-stage"><video controls autoplay preload="metadata" src="'+esc(assetUrl)+'"></video></div>';
  } else if (['mp3','ogg','wav','m4a'].includes(ext)) {
    viewer.innerHTML = '<div class="media-stage"><strong>'+esc(n.title)+'</strong><audio controls autoplay preload="metadata" src="'+esc(assetUrl)+'"></audio></div>';
  } else if (['png','jpg','jpeg','gif','webp','svg'].includes(ext)) {
    viewer.innerHTML = '<div class="media-stage"><img src="'+esc(assetUrl)+'" alt="'+esc(n.title)+'" /></div>';
  } else if (ext === 'pdf') {
    viewer.innerHTML = '<iframe class="viewer-frame" src="'+esc(assetUrl)+'" title="'+esc(n.title)+'"></iframe>';
  } else if (ext === 'zip' && file.htmlUrl) {
    const htmlUrl = withToken(file.htmlUrl);
    viewer.innerHTML = '<iframe class="viewer-frame" sandbox="allow-scripts allow-same-origin" referrerpolicy="no-referrer" src="'+esc(htmlUrl)+'" title="'+esc(n.title)+'"></iframe>';
  } else {
    viewer.innerHTML = '<div class="empty" style="margin:24px"><p style="margin-bottom:12px">Preview not embedded for .'+esc(ext)+' files.</p><a class="btn btn-primary" href="'+esc(dlUrl)+'" download>Download Lesson</a></div>';
  }
}
function kolibriBack(){
  if (state.kolViewingAsset) {
    state.kolViewingAsset = false;
    document.getElementById('kolDownloadBtn').classList.add('hidden');
    document.getElementById('kolViewer').classList.add('hidden');
    document.getElementById('kolViewer').innerHTML = '';
    document.getElementById('kolToolbar').classList.remove('hidden');
    document.getElementById('kolList').classList.remove('hidden');
    if (state.kol) document.getElementById('kolTitle').textContent = state.kol.title || 'Kolibri Channel';
    return;
  }
  if (state.kolStack.length > 1) {
    jumpKolibriCrumb(state.kolStack.length - 2);
    return;
  }
  closeKolibri();
}
function closeKolibri(){
  clearTimeout(state.kolSearchTimer);
  document.getElementById('kolibriModal').classList.remove('open');
  document.getElementById('kolViewer').innerHTML = '';
  state.kol = null;
  state.kolStack = [];
  state.kolViewingAsset = false;
}

document.addEventListener('keydown', e => {
  if (e.key === 'Escape') {
    if (document.getElementById('figureModal').classList.contains('open')) closeFigureModal();
    else if (document.getElementById('chaptersModal').classList.contains('open')) closeChaptersModal();
    else if (document.getElementById('zimDropdown').classList.contains('open')) closeZimMenu();
    else if (document.getElementById('readerDropdown').classList.contains('open')) closeReaderMenu();
    else if (document.getElementById('kolibriModal').classList.contains('open')) kolibriBack();
    else if (document.getElementById('zimModal').classList.contains('open')) closeZim();
    else if (document.getElementById('readerModal').classList.contains('open')) {
      if (state.pdfFullscreen) setPdfFullscreen(false);
      else closeReader();
    }
  }
});

/* ---------- Upload ---------- */
const upBox = document.getElementById('uploadPanel');
upBox.addEventListener('dragover', e => { e.preventDefault(); upBox.classList.add('drag'); });
upBox.addEventListener('dragleave', () => upBox.classList.remove('drag'));
upBox.addEventListener('drop', e => { e.preventDefault(); upBox.classList.remove('drag'); uploadSelected(e.dataTransfer.files); });

async function uploadSelected(files){
  if (!files || !files.length) return;
  const file = files[0];
  const msg = document.getElementById('uploadMsg');
  msg.className = 'pill';
  msg.textContent = 'Uploading ' + file.name + '…';
  try {
    const buf = await file.arrayBuffer();
    const res = await fetch('/api/upload', {
      method: 'POST',
      headers: Object.assign({'X-Filename': file.name, 'Content-Type': file.type || 'application/octet-stream'}, authHeaders()),
      body: buf
    });
    const out = await res.json();
    if (!res.ok) throw new Error(out.error || 'Upload failed');
    msg.className = 'ok';
    msg.textContent = 'Saved to host Library: ' + (out.title || file.name);
    document.getElementById('fileInput').value = '';
    await loadLibrary();
  } catch (e) {
    msg.className = 'err';
    msg.textContent = e.message || 'Upload failed';
  }
}

init();
</script>
</body>
</html>
""".trimIndent()
}
