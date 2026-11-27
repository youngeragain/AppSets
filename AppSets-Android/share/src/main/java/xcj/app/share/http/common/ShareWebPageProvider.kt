package xcj.app.share.http.common

import xcj.app.web.webserver.base.WebContent

/**
 * Inline HTML/CSS/JS for the browser console served by the share HTTP server.
 *
 * The page is intentionally self contained (no external assets) because the
 * server runs on a phone on a local network that may not have Internet access.
 */
object ShareWebPageProvider {

    private const val CSP =
        "default-src 'self'; img-src 'self' data:; media-src 'self'; " +
                "style-src 'unsafe-inline'; script-src 'unsafe-inline'; " +
                "form-action 'none'; base-uri 'none'"

    private val securityHeaders = mapOf(
        "Cache-Control" to "no-store, max-age=0",
        "X-Content-Type-Options" to "nosniff",
        "Referrer-Policy" to "no-referrer",
        "Content-Security-Policy" to CSP,
    )

    private val baseStyle = """
:root {
  color-scheme: light dark;
  --bg: #f5f7fb;
  --panel: #ffffff;
  --panel-2: #eef2f8;
  --text: #18202c;
  --muted: #667085;
  --line: #dde3ec;
  --accent: #2f6fed;
  --accent-soft: #e8f0ff;
  --shadow: 0 8px 30px rgba(24, 32, 44, .08);
}
@media (prefers-color-scheme: dark) {
  :root {
    --bg: #0e1116;
    --panel: #171b22;
    --panel-2: #1f252e;
    --text: #edf2f7;
    --muted: #9aa4b2;
    --line: #2a313b;
    --accent: #7aa7ff;
    --accent-soft: #1b2a45;
    --shadow: 0 8px 30px rgba(0, 0, 0, .35);
  }
}
* { box-sizing: border-box; }
html, body { margin: 0; min-height: 100%; }
body {
  margin: 0;
  background: var(--bg);
  color: var(--text);
  font: 15px/1.55 -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto,
    "Helvetica Neue", Arial, "PingFang SC", "Microsoft YaHei", sans-serif;
  -webkit-text-size-adjust: 100%;
}
.topbar {
  position: sticky;
  top: 0;
  z-index: 5;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 18px max(18px, env(safe-area-inset-left));
  background: color-mix(in srgb, var(--bg) 86%, transparent);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--line);
}
.brand { display: flex; align-items: center; gap: 12px; min-width: 0; }
.logo {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  flex: 0 0 auto;
  border-radius: 13px;
  background: linear-gradient(135deg, #2f6fed, #6d9bff);
  color: #fff;
  font-weight: 800;
  letter-spacing: .5px;
  box-shadow: var(--shadow);
}
h1 { margin: 0; font-size: 18px; line-height: 1.2; }
.brand p { margin: 2px 0 0; color: var(--muted); font-size: 12.5px; }
.toolbar { display: flex; align-items: center; gap: 10px; }
.button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 34px;
  padding: 0 13px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--panel);
  color: var(--text);
  font: inherit;
  font-size: 13px;
  text-decoration: none;
  cursor: pointer;
}
.button:hover { border-color: var(--accent); color: var(--accent); }
.auto { display: inline-flex; align-items: center; gap: 6px; color: var(--muted); font-size: 13px; }
main {
  width: min(920px, 100%);
  margin: 0 auto;
  padding: 20px max(16px, env(safe-area-inset-left)) 40px;
}
.status {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 22px;
  margin-bottom: 12px;
  color: var(--muted);
  font-size: 12.5px;
}
.status.error { color: #d14343; }
.list { display: grid; gap: 12px; }
.card {
  background: var(--panel);
  border: 1px solid var(--line);
  border-radius: 16px;
  box-shadow: var(--shadow);
  overflow: hidden;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 16px;
  border-bottom: 1px solid var(--line);
}
.card-title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 650;
}
.badge {
  flex: 0 0 auto;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 11.5px;
}
.text-body {
  margin: 0;
  padding: 16px;
  max-height: 360px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  font: inherit;
  font-size: 14px;
}
.media {
  display: block;
  max-width: 100%;
  max-height: 68vh;
  margin: 0 auto;
  background: var(--panel-2);
}
img.media { width: 100%; object-fit: contain; }
.file-row { display: flex; align-items: center; gap: 12px; padding: 16px; }
.file-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: 0 0 auto;
  border-radius: 12px;
  background: var(--panel-2);
  color: var(--muted);
  font-size: 10px;
  font-weight: 700;
}
.file-meta { min-width: 0; }
.file-name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 600; }
.file-sub { color: var(--muted); font-size: 12px; }
.card-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 0 16px 16px;
}
.empty { padding: 64px 20px; text-align: center; color: var(--muted); }
.empty-icon { font-size: 40px; opacity: .45; }
.empty h2 { margin: 10px 0 6px; color: var(--text); font-size: 17px; }
.empty p { margin: 0; font-size: 13px; }
footer { padding: 0 16px 28px; text-align: center; color: var(--muted); font-size: 12px; }
@media (max-width: 540px) {
  .topbar { padding-top: 14px; padding-bottom: 14px; }
  h1 { font-size: 16px; }
  .card-head { padding: 12px 14px; }
  .text-body { padding: 14px; }
  .file-row { padding: 14px; }
  .card-actions { padding: 0 14px 14px; }
}
"""

