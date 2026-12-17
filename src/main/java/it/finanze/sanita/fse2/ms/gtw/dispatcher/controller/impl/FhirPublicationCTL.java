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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.controller.impl;

import static it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.App.MISSING_WORKFLOW_PLACEHOLDER;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventStatusEnum.SUCCESS;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RestExecutionResultEnum.FHIR_MAPPING_ERROR;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RestExecutionResultEnum.GENERIC_ERROR;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.createMasterIdError;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.createReqMasterIdError;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.getDocumentType;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.isValidMasterId;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility.encodeSHA256;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility.isNullOrEmpty;

import java.io.IOException;
import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.google.gson.Gson;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IIniClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.Misc;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.ValidationCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.controller.IFhirPublicationCTL;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.GetDocumentMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.IndexerValueDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTPayloadDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.PersonDto;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ValidationCreationInputDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ValidationDataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.IniReferenceRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationCreateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationReplaceReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreateReplaceWiiDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.ErrorResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.LogTraceInfoDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.PublicationResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DestinationTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ErrorInstanceEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.OperationLogEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ProcessorOperationEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ResultLogEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ConnectionRefusedException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.IniException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.NoRecordFoundException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ValidationException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.logging.LoggerHelper;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IErrorHandlerSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IFhirSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IKafkaSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.facade.ICdaFacadeSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl.IniEdsInvocationSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.ad.strategy.ad264.CorrelationDocumentType264Validator;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.ad.strategy.ad264.enums.DocumentType264Enum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.ad.strategy.ad264.enums.TipoDocAltoLivAd264Enum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.ValidationUtility;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/**
 *  Publication controller.
 */
@Slf4j
@RestController
public class FhirPublicationCTL extends AbstractCTL implements IFhirPublicationCTL {

	@Autowired
	private IKafkaSRV kafkaSRV;

	@Autowired
	private IFhirSRV documentReferenceSRV;

	@Autowired
	private IniEdsInvocationSRV iniInvocationSRV;

	@Autowired
	private LoggerHelper logger;

	@Autowired
	private ICdaFacadeSRV cdaSRV;

	@Autowired
	private IErrorHandlerSRV errorHandlerSRV;

	@Autowired
	private IIniClient iniClient;

	@Autowired
	private ValidationCFG validationCFG;

	@Autowired
	private it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IIssuerSRV issuerSRV;

	@Autowired
	private it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IConfigSRV configSRV;

	@Override
	public ResponseEntity<PublicationResDTO> create(final FhirPublicationCreateReqDTO requestBody, final MultipartFile file, final HttpServletRequest request) {
		final Date startDateOperation = new Date();
		final LogTraceInfoDTO traceInfoDTO = getLogTraceInfo();

		log.info("[START] {}() with arguments {}={}, {}={}, {}={}","create","traceId", traceInfoDTO.getTraceID(),"wif", requestBody.getWorkflowInstanceId(),"idDoc", requestBody.getUniqueId());

		final JWTPayloadDTO jwtPayloadToken = extractAndValidateJWT(request, EventTypeEnum.FHIR_CREATE);
		request.setAttribute("JWT_ISSUER", jwtPayloadToken.getIss());
		ValidationCreationInputDTO validationInfo = new ValidationCreationInputDTO();
		validationInfo.setValidationData(new ValidationDataDTO(null, false, MISSING_WORKFLOW_PLACEHOLDER, null, null, new Date()));

		String callbackUrl = request.getHeader("X-Callback-Url");
		try {
			validationInfo = publicationAndReplace(file, request, false, null, traceInfoDTO,jwtPayloadToken,callbackUrl);
            ResourceDTO resourceDTO = validationInfo.getFhirResource();
            ResourceDTO transactionResourceDTO = documentReferenceSRV.convertDocumentToTransaction(resourceDTO.getBundleJson());
            //propagate metadata
			transactionResourceDTO.setDocumentEntryJson(resourceDTO.getDocumentEntryJson());
			transactionResourceDTO.setSubmissionSetEntryJson(resourceDTO.getSubmissionSetEntryJson());
            validationInfo.setFhirResource(transactionResourceDTO);
            postExecutionCreate(startDateOperation, traceInfoDTO, validationInfo,callbackUrl,jwtPayloadToken);
		} catch (ConnectionRefusedException ce) {
			errorHandlerSRV.connectionRefusedExceptionHandler(startDateOperation, validationInfo.getValidationData(), jwtPayloadToken, validationInfo.getJsonObj(), traceInfoDTO, ce, true, getDocumentType(validationInfo.getDocument()));
		} catch (final ValidationException e) {
			errorHandlerSRV.publicationValidationExceptionHandler(startDateOperation, validationInfo.getValidationData(), jwtPayloadToken, validationInfo.getJsonObj(), traceInfoDTO, e, true, getDocumentType(validationInfo.getDocument()));
		} catch (IOException e) {
            throw new RuntimeException(e);
        }

        String warning = "";

		if (validationInfo.getJsonObj().getMode() == null) {
			warning = Misc.WARN_EXTRACTION_SELECTION;
		}

		log.info("[EXIT] {}() with arguments {}={}, {}={}, {}={}","create","traceId", traceInfoDTO.getTraceID(),"wif", requestBody.getWorkflowInstanceId(),"idDoc", requestBody.getUniqueId());

		return new ResponseEntity<>(new PublicationResDTO(traceInfoDTO, warning, validationInfo.getValidationData().getWorkflowInstanceId()), HttpStatus.CREATED);
	}

