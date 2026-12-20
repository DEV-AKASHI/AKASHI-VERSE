const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const { fetchHtml } = require('../src/utils/http');

test('HTML with a legitimate large CSP is readable and redirects remain supported', async context => {
  const server = http.createServer((request, response) => {
    if (request.url === '/redirect') {
      response.writeHead(302, { Location: '/episode' }); response.end(); return;
    }
    response.setHeader('Content-Type', 'text/html; charset=utf-8');
    response.setHeader('Content-Security-Policy', 'a'.repeat(24 * 1024));
    response.end('<title>Episode with large CSP</title>');
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  context.after(() => new Promise(resolve => server.close(resolve)));
  const result = await fetchHtml('http://127.0.0.1:' + server.address().port + '/redirect');
  assert.equal(result, '<title>Episode with large CSP</title>');
});