    private val apiListStyle = """
.api-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: 0 0 14px;
}
.api-summary-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--panel);
  color: var(--muted);
  font-size: 12px;
}
.api-summary-item strong { color: var(--text); font-size: 15px; }
.api-group { margin-bottom: 18px; }
.api-group-title {
  margin: 0 0 8px;
  padding-left: 2px;
  color: var(--muted);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: .5px;
  text-transform: uppercase;
}
.api-list { display: grid; gap: 8px; }
.api-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 14px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--panel);
}
.api-row.recent {
  border-color: var(--accent);
  animation: api-hit 1.4s ease-out;
}
@keyframes api-hit {
  0% { background: var(--accent-soft); }
  100% { background: var(--panel); }
}
.api-methods { display: flex; flex: 0 0 auto; gap: 4px; }
.method {
  padding: 2px 6px;
  border-radius: 5px;
  background: var(--panel-2);
  color: var(--muted);
  font-size: 10px;
  font-weight: 800;
}
.method-get { color: #1f7a4d; background: #e6f6ee; }
.method-post { color: #2f6fed; background: #e8f0ff; }
.method-put, .method-patch { color: #9a6700; background: #fff4d6; }
.method-delete { color: #c0392b; background: #fdecea; }
.api-path {
  flex: 1 1 260px;
  word-break: break-all;
  font: 600 13px/1.4 ui-monospace, SFMono-Regular, Consolas, monospace;
}
.api-state {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  flex-wrap: wrap;
}
.api-badge {
  padding: 3px 8px;
  border-radius: 999px;
  font-size: 11px;
  white-space: nowrap;
}
.api-badge.received { color: #1f7a4d; background: #e6f6ee; }
.api-badge.idle { color: var(--muted); background: var(--panel-2); }
.api-live {
  color: var(--accent);
  font-size: 11px;
  font-weight: 700;
  animation: api-pulse 1s ease-in-out infinite;
}
@keyframes api-pulse {
  0%, 100% { opacity: .4; }
  50% { opacity: 1; }
}
.api-meta { color: var(--muted); font-size: 11px; }
.api-empty {
  padding: 64px 20px;
  text-align: center;
  color: var(--muted);
}
.api-empty h2 { margin: 10px 0 6px; color: var(--text); font-size: 17px; }
.api-empty p { margin: 0; font-size: 13px; }
@media (prefers-color-scheme: dark) {
  .method-get { color: #8fe0b4; background: #123026; }
  .method-post { color: #9bbdff; background: #18294a; }
  .method-put, .method-patch { color: #ffd77a; background: #3a2e12; }
  .method-delete { color: #ff9d94; background: #3a1d1a; }
  .api-badge.received { color: #8fe0b4; background: #123026; }
}
"""

