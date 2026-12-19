package it.finanze.sanita.fse2.ms.gtw.dispatcher.isolation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IFhirMappingClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IFhirValidatorClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.controller.impl.AbstractCTL;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ValidationFhirResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ActivityEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.IssueSeverityEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ValidationException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.facade.ICdaFacadeSRV;

/**
 * Verifies that direct FHIR validation is routed to the fhir-validator for IG-based bundles and to the
 * fhir-mapping-engine (normative R4 + traversability) for plain R4 bundles.
 */
@Tag("ISOLATION")
class FhirValidationRoutingIsolationTest extends AbstractCTL {

	private static final String IG_BUNDLE = "{\"resourceType\":\"Bundle\",\"type\":\"document\","
			+ "\"meta\":{\"profile\":[\"http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab\"]},"
			+ "\"entry\":[{\"resource\":{\"resourceType\":\"Composition\"}}]}";
	private static final String IG_COMPOSITION_BUNDLE = "{\"resourceType\":\"Bundle\",\"type\":\"document\","
			+ "\"entry\":[{\"resource\":{\"resourceType\":\"Composition\","
			+ "\"meta\":{\"profile\":[\"http://hl7.it/fhir/lab-report/StructureDefinition/composition-it-lab|0.2.0\"]}}}]}";
	private static final String R4_BUNDLE = "{\"resourceType\":\"Bundle\",\"type\":\"document\","
			+ "\"meta\":{\"profile\":[\"http://example.org/StructureDefinition/other\"]},"
			+ "\"entry\":[{\"resource\":{\"resourceType\":\"Composition\"}}]}";

	private IFhirValidatorClient igValidator;
	private IFhirMappingClient mappingEngine;
	private ICdaFacadeSRV facade;

	@BeforeEach
	void dependencies() {
		igValidator = mock(IFhirValidatorClient.class);
		mappingEngine = mock(IFhirMappingClient.class);
		facade = mock(ICdaFacadeSRV.class);
		ReflectionTestUtils.setField(this, "fhirValidatorClient", igValidator);
		ReflectionTestUtils.setField(this, "fhirClient", mappingEngine);
		ReflectionTestUtils.setField(this, "cdaFacadeSRV", facade);
	}

	private static String telemonitoringBundle(String bundleProfile) {
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"meta\":{\"profile\":[\"http://hl7.it/fhir/telemonitoraggio/StructureDefinition/" + bundleProfile + "\"]},"
				+ "\"entry\":[{\"resource\":{\"resourceType\":\"Composition\"}}]}";
	}

	@Test
	void recognisesTheFourTelemonitoringBundlesAsIgBased() {
		for (String profile : new String[] { "BundlePianoTM", "BundleRelazioneFinaleTM", "BundleReportRilevazioniTM", "BundleTesserinoDispositiviTM" }) {
			assertTrue(isIgBasedBundle(telemonitoringBundle(profile)), profile);
		}
		// a versioned canonical URL is recognised too
		assertTrue(isIgBasedBundle(telemonitoringBundle("BundlePianoTM").replace("BundlePianoTM", "BundlePianoTM|0.1.0")));
		// a profile with the same prefix that does not belong to the IG is not routed to the fhir-validator
		assertFalse(isIgBasedBundle(telemonitoringBundle("BundleSconosciuto")));
	}

	@Test
	void recognisesTheTelevisitaProfilesAsIgBased() {
		String base = "http://hl7.it/fhir/televisita/StructureDefinition/";
		for (String profile : new String[] { "BundleRefertodiTelevisita", "BundleRefertoDiTelevisitaTransaction" }) {
			String bundle = "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"meta\":{\"profile\":[\"" + base + profile + "\"]},"
					+ "\"entry\":[{\"resource\":{\"resourceType\":\"Composition\"}}]}";
			assertTrue(isIgBasedBundle(bundle), profile);
		}
		String composition = "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[{\"resource\":{\"resourceType\":\"Composition\","
				+ "\"meta\":{\"profile\":[\"" + base + "CompositionRefertoTelevisita\"]}}}]}";
		assertTrue(isIgBasedBundle(composition));
		String unknown = "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"meta\":{\"profile\":[\"" + base + "BundleSconosciuto\"]},"
				+ "\"entry\":[{\"resource\":{\"resourceType\":\"Composition\"}}]}";
		assertFalse(isIgBasedBundle(unknown));
	}

