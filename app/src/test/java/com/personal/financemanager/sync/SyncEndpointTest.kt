package com.personal.financemanager.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncEndpointTest {
    @Test fun acceptsHttpsHostsPortsAndReverseProxyPaths() {
        listOf("https://example.com", " https://example.com/sync/ ", "HTTPS://example.com:8443", "https://127.0.0.1:8100").forEach {
            assertTrue(it, isValidSyncEndpoint(it))
        }
    }

    @Test fun rejectsIncompleteOrAmbiguousCredentialDestinations() {
        listOf("", "https://", "http://example.com", "https:///api", "https://user:key@example.com", "https://example.com?next=evil", "https://example.com/#fragment", "https://example.com:0", "https://example.com:99999", "https://example.com:abc", "https://bad host").forEach {
            assertFalse(it, isValidSyncEndpoint(it))
        }
    }
}
