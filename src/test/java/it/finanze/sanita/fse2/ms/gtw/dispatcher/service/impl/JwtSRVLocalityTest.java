package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ValidationException;

/**
 * Verifica la validazione XON della locality, applicata ora anche ai flussi FHIR_CREATE/FHIR_REPLACE.
 */
class JwtSRVLocalityTest {

	private final JwtSRV jwtSRV = new JwtSRV();

	@Test
	void xonLocalityIsAccepted() {
		assertDoesNotThrow(() -> jwtSRV.isValidLocality(
				"GTW_NAME^^^^^&2.16.840.1.113883.2.9.4.1.3&ISO^^^^GTW_STRUCTURE"));
	}

	@Test
	void plainLocalityIsRejected() {
		assertThrows(ValidationException.class, () -> jwtSRV.isValidLocality("201123456"));
	}
}
