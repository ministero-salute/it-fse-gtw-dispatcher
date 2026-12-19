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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.AdministrativeReqEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.AttivitaClinicaEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.HealthcareFacilityEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.InjectionModeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.PracticeSettingCodeEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.TipoDocAltoLivEnum;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body of the direct FHIR publication flow ({@code /v1/fhir-documents}).
 * <p>
 * Every field takes the name of the INI (ITI-42) metadata it feeds, instead of the Italian names used by the
 * CDA based flow. The legacy name is reported in each description as "ex". Three metadata cannot be guaranteed by
 * the bundle: {@code confidentialityCode} and {@code authorPerson} are <b>mandatory</b> in the body (the value sent
 * to INI is the body one, the bundle is only a consistency check), {@code referenceIdList} is optional (the bundle
 * is used when it carries the NRE, the body otherwise).
 * <p>
 * Only the new names are accepted: a legacy name is rejected as an unrecognized parameter.
 */
@Getter
@Setter
@NoArgsConstructor
public class FhirPublicationReqDTO {

	@Schema(description = "XDSDocumentEntry.uniqueId (ex identificativoDoc)", requiredMode = RequiredMode.REQUIRED)
	@Size(min = 0, max = 256)
	private String uniqueId;

	@Schema(description = "repositoryUniqueId (ex identificativoRep)", requiredMode = RequiredMode.REQUIRED)
	@Size(min = 0, max = 100)
	private String repositoryUniqueId;

	@Schema(description = "classCode: tipo documento alto livello (ex tipoDocumentoLivAlto)", requiredMode = RequiredMode.REQUIRED)
	private TipoDocAltoLivEnum classCode;

	@Schema(description = "healthcareFacilityTypeCode: tipologia struttura che ha prodotto il documento (ex tipologiaStruttura)", requiredMode = RequiredMode.REQUIRED)
	private HealthcareFacilityEnum healthcareFacilityTypeCode;

	@Schema(description = "practiceSettingCode: assetto organizzativo che ha portato alla creazione del documento (ex assettoOrganizzativo)", requiredMode = RequiredMode.REQUIRED)
	private PracticeSettingCodeEnum practiceSettingCode;

	@Size(min = 0, max = 100)
	@ArraySchema(schema = @Schema(maxLength = 1000, description = "eventCodeList: regola di accesso (ex attiCliniciRegoleAccesso)"))
	private List<String> eventCodeList;

	@Schema(description = "XDSSubmissionSet.contentTypeCode: tipo attività clinica (ex tipoAttivitaClinica)", requiredMode = RequiredMode.REQUIRED)
	private AttivitaClinicaEnum contentTypeCode;

	@Schema(description = "XDSSubmissionSet.uniqueId (ex identificativoSottomissione)", requiredMode = RequiredMode.REQUIRED)
	@Size(min = 0, max = 100)
	private String submissionSetUniqueId;

	@Schema(description = "serviceStartTime: data inizio prestazione, formato yyyyMMddHHmmss (ex dataInizioPrestazione)")
	@Size(min = 0, max = 100)
	private String serviceStartTime;

	@Schema(description = "serviceStopTime: data fine prestazione, formato yyyyMMddHHmmss (ex dataFinePrestazione)")
	@Size(min = 0, max = 100)
	private String serviceStopTime;

	@Schema(description = "Slot urn:ita:2017:repository-type: conservazione a norma (ex conservazioneANorma)")
	@Size(min = 0, max = 100)
	private String repositoryType;

	@Schema(description = "Slot urn:ita:2022:administrativeRequest", requiredMode = RequiredMode.REQUIRED)
	@Size(min = 0, max = 1000)
	@NotEmpty(message = "Il campo administrativeRequest deve essere valorizzato.")
	@ArraySchema(minItems = 0, maxItems = 1000, schema = @Schema(implementation = AdministrativeReqEnum.class))
	private List<AdministrativeReqEnum> administrativeRequest;

	@Size(min = 0, max = 100)
	@ArraySchema(schema = @Schema(maxLength = 1000, description = "Descriptions"))
	private List<String> descriptions;

	@Schema(description = "confidentialityCode (N, R, V). Obbligatorio: è il valore inviato a INI; se Composition.confidentiality del bundle è diverso viene restituito un warning",
			allowableValues = { "N", "R", "V" }, requiredMode = RequiredMode.REQUIRED)
	@Size(min = 0, max = 1)
	private String confidentialityCode;

	@Schema(description = "authorPerson: codice fiscale della persona autore (16 caratteri) oppure partita IVA se l'autore è un'organizzazione (11 cifre). "
			+ "Obbligatorio: è il valore inviato a INI; se l'autore ricavato dal bundle è diverso viene restituito un warning",
			example = "PROVAX00X00X000Y", requiredMode = RequiredMode.REQUIRED)
	@Size(min = 0, max = 16)
	private String authorPerson;

	@Schema(description = "referenceIdList: NRE della ricetta dematerializzata. Facoltativo: usato solo se il bundle non contiene l'NRE")
	@Size(min = 0, max = 100)
	@ArraySchema(schema = @Schema(maxLength = 50, description = "NRE", example = "1300A4000000248"))
	private List<String> referenceIdList;

	@Schema(description = "Modalità di iniezione del bundle")
	private InjectionModeEnum mode;

	@Schema(description = "Identificativo del workflow")
	@Size(min = 0, max = 256)
	private String workflowInstanceId;

	/**
	 * Maps the new names onto the legacy request used by the services shared with the CDA flow
	 * (Kafka status, error handling, correlation checks). The three optional INI metadata have no legacy
	 * counterpart and are handled separately by the FHIR mapping service.
	 *
	 * @return the equivalent legacy request
	 */
	public PublicationCreateReplaceWiiDTO toLegacy() {
		final PublicationCreateReplaceWiiDTO out = new PublicationCreateReplaceWiiDTO();
		out.setIdentificativoDoc(uniqueId);
		out.setIdentificativoRep(repositoryUniqueId);
		out.setTipoDocumentoLivAlto(classCode);
		out.setTipologiaStruttura(healthcareFacilityTypeCode);
		out.setAssettoOrganizzativo(practiceSettingCode);
		out.setAttiCliniciRegoleAccesso(eventCodeList);
		out.setTipoAttivitaClinica(contentTypeCode);
		out.setIdentificativoSottomissione(submissionSetUniqueId);
		out.setDataInizioPrestazione(serviceStartTime);
		out.setDataFinePrestazione(serviceStopTime);
		out.setConservazioneANorma(repositoryType);
		out.setAdministrativeRequest(administrativeRequest);
		out.setDescriptions(descriptions);
		out.setMode(mode);
		out.setWorkflowInstanceId(workflowInstanceId);
		return out;
	}
}
