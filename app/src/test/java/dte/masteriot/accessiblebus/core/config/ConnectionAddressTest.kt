package dte.masteriot.accessiblebus.core.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectionAddressTest {

    @Test
    fun bareIpGetsSchemeAndApiPort() {
        assertEquals("http://192.168.137.1:8000/", ConnectionAddress.apiBaseUrl("192.168.137.1"))
        assertEquals("http://192.168.137.1:8000/", ConnectionAddress.apiBaseUrl("  192.168.137.1/ "))
    }

    @Test
    fun ipWithPortGetsScheme() {
        assertEquals("http://192.168.137.1:8000/", ConnectionAddress.apiBaseUrl("192.168.137.1:8000"))
        assertEquals("http://10.0.2.2:9000/", ConnectionAddress.apiBaseUrl("10.0.2.2:9000/"))
    }

    @Test
    fun fullUrlIsKeptAndEndsInSlash() {
        assertEquals("http://192.168.137.1:8000/", ConnectionAddress.apiBaseUrl("http://192.168.137.1:8000"))
        assertEquals("https://example.org/api/", ConnectionAddress.apiBaseUrl("https://example.org/api"))
        assertEquals("http://localhost/", ConnectionAddress.apiBaseUrl("http://localhost"))
    }

    @Test
    fun blankOrInvalidApiAddressIsNull() {
        assertNull(ConnectionAddress.apiBaseUrl(""))
        assertNull(ConnectionAddress.apiBaseUrl("   "))
        assertNull(ConnectionAddress.apiBaseUrl("192.168.137.1:port"))
        assertNull(ConnectionAddress.apiBaseUrl("ftp://192.168.137.1"))
        assertNull(ConnectionAddress.apiBaseUrl("192 168 137 1"))
        assertNull(ConnectionAddress.apiBaseUrl("http://"))
    }

    @Test
    fun brokerFromHostAndPort() {
        assertEquals("tcp://192.168.137.1:1883", ConnectionAddress.mqttBroker("192.168.137.1", 1883, null))
        assertEquals("tcp://192.168.137.1:1884", ConnectionAddress.mqttBroker("192.168.137.1:1884", 1883, null))
        assertEquals("tcp://192.168.137.1:1883", ConnectionAddress.mqttBroker(" tcp://192.168.137.1/ ", 1883, null))
        assertEquals("tcp://192.168.137.1:1883", ConnectionAddress.mqttBroker("http://192.168.137.1", 1883, null))
    }

    @Test
    fun blankBrokerTakesTheHostOfTheApi() {
        val api = ConnectionAddress.apiBaseUrl("192.168.137.1")
        assertEquals("tcp://192.168.137.1:1883", ConnectionAddress.mqttBroker("", 1883, api))
    }

    @Test
    fun invalidBrokerIsNull() {
        assertNull(ConnectionAddress.mqttBroker("", 1883, null))
        assertNull(ConnectionAddress.mqttBroker("192.168.137.1:abc", 1883, null))
        assertNull(ConnectionAddress.mqttBroker("192.168.137.1", 70000, null))
        assertNull(ConnectionAddress.mqttBroker("bad host", 1883, null))
    }
}
