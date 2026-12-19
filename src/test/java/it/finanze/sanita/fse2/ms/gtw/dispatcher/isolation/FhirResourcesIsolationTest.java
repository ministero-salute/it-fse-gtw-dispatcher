package it.finanze.sanita.fse2.ms.gtw.dispatcher.isolation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.impl.FhirMappingClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.FlowsCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.*;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationCreateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreationReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.TransformResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.*;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.*;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IConfigSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl.FhirSRV;

@Tag("ISOLATION")
@ExtendWith(MockitoExtension.class)
class FhirResourcesIsolationTest {
    @Mock FhirMappingClient client;
    @Mock IConfigSRV config;
    @Mock FlowsCFG flows;
    @InjectMocks FhirSRV service;
    private final ObjectMapper json = new ObjectMapper();

    static final String CDA = """
        <ClinicalDocument><id root="1.2.3" extension="document"/>
        <code code="11502-2" displayName="Laboratory report" codeSystem="2.16.840.1.113883.6.1"/>
        <templateId root="2.16.840.1.113883.2.9.10.1.1"/><title>Clinical report</title>
        <effectiveTime value="20261030120000"/><confidentialityCode code="N"/>
        <recordTarget><patientRole><id extension="RSSMRA22A01A399Z" root="2.16.840.1.113883.2.9.4.3.2"/></patientRole></recordTarget>
        <author><assignedAuthor><id extension="AUTHOR" root="1.2.3"/></assignedAuthor></author>
        <inFulfillmentOf><order><id root="2.16.840.1.113883.2.9.4.3.9" extension="ORDER"/></order></inFulfillmentOf>
        </ClinicalDocument>
        """;
    static final String BUNDLE = """
        {"resourceType":"Bundle","type":"document","identifier":{"system":"urn:test","value":"document"},"entry":[
        {"resource":{"resourceType":"Patient","identifier":[{"value":"RSSMRA22A01A399Z","system":"urn:cf"}]}},
        {"fullUrl":"urn:uuid:other","resource":{"resourceType":"Practitioner","identifier":[{"value":"OTHER","system":"urn:oid:9.9.9"}]}},
        {"fullUrl":"urn:uuid:author","resource":{"resourceType":"Practitioner","identifier":[{"value":"AUTHOR","system":"urn:oid:1.2.3"}]}},
        {"resource":{"resourceType":"Composition","confidentiality":"N","date":"20261030120000","title":"Clinical report",
          "author":[{"reference":"urn:uuid:author"}],
          "encounter":{"reference":"Encounter/1"},"type":{"coding":[{"code":"11502-2","display":"Laboratory report"}]}}}]}
        """;

    static PublicationCreationReqDTO request() {
        var r = new PublicationCreationReqDTO();
        r.setIdentificativoDoc("1.2.3^document");
        r.setIdentificativoRep("2.16.840.1.113883.2.9.2.080.4.5.1234");
        r.setIdentificativoSottomissione("submission");
        r.setTipologiaStruttura(HealthcareFacilityEnum.Ospedale);
        r.setAssettoOrganizzativo(PracticeSettingCodeEnum.AD_PSC001);
        r.setTipoDocumentoLivAlto(TipoDocAltoLivEnum.REF);
        r.setTipoAttivitaClinica(AttivitaClinicaEnum.CON);
        r.setAdministrativeRequest(List.of(AdministrativeReqEnum.values()[0]));
        r.setDescriptions(List.of("description"));
        r.setAttiCliniciRegoleAccesso(List.of(EventCodeEnum.values()[0].getCode()));
        r.setDataInizioPrestazione("20261030100000");
        r.setDataFinePrestazione("20261030110000");
        return r;
    }

    /** Request body of the direct FHIR flow, with the INI metadata names. */
    static FhirPublicationCreateReqDTO fhirRequest() {
        var r = new FhirPublicationCreateReqDTO();
        r.setUniqueId("1.2.3^document");
        r.setRepositoryUniqueId("2.16.840.1.113883.2.9.2.080.4.5.1234");
        r.setSubmissionSetUniqueId("submission");
        r.setHealthcareFacilityTypeCode(HealthcareFacilityEnum.Ospedale);
        r.setPracticeSettingCode(PracticeSettingCodeEnum.AD_PSC001);
        r.setClassCode(TipoDocAltoLivEnum.REF);
        r.setContentTypeCode(AttivitaClinicaEnum.CON);
        r.setAdministrativeRequest(List.of(AdministrativeReqEnum.values()[0]));
        r.setDescriptions(List.of("description"));
        r.setEventCodeList(List.of(EventCodeEnum.values()[0].getCode()));
        r.setServiceStartTime("20261030100000");
        r.setServiceStopTime("20261030110000");
        // mandatory in the body: same values as the BUNDLE fixture, so that bundle and body are consistent
        r.setConfidentialityCode("N");
        r.setAuthorPerson("CTRMNN75E42H501H");
        return r;
    }

