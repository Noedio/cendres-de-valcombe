// Prend chaque statuette en photo sur fond transparent : node portraits.js <dossier des maillages json> <dossier de sortie>
// Le dossier des maillages contient aussi three-lib.js (three.js, celui de la galerie des statuettes). Demande Playwright.
const { chromium } = require('playwright');
const fs = require('fs');
const http = require('http');
const path = require('path');
const [, , src, out] = process.argv;
(async () => {
  const server = http.createServer((q, r) => {
    const name = path.basename(q.url);
    const file = name === 'p.html' ? path.join(__dirname, 'portraits.html') : path.join(src, name);
    r.setHeader('Content-Type', name.endsWith('.js') ? 'text/javascript' : name.endsWith('.html') ? 'text/html' : 'application/json');
    fs.createReadStream(file).on('error', () => { r.statusCode = 404; r.end(); }).pipe(r);
  }).listen(0, '127.0.0.1');
  await new Promise(ok => server.once('listening', ok));
  const browser = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-unsafe-swiftshader'] });
  const page = await browser.newPage();
  await page.goto(`http://127.0.0.1:${server.address().port}/p.html`);
  await page.waitForFunction('window.ok');
  fs.mkdirSync(out, { recursive: true });
  for (const f of fs.readdirSync(src).filter(f => f.endsWith('.json'))) {
    const id = f.slice(0, -5);
    const url = await page.evaluate(i => go(i), id);
    fs.writeFileSync(path.join(out, id + '.png'), Buffer.from(url.split(',')[1], 'base64'));
  }
  await browser.close();
  server.close();
})();
