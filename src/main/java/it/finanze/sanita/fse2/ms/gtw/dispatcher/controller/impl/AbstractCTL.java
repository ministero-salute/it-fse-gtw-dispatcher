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

import static it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.App.MISSING_DOC_TYPE_PLACEHOLDER;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.Properties.MS_NAME;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventStatusEnum.BLOCKING_ERROR;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventStatusEnum.SUCCESS;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum.EDS_UPDATE;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum.INI_UPDATE;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum.RIFERIMENTI_INI;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RestExecutionResultEnum.get;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.createMasterIdError;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.createWorkflowInstanceId;
import static it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility.isValidMasterId;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.IssueDto;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirDocumentDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.LowLevelDocEnum;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IEdsClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IFhirMappingClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IFhirValidatorClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IIniClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.IValidatorClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.BenchmarkCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.CDACFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.App;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.Headers;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.Misc;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.FHIRCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.MicroservicesURLCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.DirectFhirDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.DocumentReferenceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTPayloadDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTTokenDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ValidationDataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ValidationFhirResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ValidationInfoDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.EdsMetadataUpdateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.IniMetadataUpdateOscuramentoReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.IniMetadataUpdateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.MergedMetadatiRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationCreateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationReplaceReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreateReplaceMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreateReplaceWiiDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreationReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationUpdateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.UpdateDocumentReferenceRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.UpdateMetadataOscuramentoReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.UpdateMetadataReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.ValidationCDAReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.ValidationFHIRReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.EdsResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.ErrorResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.GetDocumentReferenceResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.GetMergedMetadatiDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.IniTraceResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.LogTraceInfoDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.ResponseWifDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.TransformResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ActivityEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DescriptionEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DirectFhirSourceEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ErrorInstanceEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ConfidentialityCodeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventCodeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventStatusEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.EventTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.InjectionModeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.IssueSeverityEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.OperationLogEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RawValidationEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RestExecutionResultEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ResultLogEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.SubjectOrganizationEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.SystemTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.UpdateFlowTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.BusinessException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ConnectionRefusedException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.EdsException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.IniException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.MetadataValidationException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.MockEnabledException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ValidationException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.logging.LoggerHelper;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IAffinityDomainValidationSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IConfigSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IErrorHandlerSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.AffinityDomainUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CdaUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IJwtSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IKafkaSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.facade.ICdaFacadeSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.AffinityDomainUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.FhirUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.PDFUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.CfUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.validation.dto.ValidationResultDTO;
import jakarta.annotation.Nullable;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/**
 *	Abstract controller.
 */
@Slf4j
public abstract class AbstractCTL {
	
	private static final String TEAM_OID = "2.16.840.1.113883.2.9.4.3.7";
	private static final String LOINC_SYSTEM = "2.16.840.1.113883.6.1";
	
	@Autowired
	private Tracer tracer;

    @Autowired
	private IValidatorClient validatorClient;

	@Autowired
	private IFhirValidatorClient fhirValidatorClient;

    @Autowired
	private ICdaFacadeSRV cdaFacadeSRV;
	
	@Autowired
	private CDACFG cdaCfg;

	@Autowired
	private FHIRCFG fhirCfg;

	@Autowired
	protected MicroservicesURLCFG msCfg;
	
	@Autowired
	private IJwtSRV jwtSRV;

	@Autowired
	private BenchmarkCFG benchmarkCfg;
	
	@Autowired
	private IKafkaSRV kafkaSRV;

	@Autowired
	private IAffinityDomainValidationSRV affinityDomainValidationSRV;

	@Autowired
	private AffinityDomainUtility affinityDomainUtility;

	@Autowired
	private LoggerHelper logger;

	@Autowired
	private IErrorHandlerSRV errorHandlerSRV;

	@Autowired
	private IIniClient iniClient;

	@Autowired
	private IEdsClient edsClient;
	
	@Autowired
	private IConfigSRV configSRV;
	
	@Autowired
	private IFhirMappingClient fhirClient;


	protected LogTraceInfoDTO getLogTraceInfo() {
		LogTraceInfoDTO out = new LogTraceInfoDTO(null, null);
		SpanBuilder spanbuilder = tracer.spanBuilder(MS_NAME);
		
		if (spanbuilder != null) {
			out = new LogTraceInfoDTO(
					spanbuilder.startSpan().getSpanContext().getSpanId(), 
					spanbuilder.startSpan().getSpanContext().getTraceId());
		}
		return out;
	}
	protected ValidationCDAReqDTO getAndValidateValidationReq(final String jsonREQ) {
		
		final ValidationCDAReqDTO out = StringUtility.fromJSONJackson(jsonREQ, ValidationCDAReqDTO.class);
		final String errorMsg = checkValidationMandatoryElements(out);

		if (errorMsg != null) {

			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
				.title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
				.instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
				.detail(errorMsg).build();

			throw new ValidationException(error);
		}

		return out;
	}

	protected PublicationCreateReplaceWiiDTO getAndValidatePublicationReq(final String jsonREQ, final boolean isReplace) {

		PublicationCreateReplaceWiiDTO out;

		if(isReplace) {
			out = StringUtility.fromJSONJackson(jsonREQ, PublicationUpdateReqDTO.class);
		} else {
			out = StringUtility.fromJSONJackson(jsonREQ, PublicationCreationReqDTO.class);
		}

		String errorMsg = checkPublicationMandatoryElements(out, isReplace);

		RestExecutionResultEnum errorType = RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR;
		if (errorMsg == null) {
			errorType = RestExecutionResultEnum.FORMAT_ELEMENT_ERROR; // Assuming the format is wrong
			errorMsg = checkFormatDate(out.getDataInizioPrestazione(), out.getDataFinePrestazione());
		}

		if (errorMsg != null) {

			String errorInstance = ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance();
			if (RestExecutionResultEnum.FORMAT_ELEMENT_ERROR.equals(errorType)) {
				errorInstance = ErrorInstanceEnum.INVALID_DATE_FORMAT.getInstance();
			}

			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(errorType.getType())
				.title(errorType.getTitle())
				.instance(errorInstance)
				.detail(errorMsg).build();

			throw new ValidationException(error);
		}

        return out;
    }

	/**
	 * Parses and validates the request body of the direct FHIR publication, which uses the INI metadata names
	 * (uniqueId, classCode, ...) instead of the Italian names of the CDA based flow.
	 *
	 * @param jsonREQ the {@code requestBody} multipart parameter
	 * @param isReplace {@code true} for the replace, where the uniqueId comes from the path
	 * @return the parsed request
	 * @throws ValidationException if a mandatory element is missing or a value is malformed
	 */
	protected FhirPublicationReqDTO getAndValidateFhirPublicationReq(final String jsonREQ, final boolean isReplace) {

		final FhirPublicationReqDTO out = isReplace
				? StringUtility.fromJSONJackson(jsonREQ, FhirPublicationReplaceReqDTO.class)
				: StringUtility.fromJSONJackson(jsonREQ, FhirPublicationCreateReqDTO.class);

		RestExecutionResultEnum errorType = RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR;
		ErrorInstanceEnum errorInstance = ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT;
		String errorMsg = checkFhirPublicationMandatoryElements(out, isReplace);

		if (errorMsg == null) {
			errorType = RestExecutionResultEnum.FORMAT_ELEMENT_ERROR;
			errorInstance = ErrorInstanceEnum.INVALID_DATE_FORMAT;
			errorMsg = checkFormatDate(out.getServiceStartTime(), out.getServiceStopTime());
		}
		if (errorMsg == null) {
			errorInstance = ErrorInstanceEnum.INVALID_FIELD_FORMAT;
			errorMsg = checkFhirPublicationMetadataFormats(out);
		}

		if (errorMsg != null) {
			throw new ValidationException(ErrorResponseDTO.builder()
				.type(errorType.getType())
				.title(errorType.getTitle())
				.instance(errorInstance.getInstance())
				.detail(errorMsg).build());
		}

		return out;
	}

