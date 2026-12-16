package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DocumentMetadataKeyEnum;

/**
 * Verifies the FHIR formatCode derivation: from Composition.type (CDA-equivalent template) first,
 * then from the meta.profile of Bundle/Composition as a fallback.
 */
class FhirSRVFormatCodeTest {

	private static final String LAB_FORMAT_CODE = "2.16.840.1.113883.2.9.10.1.1";
	private static final String LAB_FORMAT_DISPLAY = "Referto di Laboratorio";
	private static final String LAB_TYPE_CODE = "11502-2";
	// A LOINC code with no single CDA template: the formatCode can only come from the profile
	private static final String UNMAPPED_TYPE_CODE = "57833-6";

	@SuppressWarnings("unchecked")
	private static Map<DocumentMetadataKeyEnum, Object> metadata(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("extractMetadataFromFhirBundle", String.class);
		m.setAccessible(true);
		return (Map<DocumentMetadataKeyEnum, Object>) m.invoke(new FhirSRV(), bundle);
	}

	private static String bundle(String typeCode, String bundleProfile, String compositionProfile) {
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\""
				+ (bundleProfile == null ? "" : ",\"meta\":{\"profile\":[\"" + bundleProfile + "\"]}")
				+ ",\"entry\":[{\"resource\":{\"resourceType\":\"Composition\""
				+ (compositionProfile == null ? "" : ",\"meta\":{\"profile\":[\"" + compositionProfile + "\"]}")
				+ ",\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + typeCode + "\"}]}}}]}";
	}

	@Test
	void formatCodeFromTypeCodeWithoutProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle(LAB_TYPE_CODE, null, null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertEquals(LAB_FORMAT_DISPLAY, md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}

	@Test
	void typeCodeWinsOverProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(LAB_TYPE_CODE, "http://example.org/StructureDefinition/unknown", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void fallbackToBundleProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, "http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertEquals(LAB_FORMAT_DISPLAY, md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}

	@Test
	void fallbackToCompositionProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, null, "http://hl7.it/fhir/lab-report/StructureDefinition/composition-it-lab"));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void fallbackToVersionedProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, "http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab|1.0.0", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void formatCodeMissingWhenNeitherTypeCodeNorProfileResolves() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, "http://example.org/StructureDefinition/unknown", null));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}
}
