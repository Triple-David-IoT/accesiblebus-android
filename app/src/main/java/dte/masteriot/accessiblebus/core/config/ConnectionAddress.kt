package dte.masteriot.accessiblebus.core.config

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Turns what the user types in Preferences → Connection into addresses the clients accept, so that
 * a bare IP is enough and a wrong value never reaches Retrofit or the MQTT client (both throw).
 */
object ConnectionAddress {

    const val API_PORT = 8000
    const val MQTT_PORT = 1883

    /**
     * Base URL of the API, ending in "/", or null when [input] is blank or not an address.
     * Without a scheme it is http, and without a port as well, the API port: "192.168.137.1"
     * becomes "http://192.168.137.1:8000/". A full URL is kept as written.
     */
    fun apiBaseUrl(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        val url = if ("://" in text) {
            text
        } else {
            val host = text.substringBefore('/')
            val rest = text.removePrefix(host)
            if (':' in host) "http://$text" else "http://$host:$API_PORT$rest"
        }
        val parsed = url.toHttpUrlOrNull() ?: return null
        if (!validHost(parsed.host)) return null
        return parsed.toString().let { if (it.endsWith("/")) it else "$it/" }
    }

    /**
     * Broker URI "tcp://host:port", or null when there is nothing valid to connect to. [hostInput]
     * takes "host" or "host:port", with or without a scheme or a trailing path; when it is blank,
     * the host of [apiBaseUrl] is used, so one IP in the API field is enough.
     */
    fun mqttBroker(hostInput: String, port: Int, apiBaseUrl: String?): String? {
        var host = hostInput.trim().substringAfter("://").substringBefore('/').trim()
        if (host.isEmpty()) host = apiBaseUrl?.toHttpUrlOrNull()?.host ?: return null
        val name = host.substringBefore(':')
        val number = if (':' in host) host.substringAfter(':').toIntOrNull() ?: return null else port
        if (!validHost(name) || number !in 1..65535) return null
        return "tcp://$name:$number"
    }

    private fun validHost(host: String) =
        host.isNotEmpty() && host.all { it.isLetterOrDigit() || it == '.' || it == '-' }
}
