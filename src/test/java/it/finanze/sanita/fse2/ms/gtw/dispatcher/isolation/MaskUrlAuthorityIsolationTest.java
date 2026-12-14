package it.finanze.sanita.fse2.ms.gtw.dispatcher.isolation;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility;

@Tag("ISOLATION")
class MaskUrlAuthorityIsolationTest {

    @Test void nullAndEmptyAreReturnedAsIs() {
        assertNull(StringUtility.maskUrlAuthority(null));
        assertEquals("", StringUtility.maskUrlAuthority(""));
    }

    @Test void removesSchemeHostAndPortKeepingPath() {
        assertEquals("/v1/document/x",
                StringUtility.maskUrlAuthority("http://service-a.example-ns.svc.cluster.local:8080/v1/document/x"));
    }

    @Test void masksEveryUrlInsideAnErrorMessage() {
        String in = "404 Not Found on GET request for \"http://eds.svc.cluster.local:8081/v1/document/a\": \"{\\\"detail\\\":\\\"see https://user:pwd@other.host:9443/v1/b\\\"}\"";
        String out = StringUtility.maskUrlAuthority(in);
        assertFalse(out.contains("eds.svc"));
        assertFalse(out.contains("other.host"));
        assertFalse(out.contains("user:pwd"));
        assertFalse(out.contains("8081"));
        assertTrue(out.contains("/v1/document/a"));
        assertTrue(out.contains("/v1/b"));
        assertTrue(out.startsWith("404 Not Found on GET request for"));
    }

    @ParameterizedTest
    @CsvSource({
            "connect to my-svc.my-ns.svc.cluster.local:8080 failed,connect to  failed",
            "connect to my-svc.my-ns.svc failed,connect to  failed",
            "connect to 10.1.2.3:8080 failed,connect to  failed"})
    void removesInternalHostsWithoutScheme(String in, String expected) {
        assertEquals(expected, StringUtility.maskUrlAuthority(in));
    }

    @ParameterizedTest
    @CsvSource({
            "1.2.3.4.5.6.7^TESTID0000000000_SAMPLE",
            "versione 1.2.3.4 del servizio",
            "Errore generico",
            "/v1/document/path"})
    void leavesTextWithoutUrlsUntouched(String in) {
        assertEquals(in, StringUtility.maskUrlAuthority(in));
    }

    @Test void isIdempotent() {
        String once = StringUtility.maskUrlAuthority("GET http://a.svc:80/x and b.svc.cluster.local:81");
        assertEquals(once, StringUtility.maskUrlAuthority(once));
    }

    @Test @Timeout(5) void pathologicalInputDoesNotBlowUp() {
        String in = "a".repeat(50_000) + ".b".repeat(5_000) + "!";
        assertNotNull(StringUtility.maskUrlAuthority(in));
        assertNotNull(StringUtility.maskUrlAuthority("http://" + "a".repeat(50_000)));
    }
}