	@Test
	void recognisesTelemonitoringCompositionProfile() {
		String bundle = "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[{\"resource\":{\"resourceType\":\"Composition\","
				+ "\"meta\":{\"profile\":[\"http://hl7.it/fhir/telemonitoraggio/StructureDefinition/CompositionReportRilevazioneTM\"]}}}]}";
		assertTrue(isIgBasedBundle(bundle));
	}

	@Test
	void recognisesIgBasedBundles() {
		assertTrue(isIgBasedBundle(IG_BUNDLE));
		assertTrue(isIgBasedBundle(IG_COMPOSITION_BUNDLE));
		assertFalse(isIgBasedBundle(R4_BUNDLE));
		assertFalse(isIgBasedBundle("{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[]}"));
	}

	@Test
	void igBundleIsValidatedByFhirValidator() {
		when(igValidator.validate(anyString(), anyString())).thenReturn(new ValidationFhirResponseDTO(List.of()));

		fhirValidate(IG_BUNDLE, ActivityEnum.VERIFICA, "wii", "issuer");

		verify(igValidator).validate(IG_BUNDLE, "wii");
		verifyNoInteractions(mappingEngine);
	}

	@Test
	void r4BundleIsValidatedByMappingEngine() {
		when(mappingEngine.validateBundleR4(any())).thenReturn(result("NORMATIVE_R4"));

		fhirValidate(R4_BUNDLE, ActivityEnum.VERIFICA, "wii", "issuer");

		verify(mappingEngine).validateBundleR4(argThat(dto -> R4_BUNDLE.equals(dto.getBundleJson())));
		verifyNoInteractions(igValidator);
	}

	@Test
	void r4ErrorsRejectTheBundle() {
		when(mappingEngine.validateBundleR4(any()))
				.thenReturn(result("TRAVERSABILITY", issue("ERROR", "Resource or reference is not reachable from the Composition", "DiagnosticReport/1")));

		ValidationException ex = assertThrows(ValidationException.class,
				() -> fhirValidate(R4_BUNDLE, ActivityEnum.VERIFICA, "wii", "issuer"));
		assertTrue(ex.getError().getDetail().contains("[TRAVERSABILITY]"));
		assertTrue(ex.getError().getDetail().contains("DiagnosticReport/1"));
	}

	@Test
	void r4WarningsAreReturnedWithoutRejecting() {
		when(mappingEngine.validateBundleR4(any())).thenReturn(result("NORMATIVE_R4", issue("WARNING", "Best practice", "Bundle")));

		String warning = fhirValidate(R4_BUNDLE, ActivityEnum.VALIDATION, "wii", "issuer");

		assertTrue(warning.contains("Best practice"));
		verify(facade).create(anyString(), eq("wii"), isNull(), isNull());
	}

	@Test
	void mapsValidationResultsToIssues() {
		FhirValidationDTO validation = result("NORMATIVE_R4", issue("fatal", "broken", null), issue("unknown", "odd", "A"));
		ValidationFhirResponseDTO out = toValidationFhirResponse(validation);

		assertEquals(2, out.getIssues().size());
		assertEquals(IssueSeverityEnum.FATAL, out.getIssues().get(0).getSeverity());
		assertNull(out.getIssues().get(0).getPath());
		// Unknown severities are treated as errors, so they are never silently accepted
		assertEquals(IssueSeverityEnum.ERROR, out.getIssues().get(1).getSeverity());
		assertTrue(toValidationFhirResponse(null).getIssues().isEmpty());
	}

	private static FhirValidationDTO result(String type, FhirValidationDTO.ValidationIssueDTO... issues) {
		FhirValidationDTO.ValidationResultDTO result = new FhirValidationDTO.ValidationResultDTO();
		result.setType(type);
		result.setIssues(List.of(issues));
		FhirValidationDTO out = new FhirValidationDTO();
		out.setResults(List.of(result));
		return out;
	}

	private static FhirValidationDTO.ValidationIssueDTO issue(String severity, String message, String path) {
		FhirValidationDTO.ValidationIssueDTO issue = new FhirValidationDTO.ValidationIssueDTO();
		issue.setSeverity(severity);
		issue.setMessage(message);
		issue.setPaths(path == null ? null : List.of(path));
		return issue;
	}
}
