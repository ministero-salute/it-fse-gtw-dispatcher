package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DocumentMetadataKeyEnum;

/**
 * Verifies the FHIR formatCode derivation: the meta.profile of Bundle/Composition of a managed IG first,
 * then Composition.type (CDA-equivalent template).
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
	void typeCodeUsedWhenTheProfileIsNotManaged() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(LAB_TYPE_CODE, "http://example.org/StructureDefinition/unknown", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void bundleProfileGivesTheFormatCodeWhenTheTypeCodeIsUnmapped() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, "http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertEquals(LAB_FORMAT_DISPLAY, md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}

	@Test
	void compositionProfileGivesTheFormatCodeWhenTheTypeCodeIsUnmapped() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, null, "http://hl7.it/fhir/lab-report/StructureDefinition/composition-it-lab"));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void versionedProfileGivesTheFormatCodeWhenTheTypeCodeIsUnmapped() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, "http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab|1.0.0", null));
		assertEquals(LAB_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	private static final String TM_PROFILES = "http://hl7.it/fhir/telemonitoraggio/StructureDefinition/";
	private static final String TM_FORMAT_CODE = "FHIRDocumentTelemonitoraggio";

	@Test
	void telemonitoringBundleProfilesGiveTheTelemonitoringFormatCode() throws Exception {
		// 53576-5 is the type code of the IG Telemonitoraggio documents: it is not in the type code map,
		// so the formatCode comes from the profile; all four documents of the IG map to the same value
		for (String profile : new String[] { "BundlePianoTM", "BundleRelazioneFinaleTM", "BundleReportRilevazioniTM", "BundleTesserinoDispositiviTM" }) {
			Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle("53576-5", TM_PROFILES + profile, null));
			assertEquals(TM_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE), profile);
			assertEquals("53576-5", md.get(DocumentMetadataKeyEnum.TYPE_CODE), profile);
		}
	}

	@Test
	void telemonitoringCompositionProfilesGiveTheTelemonitoringFormatCode() throws Exception {
		for (String profile : new String[] { "CompositionPianoTM", "CompositionRelazioneFinaleTelemonitoraggio", "CompositionReportRilevazioneTM", "CompositionTesserinoDispositiviTM" }) {
			Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle("53576-5", null, TM_PROFILES + profile));
			assertEquals(TM_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE), profile);
		}
	}

	@Test
	void telemonitoringFormatCodeIsSetEvenWithTheReportTypeCodeUnknownToTheAd() throws Exception {
		// 64296-7 (Report rilevazioni) is not an AD type code: the profile is the only source of the formatCode
		Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle("64296-7", TM_PROFILES + "BundleReportRilevazioniTM", null));
		assertEquals(TM_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void unknownTelemonitoringProfileGivesNoFormatCode() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle("53576-5", TM_PROFILES + "BundleSconosciuto", null));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	private static final String TV_PROFILES = "http://hl7.it/fhir/televisita/StructureDefinition/";
	private static final String TV_TYPE_CODE = "75496-0"; // also in TYPE_CODE_MAP, with the CDA template of the televisita
	private static final String TV_FORMAT_CODE = "FHIRDocumentTelevisita";

	@Test
	void televisitaProfilesGiveTheTelevisitaFormatCode() throws Exception {
		for (String profile : new String[] { "BundleRefertodiTelevisita", "BundleRefertoDiTelevisitaTransaction" }) {
			Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle(TV_TYPE_CODE, TV_PROFILES + profile, null));
			assertEquals(TV_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE), profile);
		}
		Map<DocumentMetadataKeyEnum, Object> md = metadata(bundle(TV_TYPE_CODE, null, TV_PROFILES + "CompositionRefertoTelevisita"));
		assertEquals(TV_FORMAT_CODE, md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void managedProfileWinsOverTheTypeCode() throws Exception {
		// 75496-0 alone gives the CDA template of the televisita ...
		assertEquals("2.16.840.1.113883.2.9.10.1.16.1.1",
				metadata(bundle(TV_TYPE_CODE, null, null)).get(DocumentMetadataKeyEnum.FORMAT_CODE));
		// ... but a managed IG profile decides: the Tesserino dei dispositivi has the same typeCode
		assertEquals(TM_FORMAT_CODE,
				metadata(bundle(TV_TYPE_CODE, TM_PROFILES + "BundleTesserinoDispositiviTM", null)).get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertEquals(TV_FORMAT_CODE,
				metadata(bundle(TV_TYPE_CODE, TV_PROFILES + "BundleRefertodiTelevisita", null)).get(DocumentMetadataKeyEnum.FORMAT_CODE));
		// a lab-report profile wins over a different mapped typeCode
		assertEquals(LAB_FORMAT_CODE,
				metadata(bundle(TV_TYPE_CODE, "http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab", null)).get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void unknownTelevisitaProfileFallsBackToTheTypeCode() throws Exception {
		assertEquals("2.16.840.1.113883.2.9.10.1.16.1.1",
				metadata(bundle(TV_TYPE_CODE, TV_PROFILES + "BundleSconosciuto", null)).get(DocumentMetadataKeyEnum.FORMAT_CODE));
	}

	@Test
	void formatCodeMissingWhenNeitherTypeCodeNorProfileResolves() throws Exception {
		Map<DocumentMetadataKeyEnum, Object> md = metadata(
				bundle(UNMAPPED_TYPE_CODE, "http://example.org/StructureDefinition/unknown", null));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_CODE));
		assertNull(md.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
	}
}
