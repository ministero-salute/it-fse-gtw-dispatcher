package it.finanze.sanita.fse2.ms.gtw.dispatcher.isolation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.impl.IniClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.routes.IniClientRoutes;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.MicroservicesURLCFG;

/** HTTP contract of PUT /v1/ini-update-eds-published/{idDoc} towards ini-client. */
@Disabled("Test EDSpublished temporaneamente disabilitati")
@Tag("ISOLATION")
class IniEdsPublishedHttpIsolationTest {
    private IniClient client;
    private MockRestServiceServer server;

    @BeforeEach void setup() {
        client = new IniClient();
        var rest = new RestTemplate();
        server = MockRestServiceServer.bindTo(rest).build();
        var routes = mock(IniClientRoutes.class);
        when(routes.updateEdsPublished("document")).thenReturn("http://ini.test/v1/ini-update-eds-published/document");
        when(routes.identifier()).thenReturn("[INI]");
        ReflectionTestUtils.setField(client, "routes", routes);
        ReflectionTestUtils.setField(client, "restTemplateIni", rest);
        ReflectionTestUtils.setField(client, "msUrlCfg", mock(MicroservicesURLCFG.class));
    }

    @Test void requestCarriesTokenWorkflowAndValueAndParsesOutcome() {
        server.expect(requestTo("http://ini.test/v1/ini-update-eds-published/document")).andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.token.iss").value("issuer"))
                .andExpect(jsonPath("$.workflowInstanceId").value("workflow"))
                .andExpect(jsonPath("$.edsPublished").value("TRUE"))
                .andRespond(withSuccess("{\"esito\":false,\"message\":\"R221 rejected\"}", MediaType.APPLICATION_JSON));
        var response = client.updateEdsPublished("document", JwtServiceIsolationTest.payload().build(), "workflow", "TRUE");
        assertFalse(response.getEsito());
        assertEquals("R221 rejected", response.getMessage());
        server.verify();
    }

    /** HTTP errors and timeouts must not interrupt the pregresso: they come back as esito=false. */
    @ParameterizedTest @ValueSource(strings = {"500", "400", "timeout"})
    void failuresAreReturnedAsOutcomeNotAsExceptions(String failure) {
        var expectation = server.expect(anything());
        switch (failure) {
            case "timeout" -> expectation.andRespond(withException(new java.io.IOException("offline")));
            case "400" -> expectation.andRespond(withStatus(HttpStatus.BAD_REQUEST));
            default -> expectation.andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        }
        var response = client.updateEdsPublished("document", JwtServiceIsolationTest.payload().build(), "workflow", "TRUE");
        assertFalse(response.getEsito());
        assertTrue(response.getMessage().contains("ini-update-eds-published"), response.getMessage());
        server.verify();
    }
}