    fun indexPage(): WebContent {
        val html = """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>AppSets Share</title>
<style>""" + baseStyle + """</style>
</head>
<body>
<header class="topbar">
  <div class="brand">
    <div class="logo">AS</div>
    <div>
      <h1>AppSets Share</h1>
      <p id="device">局域网共享</p>
    </div>
  </div>
  <div class="toolbar">
    <a class="button" href="/ui/apis">接口列表</a>
    <button id="refresh" class="button" type="button">刷新</button>
    <label class="auto"><input id="auto" type="checkbox" checked><span>自动刷新</span></label>
  </div>
</header>
<main>
  <div id="status" class="status">正在加载…</div>
  <section id="list" class="list"></section>
  <section id="empty" class="empty" hidden>
    <div class="empty-icon">⇄</div>
    <h2>暂无共享内容</h2>
    <p>在 AppSets Share 中添加文本或文件后，这里会自动出现。</p>
  </section>
</main>
<footer>AppSets Share · 局域网直连 · 内容仅在本机与浏览器之间传输</footer>
<script>
(function () {
  'use strict';
  var API_BASE = '/ui';
  var listEl = document.getElementById('list');
  var emptyEl = document.getElementById('empty');
  var statusEl = document.getElementById('status');
  var autoEl = document.getElementById('auto');
  var isLoading = false;

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  function formatSize(size) {
    if (typeof size !== 'number' || isNaN(size) || size < 0) return '';
    if (size < 1024) return size + ' B';
    if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB';
    if (size < 1024 * 1024 * 1024) return (size / 1024 / 1024).toFixed(1) + ' MB';
    return (size / 1024 / 1024 / 1024).toFixed(1) + ' GB';
  }

  function makeLink(href, label, download, newTab) {
    var link = el('a', 'button', label);
    link.href = href;
    if (download) link.setAttribute('download', '');
    if (newTab) {
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
    }
    return link;
  }

  function itemTitle(item) {
    if (item.type === 0) return '文本消息';
    return item.name || '未命名内容';
  }

  function renderText(item, card) {
    var value = item.text || item.name || '';
    card.appendChild(el('pre', 'text-body', value));
    var actions = el('div', 'card-actions');
    actions.appendChild(makeLink(item.downloadUrl, '下载文本', true));
    actions.appendChild(makeLink(API_BASE + '/text?id=' + encodeURIComponent(item.id), '网页查看', false, true));
    var copy = el('button', 'button', '复制');
    copy.type = 'button';
    copy.addEventListener('click', function () {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(value).then(function () {
          copy.textContent = '已复制';
          setTimeout(function () { copy.textContent = '复制'; }, 1200);
        });
      } else {
        var area = document.createElement('textarea');
        area.value = value;
        document.body.appendChild(area);
        area.select();
        try { document.execCommand('copy'); copy.textContent = '已复制'; } catch (e) {}
        document.body.removeChild(area);
      }
    });
    actions.appendChild(copy);
    card.appendChild(actions);
  }

  function renderMedia(item, card, mime) {
    var node = null;
    if (mime.indexOf('image/') === 0) {
      node = el('img', 'media');
      node.loading = 'lazy';
      node.alt = item.name || '图片';
      node.src = item.inlineUrl;
    } else if (mime.indexOf('video/') === 0) {
      node = el('video', 'media');
      node.controls = true;
      node.preload = 'metadata';
      node.src = item.inlineUrl;
    } else if (mime.indexOf('audio/') === 0) {
      node = el('audio', 'media');
      node.controls = true;
      node.preload = 'metadata';
      node.src = item.inlineUrl;
    }
    if (node) card.appendChild(node);
  }

  function renderFile(item, card) {
    var row = el('div', 'file-row');
    var name = item.name || '未命名文件';
    var extension = name.indexOf('.') >= 0 ? name.split('.').pop() : name;
    row.appendChild(el('div', 'file-icon', String(extension).slice(0, 4).toUpperCase()));
    var meta = el('div', 'file-meta');
    meta.appendChild(el('div', 'file-name', name));
    var info = formatSize(item.size);
    if (item.mimeType) info = info ? info + ' · ' + item.mimeType : item.mimeType;
    meta.appendChild(el('div', 'file-sub', info));
    row.appendChild(meta);
    card.appendChild(row);
  }

  function renderItem(item) {
    var card = el('article', 'card');
    var head = el('div', 'card-head');
    head.appendChild(el('div', 'card-title', itemTitle(item)));
    if (item.type !== 0) head.appendChild(el('span', 'badge', formatSize(item.size)));
    card.appendChild(head);

    var mime = String(item.mimeType || '').toLowerCase();
    if (item.type === 0) {
      renderText(item, card);
    } else {
      renderMedia(item, card, mime);
      renderFile(item, card);
      var actions = el('div', 'card-actions');
      actions.appendChild(makeLink(item.downloadUrl, '下载', true));
      if (
        mime.indexOf('image/') === 0 ||
        mime.indexOf('text/') === 0 ||
        mime === 'application/pdf' ||
        mime === 'application/xhtml+xml'
      ) {
        actions.appendChild(makeLink(item.inlineUrl, '浏览器打开', false, true));
      }
      card.appendChild(actions);
    }
    listEl.appendChild(card);
  }

  function render(data) {
    listEl.textContent = '';
    var items = (data && data.items) || [];
    var deviceEl = document.getElementById('device');
    deviceEl.textContent = data && data.deviceName ? data.deviceName : '局域网共享';
    for (var i = 0; i < items.length; i++) renderItem(items[i]);
    emptyEl.hidden = items.length !== 0;
    statusEl.classList.remove('error');
    statusEl.textContent = '共 ' + items.length + ' 项 · 更新于 ' + new Date().toLocaleTimeString();
  }

  function setError(message) {
    statusEl.textContent = message;
    statusEl.classList.add('error');
  }

  function load() {
    if (isLoading) return;
    isLoading = true;
    var xhr = new XMLHttpRequest();
    xhr.open('GET', API_BASE + '/contents?uri=' + encodeURIComponent('/'), true);
    xhr.setRequestHeader('Accept', 'application/json');
    xhr.timeout = 8000;
    xhr.onreadystatechange = function () {
      if (xhr.readyState !== 4) return;
      isLoading = false;
      if (xhr.status >= 200 && xhr.status < 300) {
        try {
          var json = JSON.parse(xhr.responseText);
          if (!json || json.code !== 0) {
            setError('服务器返回错误：' + ((json && json.info) || '未知错误'));
            return;
          }
          render(json.data);
        } catch (e) {
          setError('解析响应失败');
        }
      } else {
        setError('无法连接到共享服务（HTTP ' + xhr.status + '）');
      }
    };
    xhr.ontimeout = function () { isLoading = false; setError('请求超时'); };
    xhr.onerror = function () { isLoading = false; setError('网络错误'); };
    xhr.send();
  }

  document.getElementById('refresh').addEventListener('click', load);
  setInterval(function () {
    if (autoEl.checked && !document.hidden) load();
  }, 4000);
  load();
})();
</script>
</body>
</html>
"""
        return WebContent.html(html, headers = securityHeaders)
    }

