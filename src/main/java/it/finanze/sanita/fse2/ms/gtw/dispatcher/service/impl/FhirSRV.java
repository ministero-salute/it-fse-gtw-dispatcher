package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import com.fasterxml.jackson.databind.JsonNode;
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
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.SubmissionSetEntryDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreateReplaceMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.ErrorResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO.ValidationIssueDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.TransformResDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.AttivitaClinicaEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ConfidentialityCodeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.DocumentMetadataKeyEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ErrorInstanceEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.LowLevelDocEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RestExecutionResultEnum;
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
    private static final String MIME_TYPE_PDF_CDA = "application/pdf+text/x-cda-r2+xml";
    private static final String MIME_TYPE_FHIR = "application/fhir+json";
    private static final String PATH_PATIENT_ID = "ClinicalDocument > recordTarget > patientRole> id";
    // L'id dell'autore può essere espresso con o senza prefisso di namespace (es. <hl7:id>)
    private static final String PATH_AUTHOR_ID = "ClinicalDocument > author > assignedAuthor > id, ClinicalDocument > author > assignedAuthor > hl7|id";
    private static final String EXTENSION_ATTRIBUTE = "extension";
    private static final String URN_OID_PREFIX = "urn:oid:";
    private static final String FISCAL_CODE_SYSTEM = "http://hl7.it/fhir/itcore/CodeSystem/cs-codicefiscale";
    private static final String CX_PATIENT_SEPARATOR = "^^^&";
    private static final String REFERENCE_ID_LIST_SUFFIX = "&ISO^urn:ihe:iti:xds:2013:order";
    private static final String BASED_ON_ORDER_EXTENSION = "composition-basedOn-order-or-requisition";

    @Autowired private FhirMappingClient client;
    @Autowired private IConfigSRV configSrv;
    @Autowired private FlowsCFG flowsCFG;

    @Override
    public ResourceDTO createFhirResources(final String cda, String authorRole, final PublicationCreateReplaceMetadataDTO requestBody,
            final Integer size, final String hash, String transformId, String engineId, String organizationId, final String authorInstitution, String sha1,
            final String personId) {

        return createBaseResource(cda, authorRole, requestBody, size, hash, transformId, engineId, organizationId, authorInstitution, sha1, true, personId, null);
    }

    @Override
    public ResourceDTO createFhirResourcesFromBundle(final String fhirBundleJson, String authorRole, final FhirPublicationReqDTO requestBody,
            final Integer size, final String hash, String organizationId, final String authorInstitution, String sha1,
            final String personId) {

        return createBaseResource(fhirBundleJson, authorRole, requestBody.toLegacy(), size, hash, "", "", organizationId, authorInstitution, sha1, false, personId, requestBody);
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
            final String personId, final FhirPublicationReqDTO fhirBody) {

        final ResourceDTO output = new ResourceDTO();
        final List<String> metadataWarnings = new ArrayList<>();

        try {
            final String encodedInput = Base64.getEncoder().encodeToString(inputData.getBytes());
            final DocumentReferenceDTO docRef = buildDocumentReferenceDTO(encodedInput, requestBody, size, hash);
            final FhirResourceDTO fhirReq = buildFhirResourceDTO(docRef, inputData, transformId, engineId);

            // idea, copia estrazione metadata, che suppongo contenga tutto, poi ua i build entries
            AuthorSlotDTO authorSlot = buildAuthorSlot(authorInstitution, authorRole, inputData, isCdaInput);
            Map<DocumentMetadataKeyEnum, Object> metadata = extractMetadata(inputData, isCdaInput);

            if (!isCdaInput) {
                // Metadata that R4 does not guarantee: bundle first, request body as fallback, otherwise reject
                resolveBodyBackedMetadata(metadata, authorSlot, fhirBody, metadataWarnings);
            }

            if (isCdaInput) {
                metadata.put(DocumentMetadataKeyEnum.RAW_CDA, inputData);
            }
            // The patientId must match the validated JWT person_id (already CX with the MEF OID),
            // for both CDA and direct FHIR; the document value is only a fallback.
            if (!StringUtility.isNullOrEmpty(personId)) {
                metadata.put(DocumentMetadataKeyEnum.PATIENT_ID, personId);
            }

            DocumentEntryDTO docEntry = setDocumentEntryFields(requestBody, size, sha1, authorSlot, metadata, isCdaInput);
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
                if (!metadataWarnings.isEmpty()) {
                    output.setWarning(String.join(", ", metadataWarnings));
                }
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

    /**
     * Resolves the INI metadata that neither R4 nor the JWT guarantee:
     * <ul>
     *   <li>confidentialityCode and authorPerson are mandatory in the request body: the body value is the one sent
     *       to INI and the bundle is only a consistency check. If the body value is missing the document is
     *       rejected synchronously (instead of leaving INI to reject it asynchronously); if the bundle carries a
     *       different value the body prevails and a warning is returned;</li>
     *   <li>referenceIdList is optional: the bundle wins when it carries the NRE, otherwise the body is used, and
     *       if both are missing it is not sent, since the gateway cannot know whether the report comes from a
     *       dematerialized prescription. When both are valued but differ, the bundle prevails with a warning.</li>
     * </ul>
     */
    private void resolveBodyBackedMetadata(final Map<DocumentMetadataKeyEnum, Object> metadata, final AuthorSlotDTO authorSlot,
            final FhirPublicationReqDTO body, final List<String> warnings) {

        // confidentialityCode: mandatory in the body, the bundle is only a consistency check
        final ConfidentialityCodeEnum confidentiality = body != null ? ConfidentialityCodeEnum.fromCode(body.getConfidentialityCode()) : null;
        if (confidentiality == null) {
            throw missingMandatory("Il campo confidentialityCode deve essere valorizzato nella request body (N, R, V).");
        }
        final String confidentialityFromBundle = (String) metadata.get(DocumentMetadataKeyEnum.CONFIDENTIALITY_CODE);
        if (!StringUtility.isNullOrEmpty(confidentialityFromBundle) && !confidentialityFromBundle.equalsIgnoreCase(confidentiality.getCode())) {
            warnings.add("confidentialityCode: usato il valore della request body (" + confidentiality.getCode() + "), ignorato quello del bundle (" + confidentialityFromBundle + ")");
        }
        metadata.put(DocumentMetadataKeyEnum.CONFIDENTIALITY_CODE, confidentiality.getCode());
        metadata.put(DocumentMetadataKeyEnum.CONFIDENTIALITY_DISPLAY, confidentiality.getDisplay());

        // authorPerson: mandatory in the body, the bundle is only a consistency check
        final String authorFromBody = body != null ? toXcnFromBodyAuthor(body.getAuthorPerson()) : null;
        if (authorFromBody == null) {
            throw missingMandatory("Il campo authorPerson deve essere valorizzato nella request body (codice fiscale o partita IVA).");
        }
        if (!StringUtility.isNullOrEmpty(authorSlot.getAuthor()) && !authorFromBody.equals(authorSlot.getAuthor())) {
            warnings.add("authorPerson: usato il valore della request body, ignorato quello ricavato dal bundle");
        }
        authorSlot.setAuthor(authorFromBody);

        // referenceIdList
        @SuppressWarnings("unchecked")
        final List<String> fromBundleIds = (List<String>) metadata.get(DocumentMetadataKeyEnum.REFERENCE_ID_LIST);
        final List<String> fromBodyIds = body != null ? toReferenceIdList(body.getReferenceIdList()) : List.of();
        if (CollectionUtils.isEmpty(fromBundleIds)) {
            if (!fromBodyIds.isEmpty()) {
                metadata.put(DocumentMetadataKeyEnum.REFERENCE_ID_LIST, fromBodyIds);
            }
        } else if (!fromBodyIds.isEmpty() && !new java.util.HashSet<>(fromBundleIds).equals(new java.util.HashSet<>(fromBodyIds))) {
            warnings.add("referenceIdList: usato il valore del bundle, ignorato quello della request body");
        }
    }

    /**
     * Converts the body authorPerson into an XCN value. An 11-digit value is a VAT number (author that is an
     * organization, P.IVA OID), anything else is a fiscal code (MEF OID), as {@link #toXcn} does for the bundle.
     */
    private static String toXcnFromBodyAuthor(final String authorPerson) {
        if (StringUtility.isNullOrEmpty(authorPerson)) {
            return null;
        }
        final String value = authorPerson.trim().toUpperCase();
        final String root = value.matches("\\d{11}") ? Constants.OIDS.OID_PARTITA_IVA : Constants.OIDS.OID_MEF;
        return value + "^^^^^^^^&" + root + "&ISO";
    }

    /** Converts the NRE values of the request body into referenceIdList entries, as done for the bundle. */
    private static List<String> toReferenceIdList(final List<String> nre) {
        final List<String> out = new ArrayList<>();
        if (nre != null) {
            for (String value : nre) {
                if (!StringUtility.isNullOrEmpty(value)) {
                    final String entry = value.trim() + "^^^&" + Constants.OIDS.OID_NRE_REFERENCE_ID + REFERENCE_ID_LIST_SUFFIX;
                    if (!out.contains(entry)) {
                        out.add(entry);
                    }
                }
            }
        }
        return out;
    }

    private static ValidationException missingMandatory(final String detail) {
        return new ValidationException(ErrorResponseDTO.builder()
                .type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
                .title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
                .instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
                .detail(detail).build());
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

    /**
     * Costruisce il patientId in formato CX (CF^^^&OID&ISO) dal primo identifier del Patient,
     * così da coincidere con il resource-id dell'asserzione SAML (controllo PFA8 di INI).
     */
    private static String buildPatientFromFhir(final String bundleJson) {
        String cf = FhirUtility.extractValue(bundleJson, "Patient", "identifier[0].value");
        if (StringUtility.isNullOrEmpty(cf)) {
            return null;
        }
        if (cf.contains(CX_PATIENT_SEPARATOR)) {
            return cf;
        }
        String oid = stripUrnOid(FhirUtility.extractValue(bundleJson, "Patient", "identifier[0].system"));
        if (StringUtility.isNullOrEmpty(oid)) {
            oid = Constants.OIDS.OID_MEF;
        }
        return cf + CX_PATIENT_SEPARATOR + oid + "&ISO";
    }

    /**
     * Builds authorPerson (XCN) from Composition.author. In R4 author is 1..* but author.reference is 0..1,
     * so every author is scanned in order and, for each one:
     * <ol>
     *   <li>the referenced Bundle resource is resolved and its identifiers are used, whatever its type
     *       (Practitioner, PractitionerRole, Patient, Organization, ...);</li>
     *   <li>if the reference is missing or cannot be resolved, author.identifier is used.</li>
     * </ol>
     * The cs-codicefiscale identifier is preferred: for a person it holds the fiscal code (MEF OID), for an
     * Organization the VAT number (partitaIva slice, P.IVA OID), as required by AD [CONF-9]. Otherwise the
     * first identifier whose system is an OID is used. The first author yielding a usable identifier wins.
     * <p>
     * If no author yields a usable identifier, authorPerson is left empty and the publication goes on:
     * INI is the one rejecting the document, since authorPerson is mandatory for the AD ([CONF-1]).
     *
     * @return the XCN value, or {@code null} if no author has a usable identifier
     */
    private static String buildAuthorPersonFromComposition(final String bundleJson) {
        JsonNode composition = FhirUtility.firstResource(bundleJson, "Composition");
        JsonNode authors = composition != null ? composition.path("author") : null;
        if (authors == null || !authors.isArray() || authors.isEmpty()) {
            log.warn("Composition.author assente: authorPerson non valorizzato");
            return null;
        }

        for (JsonNode author : authors) {
            String authorRef = author.path("reference").asText(null);
            JsonNode authorResource = FhirUtility.resolveReference(bundleJson, authorRef);

            String authorPerson = null;
            if (authorResource != null) {
                boolean isOrganization = "Organization".equals(authorResource.path("resourceType").asText(null));
                authorPerson = toXcn(authorResource.path("identifier"), isOrganization);
                if (authorPerson == null && "PractitionerRole".equals(authorResource.path("resourceType").asText(null))) {
                    // A PractitionerRole usually carries no person identifier: use the linked Practitioner
                    // (e.g. bundles produced by the CDA transformation)
                    JsonNode practitioner = FhirUtility.resolveReference(bundleJson,
                            authorResource.path("practitioner").path("reference").asText(null));
                    if (practitioner != null) {
                        authorPerson = toXcn(practitioner.path("identifier"), false);
                    }
                }
            }
            if (authorPerson == null && author.has("identifier")) {
                // Author expressed only by identifier (no resolvable reference): the target type is unknown,
                // unless declared in author.type
                boolean isOrganization = "Organization".equals(author.path("type").asText(null));
                authorPerson = toXcn(author.path("identifier"), isOrganization);
            }
            if (authorPerson != null) {
                return authorPerson;
            }
            log.warn("Composition.author {} senza identifier con codice fiscale o OID", authorRef != null ? authorRef : "(senza reference)");
        }

        log.warn("Nessun Composition.author con identifier utilizzabile: authorPerson non valorizzato, INI rifiuterà il documento");
        return null;
    }

    /**
     * Converts one identifier or a list of identifiers into an XCN value, preferring the cs-codicefiscale one.
     */
    private static String toXcn(final JsonNode identifiers, final boolean isOrganization) {
        if (identifiers == null || identifiers.isMissingNode() || identifiers.isNull()) {
            return null;
        }
        Iterable<JsonNode> list = identifiers.isArray() ? identifiers : List.of(identifiers);

        JsonNode selected = null;
        String root = null;
        for (JsonNode identifier : list) {
            String system = identifier.path("system").asText(null);
            if (FISCAL_CODE_SYSTEM.equals(system)) {
                selected = identifier;
                root = isOrganization ? Constants.OIDS.OID_PARTITA_IVA : Constants.OIDS.OID_MEF;
                break;
            }
            if (selected == null && system != null && system.startsWith(URN_OID_PREFIX)) {
                selected = identifier;
                root = stripUrnOid(system);
            }
        }

        String value = selected != null ? selected.path("value").asText(null) : null;
        if (StringUtility.isNullOrEmpty(value) || StringUtility.isNullOrEmpty(root)) {
            return null;
        }
        return value + "^^^^^^^^&" + root + "&ISO";
    }

    /**
     * Builds referenceIdList from the NRE of the orders the report is based on, as the CDA flow does
     * with inFulfillmentOf/order/id. Orders are reached through DiagnosticReport.basedOn and through the
     * Composition basedOn-order-or-requisition extension (Reference or Identifier). Only a requisition whose
     * system is the NRE OID is kept, and it is sent with the OID required by the AD (§2.14).
     */
    private static List<String> buildReferenceIdListFromFhir(final String bundleJson) {
        List<JsonNode> requisitions = new ArrayList<>();

        for (String ref : FhirUtility.extractValues(bundleJson, "DiagnosticReport", "basedOn[*].reference")) {
            JsonNode serviceRequest = FhirUtility.resolveReference(bundleJson, ref);
            if (serviceRequest != null && "ServiceRequest".equals(serviceRequest.path("resourceType").asText(null))) {
                requisitions.add(serviceRequest.path("requisition"));
            }
        }

        JsonNode composition = FhirUtility.firstResource(bundleJson, "Composition");
        if (composition != null) {
            for (JsonNode ext : composition.path("extension")) {
                if (!ext.path("url").asText("").endsWith(BASED_ON_ORDER_EXTENSION)) {
                    continue;
                }
                if (ext.has("valueIdentifier")) {
                    requisitions.add(ext.path("valueIdentifier"));
                } else if (ext.has("valueReference")) {
                    JsonNode target = FhirUtility.resolveReference(bundleJson, ext.path("valueReference").path("reference").asText(null));
                    if (target != null && "ServiceRequest".equals(target.path("resourceType").asText(null))) {
                        requisitions.add(target.path("requisition"));
                    }
                }
            }
        }

        List<String> out = new ArrayList<>();
        for (JsonNode requisition : requisitions) {
            String system = requisition.path("system").asText(null);
            String value = requisition.path("value").asText(null);
            if (!StringUtility.isNullOrEmpty(value) && Constants.OIDS.OID_NRE_SOURCE.equals(stripUrnOid(system))) {
                String entry = value + "^^^&" + Constants.OIDS.OID_NRE_REFERENCE_ID + REFERENCE_ID_LIST_SUFFIX;
                if (!out.contains(entry)) {
                    out.add(entry);
                }
            }
        }
        if (out.isEmpty() && !requisitions.isEmpty()) {
            log.warn("Nessuna ServiceRequest.requisition con system NRE {}: referenceIdList non valorizzato", Constants.OIDS.OID_NRE_SOURCE);
        }
        return out;
    }

    private static String stripUrnOid(final String system) {
        if (system != null && system.startsWith(URN_OID_PREFIX)) {
            return system.substring(URN_OID_PREFIX.length());
        }
        return system;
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
            String authorPerson = buildAuthorPersonFromComposition(fhirBundleJson);
            if (!StringUtility.isNullOrEmpty(authorPerson)) {
                author.setAuthor(authorPerson);
            } else {
                log.warn("Autore non determinabile da Composition.author: authorPerson non valorizzato");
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
            String patientId = buildPatientFromFhir(bundleJson);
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

            // FormatCode: a meta.profile of a managed IG (lab-report, telemonitoraggio, televisita) wins, because it
            // identifies the document type and the AD has a FHIR formatCode for it. Otherwise the formatCode of the
            // equivalent CDA template is derived from Composition.type (1..1), the only mandatory element.
            // meta.profile is optional (0..*), so it cannot be the only source.
            List<String> profiles = new ArrayList<>();
            profiles.addAll(FhirUtility.extractValues(bundleJson, "Bundle", "meta.profile"));
            profiles.addAll(FhirUtility.extractValues(bundleJson, "Composition", "meta.profile"));
            LowLevelDocEnum formatEnum = profiles.stream()
                    .map(LowLevelDocEnum::fromFhirProfile)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
            if (formatEnum == null) {
                formatEnum = LowLevelDocEnum.fromTypeCode(typeCode);
            }
            if (formatEnum != null) {
                metadata.put(DocumentMetadataKeyEnum.FORMAT_CODE, formatEnum.getCode());
                metadata.put(DocumentMetadataKeyEnum.FORMAT_DISPLAY, formatEnum.getDescription());
            } else {
                log.warn("FormatCode non determinabile: nessun profilo FHIR mappato tra {} e typeCode {} senza template CDA", profiles, typeCode);
            }

            String creationTime = FhirUtility.extractValue(bundleJson, "Composition", "date");
            if (!StringUtility.isNullOrEmpty(creationTime)) {
                metadata.put(DocumentMetadataKeyEnum.CREATION_TIME, DateUtility.convertDateCda(creationTime));
            }

            List<String> referenceIds = buildReferenceIdListFromFhir(bundleJson);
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
            final Map<DocumentMetadataKeyEnum, Object> metadata, final boolean isCdaInput) {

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
        // The combined PDF+CDA values of the AD are reserved to CDA documents: a direct FHIR bundle
        // is published with the plain FHIR value.
        de.setMimeType(isCdaInput ? MIME_TYPE_PDF_CDA : MIME_TYPE_FHIR);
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

        sse.setSubmissionTime(DateUtility.getCurrentIniDateUtc());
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
        sse.setSubmissionTime(DateUtility.getCurrentIniDateUtc());
        sse.setContentTypeCode(requestBody.getTipoAttivitaClinica().getCode());
        sse.setContentTypeCodeName(requestBody.getTipoAttivitaClinica().getDescription());
        return sse;
    }
}
