package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DocumentMetadataKeyEnum;

/**
 * Verifies that referenceIdList is built from the NRE in ServiceRequest.requisition, as the CDA flow
 * does with inFulfillmentOf/order/id.
 */
class FhirSRVReferenceIdListTest {

	private static final String NRE_SYSTEM = "urn:oid:2.16.840.1.113883.2.9.4.3.9";
	private static final String EXPECTED = "1300A4000000248^^^&2.16.840.1.113883.2.9.4.3.8&ISO^urn:ihe:iti:xds:2013:order";

	@SuppressWarnings("unchecked")
	private static List<String> referenceIdList(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("extractMetadataFromFhirBundle", String.class);
		m.setAccessible(true);
		Map<DocumentMetadataKeyEnum, Object> md = (Map<DocumentMetadataKeyEnum, Object>) m.invoke(new FhirSRV(), bundle);
		return (List<String>) md.get(DocumentMetadataKeyEnum.REFERENCE_ID_LIST);
	}

	private static String serviceRequest(String requisition) {
		return "{\"fullUrl\":\"urn:uuid:sr1\",\"resource\":{\"resourceType\":\"ServiceRequest\""
				+ (requisition == null ? "" : ",\"requisition\":" + requisition) + "}}";
	}

	private static String bundle(String compositionExtensions, String... entries) {
		String composition = "{\"fullUrl\":\"urn:uuid:c1\",\"resource\":{\"resourceType\":\"Composition\","
				+ "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"11502-2\"}]},"
				+ "\"encounter\":{\"reference\":\"urn:uuid:enc1\"}"
				+ (compositionExtensions == null ? "" : ",\"extension\":[" + compositionExtensions + "]") + "}}";
		String report = "{\"fullUrl\":\"urn:uuid:dr1\",\"resource\":{\"resourceType\":\"DiagnosticReport\","
				+ "\"basedOn\":[{\"reference\":\"urn:uuid:sr1\"}]}}";
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[" + composition + "," + report
				+ (entries.length == 0 ? "" : "," + String.join(",", entries)) + "]}";
	}

	@Test
	void nreFromDiagnosticReportBasedOn() throws Exception {
		String bundle = bundle(null, serviceRequest("{\"system\":\"" + NRE_SYSTEM + "\",\"value\":\"1300A4000000248\"}"));
		assertEquals(List.of(EXPECTED), referenceIdList(bundle));
	}

	@Test
	void requisitionWithoutNreSystemIsDiscarded() throws Exception {
		// Official IG example: requisition without system, so it cannot be recognised as an NRE
		String bundle = bundle(null, serviceRequest("{\"value\":\"1300A4000000248\"}"));
		assertNull(referenceIdList(bundle));
	}

	@Test
	void encounterIsNeverUsedAsReferenceId() throws Exception {
		assertNull(referenceIdList(bundle(null, serviceRequest(null))));
	}

	@Test
	void nreFromCompositionExtensionIdentifier() throws Exception {
		String ext = "{\"url\":\"http://hl7.eu/fhir/StructureDefinition/composition-basedOn-order-or-requisition\","
				+ "\"valueIdentifier\":{\"system\":\"" + NRE_SYSTEM + "\",\"value\":\"1300A4000000248\"}}";
		assertEquals(List.of(EXPECTED), referenceIdList(bundle(ext, serviceRequest(null))));
	}

	@Test
	void duplicatedNreIsSentOnce() throws Exception {
		String req = "{\"system\":\"" + NRE_SYSTEM + "\",\"value\":\"1300A4000000248\"}";
		String ext = "{\"url\":\"http://hl7.eu/fhir/StructureDefinition/composition-basedOn-order-or-requisition\","
				+ "\"valueReference\":{\"reference\":\"urn:uuid:sr1\"}}";
		assertEquals(List.of(EXPECTED), referenceIdList(bundle(ext, serviceRequest(req))));
	}
}