    fun apiListPage(): WebContent {
        val html = """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>服务接口 · AppSets Share</title>
<style>""" + baseStyle + apiListStyle + """</style>
</head>
<body>
<header class="topbar">
  <div class="brand">
    <div class="logo">AS</div>
    <div>
      <h1>服务接口</h1>
      <p>所有 Web 服务接口 · 请求实时状态</p>
    </div>
  </div>
  <div class="toolbar">
    <a class="button" href="/ui/index">返回首页</a>
    <button id="refresh" class="button" type="button">刷新</button>
  </div>
</header>
<main>
  <div id="summary" class="api-summary"></div>
  <div id="status" class="status">正在加载接口列表…</div>
  <section id="api-list" class="api-list"></section>
  <section id="empty" class="api-empty" hidden>
    <h2>暂无服务接口</h2>
    <p>服务启动后，已注册的接口会自动显示在这里。</p>
  </section>
</main>
<footer>AppSets Share · 接口收到客户端请求后会实时显示</footer>
<script>
(function () {
  'use strict';
  var STATUS_API = '/ui/apis/status';
  var listEl = document.getElementById('api-list');
  var summaryEl = document.getElementById('summary');
  var statusEl = document.getElementById('status');
  var emptyEl = document.getElementById('empty');
  var lastCounts = {};
  var firstLoad = true;
  var isLoading = false;

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  function formatTime(timestamp) {
    if (!timestamp) return '';
    return new Date(timestamp).toLocaleTimeString();
  }

  function methodClass(method) {
    return 'method method-' + String(method || 'get').toLowerCase();
  }

  function renderSummary(items) {
    var received = 0;
    var totalRequests = 0;
    for (var i = 0; i < items.length; i++) {
      var count = items[i].requestCount || 0;
      if (count > 0) received++;
      totalRequests += count;
    }
    summaryEl.textContent = '';
    var definitions = [
      ['接口总数', items.length],
      ['已收到请求', received],
      ['请求次数', totalRequests]
    ];
    for (var j = 0; j < definitions.length; j++) {
      var item = el('div', 'api-summary-item');
      item.appendChild(el('span', null, definitions[j][0]));
      item.appendChild(el('strong', null, definitions[j][1]));
      summaryEl.appendChild(item);
    }
  }

  function renderItem(item) {
    var row = el('article', 'api-row');
    var methods = el('div', 'api-methods');
    var methodList = item.methods && item.methods.length ? item.methods : ['GET'];
    for (var i = 0; i < methodList.length; i++) {
      methods.appendChild(el('span', methodClass(methodList[i]), methodList[i]));
    }
    row.appendChild(methods);
    row.appendChild(el('code', 'api-path', item.path));

    var state = el('div', 'api-state');
    var count = item.requestCount || 0;
    if (count > 0) {
      state.appendChild(el('span', 'api-badge received', '有请求收到 · ' + count));
      var previous = lastCounts[item.path] || 0;
      if (!firstLoad && count > previous) {
        row.classList.add('recent');
        state.appendChild(el('span', 'api-live', '刚刚收到请求'));
      }
    } else {
      state.appendChild(el('span', 'api-badge idle', '等待请求'));
    }
    if (item.lastRequestAt) {
      var meta = '最近 ' + formatTime(item.lastRequestAt);
      if (item.lastMethod) meta += ' · ' + item.lastMethod;
      if (item.lastRemoteHost) meta += ' · ' + item.lastRemoteHost;
      state.appendChild(el('span', 'api-meta', meta));
    }
    row.appendChild(state);
    lastCounts[item.path] = count;
    return row;
  }

  function render(items) {
    listEl.textContent = '';
    summaryEl.textContent = '';
    renderSummary(items);
    emptyEl.hidden = items.length !== 0;

    var groups = {};
    var order = [];
    for (var i = 0; i < items.length; i++) {
      var controller = items[i].controller || 'Other';
      if (!groups[controller]) {
        groups[controller] = [];
        order.push(controller);
      }
      groups[controller].push(items[i]);
    }
    order.sort();
    for (var g = 0; g < order.length; g++) {
      var group = el('section', 'api-group');
      group.appendChild(el('h2', 'api-group-title', order[g]));
      var rows = groups[order[g]];
      for (var r = 0; r < rows.length; r++) {
        group.appendChild(renderItem(rows[r]));
      }
      listEl.appendChild(group);
    }

    var receivedCount = 0;
    for (var k = 0; k < items.length; k++) {
      if ((items[k].requestCount || 0) > 0) receivedCount++;
    }
    statusEl.classList.remove('error');
    statusEl.textContent = '共 ' + items.length + ' 个接口，' + receivedCount +
      ' 个已收到请求 · 更新于 ' + new Date().toLocaleTimeString();
    firstLoad = false;
  }

  function setError(message) {
    statusEl.textContent = message;
    statusEl.classList.add('error');
  }

  function load() {
    if (isLoading) return;
    isLoading = true;
    var xhr = new XMLHttpRequest();
    xhr.open('GET', STATUS_API, true);
    xhr.setRequestHeader('Accept', 'application/json');
    xhr.timeout = 8000;
    xhr.onreadystatechange = function () {
      if (xhr.readyState !== 4) return;
      isLoading = false;
      if (xhr.status >= 200 && xhr.status < 300) {
        try {
          var json = JSON.parse(xhr.responseText);
          if (!json || json.code !== 0) {
            setError('服务器返回错误：' + ((json && json.info) || '未知错误'));
            return;
          }
          render(json.data || []);
        } catch (e) {
          setError('解析响应失败');
        }
      } else {
        setError('无法获取接口状态（HTTP ' + xhr.status + '）');
      }
    };
    xhr.ontimeout = function () { isLoading = false; setError('请求超时'); };
    xhr.onerror = function () { isLoading = false; setError('网络错误'); };
    xhr.send();
  }

  document.getElementById('refresh').addEventListener('click', load);
  setInterval(function () {
    if (!document.hidden) load();
  }, 1000);
  load();
})();
</script>
</body>
</html>
"""
        return WebContent.html(html, headers = securityHeaders)
    }