	private void postExecutionCreate(final Date startDateOperation, final LogTraceInfoDTO traceInfoDTO,
			ValidationCreationInputDTO validationInfo,final String callbackUrl, JWTPayloadDTO jwtPayloadToken) {
		iniInvocationSRV.insert(validationInfo.getValidationData().getWorkflowInstanceId(), validationInfo.getFhirResource(), jwtPayloadToken);

		String idDoc = validationInfo.getJsonObj().getIdentificativoDoc();

		final IndexerValueDTO kafkaValue = new IndexerValueDTO();
		kafkaValue.setWorkflowInstanceId(validationInfo.getValidationData().getWorkflowInstanceId());
		kafkaValue.setIdDoc(idDoc);
		kafkaValue.setEdsDPOperation(ProcessorOperationEnum.PUBLISH);
		kafkaValue.setEdsPublished(!configSRV.isRemoveEds() && issuerSRV.isEdsEnabledForIssuer(jwtPayloadToken.getIss()));

		kafkaSRV.notifyChannel(idDoc, new Gson().toJson(kafkaValue), validationInfo.getJsonObj().getTipoDocumentoLivAlto(), DestinationTypeEnum.INDEXER);
		kafkaSRV.sendPublicationStatus(traceInfoDTO.getTraceID(), validationInfo.getValidationData().getWorkflowInstanceId(), SUCCESS, null, validationInfo.getJsonObj(), jwtPayloadToken,callbackUrl);

		logger.info(Constants.App.LOG_TYPE_CONTROL,validationInfo.getValidationData().getWorkflowInstanceId(),String.format("Publication CDA completed for workflow instance id %s", validationInfo.getValidationData().getWorkflowInstanceId()), OperationLogEnum.PUB_CDA2, ResultLogEnum.OK, startDateOperation, getDocumentType(validationInfo.getDocument()), jwtPayloadToken,null,
				idDoc);
	}

