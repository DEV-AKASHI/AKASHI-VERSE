package com.akashiverse.providers.explore

import com.akashiverse.core.model.StreamFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreHtmlParserTest {

    @Test
    fun `parseListing extrae tarjetas validas con thumb-block`() {
        val html = """
            <div class="mozaique cust-nb-cols">
              <div data-id="92599102" data-eid="olufkkec8ed" class="frame-block thumb-block">
                <div class="thumb-inside">
                  <div class="thumb">
                    <a href="/video.olufkkec8ed/59158966/0/sample_video">
                      <img src="blank.gif" data-src="https://img-cdn.example/thumb.jpg" />
                    </a>
                  </div>
                </div>
                <div class="thumb-under">
                  <p class="title">
                    <a href="/video.olufkkec8ed/59158966/0/sample_video" title="Sample &amp; Title">
                      Sample &amp; Title <span class="duration">11 min</span>
                    </a>
                  </p>
                </div>
              </div>
            </div>
        """.trimIndent()

        val items = ExploreHtmlParser.parseListing(html)
        assertEquals(1, items.size)
        assertEquals("Sample & Title", items[0].title)
        assertEquals("https://img-cdn.example/thumb.jpg", items[0].posterUrl)
        assertEquals("11 min", items[0].overview)
        assertTrue(ExploreIds.isExploreId(items[0].id))
        assertEquals(
            "video.olufkkec8ed/59158966/0/sample_video",
            ExploreIds.decodePath(items[0].id),
        )
    }

    @Test
    fun `parseListing usa fallback data-lazy-src y src ignorando placeholders`() {
        val html = """
            <div class="thumb-block">
              <a href="/video.a1/1/0/lazy_thumb">
                <img src="data:image/gif;base64,R0lGODlhAQABAIAAAP" data-lazy-src="https://img-cdn.example/lazy.jpg" />
              </a>
              <p class="title"><a href="/video.a1/1/0/lazy_thumb" title="Lazy">Lazy</a></p>
            </div>
            <div class="thumb-block">
              <a href="/video.b2/2/0/direct_src">
                <img src="https://img-cdn.example/direct.jpg" />
              </a>
              <p class="title"><a href="/video.b2/2/0/direct_src" title="Direct">Direct</a></p>
            </div>
            <div class="thumb-block">
              <a href="/video.c3/3/0/blank_placeholder">
                <img src="https://img-cdn.example/blank.gif" />
              </a>
              <p class="title"><a href="/video.c3/3/0/blank_placeholder" title="Blank">Blank</a></p>
            </div>
        """.trimIndent()

        val items = ExploreHtmlParser.parseListing(html)
        assertEquals(3, items.size)
        assertEquals("https://img-cdn.example/lazy.jpg", items[0].posterUrl)
        assertEquals("https://img-cdn.example/direct.jpg", items[1].posterUrl)
        assertNull(items[2].posterUrl)
    }

    @Test
    fun `parseStreams extrae HLS y MP4 directos con headers nativos`() {
        val html = """
            <script>
              html5player.setVideoTitle('Demo Video');
              html5player.setThumbUrl('https://img-cdn.example/poster.jpg');
              html5player.setVideoHLS('https://hls-cdn.example/hls.m3u8');
              html5player.setVideoUrlHigh('https://mp4-cdn.example/high.mp4?secure=abc');
              html5player.setVideoUrlLow('https://mp4-cdn.example/low.mp4?secure=abc');
            </script>
        """.trimIndent()

        val referer = "https://www.xvideos.com/video.123/demo"
        val streams = ExploreHtmlParser.parseStreams(html, refererUrl = referer)
        assertEquals(3, streams.size)
        assertEquals(StreamFormat.HLS, streams[0].format)
        assertEquals("Auto (HLS)", streams[0].quality)
        assertEquals("https://hls-cdn.example/hls.m3u8", streams[0].url)
        assertEquals(referer, streams[0].headers["Referer"])
        assertEquals(ExploreProvider.USER_AGENT, streams[0].headers["User-Agent"])

        assertEquals(StreamFormat.MP4, streams[1].format)
        assertEquals("Alta (MP4)", streams[1].quality)
        assertEquals("https://mp4-cdn.example/high.mp4?secure=abc", streams[1].url)
        assertEquals(referer, streams[1].headers["Referer"])

        assertEquals("Baja (MP4)", streams[2].quality)
        assertEquals("https://mp4-cdn.example/low.mp4?secure=abc", streams[2].url)
    }

    @Test
    fun `parseStreams desescapa URLs JSON en helpers JS`() {
        val html = """
            <script>
              html5player.setVideoHLS('https:\/\/hls-cdn.example\/path\/master.m3u8?a=1');
              html5player.setVideoUrlHigh('https:\u002F\u002Fmp4-cdn.example\u002Fhigh.mp4');
              html5player.setVideoUrlLow('https:\/\/mp4-cdn.example\u002flow.mp4');
            </script>
        """.trimIndent()

        val streams = ExploreHtmlParser.parseStreams(html)
        assertEquals(3, streams.size)
        assertEquals("https://hls-cdn.example/path/master.m3u8?a=1", streams[0].url)
        assertEquals("https://mp4-cdn.example/high.mp4", streams[1].url)
        assertEquals("https://mp4-cdn.example/low.mp4", streams[2].url)
    }

    @Test
    fun `parseStreams usa fallback source y regex directa m3u8 cuando faltan helpers JS`() {
        val sourceHtml = """
            <video controls>
              <source src="https://cdn.example/video_high.mp4?token=1" type="video/mp4" />
              <source src="https://cdn.example/master.m3u8?token=1" type="application/x-mpegURL" />
            </video>
        """.trimIndent()

        val fromSource = ExploreHtmlParser.parseStreams(sourceHtml)
        assertEquals(2, fromSource.size)
        assertEquals(StreamFormat.HLS, fromSource[0].format)
        assertEquals("Auto (HLS)", fromSource[0].quality)
        assertEquals("https://cdn.example/master.m3u8?token=1", fromSource[0].url)
        assertEquals(StreamFormat.MP4, fromSource[1].format)
        assertEquals("Alta (MP4)", fromSource[1].quality)
        assertEquals("https://cdn.example/video_high.mp4?token=1", fromSource[1].url)

        val rawM3u8Html = """
            <script>
              window.__INITIAL_STREAM__ = {"hls":"https:\/\/edge.example\/live\/playlist.m3u8?exp=999"};
            </script>
        """.trimIndent()

        val fromDirect = ExploreHtmlParser.parseStreams(rawM3u8Html)
        assertEquals(1, fromDirect.size)
        assertEquals(StreamFormat.HLS, fromDirect[0].format)
        assertEquals("https://edge.example/live/playlist.m3u8?exp=999", fromDirect[0].url)
    }

    @Test
    fun `parseStreams deduplica URLs manteniendo prioridad HLS luego MP4 Alta y MP4 Baja`() {
        val html = """
            <script>
              html5player.setVideoHLS('https://cdn.example/shared.m3u8');
              html5player.setVideoUrlHigh('https://cdn.example/shared.m3u8');
              html5player.setVideoUrlLow('https://cdn.example/shared.m3u8');
            </script>
        """.trimIndent()

        val streams = ExploreHtmlParser.parseStreams(html)
        assertEquals(1, streams.size)
        assertEquals("Auto (HLS)", streams[0].quality)
        assertEquals(StreamFormat.HLS, streams[0].format)
    }

    @Test
    fun `ExploreIds codifica y decodifica fuentes XVideos, XNXX y Eporner`() {
        val xvId = ExploreIds.encode("/video.abc123/demo")
        assertEquals("video.abc123/demo", ExploreIds.decodePath(xvId))
        assertEquals(ExploreSource.XVIDEOS, ExploreIds.decode(xvId)?.source)

        val xnId = ExploreIds.encode("/video-99xyz/demo_xnxx", ExploreSource.XNXX)
        assertEquals(ExploreSource.XNXX, ExploreIds.decode(xnId)?.source)
        assertEquals("video-99xyz/demo_xnxx", ExploreIds.decodePath(xnId))

        val epId = ExploreIds.encode("MLzSE1mYmkS|https://www.eporner.com/video-MLzSE1mYmkS/demo/", ExploreSource.EPORNER)
        assertEquals(ExploreSource.EPORNER, ExploreIds.decode(epId)?.source)
        assertEquals("MLzSE1mYmkS|https://www.eporner.com/video-MLzSE1mYmkS/demo/", ExploreIds.decodePath(epId))
    }

    @Test
    fun `parseRelatedFromHtml extrae videos relacionados con entidades en espanol`() {
        val html = """
            <script>
              var video_related = [
                {"u":"/video.olk123/demo_uno","i":"https://img.example/1.jpg","tf":"&iexcl;Qu&eacute; escena con espa&ntilde;ola!","d":"13 min","r":"98%"},
                {"u":"/video.olk456/demo_dos","il":"https://img.example/2.jpg","t":"Segundo titulo","d":"8 min","r":"91%"}
              ];
            </script>
        """.trimIndent()

        val items = ExploreHtmlParser.parseRelatedFromHtml(html, ExploreSource.XVIDEOS)
        assertEquals(2, items.size)
        assertEquals("¡Qué escena con española!", items[0].title)
        assertEquals("13 min", items[0].overview)
        assertEquals(9.8, items[0].rating ?: 0.0, 0.01)
        assertEquals("explore_xv", items[0].providerId)
    }

    @Test
    fun `parseListing soporta tarjetas XNXX con enlace video- y rating`() {
        val html = """
            <div class="thumb-block video">
              <div class="thumb">
                <a class="thumb-link" href="/video-1ivs5yd9/demo_xnxx">
                  <img src="https://assets.example/blank.gif" data-src="https://img.example/xn.jpg" alt="Demo XNXX" />
                </a>
              </div>
              <div class="thumb-under">
                <a class="title" href="/video-1ivs5yd9/demo_xnxx" title="Demo &amp; XNXX">Demo &amp; XNXX</a>
                <div class="metadata"><span class="left">10min 1080p</span><span class="right">99%</span></div>
              </div>
            </div>
        """.trimIndent()

        val items = ExploreHtmlParser.parseListing(html, ExploreSource.XNXX)
        assertEquals(1, items.size)
        assertEquals("Demo & XNXX", items[0].title)
        assertEquals("https://img.example/xn.jpg", items[0].posterUrl)
        assertEquals("10min", items[0].overview)
        assertEquals(9.9, items[0].rating ?: 0.0, 0.01)
        assertEquals("explore_xn", items[0].providerId)
    }

    @Test
    fun `parseEpornerJson y parseEpornerStreams priorizan H264 sobre AV1`() {
        val listingJson = """
            {
              "videos": [
                {
                  "id": "MLzSE1mYmkS",
                  "title": "Demo Eporner HD",
                  "keywords": "Latina, Amateur, HD",
                  "rate": "4.5",
                  "url": "https://www.eporner.com/video-MLzSE1mYmkS/demo/",
                  "added": "2026-11-09 09:38:14",
                  "length_min": "12:50",
                  "default_thumb": {"src": "https://static.eporner.com/thumb.jpg"}
                }
              ]
            }
        """.trimIndent()

        val listed = ExploreHtmlParser.parseEpornerListingJson(listingJson)
        assertEquals(1, listed.size)
        assertEquals("Demo Eporner HD", listed[0].title)
        assertEquals("12:50", listed[0].overview)
        assertEquals(9.0, listed[0].rating ?: 0.0, 0.01)
        assertEquals("explore_ep", listed[0].providerId)

        val detailJson = """
            {
              "id": "MLzSE1mYmkS",
              "title": "Demo Eporner HD",
              "keywords": "Latina, Amateur, POV",
              "rate": "4.5",
              "length_min": "12:50",
              "default_thumb": {"src": "https://static.eporner.com/thumb.jpg"}
            }
        """.trimIndent()
        val detail = ExploreHtmlParser.parseEpornerDetailJson(listed[0].id, detailJson)!!
        assertEquals(listOf("Latina", "Amateur", "POV"), detail.genres)

        val htmlStreams = """
            <a href="/dload/MLzSE1mYmkS/1080/vid-1080p-av1.mp4">Download MP4 (1080p, AV1)</a>
            <a href="/dload/MLzSE1mYmkS/720/vid-720p.mp4">MP4 (720p, h264)</a>
            <a href="/dload/MLzSE1mYmkS/1080/vid-1080p.mp4">MP4 (1080p, h264)</a>
        """.trimIndent()
        val streams = ExploreHtmlParser.parseEpornerStreams(htmlStreams, refererUrl = "https://www.eporner.com/video-MLzSE1mYmkS/demo/")
        assertEquals(3, streams.size)
        assertEquals("1080p (MP4)", streams[0].quality)
        assertEquals("https://www.eporner.com/dload/MLzSE1mYmkS/1080/vid-1080p.mp4", streams[0].url)
        assertEquals("720p (MP4)", streams[1].quality)
        assertEquals("1080p AV1 (MP4)", streams[2].quality)
    }

    @Test
    fun `parsePornhubListing, detalle y streams priorizan maxima calidad y extraen mediabook`() {
        val listingHtml = """
            <li class="pcVideoListItem js-pop" data-video-vkey="6af553dea232d">
              <a href="/view_video.php?viewkey=6af553dea232d" title="Video Demo HD">
                <img data-image="https://pix.phncdn.com/thumb.jpg"
                     data-mediabook="https://ew.phncdn.com/preview.webm" />
              </a>
              <var class="duration">14:20</var>
              <div class="value">94%</div>
            </li>
        """.trimIndent()

        val items = ExploreHtmlParser.parsePornhubListing(listingHtml)
        assertEquals(1, items.size)
        assertEquals("Video Demo HD", items[0].title)
        assertEquals("explore_ph", items[0].providerId)
        assertEquals("https://pix.phncdn.com/thumb.jpg", items[0].posterUrl)
        assertEquals("https://ew.phncdn.com/preview.webm", items[0].previewUrl)
        assertEquals("14:20", items[0].overview)
        assertEquals(9.4, items[0].rating ?: 0.0, 0.01)

        val detailHtml = """
            <script>
              var flashvars_12345 = {
                "video_title": "Video Demo HD",
                "image_url": "https://pix.phncdn.com/hd.jpg",
                "video_duration": 860,
                "mediaDefinitions": [
                  {"format":"hls","quality":"480","videoUrl":"https:\/\/ev-h.phncdn.com\/480P_master.m3u8"},
                  {"format":"hls","quality":"1080","videoUrl":"https:\/\/ev-h.phncdn.com\/1080P_master.m3u8"},
                  {"format":"hls","quality":"720","videoUrl":"https:\/\/ev-h.phncdn.com\/720P_master.m3u8"},
                  {"format":"mp4","quality":[],"remote":true,"videoUrl":"https:\/\/es.pornhub.com\/video\/get_media?s=abc"}
                ]
              };
            </script>
            <a href="/video?c=10">Latinas</a>
            <a href="/video?c=20">POV</a>
        """.trimIndent()

        val detail = ExploreHtmlParser.parsePornhubDetail(items[0].id, detailHtml)
        assertEquals("Video Demo HD", detail.title)
        assertEquals(listOf("Latinas", "POV"), detail.genres)
        assertEquals("https://ev-h.phncdn.com/1080P_master.m3u8", detail.trailerUrl)

        val streams = ExploreHtmlParser.parsePornhubStreams(detailHtml)
        assertEquals(3, streams.size)
        assertEquals("1080p (HLS)", streams[0].quality)
        assertEquals("720p (HLS)", streams[1].quality)
        assertEquals("480p (HLS)", streams[2].quality)
        assertEquals(listOf("https://es.pornhub.com/video/get_media?s=abc"), ExploreHtmlParser.parsePornhubGetMediaUrls(detailHtml))
    }

    @Test
    fun `parseJavEsListingJson, detalle y streams extraen HLS nativo desde javenspanish`() {
        val wpJson = """
            [
              {
                "id": 9280,
                "date": "2026-10-23T15:20:06",
                "link": "https://javenspanish.com/midv-266-demo/",
                "title": { "rendered": "MIDV-266 Demo Subtitulado &#8211; Reina Miyashita" },
                "_embedded": {
                  "wp:featuredmedia": [
                    { "source_url": "https://javenspanish.com/wp-content/uploads/midv-266.webp" }
                  ],
                  "wp:term": [
                    [ { "name": "Infidelidad" } ],
                    [ { "name": "Reina Miyashita" } ]
                  ]
                }
              }
            ]
        """.trimIndent()

        val items = ExploreHtmlParser.parseJavEsListingJson(wpJson)
        assertEquals(1, items.size)
        assertEquals("explore_je", items[0].providerId)
        assertEquals("MIDV-266 Demo Subtitulado – Reina Miyashita", items[0].title)
        assertEquals("https://javenspanish.com/wp-content/uploads/midv-266.webp", items[0].posterUrl)
        assertEquals("https://javenspanish.com/midv-266-demo/", ExploreIds.decode(items[0].id)?.payload)
        assertEquals(ExploreSource.JAV_ES, ExploreIds.decode(items[0].id)?.source)

        val detailHtml = """
            <html>
              <head>
                <meta property="og:title" content="MIDV-266 Demo Subtitulado - JAV en Spanish" />
                <meta property="og:image" content="https://javenspanish.com/wp-content/uploads/midv-266.webp" />
              </head>
              <body>
                <iframe src="https://jav.stream-delivery.net/player.html?src=https://jav.stream-delivery.net/MIDV-266/master.m3u8&#038;poster=https://javenspanish.com/p.webp"></iframe>
                <a rel="category tag" href="/cat">Infidelidad</a>
                <a rel="tag" href="/tag">Reina Miyashita</a>
              </body>
            </html>
        """.trimIndent()

        val detail = ExploreHtmlParser.parseJavEsDetail(items[0].id, detailHtml, "https://javenspanish.com/midv-266-demo/")
        assertEquals("MIDV-266 Demo Subtitulado", detail.title)
        assertEquals("https://jav.stream-delivery.net/MIDV-266/master.m3u8", detail.trailerUrl)
        assertEquals(listOf("Infidelidad"), detail.genres)
        assertEquals(listOf("Reina Miyashita"), detail.cast)

        val streams = ExploreHtmlParser.parseJavEsStreams(detailHtml, "https://javenspanish.com/midv-266-demo/")
        assertEquals(1, streams.size)
        assertEquals(StreamFormat.HLS, streams[0].format)
        assertEquals("https://jav.stream-delivery.net/MIDV-266/master.m3u8", streams[0].url)
    }
}
