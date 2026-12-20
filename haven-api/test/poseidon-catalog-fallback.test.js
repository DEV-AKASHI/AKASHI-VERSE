const test = require('node:test');
const assert = require('node:assert/strict');
const poseidon = require('../src/services/poseidon.service');
const seriesflix = require('../src/services/seriesflix.service');
const pelisplus = require('../src/services/pelisplus.service');
const contentRouter = require('../src/routes/content.routes');

test('poseidon extractTmdbId ignores digits inside movie or series title slugs', () => {
  assert.equal(poseidon.extractTmdbId('/pelicula/1003596/duna-3'), '1003596');
  assert.equal(poseidon.extractTmdbId('serie/345386/9-1-1'), '345386');
  assert.equal(poseidon.extractTmdbId('poseidon-8274086'), '8274086');
  assert.equal(poseidon.extractTmdbId('550'), '550');
  assert.equal(poseidon.extractTmdbId('not-an-id'), '');
});

test('poseidon parseCatalogFromNextData maps movies and series stored under pageProps.movies', () => {
  const moviePage = {
    props: {
      pageProps: {
        pages: 5,
        movies: [
          {
            TMDbId: 1003596,
            titles: { name: 'Avengers: Doomsday' },
            rate: { average: 7.8 },
            releaseDate: '2026-12-16T00:00:00.000Z',
            images: {
              poster: 'https://image.tmdb.org/t/p/original/poster.jpg',
              backdrop: 'https://image.tmdb.org/t/p/original/back.jpg',
            },
            url: { slug: 'movies/1003596/avengers-doomsday' },
          },
        ],
      },
    },
  };
  const movies = poseidon.parseCatalogFromNextData(moviePage, 'movie', 1);
  assert.equal(movies.items.length, 1);
  assert.equal(movies.items[0].type, 'movie');
  assert.equal(movies.items[0].provider, 'poseidon');
  assert.equal(movies.items[0].slug, 'pelicula/1003596/avengers-doomsday');
  assert.equal(movies.items[0].year, 2026);
  assert.equal(movies.hasNextPage, true);

  const seriesPage = {
    props: {
      pageProps: {
        pages: 1,
        movies: [
          {
            TMDbId: 345386,
            titles: { name: 'La isla misteriosa' },
            rate: { average: 9.1 },
            releaseDate: '2026-12-16T00:00:00.000Z',
            images: { poster: 'https://image.tmdb.org/t/p/original/serie.jpg' },
            url: { slug: 'series/345386/la-isla-misteriosa' },
          },
        ],
      },
    },
  };
  const series = poseidon.parseCatalogFromNextData(seriesPage, 'series', 1);
  assert.equal(series.items.length, 1);
  assert.equal(series.items[0].type, 'series');
  assert.equal(series.items[0].slug, 'serie/345386/la-isla-misteriosa');
  assert.equal(series.hasNextPage, false);
});

test('poseidon parseLatestEpisodesFromNextData strips SxE suffix and maps verified episode slugs', () => {
  const payload = {
    props: {
      pageProps: {
        episodes: [
          {
            title: 'La isla misteriosa 1x6',
            releaseDate: '2026-12-16T00:00:00.000Z',
            image: 'https://image.tmdb.org/t/p/original/ep6.jpg',
            url: { slug: 'series/345386/la-isla-misteriosa/seasons/1/episodes/6' },
          },
          {
            title: 'La isla misteriosa 1x6',
            url: { slug: 'series/345386/la-isla-misteriosa/seasons/1/episodes/6' },
          },
          {
            title: 'Invalid Entry',
            url: { slug: 'movies/99/not-an-episode' },
          },
        ],
      },
    },
  };
  const items = poseidon.parseLatestEpisodesFromNextData(payload);
  assert.equal(items.length, 1);
  assert.equal(items[0].title, 'La isla misteriosa');
  assert.equal(items[0].slug, 'serie/345386/la-isla-misteriosa');
  assert.equal(items[0].seasonNumber, 1);
  assert.equal(items[0].episodeNumber, 6);
  assert.equal(items[0].provider, 'poseidon');
});