	@Override
	public ResponseEntity<PublicationResDTO> replace(final String idDoc, final FhirPublicationReplaceReqDTO requestBody, final MultipartFile file, final HttpServletRequest request) {

		final Date startDateOperation = new Date();
		final LogTraceInfoDTO traceInfoDTO = getLogTraceInfo();

		final JWTPayloadDTO jwtPayloadToken = extractAndValidateJWT(request, EventTypeEnum.FHIR_REPLACE);
		request.setAttribute("JWT_ISSUER", jwtPayloadToken.getIss());
		
		ValidationCreationInputDTO validationInfo = new ValidationCreationInputDTO();
		validationInfo.setValidationData(new ValidationDataDTO(null, false, MISSING_WORKFLOW_PLACEHOLDER, null, null, new Date()));

		String callbackUrl = request.getHeader("X-Callback-Url");
		try {
			if(!isValidMasterId(idDoc)) throw new ValidationException(createReqMasterIdError());
            validationInfo = publicationAndReplace(file, request, true, null, traceInfoDTO,jwtPayloadToken,callbackUrl);
            ResourceDTO resourceDTO = validationInfo.getFhirResource();
            ResourceDTO transactionResourceDTO = documentReferenceSRV.convertDocumentToTransaction(resourceDTO.getBundleJson());
            //propagate metadata
            transactionResourceDTO.setDocumentEntryJson(resourceDTO.getDocumentEntryJson());
            transactionResourceDTO.setSubmissionSetEntryJson(resourceDTO.getSubmissionSetEntryJson());
            validationInfo.setFhirResource(transactionResourceDTO);
            postExecutionCreate(startDateOperation, traceInfoDTO, validationInfo,callbackUrl,jwtPayloadToken);

			log.info("[START] {}() with arguments {}={}, {}={}, {}={}","replace","traceId", traceInfoDTO.getTraceID(),"wif", validationInfo.getValidationData().getWorkflowInstanceId(),"idDoc", idDoc);

			IniReferenceRequestDTO iniReq = new IniReferenceRequestDTO(idDoc, jwtPayloadToken);
			GetDocumentMetadataDTO docMetadata = iniClient.documentMetadata(iniReq, validationInfo.getValidationData().getWorkflowInstanceId());
	
			if (docMetadata == null || !isNullOrEmpty(docMetadata.getErrorMessage())) {
				String errMsg = docMetadata != null ? docMetadata.getErrorMessage() : "Risposta null da get-document-metadata";
				log.error("Errore. Nessun riferimento trovato: {}", errMsg);
				throw new IniException(errMsg, validationInfo.getValidationData().getWorkflowInstanceId());
			}
	
			String uuid = docMetadata.getUuid();
			if (uuid == null || uuid.isEmpty()) {
				log.error("Errore. Nessun riferimento UUID trovato per il documento: {}", idDoc);
				throw new IniException("Errore. Nessun riferimento trovato.",
						validationInfo.getValidationData().getWorkflowInstanceId());
			}
	
			log.debug("Executing replace of document: {}", idDoc);
			iniInvocationSRV.replace(validationInfo.getValidationData().getWorkflowInstanceId(), validationInfo.getFhirResource(), jwtPayloadToken, uuid);
	
			final IndexerValueDTO kafkaValue = new IndexerValueDTO();
			kafkaValue.setWorkflowInstanceId(validationInfo.getValidationData().getWorkflowInstanceId());
			kafkaValue.setIdDoc(idDoc);
			kafkaValue.setEdsDPOperation(ProcessorOperationEnum.REPLACE);
			kafkaValue.setEdsPublished(!configSRV.isRemoveEds() && "TRUE".equals(docMetadata.getEdsPublished()));

			kafkaSRV.notifyChannel(idDoc, new Gson().toJson(kafkaValue), validationInfo.getJsonObj().getTipoDocumentoLivAlto(), DestinationTypeEnum.INDEXER);
			kafkaSRV.sendReplaceStatus(traceInfoDTO.getTraceID(), validationInfo.getValidationData().getWorkflowInstanceId(), SUCCESS, null, validationInfo.getJsonObj(), jwtPayloadToken,callbackUrl);

			logger.info(Constants.App.LOG_TYPE_CONTROL,validationInfo.getValidationData().getWorkflowInstanceId(),String.format("Replace CDA completed for workflow instance id %s", validationInfo.getValidationData().getWorkflowInstanceId()), OperationLogEnum.REPLACE_CDA2, ResultLogEnum.OK, startDateOperation,
					getDocumentType(validationInfo.getDocument()), jwtPayloadToken,null,idDoc);
		} catch (ConnectionRefusedException ce) {
			errorHandlerSRV.connectionRefusedExceptionHandler(startDateOperation, validationInfo.getValidationData(), jwtPayloadToken, validationInfo.getJsonObj(), traceInfoDTO, ce, false, getDocumentType(validationInfo.getDocument()));
		} catch (final ValidationException e) {
			errorHandlerSRV.publicationValidationExceptionHandler(startDateOperation, validationInfo.getValidationData(), jwtPayloadToken, validationInfo.getJsonObj(), traceInfoDTO, e, false, getDocumentType(validationInfo.getDocument()));
		} catch (IOException e) {
            throw new RuntimeException(e);
        }

        String warning = "";

		if (validationInfo.getJsonObj().getMode() == null) {
			warning = Misc.WARN_EXTRACTION_SELECTION;
		}

		log.info("[EXIT] {}() with arguments {}={}, {}={}, {}={}","replace","traceId", traceInfoDTO.getTraceID(),"wif", validationInfo.getValidationData().getWorkflowInstanceId(),"idDoc", idDoc);
		return new ResponseEntity<>(new PublicationResDTO(traceInfoDTO, warning, validationInfo.getValidationData().getWorkflowInstanceId()), HttpStatus.OK);
	}
 

