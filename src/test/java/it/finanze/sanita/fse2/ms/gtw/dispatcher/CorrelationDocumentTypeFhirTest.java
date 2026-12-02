package it.finanze.sanita.fse2.ms.gtw.dispatcher;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.MetadataValidationException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.ad.strategy.ad264.CorrelationDocumentType264Validator;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.ad.strategy.ad264.enums.DocumentType264Enum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.ad.strategy.ad264.enums.TipoDocAltoLivAd264Enum;

/**
 * Correlazione typeCode (da resource_hl7_type del JWT) / tipoDocumentoLivAlto,
 * applicata ora anche alla pubblicazione FHIR come nel flusso CDA.
 */
class CorrelationDocumentTypeFhirTest {

	private static final String LAB_HL7_TYPE = "('11502-2^^2.16.840.1.113883.6.1')";

	private static boolean check(String resourceHl7Type, String classCode) {
		return CorrelationDocumentType264Validator.isValid(
				DocumentType264Enum.getByCode(StringUtility.extractHl7TypeCode(resourceHl7Type)),
				TipoDocAltoLivAd264Enum.getByCode(classCode));
	}

	@Test
	void labWithRefIsAccepted() {
		assertTrue(check(LAB_HL7_TYPE, "REF"));
	}

	@Test
	void labWithLdoIsRejected() {
		assertThrows(MetadataValidationException.class, () -> check(LAB_HL7_TYPE, "LDO"));
	}
}