    @Test
    void mapsClinicalMetadataAndMappingRequestFromCda() throws Exception {
        when(client.callConvertCdaInBundle(any())).thenReturn(new TransformResDTO(null, new Document("resourceType", "Bundle")));
        var result = service.createFhirResources(CDA, "APR", request(), 123, "sha256", "map", "engine", "080", "institution", "sha1", null);
        var entry = json.readTree(result.getDocumentEntryJson());
        assertEquals("RSSMRA22A01A399Z^^^&2.16.840.1.113883.2.9.4.3.2&ISO", entry.path("patientId").asText());
        assertEquals("11502-2", entry.path("typeCode").asText());
        assertEquals("Clinical report", entry.path("title").asText());
        assertEquals("sha1", entry.path("hash").asText());
        assertEquals(123, entry.path("size").asInt());
        // the combined PDF+CDA value of the AD stays reserved to CDA documents
        assertEquals("application/pdf+text/x-cda-r2+xml", entry.path("mimeType").asText());
        assertEquals("ORDER^^^&2.16.840.1.113883.2.9.4.3.8&ISO^urn:ihe:iti:xds:2013:order", entry.path("referenceIdList").get(0).asText());
        var submission = json.readTree(result.getSubmissionSetEntryJson());
        assertEquals("2.16.840.1.113883.2.9.2.80", submission.path("sourceId").asText());
        assertEquals("submission", submission.path("uniqueID").asText());
        var captured = ArgumentCaptor.forClass(FhirResourceDTO.class);
        verify(client).callConvertCdaInBundle(captured.capture());
        assertEquals(CDA, captured.getValue().getCda());
        assertEquals("map", captured.getValue().getObjectId());
        assertEquals("engine", captured.getValue().getEngineId());
        assertEquals("sha256", captured.getValue().getDocumentReferenceDTO().getHash());
        assertNull(result.getErrorMessage());
    }

    @Test
    void mapsDirectFhirMetadataAndAddsDocumentReference() throws Exception {
        when(client.addDocumentReferenceToBundle(any())).thenReturn(new TransformResDTO(null, new Document("resourceType", "Bundle")));
        var result = service.createFhirResourcesFromBundle(BUNDLE, "APR", fhirRequest(), 12, "hash", "080", "institution", "sha1", "RSSMRA22A01A399Z^^^&2.16.840.1.113883.2.9.4.3.2&ISO");
        var entry = json.readTree(result.getDocumentEntryJson());
        // patientId comes from the validated JWT person_id, not from the bundle
        assertEquals("RSSMRA22A01A399Z^^^&2.16.840.1.113883.2.9.4.3.2&ISO", entry.path("patientId").asText());
        assertEquals("Clinical report", entry.path("title").asText());
        // authorPerson is the request body one (mandatory), the bundle author is only a consistency check
        assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", entry.path("author").asText());
        assertEquals("11502-2", entry.path("typeCode").asText());
        // a direct FHIR bundle is not a CDA: the plain FHIR value is sent, not the PDF+CDA one
        assertEquals("application/fhir+json", entry.path("mimeType").asText());
        // Composition.encounter is not an order identifier: no NRE, so referenceIdList is not set
        assertTrue(entry.path("referenceIdList").isMissingNode() || entry.path("referenceIdList").isNull() || entry.path("referenceIdList").isEmpty());
        verify(client).addDocumentReferenceToBundle(argThat(r -> BUNDLE.equals(r.getBundleJson())));
        verify(client, never()).callConvertCdaInBundle(any());
        assertTrue(result.getBundleJson().contains("Bundle"));
    }

    @Test
    void removingEdsStillCreatesIniMetadataWithoutMappingCall() {
        when(config.isRemoveEds()).thenReturn(true);
        var result = service.createFhirResources("<ClinicalDocument/>", "APR", request(), 1, "hash", "", "", "080", "institution", "sha1", null);
        assertNotNull(result.getDocumentEntryJson());
        assertNotNull(result.getSubmissionSetEntryJson());
        assertNull(result.getBundleJson());
        verifyNoInteractions(client);
    }

    @Test
    void invalidRepositoryIdentifierFailsBeforeExternalMapping() {
        var request = request();
        request.setIdentificativoRep("invalid");
        assertThrows(ValidationException.class, () -> service.createFhirResources(CDA, "APR", request, 1, "hash", "", "", "080", "institution", "sha1", null));
        verifyNoInteractions(client);
    }

    @Test
    void convertsDocumentBundleButLeavesTransactionUntouched() throws Exception {
        when(client.callConvertDocumentInTransaction(any())).thenReturn(new TransformResDTO("diagnostic", new Document("type", "transaction")));
        var result = service.convertDocumentToTransaction(BUNDLE);
        assertEquals("diagnostic", result.getErrorMessage());
        assertTrue(result.getBundleJson().contains("transaction"));
        clearInvocations(client);
        String transaction = "{\"type\":\"transaction\"}";
        assertEquals(transaction, service.convertDocumentToTransaction(transaction).getBundleJson());
        verifyNoInteractions(client);
    }