	private ValidationDataDTO executePublicationReplace(final ValidationCreationInputDTO validation,
			final JWTPayloadDTO jwtPayloadToken, FhirPublicationReqDTO jsonObj, final byte[] bytePDF,
			final String bundle) {
		ValidationDataDTO validationInfo = null;
		
		validationInfo = getValidationInfoFhirBundle(bundle, jsonObj.getWorkflowInstanceId());
		
		validation.setValidationData(validationInfo);  

		cdaSRV.consumeHash(validationInfo.getHash());
		
		ValidationUtility.checkDayAfterValidation(validationInfo.getInsertionDate(), validationCFG.getDaysAllowToPublishAfterValidation());
		
		final String documentSha256 = encodeSHA256(bytePDF);
		validation.setDocumentSha(documentSha256);

		validateDocumentHash(documentSha256, jwtPayloadToken);

		ResourceDTO fhirMappingResult = buildMetadata(validationInfo.getTransformID(), validationInfo.getEngineID(), jwtPayloadToken, jsonObj, bytePDF, bundle,documentSha256);
		validation.setFhirResource(fhirMappingResult);
		return validationInfo;
	}

	private ResourceDTO buildMetadata(String transformId, String engineId,
			final JWTPayloadDTO jwtPayloadToken, FhirPublicationReqDTO jsonObj, final byte[] bytePDF,
			final String bundle, final String documentSha256) {
		String sha1 = StringUtility.encodeSHA1(bytePDF);
		
		ResourceDTO fhirResourcesDTO = null;
		try {
			fhirResourcesDTO = documentReferenceSRV.createFhirResourcesFromBundle(bundle, jwtPayloadToken.getSubject_role(), jsonObj, bytePDF.length, documentSha256, 
					jwtPayloadToken.getSubject_organization_id(), jwtPayloadToken.getLocality(), sha1, jwtPayloadToken.getPerson_id());
			
			if(!StringUtility.isNullOrEmpty(fhirResourcesDTO.getErrorMessage())){
					final ErrorResponseDTO error = ErrorResponseDTO.builder()
							.type(FHIR_MAPPING_ERROR.getType())
							.title(FHIR_MAPPING_ERROR.getTitle())
							.instance(ErrorInstanceEnum.FHIR_RESOURCE_ERROR.getInstance())
							.detail(fhirResourcesDTO.getErrorMessage()).build();

					throw new ValidationException(error);
				
			}			
 		} catch (ValidationException ve) {
			// Already carries its own type/instance (e.g. mandatory INI metadata missing): do not reshape it
			throw ve;
		} catch(Exception ex) {
 			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.type(GENERIC_ERROR.getType())
					.title(GENERIC_ERROR.getTitle())
					.instance(ErrorInstanceEnum.INVALID_DATE_FORMAT.getInstance())
					.detail(ex.getMessage()).build();

			throw new ValidationException(error);

 		}

		return fhirResourcesDTO;
	}
	