test('seriesflix parseLatestEpisodes accepts redirected seriesflixhd.homes host', () => {
  const html = `
    <article class="TPost"><a href="https://seriesflixhd.homes/serie/tom-y-lola/"><h2 class="Title">Tom y Lola</h2>
      <div class="Image"><img src="https://seriesflixhd.homes/wp-content/uploads/tom.jpg"></div></a></article>
    <main><section><div class="Top"><h2 class="Title">Últimos Episodios</h2></div>
      <ul class="MovieList Episodes"><li class="TPostMv"><article class="TPost">
        <a href="https://seriesflixhd.homes/episodio/tom-y-lola-2x6/">
          <h2 class="Title" data-subtitle="Episodio 2x6">Tom y Lola</h2></a>
      </article></li></ul></section></main>`;
  const rows = seriesflix.parseLatestEpisodes(html);
  assert.equal(rows.length, 1);
  assert.equal(rows[0].slug, 'tom-y-lola');
  assert.equal(rows[0].seasonNumber, 2);
  assert.equal(rows[0].episodeNumber, 6);
  assert.equal(rows[0].poster, 'https://seriesflixhd.homes/wp-content/uploads/tom.jpg');
});

test('/catalog and /recent fall back to PoseidonHD2 when PelisPlus returns empty for movies and series', async context => {
  context.mock.method(pelisplus, 'getCatalog', async () => ({ items: [], page: 1, hasNextPage: false }));
  context.mock.method(pelisplus, 'getRecentReleases', async () => ({ items: [], page: 1, hasNextPage: false }));
  context.mock.method(poseidon, 'getCatalog', async (type) => ({
    items: [{ id: `poseidon-1-${type}`, slug: `${type === 'series' ? 'serie' : 'pelicula'}/1/demo`, title: `Demo ${type}`, type, provider: 'poseidon', year: 2026 }],
    page: 1,
    hasNextPage: true,
  }));
  context.mock.method(poseidon, 'getRecentReleases', async (type) => ({
    items: [{ id: `poseidon-recent-${type}`, slug: `${type === 'series' ? 'serie' : 'pelicula'}/2/estreno`, title: `Estreno ${type}`, type, provider: 'poseidon', year: 2026 }],
    page: 1,
    hasNextPage: true,
  }));

  const catalogHandler = contentRouter.stack.find(l => l.route?.path === '/catalog').route.stack[0].handle;
  const recentHandler = contentRouter.stack.find(l => l.route?.path === '/recent').route.stack[0].handle;

  async function invoke(handler, query) {
    let payload, err;
    const res = { status: () => res, json: body => { payload = body; } };
    await handler({ query }, res, e => { err = e; });
    assert.equal(err, undefined);
    return payload;
  }

  const movieCatalog = await invoke(catalogHandler, { type: 'movie', page: '99' });
  assert.equal(movieCatalog.source, 'poseidon');
  assert.equal(movieCatalog.data.items.length, 1);
  assert.equal(movieCatalog.data.items[0].type, 'movie');

  const seriesCatalog = await invoke(catalogHandler, { type: 'series', page: '99' });
  assert.equal(seriesCatalog.source, 'poseidon');
  assert.equal(seriesCatalog.data.items.length, 1);
  assert.equal(seriesCatalog.data.items[0].type, 'series');

  const movieRecent = await invoke(recentHandler, { type: 'movie', page: '99' });
  assert.equal(movieRecent.source, 'poseidon');
  assert.equal(movieRecent.data.items[0].title, 'Estreno movie');

  const seriesRecent = await invoke(recentHandler, { type: 'series', page: '99' });
  assert.equal(seriesRecent.source, 'poseidon');
  assert.equal(seriesRecent.data.items[0].title, 'Estreno series');
});