	protected String checkFhirPublicationMandatoryElements(final FhirPublicationReqDTO jsonObj, final boolean isReplace) {
		String out = null;
		if (StringUtility.isNullOrEmpty(jsonObj.getUniqueId()) && !isReplace) {
			out = "Il campo uniqueId deve essere valorizzato.";
		} else if (StringUtility.isNullOrEmpty(jsonObj.getRepositoryUniqueId())) {
			out = "Il campo repositoryUniqueId deve essere valorizzato.";
		} else if (jsonObj.getClassCode() == null) {
			out = "Il campo classCode deve essere valorizzato.";
		} else if (jsonObj.getPracticeSettingCode() == null) {
			out = "Il campo practiceSettingCode deve essere valorizzato.";
		} else if (jsonObj.getContentTypeCode() == null) {
			out = "Il campo contentTypeCode deve essere valorizzato.";
		} else if (StringUtility.isNullOrEmpty(jsonObj.getSubmissionSetUniqueId())) {
			out = "Il campo submissionSetUniqueId deve essere valorizzato.";
		} else if (jsonObj.getHealthcareFacilityTypeCode() == null) {
			out = "Il campo healthcareFacilityTypeCode deve essere valorizzato.";
		} else if (jsonObj.getAdministrativeRequest() == null || jsonObj.getAdministrativeRequest().isEmpty()) {
			out = "Il campo administrativeRequest deve essere valorizzato.";
		} else if (StringUtility.isNullOrEmpty(jsonObj.getConfidentialityCode())) {
			// The bundle cannot guarantee these two INI metadata, so the request body must always carry them
			out = "Il campo confidentialityCode deve essere valorizzato.";
		} else if (StringUtility.isNullOrEmpty(jsonObj.getAuthorPerson())) {
			out = "Il campo authorPerson deve essere valorizzato.";
		}

		if (out == null && jsonObj.getDescriptions() != null) {
			out = validateDescriptions(jsonObj.getDescriptions());
		}

		if (out == null && jsonObj.getEventCodeList() != null) {
			for (String eventCode : jsonObj.getEventCodeList()) {
				if (EventCodeEnum.fromValue(eventCode) == null) {
					out = "Il campo eventCodeList contiene un valore non consentito: " + eventCode;
					break;
				}
			}
		}

		return out;
	}

	/**
	 * Format checks of the INI metadata that the bundle cannot guarantee: confidentialityCode (N, R, V) and
	 * authorPerson (valid fiscal code or VAT number), both mandatory in the request body, and referenceIdList (NRE),
	 * which is optional.
	 */
	protected String checkFhirPublicationMetadataFormats(final FhirPublicationReqDTO jsonObj) {
		if (!StringUtility.isNullOrEmpty(jsonObj.getConfidentialityCode())
				&& ConfidentialityCodeEnum.fromCode(jsonObj.getConfidentialityCode()) == null) {
			return "Il campo confidentialityCode deve essere uno tra N, R, V.";
		}

		final String author = jsonObj.getAuthorPerson();
		if (!StringUtility.isNullOrEmpty(author)) {
			final int esito = CfUtility.validaCF(author.trim());
			if (esito != CfUtility.CF_OK_16 && esito != CfUtility.CF_ENI_OK && esito != CfUtility.CF_STP_OK) {
				return "Il campo authorPerson deve essere un codice fiscale (16 caratteri) o una partita IVA (11 cifre) validi.";
			}
		}

		if (jsonObj.getReferenceIdList() != null) {
			for (String nre : jsonObj.getReferenceIdList()) {
				if (StringUtility.isNullOrEmpty(nre) || !nre.trim().matches("[A-Za-z0-9]{15}")) {
					return "Il campo referenceIdList deve contenere NRE di 15 caratteri alfanumerici.";
				}
			}
		}
		return null;
	}

