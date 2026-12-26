package com.aurora.music.ui

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/** DLNA/UPnP: o que a maioria das TV boxes e smart TVs sem Chromecast entende. */
object Dlna {
    class Aparelho(val nome: String, val controle: String, val som: String? = null)

    private const val SERVICO = "urn:schemas-upnp-org:service:AVTransport:1"

    /** Procura por uns 4 s. Chamar fora da thread principal. */
    fun procurar(): List<Aparelho> {
        val locais = LinkedHashSet<String>()
        runCatching {
            DatagramSocket().use { s ->
                s.soTimeout = 1_000
                val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $SERVICO\r\n\r\n".toByteArray()
                val destino = InetAddress.getByName("239.255.255.250")
                repeat(2) { s.send(DatagramPacket(msg, msg.size, destino, 1900)) }
                // alguns receptores (ex.: eHomeMediaCenter antigos) só respondem à busca por "MediaRenderer"
                val outra = String(msg).replace(SERVICO, "urn:schemas-upnp-org:device:MediaRenderer:1").toByteArray()
                s.send(DatagramPacket(outra, outra.size, destino, 1900))
                val fim = System.currentTimeMillis() + 4_000
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < fim) {
                    val p = DatagramPacket(buf, buf.size)
                    if (runCatching { s.receive(p) }.isFailure) continue
                    String(p.data, 0, p.length).lines().firstOrNull { it.startsWith("location:", ignoreCase = true) }
                        ?.let { locais.add(it.substringAfter(':').trim()) }
                }
            }
        }
        return locais.mapNotNull { ler(it) }.distinctBy { it.controle }
    }

    private fun tag(xml: String, nome: String) = Regex("<$nome>(.*?)</$nome>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim()

    private fun ler(local: String): Aparelho? = runCatching {
        val c = URL(local).openConnection() as HttpURLConnection
        c.connectTimeout = 3_000
        c.readTimeout = 3_000
        val xml = try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
        val servico = xml.split("</service>").first { SERVICO in it }
        val som = xml.split("</service>").firstOrNull { "service:RenderingControl:1" in it }?.let { tag(it, "controlURL") }
        Aparelho(tag(xml, "friendlyName") ?: "TV", URL(URL(local), tag(servico, "controlURL")!!).toString(), som?.let { URL(URL(local), it).toString() })
    }.getOrNull()

    private fun escapar(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun acao(a: Aparelho, nome: String, args: String, servico: String = SERVICO): Boolean = runCatching {
        val corpo = """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$nome xmlns:u="$servico"><InstanceID>0</InstanceID>$args</u:$nome></s:Body></s:Envelope>"""
        val c = URL(a.controle).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 5_000
            c.readTimeout = 8_000
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            c.setRequestProperty("SOAPAction", "\"$servico#$nome\"")
            c.outputStream.use { it.write(corpo.toByteArray()) }
            c.responseCode in 200..299
        } finally { c.disconnect() }
    }.getOrDefault(false)

    /** Pausar, continuar e volume (0 a 100). Chamar fora da thread principal. */
    fun pausar(a: Aparelho) = acao(a, "Pause", "")
    fun continuar(a: Aparelho) = acao(a, "Play", "<Speed>1</Speed>")
    fun volume(a: Aparelho, v: Int) = a.som?.let {
        acao(Aparelho(a.nome, it), "SetVolume", "<Channel>Master</Channel><DesiredVolume>$v</DesiredVolume>", "urn:schemas-upnp-org:service:RenderingControl:1")
    } ?: false

    /** Chamar fora da thread principal. */
    fun tocar(a: Aparelho, url: String, titulo: String, tipo: String, posicaoMs: Long): Boolean {
        val classe = if (tipo.startsWith("audio")) "object.item.audioItem.musicTrack" else "object.item.videoItem"
        val didl = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"><item id="0" parentID="-1" restricted="1"><dc:title>${escapar(titulo)}</dc:title><upnp:class>$classe</upnp:class><res protocolInfo="http-get:*:$tipo:*">${escapar(url)}</res></item></DIDL-Lite>"""
        acao(a, "Stop", "")
        if (!acao(a, "SetAVTransportURI", "<CurrentURI>${escapar(url)}</CurrentURI><CurrentURIMetaData>${escapar(didl)}</CurrentURIMetaData>")) return false
        if (!acao(a, "Play", "<Speed>1</Speed>")) return false
        val s = posicaoMs / 1000
        if (s > 5) {
            Thread.sleep(2_500)
            acao(a, "Seek", "<Unit>REL_TIME</Unit><Target>%d:%02d:%02d</Target>".format(s / 3600, s / 60 % 60, s % 60))
        }
        return true
    }
}
