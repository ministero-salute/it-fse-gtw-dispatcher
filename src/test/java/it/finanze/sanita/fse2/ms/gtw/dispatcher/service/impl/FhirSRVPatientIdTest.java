package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.AuthorSlotDTO;

class FhirSRVPatientIdTest {

	private static final String EXPECTED = "RSSMRA22A01A399Z^^^&2.16.840.1.113883.2.9.4.3.2&ISO";

	private static String patient(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("buildPatientFromFhir", String.class);
		m.setAccessible(true);
		return (String) m.invoke(null, bundle);
	}

	private static AuthorSlotDTO author(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("buildAuthorSlotDTOFromFhir", String.class, String.class, String.class);
		m.setAccessible(true);
		return (AuthorSlotDTO) m.invoke(null, "INST", "AAS", bundle);
	}

	private static String bundle(String resourceType, String identifier) {
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[{\"resource\":{\"resourceType\":\""
				+ resourceType + "\"" + (identifier == null ? "" : ",\"identifier\":[" + identifier + "]") + "}}]}";
	}

	@Test
	void patientWithUrnOidSystem() throws Exception {
		assertEquals(EXPECTED, patient(bundle("Patient",
				"{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.2\",\"value\":\"RSSMRA22A01A399Z\",\"assigner\":{\"display\":\"MEF\"}}")));
	}

	@Test
	void patientWithPlainOidSystem() throws Exception {
		assertEquals(EXPECTED, patient(bundle("Patient",
				"{\"system\":\"2.16.840.1.113883.2.9.4.3.2\",\"value\":\"RSSMRA22A01A399Z\"}")));
	}

	@Test
	void patientWithoutSystemDefaultsToMef() throws Exception {
		assertEquals(EXPECTED, patient(bundle("Patient", "{\"value\":\"RSSMRA22A01A399Z\"}")));
	}

	@Test
	void patientAlreadyInCxFormat() throws Exception {
		assertEquals(EXPECTED, patient(bundle("Patient",
				"{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.2\",\"value\":\"" + EXPECTED + "\"}")));
	}

	@Test
	void patientMissing() throws Exception {
		assertNull(patient(bundle("Patient", null)));
		assertNull(patient(bundle("Composition", null)));
	}

	@Test
	void authorWithUrnOidSystem() throws Exception {
		AuthorSlotDTO out = author(bundle("Practitioner",
				"{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.2\",\"value\":\"PROVAX00X00X000Y\"}"));
		assertEquals("PROVAX00X00X000Y^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", out.getAuthor());
	}

	@Test
	void patientWithItCoreCodiceFiscaleUriIsMappedToMefOid() throws Exception {
		assertEquals(EXPECTED, patient(bundle("Patient",
				"{\"system\":\"http://hl7.it/fhir/itcore/CodeSystem/cs-codicefiscale\",\"value\":\"RSSMRA22A01A399Z\"}")));
	}

	@Test
	void patientWithUnknownUriFallsBackToMefOid() throws Exception {
		assertEquals(EXPECTED, patient(bundle("Patient",
				"{\"system\":\"http://example.org/ids\",\"value\":\"RSSMRA22A01A399Z\"}")));
	}

	@Test
	void authorIsCompositionAuthorWithItCoreUriMapped() throws Exception {
		String b = "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":["
				+ "{\"fullUrl\":\"urn:uuid:c\",\"resource\":{\"resourceType\":\"Composition\",\"author\":[{\"reference\":\"urn:uuid:p2\"}]}},"
				+ "{\"fullUrl\":\"urn:uuid:p1\",\"resource\":{\"resourceType\":\"Practitioner\",\"id\":\"p1\",\"identifier\":[{\"system\":\"http://hl7.it/fhir/itcore/CodeSystem/cs-codicefiscale\",\"value\":\"MDCPRV80A01H501G\"}]}},"
				+ "{\"fullUrl\":\"urn:uuid:p2\",\"resource\":{\"resourceType\":\"Practitioner\",\"id\":\"p2\",\"identifier\":[{\"system\":\"http://hl7.it/fhir/itcore/CodeSystem/cs-codicefiscale\",\"value\":\"CTRMNN75E42H501H\"}]}}]}";
		assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", author(b).getAuthor());
	}

	@SuppressWarnings("unchecked")
	private static List<String> referenceIds(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("buildReferenceIdListFromFhir", String.class);
		m.setAccessible(true);
		return (List<String>) m.invoke(null, bundle);
	}

	@Test
	void referenceIdListOnlyFromNreRequisition() throws Exception {
		String withNre = "{\"resourceType\":\"Bundle\",\"entry\":[{\"resource\":{\"resourceType\":\"ServiceRequest\","
				+ "\"requisition\":{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.9\",\"value\":\"1300A4000000248\"}}}]}";
		assertEquals(List.of("1300A4000000248^^^&2.16.840.1.113883.2.9.4.3.8&ISO^urn:ihe:iti:xds:2013:order"), referenceIds(withNre));
		String withoutSystem = "{\"resourceType\":\"Bundle\",\"entry\":[{\"resource\":{\"resourceType\":\"ServiceRequest\","
				+ "\"requisition\":{\"value\":\"1300A4000000248\"}}}]}";
		assertTrue(referenceIds(withoutSystem).isEmpty());
	}
}
