/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * Copyright (C) 2023 Ministero della Salute
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package it.finanze.sanita.fse2.ms.gtw.dispatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.GetDocumentMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationPregressoReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.HealthDataFormatEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.InjectionModeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IConfigSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.FileUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility;

/** Recupero pregresso: blocking error 400 when the document is already published on EDS (EDSpublished = TRUE). */
@Disabled("Test EDSpublished temporaneamente disabilitati")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(Constants.Profile.TEST)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PregressoEdsPublishedTest extends AbstractTest {

	private static final String PDF = "Files/attachment/LAB_OK.pdf";

	@Autowired
	ServletWebServerApplicationContext webServerAppCtxt;

	@MockitoSpyBean
	RestTemplate restTemplate;

	@MockitoSpyBean
	@Qualifier("restTemplateIni")
	RestTemplate restTemplateIni;

	@MockitoBean
	IConfigSRV config;

	@BeforeAll
	void init() {
		when(config.isAuditEnable()).thenReturn(true);
	}

	@Test
	@DisplayName("EDSpublished TRUE -> 400 /msg/eds-published")
	void whenEdsPublishedIsTrue_badRequestIsReturned() throws Exception {
		mockIniMetadata("TRUE");

		HttpClientErrorException ex = Mockito.mock(HttpClientErrorException.class);
		try {
			callPregresso();
		} catch (HttpClientErrorException e) {
			ex = e;
		}

		assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
		JsonNode body = new ObjectMapper().readTree(ex.getResponseBodyAsString());
		assertEquals("/msg/eds-published", body.path("type").asText());
		assertEquals("Documento già pubblicato su EDS.", body.path("title").asText());
		assertEquals("Il metadato EDSpublished del documento è TRUE", body.path("detail").asText());
		assertEquals(400, body.path("status").asInt());
		assertEquals("", body.path("instance").asText());
		assertEquals(false, body.path("traceID").asText().isEmpty());
		assertEquals(false, body.path("spanID").asText().isEmpty());
	}

	@Test
	@DisplayName("EDSpublished FALSE or absent -> the flow goes on")
	void whenEdsPublishedIsFalseOrAbsent_flowGoesOn() throws Exception {
		for (String value : new String[] { "FALSE", null }) {
			mockIniMetadata(value);
			String type = "";
			try {
				callPregresso();
			} catch (HttpClientErrorException e) {
				type = new ObjectMapper().readTree(e.getResponseBodyAsString()).path("type").asText();
			} catch (Exception e) {
				// Later steps (CDA validation, EDS) are not mocked here: only the EDSpublished check matters.
			}
			assertNotEquals("/msg/eds-published", type, "EDSpublished=" + value + " must not block the request");
		}
	}

	private void mockIniMetadata(String edsPublished) {
		GetDocumentMetadataDTO metadata = new GetDocumentMetadataDTO();
		metadata.setUuid(StringUtility.generateUUID());
		metadata.setErrorMessage(null);
		metadata.setEdsPublished(edsPublished);
		metadata.setDocumentType("('11502-2^^2.16.840.1.113883.6.1')");
		Mockito.doReturn(new ResponseEntity<>(metadata, HttpStatus.OK)).when(restTemplateIni)
				.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(GetDocumentMetadataDTO.class));
	}

	private ResponseEntity<String> callPregresso() throws Exception {
		byte[] pdf = FileUtility.getFileFromInternalResources(PDF);

		PublicationPregressoReqDTO body = new PublicationPregressoReqDTO();
		body.setIdentificativoDoc("2.16.840.1.113883.2.9.2.120.4.4^" + TestConstants.documentId);
		body.setIdentificativoRep("2.16.840.1.113883.2.9.2.120.4.5.1");
		body.setTipologiaStruttura("Ospedale");
		body.setTipoDocumentoLivAlto("REF");
		body.setAssettoOrganizzativo("AD_PSC055");
		body.setTipoAttivitaClinica("CON");
		body.setIdentificativoSottomissione("2.16.840.1.113883.2.9.2.120.4.4.1");
		body.setAdministrativeRequest(List.of("SSN"));
		body.setMode(InjectionModeEnum.ATTACHMENT);
		body.setHealthDataFormat(HealthDataFormatEnum.CDA);

		LinkedMultiValueMap<String, Object> map = new LinkedMultiValueMap<>();
		map.add("file", new ByteArrayResource(pdf) {
			@Override
			public String getFilename() {
				return "file.pdf";
			}
		});
		map.add("requestBody", new ObjectMapper().writeValueAsString(body));

		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.MULTIPART_FORM_DATA);
		headers.set(Constants.Headers.JWT_HEADER, generateJwt(pdf, true, EventTypeEnum.PUBLICATION));

		String url = "http://localhost:" + webServerAppCtxt.getWebServer().getPort()
				+ webServerAppCtxt.getServletContext().getContextPath() + "/v1/pregresso";
		return new RestTemplate().exchange(url, HttpMethod.POST, new HttpEntity<>(map, headers), String.class);
	}
}