	public static PersonDto parsePersonId(String personId) {
	    if (personId == null || personId.isEmpty()) {
	        return null;
	    }

	    String fiscalCode = null;
	    String oid = null;

	    if (personId.contains("^^^&")) {
	        String[] parts = personId.split("\\^\\^\\^&");
	        fiscalCode = parts[0];
	        if (parts.length > 1) {
	            String rest = parts[1];
	            int ampIndex = rest.indexOf('&');
	            if (ampIndex != -1) {
	                oid = rest.substring(0, ampIndex);
	            } else {
	                oid = rest; 
	            }
	        }
	    } else {
	        fiscalCode = personId; 
	    }

	    return new PersonDto(fiscalCode, oid);
	}

 
	private ValidationCreationInputDTO publicationAndReplace(final MultipartFile file, final HttpServletRequest request, final boolean isReplace,final String idDoc, final LogTraceInfoDTO traceInfoDTO,
			JWTPayloadDTO jwtPayloadToken,final String callbackUrl) {
		EventTypeEnum eventType = isReplace ? EventTypeEnum.REPLACE : EventTypeEnum.PUBLICATION;
		ValidationCreationInputDTO validationResult = publicationAndReplaceValidationFhirDiretto(file, request, isReplace,idDoc, traceInfoDTO,eventType,jwtPayloadToken);

		String bundleJson = validationResult.getFhirResource()!=null ? validationResult.getFhirResource().getBundleJson() : "";
		validationResult.setValidationData(executePublicationReplace(validationResult,
				jwtPayloadToken, validationResult.getFhirJsonObj(), validationResult.getFile(), bundleJson));

		return validationResult;

	}
	
	private ValidationCreationInputDTO publicationAndReplaceValidationFhirDiretto(final MultipartFile file, final HttpServletRequest request, final boolean isReplace,final String idDocRep, 
			final LogTraceInfoDTO traceInfoDTO,EventTypeEnum eventTypeEnum, JWTPayloadDTO jwtPayloadToken) {

		final ValidationCreationInputDTO validation = new ValidationCreationInputDTO();
		ValidationDataDTO validationInfo = new ValidationDataDTO();
		validationInfo.setCdaValidated(false);
		validationInfo.setWorkflowInstanceId(MISSING_WORKFLOW_PLACEHOLDER);
		validation.setValidationData(validationInfo);

		try {
			// The direct FHIR flow uses the INI metadata names; the legacy equivalent feeds the services shared with the CDA flow
			FhirPublicationReqDTO fhirJsonObj = getAndValidateFhirPublicationReq(request.getParameter("requestBody"), isReplace);
			validation.setFhirJsonObj(fhirJsonObj);
			PublicationCreateReplaceWiiDTO jsonObj = fhirJsonObj.toLegacy();
			validation.setJsonObj(jsonObj);

			String idDoc = fhirJsonObj.getUniqueId();

			if(!isValidMasterId(idDoc)) throw new ValidationException(createMasterIdError());

			final byte[] bytePDF = getAndValidateFile(file);
			validation.setFile(bytePDF);

			final String fhirBundle = extractFHIR(bytePDF, jsonObj.getMode());
			if (validation.getFhirResource() == null) {
			    validation.setFhirResource(new ResourceDTO());
			}
			validation.getFhirResource().setBundleJson(fhirBundle);

			validateJWTFhirDiretto(jwtPayloadToken, fhirBundle);

			// Correlazione tipo documento (typeCode) / tipo documento alto livello (classCode), come nel flusso CDA
			CorrelationDocumentType264Validator.isValid(
					DocumentType264Enum.getByCode(StringUtility.extractHl7TypeCode(jwtPayloadToken.getResource_hl7_type())),
					TipoDocAltoLivAd264Enum.getByCode(jsonObj.getTipoDocumentoLivAlto().getCode()));

		} catch (final ValidationException | NoRecordFoundException ve) {
			cdaSRV.consumeHash(validationInfo.getHash());
			throw ve;
		}  

		return validation;
	}

}