	protected void validateUpdateMetadataReq(final UpdateMetadataReqDTO out, final String resourceHl7Type) {
		final String errorMsg = checkUpdateMandatoryElements(out,resourceHl7Type);

		if (errorMsg != null) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
					.title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
					.instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
					.detail(errorMsg).build();
			throw new ValidationException(error);
		}
	}

	protected void validateUpdateOscuramenteMetadataReq(final UpdateMetadataOscuramentoReqDTO out, final String resourceHl7Type) {
		final String errorMsg = checkUpdateOscuramentoMandatoryElements(out,resourceHl7Type);

		if (errorMsg != null) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
					.title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
					.instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
					.detail(errorMsg).build();
			throw new ValidationException(error);
		}
	}

    protected String checkValidationMandatoryElements(final ValidationCDAReqDTO jsonObj) {
		String out = null;

		if (jsonObj.getActivity() == null) {
			out = "Il campo activity deve essere valorizzato.";
		}  
		
		return out;
	}

		protected String checkFhirValidationMandatoryElements(final ValidationFHIRReqDTO jsonObj) {
		String out = null;

		if (jsonObj.getActivity() == null) {
			out = "Il campo activity deve essere valorizzato.";
		}

		return out;
	}
 
    protected String checkPublicationMandatoryElements(final PublicationCreateReplaceMetadataDTO jsonObj, final boolean isReplace) {
    	String out = null;
    	if (StringUtility.isNullOrEmpty(jsonObj.getIdentificativoDoc()) && !isReplace) {
    		out = "Il campo identificativo documento deve essere valorizzato.";
    	} else if (StringUtility.isNullOrEmpty(jsonObj.getIdentificativoRep())) {
    		out = "Il campo identificativo rep deve essere valorizzato.";
    	} else if (jsonObj.getTipoDocumentoLivAlto()==null) {
    		out = "Il campo tipo documento liv alto deve essere valorizzato.";
    	} else if (jsonObj.getAssettoOrganizzativo()==null) {
    		out = "Il campo assetto organizzativo deve essere valorizzato.";
    	} else if (jsonObj.getTipoAttivitaClinica()==null) {
    		out = "Il campo tipo attivita clinica deve essere valorizzato.";
    	} else if (StringUtility.isNullOrEmpty(jsonObj.getIdentificativoSottomissione())) {
    		out = "Il campo identificativo sottomissione deve essere valorizzato.";
		} else if(jsonObj.getTipologiaStruttura()==null) {
			out = "Il campo tipologia struttura deve essere valorizzato.";
		} else if (jsonObj.getAdministrativeRequest() == null || jsonObj.getAdministrativeRequest().isEmpty()) {
			out = "Il campo administrativeRequest deve essere valorizzato.";
		}

    	if(out==null && jsonObj.getDescriptions()!=null) {
    		out = validateDescriptions(jsonObj.getDescriptions());
    	} 

    	if(out==null && jsonObj.getAttiCliniciRegoleAccesso()!=null) {
    		for(String attoClinico : jsonObj.getAttiCliniciRegoleAccesso()) {
    			if(EventCodeEnum.fromValue(attoClinico)==null) {
    				out = "Il campo atti clinici " + attoClinico + " non è consentito";
    			}
    		}
    	} 
    	
    	return out;
    }
    
    private String validateDescriptions(final List<String> descriptions) {
    	String out = null;
    	for(String description : descriptions) {
    		String[] splitDescription = description.split("\\^");
    		if(splitDescription.length!=3) {
    			out = "Valorizzare correttamente il campo descriptions rispettando la forma: [CODICE]^[Descrizione]^[OID]";
    			break;
    		}
    		
    		if(!checkDescription(splitDescription[2])) {
    			out = "Valorizzare correttamente il campo descriptions rispettando i valori di riferimento per gli OID";
    		}
    	}
    	return out;
    }

    private boolean checkDescription(final String oid) {
    	boolean output = false;
    	for(DescriptionEnum desc : DescriptionEnum.values()) {
    		String sanitizedEnumVaue = Pattern.quote(desc.getOid());
    		sanitizedEnumVaue = sanitizedEnumVaue.replace("COD_REGIONE", "(.*)");
    		Pattern pattern = Pattern.compile(sanitizedEnumVaue);
    		Matcher matcher = pattern.matcher(oid);
    		if(matcher.matches()) {
    			String region = matcher.groupCount()>0 ? matcher.group(1) : null;
    			if(StringUtility.isNullOrEmpty(region) || SubjectOrganizationEnum.getCode(region)!=null) {
    				output = true;
    				break;
    			}
    		}
    	}
    	return output;
    }
    
	protected String checkUpdateMandatoryElements(final UpdateMetadataReqDTO jsonObj,  final String resourceHl7Type) {
		String out = null;
		
		if (jsonObj.getTipoDocumentoLivAlto()==null) {
    		out = "Il campo tipo documento liv alto deve essere valorizzato.";
    	} 
		
		if (out==null && jsonObj.getAttiCliniciRegoleAccesso() != null) {
			for (String attoClinico : jsonObj.getAttiCliniciRegoleAccesso()) {
				if (EventCodeEnum.fromValue(attoClinico)==null) {
					out = "Il campo atti clinici " + attoClinico + " non è consentito";
				}
			}
		} 

		if(out==null) {
			out = checkFormatDate(jsonObj.getDataInizioPrestazione(), jsonObj.getDataFinePrestazione());
			
			if(out==null && jsonObj.getDescriptions()!=null) {
				out = validateDescriptions(jsonObj.getDescriptions());
			}
    	}

		return out;
	}

	protected String checkUpdateOscuramentoMandatoryElements(final UpdateMetadataOscuramentoReqDTO jsonObj,  final String resourceHl7Type) {
		String out = null;
		 
		
		if (out==null && jsonObj.getAttiCliniciRegoleAccesso() != null) {
			for (String attoClinico : jsonObj.getAttiCliniciRegoleAccesso()) {
				if (EventCodeEnum.fromValue(attoClinico)==null) {
					out = "Il campo atti clinici " + attoClinico + " non è consentito";
				}
			}
		} 

		return out;
	}

	protected JWTPayloadDTO extractAndValidateJWT(final HttpServletRequest request ,final EventTypeEnum eventType) {
		String extractedToken = Boolean.TRUE.equals(msCfg.getFromGovway()) ? request.getHeader(Headers.JWT_GOVWAY_HEADER) : request.getHeader(Headers.JWT_HEADER);
		return extractAndValidateJWT(extractedToken,eventType);
	}
	
	protected JWTPayloadDTO extractAndValidateJWT(final String jwt,EventTypeEnum eventType) {

		final JWTTokenDTO token = extractJWT(jwt);
		
		switch (eventType) {
			case PUBLICATION:
				jwtSRV.validatePayloadForCreate(token.getPayload());
				break;
			case UPDATE:
				jwtSRV.validatePayloadForUpdate(token.getPayload());
				break;
			case UPDATE_OSCURAMENTO:
				jwtSRV.validatePayloadForUpdateOscuramento(token.getPayload());
				break;
			case DELETE:
				jwtSRV.validatePayloadForDelete(token.getPayload());
				break;
			case REPLACE:
				jwtSRV.validatePayloadForReplace(token.getPayload());
				break;
			case VALIDATION:
				jwtSRV.validatePayloadForValidation(token.getPayload());
				break;
			case FHIR_VALIDATION:
				jwtSRV.validatePayloadForValidation(token.getPayload());
				// La locality deve essere in formato XON, coerente con la successiva pubblicazione FHIR
				jwtSRV.isValidLocality(token.getPayload().getLocality());
				break;
            case FHIR_CREATE:
                //TODO
                // Da incontro ocn gli sme è emerso che la verifica è la stessa della validazione CDA
                jwtSRV.validatePayloadForValidation(token.getPayload());
                // La locality deve essere in formato XON come per la pubblicazione CDA
                jwtSRV.isValidLocality(token.getPayload().getLocality());
                break;
            case FHIR_REPLACE:
                // Da incontro ocn gli sme è emerso che la verifica è la stessa della validazione CDA
                jwtSRV.validatePayloadForValidation(token.getPayload());
                // La locality deve essere in formato XON come per la sostituzione CDA
                jwtSRV.isValidLocality(token.getPayload().getLocality());
                break;
			default:
				throw new IllegalStateException("Unexpected value: " + eventType);
		}

		return token.getPayload();
	}

	private JWTTokenDTO extractJWT(final String jwt) {
		JWTTokenDTO jwtToken = null;
		String errorInstance = ErrorInstanceEnum.MISSING_JWT_FIELD.getInstance();
		String detail = RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR_TOKEN.getTitle();
		String title = RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR_TOKEN.getTitle();
		String type = RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR_TOKEN.getType();
		try {
			if (!StringUtility.isNullOrEmpty(jwt)) {
				log.debug("Decoding JWT");
				
				String[] chunks = null;
				String payload = null;

				if (!jwt.startsWith(App.BEARER_PREFIX)) {
					chunks = jwt.split("\\.");

					if (Boolean.TRUE.equals(msCfg.getFromGovway())) {
						payload = new String(Base64.getDecoder().decode(chunks[0]));
						// Building the object asserts that all required values are present
						jwtToken = new JWTTokenDTO(JWTPayloadDTO.extractPayload(payload));
					} else {
						payload = new String(Base64.getDecoder().decode(chunks[1]));
						// Building the object asserts that all required values are present 
						jwtToken = new JWTTokenDTO(JWTPayloadDTO.extractPayload(payload)); 
					}
				} else {
					// Getting header and payload removing the "Bearer " prefix
					chunks = jwt.substring(App.BEARER_PREFIX.length()).split("\\.");
					payload = new String(Base64.getDecoder().decode(chunks[1]));

					// Building the object asserts that all required values are present
					jwtToken = new JWTTokenDTO(JWTPayloadDTO.extractPayload(payload));
				}
			} else {
				type = RestExecutionResultEnum.MISSING_TOKEN.getType();
				title = RestExecutionResultEnum.MISSING_TOKEN.getTitle();
				errorInstance = ErrorInstanceEnum.MISSING_JWT.getInstance();
				detail = "Attenzione il jwt fornito risulta essere vuoto";
				throw new BusinessException("Token missing");
			}
		} catch (final Exception e) {
			log.error("Error while reading JWT payload", e);

			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(type)
				.title(title)
				.instance(errorInstance)
				.detail(detail)
				.build();

			throw new ValidationException(error);
		}

		return jwtToken;
	}
	
	protected void validateJWT(final JWTPayloadDTO jwtPayloadToken, final String cda) {
		Document docT = Jsoup.parse(cda);
		validateResourceHl7Type(jwtPayloadToken, docT);
		validatePersonId(jwtPayloadToken, docT);
	}
	
	
	protected void validateJWTFhirDiretto(final JWTPayloadDTO jwtPayloadToken, final String bundle) {
		String hl7Code = FhirUtility.extractValue(bundle, "Composition", "type.coding[0].code");
		String hl7Type = "('" + hl7Code + "^^" + LOINC_SYSTEM + "')";

        String jwtResourceHl7Type = jwtPayloadToken.getResource_hl7_type();
        String jwtHl7Code = jwtResourceHl7Type.substring(2, jwtResourceHl7Type.indexOf("^^"));
        boolean sameFullType = hl7Type.equals(jwtResourceHl7Type);
        boolean sameCodeOnly = hl7Code.equals(jwtHl7Code);

        // Throw only if both the full type AND the code differ
        if (!sameFullType && !sameCodeOnly) {
            String message = "JWT payload: Tipologia documento diversa dalla tipologia di CDA (code - codesystem)";
            throwInvalidTokenError(ErrorInstanceEnum.DOCUMENT_TYPE_MISMATCH, message);
        }

		validatePersonId(jwtPayloadToken, bundle);
	}

	private void validateResourceHl7Type(JWTPayloadDTO jwtPayloadToken, Document docT) {
		Elements element = docT.select("code");
		if (element.isEmpty()) {
			String message = "JWT payload: non è stato possibile verificare la tipologia del CDA";
			throwInvalidTokenError(ErrorInstanceEnum.DOCUMENT_TYPE_MISMATCH, message);
		}
		
		String code = element.get(0).attr("code");
		String codeSystem = element.get(0).attr("codeSystem");
		String hl7Type = "('" + code + "^^" + codeSystem + "')";
		if(!hl7Type.equals(jwtPayloadToken.getResource_hl7_type())) {
			String message = "JWT payload: Tipologia documento diversa dalla tipologia di CDA (code - codesystem)";
			throwInvalidTokenError(ErrorInstanceEnum.DOCUMENT_TYPE_MISMATCH, message);
		}
	}
	
	private void validatePersonId(JWTPayloadDTO jwtPayloadToken, Document docT) {
		Elements element = docT.select("patientRole > id");
		if (element.isEmpty()) {
			String message = "JWT payload: non è stato possibile verificare il codice fiscale del paziente presente nel CDA";
			throwInvalidTokenError(ErrorInstanceEnum.PERSON_ID_MISMATCH, message);
		}
		
		String[] chunks = jwtPayloadToken.getPerson_id().split("\\^");

		Map<String, String> resultMap = new HashMap<>();
		element.stream()
		    .forEach(e -> resultMap.putIfAbsent(e.attr("extension"), e.attr("root")));
		
		String oid = resultMap.get(chunks[0]);
		if (StringUtility.isNullOrEmpty(oid)) {
			String message = "JWT payload: Person id presente nel JWT differente dal codice fiscale del paziente previsto sul CDA";
			throwInvalidTokenError(ErrorInstanceEnum.PERSON_ID_MISMATCH, message);
		}
		
		if(!oid.equals(TEAM_OID)) {
			jwtSRV.checkFiscalCode(jwtPayloadToken.getPerson_id(),"person_id");
		}
		
	}
	
	private void validatePersonId(JWTPayloadDTO jwtPayloadToken, String bundleJson) {
	    List<String> identifiers = FhirUtility.extractValues(bundleJson,"Patient","identifier[*].value");

	    if (identifiers == null || identifiers.isEmpty()) {
	        String message = "JWT payload: non è stato possibile verificare il codice fiscale del paziente nel Bundle FHIR";
	        throwInvalidTokenError(ErrorInstanceEnum.PERSON_ID_MISMATCH, message);
	    }

	    // Estrai il CF dal JWT
	    String rawPersonId = jwtPayloadToken.getPerson_id();
	    if (rawPersonId == null || rawPersonId.isEmpty()) {
	        throwInvalidTokenError(ErrorInstanceEnum.PERSON_ID_MISMATCH, "JWT payload: person_id mancante");
	    }
	    String jwtFiscalCode = rawPersonId.split("\\^")[0].split("&")[0].trim();

	    // Normalizziamo e cicliamo sui valori estratti dal Bundle per cercare una corrispondenza
	    boolean matchFound = false;
	    for (String idValue : identifiers) {
	        if (idValue == null) continue;
	        String candidate = idValue.split("\\^")[0].split("&")[0].trim();
	        if (jwtFiscalCode.equalsIgnoreCase(candidate)) {
	            matchFound = true;
	            break;
	        }
	    }

	    if (!matchFound) {
	        String message = String.format(
	            "JWT payload: codice fiscale '%s' non corrisponde ad alcun Patient.identifier nel Bundle FHIR",
	            jwtFiscalCode
	        );
	        throwInvalidTokenError(ErrorInstanceEnum.PERSON_ID_MISMATCH, message);
	    }

	    jwtSRV.checkFiscalCode(rawPersonId.trim(), "person_id");
	}


	private void throwInvalidTokenError(ErrorInstanceEnum errorInstance, String errorMessage) {
		ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(RestExecutionResultEnum.INVALID_TOKEN_FIELD.getType())
				.title(RestExecutionResultEnum.INVALID_TOKEN_FIELD.getTitle())
				.instance(errorInstance.getInstance())
				.detail(errorMessage)
				.build();
		throw new ValidationException(error);
	}

	protected byte[] getAndValidateFile(final MultipartFile file) {
	    byte[] out = null;

	    try {
	        RestExecutionResultEnum result = RestExecutionResultEnum.EMPTY_FILE_ERROR;

	        if (file != null) {
	            out = file.getBytes();

	            if (out.length > 0) {
	                result = RestExecutionResultEnum.DOCUMENT_TYPE_ERROR;

	                if (PDFUtility.isPdf(out)) {
	                    result = null;
	                }
	            }
	        }

	        if (result != null) {
	            String errorInstance = ErrorInstanceEnum.NON_PDF_FILE.getInstance();
	            if (RestExecutionResultEnum.EMPTY_FILE_ERROR.equals(result)) {
	                errorInstance = ErrorInstanceEnum.EMPTY_FILE.getInstance();
	            }

	            final ErrorResponseDTO error = ErrorResponseDTO.builder()
	                    .type(result.getType())
	                    .title(result.getTitle())
	                    .instance(errorInstance)
	                    .detail(result.getTitle())
	                    .build();

	            throw new ValidationException(error);
	        }

	    } catch (ValidationException validationE) {
	        throw validationE;
	    } catch (Exception e) {
	        log.error("Generic error io in cda :", e);
	        throw new BusinessException(e);
	    }

	    return out;
	}
	
	
	protected String extractCDA(final byte[] bytesPDF, final InjectionModeEnum mode) {
		String out = null;
		if (InjectionModeEnum.RESOURCE.equals(mode)) {
			out = PDFUtility.unenvelopeA2(bytesPDF);
		} else if (InjectionModeEnum.ATTACHMENT.equals(mode)) {
			out = PDFUtility.extractContentFromAttachments(bytesPDF, cdaCfg.getCdaAttachmentName());
		} else {
			out = PDFUtility.unenvelopeA2(bytesPDF);
			if (StringUtility.isNullOrEmpty(out)) {
				out = PDFUtility.extractContentFromAttachments(bytesPDF, cdaCfg.getCdaAttachmentName());
			}
		}

		if (StringUtility.isNullOrEmpty(out)) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.title(RestExecutionResultEnum.MINING_CDA_ERROR.getTitle())
				.type(RestExecutionResultEnum.MINING_CDA_ERROR.getType())
				.instance(ErrorInstanceEnum.CDA_EXTRACTION.getInstance())
				.detail(ErrorInstanceEnum.CDA_EXTRACTION.getDescription()).build();
				
			throw new ValidationException(error);
		}
		return out;
	}

	protected String extractFHIR(final byte[] bytesPDF, final InjectionModeEnum mode) {
		String out = null;
		if (InjectionModeEnum.RESOURCE.equals(mode)) {
			out = FhirUtility.extractJsonFromPdf(bytesPDF);
		} else if (InjectionModeEnum.ATTACHMENT.equals(mode)) {
			out = PDFUtility.extractContentFromAttachments(bytesPDF, fhirCfg.getFhirAttachmentName());
		} else {
			out = FhirUtility.extractJsonFromPdf(bytesPDF);
			if (StringUtility.isNullOrEmpty(out)) {
				out = PDFUtility.extractContentFromAttachments(bytesPDF, fhirCfg.getFhirAttachmentName());
			}
		}

		if (StringUtility.isNullOrEmpty(out)) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.title(RestExecutionResultEnum.MINING_CDA_ERROR.getTitle())
					.type(RestExecutionResultEnum.MINING_CDA_ERROR.getType())
					.instance(ErrorInstanceEnum.FHIR_EXTRACTION.getInstance())
					.detail(ErrorInstanceEnum.FHIR_EXTRACTION.getDescription()).build();

			throw new ValidationException(error);
		}
		return out;
	}
  
	protected static String cdaWithoutLegalAuthenticator(final String cda) {
	    Document doc = Jsoup.parse(cda, "", Parser.xmlParser());
	    Element authenticator = doc.selectFirst("LegalAuthenticator");
	    
	    if (authenticator != null) {
	        Element signature = authenticator.selectFirst("Signature");
	        if (signature != null) {
	            signature.remove();
	        }
	        
	        authenticator.forEach(e -> {
	            e.attributes().forEach(a -> a.setValue("PLACEHOLDER"));
	            if (e.children().isEmpty() && !e.text().isEmpty()) {
	                e.text("PLACEHOLDER");
	            }
	        });
	    } else {
	        log.warn("Unable to calculate cda-hash correctly because LegalAuthenticator doesn't exists");
	    }
	    
	    return doc.toString();
	}

	protected String validate(final String cda, final ActivityEnum activity, final String workflowInstanceId, final String issuer) {
		return doValidate(cda, activity, workflowInstanceId, issuer, false);
	}

	/**
	 * Validazione per i flussi contestuali
	 */
	protected String validateForContextualFlow(final String cda, final ActivityEnum activity, final String workflowInstanceId, final String issuer) {
		return doValidate(cda, activity, workflowInstanceId, issuer, true);
	}

	/**
	 * @param skipFhirValidations se true il validator non esegue le validazioni FHIR ed il removal report.
	 */
	private String doValidate(final String cda, final ActivityEnum activity, final String workflowInstanceId, final String issuer, final boolean skipFhirValidations) {
		String errorDetail = "";
		try {
			final SystemTypeEnum system = jwtSRV.getSystemByIssuer(issuer);
			final ValidationInfoDTO rawValRes = validatorClient.validate(cda, workflowInstanceId, system, ActivityEnum.VALIDATION_FOR_ACCREDITAMENTO.equals(activity) || skipFhirValidations);

			if (ActivityEnum.VALIDATION.equals(activity)
					&& rawValRes.getResult().isSuccessful()) {
 
				if(!benchmarkCfg.isBenchmarkEnable()){
					final String hashedCDA = StringUtility.encodeSHA256B64(cdaWithoutLegalAuthenticator(cda));
					cdaFacadeSRV.create(hashedCDA, workflowInstanceId, rawValRes.getTransformID(), rawValRes.getEngineID());
				} else {
					if(!cda.startsWith("<!--CDA_BENCHMARK_TEST-->")){
						final String hashedCDA = StringUtility.encodeSHA256B64(cdaWithoutLegalAuthenticator(cda));
						cdaFacadeSRV.create(hashedCDA, workflowInstanceId, rawValRes.getTransformID(), rawValRes.getEngineID());	
					} else {
						final String hashedWII = StringUtility.encodeSHA256B64(workflowInstanceId);
						cdaFacadeSRV.createBenchMark(hashedWII, workflowInstanceId, rawValRes.getTransformID(), rawValRes.getEngineID());	
					}
					
				}
			}

			// The validator may return OK with non-blocking FHIR validation issues.
			if (RawValidationEnum.OK.equals(rawValRes.getResult()) && !CollectionUtils.isEmpty(rawValRes.getMessage())) {
				errorDetail = rawValRes.getMessage().stream()
						.filter(message -> message != null && message.matches("(?is)(?:[^\\r\\n]+ - )?WARNING:.*"))
						.collect(java.util.stream.Collectors.joining(", "));
			}
			if (!RawValidationEnum.OK.equals(rawValRes.getResult())) {
				final RestExecutionResultEnum result = RestExecutionResultEnum.fromRawResult(rawValRes.getResult());
				errorDetail = result.getTitle();
				if (!CollectionUtils.isEmpty(rawValRes.getMessage())) {
					errorDetail = String.join(", ", rawValRes.getMessage());
				}
				
				
				if(!rawValRes.getResult().isWarning()){
					final ErrorResponseDTO error = ErrorResponseDTO.builder()
							.type(result.getType()).title(result.getTitle())
							.instance("/validation/error").detail(errorDetail).build();
	
					throw new ValidationException(error);
				}
			}
		} catch (final ValidationException | ConnectionRefusedException valE) {
			throw valE;
		} catch (final Exception ex) {
			log.error("Error while validate: ", ex);
			throw new BusinessException("Errore in validazione: " + ex.getMessage());
		}
		return errorDetail;
	}


    protected void validateDocumentHash(final String encodedPDF, final JWTPayloadDTO jwtPayloadToken) {

		if (!encodedPDF.equalsIgnoreCase(jwtPayloadToken.getAttachment_hash())) {

			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.title(RestExecutionResultEnum.DOCUMENT_HASH_VALIDATION_ERROR.getTitle())
					.type(RestExecutionResultEnum.DOCUMENT_HASH_VALIDATION_ERROR.getType())
					.instance(ErrorInstanceEnum.DIFFERENT_HASH.getInstance())
					.detail(RestExecutionResultEnum.DOCUMENT_HASH_VALIDATION_ERROR.getTitle()).build();
			
			throw new ValidationException(error);
		}
	}

	/**
	 * Retrieve validation info of CDA on MongoDB.
	 * 
	 * @param cda CDA to check validation of.
	 * @param wii WorkflowInstanceId, is not mandatory in publication. If not
	 *            provided, the system will retrieve it from validation info.
	 * @throws ValidationException If the hash does not exists or is associated with a different {@code wii}
	 */
    protected ValidationDataDTO getValidationInfo(final String cda, @Nullable String wii) {
    	String hashedCDA = "";
		if(!cda.startsWith("<!--CDA_BENCHMARK_TEST-->")){
			hashedCDA = StringUtility.encodeSHA256B64(cdaWithoutLegalAuthenticator(cda));
		} else {
			hashedCDA = StringUtility.encodeSHA256B64(wii);
		}

		ValidationDataDTO validationInfo = cdaFacadeSRV.retrieveValidationInfo(hashedCDA, wii);
		if (!validationInfo.isCdaValidated()) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(RestExecutionResultEnum.CDA_MATCH_ERROR.getType())
				.title(RestExecutionResultEnum.CDA_MATCH_ERROR.getTitle())
				.instance(ErrorInstanceEnum.CDA_NOT_VALIDATED.getInstance())
				.detail("Il CDA non risulta validato").build();
			
			throw new ValidationException(error);
		} else {
			return validationInfo;
		}
	}
    
    protected ValidationDataDTO getValidationInfoFhirBundle(final String bundle, @Nullable String wii) {
    	String hashedBundle = StringUtility.encodeSHA256B64(bundle);

		ValidationDataDTO validationInfo = cdaFacadeSRV.retrieveValidationInfo(hashedBundle, wii);
		if (!validationInfo.isCdaValidated()) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(RestExecutionResultEnum.CDA_MATCH_ERROR.getType())
				.title(RestExecutionResultEnum.CDA_MATCH_ERROR.getTitle())
				.instance(ErrorInstanceEnum.CDA_NOT_VALIDATED.getInstance())
				.detail("Il CDA non risulta validato").build();
			
			throw new ValidationException(error);
		} else {
			return validationInfo;
		}
	}

    protected String checkFormatDate(final String dataInizio, final String dataFine) {
    	String out = null;
    	final SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss");
    	if (dataInizio!=null) {
    		try {
    			sdf.parse(dataInizio);
    		} catch(final Exception ex) {
    			out = "Il campo data inizio deve essere valorizzato correttamente";	
    		}
    	}  
    	
    	if(StringUtility.isNullOrEmpty(out) && dataFine!=null) {
    		try {
    			sdf.parse(dataFine);
    		} catch(final Exception ex) {
    			out = "Il campo data fine deve essere valorizzato correttamente";	
    		}
    	}
    	return out;
    }
    
    
    protected PublicationCreationReqDTO getAndValidateValdaPublicationReq(final String jsonREQ) {

    	final PublicationCreationReqDTO out = StringUtility.fromJSONJackson(jsonREQ, PublicationCreationReqDTO.class);
    	String errorMsg = checkPublicationMandatoryElements(out, false);

    	RestExecutionResultEnum errorType = RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR;
    	if (errorMsg == null) {
    		errorType = RestExecutionResultEnum.FORMAT_ELEMENT_ERROR; // Assuming the format is wrong
    		errorMsg = checkFormatDate(out.getDataInizioPrestazione(), out.getDataFinePrestazione());
    	}

    	if (errorMsg != null) {

    		String errorInstance = ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance();
    		if (RestExecutionResultEnum.FORMAT_ELEMENT_ERROR.equals(errorType)) {
    			errorInstance = ErrorInstanceEnum.INVALID_DATE_FORMAT.getInstance();
    		}

    		final ErrorResponseDTO error = ErrorResponseDTO.builder()
    				.type(errorType.getType())
    				.title(errorType.getTitle())
    				.instance(errorInstance)
    				.detail(errorMsg).build();

    		throw new ValidationException(error);
    	}

    	return out;
    }
    
	protected ResponseEntity<ResponseWifDTO> updateAbstract(final String idDoc, final UpdateMetadataReqDTO requestBody,
			boolean callUpdateV2, UpdateFlowTypeEnum flowType, HttpServletRequest request) {
		
		JWTPayloadDTO jwtPayloadToken = null;
		final Date startDateOperation = new Date();
		LogTraceInfoDTO logTraceDTO = getLogTraceInfo();
		String wif = "";
		String warning = null;

		log.info("[START] updateAbstract() with arguments traceId={}, wif={}, idDoc={}, flowType={}", logTraceDTO.getTraceID(), wif, idDoc, flowType);

		if (!isValidMasterId(idDoc)) {
			throw new ValidationException(createMasterIdError());
		}

		try {
			request.setAttribute("UPDATE_REQ", requestBody);
			final EventTypeEnum updateEventType = UpdateFlowTypeEnum.UPDATE_OSCURAMENTO.equals(flowType)
					? EventTypeEnum.UPDATE_OSCURAMENTO
					: EventTypeEnum.UPDATE;
			jwtPayloadToken = extractAndValidateJWT(request, updateEventType);
			request.setAttribute("JWT_ISSUER", jwtPayloadToken.getIss());
			String jwtString = Boolean.TRUE.equals(msCfg.getFromGovway()) ? request.getHeader(Headers.JWT_GOVWAY_HEADER) : request.getHeader(Headers.JWT_HEADER);
			if (UpdateFlowTypeEnum.UPDATE_OSCURAMENTO.equals(flowType)) {
				final UpdateMetadataOscuramentoReqDTO oscuramentoReq = new UpdateMetadataOscuramentoReqDTO();
				oscuramentoReq.setAttiCliniciRegoleAccesso(requestBody.getAttiCliniciRegoleAccesso());
				validateUpdateOscuramenteMetadataReq(oscuramentoReq, jwtPayloadToken.getResource_hl7_type());
			} else {
				validateUpdateMetadataReq(requestBody, jwtPayloadToken.getResource_hl7_type());
			}
			wif = createWorkflowInstanceId(idDoc);
			
			final GetMergedMetadatiDTO metadatiToUpdate = iniClient.metadata(new MergedMetadatiRequestDTO(idDoc,jwtPayloadToken, requestBody,wif));
			if(!StringUtility.isNullOrEmpty(metadatiToUpdate.getErrorMessage()) && !metadatiToUpdate.getErrorMessage().contains("Invalid region ip")) {
				kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, BLOCKING_ERROR, jwtPayloadToken, metadatiToUpdate.getErrorMessage(), RIFERIMENTI_INI);
				throw new IniException(metadatiToUpdate.getErrorMessage(),wif);
			} else {
				boolean regimeDiMock = metadatiToUpdate.getMarshallResponse()==null; 
				
				sendIniStatusLog(logTraceDTO, wif, idDoc, jwtPayloadToken, regimeDiMock);
				
				
				if (flowType.shouldValidateAffinityDomain()) {
					validateAffinityDomainIfNeeded(metadatiToUpdate, idDoc, jwtPayloadToken, requestBody);
				}
				
				boolean updateEds = !configSRV.isRemoveEds() && Boolean.FALSE.equals(metadatiToUpdate.getMockEds()) 
						&& "TRUE".equals(metadatiToUpdate.getEdsPublished());
				if(updateEds) {
					updateEdsMetadata(logTraceDTO, wif, idDoc, jwtPayloadToken, requestBody, metadatiToUpdate, jwtString);
				}
				
                if (regimeDiMock && !UpdateFlowTypeEnum.UPDATE_OSCURAMENTO.equals(flowType)) {
					kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, SUCCESS,
							jwtPayloadToken, "Regime mock", INI_UPDATE);
				} else {
				    warning = updateIniAndHandleResponse(logTraceDTO, wif, idDoc, jwtPayloadToken,
                            requestBody, metadatiToUpdate, callUpdateV2, flowType);
				}
				
				logger.info(Constants.App.LOG_TYPE_CONTROL, wif,String.format("Update of CDA metadata completed for document with identifier %s", idDoc),
						OperationLogEnum.UPDATE_METADATA_CDA2, ResultLogEnum.OK, startDateOperation, MISSING_DOC_TYPE_PLACEHOLDER, jwtPayloadToken, null, idDoc);
			}

			logger.info(Constants.App.LOG_TYPE_CONTROL,wif,String.format("Update of CDA metadata completed for document with identifier %s", idDoc), OperationLogEnum.UPDATE_METADATA_CDA2, ResultLogEnum.OK, startDateOperation, getDocumentTypeFromJwt(jwtPayloadToken), jwtPayloadToken,null,
					idDoc);
		} catch (MockEnabledException me) {
			throw me;
        } catch (final ValidationException e) {
            errorHandlerSRV.updateValidationExceptionHandler(startDateOperation, logTraceDTO, wif, jwtPayloadToken,e,getDocumentTypeFromJwt(jwtPayloadToken), idDoc);
        } catch (final MetadataValidationException e) {
            errorHandlerSRV.updateValidationExceptionHandler(startDateOperation, logTraceDTO, wif, jwtPayloadToken,e,getDocumentTypeFromJwt(jwtPayloadToken), idDoc);
        } catch (Exception e) {
			RestExecutionResultEnum errorInstance = RestExecutionResultEnum.GENERIC_ERROR;
			if (e instanceof ValidationException) {
				errorInstance = get(((ValidationException) e).getError().getType());
			}

			logger.error(Constants.App.LOG_TYPE_CONTROL,wif,String.format("Error while updating CDA metadata of document with identifier %s", idDoc), OperationLogEnum.UPDATE_METADATA_CDA2, ResultLogEnum.KO, startDateOperation, errorInstance.getErrorCategory(), getDocumentTypeFromJwt(jwtPayloadToken), jwtPayloadToken, idDoc);
			throw e;
		}

		log.info("[EXIT] {}() with arguments {}={}, {}={}, {}={}","update","traceId", logTraceDTO.getTraceID(),"wif", wif,"idDoc", idDoc);

		ResponseWifDTO output = new ResponseWifDTO(wif, logTraceDTO, warning);
		// 202 solo per i flussi con retry asincrono (consistency loop in corso)
		if(!StringUtility.isNullOrEmpty(warning) && flowType.shouldUseAsyncRetry()) {
			return new ResponseEntity<>(output, HttpStatus.ACCEPTED);
		} else {
			return new ResponseEntity<>(output, HttpStatus.OK);
		}
	}

	protected static String getDocumentTypeFromJwt(final JWTPayloadDTO jwtPayloadToken) {
		return jwtPayloadToken == null ? MISSING_DOC_TYPE_PLACEHOLDER
				: CdaUtility.getDocumentTypeFromResourceHl7Type(jwtPayloadToken.getResource_hl7_type());
	}

	protected DirectFhirDTO getAndValidateFhirFile(final MultipartFile file, InjectionModeEnum mode) throws IOException {

		try {
			byte[] inputBytes = file != null ? file.getBytes() : new byte[0];
			if (file == null || inputBytes.length == 0) {
				RestExecutionResultEnum result = RestExecutionResultEnum.EMPTY_FILE_ERROR;
                String errorInstance = ErrorInstanceEnum.EMPTY_FILE.getInstance();
                final ErrorResponseDTO error = ErrorResponseDTO.builder()
						.type(result.getType()).title(result.getTitle())
						.instance(errorInstance).detail(result.getTitle()).build();
				throw new ValidationException(error);
			}

			String filename = file.getOriginalFilename();

			DirectFhirDTO directFhirDTO = new DirectFhirDTO();
			if (PDFUtility.isPdf(inputBytes)) {
				String extractedBundle = extractFHIR(inputBytes, mode);
				directFhirDTO.setFhir(extractedBundle);
				directFhirDTO.setSourceType(DirectFhirSourceEnum.PDF.getSource());
				directFhirDTO.setWii(FhirUtility.getWorkflowInstanceId(extractedBundle));
				directFhirDTO.setFilename(filename);
			}
			return directFhirDTO;

		} catch (final ValidationException validationE) {
			throw validationE;
		} catch (final IOException e) {
			log.error("Error in extracting Bundle from file: ", e);
			throw new BusinessException(e);
		} catch (final Exception e) {
			log.error("Generic error io in fhir file :", e);
			throw new BusinessException(e);
		}
	}

	protected String fhirValidate(final String fhir, final ActivityEnum activity, final String workflowInstanceId, final String issuer) {
		String errorDetail = "";
		// IG-based bundles (a managed meta.profile) are validated by the fhir-validator against the IG;
		// plain R4 bundles by the fhir-mapping-engine (normative R4 + traversability)
		final ValidationFhirResponseDTO rawValRes = isIgBasedBundle(fhir)
				? fhirValidatorClient.validate(fhir, workflowInstanceId)
				: toValidationFhirResponse(fhirClient.validateBundleR4(new FhirDocumentDTO(fhir, null)));

		
		if (!rawValRes.getIssues().isEmpty()) {
			final RestExecutionResultEnum result = RestExecutionResultEnum.FHIR_VALIDATOR_ERROR;
			errorDetail = result.getTitle();
			List<String> messageDetails = rawValRes.getIssues().stream().map(e-> e.getDetail()).collect(Collectors.toList());
			errorDetail = String.join(",", messageDetails);

			boolean hasError = rawValRes.getIssues().stream()
				    .anyMatch(e -> IssueSeverityEnum.ERROR.equals(e.getSeverity()) || IssueSeverityEnum.FATAL.equals(e.getSeverity()));

			if (hasError) {
				final ErrorResponseDTO error = ErrorResponseDTO.builder()
						.type(result.getType()).title(result.getTitle())
						.instance("/validation/error").detail(errorDetail).build();

				throw new ValidationException(error);
			}
		}
		
		if (ActivityEnum.VALIDATION.equals(activity)) {
			final String hashedFHIR = StringUtility.encodeSHA256B64(fhir);
			cdaFacadeSRV.create(hashedFHIR, workflowInstanceId, null, null);
		}
		return errorDetail;
	}

	/**
	 * A bundle is IG-based when the Bundle or the Composition declares a meta.profile managed by the gateway.
	 */
	protected static boolean isIgBasedBundle(final String fhir) {
		List<String> profiles = new ArrayList<>(FhirUtility.extractValues(fhir, "Bundle", "meta.profile"));
		profiles.addAll(FhirUtility.extractValues(fhir, "Composition", "meta.profile"));
		return profiles.stream().anyMatch(LowLevelDocEnum::isManagedFhirProfile);
	}

	/**
	 * Maps the fhir-mapping-engine validation results onto the issue list used for the fhir-validator response,
	 * so that both validators are handled by the same severity rules.
	 */
	protected static ValidationFhirResponseDTO toValidationFhirResponse(final FhirValidationDTO validation) {
		List<IssueDto> issues = new ArrayList<>();
		if (validation != null && validation.getResults() != null) {
			for (FhirValidationDTO.ValidationResultDTO result : validation.getResults()) {
				if (result.getIssues() == null) {
					continue;
				}
				for (FhirValidationDTO.ValidationIssueDTO issue : result.getIssues()) {
					IssueSeverityEnum severity = Arrays.stream(IssueSeverityEnum.values())
							.filter(s -> s.name().equalsIgnoreCase(issue.getSeverity()))
							.findFirst().orElse(IssueSeverityEnum.ERROR);
					String path = issue.getPaths() == null ? null : String.join(",", issue.getPaths());
					String detail = "[" + result.getType() + "] " + issue.getMessage() + (path == null ? "" : " (" + path + ")");
					IssueDto dto = new IssueDto();
					dto.setSeverity(severity);
					dto.setPath(path);
					dto.setDetail(detail);
					issues.add(dto);
				}
			}
		}
		ValidationFhirResponseDTO out = new ValidationFhirResponseDTO();
		out.setIssues(issues);
		return out;
	}

	protected ValidationFHIRReqDTO getAndValidateValidationFhirReq(final String jsonREQ) {

		final ValidationFHIRReqDTO out = StringUtility.fromJSONJackson(jsonREQ, ValidationFHIRReqDTO.class);
		final String errorMsg = checkFhirValidationMandatoryElements(out);

		if (errorMsg != null) {

			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
					.title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
					.instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
					.detail(errorMsg).build();

			throw new ValidationException(error);
		}

		return out;
	}
	
	private DocumentReferenceDTO getDocumentReferenceDtoFromUpdateDto(UpdateMetadataReqDTO requestBody) {
		DocumentReferenceDTO output = new DocumentReferenceDTO();
		if(requestBody.getAdministrativeRequest()!=null && requestBody.getAdministrativeRequest().size()>0) {
			output.setAdministrativeRequestEnum(requestBody.getAdministrativeRequest());	
		}
		
		if(requestBody.getAttiCliniciRegoleAccesso()!=null && requestBody.getAttiCliniciRegoleAccesso().size()>0) {
			output.setEventCode(requestBody.getAttiCliniciRegoleAccesso());	
		}
		
		if(!StringUtility.isNullOrEmpty(requestBody.getTipologiaStruttura())) {
			output.setFacilityTypeCode(requestBody.getTipologiaStruttura());	
		}
		
		if(!StringUtility.isNullOrEmpty(requestBody.getAssettoOrganizzativo())) {
			output.setPracticeSettingCode(requestBody.getAssettoOrganizzativo());
		}
		
		return output;
	}
	
	private void sendIniStatusLog(LogTraceInfoDTO logTraceDTO, String wif, String idDoc,
			JWTPayloadDTO jwtPayloadToken, boolean regimeDiMock) {
		if (regimeDiMock) {
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, SUCCESS, jwtPayloadToken, "Regime mock", RIFERIMENTI_INI);
		} else {
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, SUCCESS, jwtPayloadToken, "Merge metadati effettuato correttamente", RIFERIMENTI_INI);
		}
	}
	
	private void validateAffinityDomainIfNeeded(GetMergedMetadatiDTO metadatiToUpdate, String idDoc, JWTPayloadDTO jwtPayloadToken, UpdateMetadataReqDTO requestBody) {

		if (StringUtility.isNullOrEmpty(metadatiToUpdate.getMarshallResponse())) {
			return;
		}

		java.time.LocalDate referenceDate = affinityDomainUtility.extractCreationTime(metadatiToUpdate.getMarshallResponse());

		log.info("Performing DTO value-set validation against Affinity Domain strategy for document: {}", idDoc);

		ValidationResultDTO adValidationResult = affinityDomainValidationSRV.validateUpdateMetadataRequest(requestBody, referenceDate, jwtPayloadToken);
		 // ValidationResultDTO adValidationResult = affinityDomainValidationSRV.validateMergedMetadataUpdate(metadatiToUpdate.getMarshallResponse());
		if (!adValidationResult.isValid()) {
			log.error("Affinity Domain validation failed for document {}: {}", idDoc, adValidationResult.getErrorMessage());

			ErrorInstanceEnum errorInstance = ErrorInstanceEnum.AD_MISSING_MANDATORY_FIELD;
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
				.type(RestExecutionResultEnum.SYNTAX_ERROR.getType())
				.title(RestExecutionResultEnum.SYNTAX_ERROR.getTitle())
				.instance(errorInstance.getInstance())
				.detail(adValidationResult.getErrorMessage())
				.build();
			throw new MetadataValidationException(error);
		}

		log.info("Affinity Domain validation passed for document {} using AD version {}", idDoc, adValidationResult.getAdVersion());
	}
	
	private void updateEdsMetadata(LogTraceInfoDTO logTraceDTO, String wif, String idDoc, JWTPayloadDTO jwtPayloadToken, UpdateMetadataReqDTO requestBody,
			GetMergedMetadatiDTO metadatiToUpdate, String jwtString) {

		GetDocumentReferenceResDTO documentReferenceRes = edsClient.getDocumentReferenceClient(jwtPayloadToken.getPerson_id(), idDoc, jwtString);

		UpdateDocumentReferenceRequestDTO req = new UpdateDocumentReferenceRequestDTO();
		req.setOldDocumentReference(documentReferenceRes.getDocumentReference());
		req.setDocumentReferenceDTO(getDocumentReferenceDtoFromUpdateDto(requestBody));

		TransformResDTO updatedDocRef = fhirClient.updateDocumentReferenceClient(req);

		EdsResponseDTO edsResponse = edsClient.update(
			new EdsMetadataUpdateReqDTO(idDoc, wif, StringUtility.toJSON(updatedDocRef.getJson()),
				jwtPayloadToken.getPerson_id()), jwtString);

		if (edsResponse.isEsito()) {
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, SUCCESS, jwtPayloadToken, "Update EDS effettuato correttamente", EDS_UPDATE);
		} else {
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, BLOCKING_ERROR, jwtPayloadToken, "Update EDS fallito", EDS_UPDATE);
			throw new EdsException(edsResponse.getMessageError());
		}
	}
	
	private String updateIniAndHandleResponse(LogTraceInfoDTO logTraceDTO, String wif, String idDoc,
			JWTPayloadDTO jwtPayloadToken, UpdateMetadataReqDTO requestBody, GetMergedMetadatiDTO metadatiToUpdate,
			boolean callUpdateV2, UpdateFlowTypeEnum flowType) {

		IniTraceResponseDTO res;
		if (UpdateFlowTypeEnum.UPDATE_OSCURAMENTO.equals(flowType)) {
			// Oscuramento a catena: endpoint dedicato di ini-client (/ini-update-oscuramento-catena)
			// NB: va riproposto il codice mnemonico ClassCode (metadatiToUpdate.getClassCode(), es. "LDO" -
			// value set XDSDocumentEntry.classCode, NON un codice LOINC). Usare la descrizione testuale
			// esposta da getDocumentType() al posto del codice fa rigettare la richiesta da INI
			// (nodeRepresentation non conforme alle specifiche).
			res = iniClient.updateOscuramentoCatena(new IniMetadataUpdateOscuramentoReqDTO(jwtPayloadToken, requestBody.getAttiCliniciRegoleAccesso(),
					metadatiToUpdate.getLid(), wif, idDoc, metadatiToUpdate.getResourceHl7Type(), metadatiToUpdate.getClassCode()));
		} else {
			res = iniClient.update(new IniMetadataUpdateReqDTO(metadatiToUpdate.getMarshallResponse(), jwtPayloadToken, metadatiToUpdate.getDocumentType(), 
					wif, metadatiToUpdate.getAdministrativeRequest(), metadatiToUpdate.getAuthorInstitution()), callUpdateV2);
		}

		if (Boolean.FALSE.equals(res.getEsito())) {
			return handleIniUpdateError(logTraceDTO, wif, idDoc, jwtPayloadToken, metadatiToUpdate, flowType);
		} else {
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, SUCCESS, jwtPayloadToken, "Update ini effettuato correttamente", INI_UPDATE);
			return res.getMessage();
		}
	}
	
	private String handleIniUpdateError(LogTraceInfoDTO logTraceDTO, String wif, String idDoc, JWTPayloadDTO jwtPayloadToken, GetMergedMetadatiDTO metadatiToUpdate,
			UpdateFlowTypeEnum flowType) {

		if (flowType.shouldUseAsyncRetry()) {
			// Flussi 1 e 3: Retry asincrono tramite Kafka
			log.info("INI update failed for document {}. Sending to async retry queue (wif={})", idDoc, wif);
			kafkaSRV.sendUpdateRequest(wif,
				new IniMetadataUpdateReqDTO(metadatiToUpdate.getMarshallResponse(), jwtPayloadToken, metadatiToUpdate.getDocumentType(), wif, 
						metadatiToUpdate.getAdministrativeRequest(), metadatiToUpdate.getAuthorInstitution()));
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, EventStatusEnum.ASYNC_RETRY, jwtPayloadToken, "Transazione presa in carico", INI_UPDATE);
			return Misc.WARN_ASYNC_TRANSACTION;
		} else {
			// Flusso 2: Errore bloccante immediato
			log.error("INI update failed for document {}. Blocking error (wif={})", idDoc, wif);
			kafkaSRV.sendUpdateStatus(logTraceDTO.getTraceID(), wif, idDoc, BLOCKING_ERROR, jwtPayloadToken, "Errore", INI_UPDATE);
			throw new IniException("INI update failed", wif);
		}
	}
}
