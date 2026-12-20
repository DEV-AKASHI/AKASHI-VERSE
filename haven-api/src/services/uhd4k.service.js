const fs = require("node:fs");
const path = require("node:path");

const CACHE_FILE = path.join(__dirname, "../../.cache/uhd4k-verified.json");
const MAX_DYNAMIC_ENTRIES = 120;

/**
 * Catálogo curado de obras con stream HTTPS MP4 nativo verificado en 4K UHD real
 * (width >= 3840 o height >= 2160, audio+video multiplexados, cero DRM/CAPTCHA,
 * apto para decodificación por hardware en Android móvil y Android TV).
 */
const CURATED_UHD_4K_CATALOG = [
  {
    slug: "uhd4k/night-of-the-living-dead-1968",
    title: "La noche de los muertos vivientes",
    originalTitle: "Night of the Living Dead",
    year: 1968,
    durationMinutes: 97,
    rating: "7.8",
    type: "movie",
    genres: [
      { name: "Terror", slug: "terror" },
      { name: "Suspenso", slug: "suspenso" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un grupo de desconocidos queda atrapado en una granja de Pensilvania mientras los muertos regresan a la vida. Clásico inmortal de George A. Romero restaurado y colorizado en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/livingDead_4k",
    backdrop: "https://archive.org/services/img/livingDead_4k",
    streamUrl: "https://archive.org/download/livingDead_4k/livingDead_4k.ia.mp4",
    widthPx: 3516,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/house-on-haunted-hill-1959",
    title: "La mansión de los horrores",
    originalTitle: "House on Haunted Hill",
    year: 1959,
    durationMinutes: 75,
    rating: "6.9",
    type: "movie",
    genres: [
      { name: "Terror", slug: "terror" },
      { name: "Misterio", slug: "misterio" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un excéntrico millonario ofrece diez mil dólares a cinco invitados si logran pasar toda la noche encerrados en una mansión embrujada. Edición restaurada en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/house-of-hunted-hill-4-k",
    backdrop: "https://archive.org/services/img/house-of-hunted-hill-4-k",
    streamUrl: "https://archive.org/download/house-of-hunted-hill-4-k/HouseOfHuntedHill4K.ia.mp4",
    widthPx: 4549,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/metropolis-1927",
    title: "Metrópolis",
    originalTitle: "Metropolis",
    year: 1927,
    durationMinutes: 145,
    rating: "8.3",
    type: "movie",
    genres: [
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
      { name: "Drama", slug: "drama" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "En una megaciudad futurista dividida entre pensadores en las alturas y obreros subterráneos, un joven intenta unir ambos mundos. Obra maestra de Fritz Lang en 4K UHD (3600x2160).",
    poster: "https://archive.org/services/img/metropolis-1927-4-k-u-rnemls-bwry",
    backdrop: "https://archive.org/services/img/metropolis-1927-4-k-u-rnemls-bwry",
    streamUrl: "https://archive.org/download/metropolis-1927-4-k-u-rnemls-bwry/Metropolis%20(1927)%204K%20%5BuRNEmlsBWRY%5D.mp4",
    widthPx: 3600,
    heightPx: 2160,
    language: "Cine mudo",
  },
  {
    slug: "uhd4k/phantom-of-the-opera-1925",
    title: "El fantasma de la ópera",
    originalTitle: "The Phantom of the Opera",
    year: 1925,
    durationMinutes: 106,
    rating: "7.5",
    type: "movie",
    genres: [
      { name: "Terror", slug: "terror" },
      { name: "Drama", slug: "drama" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un misterioso y desfigurado genio musical habita las catacumbas de la Ópera de París y se obsesiona con una joven soprano. Clásico de Lon Chaney restaurado en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/phantomopera4k",
    backdrop: "https://archive.org/services/img/phantomopera4k",
    streamUrl: "https://archive.org/download/phantomopera4k/phantomopera4k.ia.mp4",
    widthPx: 3412,
    heightPx: 2560,
    language: "Cine mudo",
  },
  {
    slug: "uhd4k/superman-fleischer-collection-4k",
    title: "Superman: Colección Clásica Fleischer",
    originalTitle: "Max Fleischer's Superman",
    year: 1941,
    durationMinutes: 120,
    rating: "8.1",
    type: "movie",
    genres: [
      { name: "Animación", slug: "animacion" },
      { name: "Acción", slug: "accion" },
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
    ],
    synopsis: "Antología completa de las legendarias aventuras animadas de Superman producidas por Fleischer Studios en los años 40, restauradas en 4K UHD (3840x2560) a 60 fps.",
    poster: "https://archive.org/services/img/super-man-4-k",
    backdrop: "https://archive.org/services/img/super-man-4-k",
    streamUrl: "https://archive.org/download/super-man-4-k/SuperMan4K.ia.mp4",
    widthPx: 3840,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/cabinet-of-dr-caligari-1920",
    title: "El gabinete del Dr. Caligari",
    originalTitle: "The Cabinet of Dr. Caligari",
    year: 1920,
    durationMinutes: 51,
    rating: "8.0",
    type: "movie",
    genres: [
      { name: "Terror", slug: "terror" },
      { name: "Misterio", slug: "misterio" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un hipnotista de feria utiliza a un sonámbulo para cometer una serie de asesinatos en un pueblo alemán. Cumbre del expresionismo cinematográfico restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/thecabinet-4-k-color",
    backdrop: "https://archive.org/services/img/thecabinet-4-k-color",
    streamUrl: "https://archive.org/download/thecabinet-4-k-color/Thecabinet_4K_Color.ia.mp4",
    widthPx: 3413,
    heightPx: 2560,
    language: "Cine mudo",
  },
  {
    slug: "uhd4k/plan-9-from-outer-space-1959",
    title: "Plan 9 del espacio exterior",
    originalTitle: "Plan 9 from Outer Space",
    year: 1959,
    durationMinutes: 78,
    rating: "4.0",
    type: "movie",
    genres: [
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
      { name: "Terror", slug: "terror" },
      { name: "Comedia", slug: "comedia" },
    ],
    synopsis: "Extraterrestres ponen en marcha el Plan 9 para resucitar a los muertos en la Tierra y evitar que la humanidad cree un arma definitiva. Película de culto de Ed Wood restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/plan-94-k",
    backdrop: "https://archive.org/services/img/plan-94-k",
    streamUrl: "https://archive.org/download/plan-94-k/Plan94K.ia.mp4",
    widthPx: 3415,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/salt-of-the-earth-1954",
    title: "La sal de la tierra",
    originalTitle: "Salt of the Earth",
    year: 1954,
    durationMinutes: 92,
    rating: "7.3",
    type: "movie",
    genres: [
      { name: "Drama", slug: "drama" },
      { name: "Historia", slug: "historia" },
    ],
    synopsis: "Basada en hechos reales, retrata una histórica huelga de mineros mexicano-estadounidenses en Nuevo México y el papel decisivo de sus esposas. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/salt-of-the-earth-4-k",
    backdrop: "https://archive.org/services/img/salt-of-the-earth-4-k",
    streamUrl: "https://archive.org/download/salt-of-the-earth-4-k/SaltOfTheEarth4K.ia.mp4",
    widthPx: 3413,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/man-with-a-movie-camera-1929",
    title: "El hombre de la cámara",
    originalTitle: "Man with a Movie Camera",
    year: 1929,
    durationMinutes: 67,
    rating: "8.4",
    type: "movie",
    genres: [
      { name: "Documental", slug: "documental" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un viaje hipnótico por un día entero de vida urbana capturado con técnicas revolucionarias de montaje por Dziga Vertov. Versión restaurada y colorizada en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/manwithcamera4k",
    backdrop: "https://archive.org/services/img/manwithcamera4k",
    streamUrl: "https://archive.org/download/manwithcamera4k/manwithcamera4k.ia.mp4",
    widthPx: 4549,
    heightPx: 2560,
    language: "Cine mudo",
  },
  {
    slug: "uhd4k/popeye-meets-sindbad-1936",
    title: "Popeye y Simbad el Marino",
    originalTitle: "Popeye the Sailor Meets Sindbad the Sailor",
    year: 1936,
    durationMinutes: 17,
    rating: "7.5",
    type: "movie",
    genres: [
      { name: "Animación", slug: "animacion" },
      { name: "Aventura", slug: "aventura" },
      { name: "Comedia", slug: "comedia" },
    ],
    synopsis: "Simbad presume de ser el marinero más grande de los siete mares hasta que el barco de Popeye llega a su isla. Especial animado en Technicolor remasterizado en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/popeye-sailor-4-k",
    backdrop: "https://archive.org/services/img/popeye-sailor-4-k",
    streamUrl: "https://archive.org/download/popeye-sailor-4-k/PopeyeSailor4K.ia.mp4",
    widthPx: 3441,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/europe-from-space-nasa-4k",
    title: "Europa desde el Espacio (NASA ISS)",
    originalTitle: "Europe from Space in 4K",
    year: 2017,
    durationMinutes: 3,
    rating: "8.5",
    type: "movie",
    genres: [
      { name: "Documental", slug: "documental" },
      { name: "Ciencia", slug: "ciencia" },
    ],
    synopsis: "Sobrevuelo orbital en Ultra Alta Definición 4K (3840x2160) capturado directamente desde la Estación Espacial Internacional por astronautas de la NASA.",
    poster: "https://archive.org/services/img/jsc2017m000654_Europe-from-Space-in-4K",
    backdrop: "https://archive.org/services/img/jsc2017m000654_Europe-from-Space-in-4K",
    streamUrl: "https://archive.org/download/jsc2017m000654_Europe-from-Space-in-4K/jsc2017m000654_Europe-from-Space-in-4K_FB.mp4",
    widthPx: 3840,
    heightPx: 2160,
    language: "Inglés",
  },
  {
    slug: "uhd4k/the-king-kong-show-1966",
    title: "The King Kong Show (1966)",
    originalTitle: "The King Kong Show",
    year: 1966,
    durationMinutes: 22,
    rating: "6.8",
    type: "anime",
    genres: [
      { name: "Anime", slug: "anime" },
      { name: "Aventura", slug: "aventura" },
      { name: "Animación", slug: "animacion" },
    ],
    synopsis: "Clásica co-producción animada entre Toei Animation y Rankin/Bass digitalizada desde cinta original de 16 mm en resolución 4K UHD (2880x2160).",
    poster: "https://archive.org/services/img/king-kong-show-16mm-scan",
    backdrop: "https://archive.org/services/img/king-kong-show-16mm-scan",
    streamUrl: "https://archive.org/download/king-kong-show-16mm-scan/King%20Kong%20-%20Top%20of%20the%20World%2C%20All%20Guys%20from%20Outer%20Space%20are%20Creeps%2C%20The%20Golden%20Temple%20(16mm%20scan).mp4",
    widthPx: 2880,
    heightPx: 2160,
    language: "Inglés",
  },
  {
    slug: "uhd4k/earth-in-4k-expedition-65-nasa",
    title: "La Tierra en 4K: Expedición 65 (NASA)",
    originalTitle: "Earth in 4K Expedition 65 Edition",
    year: 2022,
    durationMinutes: 50,
    rating: "8.8",
    type: "movie",
    genres: [
      { name: "Documental", slug: "documental" },
      { name: "Ciencia", slug: "ciencia" },
    ],
    synopsis: "Cincuenta minutos de vistas orbitales ininterrumpidas de la Tierra, auroras boreales y ciudades iluminadas grabadas en 4K UHD (4096x2160) desde la Estación Espacial Internacional.",
    poster: "https://archive.org/services/img/jsc2022m000172_Earth_in_4K_Expedition_65_Edition",
    backdrop: "https://archive.org/services/img/jsc2022m000172_Earth_in_4K_Expedition_65_Edition",
    streamUrl: "https://archive.org/download/jsc2022m000172_Earth_in_4K_Expedition_65_Edition/jsc2022m000172_Earth_in_4K_Expedition_65_Edition.mp4",
    widthPx: 4096,
    heightPx: 2160,
    language: "Sin diálogos",
  },
  {
    slug: "uhd4k/last-man-on-earth-1964",
    title: "El último hombre sobre la Tierra",
    originalTitle: "The Last Man on Earth",
    year: 1964,
    durationMinutes: 87,
    rating: "7.0",
    type: "movie",
    genres: [
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
      { name: "Terror", slug: "terror" },
    ],
    synopsis: "El Dr. Robert Morgan (Vincent Price) es el único sobreviviente humano tras una plaga que transformó al mundo en criaturas nocturnas. Basada en «Soy Leyenda», restaurada en 4K 60 fps.",
    poster: "https://archive.org/services/img/last-man-on-earth-4-k",
    backdrop: "https://archive.org/services/img/last-man-on-earth-4-k",
    streamUrl: "https://archive.org/download/last-man-on-earth-4-k/LastManOnEarth4K.ia.mp4",
    widthPx: 5960,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/mclintock-1963",
    title: "McLintock! (John Wayne)",
    originalTitle: "McLintock!",
    year: 1963,
    durationMinutes: 127,
    rating: "7.2",
    type: "movie",
    genres: [
      { name: "Aventura", slug: "aventura" },
      { name: "Comedia", slug: "comedia" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un próspero ganadero del Oeste lidia con el regreso de su esposa, disputas de tierras y un pueblo entero en este clásico protagonizado por John Wayne y Maureen O'Hara en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/mclintock-4-k",
    backdrop: "https://archive.org/services/img/mclintock-4-k",
    streamUrl: "https://archive.org/download/mclintock-4-k/Mclintock4K.ia.mp4",
    widthPx: 4549,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/scarlet-street-1945",
    title: "Perversidad (Scarlet Street)",
    originalTitle: "Scarlet Street",
    year: 1945,
    durationMinutes: 102,
    rating: "7.7",
    type: "movie",
    genres: [
      { name: "Drama", slug: "drama" },
      { name: "Suspenso", slug: "suspenso" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Obra maestra del cine negro dirigida por Fritz Lang: un cajero aficionado a la pintura cae en la red de engaños de una estafadora en Nueva York. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/scarlet-street-4-k",
    backdrop: "https://archive.org/services/img/scarlet-street-4-k",
    streamUrl: "https://archive.org/download/scarlet-street-4-k/ScarletStreet4K.ia.mp4",
    widthPx: 3520,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/little-shop-of-horrors-1960",
    title: "La tiendita de los horrores",
    originalTitle: "The Little Shop of Horrors",
    year: 1960,
    durationMinutes: 75,
    rating: "6.4",
    type: "movie",
    genres: [
      { name: "Comedia", slug: "comedia" },
      { name: "Terror", slug: "terror" },
    ],
    synopsis: "Un tímido empleado de florería cultiva una extraña planta carnívora que crece sin control y amenaza con devorar el vecindario. Clásico de culto de Roger Corman en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/the-little-shop-of-horror-4-k",
    backdrop: "https://archive.org/services/img/the-little-shop-of-horror-4-k",
    streamUrl: "https://archive.org/download/the-little-shop-of-horror-4-k/TheLittleShopOfHorror4K.ia.mp4",
    widthPx: 3415,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/doa-1949",
    title: "Con las horas contadas (D.O.A.)",
    originalTitle: "D.O.A.",
    year: 1949,
    durationMinutes: 83,
    rating: "7.2",
    type: "movie",
    genres: [
      { name: "Suspenso", slug: "suspenso" },
      { name: "Misterio", slug: "misterio" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Tras descubrir que ha sido envenenado con una toxina mortal sin antídoto, un hombre tiene pocas horas para encontrar a su propio asesino. Clásico noir restaurado en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/doa-4-k",
    backdrop: "https://archive.org/services/img/doa-4-k",
    streamUrl: "https://archive.org/download/doa-4-k/DOA4K.ia.mp4",
    widthPx: 3412,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/not-of-this-earth-1957",
    title: "No es de esta Tierra",
    originalTitle: "Not of This Earth",
    year: 1957,
    durationMinutes: 71,
    rating: "6.0",
    type: "movie",
    genres: [
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
      { name: "Terror", slug: "terror" },
    ],
    synopsis: "Un misterioso agente extraterrestre llega a la Tierra en busca de muestras sanguíneas para salvar a su planeta agonizante. Ciencia ficción clásica restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/notthisearth4k",
    backdrop: "https://archive.org/services/img/notthisearth4k",
    streamUrl: "https://archive.org/download/notthisearth4k/notthisearth4k.ia.mp4",
    widthPx: 3487,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/teenagers-from-outer-space-1959",
    title: "Adolescentes del espacio exterior",
    originalTitle: "Teenagers from Outer Space",
    year: 1959,
    durationMinutes: 85,
    rating: "4.6",
    type: "movie",
    genres: [
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
      { name: "Aventura", slug: "aventura" },
    ],
    synopsis: "Un joven extraterrestre se rebela contra su tripulación para evitar que utilicen la Tierra como criadero de monstruos gigantes. Clásico retro en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/teenagers-from-outer-4-k",
    backdrop: "https://archive.org/services/img/teenagers-from-outer-4-k",
    streamUrl: "https://archive.org/download/teenagers-from-outer-4-k/TeenagersFromOuter4K.ia.mp4",
    widthPx: 3415,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/apollo-11-launch-4k",
    title: "Lanzamiento del Apolo 11 (NASA 4K)",
    originalTitle: "Launch of Apollo 11",
    year: 1969,
    durationMinutes: 10,
    rating: "8.6",
    type: "movie",
    genres: [
      { name: "Documental", slug: "documental" },
      { name: "Historia", slug: "historia" },
      { name: "Ciencia", slug: "ciencia" },
    ],
    synopsis: "Material histórico de película de 70 mm del despegue del cohete Saturno V en la misión Apolo 11 restaurado en Ultra Alta Definición 4K (3840x2160) a 48 fps.",
    poster: "https://archive.org/services/img/apollo-11-4-k-48fps",
    backdrop: "https://archive.org/services/img/apollo-11-4-k-48fps",
    streamUrl: "https://archive.org/download/apollo-11-4-k-48fps/Apollo%2011%20-%204K%2048fps.mp4",
    widthPx: 3840,
    heightPx: 2160,
    language: "Inglés",
  },
  {
    slug: "uhd4k/earth-day-4k-nasa",
    title: "Día de la Tierra en 4K (NASA)",
    originalTitle: "Earth Day 4K Earth Views",
    year: 2021,
    durationMinutes: 10,
    rating: "8.5",
    type: "movie",
    genres: [
      { name: "Documental", slug: "documental" },
      { name: "Ciencia", slug: "ciencia" },
    ],
    synopsis: "Compilación oficial de la NASA con amaneceres orbitales, océanos, tormentas y cordilleras observadas en 4K UHD (3840x2160).",
    poster: "https://archive.org/services/img/EarthDay4KEarthViews",
    backdrop: "https://archive.org/services/img/EarthDay4KEarthViews",
    streamUrl: "https://archive.org/download/EarthDay4KEarthViews/Earth%20Day%204K%20Earth%20Views-V2.mp4",
    widthPx: 3840,
    heightPx: 2160,
    language: "Sin diálogos",
  },
  {
    slug: "uhd4k/how-we-are-going-to-the-moon-nasa-4k",
    title: "Cómo volveremos a la Luna (NASA 4K)",
    originalTitle: "How We Are Going to the Moon",
    year: 2019,
    durationMinutes: 6,
    rating: "8.2",
    type: "movie",
    genres: [
      { name: "Documental", slug: "documental" },
      { name: "Ciencia", slug: "ciencia" },
    ],
    synopsis: "Especial del programa Artemis de la NASA explicando la arquitectura espacial y la nueva exploración lunar en resolución 4K UHD (3840x2160).",
    poster: "https://archive.org/services/img/jsc2019m001216_How-We-Are-Going-to-the-Moon_4K",
    backdrop: "https://archive.org/services/img/jsc2019m001216_How-We-Are-Going-to-the-Moon_4K",
    streamUrl: "https://archive.org/download/jsc2019m001216_How-We-Are-Going-to-the-Moon_4K/jsc2019m001216_NASAD19-004_HowWeGo_D11C-4k.mp4",
    widthPx: 3840,
    heightPx: 2160,
    language: "Inglés",
  },
  {
    slug: "uhd4k/mr-magoo-frankenstein-1965",
    title: "Mr. Magoo: Doctor Frankenstein (4K)",
    originalTitle: "The Famous Adventures of Mr. Magoo",
    year: 1965,
    durationMinutes: 25,
    rating: "7.1",
    type: "movie",
    genres: [
      { name: "Animación", slug: "animacion" },
      { name: "Comedia", slug: "comedia" },
      { name: "Familiar", slug: "familiar" },
    ],
    synopsis: "Clásico especial animado de UPA donde el miope Mr. Magoo interpreta al Dr. Frankenstein, restaurado en 4K UHD (3840x2160).",
    poster: "https://archive.org/services/img/1965-the-famous-adventures-of-mr-magoo-mr-magoos-doctor-frankenstein-sd-4-k-ai-u",
    backdrop: "https://archive.org/services/img/1965-the-famous-adventures-of-mr-magoo-mr-magoos-doctor-frankenstein-sd-4-k-ai-u",
    streamUrl: "https://archive.org/download/1965-the-famous-adventures-of-mr-magoo-mr-magoos-doctor-frankenstein-sd-4-k-ai-u/1965%20-%20The%20Famous%20Adventures%20Of%20Mr%20Magoo%20-%20Mr%20Magoo's%20Doctor%20Frankenstein%20(SD%204K%20AI%20Upscale%203840x2160%2C%20S01E20).mp4",
    widthPx: 3840,
    heightPx: 2160,
    language: "Inglés",
  },
  {
    slug: "uhd4k/hunchback-of-notre-dame-1923",
    title: "El jorobado de Notre Dame (4K)",
    originalTitle: "The Hunchback of Notre Dame",
    year: 1923,
    durationMinutes: 101,
    rating: "7.2",
    type: "movie",
    genres: [
      { name: "Drama", slug: "drama" },
      { name: "Clásico", slug: "clasico" },
      { name: "Romance", slug: "romance" },
    ],
    synopsis: "Adaptación monumental de la novela de Victor Hugo protagonizada por Lon Chaney como Quasimodo en el París medieval, restaurada y colorizada en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/notre-4-k",
    backdrop: "https://archive.org/services/img/notre-4-k",
    streamUrl: "https://archive.org/download/notre-4-k/Notre4K.ia.mp4",
    widthPx: 3412,
    heightPx: 2560,
    language: "Cine mudo",
  },
  {
    slug: "uhd4k/faust-1926",
    title: "Fausto (4K)",
    originalTitle: "Faust",
    year: 1926,
    durationMinutes: 116,
    rating: "8.1",
    type: "movie",
    genres: [
      { name: "Fantasía", slug: "fantasia" },
      { name: "Drama", slug: "drama" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Obra maestra de F.W. Murnau sobre el pacto del alquimista Fausto con Mefistófeles para salvar a su pueblo de la peste, restaurada y colorizada en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/faust-4k",
    backdrop: "https://archive.org/services/img/faust-4k",
    streamUrl: "https://archive.org/download/faust-4k/Faust4k.ia.mp4",
    widthPx: 3840,
    heightPx: 2560,
    language: "Cine mudo",
  },
  {
    slug: "uhd4k/the-terror-1963",
    title: "El terror (4K)",
    originalTitle: "The Terror",
    year: 1963,
    durationMinutes: 79,
    rating: "5.2",
    type: "movie",
    genres: [
      { name: "Terror", slug: "terror" },
      { name: "Misterio", slug: "misterio" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Un joven oficial de Napoleón interpretado por Jack Nicholson persigue a una misteriosa mujer hasta el castillo maldito del barón Boris Karloff. Clásico de Roger Corman en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/the-terror-4-k",
    backdrop: "https://archive.org/services/img/the-terror-4-k",
    streamUrl: "https://archive.org/download/the-terror-4-k/TheTerror4K.ia.mp4",
    widthPx: 4551,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/angel-and-the-badman-1947",
    title: "El ángel y el pistolero (4K)",
    originalTitle: "Angel and the Badman",
    year: 1947,
    durationMinutes: 100,
    rating: "6.9",
    type: "movie",
    genres: [
      { name: "Western", slug: "western" },
      { name: "Drama", slug: "drama" },
      { name: "Romance", slug: "romance" },
    ],
    synopsis: "Un forajido herido interpretado por John Wayne es cuidado por una familia cuáquera y debe decidir entre su pasado violento y una nueva vida. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/badman-4-k",
    backdrop: "https://archive.org/services/img/badman-4-k",
    streamUrl: "https://archive.org/download/badman-4-k/Badman4K.ia.mp4",
    widthPx: 4549,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/captain-kidd-1945",
    title: "El capitán Kidd (4K)",
    originalTitle: "Captain Kidd",
    year: 1945,
    durationMinutes: 88,
    rating: "6.3",
    type: "movie",
    genres: [
      { name: "Aventura", slug: "aventura" },
      { name: "Acción", slug: "accion" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Aventuras en alta mar del infame pirata Capitán William Kidd, protagonizada por Charles Laughton en su búsqueda de tesoros y respeto real. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/kidd-4-k",
    backdrop: "https://archive.org/services/img/kidd-4-k",
    streamUrl: "https://archive.org/download/kidd-4-k/Kidd4K.ia.mp4",
    widthPx: 3341,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/march-of-the-wooden-soldiers-1934",
    title: "La marcha de los soldados de madera (4K)",
    originalTitle: "March of the Wooden Soldiers",
    year: 1934,
    durationMinutes: 74,
    rating: "7.2",
    type: "movie",
    genres: [
      { name: "Comedia", slug: "comedia" },
      { name: "Fantasía", slug: "fantasia" },
      { name: "Familiar", slug: "familiar" },
    ],
    synopsis: "El Gordo y el Flaco (Laurel y Hardy) defienden el reino mágico de Toyland contra el malvado Barnaby con un ejército de soldados de madera gigantes. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/march-of-the-wooden-soldier-4-k",
    backdrop: "https://archive.org/services/img/march-of-the-wooden-soldier-4-k",
    streamUrl: "https://archive.org/download/march-of-the-wooden-soldier-4-k/MarchOfTheWoodenSoldier4K.ia.mp4",
    widthPx: 3413,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/topper-returns-1941",
    title: "El regreso de Topper (4K)",
    originalTitle: "Topper Returns",
    year: 1941,
    durationMinutes: 88,
    rating: "6.8",
    type: "movie",
    genres: [
      { name: "Comedia", slug: "comedia" },
      { name: "Misterio", slug: "misterio" },
      { name: "Fantasía", slug: "fantasia" },
    ],
    synopsis: "El espíritu bromista de una joven asesinada pide ayuda al señor Topper para resolver el misterio de su propia muerte en una mansión llena de pasadizos secretos. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/topper-returns-4-k",
    backdrop: "https://archive.org/services/img/topper-returns-4-k",
    streamUrl: "https://archive.org/download/topper-returns-4-k/TopperReturns4K.ia.mp4",
    widthPx: 3415,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/the-painted-hills-1951",
    title: "Las colinas pintadas (4K)",
    originalTitle: "The Painted Hills",
    year: 1951,
    durationMinutes: 68,
    rating: "6.2",
    type: "movie",
    genres: [
      { name: "Aventura", slug: "aventura" },
      { name: "Familiar", slug: "familiar" },
      { name: "Western", slug: "western" },
    ],
    synopsis: "Tras descubrir oro en las montañas de California, un fiel collie (Lassie) busca justicia frente a la traición que golpea a su dueño. Clásico familiar restaurado en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/the-painted-hills-4-k",
    backdrop: "https://archive.org/services/img/the-painted-hills-4-k",
    streamUrl: "https://archive.org/download/the-painted-hills-4-k/ThePaintedHills4K.ia.mp4",
    widthPx: 3840,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/the-merry-widow-1934",
    title: "La viuda alegre (4K)",
    originalTitle: "The Merry Widow",
    year: 1934,
    durationMinutes: 137,
    rating: "7.5",
    type: "movie",
    genres: [
      { name: "Comedia", slug: "comedia" },
      { name: "Romance", slug: "romance" },
      { name: "Musical", slug: "musical" },
    ],
    synopsis: "Comedia romántica clásica dirigida por Ernst Lubitsch sobre intrigas palaciegas en París para enamorar a la heredera más rica de Marshovia. Restaurada en 4K UHD 60 fps.",
    poster: "https://archive.org/services/img/merrywidow4k",
    backdrop: "https://archive.org/services/img/merrywidow4k",
    streamUrl: "https://archive.org/download/merrywidow4k/merrywidow4k.ia.mp4",
    widthPx: 3412,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/check-and-double-check-1930",
    title: "Check and Double Check (4K)",
    originalTitle: "Check and Double Check",
    year: 1930,
    durationMinutes: 77,
    rating: "5.8",
    type: "movie",
    genres: [
      { name: "Comedia", slug: "comedia" },
      { name: "Clásico", slug: "clasico" },
    ],
    synopsis: "Comedia clásica de 1930 ambientada en Harlem con la música original de la orquesta de Duke Ellington, restaurada y colorizada en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/check-and-double-check-4-k",
    backdrop: "https://archive.org/services/img/check-and-double-check-4-k",
    streamUrl: "https://archive.org/download/check-and-double-check-4-k/CheckAndDoubleCheck4K.ia.mp4",
    widthPx: 4551,
    heightPx: 2560,
    language: "Inglés",
  },
  {
    slug: "uhd4k/reefer-madness-1936",
    title: "Reefer Madness (4K)",
    originalTitle: "Reefer Madness",
    year: 1936,
    durationMinutes: 62,
    rating: "3.9",
    type: "movie",
    genres: [
      { name: "Drama", slug: "drama" },
      { name: "Clásico", slug: "clasico" },
      { name: "Culto", slug: "culto" },
    ],
    synopsis: "Famosa película de culto estadounidense de los años 30 preservada en dominio público, restaurada y colorizada en 4K UHD a 60 fps.",
    poster: "https://archive.org/services/img/reefer-madness-4-k",
    backdrop: "https://archive.org/services/img/reefer-madness-4-k",
    streamUrl: "https://archive.org/download/reefer-madness-4-k/ReeferMadness4K.ia.mp4",
    widthPx: 3415,
    heightPx: 2560,
    language: "Inglés",
  },
];

const curatedBySlug = new Map(CURATED_UHD_4K_CATALOG.map((item) => [item.slug, item]));
const dynamicRegistry = new Map();

function loadDynamicRegistry() {
  try {
    if (!fs.existsSync(CACHE_FILE)) return;
    const raw = JSON.parse(fs.readFileSync(CACHE_FILE, "utf8"));
    if (!Array.isArray(raw)) return;
    for (const entry of raw) {
      if (!entry?.slug || !isVerified4kResolution(entry.widthPx, entry.heightPx)) continue;
      const key = `${entry.provider || ""}:${entry.type || "movie"}:${entry.slug}`;
      dynamicRegistry.set(key, entry);
    }
  } catch {
    // Nunca fallar al arranque por caché corrupto
  }
}

function persistDynamicRegistry() {
  try {
    fs.mkdirSync(path.dirname(CACHE_FILE), { recursive: true });
    fs.writeFileSync(CACHE_FILE, JSON.stringify([...dynamicRegistry.values()], null, 2), "utf8");
  } catch {
    // Ignorar errores de disco en entornos de solo lectura
  }
}

function isVerified4kResolution(_widthPx, heightPx) {
  return Number(heightPx || 0) >= 2160;
}

function recordVerified4k(entry) {
  if (!entry?.slug || !isVerified4kResolution(entry.widthPx, entry.heightPx)) return false;
  const key = `${entry.provider || "poseidon"}:${entry.type || "movie"}:${entry.slug}`;
  if (dynamicRegistry.size >= MAX_DYNAMIC_ENTRIES && !dynamicRegistry.has(key)) {
    dynamicRegistry.delete(dynamicRegistry.keys().next().value);
  }
  dynamicRegistry.set(key, {
    id: entry.id || entry.slug,
    slug: entry.slug,
    title: entry.title || entry.slug,
    poster: entry.poster || null,
    backdrop: entry.backdrop || null,
    year: entry.year || null,
    rating: entry.rating || null,
    type: entry.type || "movie",
    provider: entry.provider || "poseidon",
    widthPx: Number(entry.widthPx || 0),
    heightPx: Number(entry.heightPx || 0),
  });
  persistDynamicRegistry();
  return true;
}

function normalizeSlug(raw) {
  const clean = String(raw || "").replace(/^\/+|\/+$/g, "");
  if (curatedBySlug.has(clean)) return clean;
  if (curatedBySlug.has(`uhd4k/${clean}`)) return `uhd4k/${clean}`;
  return clean;
}

function getCatalog() {
  const items = [];
  const seen = new Set();

  // 1. Títulos 4K verificados dinámicamente desde cualquier proveedor del catálogo general
  for (const entry of dynamicRegistry.values()) {
    if (!entry?.slug || !isVerified4kResolution(entry.widthPx, entry.heightPx)) continue;
    const key = `${entry.provider || ""}:${entry.type || "movie"}:${entry.slug}`;
    if (seen.has(key)) continue;
    seen.add(key);
    items.push({
      id: entry.id || entry.slug,
      slug: entry.slug,
      title: entry.title,
      poster: entry.poster || null,
      backdrop: entry.backdrop || null,
      year: entry.year || null,
      rating: entry.rating || null,
      type: entry.type || "movie",
      provider: entry.provider || "poseidon",
      quality: "4K UHD",
      verifiedWidthPx: entry.widthPx || 0,
      verifiedHeightPx: entry.heightPx || 2160,
    });
  }

  // 2. Catálogo 4K UHD verificado con streams MP4 nativos de 2160p/3840p reales
  for (const item of CURATED_UHD_4K_CATALOG) {
    const key = `uhd4k:${item.type}:${item.slug}`;
    if (seen.has(key)) continue;
    seen.add(key);
    items.push({
      id: item.slug,
      slug: item.slug,
      title: item.title,
      poster: item.poster,
      backdrop: item.backdrop,
      year: item.year,
      rating: item.rating,
      type: item.type,
      provider: "uhd4k",
      quality: "4K UHD",
      verifiedWidthPx: item.widthPx,
      verifiedHeightPx: item.heightPx,
    });
  }

  return items;
}

function getContentInfo(slug) {
  const item = curatedBySlug.get(normalizeSlug(slug));
  if (!item) return null;
  return {
    id: item.slug,
    slug: item.slug,
    title: item.title,
    originalTitle: item.originalTitle || item.title,
    poster: item.poster,
    backdrop: item.backdrop,
    synopsis: item.synopsis,
    overview: item.synopsis,
    year: item.year,
    rating: item.rating,
    durationMinutes: item.durationMinutes,
    genres: item.genres,
    type: item.type,
    provider: "uhd4k",
    servers: getDirectServers(item.slug),
  };
}

function getDirectServers(slug) {
  const item = curatedBySlug.get(normalizeSlug(slug));
  if (!item) return [];
  const urls = [item.streamUrl, item.fallbackStreamUrl].filter(Boolean);
  return urls.map((url, idx) => ({
    name: idx === 0 ? "HAVEN 4K UHD" : "HAVEN 4K UHD · Espejo",
    language: item.language || "Original",
    quality: `${Math.max(2160, item.heightPx || 2160)}p`,
    embedUrl: url,
    directUrl: url,
    verifiedWidthPx: item.widthPx,
    verifiedHeightPx: item.heightPx,
    headers: {},
  }));
}

function searchContent(query) {
  const norm = String(query || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").trim();
  if (!norm) return [];
  return getCatalog().filter((item) => {
    const title = String(item.title || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
    return title.includes(norm);
  });
}

loadDynamicRegistry();

module.exports = {
  CURATED_UHD_4K_CATALOG,
  isVerified4kResolution,
  recordVerified4k,
  getCatalog,
  getContentInfo,
  getDirectServers,
  searchContent,
};
