// Exercise the actual inline download-page script without a network or DOM dependency.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

class Element {
  constructor(tag) { this.tag = tag; this.children = []; this.attributes = {}; this.hidden = false; this.textContent = ''; }
  append(...children) { this.children.push(...children); }
  replaceChildren(...children) { this.children = children; }
  setAttribute(name, value) { this.attributes[name] = value; }
  addEventListener() {}
}
function setup(manifest, userAgent = 'Mozilla/5.0 (X11; Linux x86_64)') {
  const html = fs.readFileSync(path.join(__dirname, '..', 'download_page_v2.html'), 'utf8');
  const script = html.match(/<script>([\s\S]*?)<\/script>/)[1];
  const elements = new Map();
  const document = {
    createElement: tag => new Element(tag),
    createElementNS: (_, tag) => new Element(tag),
    getElementById: id => {
      if (!elements.has(id)) elements.set(id, new Element('div'));
      return elements.get(id);
    }
  };
  const context = vm.createContext({
    document, navigator: { userAgent, platform: 'Linux x86_64', maxTouchPoints: 0 },
    URL, Date, Intl, Number, Error, console,
    fetch: async () => ({ ok: true, json: async () => manifest }),
    window: { setTimeout() {} }
  });
  vm.runInContext(script, context);
  return { context, elements };
}
function all(node) { return [node, ...node.children.flatMap(all)]; }
const packages = [
  ['appimage', 'LoveACE-Go-2.0.0-x86_64.AppImage'],
  ['deb', 'loveace-go_2.0.0_amd64.deb'],
  ['rpm', 'loveace-go-2.0.0-1.x86_64.rpm']
].map(([type, name]) => ({
  type, arch: 'x86_64', size: 1024, checksums: { sha256: 'a'.repeat(64) },
  url: `https://release.loveace.top/loveace/releases/linux/2.0.0/20000/${name}`
}));
const release = artifacts => ({ version: '2.0.0', build: 20000, channel: 'stable', artifacts });
const manifest = platforms => ({ schema_version: 2, semester: {}, platforms });

test('Linux release renders three direct links with formats, checksums and guidance', async () => {
  const { context, elements } = setup(manifest({ linux: { releases: [release(packages)] } }));
  await vm.runInContext('loadManifest()', context);
  const nodes = all(elements.get('platforms'));
  const links = nodes.filter(n => n.tag === 'a');
  assert.deepEqual(links.map(n => n.textContent), ['下载 AppImage', '下载 DEB', '下载 RPM']);
  assert.deepEqual(links.map(n => n.href), packages.map(p => p.url));
  assert.equal(nodes.filter(n => n.textContent === 'a'.repeat(64)).length, 3);
  assert.ok(nodes.some(n => n.textContent === '适用于 Debian / Ubuntu'));
  assert.ok(nodes.some(n => n.textContent === '适用于 Fedora / RHEL 系发行版'));
  assert.ok(nodes.some(n => n.textContent.includes('WebKitGTK')));
  assert.match(elements.get('headline-version').textContent, /Linux v2\.0\.0/);
});

test('a missing Linux release does not create fake download links', async () => {
  const { context, elements } = setup(manifest({ windows: { releases: [release([{ type: 'exe', url: 'https://release.loveace.top/a.exe' }])] } }));
  await vm.runInContext('loadManifest()', context);
  const nodes = all(elements.get('platforms'));
  assert.equal(nodes.filter(n => n.tag === 'a').length, 1);
  assert.ok(!nodes.some(n => n.textContent === '下载 DEB'));
  assert.equal(elements.get('headline-version').textContent, 'Linux 暂无可下载版本');
  assert.ok(!nodes.some(n => n.textContent === '推荐'));
});

test('Android user agents are not classified as Linux', () => {
  const { context } = setup(manifest({}), 'Mozilla/5.0 (Linux; Android 14)');
  assert.equal(vm.runInContext('detectPlatform()', context), 'android');
});
