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
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.GetDocumentMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTPayloadDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationPregressoReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.IniTraceResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.LogTraceInfoDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventStatusEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IKafkaSRV;

/** Recupero pregresso, passo 7: ITI-57 that sets EDSpublished = TRUE after the EDS request. */
@Disabled("Test EDSpublished temporaneamente disabilitati")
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

    private static GetDocumentMetadataDTO onIni(String edsPublished, String errorMessage) {
        var out = new GetDocumentMetadataDTO();
        out.setEdsPublished(edsPublished);
        out.setErrorMessage(errorMessage);
        return out;
    }

    @Test void successIsConfirmedByAnItiEighteenAfterTheItiFiftySeven() {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(true, null));
        when(ini.documentMetadata(any(), eq("workflow"))).thenReturn(onIni("TRUE", null));
        assertNull(step7());
        var order = inOrder(ini);
        order.verify(ini).updateEdsPublished("1.2.3^document", token, "workflow", "TRUE");
        order.verify(ini).documentMetadata(argThat(r -> "1.2.3^document".equals(r.getIdDoc()) && r.getToken() == token), eq("workflow"));
        verify(kafka).sendPregressoStatus(eq("trace"), eq("workflow"), eq(EventTypeEnum.INI_UPDATE), eq(EventStatusEnum.SUCCESS),
                anyString(), same(body), same(token), isNull());
    }

    /** ITI-57 accepted but the ITI-18 does not show EDSpublished = TRUE: warning, not success. */
    @ParameterizedTest @CsvSource(value = {"FALSE,null,vale FALSE", "null,null,assente", "TRUE,lookup failed,lookup failed"}, nullValues = "null")
    void unconfirmedUpdateBecomesWarning(String edsPublished, String error, String expected) {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(true, null));
        when(ini.documentMetadata(any(), any())).thenReturn(onIni(edsPublished, error));
        String warning = step7();
        assertNotNull(warning);
        assertTrue(warning.contains("non confermato"), warning);
        assertTrue(warning.contains(expected), warning);
        verify(kafka).sendPregressoStatus(eq("trace"), eq("workflow"), eq(EventTypeEnum.INI_UPDATE), eq(EventStatusEnum.NON_BLOCKING_ERROR),
                eq(warning), same(body), same(token), isNull());
        verify(kafka, never()).sendPregressoStatus(any(), any(), any(), eq(EventStatusEnum.SUCCESS), any(), any(), any(), any());
    }

    @Test void failingVerificationNeverInterruptsThePregresso() {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(true, null));
        doThrow(new IllegalStateException("boom")).when(ini).documentMetadata(any(), any());
        assertTrue(assertDoesNotThrow(this::step7).contains("errore nella ITI-18 di verifica"));
        doReturn(null).when(ini).documentMetadata(any(), any());
        assertTrue(assertDoesNotThrow(this::step7).contains("nessuna risposta"));
    }

    @Test void rejectedUpdateIsNotVerified() {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(false, "Error: R221"));
        assertTrue(step7().contains("non riuscito"));
        verify(ini, never()).documentMetadata(any(), any());
    }

    @Test void iniRejectionBecomesWarningWithIniErrorAndNonBlockingStatus() {
        when(ini.updateEdsPublished(any(), any(), any(), any())).thenReturn(outcome(false, "Error: R221 - Wrong version"));
        String warning = step7();
        assertNotNull(warning);
        assertTrue(warning.contains("EDSpublished"), warning);
        assertTrue(warning.contains("Error: R221 - Wrong version"), warning);
        verify(kafka).sendPregressoStatus(eq("trace"), eq("workflow"), eq(EventTypeEnum.INI_UPDATE), eq(EventStatusEnum.NON_BLOCKING_ERROR),
                eq(warning), same(body), same(token), isNull());
    }

    @Test void unexpectedFailuresNeverInterruptThePregresso() {
        doThrow(new IllegalStateException("boom")).when(ini).updateEdsPublished(any(), any(), any(), any());
        assertTrue(assertDoesNotThrow(this::step7).contains("EDSpublished"));
        doReturn(null).when(ini).updateEdsPublished(any(), any(), any(), any());
        assertTrue(assertDoesNotThrow(this::step7).contains("errore sconosciuto"));
    }
}
