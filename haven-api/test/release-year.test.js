const test = require('node:test');
const assert = require('node:assert/strict');
const { releaseYear } = require('../src/utils/release-year');
test('release years come from dates and explicit labels, never a title number or zero', () => {
  assert.equal(releaseYear({ year: '2018-10-02' }), 2018);
  assert.equal(releaseYear({ startDate: '6 de julio de 2021' }), 2021);
  assert.equal(releaseYear({ title: 'Demo (2021)' }), 2021);
  assert.equal(releaseYear({ year: 0, title: 'Blade Runner 2049' }), null);
  assert.equal(releaseYear({ year: 720 }), null);
  assert.equal(releaseYear({ year: 'Sin datos', startDate: '2018' }), 2018);
});
