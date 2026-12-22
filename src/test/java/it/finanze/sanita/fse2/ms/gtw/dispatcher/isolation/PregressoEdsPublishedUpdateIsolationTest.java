package it.finanze.sanita.fse2.ms.gtw.dispatcher.isolation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IIniClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.controller.impl.PublicationCTL;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTPayloadDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationPregressoReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.IniTraceResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.LogTraceInfoDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IKafkaSRV;

/**
 * Recupero pregresso, passo 7: ITI-57 that sets EDSpublished = TRUE after the EDS request.
 * The outcome of the ITI-57 is returned as warning of the pregresso response: no status
 * notification is sent and the document is not read again from INI.
 */
@Tag("ISOLATION")
class PregressoEdsPublishedUpdateIsolationTest {
    private PublicationCTL controller;
    private IIniClient ini;
    private IKafkaSRV kafka;
    private JWTPayloadDTO token;
    private PublicationPregressoReqDTO body;
    private LogTraceInfoDTO trace;

    @BeforeEach void setup() {
        controller = new PublicationCTL();
        ini = mock(IIniClient.class);
        kafka = mock(IKafkaSRV.class);
        ReflectionTestUtils.setField(controller, PublicationCTL.class, "iniClient", ini, IIniClient.class);
        ReflectionTestUtils.setField(controller, PublicationCTL.class, "kafkaSRV", kafka, IKafkaSRV.class);
        token = JwtServiceIsolationTest.payload().build();
        body = new PublicationPregressoReqDTO();
        body.setIdentificativoDoc("1.2.3^document");
        trace = new LogTraceInfoDTO("span", "trace");
    }

    private String step7() {
        return ReflectionTestUtils.invokeMethod(controller, "updateEdsPublishedOnIni", "1.2.3^document", token, "workflow", trace, body);
    }

    private static IniTraceResponseDTO outcome(Boolean esito, String message) {
        var out = new IniTraceResponseDTO();
        out.setEsito(esito);
        out.setMessage(message);
        return out;
    }

    @Test void acceptedUpdateReturnsNoWarning() {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(true, null));
        assertNull(step7());
        verify(ini).updateEdsPublished("1.2.3^document", token, "workflow", "TRUE");
        verify(ini, never()).documentMetadata(any(), any());
        verifyNoInteractions(kafka);
    }

    @Test void iniRejectionBecomesWarningWithIniError() {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(false, "Error: R221 - Wrong version"));
        String warning = step7();
        assertNotNull(warning);
        assertTrue(warning.contains("non riuscito"), warning);
        assertTrue(warning.contains("EDSpublished"), warning);
        assertTrue(warning.contains("Error: R221 - Wrong version"), warning);
        verify(ini, never()).documentMetadata(any(), any());
        verifyNoInteractions(kafka);
    }

    /** Esito not TRUE without an INI message: warning with a generic cause. */
    @ParameterizedTest @CsvSource(value = {"false,null", "false,''", "null,null"}, nullValues = "null")
    void rejectionWithoutMessageUsesGenericCause(Boolean esito, String message) {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(esito, message));
        String warning = step7();
        assertNotNull(warning);
        assertTrue(warning.contains("errore sconosciuto"), warning);
        verifyNoInteractions(kafka);
    }

    @Test void unexpectedFailuresNeverInterruptThePregresso() {
        doThrow(new IllegalStateException("boom")).when(ini).updateEdsPublished(any(), any(), any(), any());
        assertTrue(assertDoesNotThrow(this::step7).contains("EDSpublished"));
        doReturn(null).when(ini).updateEdsPublished(any(), any(), any(), any());
        assertTrue(assertDoesNotThrow(this::step7).contains("errore sconosciuto"));
        verifyNoInteractions(kafka);
    }
}
