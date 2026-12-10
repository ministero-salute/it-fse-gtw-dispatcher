package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.client.impl.FhirMappingClient;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.FlowsCFG;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.AuthorSlotDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.DocumentEntryDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.DocumentReferenceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirDocumentDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirResourceWithoutEngineDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.PregressoDocumentReferenceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.SubmissionSetEntryDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreateReplaceMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO.ValidationIssueDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.TransformResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.AttivitaClinicaEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ConfidentialityCodeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DocumentMetadataKeyEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.LowLevelDocEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.SystemTypeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.BusinessException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ValidationException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IConfigSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.service.IFhirSRV;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.DateUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.FhirUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.StringUtility;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.utility.ValidationUtility;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class FhirSRV implements IFhirSRV {

    private static final String SOURCE_ID_PREFIX = "2.16.840.1.113883.2.9.2.";
    private static final String PATH_PATIENT_ID = "ClinicalDocument > recordTarget > patientRole> id";
    // L'id dell'autore può essere espresso con o senza prefisso di namespace (es. <hl7:id>)
    private static final String PATH_AUTHOR_ID = "ClinicalDocument > author > assignedAuthor > id, ClinicalDocument > author > assignedAuthor > hl7|id";
    private static final String EXTENSION_ATTRIBUTE = "extension";
    private static final String REFERENCE_ID_LIST_SUFFIX = "&ISO^urn:ihe:iti:xds:2013:order";

    @Autowired private FhirMappingClient client;
    @Autowired private IConfigSRV configSrv;
    @Autowired private FlowsCFG flowsCFG;

    @Override
    public ResourceDTO createFhirResources(final String cda, String authorRole, final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String hash, String transformId, String engineId, String organizationId, final String authorInstitution, String sha1,
            final String personId) {

        return createBaseResource(cda, authorRole, requestBody, size, hash, transformId, engineId, organizationId, authorInstitution, sha1, true, personId);
    }

    @Override
    public ResourceDTO createFhirResourcesFromBundle(final String fhirBundleJson, String authorRole, final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String hash, String organizationId, final String authorInstitution, String sha1) {

        return createBaseResource(fhirBundleJson, authorRole, requestBody, size, hash, "", "", organizationId, authorInstitution, sha1, false, null);
    }
    @Override
    public ResourceDTO convertDocumentToTransaction(String bundleJson) throws IOException {
        log.debug("FhirMappingService - Reading FHIR bundle");
        ResourceDTO resourceDTO = new ResourceDTO();
        FhirDocumentDTO fhirDocumentDTO = new FhirDocumentDTO(bundleJson, null);
        JsonObject json = JsonParser.parseString(bundleJson).getAsJsonObject();
        String type = json.get("type").getAsString();
        boolean isDocument = "document".equalsIgnoreCase(type);
        if (isDocument) {
            log.info("FhirMappingService - Converting DOCUMENT → TRANSACTION");
            TransformResDTO transformRes = client.callConvertDocumentInTransaction(fhirDocumentDTO);
            if (transformRes != null) {
                resourceDTO.setErrorMessage(transformRes.getErrorMessage());
                resourceDTO.setBundleJson(StringUtility.toJSON(transformRes.getJson()));
            }
            log.debug("FhirMappingService - Conversion completed");
            return resourceDTO;
        }
        resourceDTO.setBundleJson(bundleJson);
        return resourceDTO;
    }

    private ResourceDTO createBaseResource(final String inputData, String authorRole, final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String hash, String transformId, String engineId, String organizationId, final String authorInstitution, String sha1, boolean isCdaInput,
            final String personId) {

        final ResourceDTO output = new ResourceDTO();

        try {
            final String encodedInput = Base64.getEncoder().encodeToString(inputData.getBytes());
            final DocumentReferenceDTO docRef = buildDocumentReferenceDTO(encodedInput, requestBody, size, hash);
            final FhirResourceDTO fhirReq = buildFhirResourceDTO(docRef, inputData, transformId, engineId);

            // idea, copia estrazione metadata, che suppongo contenga tutto, poi ua i build entries
            AuthorSlotDTO authorSlot = buildAuthorSlot(authorInstitution, authorRole, inputData, isCdaInput);
            Map<DocumentMetadataKeyEnum, Object> metadata = extractMetadata(inputData, isCdaInput);

            if (isCdaInput) {
                metadata.put(DocumentMetadataKeyEnum.RAW_CDA, inputData);
                // Il patientId deve coincidere con il person_id del JWT validato, non con il primo <id> del CDA
                if (!StringUtility.isNullOrEmpty(personId)) {
                    metadata.put(DocumentMetadataKeyEnum.PATIENT_ID, personId);
                }
            }

            DocumentEntryDTO docEntry = setDocumentEntryFields(requestBody, size, sha1, authorSlot, metadata);
            output.setDocumentEntryJson(StringUtility.toJSON(docEntry));

            SubmissionSetEntryDTO sse = buildSubmissionSetEntry(requestBody, authorSlot, metadata, organizationId, isCdaInput);
            output.setSubmissionSetEntryJson(StringUtility.toJSON(sse));

            if (isCdaInput && !configSrv.isRemoveEds()) {
                TransformResDTO resDTO = client.callConvertCdaInBundle(fhirReq);

                // Transformation failures take precedence over validation diagnostics.
                if (resDTO == null) {
                    throw new BusinessException("FHIR mapping engine returned an empty response");
                }

                if (!StringUtility.isNullOrEmpty(resDTO.getErrorMessage())) {
                    output.setErrorMessage(resDTO.getErrorMessage());
                } else {
                    // Do not silently accept a response that omits requested validation results.
                    if (!CollectionUtils.isEmpty(flowsCFG.getPublicationFlowValidations())
                            && (resDTO.getValidationResponse() == null
                                    || resDTO.getValidationResponse().getResults() == null)) {
                        throw new BusinessException("FHIR mapping engine response is missing the requested validation results");
                    }

                    collectDiagnostics(resDTO, output);

                    // Warnings are returned separately and do not prevent bundle publication.
                    if (StringUtility.isNullOrEmpty(output.getErrorMessage())) {
                        output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
                    }
                }
            } else if (!isCdaInput) {
                TransformResDTO resDTO = client.addDocumentReferenceToBundle(new FhirDocumentDTO(inputData, docRef));
                output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
            }

        } catch (ValidationException e) {
        	throw e;
		} catch (Exception ex) {
            log.error("Errore durante la creazione risorse FHIR: {}", ex.getMessage(), ex);
            throw new BusinessException("Errore durante la creazione risorse FHIR", ex);
        }

        return output;
    }

    private void collectDiagnostics(TransformResDTO response, ResourceDTO output) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // Normalization diagnostics can be returned even when no validations were requested.
        collectIssues("NORMALIZATION", response.getNormalizationIssues(), errors, warnings);

        // Classify each validation issue independently, including mixed-severity results.
        FhirValidationDTO validationResponse = response.getValidationResponse();
        if (validationResponse != null && validationResponse.getResults() != null) {
            for (FhirValidationDTO.ValidationResultDTO result : validationResponse.getResults()) {
                collectIssues(result.getType(), result.getIssues(), errors, warnings);
            }
        }

        output.setErrorMessage(errors.isEmpty() ? null : String.join(", ", errors));
        output.setWarning(warnings.isEmpty() ? null : String.join(", ", warnings));
    }

    private void collectIssues(String stage, List<ValidationIssueDTO> issues,
            List<String> errors, List<String> warnings) {

        if (issues == null) {
            return;
        }

        for (ValidationIssueDTO issue : issues) {
            String diagnostic = stage + " - " + issue.getSeverity() + ": " + issue.getMessage();

            // Only ERROR/FATAL block publication; informational issues need no response warning.
            if ("ERROR".equalsIgnoreCase(issue.getSeverity()) || "FATAL".equalsIgnoreCase(issue.getSeverity())) {
                errors.add(diagnostic);
            } else if ("WARNING".equalsIgnoreCase(issue.getSeverity())) {
                warnings.add(diagnostic);
            }
        }
    }

    private DocumentReferenceDTO buildDocumentReferenceDTO(final String encodedInput,
            final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String hash) {

        DocumentReferenceDTO documentReferenceDTO = new DocumentReferenceDTO();
        documentReferenceDTO.setEncodedCDA(encodedInput);
        documentReferenceDTO.setSize(size);
        documentReferenceDTO.setHash(hash);
        documentReferenceDTO.setFacilityTypeCode(requestBody.getTipologiaStruttura().getCode());

        if (!CollectionUtils.isEmpty(requestBody.getAttiCliniciRegoleAccesso())) {
            documentReferenceDTO.setEventCode(requestBody.getAttiCliniciRegoleAccesso());
        }

        documentReferenceDTO.setPracticeSettingCode(requestBody.getAssettoOrganizzativo().getDescription());
        documentReferenceDTO.setTipoDocumentoLivAlto(requestBody.getTipoDocumentoLivAlto().getCode());
        ValidationUtility.repositoryUniqueIdValidation(requestBody.getIdentificativoRep());
        documentReferenceDTO.setRepositoryUniqueID(requestBody.getIdentificativoRep());
        documentReferenceDTO.setServiceStartTime(requestBody.getDataInizioPrestazione());
        documentReferenceDTO.setServiceStopTime(requestBody.getDataFinePrestazione());
        documentReferenceDTO.setIdentificativoDoc(requestBody.getIdentificativoDoc());

        if (requestBody != null && requestBody.getAdministrativeRequest() != null && !requestBody.getAdministrativeRequest().isEmpty()) {
        	documentReferenceDTO.setAdministrativeRequestEnum(requestBody.getAdministrativeRequest().stream().map(e-> e.name()).collect(Collectors.toList()));	
        }
		

        return documentReferenceDTO;
    }

    private FhirResourceDTO buildFhirResourceDTO(final DocumentReferenceDTO documentReferenceDTO, final String inputData, String transformId, String engineId) {
        FhirResourceDTO req = new FhirResourceDTO();
        req.setCda(inputData);
        req.setDocumentReferenceDTO(documentReferenceDTO);
        req.setObjectId(transformId);
        req.setEngineId(engineId);
        return req;
    }

    private AuthorSlotDTO buildAuthorSlot(String authorInstitution, String authorRole, String inputData, boolean isCda) {
        if (isCda) {
            org.jsoup.nodes.Document docCDA = Jsoup.parse(inputData);
            return buildAuthorSlotDTO(authorInstitution, authorRole, docCDA);
        } else {
            return buildAuthorSlotDTOFromFhir(authorInstitution, authorRole, inputData);
        }
    }

    private Map<DocumentMetadataKeyEnum, Object> extractMetadata(String inputData, boolean isCda) {
        if (isCda) {
            org.jsoup.nodes.Document docCDA = Jsoup.parse(inputData);
            return extractMetadataFromCda(docCDA);
        } else {
            return extractMetadataFromFhirBundle(inputData);
        }
    }

    private SubmissionSetEntryDTO buildSubmissionSetEntry(PublicationCreateReplaceMetadataDTO requestBody,
            AuthorSlotDTO authorSlotDTO, Map<DocumentMetadataKeyEnum, Object> metadata,
            String organizationId, boolean isCda) {

        if (isCda) {
            return createSubmissionSetEntry(
                    (String) metadata.get(DocumentMetadataKeyEnum.PATIENT_ID),
                    requestBody.getTipoAttivitaClinica().getCode(),
                    requestBody.getIdentificativoSottomissione(),
                    authorSlotDTO, organizationId);
        } else {
            return createSubmissionSetEntryFromFhir(metadata, requestBody, organizationId, authorSlotDTO);
        }
    }

    private List<String> buildReferenceIdList(final org.jsoup.nodes.Document docCDA, final String path) {
        List<String> out = new ArrayList<>();
        Elements elements = docCDA.select(path);
        if (!elements.isEmpty()) {
            for (Element el : elements) {
                String nre = el.attr("root");
                if ("2.16.840.1.113883.2.9.4.3.9".equals(nre)) {
                    String extension = el.attr(EXTENSION_ATTRIBUTE);
                    out.add(extension + "^^^&2.16.840.1.113883.2.9.4.3.8" + REFERENCE_ID_LIST_SUFFIX);
                }
            }
        }
        return out;
    }

    private String buildPatient(final org.jsoup.nodes.Document docCDA) {
        final Element patientIdElement = docCDA.select(PATH_PATIENT_ID).first();
        if (patientIdElement != null) {
            String cf = patientIdElement.attr(EXTENSION_ATTRIBUTE);
            String root = patientIdElement.attr("root");
            return cf + "^^^&" + root + "&ISO";
        }
        return "";
    }

    private static AuthorSlotDTO buildAuthorSlotDTO(final String authorInstitution,
            final String authorRole, final org.jsoup.nodes.Document docCDA) {

        AuthorSlotDTO author = new AuthorSlotDTO();
        author.setAuthorRole(authorRole);
        author.setAuthorInstitution(authorInstitution);

        final Element authorElement = docCDA.select(PATH_AUTHOR_ID).first();
        if (authorElement != null) {
            String cfAuthor = authorElement.attr(EXTENSION_ATTRIBUTE);
            String rootAuthor = authorElement.attr("root");
            author.setAuthor(cfAuthor + "^^^^^^^^&" + rootAuthor + "&ISO");
        }

        return author;
    }

    private static AuthorSlotDTO buildAuthorSlotDTOFromFhir(final String authorInstitution,
            final String authorRole, final String fhirBundleJson) {

        AuthorSlotDTO author = new AuthorSlotDTO();
        author.setAuthorRole(authorRole);
        author.setAuthorInstitution(authorInstitution);

        try {
            String cfAuthor = FhirUtility.extractValue(fhirBundleJson, "Practitioner", "identifier[0].value");
            String rootAuthor = FhirUtility.extractValue(fhirBundleJson, "Practitioner", "identifier[0].system");

            if (!StringUtility.isNullOrEmpty(cfAuthor) && !StringUtility.isNullOrEmpty(rootAuthor)) {
                author.setAuthor(cfAuthor + "^^^^^^^^&" + rootAuthor + "&ISO");
            }

        } catch (Exception ex) {
            log.warn("Autore non trovato nel FHIR Bundle, utilizzo solo authorRole e authorInstitution");
        }

        return author;
    }

    private Map<DocumentMetadataKeyEnum, Object> extractMetadataFromCda(final org.jsoup.nodes.Document docCDA) {
        Map<DocumentMetadataKeyEnum, Object> metadata = new EnumMap<>(DocumentMetadataKeyEnum.class);

        metadata.put(DocumentMetadataKeyEnum.PATIENT_ID, buildPatient(docCDA));

        Element confidentialityElement = docCDA.selectFirst("ClinicalDocument > confidentialityCode");
        if (confidentialityElement != null) {
            String code = confidentialityElement.attr("code");
            if (!StringUtility.isNullOrEmpty(code)) {
                metadata.put(DocumentMetadataKeyEnum.CONFIDENTIALITY_CODE, code);
                metadata.put(DocumentMetadataKeyEnum.CONFIDENTIALITY_DISPLAY, ConfidentialityCodeEnum.getDisplayByCode(code));
            }
        }

        Element typeCodeElement = docCDA.selectFirst("ClinicalDocument > code");
        if (typeCodeElement != null) {
            metadata.put(DocumentMetadataKeyEnum.TYPE_CODE, typeCodeElement.attr("code"));
            metadata.put(DocumentMetadataKeyEnum.TYPE_DISPLAY, typeCodeElement.attr("displayName"));
        }

        Element formatCodeElement = docCDA.selectFirst("ClinicalDocument > templateId");
        if (formatCodeElement != null) {
            String formatCode = formatCodeElement.attr("root");
            metadata.put(DocumentMetadataKeyEnum.FORMAT_CODE, formatCode);
            LowLevelDocEnum formatEnum = Arrays.stream(LowLevelDocEnum.values())
                    .filter(e -> e.getCode().equals(formatCode))
                    .findFirst()
                    .orElse(null);
            metadata.put(DocumentMetadataKeyEnum.FORMAT_DISPLAY,
                    formatEnum != null ? formatEnum.getDescription() : null);
        }

        String effectiveTime = docCDA.select("ClinicalDocument > effectiveTime").val();
        metadata.put(DocumentMetadataKeyEnum.CREATION_TIME, DateUtility.convertDateCda(effectiveTime));

        List<String> referenceIdList = buildReferenceIdList(docCDA, "ClinicalDocument > inFulfillmentOf > order > id");
        if (!referenceIdList.isEmpty()) {
            metadata.put(DocumentMetadataKeyEnum.REFERENCE_ID_LIST, referenceIdList);
        }

        Element titleElement = docCDA.selectFirst("ClinicalDocument > title");
        if (titleElement != null) {
            metadata.put(DocumentMetadataKeyEnum.TITLE, titleElement.text());
        }

        return metadata;
    }

    private Map<DocumentMetadataKeyEnum, Object> extractMetadataFromFhirBundle(final String bundleJson) {
        Map<DocumentMetadataKeyEnum, Object> metadata = new EnumMap<>(DocumentMetadataKeyEnum.class);

        if (StringUtility.isNullOrEmpty(bundleJson)) return metadata;

        try {
            String patientId = FhirUtility.extractValue(bundleJson, "Patient", "identifier[0].value");
            if (!StringUtility.isNullOrEmpty(patientId)) metadata.put(DocumentMetadataKeyEnum.PATIENT_ID, patientId);

            String confidentialityCode = FhirUtility.extractValue(bundleJson, "Composition", "confidentiality");
            if (!StringUtility.isNullOrEmpty(confidentialityCode)) {
                metadata.put(DocumentMetadataKeyEnum.CONFIDENTIALITY_CODE, confidentialityCode);
                metadata.put(DocumentMetadataKeyEnum.CONFIDENTIALITY_DISPLAY,
                        ConfidentialityCodeEnum.getDisplayByCode(confidentialityCode));
            }

            String typeCode = FhirUtility.extractValue(bundleJson, "Composition", "type.coding[0].code");
            String typeDisplay = FhirUtility.extractValue(bundleJson, "Composition", "type.coding[0].display");
            if (!StringUtility.isNullOrEmpty(typeCode)) {
                metadata.put(DocumentMetadataKeyEnum.TYPE_CODE, typeCode);
                metadata.put(DocumentMetadataKeyEnum.TYPE_DISPLAY, typeDisplay);
            }

//            String formatCode = FhirUtility.extractValue(bundleJson, "DocumentReference", "format[0].code");
//            if (!StringUtility.isNullOrEmpty(formatCode)) {
//                metadata.put(DocumentMetadataKeyEnum.FORMAT_CODE, formatCode);
//                LowLevelDocEnum formatEnum = Arrays.stream(LowLevelDocEnum.values())
//                        .filter(e -> e.getCode().equals(formatCode))
//                        .findFirst()
//                        .orElse(null);
//                metadata.put(DocumentMetadataKeyEnum.FORMAT_DISPLAY,
//                        formatEnum != null ? formatEnum.getDescription() : null);
//            }

            String creationTime = FhirUtility.extractValue(bundleJson, "Composition", "date");
            if (!StringUtility.isNullOrEmpty(creationTime)) {
                metadata.put(DocumentMetadataKeyEnum.CREATION_TIME, DateUtility.convertDateCda(creationTime));
            }

            List<String> referenceIds = FhirUtility.extractValues(bundleJson, "Composition", "encounter.reference");
            if (!referenceIds.isEmpty()) {
                metadata.put(DocumentMetadataKeyEnum.REFERENCE_ID_LIST, referenceIds);
            }

            String title = FhirUtility.extractValue(bundleJson, "Composition", "title");
            if (!StringUtility.isNullOrEmpty(title)) {
                metadata.put(DocumentMetadataKeyEnum.TITLE, title);
            }

        } catch (Exception e) {
            log.error("Errore durante l'estrazione dei metadati dal Bundle FHIR: {}", e.getMessage(), e);
            throw new BusinessException("Errore durante l'estrazione dei metadati FHIR", e);
        }

        return metadata;
    }

    @SuppressWarnings("unchecked")
    private DocumentEntryDTO setDocumentEntryFields(final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String sha1, final AuthorSlotDTO authorSlotDTO,
            final Map<DocumentMetadataKeyEnum, Object> metadata) {

        DocumentEntryDTO de = new DocumentEntryDTO();

        de.setPatientId((String) metadata.get(DocumentMetadataKeyEnum.PATIENT_ID));
        de.setConfidentialityCode((String) metadata.get(DocumentMetadataKeyEnum.CONFIDENTIALITY_CODE));
        de.setConfidentialityCodeDisplayName((String) metadata.get(DocumentMetadataKeyEnum.CONFIDENTIALITY_DISPLAY));
        de.setTypeCode((String) metadata.get(DocumentMetadataKeyEnum.TYPE_CODE));
        de.setTypeCodeName((String) metadata.get(DocumentMetadataKeyEnum.TYPE_DISPLAY));
        de.setFormatCode((String) metadata.get(DocumentMetadataKeyEnum.FORMAT_CODE));
        de.setFormatCodeName((String) metadata.get(DocumentMetadataKeyEnum.FORMAT_DISPLAY));
        de.setCreationTime((String) metadata.get(DocumentMetadataKeyEnum.CREATION_TIME));
        de.setReferenceIdList((List<String>) metadata.get(DocumentMetadataKeyEnum.REFERENCE_ID_LIST));
        de.setTitle((String) metadata.get(DocumentMetadataKeyEnum.TITLE));

        de.setConservazioneANorma(requestBody.getConservazioneANorma());
        de.setUniqueId(requestBody.getIdentificativoDoc());
        de.setMimeType("application/pdf+text/x-cda-r2+xml");
        de.setHash(sha1);
        de.setSize(size);

        if (requestBody.getAdministrativeRequest() != null) {
            List<String> administrativeRequestList = requestBody.getAdministrativeRequest().stream()
                    .map(en -> en.getCode() + "^" + en.getDescription())
                    .collect(Collectors.toList());
            de.setAdministrativeRequest(administrativeRequestList);
        }

        de.setAuthorRole(authorSlotDTO.getAuthorRole());
        de.setAuthorInstitution(authorSlotDTO.getAuthorInstitution());
        de.setAuthor(authorSlotDTO.getAuthor());

        ValidationUtility.repositoryUniqueIdValidation(requestBody.getIdentificativoRep());
        de.setRepositoryUniqueId(requestBody.getIdentificativoRep());

        if (requestBody.getDescriptions() != null) {
            de.setDescription(requestBody.getDescriptions());
        }

        de.setHealthcareFacilityTypeCode(requestBody.getTipologiaStruttura().getCode());
        de.setHealthcareFacilityTypeCodeName(requestBody.getTipologiaStruttura().getCode());

        if (!CollectionUtils.isEmpty(requestBody.getAttiCliniciRegoleAccesso())) {
            de.setEventCodeList(requestBody.getAttiCliniciRegoleAccesso());
        }

        de.setClassCode(requestBody.getTipoDocumentoLivAlto().getCode());
        de.setClassCodeName(requestBody.getTipoDocumentoLivAlto().getDescription());

        de.setPracticeSettingCode(requestBody.getAssettoOrganizzativo().name());
        de.setPracticeSettingCodeName(requestBody.getAssettoOrganizzativo().getDescription());

        if (requestBody.getDataInizioPrestazione() != null &&
                DateUtility.isValidDateFormat(requestBody.getDataInizioPrestazione(), "yyyyMMddHHmmss")) {
            de.setServiceStartTime(requestBody.getDataInizioPrestazione());
        }

        if (requestBody.getDataFinePrestazione() != null &&
                DateUtility.isValidDateFormat(requestBody.getDataFinePrestazione(), "yyyyMMddHHmmss")) {
            de.setServiceStopTime(requestBody.getDataFinePrestazione());
        }

        return de;
    }

    private SubmissionSetEntryDTO createSubmissionSetEntry(final String patientId,
            final String contentTypeCode,
            final String identificativoSottomissione,
            AuthorSlotDTO authorSlotDTO, String organizationId) {

        SubmissionSetEntryDTO sse = new SubmissionSetEntryDTO();
        sse.setAuthor(authorSlotDTO.getAuthor());
        sse.setAuthorInstitution(authorSlotDTO.getAuthorInstitution());
        sse.setAuthorRole(authorSlotDTO.getAuthorRole());
        sse.setPatientId(patientId);

        String sourceId = StringUtility.sanitizeSourceId(organizationId);
        sse.setSourceId(SOURCE_ID_PREFIX + sourceId);
        sse.setUniqueID(identificativoSottomissione);

        sse.setSubmissionTime(new SimpleDateFormat(Constants.Misc.INI_DATE_PATTERN).format(new Date()));
        sse.setContentTypeCode(contentTypeCode);
        final AttivitaClinicaEnum contentTypeCodeName = Arrays.stream(AttivitaClinicaEnum.values())
                .filter(e -> e.getCode().equals(contentTypeCode))
                .findFirst().orElse(null);
        sse.setContentTypeCodeName(contentTypeCodeName != null ? contentTypeCodeName.getDescription() : null);
        return sse;
    }

    private SubmissionSetEntryDTO createSubmissionSetEntryFromFhir(Map<DocumentMetadataKeyEnum, Object> metadata,
            PublicationCreateReplaceMetadataDTO requestBody, String organizationId, AuthorSlotDTO authorSlotDTO) {

        SubmissionSetEntryDTO sse = new SubmissionSetEntryDTO();
        sse.setAuthor(authorSlotDTO.getAuthor());
        sse.setAuthorInstitution(authorSlotDTO.getAuthorInstitution());
        sse.setAuthorRole(authorSlotDTO.getAuthorRole());
        sse.setPatientId((String) metadata.get(DocumentMetadataKeyEnum.PATIENT_ID));

        String sourceId = StringUtility.sanitizeSourceId(organizationId);
        sse.setSourceId(SOURCE_ID_PREFIX + sourceId);
        sse.setUniqueID(requestBody.getIdentificativoSottomissione());
        sse.setSubmissionTime(new SimpleDateFormat(Constants.Misc.INI_DATE_PATTERN).format(new Date()));
        sse.setContentTypeCode(requestBody.getTipoAttivitaClinica().getCode());
        sse.setContentTypeCodeName(requestBody.getTipoAttivitaClinica().getDescription());
        return sse;
    }

    @Override
    public ResourceDTO createFhirResources(String cda, String authorRole,
            PublicationCreateReplaceMetadataDTO requestBody, Integer size, String hash, String organizationId,
            String authorInstitution, String sha1, SystemTypeEnum system) {

       return createBaseResource(cda, authorRole, requestBody, size, hash, organizationId, authorInstitution, sha1, system, true);
    }
    
    // Method for creating Bundle Fhir without Engine/Transform IDs
    private ResourceDTO createBaseResource(final String inputData, String authorRole, final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String hash, String organizationId, final String authorInstitution, String sha1,SystemTypeEnum system, boolean isCdaInput) {

        final ResourceDTO output = new ResourceDTO();

        try {
            final String encodedInput = Base64.getEncoder().encodeToString(inputData.getBytes());
            final DocumentReferenceDTO docRef = buildDocumentReferenceDTO(encodedInput, requestBody, size, hash);
            final FhirResourceWithoutEngineDTO fhirReq = buildFhirResourceWithoutEngineDTO(docRef, inputData);

            // idea, copia estrazione metadata, che suppongo contenga tutto, poi ua i build entries
            AuthorSlotDTO authorSlot = buildAuthorSlot(authorInstitution, authorRole, inputData, isCdaInput);
            Map<DocumentMetadataKeyEnum, Object> metadata = extractMetadata(inputData, isCdaInput);

            if (isCdaInput) {
                metadata.put(DocumentMetadataKeyEnum.RAW_CDA, inputData);
            }

            DocumentEntryDTO docEntry = setDocumentEntryFields(requestBody, size, sha1, authorSlot, metadata);
            output.setDocumentEntryJson(StringUtility.toJSON(docEntry));

            SubmissionSetEntryDTO sse = buildSubmissionSetEntry(requestBody, authorSlot, metadata, organizationId, isCdaInput);
            output.setSubmissionSetEntryJson(StringUtility.toJSON(sse));

            if (isCdaInput && !configSrv.isRemoveEds()) {
                TransformResDTO resDTO = client.callConvertCdaInBundleWithoutEngine(fhirReq, system);
                if (!StringUtility.isNullOrEmpty(resDTO.getErrorMessage())) {
                    output.setErrorMessage(resDTO.getErrorMessage());
                } else {
                    output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
                }
            } else if (!isCdaInput) {
                TransformResDTO resDTO = client.addDocumentReferenceToBundle(new FhirDocumentDTO(inputData, docRef));
                output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
            }

        } catch (ValidationException e) {
        	throw e;
		} catch (Exception ex) {
            log.error("Errore durante la creazione risorse FHIR: {}", ex.getMessage(), ex);
            throw new BusinessException("Errore durante la creazione risorse FHIR", ex);
        }

        return output;
    }

    private FhirResourceWithoutEngineDTO buildFhirResourceWithoutEngineDTO(final DocumentReferenceDTO documentReferenceDTO, final String inputData) {
        FhirResourceWithoutEngineDTO req = new FhirResourceWithoutEngineDTO();
        req.setCda(inputData);
        req.setDocumentReferenceDTO(documentReferenceDTO);
        return req;
    }

    // With Engine/Transform IDs
    @Override
    public ResourceDTO createFhirResourcesPregresso(String cda, String authorRole,
            PregressoDocumentReferenceDTO requestBody, Integer size, String hash, String transformId, String engineId,
            String organizationId, String authorInstitution, String sha1) {
        
        return createBaseResourcePregresso(cda, authorRole, requestBody, size, hash, transformId, engineId, organizationId, authorInstitution, sha1, true);
    }

    // Without Engine/Transform IDs
    @Override
    public ResourceDTO createFhirResourcesPregresso(String cda, String authorRole,
            PregressoDocumentReferenceDTO requestBody, Integer size, String hash, String organizationId,
            String authorInstitution, String sha1, SystemTypeEnum system) {
        
        return createBaseResourcePregressoNoEngine(cda, authorRole, requestBody, size, hash, organizationId, authorInstitution, sha1, system, true);
    }

    private ResourceDTO createBaseResourcePregressoNoEngine(final String inputData, String authorRole, final PregressoDocumentReferenceDTO requestBody,
            final Integer size, final String hash, String organizationId, final String authorInstitution, String sha1,SystemTypeEnum system, boolean isCdaInput) {

        final ResourceDTO output = new ResourceDTO();

        try {
            final String encodedInput = Base64.getEncoder().encodeToString(inputData.getBytes());
            final DocumentReferenceDTO docRef = buildDocumentReferencePregressoDTO(encodedInput, requestBody, size, hash);
            final FhirResourceWithoutEngineDTO fhirReq = buildFhirResourceWithoutEngineDTO(docRef, inputData);

            if (isCdaInput && !configSrv.isRemoveEds()) {
                TransformResDTO resDTO = client.callConvertCdaInBundleWithoutEngine(fhirReq, system);
                if (!StringUtility.isNullOrEmpty(resDTO.getErrorMessage())) {
                    output.setErrorMessage(resDTO.getErrorMessage());
                } else {
                    output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
                }
            } else if (!isCdaInput) {
                TransformResDTO resDTO = client.addDocumentReferenceToBundle(new FhirDocumentDTO(inputData, docRef));
                output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
            }

        } catch (ValidationException e) {
        	throw e;
		} catch (Exception ex) {
            log.error("Errore durante la creazione risorse FHIR: {}", ex.getMessage(), ex);
            throw new BusinessException("Errore durante la creazione risorse FHIR", ex);
        }

        return output;
    }

    private ResourceDTO createBaseResourcePregresso(final String inputData, String authorRole, final PregressoDocumentReferenceDTO requestBody,
            final Integer size, final String hash, String transformId, String engineId, String organizationId, final String authorInstitution, String sha1, boolean isCdaInput) {

        final ResourceDTO output = new ResourceDTO();

        try {
            final String encodedInput = Base64.getEncoder().encodeToString(inputData.getBytes());
            final DocumentReferenceDTO docRef = buildDocumentReferencePregressoDTO(encodedInput, requestBody, size, hash);
            final FhirResourceDTO fhirReq = buildFhirResourceDTO(docRef, inputData, transformId, engineId);

            if (isCdaInput && !configSrv.isRemoveEds()) {
                TransformResDTO resDTO = client.callConvertCdaInBundle(fhirReq);
                if (!StringUtility.isNullOrEmpty(resDTO.getErrorMessage())) {
                    output.setErrorMessage(resDTO.getErrorMessage());
                } else {
                    output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
                }
            } else if (!isCdaInput) {
                TransformResDTO resDTO = client.addDocumentReferenceToBundle(new FhirDocumentDTO(inputData, docRef));
                output.setBundleJson(StringUtility.toJSON(resDTO.getJson()));
            }

        } catch (ValidationException e) {
        	throw e;
		} catch (Exception ex) {
            log.error("Errore durante la creazione risorse FHIR: {}", ex.getMessage(), ex);
            throw new BusinessException("Errore durante la creazione risorse FHIR", ex);
        }

        return output;
    }
    
    private DocumentReferenceDTO buildDocumentReferencePregressoDTO(final String encodedInput,
            final PregressoDocumentReferenceDTO requestBody,
            final Integer size, final String hash){

                DocumentReferenceDTO documentReferenceDTO = new DocumentReferenceDTO();
                documentReferenceDTO.setEncodedCDA(encodedInput);
                documentReferenceDTO.setSize(size);
                documentReferenceDTO.setHash(hash);
                documentReferenceDTO.setFacilityTypeCode(requestBody.getTipologiaStrutturaCode());

                if (!CollectionUtils.isEmpty(requestBody.getAttiCliniciRegoleAccesso())) {
                    documentReferenceDTO.setEventCode(requestBody.getAttiCliniciRegoleAccesso());
                }

                documentReferenceDTO.setPracticeSettingCode(requestBody.getAssettoOrganizzativoDescription());
                documentReferenceDTO.setTipoDocumentoLivAlto(requestBody.getTipoDocumentoLivAltoCode());
                ValidationUtility.repositoryUniqueIdValidation(requestBody.getIdentificativoRep());
                documentReferenceDTO.setRepositoryUniqueID(requestBody.getIdentificativoRep());
                documentReferenceDTO.setServiceStartTime(requestBody.getDataInizioPrestazione());
                documentReferenceDTO.setServiceStopTime(requestBody.getDataFinePrestazione());
                documentReferenceDTO.setIdentificativoDoc(requestBody.getIdentificativoDoc());

                if (requestBody != null && requestBody.getAdministrativeRequest() != null && !requestBody.getAdministrativeRequest().isEmpty()) {
                    documentReferenceDTO.setAdministrativeRequestEnum(requestBody.getAdministrativeRequest());	
                }
                
                return documentReferenceDTO;

            }
}
