package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
		// The author is resolved through Composition.author, not taken from the first Practitioner
		String bundle = "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":["
				+ "{\"fullUrl\":\"urn:uuid:c1\",\"resource\":{\"resourceType\":\"Composition\",\"author\":[{\"reference\":\"urn:uuid:p1\"}]}},"
				+ "{\"fullUrl\":\"urn:uuid:p1\",\"resource\":{\"resourceType\":\"Practitioner\",\"identifier\":["
				+ "{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.2\",\"value\":\"PROVAX00X00X000Y\"}]}}]}";
		AuthorSlotDTO out = author(bundle);
		assertEquals("PROVAX00X00X000Y^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", out.getAuthor());
	}

	@Test
	void authorWithoutCompositionAuthorIsNotTakenFromFirstPractitioner() throws Exception {
		AuthorSlotDTO out = author(bundle("Practitioner",
				"{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.2\",\"value\":\"PROVAX00X00X000Y\"}"));
		assertNull(out.getAuthor());
	}
}