    @Test
    void conversionFailurePropagatesAndEmptyResponseDoesNotInventBundle() throws Exception {
        assertNull(service.convertDocumentToTransaction(BUNDLE).getBundleJson());
        var failure = new IllegalStateException("mapper unavailable");
        when(client.callConvertDocumentInTransaction(any())).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.convertDocumentToTransaction(BUNDLE)));
    }

    private static final String PERSON_ID = "RSSMRA22A01A399Z^^^&2.16.840.1.113883.2.9.4.3.2&ISO";

    private com.fasterxml.jackson.databind.JsonNode directFhirEntry(String bundle, FhirPublicationCreateReqDTO body) throws Exception {
        when(client.addDocumentReferenceToBundle(any())).thenReturn(new TransformResDTO(null, new Document("resourceType", "Bundle")));
        var result = service.createFhirResourcesFromBundle(bundle, "APR", body, 12, "hash", "080", "institution", "sha1", PERSON_ID);
        return json.readTree(result.getDocumentEntryJson());
    }

    @Test
    void bodyValuesAreSentToIniEvenWhenTheBundleCarriesTheSameMetadata() throws Exception {
        var body = fhirRequest();
        body.setConfidentialityCode("R");
        var entry = directFhirEntry(BUNDLE, body);
        // the bundle says N, the mandatory body field says R: the body is what INI receives
        assertEquals("R", entry.path("confidentialityCode").asText());
        assertEquals("Restricted", entry.path("confidentialityCodeDisplayName").asText());
        assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", entry.path("author").asText());
    }

    @Test
    void bodyIsEnoughWhenTheBundleLacksConfidentialityAndAuthor() throws Exception {
        var bundle = BUNDLE.replace("\"confidentiality\":\"N\",", "")
                .replace("{\"reference\":\"urn:uuid:author\"}", "{\"reference\":\"urn:uuid:device\"}")
                .replace("{\"fullUrl\":\"urn:uuid:author\"", "{\"fullUrl\":\"urn:uuid:device\",\"resource\":{\"resourceType\":\"Device\"}},{\"fullUrl\":\"urn:uuid:author\"");
        var body = fhirRequest();
        body.setConfidentialityCode("R");
        body.setReferenceIdList(List.of("1300A4000000248"));
        var entry = directFhirEntry(bundle, body);
        assertEquals("R", entry.path("confidentialityCode").asText());
        assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", entry.path("author").asText());
        assertEquals("1300A4000000248^^^&2.16.840.1.113883.2.9.4.3.8&ISO^urn:ihe:iti:xds:2013:order", entry.path("referenceIdList").get(0).asText());
    }

    @Test
    void vatNumberInBodyAuthorPersonUsesThePartitaIvaOid() throws Exception {
        var body = fhirRequest();
        body.setAuthorPerson("12345678903");
        assertEquals("12345678903^^^^^^^^&2.16.840.1.113883.2.9.6.3.2&ISO", directFhirEntry(BUNDLE, body).path("author").asText());
    }

    @Test
    void missingConfidentialityInTheBodyIsRejectedEvenIfTheBundleHasIt() {
        var body = fhirRequest();
        body.setConfidentialityCode(null);
        var error = assertThrows(ValidationException.class,
                () -> service.createFhirResourcesFromBundle(BUNDLE, "APR", body, 12, "hash", "080", "institution", "sha1", PERSON_ID));
        assertTrue(error.getError().getDetail().contains("confidentialityCode"));
        assertEquals(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType(), error.getError().getType());
        verifyNoInteractions(client);
    }

    @Test
    void missingAuthorPersonInTheBodyIsRejectedEvenIfTheBundleHasIt() {
        var body = fhirRequest();
        body.setAuthorPerson(null);
        var error = assertThrows(ValidationException.class,
                () -> service.createFhirResourcesFromBundle(BUNDLE, "APR", body, 12, "hash", "080", "institution", "sha1", PERSON_ID));
        assertTrue(error.getError().getDetail().contains("authorPerson"));
        verifyNoInteractions(client);
    }

    @Test
    void referenceIdListIsOmittedWhenNeitherBundleNorBodyHaveIt() throws Exception {
        var entry = directFhirEntry(BUNDLE, fhirRequest());
        assertTrue(entry.path("referenceIdList").isMissingNode() || entry.path("referenceIdList").isNull() || entry.path("referenceIdList").isEmpty());
    }

    @Test
    void differingBodyValuesProduceAWarningAndTheBodyPrevails() throws Exception {
        when(client.addDocumentReferenceToBundle(any())).thenReturn(new TransformResDTO(null, new Document("resourceType", "Bundle")));
        var body = fhirRequest();
        body.setConfidentialityCode("V");
        var result = service.createFhirResourcesFromBundle(BUNDLE, "APR", body, 12, "hash", "080", "institution", "sha1", PERSON_ID);
        assertEquals("V", json.readTree(result.getDocumentEntryJson()).path("confidentialityCode").asText());
        // the bundle says N and its author is AUTHOR^^^^^^^^&1.2.3&ISO: both differ from the body
        assertTrue(result.getWarning().contains("confidentialityCode"));
        assertTrue(result.getWarning().contains("authorPerson"));
    }

}
