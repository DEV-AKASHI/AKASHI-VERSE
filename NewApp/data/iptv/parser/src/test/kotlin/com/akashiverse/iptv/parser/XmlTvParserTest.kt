package com.akashiverse.iptv.parser

import com.akashiverse.core.model.ProgramGuideState
import org.junit.Assert.*
import org.junit.Test

class XmlTvParserTest {
    private val now = XmlTvParser.timestamp("20261217123000 -0600")!!
    private val xml = """<tv><programme channel="channel.mx" start="20261217120000 -0600" stop="20261217130000 -0600"><title>Noticias &amp; más</title></programme><programme channel="channel.mx" start="20261217130000 -0600" stop="20261217140000 -0600"><title>Cine</title></programme></tv>"""
    @Test fun timezoneAndExactChannelIdentityDetermineNowAndNext() {
        val programs = XmlTvParser().parse(xml.byteInputStream(), now)
        val guide = ProgramGuideState(channels = programs.groupBy { it.channelId })
        assertEquals("Noticias & más", guide.schedule("channel.mx", now)?.current?.title)
        assertEquals("Cine", guide.schedule("channel.mx", now)?.next?.title)
        assertNull(guide.schedule("Channel", now))
        assertNull(guide.schedule("channel.mx", now + 24 * 60 * 60_000L))
    }
    @Test fun boundaryMovesToNextProgramAndInvalidDatesAreRejected() {
        val programs = XmlTvParser().parse(xml.byteInputStream(), now)
        val guide = ProgramGuideState(channels = programs.groupBy { it.channelId })
        assertEquals("Cine", guide.schedule("channel.mx", programs[0].endsAtMs)?.current?.title)
        assertNull(XmlTvParser.timestamp("20261217120000"))
        assertNull(XmlTvParser.timestamp("bad"))
    }
    @Test fun entitiesAndOversizedInputAreRejected() {
        assertThrows(Exception::class.java) { XmlTvParser().parse("<!DOCTYPE tv [<!ENTITY x 'bad'>]><tv/>".byteInputStream(), now) }
        assertThrows(Exception::class.java) { XmlTvParser(maxBytes = 20).parse(xml.byteInputStream(), now) }
        assertThrows(Exception::class.java) { XmlTvParser(maxPrograms = 1).parse(xml.byteInputStream(), now) }
    }
}
