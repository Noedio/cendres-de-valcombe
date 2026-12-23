// Photographie les statuettes sur fond transparent, selon les cadres de cadres.json (bustes des jetons, statuettes entières, logos) :
//   node photos.js <dossier des maillages json> <dossier de sortie>
// Le dossier des maillages contient aussi three-lib.js (voir portraits.js). Demande Playwright. Quelques secondes.
const { chromium } = require('playwright');
const fs = require('fs');
const http = require('http');
const path = require('path');
const [, , src, out] = process.argv;
(async () => {
  const server = http.createServer((q, r) => {
    const name = path.basename(q.url);
    const file = path.join(name.endsWith('.html') ? __dirname : src, name);
    r.setHeader('Content-Type', name.endsWith('.js') ? 'text/javascript' : name.endsWith('.html') ? 'text/html' : 'application/json');
    fs.createReadStream(file).on('error', () => { r.statusCode = 404; r.end(); }).pipe(r);
  }).listen(0, '127.0.0.1');
  await new Promise(ok => server.once('listening', ok));
  const browser = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-unsafe-swiftshader'] });
  for (const [serie, { page: html, images }] of Object.entries(JSON.parse(fs.readFileSync(path.join(__dirname, 'cadres.json'))))) {
    const page = await browser.newPage();
    await page.goto(`http://127.0.0.1:${server.address().port}/${html}`);
    await page.waitForFunction('window.ok');
    fs.mkdirSync(path.join(out, serie), { recursive: true });
    for (const [nom, cadre] of Object.entries(images)) {
      const url = await page.evaluate(([i, o]) => go(i, o), [cadre.id || nom, cadre]);
      fs.writeFileSync(path.join(out, serie, nom + '.png'), Buffer.from(url.split(',')[1], 'base64'));
    }
    await page.close();
  }
  await browser.close();
  server.close();
})();
