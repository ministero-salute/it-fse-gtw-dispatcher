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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.client.impl;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirDocumentDTO;
import java.net.URI;
import java.util.List;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IFhirMappingClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.FlowsCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.MicroservicesURLCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.UpdateDocumentReferenceRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.TransformResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ConnectionRefusedException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class FhirMappingClient implements IFhirMappingClient {

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private MicroservicesURLCFG msUrlCFG;

	@Autowired
	private FlowsCFG flowsCFG;

	@Override
	public TransformResDTO callConvertCdaInBundle(final FhirResourceDTO resourceToConvert) {
		TransformResDTO out = null;
		log.debug("Fhir Mapping Client - Calling Fhir Mapping to execute conversion");
		UriComponentsBuilder urlBuilder = UriComponentsBuilder.fromUriString(msUrlCFG.getFhirMappingEngineHost() + "/v1/documents/transform");
		// Le validazioni vengono passate solo se configurate
		List<String> validations = flowsCFG.getPublicationFlowValidations();
		if (validations != null && !validations.isEmpty()) {
			urlBuilder.queryParam("validations", validations);
		}
		if (flowsCFG.isIncludeRemovalReport()) {
			urlBuilder.queryParam("includeRemovalReport", true);
		}

		String url = urlBuilder.build().toUriString();
		HttpHeaders headers = new HttpHeaders();
		headers.set("Content-Type", "application/json");
		HttpEntity<?> entity = new HttpEntity<>(resourceToConvert, headers);
		try {
			out = restTemplate.postForObject(url, entity, TransformResDTO.class);
		} catch(ResourceAccessException cex) {
			log.error("Connect error while call document transform :",cex);
			throw new ConnectionRefusedException(msUrlCFG.getFhirMappingEngineHost(),"Connection refused");
		}
		return out;
	}

    @Override
    public TransformResDTO updateDocumentReferenceClient(UpdateDocumentReferenceRequestDTO updateDto) {
        final URI uri = UriComponentsBuilder.fromUriString(msUrlCFG.getFhirMappingEngineHost() + "/v1/documents/transform/update").build().toUri();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<UpdateDocumentReferenceRequestDTO> entity = new HttpEntity<>(updateDto, headers);

        ResponseEntity<TransformResDTO> response = restTemplate.exchange(uri, HttpMethod.POST, entity, TransformResDTO.class);
        return response.getBody();

    }
    @Override
    public TransformResDTO addDocumentReferenceToBundle(FhirDocumentDTO fhirDocumentDTO) {
        TransformResDTO out = null;
        log.debug("Fhir Mapping Client - Calling Fhir Mapping to execute Document Reference addon");
        String url = msUrlCFG.getFhirMappingEngineHost() + "/v1/documents/transform/add-document-reference";
        HttpHeaders headers = new HttpHeaders();
        headers.set("Content-Type", "application/json");
        HttpEntity<FhirDocumentDTO> entity = new HttpEntity<>(fhirDocumentDTO, headers);
        try {
            out = restTemplate.postForObject(url, entity, TransformResDTO.class);
        } catch(ResourceAccessException cex) {
            log.error("Connect error while call document transform :",cex);
            throw new ConnectionRefusedException(msUrlCFG.getFhirMappingEngineHost(),"Connection refused");
        } catch(Exception ex){
            log.error("Error while convert cda in bundle :",ex);
            throw new BusinessException("Error while convert cda in bundle :", ex);
        }
        return out;

    }

    @Override
    public TransformResDTO callConvertDocumentInTransaction(FhirDocumentDTO resourceDTO) {
        TransformResDTO out = null;
        log.debug("Fhir Mapping Client - Calling Fhir Mapping to execute conversion");
        String url = msUrlCFG.getFhirMappingEngineHost() + "/v1/documents/transform/document-to-transaction";
        HttpHeaders headers = new HttpHeaders();
        headers.set("Content-Type", "application/json");
        HttpEntity<FhirDocumentDTO> entity = new HttpEntity<>(resourceDTO, headers);
        try {
            out = restTemplate.postForObject(url, entity, TransformResDTO.class);
        } catch(ResourceAccessException cex) {
            log.error("Connect error while call document transform :",cex);
            throw new ConnectionRefusedException(msUrlCFG.getFhirMappingEngineHost(),"Connection refused");
        } catch(Exception ex){
            log.error("Error while convert cda in bundle :",ex);
      throw new BusinessException("Error while convert cda in bundle :", ex);
        }
        return out;
    }

    @Override
    public FhirValidationDTO validateBundleR4(FhirDocumentDTO documentDTO) {
        FhirValidationDTO out = null;
        log.debug("Fhir Mapping Client - Calling Fhir Mapping to validate bundle (normative R4 + traversability)");
        String url = UriComponentsBuilder.fromUriString(msUrlCFG.getFhirMappingEngineHost() + "/v1/documents/validate")
                .queryParam("validations", "NORMATIVE_R4", "TRAVERSABILITY")
                .build().toUriString();
        HttpHeaders headers = new HttpHeaders();
        headers.set("Content-Type", "application/json");
        HttpEntity<FhirDocumentDTO> entity = new HttpEntity<>(documentDTO, headers);
        try {
            out = restTemplate.postForObject(url, entity, FhirValidationDTO.class);
        } catch(ResourceAccessException cex) {
            log.error("Connect error while call bundle validation :",cex);
            throw new ConnectionRefusedException(msUrlCFG.getFhirMappingEngineHost(),"Connection refused");
        } catch(Exception ex){
            log.error("Error while validating bundle :",ex);
            throw new BusinessException("Error while validating bundle :", ex);
        }
        return out;
    }
}
