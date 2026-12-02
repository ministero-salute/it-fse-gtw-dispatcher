package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DocumentMetadataKeyEnum;

/**
 * Verifica la derivazione del FormatCode FHIR da meta.profile di Bundle/Composition.
 */
class FhirSRVFormatCodeTest {

	private static final String LAB_FORMAT_CODE = "2.16.840.1.113883.2.9.10.1.1";
	private static final String LAB_FORMAT_DISPLAY = "Referto di Laboratorio";

	@SuppressWarnings("unchecked")
	private static Map<DocumentMetadataKeyEnum, Object> metadata(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("extractMetadataFromFhirBundle", String.class);
		m.setAccessible(true);
		return (Map<DocumentMetadataKeyEnum, Object>) m.invoke(new FhirSRV(), bundle);
	}

	private static String bundle(String bundleProfile, String compositionProfile) {
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\""
				+ (bundleProfile == null ? "" : ",\"meta\":{\"profile\":[\"" + bundleProfile + "\"]}")
				+ ",\"entry\":[{\"resource\":{\"resourceType\":\"Composition\""
				+ (compositionProfile == null ? "" : ",\"meta\":{\"profile\":[\"" + compositionProfile + "\"]}")
				+ ",\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"11502-2\"}]}}}]}";
	}

	@Test
	void formatCodeFromBundleProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle("http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertEquals(LAB_FORMAT_DISPLAY, md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}

	@Test
	void formatCodeFromCompositionProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(null, "http://hl7.it/fhir/lab-report/StructureDefinition/composition-it-lab"));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertEquals(LAB_FORMAT_DISPLAY, md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}

	@Test
	void formatCodeFromVersionedProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle("http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab|1.0.0", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void formatCodeMissingForUnknownProfile() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle("http://example.org/StructureDefinition/unknown", null));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}
}