    fun textPage(title: String, text: String, statusCode: Int = 200): WebContent {
        val safeTitle = escapeHtml(title.ifEmpty { "文本内容" })
        val safeText = escapeHtml(text)
        val html = """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>""" + safeTitle + """</title>
<style>""" + baseStyle + """</style>
</head>
<body>
<header class="topbar">
  <div class="brand">
    <div class="logo">AS</div>
    <div>
      <h1>""" + safeTitle + """</h1>
      <p>AppSets Share · 网页内容</p>
    </div>
  </div>
  <div class="toolbar"><a class="button" href="/ui/index">返回列表</a></div>
</header>
<main>
  <article class="card"><pre class="text-body">""" + safeText + """</pre></article>
</main>
<footer>AppSets Share · 局域网直连</footer>
</body>
</html>
"""
        return WebContent.html(html, headers = securityHeaders, statusCode = statusCode)
    }

    fun notFoundPage(): WebContent {
        return textPage(
            "内容不存在",
            "该内容可能已被移除，或者共享会话已经结束。",
            statusCode = 404
        )
    }

    fun escapeHtml(value: String): String {
        val builder = StringBuilder(value.length + 16)
        value.forEach { c ->
            when (c) {
                '&' -> builder.append("&amp;")
                '<' -> builder.append("&lt;")
                '>' -> builder.append("&gt;")
                '"' -> builder.append("&quot;")
                '\'' -> builder.append("&#39;")
                else -> builder.append(c)
            }
        }
        return builder.toString()
    }
}
