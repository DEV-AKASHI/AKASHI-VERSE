package com.akashiverse.iptv.parser

import com.akashiverse.core.model.GuideProgram
import java.io.FilterInputStream
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2

/** Bounded XMLTV reader. Channel IDs are exact; names never infer a program match. */
class XmlTvParser(private val maxBytes: Long = 8L * 1024 * 1024, private val maxPrograms: Int = 50_000) {
    fun parse(input: InputStream, nowMs: Long): List<GuideProgram> {
        val result = ArrayList<GuideProgram>()
        var count = 0
        var channel: String? = null
        var starts: Long? = null
        var ends: Long? = null
        var title = StringBuilder()
        var readingTitle = false
        var hasTitle = false
        val handler = object : DefaultHandler2() {
            override fun startDTD(name: String?, publicId: String?, systemId: String?) { throw SAXException("DTD no admitido") }
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource { throw SAXException("Entidades no admitidas") }
            override fun startElement(uri: String?, localName: String?, qName: String, a: Attributes) {
                when (qName) {
                    "programme" -> {
                        if (++count > maxPrograms) throw SAXException("Guía demasiado extensa")
                        channel = a.getValue("channel")?.takeIf { it.length <= 256 }
                        starts = timestamp(a.getValue("start")); ends = timestamp(a.getValue("stop"))
                        title = StringBuilder(); hasTitle = false
                    }
                    "title" -> readingTitle = channel != null && !hasTitle
                }
            }
            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (readingTitle && title.length < 300) title.append(ch, start, minOf(length, 300 - title.length))
            }
            override fun endElement(uri: String?, localName: String?, qName: String) {
                if (qName == "title" && readingTitle) { readingTitle = false; hasTitle = true }
                if (qName == "programme") {
                    val id = channel; val from = starts; val until = ends; val name = title.toString().trim()
                    if (!id.isNullOrBlank() && from != null && until != null && until > from && name.isNotBlank() &&
                        until > nowMs - 24 * 60 * 60_000L && from < nowMs + 48 * 60 * 60_000L) {
                        result += GuideProgram(id, name, from, until)
                    }
                    channel = null; readingTitle = false
                }
            }
        }
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = false }
        val reader = factory.newSAXParser().xmlReader
        reader.setFeature("http://xml.org/sax/features/external-general-entities", false)
        reader.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        reader.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
        reader.contentHandler = handler; reader.entityResolver = handler; reader.errorHandler = handler
        val bounded = object : FilterInputStream(input) {
            var bytes = 0L
            fun record(n: Int): Int { if (n > 0 && (bytes + n).also { bytes = it } > maxBytes) throw SAXException("Guía demasiado grande"); return n }
            override fun read(): Int { val value = `in`.read(); if (value != -1) record(1); return value }
            override fun read(b: ByteArray, off: Int, len: Int): Int = record(`in`.read(b, off, len))
        }
        reader.parse(InputSource(bounded))
        return result.distinctBy { Triple(it.channelId, it.startsAtMs, it.endsAtMs) }.sortedBy { it.startsAtMs }
    }

    companion object {
        private val format = DateTimeFormatter.ofPattern("uuuuMMddHHmmss").withResolverStyle(ResolverStyle.STRICT)
        fun timestamp(raw: String?): Long? = runCatching {
            val parts = raw?.trim()?.split(Regex("\\s+")) ?: return null
            if (parts.size != 2 || parts[0].length != 14 || !Regex("[+-][0-9]{4}|Z").matches(parts[1])) return null
            LocalDateTime.parse(parts[0], format).toInstant(ZoneOffset.of(parts[1])).toEpochMilli()
        }.getOrNull()
    }
}
