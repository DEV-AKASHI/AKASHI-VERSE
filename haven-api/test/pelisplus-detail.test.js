const test = require('node:test');
const assert = require('node:assert/strict');
const { parseContentInfo } = require('../src/services/pelisplus.service');

test('detail genres exclude navigation and seasons use only URLs belonging to the selected show', () => {
  const fixture = `<aside><a href="/generos/accion">Acción</a><a href="/generos/animacion">Animación</a></aside>
    <section class="main-content"><div class="card-body"><h1 class="m-b-5">Fiel al amor</h1>
      <a href="/year/2023"><span class="font-size-18 text-info">2023</span></a>
      <span class="font-size-36 font-weight-bold">7.4/10</span>
      <div class="col-sm-3"><img class="img-fluid" src="/poster/fiel-al-amor-thumb.jpg"></div>
      <div class="text-large">Sinopsis propia</div>
      <a href="/generos/drama">Drama</a><a href="/generos/comedia">Comedia</a>
    </div></section>
    <a href="/serie/fiel-al-amor/temporada/1/capitulo/1">1x1</a>
    <a href="/serie/fiel-al-amor/temporada/2/capitulo/1">2x1</a>
    <a href="/serie/fiel-al-amor/temporada/2/capitulo/1">Duplicado</a>
    <a href="/serie/otra/temporada/3/capitulo/1">No pertenece</a>`;
  const detail = parseContentInfo(fixture, 'fiel-al-amor', 'series', 'https://www.pelisplushd.la/serie/fiel-al-amor');
  assert.deepEqual(detail.genres.map(g => g.name), ['Drama', 'Comedia']);
  assert.deepEqual(detail.seasons.map(s => s.number), [1, 2]);
  assert.equal(detail.seasons[1].episodes.length, 1);
  assert.equal(detail.seasons[1].episodes[0].season, 2);
  assert.equal(detail.year, '2023');
  assert.equal(detail.rating, '7.4');
});
